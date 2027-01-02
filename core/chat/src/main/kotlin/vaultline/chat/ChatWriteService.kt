/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.chat

import java.io.File
import java.util.Base64
import java.util.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import vaultline.tl.ApiFunctions
import vaultline.tl.ChatEntityInfo
import vaultline.tl.ChatTlDecoder
import vaultline.tl.ChatTlFunctions
import vaultline.tl.InputPeer
import vaultline.tl.TgPeerKind
import vaultline.tl.ChatPeerRef
import vaultline.tl.ChatReactionCount
import vaultline.tl.ChatUpdate
import vaultline.tl.ChatDocAttrs
import vaultline.tl.ChatInputFile
import vaultline.tl.ChatInputMedia
import vaultline.tl.ChatMediaFunctions
import vaultline.tl.ChatSingleMedia
import vaultline.tl.InputUser
import vaultline.tl.TlReader

/** Hasil operasi tulis chat (jujur: gagal = alasan, tidak pernah diam-diam). */
sealed interface ChatWriteResult {
    data class Queued(val localId: Long) : ChatWriteResult
    data object Done : ChatWriteResult
    data class Answered(val message: String?, val alert: Boolean, val url: String?) : ChatWriteResult
    data class Failed(val reason: String, val retryAfterEpochMs: Long = 0L) : ChatWriteResult
    data object Locked : ChatWriteResult
}

/**
 * Layanan tulis chat Stage 3: kirim teks (outbox idempotent ber-random_id),
 * edit, hapus, pin per-dialog, forward tanpa kutipan, reaksi, polling,
 * interaksi bot (inline callback + available reactions + bot commands),
 * read receipts normal, dan indikator mengetik.
 *
 * Lapisan gate: `isWriteUnlocked` dari host (bridge VM = !chatWriteLocked).
 * Transport sendiri juga fail-closed (ScopedWriteGate di MtprotoClient),
 * jadi cek di sini adalah lapis kedua yang eksplisit dan teruji.
 * Save lokal (ChatSaveService) tidak pernah lewat layanan ini.
 */
class ChatWriteService(
    private val store: ChatStore,
    private val bridge: ChatBridge,
    private val accountIdProvider: () -> String?,
    private val isWriteUnlocked: () -> Boolean,
    private val mediaEngine: ChatMediaEngine? = null,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dispatchMutex = Mutex()
    private val random = Random(System.nanoTime())

    private val _outboxSnapshot = MutableStateFlow<List<ChatOutboxEntry>>(emptyList())
    /** Baris outbox aktif (PENDING/SENDING/FAILED) untuk render optimis UI. */
    val outboxSnapshot: StateFlow<List<ChatOutboxEntry>> = _outboxSnapshot.asStateFlow()

    private var typingJob: Job? = null
    private var typingKey: String = ""

    init {
        refreshOutboxSnapshot()
    }

    // ------------------------------------------------------------------
    // Helpers peer
    // ------------------------------------------------------------------

    private fun resolvePeer(accountId: String, peerKey: String): InputPeer? {
        val ref = ChatPeerRef.of(peerKey) ?: return null
        val accessHash = store.loadAccessHash(accountId, peerKey)
        if (ref.kind != TgPeerKind.CHAT && accessHash == null) {
            if (ref.kind == TgPeerKind.USER && ref.id.toString() == accountId) return InputPeer.Self
            return null
        }
        return ref.toInputPeer(accessHash)
    }

    private fun isChannelKey(peerKey: String): Boolean =
        ChatPeerRef.of(peerKey)?.kind == TgPeerKind.CHANNEL

    private fun rpcFailedReason(e: Throwable): ChatWriteResult.Failed {
        val ex = e as? ChatRpcException
        val flood = ex?.floodWaitSeconds ?: 0
        val retryAt = if (flood > 0) System.currentTimeMillis() + flood * 1000L else 0L
        val label = when {
            flood > 0 -> "FLOOD_WAIT ${flood}s"
            ex != null -> "RPC ${ex.code ?: "?"}: ${ex.rpcMessage}"
            else -> e.message ?: "RPC gagal"
        }
        return ChatWriteResult.Failed(label, retryAt)
    }

    // ------------------------------------------------------------------
    // Send + outbox engine
    // ------------------------------------------------------------------

    /**
     * Antrekan pesan teks. Selalu sukses lokal (optimis) kecuali gate tertutup
     * atau peer tak bisa di-resolve — UI menampilkan baris outbox langsung.
     */
    fun enqueueText(
        peerKey: String,
        text: String,
        topicId: Int = 0,
        replyToMsgId: Int = 0,
        replyToTopId: Int = 0,
        entities: List<ChatEntityInfo> = emptyList(),
    ): ChatWriteResult {
        if (!isWriteUnlocked()) return ChatWriteResult.Locked
        val accountId = accountIdProvider() ?: return ChatWriteResult.Failed("Tidak ada akun aktif")
        if (resolvePeer(accountId, peerKey) == null) {
            return ChatWriteResult.Failed("Peer tidak ditemukan di cache lokal")
        }
        val trimmedText = text.trim()
        if (trimmedText.isBlank()) return ChatWriteResult.Failed("Pesan kosong")
        val localId = store.nextOutboxLocalId(accountId)
        val entry = ChatOutboxEntry(
            localId = localId,
            peerKey = peerKey,
            topicId = topicId,
            replyToMsgId = replyToMsgId,
            replyToTopId = replyToTopId,
            text = trimmedText,
            entitiesJson = ChatJson.entitiesToJson(entities),
            randomId = (random.nextLong() and Long.MAX_VALUE).takeIf { it != 0L } ?: 1L,
            createdEpochMs = System.currentTimeMillis(),
        )
        store.enqueueOutbox(accountId, entry)
        refreshOutboxSnapshot()
        scope.launch { dispatchPending() }
        return ChatWriteResult.Queued(localId)
    }

    /** Paksa dispatch antrean sekarang (tombol retry / reconnect). */
    fun dispatchNow() {
        scope.launch { dispatchPending() }
    }

    suspend fun dispatchPending() {
        dispatchMutex.withLock {
            if (!isWriteUnlocked()) return
            val accountId = accountIdProvider() ?: return
            // SENDING menggantung (engine lama mati) -> PENDING sebelum antrean diproses.
            store.resetStuckSending(accountId)
            val now = System.currentTimeMillis()
            val pending = store.outboxPending(accountId)
                .filter { it.retryAfterEpochMs <= now }
            for (entry in pending) {
                if (!isWriteUnlocked()) break
                sendOne(accountId, entry)
            }
            refreshOutboxSnapshot()
        }
    }

    private suspend fun sendOne(accountId: String, entry: ChatOutboxEntry) {
        // Stage 4: baris outbox media (punya transfer UPLOAD berpigmen payload)
        // dispatch lewat jalur media; baris teks tetap jalur Stage 3 apa adanya.
        val mediaRows = store.mediaTransfers(accountId)
            .filter {
                it.direction == ChatMediaDirection.UPLOAD &&
                    it.localOutboxId == entry.localId && it.payloadJson.isNotBlank()
            }
            .sortedBy { it.transferId }
        if (mediaRows.isNotEmpty()) {
            sendMediaOne(accountId, entry, mediaRows)
            return
        }
        val peer = resolvePeer(accountId, entry.peerKey) ?: run {
            store.updateOutboxState(
                accountId, entry.localId, ChatOutboxStates.FAILED,
                failReason = "Peer tidak ditemukan",
            )
            return
        }
        store.updateOutboxState(accountId, entry.localId, ChatOutboxStates.SENDING)
        refreshOutboxSnapshot()
        val entities = ChatJson.entitiesFromJson(entry.entitiesJson)
        val fn = ChatTlFunctions.messagesSendMessage(
            peer = peer,
            text = entry.text,
            randomId = entry.randomId,
            replyToMsgId = entry.replyToMsgId,
            topMsgId = entry.replyToTopId,
            entities = entities,
        )
        try {
            val raw = bridge.rpc(fn, "messages.sendMessage")
            finishSent(accountId, entry, raw)
        } catch (e: ChatRpcException) {
            failFromRpc(accountId, entry, e)
        } catch (e: Exception) {
            store.updateOutboxState(
                accountId, entry.localId, ChatOutboxStates.FAILED,
                failReason = e.message ?: "Kirim gagal",
            )
        }
        refreshOutboxSnapshot()
    }

    /** Rekonsiliasi balasan server (dipakai jalur teks Stage 3 dan media Stage 4). */
    private fun finishSent(accountId: String, entry: ChatOutboxEntry, raw: ByteArray) {
        // updates#... berisi updateShortSentMessage/updateMessageID/
        // updateNewMessage — rekonsiliasi lewat store.applyChatUpdates.
        val envelope = runCatching { ChatTlDecoder.decodeUpdatesFrame(raw) }.getOrNull()
        if (envelope != null) {
            store.inTransaction {
                store.applyChatUpdatesInCurrentTransaction(
                    accountId, envelope.updates, envelope.users, envelope.groups,
                )
            }
        }
        // updateShortSentMessage ber-pts resmi: server_msg_id final langsung.
        val reconciled = store.findOutboxByRandomId(accountId, entry.randomId)
        val serverId = reconciled?.serverMsgId ?: 0
        if (serverId > 0) {
            store.deleteOutbox(accountId, entry.localId)
        } else if (envelope?.updates?.any { it is ChatUpdate.NewMessage } == true) {
            // Pesan server sudah masuk via updateNewMessage; baris outbox
            // ditandai SENT lalu dibersihkan oleh pembersih berkala.
            store.updateOutboxState(
                accountId, entry.localId, "SENT", serverMsgId = 0,
            )
            store.deleteOutbox(accountId, entry.localId)
        } else {
            // RPC sukses tapi update balasan belum tiba: PENDING kembali
            // dengan random_id sama (idempotent — server deduplikasi).
            store.updateOutboxState(accountId, entry.localId, ChatOutboxStates.PENDING)
        }
    }

    /** FLOOD/SLOWMODE -> antre ulang ber-timing; error lain -> FAILED jujur. */
    private fun failFromRpc(accountId: String, entry: ChatOutboxEntry, e: ChatRpcException) {
        val failed = rpcFailedReason(e)
        val flood = e.floodWaitSeconds ?: 0
        if (flood > 0) {
            store.updateOutboxState(
                accountId, entry.localId, ChatOutboxStates.PENDING,
                failReason = failed.reason,
                retryAfterEpochMs = failed.retryAfterEpochMs,
            )
        } else {
            store.updateOutboxState(
                accountId, entry.localId, ChatOutboxStates.FAILED,
                failReason = failed.reason,
            )
        }
    }

    private class ChatMediaSendException(
        val reason: String,
        val retryAfterEpochMs: Long = 0L,
    ) : Exception(reason)

    private suspend fun sendMediaOne(
        accountId: String,
        entry: ChatOutboxEntry,
        rows: List<ChatMediaTransferRow>,
    ) {
        val engine = mediaEngine ?: run {
            store.updateOutboxState(
                accountId, entry.localId, ChatOutboxStates.FAILED,
                failReason = "Mesin media tidak tersedia",
            )
            refreshOutboxSnapshot()
            return
        }
        val peer = resolvePeer(accountId, entry.peerKey) ?: run {
            store.updateOutboxState(
                accountId, entry.localId, ChatOutboxStates.FAILED,
                failReason = "Peer tidak ditemukan",
            )
            refreshOutboxSnapshot()
            return
        }
        store.updateOutboxState(accountId, entry.localId, ChatOutboxStates.SENDING)
        refreshOutboxSnapshot()
        val entities = ChatJson.entitiesFromJson(entry.entitiesJson)
        try {
            val raw: ByteArray = if (rows.size == 1) {
                val payload = ChatMediaPayload.decode(rows[0].payloadJson)
                    ?: throw ChatMediaSendException("Payload media rusak")
                when (payload) {
                    is ChatMediaPayload.UploadSingle -> {
                        val media = buildUploadedMedia(engine, rows[0], payload)
                        bridge.rpc(
                            ChatMediaFunctions.messagesSendMedia(
                                peer = peer,
                                media = media,
                                randomId = entry.randomId,
                                caption = entry.text,
                                entities = entities,
                                replyToMsgId = entry.replyToMsgId,
                                topMsgId = entry.replyToTopId,
                            ),
                            "messages.sendMedia",
                        )
                    }
                    is ChatMediaPayload.Existing -> {
                        val media = buildExistingMedia(payload)
                        try {
                            bridge.rpc(
                                ChatMediaFunctions.messagesSendMedia(
                                    peer = peer,
                                    media = media,
                                    randomId = entry.randomId,
                                    caption = entry.text,
                                    entities = entities,
                                    replyToMsgId = entry.replyToMsgId,
                                    topMsgId = entry.replyToTopId,
                                ),
                                "messages.sendMedia",
                            )
                        } catch (e: ChatRpcException) {
                            if (!e.rpcMessage.contains("FILE_REFERENCE_EXPIRED", ignoreCase = true)) throw e
                            // Refetch SATU kali dari pesan asal di SQLite lokal.
                            val fresh = refetchExistingMedia(accountId, payload)
                                ?: throw ChatMediaSendException("Referensi file kedaluwarsa")
                            bridge.rpc(
                                ChatMediaFunctions.messagesSendMedia(
                                    peer = peer,
                                    media = fresh,
                                    randomId = entry.randomId,
                                    caption = entry.text,
                                    entities = entities,
                                    replyToMsgId = entry.replyToMsgId,
                                    topMsgId = entry.replyToTopId,
                                ),
                                "messages.sendMedia",
                            )
                        }
                    }
                }
            } else {
                val items = ArrayList<ChatSingleMedia>(rows.size)
                for ((index, row) in rows.withIndex()) {
                    val payload = ChatMediaPayload.decode(row.payloadJson) as? ChatMediaPayload.UploadSingle
                        ?: throw ChatMediaSendException("Payload album rusak")
                    val media = buildUploadedMedia(engine, row, payload)
                    items.add(
                        ChatSingleMedia(
                            media = media,
                            randomId = deriveAlbumRandomId(entry.randomId, index),
                            message = if (index == 0) entry.text else "",
                            entities = if (index == 0) entities else emptyList(),
                        ),
                    )
                }
                bridge.rpc(
                    ChatMediaFunctions.messagesSendMultiMedia(
                        peer = peer,
                        items = items,
                        replyToMsgId = entry.replyToMsgId,
                        topMsgId = entry.replyToTopId,
                    ),
                    "messages.sendMultiMedia",
                )
            }
            finishSent(accountId, entry, raw)
        } catch (e: ChatMediaSendException) {
            if (e.retryAfterEpochMs > 0L) {
                store.updateOutboxState(
                    accountId, entry.localId, ChatOutboxStates.PENDING,
                    failReason = e.reason,
                    retryAfterEpochMs = e.retryAfterEpochMs,
                )
            } else {
                store.updateOutboxState(
                    accountId, entry.localId, ChatOutboxStates.FAILED,
                    failReason = e.reason,
                )
            }
        } catch (e: ChatRpcException) {
            failFromRpc(accountId, entry, e)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            store.updateOutboxState(
                accountId, entry.localId, ChatOutboxStates.FAILED,
                failReason = e.message ?: "Kirim media gagal",
            )
        }
        refreshOutboxSnapshot()
    }

    private suspend fun buildUploadedMedia(
        engine: ChatMediaEngine,
        row: ChatMediaTransferRow,
        payload: ChatMediaPayload.UploadSingle,
    ): ChatInputMedia {
        val outcome = engine.upload(
            transferId = row.transferId,
            source = File(payload.localPath),
            displayName = payload.displayName,
            peerKey = row.peerKey,
            localOutboxId = row.localOutboxId,
            payloadJson = row.payloadJson,
        )
        return when (outcome) {
            is ChatUploadOutcome.Done -> {
                val inputFile: ChatInputFile = outcome.inputFile
                if (payload.isPhoto) {
                    ChatInputMedia.UploadedPhoto(inputFile, spoiler = payload.spoiler)
                } else {
                    ChatInputMedia.UploadedDocument(
                        file = inputFile,
                        mimeType = payload.mimeType.ifBlank { "application/octet-stream" },
                        attributes = buildDocumentAttrs(payload),
                        forceFile = payload.forceFile,
                        spoiler = payload.spoiler,
                    )
                }
            }
            ChatUploadOutcome.Locked -> throw ChatMediaSendException("Gate tulis chat tertutup")
            is ChatUploadOutcome.Failed -> throw ChatMediaSendException(outcome.reason, outcome.retryAfterEpochMs)
        }
    }

    private fun buildDocumentAttrs(payload: ChatMediaPayload.UploadSingle): List<ByteArray> {
        val attrs = ArrayList<ByteArray>()
        attrs += ChatDocAttrs.filename(payload.displayName)
        if (payload.voice) {
            val waveform = payload.waveformB64.takeIf { it.isNotBlank() }?.let { encoded ->
                runCatching { Base64.getDecoder().decode(encoded) }.getOrNull()
            }
            attrs += ChatDocAttrs.audio(
                durationSec = payload.durationSec.toInt(),
                voice = true,
                waveform = waveform,
            )
        } else if (payload.mimeType.startsWith("video/") && payload.durationSec > 0.0) {
            attrs += ChatDocAttrs.video(
                durationSec = payload.durationSec,
                width = payload.width,
                height = payload.height,
                roundMessage = payload.roundMessage,
            )
        } else if (payload.width > 0 && payload.height > 0) {
            attrs += ChatDocAttrs.imageSize(payload.width, payload.height)
        }
        if (payload.mimeType == "image/gif") {
            attrs += ChatDocAttrs.animated()
        }
        return attrs
    }

    private fun buildExistingMedia(payload: ChatMediaPayload.Existing): ChatInputMedia {
        val ref = runCatching { Base64.getDecoder().decode(payload.fileRefB64) }.getOrNull()
            ?: throw ChatMediaSendException("Referensi file rusak")
        return if (payload.isPhoto) {
            ChatInputMedia.ExistingPhoto(payload.id, payload.accessHash, ref, spoiler = payload.spoiler)
        } else {
            ChatInputMedia.ExistingDocument(payload.id, payload.accessHash, ref, spoiler = payload.spoiler)
        }
    }

    private fun refetchExistingMedia(accountId: String, payload: ChatMediaPayload.Existing): ChatInputMedia? {
        if (payload.sourcePeerKey.isBlank() || payload.sourceMsgId <= 0) return null
        val row = store.loadMessage(accountId, payload.sourcePeerKey, payload.sourceMsgId) ?: return null
        val fresh = if (payload.isPhoto) {
            val id = row.photoId ?: return null
            val access = row.photoAccessHash ?: return null
            val refB64 = row.photoFileRefB64?.takeIf { it.isNotBlank() } ?: return null
            payload.copy(id = id, accessHash = access, fileRefB64 = refB64)
        } else {
            val id = row.docId ?: return null
            val access = row.docAccessHash ?: return null
            val refB64 = row.docFileRefB64?.takeIf { it.isNotBlank() } ?: return null
            payload.copy(id = id, accessHash = access, fileRefB64 = refB64)
        }
        return runCatching { buildExistingMedia(fresh) }.getOrNull()
    }

    /** random_id album deterministik dari random_id entri (idempoten antar-retry). */
    private fun deriveAlbumRandomId(base: Long, index: Int): Long {
        var z = base + (index.toLong() + 1L) * -7046029254386353131L
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        z = z xor (z ushr 31)
        return (z and Long.MAX_VALUE).takeIf { it != 0L } ?: (index.toLong() + 1L)
    }

    // ------------------------------------------------------------------
    // Stage 4: enqueue media (gate fail-closed, payload persisten)
    // ------------------------------------------------------------------

    fun enqueueMediaUpload(
        peerKey: String,
        payload: ChatMediaPayload.UploadSingle,
        caption: String = "",
        entities: List<ChatEntityInfo> = emptyList(),
        topicId: Int = 0,
        replyToMsgId: Int = 0,
        replyToTopId: Int = 0,
    ): ChatWriteResult {
        if (mediaEngine == null) return ChatWriteResult.Failed("Mesin media tidak tersedia")
        return enqueueMediaInternal(
            peerKey = peerKey,
            caption = caption,
            entities = entities,
            topicId = topicId,
            replyToMsgId = replyToMsgId,
            replyToTopId = replyToTopId,
            transfers = listOf(
                "up-PLACEHOLDER" to payload,
            ),
        )
    }

    fun enqueueMediaAlbum(
        peerKey: String,
        items: List<ChatMediaPayload.UploadSingle>,
        caption: String = "",
        entities: List<ChatEntityInfo> = emptyList(),
        topicId: Int = 0,
        replyToMsgId: Int = 0,
        replyToTopId: Int = 0,
    ): ChatWriteResult {
        if (mediaEngine == null) return ChatWriteResult.Failed("Mesin media tidak tersedia")
        if (items.isEmpty()) return ChatWriteResult.Failed("Album kosong")
        if (items.size == 1) {
            return enqueueMediaUpload(peerKey, items[0], caption, entities, topicId, replyToMsgId, replyToTopId)
        }
        return enqueueMediaInternal(
            peerKey = peerKey,
            caption = caption,
            entities = entities,
            topicId = topicId,
            replyToMsgId = replyToMsgId,
            replyToTopId = replyToTopId,
            transfers = items.mapIndexed { index, item -> "up-PLACEHOLDER-" + "%02d".format(index) to item },
        )
    }

    fun enqueueExistingMedia(
        peerKey: String,
        payload: ChatMediaPayload.Existing,
        caption: String = "",
        entities: List<ChatEntityInfo> = emptyList(),
        topicId: Int = 0,
        replyToMsgId: Int = 0,
        replyToTopId: Int = 0,
    ): ChatWriteResult {
        if (mediaEngine == null) return ChatWriteResult.Failed("Mesin media tidak tersedia")
        return enqueueMediaInternal(
            peerKey = peerKey,
            caption = caption,
            entities = entities,
            topicId = topicId,
            replyToMsgId = replyToMsgId,
            replyToTopId = replyToTopId,
            transfers = listOf("ex-PLACEHOLDER" to payload),
        )
    }

    private fun enqueueMediaInternal(
        peerKey: String,
        caption: String,
        entities: List<ChatEntityInfo>,
        topicId: Int,
        replyToMsgId: Int,
        replyToTopId: Int,
        transfers: List<Pair<String, ChatMediaPayload>>,
    ): ChatWriteResult {
        if (!isWriteUnlocked()) return ChatWriteResult.Locked
        val accountId = accountIdProvider() ?: return ChatWriteResult.Failed("Tidak ada akun aktif")
        if (resolvePeer(accountId, peerKey) == null) {
            return ChatWriteResult.Failed("Peer tidak ditemukan di cache lokal")
        }
        val localId = store.nextOutboxLocalId(accountId)
        val entry = ChatOutboxEntry(
            localId = localId,
            peerKey = peerKey,
            topicId = topicId,
            replyToMsgId = replyToMsgId,
            replyToTopId = replyToTopId,
            text = caption.trim(),
            entitiesJson = ChatJson.entitiesToJson(entities),
            randomId = (random.nextLong() and Long.MAX_VALUE).takeIf { it != 0L } ?: 1L,
            createdEpochMs = System.currentTimeMillis(),
        )
        store.enqueueOutbox(accountId, entry)
        val now = System.currentTimeMillis()
        for ((templateId, payload) in transfers) {
            val transferId = templateId.replace("PLACEHOLDER", localId.toString().removePrefix("-"))
            store.upsertMediaTransfer(
                accountId,
                ChatMediaTransferRow(
                    transferId = transferId,
                    direction = ChatMediaDirection.UPLOAD,
                    peerKey = peerKey,
                    localOutboxId = localId,
                    tempPath = (payload as? ChatMediaPayload.UploadSingle)?.localPath ?: "",
                    mimeType = (payload as? ChatMediaPayload.UploadSingle)?.mimeType ?: "",
                    status = ChatMediaTransferStatus.QUEUED,
                    updatedAt = now,
                    payloadJson = payload.encode(),
                ),
            )
        }
        refreshOutboxSnapshot()
        scope.launch { dispatchPending() }
        return ChatWriteResult.Queued(localId)
    }

    /** Kirim ulang baris FAILED dengan random_id yang sama persis. */
    fun retryOutbox(localId: Long) {
        if (!isWriteUnlocked()) return
        val accountId = accountIdProvider() ?: return
        store.updateOutboxState(
            accountId, localId, ChatOutboxStates.PENDING,
            failReason = "", retryAfterEpochMs = 0L,
        )
        refreshOutboxSnapshot()
        scope.launch { dispatchPending() }
    }

    fun discardOutbox(localId: Long) {
        val accountId = accountIdProvider() ?: return
        store.deleteOutbox(accountId, localId)
        refreshOutboxSnapshot()
    }

    private fun refreshOutboxSnapshot() {
        val accountId = accountIdProvider()
        if (accountId == null) {
            _outboxSnapshot.value = emptyList()
            return
        }
        val merged = (store.outboxPending(accountId) + store.outboxFailed(accountId))
            .sortedBy { it.createdEpochMs }
        _outboxSnapshot.value = merged
    }

    // ------------------------------------------------------------------
    // Edit / delete / pin
    // ------------------------------------------------------------------

    suspend fun editMessage(
        peerKey: String,
        msgId: Int,
        newText: String,
        entities: List<ChatEntityInfo> = emptyList(),
    ): ChatWriteResult {
        if (!isWriteUnlocked()) return ChatWriteResult.Locked
        val accountId = accountIdProvider() ?: return ChatWriteResult.Failed("Tidak ada akun aktif")
        val peer = resolvePeer(accountId, peerKey)
            ?: return ChatWriteResult.Failed("Peer tidak ditemukan di cache lokal")
        val trimmed = newText.trim()
        if (trimmed.isBlank()) return ChatWriteResult.Failed("Pesan kosong")
        return try {
            val entityBytes = if (entities.isEmpty()) null
                else ChatTlFunctions.serializeEntities(entities, trimmed.length)
            val fn = ApiFunctions.messagesEditMessage(
                peer = peer,
                id = msgId,
                message = trimmed,
                entities = entityBytes,
            )
            val raw = bridge.rpc(fn, "messages.editMessage")
            val envelope = runCatching { ChatTlDecoder.decodeUpdatesFrame(raw) }.getOrNull()
            if (envelope != null) {
                store.inTransaction {
                    store.applyChatUpdatesInCurrentTransaction(
                        accountId, envelope.updates, envelope.users, envelope.groups,
                    )
                }
            }
            ChatWriteResult.Done
        } catch (e: Exception) {
            rpcFailedReason(e)
        }
    }

    suspend fun deleteMessages(peerKey: String, ids: List<Int>, revoke: Boolean = true): ChatWriteResult {
        if (!isWriteUnlocked()) return ChatWriteResult.Locked
        val accountId = accountIdProvider() ?: return ChatWriteResult.Failed("Tidak ada akun aktif")
        if (ids.isEmpty()) return ChatWriteResult.Failed("Tidak ada pesan dipilih")
        val ref = ChatPeerRef.of(peerKey) ?: return ChatWriteResult.Failed("Peer tidak valid")
        val accessHash = store.loadAccessHash(accountId, peerKey)
        return try {
            if (ref.kind == TgPeerKind.CHANNEL) {
                val channel = ref.toInputChannel(accessHash)
                bridge.rpc(ApiFunctions.channelsDeleteMessages(channel, ids), "channels.deleteMessages")
            } else {
                bridge.rpc(ApiFunctions.messagesDeleteMessages(ids, revoke), "messages.deleteMessages")
            }
            // Optimis lokal juga lewat updateDeleteMessages server; tambal
            // langsung agar UI konsisten sebelum frame tiba.
            store.inTransaction {
                for (id in ids) {
                    store.markMessageDeleted(accountId, peerKey, id)
                }
            }
            ChatWriteResult.Done
        } catch (e: Exception) {
            rpcFailedReason(e)
        }
    }

    suspend fun setPinnedMessage(peerKey: String, msgId: Int, pinned: Boolean): ChatWriteResult {
        if (!isWriteUnlocked()) return ChatWriteResult.Locked
        val accountId = accountIdProvider() ?: return ChatWriteResult.Failed("Tidak ada akun aktif")
        val peer = resolvePeer(accountId, peerKey)
            ?: return ChatWriteResult.Failed("Peer tidak ditemukan di cache lokal")
        return try {
            bridge.rpc(
                ChatTlFunctions.messagesUpdatePinnedMessage(peer, msgId, unpin = !pinned),
                "messages.updatePinnedMessage",
            )
            store.applyPinState(accountId, peerKey, if (pinned) msgId else 0)
            ChatWriteResult.Done
        } catch (e: Exception) {
            rpcFailedReason(e)
        }
    }

    suspend fun toggleDialogPin(peerKey: String, pinned: Boolean): ChatWriteResult {
        if (!isWriteUnlocked()) return ChatWriteResult.Locked
        val accountId = accountIdProvider() ?: return ChatWriteResult.Failed("Tidak ada akun aktif")
        val peer = resolvePeer(accountId, peerKey)
            ?: return ChatWriteResult.Failed("Peer tidak ditemukan di cache lokal")
        return try {
            bridge.rpc(ChatTlFunctions.messagesToggleDialogPin(peer, pinned), "messages.toggleDialogPin")
            ChatWriteResult.Done
        } catch (e: Exception) {
            rpcFailedReason(e)
        }
    }

    // ------------------------------------------------------------------
    // Forward (ketentuan Stage 3: tanpa kutipan; drop author/caption)
    // ------------------------------------------------------------------

    suspend fun forwardMessages(
        fromPeerKey: String,
        ids: List<Int>,
        toPeerKey: String,
        dropAuthor: Boolean = true,
        dropMediaCaptions: Boolean = false,
        topMsgId: Int? = null,
    ): ChatWriteResult {
        if (!isWriteUnlocked()) return ChatWriteResult.Locked
        val accountId = accountIdProvider() ?: return ChatWriteResult.Failed("Tidak ada akun aktif")
        if (ids.isEmpty()) return ChatWriteResult.Failed("Tidak ada pesan dipilih")
        val fromPeer = resolvePeer(accountId, fromPeerKey)
            ?: return ChatWriteResult.Failed("Peer asal tidak ditemukan")
        val toPeer = resolvePeer(accountId, toPeerKey)
            ?: return ChatWriteResult.Failed("Peer tujuan tidak ditemukan")
        val randomIds = ids.map { (random.nextLong() and Long.MAX_VALUE).takeIf { it != 0L } ?: 1L }
        return try {
            val fn = ApiFunctions.messagesForwardMessages(
                fromPeer = fromPeer,
                ids = ids,
                randomIds = randomIds,
                toPeer = toPeer,
                dropAuthor = dropAuthor,
                dropMediaCaptions = dropMediaCaptions,
                topMsgId = topMsgId,
            )
            val raw = bridge.rpc(fn, "messages.forwardMessages")
            val envelope = runCatching { ChatTlDecoder.decodeUpdatesFrame(raw) }.getOrNull()
            if (envelope != null) {
                store.inTransaction {
                    store.applyChatUpdatesInCurrentTransaction(
                        accountId, envelope.updates, envelope.users, envelope.groups,
                    )
                }
            }
            ChatWriteResult.Done
        } catch (e: Exception) {
            rpcFailedReason(e)
        }
    }

    // ------------------------------------------------------------------
    // Reaksi, polling, bot
    // ------------------------------------------------------------------

    /** Toggle reaksi emoji. Kosongkan emoticons untuk melepas reaksi saya. */
    suspend fun sendReaction(
        peerKey: String,
        msgId: Int,
        emoticons: List<String>,
    ): ChatWriteResult {
        if (!isWriteUnlocked()) return ChatWriteResult.Locked
        val accountId = accountIdProvider() ?: return ChatWriteResult.Failed("Tidak ada akun aktif")
        val peer = resolvePeer(accountId, peerKey)
            ?: return ChatWriteResult.Failed("Peer tidak ditemukan di cache lokal")
        return try {
            bridge.rpc(
                ChatTlFunctions.messagesSendReaction(peer, msgId, emoticons = emoticons),
                "messages.sendReaction",
            )
            // Update server (updateMessageReactions) akan mengoreksi; tambal
            // optimis di sini agar UI langsung responsif.
            val row = store.loadMessage(accountId, peerKey, msgId)
            if (row != null) {
                val current = ChatJson.reactionsFromJson(row.reactionsJson)
                val updated = current.toMutableList()
                for (emo in emoticons) {
                    val idx = updated.indexOfFirst { it.label == emo }
                    if (idx >= 0) {
                        val item = updated[idx]
                        updated[idx] = item.copy(
                            count = (item.count - 1).coerceAtLeast(0),
                            chosen = false,
                        )
                        if (updated[idx].count <= 0) updated.removeAt(idx)
                    } else {
                        updated.add(ChatReactionCount(emo, 1, true))
                    }
                }
                store.applyReactions(accountId, peerKey, msgId, updated)
            }
            ChatWriteResult.Done
        } catch (e: Exception) {
            rpcFailedReason(e)
        }
    }

    suspend fun loadAvailableReactions(): List<String> {
        if (!isWriteUnlocked()) return FALLBACK_REACTIONS
        return try {
            val raw = bridge.rpc(
                ChatTlFunctions.messagesGetAvailableReactions(0), "messages.getAvailableReactions",
            )
            val list = ChatTlDecoder.decodeAvailableReactionEmoticons(TlReader(raw))
            if (list.isEmpty()) FALLBACK_REACTIONS else list
        } catch (e: Exception) {
            FALLBACK_REACTIONS
        }
    }

    suspend fun sendVote(peerKey: String, msgId: Int, optionsB64: List<String>): ChatWriteResult {
        if (!isWriteUnlocked()) return ChatWriteResult.Locked
        val accountId = accountIdProvider() ?: return ChatWriteResult.Failed("Tidak ada akun aktif")
        val peer = resolvePeer(accountId, peerKey)
            ?: return ChatWriteResult.Failed("Peer tidak ditemukan di cache lokal")
        return try {
            val raw = bridge.rpc(
                ChatTlFunctions.messagesSendVote(peer, msgId, optionsB64), "messages.sendVote",
            )
            val envelope = runCatching { ChatTlDecoder.decodeUpdatesFrame(raw) }.getOrNull()
            if (envelope != null) {
                store.inTransaction {
                    store.applyChatUpdatesInCurrentTransaction(
                        accountId, envelope.updates, envelope.users, envelope.groups,
                    )
                }
            }
            ChatWriteResult.Done
        } catch (e: Exception) {
            rpcFailedReason(e)
        }
    }

    suspend fun refreshPollResults(peerKey: String, msgId: Int, pollHash: Long): ChatWriteResult {
        if (!isWriteUnlocked()) return ChatWriteResult.Locked
        val accountId = accountIdProvider() ?: return ChatWriteResult.Failed("Tidak ada akun aktif")
        val peer = resolvePeer(accountId, peerKey)
            ?: return ChatWriteResult.Failed("Peer tidak ditemukan di cache lokal")
        return try {
            bridge.rpc(
                ChatTlFunctions.messagesGetPollResults(peer, msgId, pollHash),
                "messages.getPollResults",
            )
            ChatWriteResult.Done
        } catch (e: Exception) {
            rpcFailedReason(e)
        }
    }

    /** Jawaban callback bot: toast/alert/url — dipetakan jujur ke banner UI. */
    suspend fun getBotCallbackAnswer(
        peerKey: String,
        msgId: Int,
        dataB64: String,
    ): ChatWriteResult {
        if (!isWriteUnlocked()) return ChatWriteResult.Locked
        val accountId = accountIdProvider() ?: return ChatWriteResult.Failed("Tidak ada akun aktif")
        val peer = resolvePeer(accountId, peerKey)
            ?: return ChatWriteResult.Failed("Peer tidak ditemukan di cache lokal")
        val data = runCatching { java.util.Base64.getDecoder().decode(dataB64) }
            .getOrDefault(ByteArray(0))
        return try {
            val raw = bridge.rpc(
                ChatTlFunctions.messagesGetBotCallbackAnswer(peer, msgId, data),
                "messages.getBotCallbackAnswer",
            )
            val answer = ChatTlDecoder.decodeBotCallbackAnswer(TlReader(raw))
            ChatWriteResult.Answered(answer.message, answer.alert, answer.url)
        } catch (e: Exception) {
            rpcFailedReason(e)
        }
    }

    /** Muat command bot (users.getFullUser) lalu cache lokal; dipakai popup `/`. */
    suspend fun loadBotCommands(botPeerKey: String): ChatWriteResult {
        if (!isWriteUnlocked()) return ChatWriteResult.Locked
        val accountId = accountIdProvider() ?: return ChatWriteResult.Failed("Tidak ada akun aktif")
        val ref = ChatPeerRef.of(botPeerKey)
            ?: return ChatWriteResult.Failed("Bot tidak valid")
        if (ref.kind != TgPeerKind.USER) return ChatWriteResult.Failed("Bukan peer user")
        val accessHash = store.loadAccessHash(accountId, botPeerKey)
        if (accessHash == null && ref.id.toString() != accountId) {
            return ChatWriteResult.Failed("Bot tidak ditemukan di cache lokal")
        }
        val inputUser = InputUser(ref.id, accessHash ?: 0L)
        return try {
            val raw = bridge.rpc(ApiFunctions.usersGetFullUser(inputUser), "users.getFullUser")
            val commands = ChatTlDecoder.decodeBotCommands(TlReader(raw))
            store.saveBotCommands(accountId, botPeerKey, commands)
            ChatWriteResult.Done
        } catch (e: Exception) {
            rpcFailedReason(e)
        }
    }

    fun cachedBotCommands(botPeerKey: String): List<Pair<String, String>> {
        val accountId = accountIdProvider() ?: return emptyList()
        return store.loadBotCommands(accountId, botPeerKey)
    }

    // ------------------------------------------------------------------
    // Read receipts normal + typing (ToS-safe semantics)
    // ------------------------------------------------------------------

    suspend fun markReadHistory(peerKey: String, maxId: Int, topMsgId: Int = 0): ChatWriteResult {
        if (!isWriteUnlocked()) return ChatWriteResult.Locked
        val accountId = accountIdProvider() ?: return ChatWriteResult.Failed("Tidak ada akun aktif")
        val ref = ChatPeerRef.of(peerKey) ?: return ChatWriteResult.Failed("Peer tidak valid")
        val accessHash = store.loadAccessHash(accountId, peerKey)
        return try {
            if (ref.kind == TgPeerKind.CHANNEL) {
                bridge.rpc(
                    ChatTlFunctions.channelsReadHistory(ref.toInputChannel(accessHash), maxId),
                    "channels.readHistory",
                )
            } else {
                val peer = resolvePeer(accountId, peerKey)
                    ?: return ChatWriteResult.Failed("Peer tidak ditemukan di cache lokal")
                // Tetap kirim readHistory walau topMsgId ada: topik dibaca
                // lewat updateReadHistoryInbox biasa di sisi server.
                bridge.rpc(ChatTlFunctions.messagesReadHistory(peer, maxId), "messages.readHistory")
            }
            ChatWriteResult.Done
        } catch (e: Exception) {
            rpcFailedReason(e)
        }
    }

    suspend fun markReadMentions(peerKey: String, topMsgId: Int = 0): ChatWriteResult {
        if (!isWriteUnlocked()) return ChatWriteResult.Locked
        val accountId = accountIdProvider() ?: return ChatWriteResult.Failed("Tidak ada akun aktif")
        val peer = resolvePeer(accountId, peerKey)
            ?: return ChatWriteResult.Failed("Peer tidak ditemukan di cache lokal")
        return try {
            bridge.rpc(
                ChatTlFunctions.messagesReadMentions(peer, topMsgId), "messages.readMentions",
            )
            ChatWriteResult.Done
        } catch (e: Exception) {
            rpcFailedReason(e)
        }
    }

    suspend fun markReadReactions(peerKey: String, topMsgId: Int = 0): ChatWriteResult {
        if (!isWriteUnlocked()) return ChatWriteResult.Locked
        val accountId = accountIdProvider() ?: return ChatWriteResult.Failed("Tidak ada akun aktif")
        val peer = resolvePeer(accountId, peerKey)
            ?: return ChatWriteResult.Failed("Peer tidak ditemukan di cache lokal")
        return try {
            bridge.rpc(
                ChatTlFunctions.messagesReadReactions(peer, topMsgId), "messages.readReactions",
            )
            ChatWriteResult.Done
        } catch (e: Exception) {
            rpcFailedReason(e)
        }
    }

    /**
     * Indikator mengetik: kirim sekali, segarkan tiap 4 detik, berhenti
     * otomatis setelah 5 detik tanpa pemanggilan baru (debounce pemanggil).
     */
    fun notifyTyping(peerKey: String, topMsgId: Int = 0) {
        if (!isWriteUnlocked()) return
        val key = "$peerKey#$topMsgId"
        val now = System.currentTimeMillis()
        if (key == typingKey && typingJob?.isActive == true) {
            // Cukup perpanjang: job loop membaca ulang state.
            typingExtendUntil = now + TYPING_TTL_MS
            return
        }
        typingKey = key
        typingExtendUntil = now + TYPING_TTL_MS
        typingJob?.cancel()
        typingJob = scope.launch {
            val accountId = accountIdProvider() ?: return@launch
            val peer = resolvePeer(accountId, peerKey) ?: return@launch
            while (true) {
                if (!isWriteUnlocked()) break
                runCatching {
                    bridge.rpc(
                        ChatTlFunctions.messagesSetTyping(peer, topMsgId, typing = true),
                        "messages.setTyping",
                    )
                }
                if (System.currentTimeMillis() >= typingExtendUntil) break
                delay(TYPING_INTERVAL_MS)
            }
            runCatching {
                bridge.rpc(
                    ChatTlFunctions.messagesSetTyping(peer, topMsgId, typing = false),
                    "messages.setTyping",
                )
            }
        }
    }

    @Volatile
    private var typingExtendUntil: Long = 0L

    fun refreshSnapshot() = refreshOutboxSnapshot()

    fun close() {
        typingJob?.cancel()
    }

    companion object {
        /** Set aman bila getAvailableReactions gagal/kosong. */
        val FALLBACK_REACTIONS: List<String> = listOf(
            "👍", "👎", "❤️", "🔥", "🥰", "👏", "😄", "🤔", "😲", "😡", "🎉", "💯",
        )
        private const val TYPING_INTERVAL_MS = 4_000L
        private const val TYPING_TTL_MS = 5_000L

        @Suppress("unused")
        private fun unusedImportGuard() {
            // StateFlow update dipakai di tempat lain file ini (snapshot).
            MutableStateFlow<List<ChatOutboxEntry>>(emptyList()).update { it }
        }
    }
}
