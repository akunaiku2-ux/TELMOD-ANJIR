/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.chat

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import vaultline.model.FileCategory
import vaultline.model.FileItem
import vaultline.model.FilePartRecord
import vaultline.tl.ApiFunctions
import vaultline.tl.ChatPeerRef
import vaultline.tl.ChatTlDecoder
import vaultline.tl.InputPeer
import vaultline.tl.TgPeerKind
import vaultline.tl.TlReader
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID

enum class ChatSaveMode {
    LOCAL_INDEX_ONLY,
    FORWARD_TO_STORAGE,
}

data class ChatSavedRef(val peerKey: String, val msgId: Int)

data class ChatSaveResult(
    val source: ChatSavedRef,
    val itemId: String,
    val alreadySaved: Boolean = false,
    val forwarded: Boolean = false,
)

data class ChatBatchSaveResult(
    val saved: List<ChatSaveResult> = emptyList(),
    val failures: Map<ChatSavedRef, String> = emptyMap(),
)

data class ChatAutoSaveReport(
    val savedCount: Int = 0,
    val scannedCount: Int = 0,
    val deferredForwardCount: Int = 0,
    val failures: Map<ChatSavedRef, String> = emptyMap(),
)

sealed class ChatSaveException(message: String) : Exception(message) {
    data object DriveLocked : ChatSaveException("DriveWriteGate terkunci — forward ditolak")
    data object NotMedia : ChatSaveException("Pesan ini tidak punya media yang bisa disimpan")
    data object MissingDocument : ChatSaveException("Dokumen pesan tidak lengkap")
    data object MissingAccessHash : ChatSaveException("Access hash peer belum tersedia")
    data object NoStorageChannel : ChatSaveException("Channel penyimpanan Vaultline belum dipilih")
    data class FloodWait(val seconds: Int) : ChatSaveException("FLOOD_WAIT_$seconds")
    data class RpcFailed(val rpcMessage: String) : ChatSaveException(rpcMessage)
}

/**
 * Simpan ke Vaultline dua mode.
 *
 * Mode 1 (default) hanya menulis indeks katalog lokal: nol byte jaringan,
 * tetap jalan saat DriveWriteGate terkunci. Mode 2 adalah satu-satunya
 * tulisan Telegram di Stage 2 — `messages.forwardMessages(drop_author=true)`
 * ke channel penyimpanan Vaultline terpilih — dan hanya jalan bila DriveWriteGate terbuka saat itu
 * juga. Penolakan forward tidak pernah diam-diam menjadi indeks lokal.
 */
class ChatSaveService(
    private val store: ChatStore,
    private val bridge: ChatBridge,
    private val accountIdProvider: () -> String?,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val random: SecureRandom = SecureRandom(),
) {
    private val mutex = Mutex()

    suspend fun save(
        peerKey: String,
        msgId: Int,
        mode: ChatSaveMode = ChatSaveMode.LOCAL_INDEX_ONLY,
        targetFolderId: String? = null,
    ): ChatSaveResult = mutex.withLock {
        val accountId = requireAccount()
        val row = store.loadMessage(accountId, peerKey, msgId)
            ?: throw ChatSaveException.RpcFailed("Pesan tidak ditemukan di cache lokal")
        saveRowLocked(accountId, row, mode, targetFolderId)
    }

    suspend fun saveBatch(
        refs: List<ChatSavedRef>,
        mode: ChatSaveMode = ChatSaveMode.LOCAL_INDEX_ONLY,
        targetFolderId: String? = null,
    ): ChatBatchSaveResult = mutex.withLock {
        val accountId = requireAccount()
        val saved = ArrayList<ChatSaveResult>()
        val failures = LinkedHashMap<ChatSavedRef, String>()
        for (ref in refs) {
            try {
                val row = store.loadMessage(accountId, ref.peerKey, ref.msgId)
                    ?: throw ChatSaveException.RpcFailed("Pesan tidak ditemukan di cache lokal")
                saved.add(saveRowLocked(accountId, row, mode, targetFolderId))
            } catch (e: CancellationException) {
                throw e
            } catch (e: ChatSaveException) {
                failures[ref] = e.message ?: "Gagal menyimpan"
                if (e is ChatSaveException.DriveLocked || e is ChatSaveException.FloodWait) break
            } catch (e: Throwable) {
                failures[ref] = safeMessage(e)
            }
        }
        ChatBatchSaveResult(saved, failures)
    }

    suspend fun runAutoSave(accountId: String): ChatAutoSaveReport = mutex.withLock {
        val rules = store.loadAutoSaveRules(accountId)
        if (rules.isEmpty()) return ChatAutoSaveReport()
        var savedCount = 0
        var scannedCount = 0
        var deferred = 0
        val failures = LinkedHashMap<ChatSavedRef, String>()
        for (rule in rules) {
            val allowed = rule.mediaTypes.lowercase()
                .split(',', ' ', ';')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
            var cursor = rule.lastIndexedMsgId
            var batches = 0
            while (batches++ < MAX_AUTO_SAVE_BATCHES) {
                val rows = store.loadMessagesAfter(accountId, rule.peerKey, cursor, rule.topicId, 200)
                if (rows.isEmpty()) break
                var progressed = false
                for (row in rows) {
                    scannedCount++
                    val ref = ChatSavedRef(row.peerKey, row.msgId)
                    if (row.mediaKind.lowercase() !in allowed) {
                        store.advanceAutoSaveCursor(accountId, rule.peerKey, rule.topicId, row.msgId, false)
                        cursor = row.msgId
                        progressed = true
                        continue
                    }
                    try {
                        val mode = if (rule.mode.equals("FORWARD_IF_DRIVE_UNLOCKED", ignoreCase = true)) {
                            ChatSaveMode.FORWARD_TO_STORAGE
                        } else {
                            ChatSaveMode.LOCAL_INDEX_ONLY
                        }
                        val result = saveRowLocked(accountId, row, mode, rule.targetFolderId)
                        if (!result.alreadySaved) savedCount++
                        store.advanceAutoSaveCursor(
                            accountId, rule.peerKey, rule.topicId, row.msgId, !result.alreadySaved,
                        )
                        cursor = row.msgId
                        progressed = true
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: ChatSaveException.DriveLocked) {
                        // Mode forward yang ditolak gate tidak pernah fallback ke indeks lokal.
                        deferred++
                        return ChatAutoSaveReport(savedCount, scannedCount, deferred, failures)
                    } catch (e: ChatSaveException.FloodWait) {
                        failures[ref] = e.message ?: "FLOOD_WAIT"
                        return ChatAutoSaveReport(savedCount, scannedCount, deferred, failures)
                    } catch (e: ChatSaveException) {
                        failures[ref] = e.message ?: "Gagal auto-save"
                        break
                    } catch (e: Throwable) {
                        failures[ref] = safeMessage(e)
                        break
                    }
                }
                if (!progressed) break
            }
        }
        ChatAutoSaveReport(savedCount, scannedCount, deferred, failures)
    }

    private fun requireAccount(): String =
        accountIdProvider()?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw ChatSaveException.RpcFailed("Belum masuk ke akun Telegram")

    private suspend fun saveRowLocked(
        accountId: String,
        row: ChatMessageRow,
        mode: ChatSaveMode,
        targetFolderId: String?,
    ): ChatSaveResult {
        val source = ChatSavedRef(row.peerKey, row.msgId)
        val existingRef = row.savedToVaultlineRef?.takeIf { it.isNotBlank() }
        if (existingRef != null && mode == ChatSaveMode.LOCAL_INDEX_ONLY) {
            return ChatSaveResult(source, existingRef, alreadySaved = true)
        }
        return when (mode) {
            ChatSaveMode.LOCAL_INDEX_ONLY -> {
                val itemId = indexLocalLocked(accountId, row, targetFolderId)
                ChatSaveResult(source, itemId, alreadySaved = existingRef != null)
            }
            ChatSaveMode.FORWARD_TO_STORAGE -> forwardLocked(accountId, row, targetFolderId)
        }
    }

    private suspend fun indexLocalLocked(
        accountId: String,
        row: ChatMessageRow,
        targetFolderId: String?,
    ): String {
        val modifiedMs = if (row.date > 0) row.date * 1000L else clockMs()
        val parentId = targetFolderId?.takeIf { isUuid(it) }
        val itemId = deterministicId(accountId, row)
        if (row.docId != null && row.docAccessHash != null) {
            val ref = ChatPeerRef.of(row.peerKey)
                ?: throw ChatSaveException.RpcFailed("Peer pesan tidak valid")
            val name = chatFileName(row)
            val item = FileItem(
                id = itemId,
                parentId = parentId,
                name = name,
                isFolder = false,
                mimeType = row.docMime?.takeIf { it.isNotBlank() } ?: mimeFromName(name, row.mediaKind),
                category = categoryFor(row),
                sizeBytes = row.docSize.coerceAtLeast(0L),
                modifiedMs = modifiedMs,
                createdMs = modifiedMs,
                sourceOrigin = "chat-save-local",
            )
            val part = FilePartRecord(
                fileId = itemId,
                partNo = 0,
                channelId = ref.id,
                messageId = row.msgId,
                tgDocId = row.docId,
                tgAccessHash = row.docAccessHash,
                tgDcId = row.docDcId.takeIf { it > 0 },
                plainSize = row.docSize.coerceAtLeast(0L),
                storedName = row.docName?.takeIf { it.isNotBlank() } ?: name,
            )
            val fileRef = row.docFileRefB64?.let { runCatching { Base64.getDecoder().decode(it) }.getOrNull() }
            val indexedId = bridge.indexDocument(item, part, fileRef)
            store.markSavedToVaultline(accountId, row.peerKey, row.msgId, indexedId)
            return indexedId
        }
        if (row.photoId != null) {
            val name = chatFileName(row)
            val item = FileItem(
                id = itemId,
                parentId = parentId,
                name = name,
                isFolder = false,
                mimeType = "image/jpeg",
                category = FileCategory.IMAGE,
                sizeBytes = row.photoSize.coerceAtLeast(0L),
                modifiedMs = modifiedMs,
                createdMs = modifiedMs,
                sourceOrigin = "chat-save-local",
            )
            val indexedId = bridge.indexPhoto(item)
            store.markSavedToVaultline(accountId, row.peerKey, row.msgId, indexedId)
            return indexedId
        }
        throw ChatSaveException.NotMedia
    }

    private suspend fun forwardLocked(
        accountId: String,
        row: ChatMessageRow,
        targetFolderId: String?,
    ): ChatSaveResult {
        if (!bridge.isDriveWriteUnlocked()) throw ChatSaveException.DriveLocked
        if (row.docId == null && row.photoId == null) throw ChatSaveException.NotMedia
        val sourcePeer = inputPeerForRow(accountId, row)
        val targetPeer = bridge.forwardTargetPeer() ?: throw ChatSaveException.NoStorageChannel
        val randomId = random.nextLong().let { if (it == Long.MIN_VALUE) 1L else kotlin.math.abs(it) }
        val function = ApiFunctions.messagesForwardMessages(
            fromPeer = sourcePeer,
            ids = listOf(row.msgId),
            randomIds = listOf(randomId),
            toPeer = targetPeer,
            dropAuthor = true,
        )
        val raw = try {
            bridge.rpc(function, "messages")
        } catch (e: CancellationException) {
            throw e
        } catch (e: ChatRpcException) {
            val flood = e.floodWaitSeconds ?: floodSecondsFromText(e.rpcMessage)
            if (flood != null) throw ChatSaveException.FloodWait(flood)
            throw ChatSaveException.RpcFailed(e.rpcMessage)
        } catch (e: Throwable) {
            val flood = floodSecondsFromText(e.message ?: e.javaClass.simpleName)
            if (flood != null) throw ChatSaveException.FloodWait(flood)
            throw ChatSaveException.RpcFailed(safeMessage(e))
        }

        val envelope = runCatching { ChatTlDecoder.decodeUpdatesFrame(raw) }.getOrDefault(
            vaultline.tl.ChatUpdatesEnvelope(),
        )
        val forwardedMessages = envelope.updates.filterIsInstance<vaultline.tl.ChatUpdate.NewMessage>()
            .map { it.message }
        if (forwardedMessages.isNotEmpty()) {
            store.applyMessages(accountId, forwardedMessages, envelope.users, envelope.groups)
        }
        val forwardedRow = forwardedMessages.firstOrNull { msg ->
            val doc = msg.media.document
            val photo = msg.media.photo
            (row.docId != null && doc?.id == row.docId) || (row.photoId != null && photo?.photoId == row.photoId)
        } ?: forwardedMessages.firstOrNull()
        if (forwardedRow == null) {
            // Tanpa pesan hasil dari server, forward tidak boleh diklaim sukses
            // dan tidak boleh diam-diam berubah jadi indeks pesan asal.
            throw ChatSaveException.RpcFailed("Respons forward tidak berisi pesan hasil")
        }
        val savedRow = store.loadMessage(accountId, forwardedRow.peer.key, forwardedRow.id)
            ?: forwardedRow.toRow()
        val indexedId = indexLocalLocked(accountId, savedRow, targetFolderId)
        store.markSavedToVaultline(accountId, row.peerKey, row.msgId, indexedId)
        return ChatSaveResult(ChatSavedRef(row.peerKey, row.msgId), indexedId, forwarded = true)
    }

    private fun inputPeerForRow(accountId: String, row: ChatMessageRow): InputPeer {
        val ref = ChatPeerRef.of(row.peerKey)
            ?: throw ChatSaveException.RpcFailed("Peer pesan tidak valid")
        val accessHash = store.loadAccessHash(accountId, row.peerKey)
        if (ref.kind != TgPeerKind.CHAT && accessHash == null) {
            if (ref.kind == TgPeerKind.USER && ref.id.toString() == accountId) return InputPeer.Self
            throw ChatSaveException.MissingAccessHash
        }
        return ref.toInputPeer(accessHash)
    }

    private fun deterministicId(accountId: String, row: ChatMessageRow): String {
        val basis = listOf(
            "vaultline-chat-save-v1",
            accountId,
            row.peerKey,
            row.msgId.toString(),
            (row.docId ?: row.photoId ?: 0L).toString(),
        ).joinToString("\u0000")
        return UUID.nameUUIDFromBytes(basis.toByteArray(Charsets.UTF_8)).toString()
    }

    private fun chatFileName(row: ChatMessageRow): String {
        val raw = row.docName?.takeIf { it.isNotBlank() }
            ?: row.photoName?.takeIf { it.isNotBlank() }
            ?: run {
                val ext = extensionFor(row.docMime ?: "image/jpeg", row.mediaKind)
                "chat_${row.peerKey}_${row.msgId}.$ext"
            }
        val cleaned = raw.map { c ->
            if (c.isISOControl() || c in "/\\:*?\"<>|") '_' else c
        }.joinToString("").trim().trim('.', ' ')
        return cleaned.take(180).ifBlank { "chat_${row.msgId}" }
    }

    private fun extensionFor(mime: String, mediaKind: String): String {
        val normalized = mime.lowercase()
        return when {
            normalized.contains("jpeg") || normalized.contains("jpg") -> "jpg"
            normalized.contains("png") -> "png"
            normalized.contains("gif") -> "gif"
            normalized.contains("webp") -> "webp"
            normalized.contains("mp4") -> "mp4"
            normalized.contains("webm") -> "webm"
            normalized.contains("mpeg") -> "mp3"
            normalized.contains("ogg") -> "ogg"
            normalized.contains("pdf") -> "pdf"
            normalized.contains("zip") -> "zip"
            mediaKind == "photo" -> "jpg"
            mediaKind == "video" || mediaKind == "video_note" -> "mp4"
            mediaKind == "voice" || mediaKind == "audio" -> "ogg"
            else -> "bin"
        }
    }

    private fun mimeFromName(name: String, mediaKind: String): String {
        val lower = name.lowercase()
        return when {
            lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
            lower.endsWith(".png") -> "image/png"
            lower.endsWith(".gif") -> "image/gif"
            lower.endsWith(".webp") -> "image/webp"
            lower.endsWith(".mp4") -> "video/mp4"
            lower.endsWith(".webm") -> "video/webm"
            lower.endsWith(".mp3") -> "audio/mpeg"
            lower.endsWith(".ogg") || lower.endsWith(".opus") -> "audio/ogg"
            lower.endsWith(".pdf") -> "application/pdf"
            mediaKind == "photo" -> "image/jpeg"
            mediaKind == "video" || mediaKind == "video_note" -> "video/mp4"
            mediaKind == "voice" -> "audio/ogg"
            mediaKind == "audio" -> "audio/mpeg"
            else -> "application/octet-stream"
        }
    }

    private fun categoryFor(row: ChatMessageRow): FileCategory = when (row.mediaKind.lowercase()) {
        "photo", "sticker", "gif" -> FileCategory.IMAGE
        "video", "video_note" -> FileCategory.VIDEO
        "audio", "voice" -> FileCategory.AUDIO
        "document" -> {
            val mime = row.docMime?.lowercase().orEmpty()
            when {
                mime.startsWith("image/") -> FileCategory.IMAGE
                mime.startsWith("video/") -> FileCategory.VIDEO
                mime.startsWith("audio/") -> FileCategory.AUDIO
                mime.contains("zip") || mime.contains("archive") -> FileCategory.ARCHIVE
                else -> FileCategory.DOCUMENT
            }
        }
        else -> FileCategory.OTHER
    }

    private fun isUuid(value: String): Boolean = runCatching { UUID.fromString(value) }.isSuccess

    private fun floodSecondsFromText(text: String): Int? =
        Regex("FLOOD_(?:PREMIUM_)?WAIT_(\\d+)").find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()

    private fun safeMessage(e: Throwable): String =
        (e.message ?: e.javaClass.simpleName).take(180).ifBlank { "Gagal menyimpan" }

    private companion object {
        const val MAX_AUTO_SAVE_BATCHES = 20
    }
}
