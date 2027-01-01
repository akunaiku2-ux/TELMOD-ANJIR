/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.engine

/**
 * Eksekutor semua aksi Telegram cloud drive: bikin channel, kelola & rotasi bot, upload multi-part resumable pake bitmask, download plus refresh FILE_REFERENCE, cache chunk LRU, sampe sinkronisasi delta channel indeks.
 */

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import vaultline.botpool.BotPoolScheduler
import vaultline.client.FloodWaitController
import vaultline.client.MtprotoClientPool
import vaultline.client.MtprotoRpcException
import vaultline.db.UploadIntentRow
import vaultline.db.VaultDatabase
import vaultline.model.AppSettingsSnapshot
import vaultline.model.BotItem
import vaultline.model.BotPreset
import vaultline.model.BotStatus
import vaultline.model.ChannelDiscoveryResult
import vaultline.model.ChannelItem
import vaultline.model.DiscoveredChannelMeta
import vaultline.model.EngineError
import vaultline.model.ErrorCategory
import vaultline.model.ErrorInfo
import vaultline.model.FileCategory
import vaultline.model.FileDetail
import vaultline.model.FileItem
import vaultline.model.FilePartRecord
import vaultline.model.JobState
import vaultline.model.Redactor
import vaultline.model.SyncStatus
import vaultline.model.TransferJob
import vaultline.model.Uuids
import vaultline.model.VerificationSampleResult
import vaultline.stream.PartChunkFetcher
import vaultline.stream.UploadGetFileAlignment
import vaultline.sync.DeterministicMerger
import vaultline.sync.SyncOp
import vaultline.sync.SyncWireFormat
import vaultline.tl.ApiFunctions
import vaultline.tl.AuthAuthorizationResult
import vaultline.tl.ChannelDifferenceResult
import vaultline.tl.ChatAdminRights
import vaultline.tl.DriveTlDecoder
import vaultline.tl.InputChannel
import vaultline.tl.InputDocumentFileLocation
import vaultline.tl.InputPeer
import vaultline.tl.InputUser
import vaultline.tl.TgAppConfigResult
import vaultline.tl.TlReader
import vaultline.tl.TlUpdatesDifference
import vaultline.tl.TlUpdatesState
import vaultline.tl.UpdatesRecovery
import vaultline.tl.CdnFileResult
import vaultline.tl.CdnParts
import vaultline.tl.TgDocumentInfo
import vaultline.tl.UploadFileResult
import vaultline.tl.PartMessageMatcher
import vaultline.tl.TgMessageInfo
import vaultline.tl.TlFunction
import vaultline.model.UploadIntentPolicy
import vaultline.transfer.ByteBudget
import vaultline.transfer.JobStateMachine
import vaultline.transfer.SliceBitmask
import vaultline.transfer.TransferPlanner
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.URI
import java.security.MessageDigest
import java.security.SecureRandom
import kotlin.random.Random

/**
 * Abstracts reading/writing local files and Android ContentResolver URIs without
 * coupling :core:engine to android.content.Context.
 */
interface LocalStreamProvider {
    fun openInput(uri: String): InputStream
    fun openOutput(uri: String): OutputStream
}

object FileLocalStreamProvider : LocalStreamProvider {
    private fun resolveFile(uri: String): File =
        if (uri.startsWith("file://", ignoreCase = true)) File(URI(uri)) else File(uri)

    override fun openInput(uri: String): InputStream = FileInputStream(resolveFile(uri))

    override fun openOutput(uri: String): OutputStream {
        val file = resolveFile(uri)
        file.parentFile?.mkdirs()
        return FileOutputStream(file)
    }
}

class TelegramDriveOps(
    private val database: VaultDatabase,
    private val clientPool: MtprotoClientPool,
    private val botScheduler: BotPoolScheduler,
    private val floodWait: FloodWaitController,
    private val settingsProvider: () -> AppSettingsSnapshot,
    private val logger: RingLogger,
    private val streamProvider: LocalStreamProvider,
    private val apiIdProvider: () -> Int,
    private val apiHashProvider: () -> String,
) {
    private val rng = SecureRandom()
    private val json = Json { ignoreUnknownKeys = true }
    private val byteBudget = ByteBudget()
    private val merger = DeterministicMerger()
    @Volatile private var appConfigHash: Int = 0
    @Volatile private var maxPartsDefault: Int = 4000
    @Volatile private var maxPartsPremium: Int = 8000

    /**
     * Updates resync after updatesTooLong (Stage 3, M-3): fetch the authoritative state,
     * then drain getDifference rounds (guided by [UpdatesRecovery]) until the server tip.
     * Bounded by [maxRounds]; the last known state is returned even when the cap is hit.
     */
    suspend fun recoverUpdates(userId: Long, homeDc: Int, maxRounds: Int = 16): TlUpdatesState {
        suspend fun fetchState(): TlUpdatesState =
            TlUpdatesState.decode(
                TlReader(
                    clientPool.invokeWithMigration(
                        ownerKind = "user",
                        ownerId = userId,
                        homeDc = homeDc,
                        function = ApiFunctions.updatesGetState(),
                        methodFamily = "updates",
                    ),
                ),
            )

        var state = fetchState()
        var rounds = 0
        while (rounds < maxRounds) {
            rounds++
            val raw = clientPool.invokeWithMigration(
                ownerKind = "user",
                ownerId = userId,
                homeDc = homeDc,
                function = ApiFunctions.updatesGetDifference(
                    pts = state.pts,
                    date = state.date,
                    qts = state.qts,
                ),
                methodFamily = "updates",
            )
            when (UpdatesRecovery.nextStep(TlUpdatesDifference.decode(TlReader(raw)))) {
                UpdatesRecovery.Step.Done -> return state
                is UpdatesRecovery.Step.Continue -> state = fetchState()
                UpdatesRecovery.Step.ResyncFromState -> state = fetchState()
            }
        }
        return state
    }

    /**
     * Fetches Telegram server app configuration (`help.getAppConfig`) using the cached hash
     * to keep `upload_max_fileparts_default` and `upload_max_fileparts_premium` up to date.
     */
    suspend fun refreshAppConfig(userId: Long, homeDc: Int) {
        try {
            val raw = clientPool.invokeWithMigration(
                ownerKind = "user",
                ownerId = userId,
                homeDc = homeDc,
                function = ApiFunctions.helpGetAppConfig(appConfigHash),
                methodFamily = "help",
            )
            when (val decoded = TgAppConfigResult.decode(raw)) {
                TgAppConfigResult.NotModified -> Unit
                is TgAppConfigResult.Config -> {
                    appConfigHash = decoded.hash
                    maxPartsDefault = decoded.uploadMaxFilePartsDefault.coerceIn(100, 16_000)
                    maxPartsPremium = decoded.uploadMaxFilePartsPremium.coerceIn(maxPartsDefault, 32_000)
                    logger.log("INFO", "AppConfig", "Synced upload_max_fileparts default=$maxPartsDefault premium=$maxPartsPremium")
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            logger.log("WARN", "AppConfig", "help.getAppConfig failed (keeping defaults): ${t.message}")
        }
    }

    /**
     * Fetches incremental updates for a Telegram channel using `updates.getChannelDifference`.
     * Callers receiving [ChannelDifferenceResult.TooLong] should rescan via `messages.getHistory`.
     */
    private data class SentPart(val messageId: Int, val document: TgDocumentInfo?)

    /**
     * Stage 5 (M-5): send RPC guarded by a persisted upload intent. Marks the intent
     * sent, invokes, and commits on success. On RANDOM_ID_DUPLICATE (a previous attempt
     * landed but its response was lost) [recoverDuplicate] searches channel history and
     * commits against the found message. Ordinary RPC failures rethrow WITHOUT
     * orphaning the intent, so a resumed job reuses the same random_id for
     * (job, part, channel) instead of producing a second copy of the part.
     */
    private suspend fun invokeWithIntentRecovery(
        ownerKind: String,
        ownerId: Long,
        homeDc: Int,
        function: TlFunction<ByteArray>,
        intentRandomId: Long,
        recoverDuplicate: suspend () -> TgMessageInfo?,
    ): SentPart {
        database.updateUploadIntentState(intentRandomId, state = UploadIntentPolicy.SENT)
        val raw = try {
            clientPool.invokeWithMigration(
                ownerKind = ownerKind,
                ownerId = ownerId,
                homeDc = homeDc,
                function = function,
                methodFamily = "messages",
                allowExportAuth = ownerKind == "user",
            )
        } catch (e: MtprotoRpcException) {
            if (e.rpcMessage.contains("RANDOM_ID_DUPLICATE", ignoreCase = true)) {
                val found = recoverDuplicate()
                if (found != null) {
                    database.updateUploadIntentState(
                        intentRandomId,
                        state = UploadIntentPolicy.COMMITTED,
                        messageId = found.id,
                    )
                    logger.log("INFO", "Upload", "Recovered RANDOM_ID_DUPLICATE intent $intentRandomId as message ${found.id}")
                    return SentPart(found.id, found.document)
                }
            }
            // Intent stays SENT (resumable with the same random_id); never orphaned here.
            throw e
        }
        val msgId = DriveTlDecoder.extractMessageIdsFromUpdates(raw).firstOrNull()
            ?: DriveTlDecoder.extractMessages(raw).firstOrNull()?.id
        if (msgId == null) {
            val found = recoverDuplicate()
            if (found != null) {
                database.updateUploadIntentState(
                    intentRandomId,
                    state = UploadIntentPolicy.COMMITTED,
                    messageId = found.id,
                )
                return SentPart(found.id, found.document)
            }
            // Intent stays SENT: resume re-sends with the same random_id; server-side
            // duplicate detection + history search will recover the landed copy.
            throw IllegalStateException(
                "Telegram tidak mengembalikan ID pesan untuk intent $intentRandomId (intent tetap sent untuk resume)",
            )
        }
        database.updateUploadIntentState(intentRandomId, state = UploadIntentPolicy.COMMITTED, messageId = msgId)
        return SentPart(msgId, DriveTlDecoder.extractDocuments(raw).firstOrNull())
    }

    /** Searches channel history (newest first, up to 5 pages of 100) for the part document. */
    private suspend fun findPartMessageInHistory(
        homeDc: Int,
        ownerKind: String,
        ownerId: Long,
        channelId: Long,
        channelAccessHash: Long,
        criteria: PartMessageMatcher.Criteria,
    ): TgMessageInfo? {
        val peer = InputPeer.Channel(channelId, channelAccessHash)
        var offsetId = 0
        repeat(5) {
            val raw = clientPool.invokeWithMigration(
                ownerKind = ownerKind,
                ownerId = ownerId,
                homeDc = homeDc,
                function = ApiFunctions.messagesGetHistory(peer = peer, offsetId = offsetId, limit = 100),
                methodFamily = "messages",
                allowExportAuth = ownerKind == "user",
            )
            val messages = DriveTlDecoder.extractMessages(raw)
            val foundId = PartMessageMatcher.findMessageId(messages, criteria)
            if (foundId != null) return messages.firstOrNull { it.id == foundId }
            if (messages.size < 100) return null
            offsetId = messages.last().id
        }
        return null
    }

    /**
     * Forwards a part message into the target channel under the same persisted-intent
     * pattern as sendMedia (Stage 5, M-5): prepared -> sent -> committed, with
     * RANDOM_ID_DUPLICATE recovery from channel history. Returns the landed message id.
     */
    suspend fun forwardPartMessage(
        userId: Long,
        homeDc: Int,
        jobId: String,
        partNo: Int,
        fromChannelId: Long,
        fromAccessHash: Long,
        sourceMessageId: Int,
        targetChannelId: Long,
        targetAccessHash: Long,
        criteria: PartMessageMatcher.Criteria,
    ): Int {
        val reusableIntent = database.loadReusableUploadIntent(jobId, partNo, targetChannelId)
        val intentRandomId = reusableIntent?.randomId ?: rng.nextLong().let { if (it == 0L) 1L else it }
        if (reusableIntent == null) {
            database.saveUploadIntent(
                UploadIntentRow(
                    randomId = intentRandomId,
                    jobId = jobId,
                    partNo = partNo,
                    channelId = targetChannelId,
                    messageId = null,
                    state = UploadIntentPolicy.PREPARED,
                    createdAtMs = System.currentTimeMillis(),
                ),
            )
        }
        val sent = invokeWithIntentRecovery(
            ownerKind = "user",
            ownerId = userId,
            homeDc = homeDc,
            function = ApiFunctions.messagesForwardMessages(
                fromPeer = InputPeer.Channel(fromChannelId, fromAccessHash),
                ids = listOf(sourceMessageId),
                randomIds = listOf(intentRandomId),
                toPeer = InputPeer.Channel(targetChannelId, targetAccessHash),
            ),
            intentRandomId = intentRandomId,
            recoverDuplicate = {
                findPartMessageInHistory(
                    homeDc = homeDc,
                    ownerKind = "user",
                    ownerId = userId,
                    channelId = targetChannelId,
                    channelAccessHash = targetAccessHash,
                    criteria = criteria,
                )
            },
        )
        return sent.messageId
    }

    suspend fun fetchChannelDifference(
        userId: Long,
        homeDc: Int,
        channelId: Long,
        pts: Int,
        limit: Int = 100,
        force: Boolean = false,
    ): ChannelDifferenceResult {
        val chHash = resolveChannelAccessHash("user", userId, channelId)
            ?: throw IllegalStateException("access_hash channel $channelId tidak tersedia untuk getChannelDifference")
        val raw = clientPool.invokeWithMigration(
            ownerKind = "user",
            ownerId = userId,
            homeDc = homeDc,
            function = ApiFunctions.updatesGetChannelDifference(
                channel = InputChannel(channelId, chHash),
                pts = pts,
                limit = limit,
                force = force,
            ),
            methodFamily = "updates",
        )
        return ChannelDifferenceResult.decode(raw)
    }

    suspend fun effectivePartSizeBytes(preferredMib: Int): Long {
        val isPremium = runCatching { database.loadUserProfile()?.isPremium ?: false }.getOrDefault(false)
        val maxParts = if (isPremium) maxPartsPremium else maxPartsDefault
        return TransferPlanner.effectivePartSizeBytes(preferredMib, maxParts)
    }

    /**
     * Discovers channels and supergroups on the authenticated user's Telegram account
     * via read-only `messages.getDialogs` (main + optional archived folder) and
     * `channels.getAdminedPublicChannels`. Preserves existing local channel settings.
     */
    suspend fun discoverAccountChannels(
        userId: Long,
        homeDc: Int,
        includeArchived: Boolean = true,
        maxPagesPerFolder: Int = 10,
    ): ChannelDiscoveryResult {
        val discovered = LinkedHashMap<Long, vaultline.tl.TgChannelInfo>()
        val archivedIds = HashSet<Long>()
        val folders = if (includeArchived) listOf(0, 1) else listOf(0)
        val pageLimit = 100
        var firstError: Throwable? = null
        var successfulCall = false

        for (folderId in folders) {
            var offsetDate = 0
            var offsetId = 0
            var offsetPeer: InputPeer = InputPeer.Empty
            val seenOffsets = HashSet<String>()
            for (page in 0 until maxPagesPerFolder.coerceAtLeast(1)) {
                currentCoroutineContext().ensureActive()
                val peerKey = when (val p = offsetPeer) {
                    is InputPeer.Channel -> "ch:${p.channelId}"
                    is InputPeer.Chat -> "chat:${p.chatId}"
                    is InputPeer.User -> "u:${p.userId}"
                    else -> p::class.simpleName.orEmpty()
                }
                val offsetKey = "$folderId:$offsetDate:$offsetId:$peerKey"
                if (!seenOffsets.add(offsetKey)) break
                if (page > 0) delay(350L)
                val raw = try {
                    clientPool.invokeWithMigration(
                        ownerKind = "user",
                        ownerId = userId,
                        homeDc = homeDc,
                        function = ApiFunctions.messagesGetDialogs(
                            folderId = folderId,
                            offsetDate = offsetDate,
                            offsetId = offsetId,
                            offsetPeer = offsetPeer,
                            limit = pageLimit,
                        ),
                        methodFamily = "messages",
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    if (firstError == null) firstError = t
                    logger.log("WARN", "Channels", "getDialogs(folder=$folderId, page=$page) failed: ${t.message}")
                    break
                }
                successfulCall = true
                val parsed = DriveTlDecoder.decodeDialogsPage(raw, limit = pageLimit)
                for (ch in parsed.channels) {
                    if (folderId == 1) archivedIds.add(ch.channelId)
                    val prev = discovered[ch.channelId]
                    if (prev == null || (prev.accessHash == null && ch.accessHash != null) || (prev.isMin && !ch.isMin)) {
                        discovered[ch.channelId] = ch
                    }
                }
                val nextPeer = parsed.nextOffsetPeer
                if (!parsed.hasMore || nextPeer == null) break
                offsetDate = parsed.nextOffsetDate
                offsetId = parsed.nextOffsetId
                offsetPeer = nextPeer
            }
        }

        // Also fetch public channels administered by the user (even if not in active dialogs).
        try {
            val adminedRaw = clientPool.invokeWithMigration(
                ownerKind = "user",
                ownerId = userId,
                homeDc = homeDc,
                function = ApiFunctions.channelsGetAdminedPublicChannels(),
                methodFamily = "channels",
            )
            successfulCall = true
            for (ch in DriveTlDecoder.extractChannels(adminedRaw)) {
                val prev = discovered[ch.channelId]
                if (prev == null || (prev.accessHash == null && ch.accessHash != null) || (prev.isMin && !ch.isMin)) {
                    discovered[ch.channelId] = ch
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            if (firstError == null) firstError = t
            logger.log("WARN", "Channels", "getAdminedPublicChannels failed: ${t.message}")
        }

        if (!successfulCall && firstError != null) {
            throw firstError
        }

        val existingList = database.listChannels()
        val existingById = existingList.associateBy { it.channelId }
        val hasSelectedStorage = existingList.any { it.isSelected && !it.isIndexChannel }
        val now = System.currentTimeMillis()
        var addedCount = 0
        var updatedCount = 0
        var creatorCount = 0
        val metadata = LinkedHashMap<Long, DiscoveredChannelMeta>()

        val usableChannels = discovered.values
            .filter { ch ->
                val hasHash = ch.accessHash != null || existingById[ch.channelId]?.accessHash != null
                hasHash && !(ch.isMin && ch.accessHash == null) && (!ch.isLeft || existingById.containsKey(ch.channelId))
            }
            .sortedWith(
                compareByDescending<vaultline.tl.TgChannelInfo> { it.isCreator }
                    .thenByDescending { it.isBroadcast }
                    .thenBy { it.title.lowercase() },
            )

        val indexChannelIds = existingList.filter { it.isIndexChannel }.map { it.channelId }.toSet()
        var autoSelectedId: Long? = null
        if (!hasSelectedStorage) {
            autoSelectedId = usableChannels.firstOrNull { it.channelId !in indexChannelIds && it.isCreator && it.isBroadcast && !it.isLeft }?.channelId
                ?: usableChannels.firstOrNull { it.channelId !in indexChannelIds && it.isCreator && !it.isLeft }?.channelId
                ?: usableChannels.firstOrNull { it.channelId !in indexChannelIds && !it.isLeft }?.channelId
        }

        for (ch in usableChannels) {
            if (ch.isCreator) creatorCount++
            val existing = existingById[ch.channelId]
            val resolvedHash = ch.accessHash ?: existing?.accessHash
            val item = if (existing != null) {
                updatedCount++
                existing.copy(
                    accessHash = resolvedHash,
                    title = ch.title,
                    isSelected = existing.isSelected || ch.channelId == autoSelectedId,
                    updatedAtMs = now,
                )
            } else {
                addedCount++
                ChannelItem(
                    channelId = ch.channelId,
                    accessHash = resolvedHash,
                    title = ch.title,
                    groupPrefix = "vaultline",
                    rolloverIndex = 0,
                    isSelected = ch.channelId == autoSelectedId,
                    isIndexChannel = false,
                    updatedAtMs = now,
                )
            }
            // Insert/update parent row in `channels` first because `peer_access.channel_id` has a FK constraint.
            database.upsertChannel(item)
            if (resolvedHash != null) {
                database.savePeerAccess("user", userId, ch.channelId, resolvedHash)
            }
            metadata[ch.channelId] = DiscoveredChannelMeta(
                channelId = ch.channelId,
                username = ch.username,
                isCreator = ch.isCreator,
                isBroadcast = ch.isBroadcast,
                isMegagroup = ch.isMegagroup,
                isLeft = ch.isLeft,
                isArchived = ch.channelId in archivedIds,
            )
        }

        logger.log(
            "INFO",
            "Channels",
            "Discovered ${usableChannels.size} account channel(s): $addedCount new, $updatedCount updated, $creatorCount creator",
        )
        return ChannelDiscoveryResult(
            channels = database.listChannels(),
            discoveredCount = usableChannels.size,
            addedCount = addedCount,
            updatedCount = updatedCount,
            creatorCount = creatorCount,
            metadata = metadata,
        )
    }

    suspend fun resolveChannelAccessHash(
        ownerKind: String,
        ownerId: Long,
        channelId: Long,
    ): Long? {
        database.loadPeerAccess(ownerKind, ownerId, channelId)?.let { return it }
        if (ownerKind == "user") {
            database.getChannel(channelId)?.accessHash?.let { hash ->
                database.savePeerAccess(ownerKind, ownerId, channelId, hash)
                return hash
            }
        }
        return null
    }

    suspend fun createChannel(
        userId: Long,
        homeDc: Int,
        title: String,
        prefix: String,
        asIndexChannel: Boolean,
        makePrimary: Boolean = false,
    ): ChannelItem {
        val cleanTitle = title.trim().ifEmpty { throw IllegalArgumentException("Judul channel tidak boleh kosong") }
        val cleanPrefix = prefix.trim().ifEmpty { "vaultline" }
        val about = if (asIndexChannel) "Vaultline metadata index channel" else "Vaultline cloud storage ($cleanPrefix)"
        val res = clientPool.invokeWithMigrationDetailed(
            ownerKind = "user",
            ownerId = userId,
            homeDc = homeDc,
            function = ApiFunctions.channelsCreateChannel(cleanTitle, about),
            methodFamily = "channels",
        )
        val created = DriveTlDecoder.extractChannels(res.value).firstOrNull()
            ?: throw IllegalStateException("Telegram tidak mengembalikan data channel yang dibuat.")
        val accessHash = created.accessHash
            ?: throw IllegalStateException("Telegram tidak menyertakan access_hash untuk channel baru.")
        val selectAsPrimary = !asIndexChannel && (makePrimary || database.listChannels().none { it.isSelected && !it.isIndexChannel })
        val item = ChannelItem(
            channelId = created.channelId,
            accessHash = accessHash,
            title = created.title,
            groupPrefix = cleanPrefix,
            isSelected = selectAsPrimary,
            isIndexChannel = asIndexChannel,
            updatedAtMs = System.currentTimeMillis(),
        )
        database.upsertChannel(item)
        database.savePeerAccess("user", userId, created.channelId, accessHash)
        if (asIndexChannel) {
            database.setIndexChannel(created.channelId, accessHash)
        }
        logger.log("INFO", "Channels", "Created Telegram channel ${created.channelId} (${created.title}, index=$asIndexChannel, primary=$selectAsPrimary)")
        return database.getChannel(created.channelId) ?: item
    }

    suspend fun importAndBindBot(
        userId: Long,
        homeDc: Int,
        botId: Long,
        token: String,
        preset: BotPreset,
        activeChannel: ChannelItem?,
    ): BotItem {
        val apiId = apiIdProvider()
        val apiHash = apiHashProvider()
        if (apiId <= 0 || apiHash.isEmpty()) {
            throw EngineError.AuthRequired("Simpan API ID & API Hash terlebih dahulu.")
        }
        val res = clientPool.invokeWithMigrationDetailed(
            ownerKind = "bot",
            ownerId = botId,
            homeDc = homeDc,
            function = ApiFunctions.authImportBotAuthorization(apiId, apiHash, token),
            methodFamily = "auth",
            allowExportAuth = false,
        )
        val auth = AuthAuthorizationResult.decode(res.value)
        val botUser = (auth as? AuthAuthorizationResult.Authorized)?.user
            ?: throw IllegalStateException("Bot token ditolak oleh Telegram.")
        val username = botUser.username?.takeIf { it.isNotBlank() } ?: "bot_$botId"
        database.upsertBot(botId, username, token, preset)
        database.updateBotStatus(botId, BotStatus.HEALTHY, null, null)
        botUser.accessHash?.let { hash ->
            database.savePeerAccess("bot", botId, 0L, hash)
        }

        if (activeChannel != null && botUser.accessHash != null) {
            val chHash = resolveChannelAccessHash("user", userId, activeChannel.channelId)
            if (chHash != null && BotPoolScheduler.canPromoteAnotherAdmin(activeChannel.adminCountEst)) {
                val inputChannel = InputChannel(activeChannel.channelId, chHash)
                val inputBot = InputUser(botId, botUser.accessHash!!)
                runCatching {
                    clientPool.invokeWithMigration(
                        ownerKind = "user",
                        ownerId = userId,
                        homeDc = homeDc,
                        function = ApiFunctions.channelsInviteToChannel(inputChannel, listOf(inputBot)),
                        methodFamily = "channels",
                    )
                }.onFailure { err ->
                    logger.log("WARN", "BotPool", "Invite bot $botId to channel ${activeChannel.channelId} note: ${err.message}")
                }
                val promoteResult = runCatching {
                    clientPool.invokeWithMigration(
                        ownerKind = "user",
                        ownerId = userId,
                        homeDc = homeDc,
                        function = ApiFunctions.channelsEditAdmin(
                            channel = inputChannel,
                            user = inputBot,
                            rights = ChatAdminRights.minimalStorageBot(),
                            rank = "vaultline",
                        ),
                        methodFamily = "channels",
                    )
                }
                if (promoteResult.isSuccess) {
                    database.bindBotToChannel(activeChannel.channelId, botId, promoted = true)
                    logger.log("INFO", "BotPool", "Promoted bot @$username ($botId) on channel ${activeChannel.channelId}")
                } else {
                    database.bindBotToChannel(activeChannel.channelId, botId, promoted = false)
                    logger.log("WARN", "BotPool", "Could not auto-promote bot @$username: ${promoteResult.exceptionOrNull()?.message}")
                }
            }
        }
        return database.listBots().first { it.botId == botId }
    }

    suspend fun checkBotHealth(bot: BotItem, homeDc: Int): BotStatus {
        val token = database.getBotTokenPlain(bot.botId) ?: run {
            database.updateBotStatus(bot.botId, BotStatus.DISABLED, null, "Token tidak tersedia")
            return BotStatus.DISABLED
        }
        return try {
            clientPool.invokeWithMigration(
                ownerKind = "bot",
                ownerId = bot.botId,
                homeDc = homeDc,
                function = ApiFunctions.helpGetConfig(),
                methodFamily = "help",
                allowExportAuth = false,
            )
            database.updateBotStatus(bot.botId, BotStatus.HEALTHY, null, null)
            BotStatus.HEALTHY
        } catch (e: MtprotoRpcException) {
            val msg = e.rpcMessage.uppercase()
            when {
                msg.contains("AUTH_KEY_UNREGISTERED") || msg.contains("SESSION_REVOKED") -> {
                    val apiId = apiIdProvider()
                    val apiHash = apiHashProvider()
                    runCatching {
                        clientPool.invokeWithMigration(
                            ownerKind = "bot",
                            ownerId = bot.botId,
                            homeDc = homeDc,
                            function = ApiFunctions.authImportBotAuthorization(apiId, apiHash, token),
                            methodFamily = "auth",
                            allowExportAuth = false,
                        )
                    }.fold(
                        onSuccess = {
                            database.updateBotStatus(bot.botId, BotStatus.HEALTHY, null, null)
                            BotStatus.HEALTHY
                        },
                        onFailure = { err ->
                            val safeMsg = Redactor.redact(err.message ?: "Bot authorization failed").take(200)
                            database.updateBotStatus(bot.botId, BotStatus.REVOKED, null, safeMsg)
                            BotStatus.REVOKED
                        },
                    )
                }
                msg.contains("ACCESS_TOKEN_INVALID") || msg.contains("ACCESS_TOKEN_EXPIRED") || msg.contains("TOKEN_INVALID") -> {
                    database.updateBotStatus(bot.botId, BotStatus.REVOKED, null, Redactor.redact(e.rpcMessage).take(200))
                    BotStatus.REVOKED
                }
                msg.contains("USER_DEACTIVATED_BAN") -> {
                    database.updateBotStatus(bot.botId, BotStatus.BANNED, null, Redactor.redact(e.rpcMessage).take(200))
                    BotStatus.BANNED
                }
                msg.contains("USER_DEACTIVATED") -> {
                    database.updateBotStatus(bot.botId, BotStatus.REVOKED, null, Redactor.redact(e.rpcMessage).take(200))
                    BotStatus.REVOKED
                }
                msg.contains("FLOOD_WAIT_") -> {
                    val waitSec = Regex("FLOOD_WAIT_(\\d+)").find(msg)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 60L
                    database.updateBotStatus(bot.botId, BotStatus.COOLDOWN, System.currentTimeMillis() + waitSec * 1000L, Redactor.redact(e.rpcMessage).take(200))
                    BotStatus.COOLDOWN
                }
                else -> {
                    database.updateBotStatus(bot.botId, BotStatus.COOLDOWN, System.currentTimeMillis() + 30_000L, Redactor.redact(e.rpcMessage).take(200))
                    BotStatus.COOLDOWN
                }
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            val safeMsg = Redactor.redact(t.message ?: t.javaClass.simpleName).take(200)
            database.updateBotStatus(bot.botId, BotStatus.COOLDOWN, System.currentTimeMillis() + 30_000L, safeMsg)
            BotStatus.COOLDOWN
        }
    }

    suspend fun drainPendingBotRevokes(userId: Long, homeDc: Int) {
        val pending = database.listPendingRevokes()
        for ((channelId, botId) in pending) {
            val chHash = resolveChannelAccessHash("user", userId, channelId) ?: continue
            val botHash = database.loadPeerAccess("bot", botId, 0L)
            if (botHash == null) {
                database.clearPendingRevoke(channelId, botId)
                continue
            }
            val result = runCatching {
                clientPool.invokeWithMigration(
                    ownerKind = "user",
                    ownerId = userId,
                    homeDc = homeDc,
                    function = ApiFunctions.channelsEditAdmin(
                        channel = InputChannel(channelId, chHash),
                        user = InputUser(botId, botHash),
                        rights = ChatAdminRights.revoked(),
                        rank = "",
                    ),
                    methodFamily = "channels",
                )
            }
            if (result.isSuccess) {
                database.clearPendingRevoke(channelId, botId)
                logger.log("INFO", "BotPool", "Revoked bot $botId admin rights on channel $channelId")
            }
        }
    }

    suspend fun uploadJob(
        initialJob: TransferJob,
        userId: Long,
        homeDc: Int,
        onJobUpdate: suspend (TransferJob) -> Unit,
    ) {
        var job = initialJob.copy(
            state = JobStateMachine.requireTransition(initialJob.state, JobState.RUNNING),
            error = null,
            updatedAtMs = System.currentTimeMillis(),
        )
        database.upsertTransferJob(job)
        onJobUpdate(job)

        try {
            var targetChannel = database.getSelectedChannel()
                ?: throw EngineError.NotFound("Pilih atau buat channel penyimpanan Telegram terlebih dahulu.")
            val chHashInitial = resolveChannelAccessHash("user", userId, targetChannel.channelId)
                ?: throw IllegalStateException("access_hash channel '${targetChannel.title}' tidak tersedia. Buat ulang channel di menu Channel.")
            var channelAccessHash = chHashInitial

            val totalSize = job.sizeBytes
            if (totalSize < 0L) throw IllegalArgumentException("Ukuran file tidak valid: $totalSize")
            val settings = settingsProvider()
            refreshAppConfig(userId, homeDc)
            val partSizeBytes = effectivePartSizeBytes(settings.partSizeMib)
            val ranges = if (totalSize == 0L) listOf(0L..-1L) else TransferPlanner.computePartRanges(totalSize, partSizeBytes)
            val fileId = job.fileId ?: Uuids.randomString()
            val uploadedParts = ArrayList<FilePartRecord>(ranges.size)
            val uploadedDocs = LinkedHashMap<Int, TgDocumentInfo>()
            val shaDigest = MessageDigest.getInstance("SHA-256")
            var cumulativeDone = 0L

            streamProvider.openInput(job.localUri).use { input ->
                for ((partIdx, range) in ranges.withIndex()) {
                    currentCoroutineContext().ensureActive()
                    val partNo = partIdx + 1
                    val partLen = if (range.last < range.first) 0L else (range.last - range.first + 1L)

                    if (TransferPlanner.shouldRolloverChannel(targetChannel.partCountEst, targetChannel.partLimitThreshold, targetChannel.autoRollover)) {
                        val nextTitle = TransferPlanner.nextRolloverTitle(targetChannel.groupPrefix, targetChannel.rolloverIndex + 1)
                        val rolled = createChannel(userId, homeDc, nextTitle, targetChannel.groupPrefix, asIndexChannel = false)
                        database.selectChannel(rolled.channelId)
                        targetChannel = rolled
                        channelAccessHash = rolled.accessHash ?: channelAccessHash
                    }

                    val existingMask = database.loadUploadBitmask(job.id, partNo)
                    val sliceCount = TransferPlanner.sliceCount(partLen.coerceAtLeast(1L))
                    val tgFileId = existingMask?.tgFileId ?: rng.nextLong().let { if (it == 0L) 1L else it }
                    val bitmask = SliceBitmask(sliceCount, existingMask?.bitmask)
                    val isBig = partLen >= TransferPlanner.BIG_FILE_THRESHOLD_BYTES
                    val md5 = if (!isBig) MessageDigest.getInstance("MD5") else null
                    val storedName = TransferPlanner.storedName(job.name, partNo, ranges.size, settings.randomizeNames)

                    val canUseBot = (!isBig || partLen <= BotPoolScheduler.MAX_BOT_PART_BYTES) &&
                        (existingMask == null || existingMask.workerBotId != null)
                    val workerBot = if (canUseBot) {
                        botScheduler.acquireWorker(database.listBots().filter { it.promotedChannelCount > 0 }, existingMask?.workerBotId, partLen)
                    } else null
                    var useBotId: Long? = workerBot?.botId
                    val ownerKind = if (useBotId != null) "bot" else "user"
                    val ownerId = useBotId ?: userId

                    val partBudget = ByteBudget(TransferConcurrencyPolicy.clampBufferBudgetBytes(settings.bufferBudgetMib))
                    val uploadThreads = TransferConcurrencyPolicy.clampUploadThreads(settings.uploadThreads)
                    val progressLock = Mutex()
                    val botFallbackLock = Mutex()
                    try {
                        var sliceIdx = 0
                        while (sliceIdx < sliceCount) {
                            currentCoroutineContext().ensureActive()
                            val batchEnd = minOf(sliceCount, sliceIdx + uploadThreads)
                            val batch = ArrayList<Pair<Int, ByteArray>>(batchEnd - sliceIdx)
                            for (idx in sliceIdx until batchEnd) {
                                val expectedBytes = minOf(
                                    TransferPlanner.SLICE_SIZE_BYTES.toLong(),
                                    (partLen - idx.toLong() * TransferPlanner.SLICE_SIZE_BYTES).coerceAtLeast(0L),
                                ).toInt()
                                val buf = if (expectedBytes == 0) ByteArray(0) else readExactUpTo(input, expectedBytes)
                                if (buf.isNotEmpty()) {
                                    shaDigest.update(buf)
                                    md5?.update(buf)
                                }
                                if (bitmask.isDone(idx)) {
                                    cumulativeDone += buf.size
                                } else {
                                    batch.add(idx to buf)
                                }
                            }
                            if (batch.isNotEmpty()) {
                                coroutineScope {
                                    batch.map { (idx, buf) ->
                                        async {
                                            partBudget.withReservation(buf.size.toLong().coerceAtLeast(1L)) {
                                                val fn = if (isBig) {
                                                    ApiFunctions.uploadSaveBigFilePart(tgFileId, idx, sliceCount, buf)
                                                } else {
                                                    ApiFunctions.uploadSaveFilePart(tgFileId, idx, buf)
                                                }
                                                val botForSlice = botFallbackLock.withLock { useBotId }
                                                val sliceOwnerKind = if (botForSlice != null) "bot" else "user"
                                                val sliceOwnerId = botForSlice ?: userId
                                                val ok = try {
                                                    clientPool.invokeWithMigration(
                                                        ownerKind = sliceOwnerKind,
                                                        ownerId = sliceOwnerId,
                                                        homeDc = homeDc,
                                                        function = fn,
                                                        methodFamily = "upload", mediaDc = true,
                                                        lane = "up",
                                                        allowExportAuth = sliceOwnerKind == "user",
                                                    )
                                                } catch (e: MtprotoRpcException) {
                                                    if (botForSlice != null && batch.size == 1 && idx == 0 && bitmask.completedCount() == 0) {
                                                        logger.log("WARN", "Upload", "Bot $botForSlice failed initial slice 0 (${e.rpcMessage}); switching entire part to user session")
                                                        botFallbackLock.withLock { useBotId = null }
                                                        clientPool.invokeWithMigration(
                                                            ownerKind = "user",
                                                            ownerId = userId,
                                                            homeDc = homeDc,
                                                            function = fn,
                                                            methodFamily = "upload", mediaDc = true,
                                                            lane = "up",
                                                            allowExportAuth = true,
                                                        )
                                                    } else if (botForSlice != null) {
                                                        logger.log("WARN", "Upload", "Bot $botForSlice failed slice $idx mid-part (${e.rpcMessage}); clearing bitmask to avoid mixing identities under one file_id")
                                                        database.deleteUploadBitmask(job.id, partNo)
                                                        throw e
                                                    } else {
                                                        throw e
                                                    }
                                                }
                                                if (!ok) throw IllegalStateException("Telegram menolak bagian file $idx/$sliceCount")
                                            }
                                            progressLock.withLock {
                                                bitmask.markDone(idx)
                                                cumulativeDone += buf.size
                                                database.saveUploadBitmask(job.id, partNo, tgFileId, useBotId, sliceCount, bitmask.toByteArray())
                                                if (idx % 2 == 0 || idx == sliceCount - 1) {
                                                    job = job.copy(doneBytes = cumulativeDone, updatedAtMs = System.currentTimeMillis())
                                                    database.upsertTransferJob(job)
                                                    onJobUpdate(job)
                                                }
                                            }
                                        }
                                    }.awaitAll()
                                }
                            }
                            sliceIdx = batchEnd
                        }

                        val md5Hex = md5?.digest()?.joinToString("") { "%02x".format(it) }.orEmpty()
                        val peer = InputPeer.Channel(targetChannel.channelId, channelAccessHash)
                        val mime = guessMimeType(job.name)
                        val reusableIntent = database.loadReusableUploadIntent(job.id, partNo, targetChannel.channelId)
                        val intentRandomId = reusableIntent?.randomId ?: rng.nextLong().let { if (it == 0L) 1L else it }
                        if (reusableIntent == null) {
                            database.saveUploadIntent(
                                UploadIntentRow(
                                    randomId = intentRandomId,
                                    jobId = job.id,
                                    partNo = partNo,
                                    channelId = targetChannel.channelId,
                                    messageId = null,
                                    state = UploadIntentPolicy.PREPARED,
                                    createdAtMs = System.currentTimeMillis(),
                                ),
                            )
                        }
                        val sendFn = ApiFunctions.messagesSendUploadedDocument(
                            peer = peer,
                            fileId = tgFileId,
                            parts = sliceCount,
                            storedName = storedName,
                            mimeType = mime,
                            isBig = isBig,
                            randomId = intentRandomId,
                            caption = "",
                            md5Checksum = md5Hex,
                        )
                        val sendOwnerKind = if (useBotId != null) "bot" else "user"
                        val sendOwnerId = useBotId ?: userId
                        val sent = try {
                            invokeWithIntentRecovery(
                                ownerKind = sendOwnerKind,
                                ownerId = sendOwnerId,
                                homeDc = homeDc,
                                function = sendFn,
                                intentRandomId = intentRandomId,
                                recoverDuplicate = {
                                    findPartMessageInHistory(
                                        homeDc = homeDc,
                                        ownerKind = sendOwnerKind,
                                        ownerId = sendOwnerId,
                                        channelId = targetChannel.channelId,
                                        channelAccessHash = channelAccessHash,
                                        criteria = PartMessageMatcher.Criteria(
                                            storedName = storedName,
                                            sizeBytes = partLen,
                                            mimeType = mime,
                                        ),
                                    )
                                },
                            )
                        } catch (e: MtprotoRpcException) {
                            if (useBotId != null) {
                                logger.log("WARN", "Upload", "Bot $useBotId failed sendMedia for part $partNo (${e.rpcMessage}); clearing bot bitmask instead of finalizing under wrong identity")
                                database.deleteUploadBitmask(job.id, partNo)
                            }
                            throw e
                        }
                        val msgId = sent.messageId
                        val doc = sent.document
                        if (useBotId != null) {
                            database.incrementBotUploadCount(useBotId!!)
                        }
                        database.updateChannelPartCount(targetChannel.channelId, 1)
                        val partRecord = FilePartRecord(
                            fileId = fileId,
                            partNo = partNo,
                            channelId = targetChannel.channelId,
                            messageId = msgId,
                            tgDocId = doc?.id,
                            tgAccessHash = doc?.accessHash,
                            tgDcId = doc?.dcId ?: homeDc,
                            plainSize = partLen,
                            storedSize = doc?.size ?: partLen,
                            checksum = md5Hex.ifEmpty { null },
                            storedName = storedName,
                        )
                        uploadedParts.add(partRecord)
                        if (doc != null) {
                            uploadedDocs[partNo] = doc
                        }
                    } finally {
                        if (workerBot != null) botScheduler.releaseWorker(workerBot.botId)
                    }
                }
            }

            val fileHash = shaDigest.digest().joinToString("") { "%02x".format(it) }
            val now = System.currentTimeMillis()
            val item = FileItem(
                id = fileId,
                parentId = job.parentId,
                name = job.name,
                isFolder = false,
                mimeType = guessMimeType(job.name),
                category = categorize(job.name),
                sizeBytes = totalSize,
                modifiedMs = now,
                createdMs = now,
            )
            database.insertActiveFileWithParts(item, uploadedParts, "sha256", fileHash)
            val partsNeedingRefresh = ArrayList<FilePartRecord>()
            for (part in uploadedParts) {
                val doc = uploadedDocs[part.partNo]
                if (doc != null) {
                    database.updatePartMetadata(fileId, part.partNo, doc.id, doc.accessHash, doc.dcId, part.plainSize ?: doc.size, doc.fileReference)
                } else {
                    partsNeedingRefresh.add(part)
                }
            }
            if (partsNeedingRefresh.isNotEmpty()) {
                runCatching { refreshPartMetadata(userId, homeDc, partsNeedingRefresh) }
            }
            database.deleteJobBitmasks(job.id)
            database.deleteJobUploadIntents(job.id)
            job = job.copy(
                fileId = fileId,
                doneBytes = totalSize,
                state = JobStateMachine.requireTransition(job.state, JobState.COMPLETED),
                error = null,
                updatedAtMs = now,
            )
            database.upsertTransferJob(job)
            onJobUpdate(job)
            logger.log("INFO", "Upload", "Completed upload '${job.name}' (${uploadedParts.size} parts, $totalSize bytes)")
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val errMsg = AuthErrorFormatter.format(t)
            logger.log("ERROR", "Upload", "Upload failed for '${job.name}': $errMsg")
            val failed = job.copy(
                state = if (JobStateMachine.canTransition(job.state, JobState.FAILED)) JobState.FAILED else job.state,
                error = ErrorInfo(
                    code = "UPLOAD_FAILED",
                    category = ErrorCategory.TRANSFER,
                    message = errMsg,
                    retrySafe = true,
                ),
                updatedAtMs = System.currentTimeMillis(),
            )
            database.upsertTransferJob(failed)
            onJobUpdate(failed)
        }
    }

    suspend fun downloadJob(
        initialJob: TransferJob,
        userId: Long,
        homeDc: Int,
        onJobUpdate: suspend (TransferJob) -> Unit,
    ) {
        var job = initialJob.copy(
            state = JobStateMachine.requireTransition(initialJob.state, JobState.RUNNING),
            error = null,
            updatedAtMs = System.currentTimeMillis(),
        )
        database.upsertTransferJob(job)
        onJobUpdate(job)

        try {
            val fileId = job.fileId ?: throw EngineError.NotFound("ID file tidak ditemukan")
            val detail = database.getFileDetail(fileId) ?: throw EngineError.NotFound("File tidak ditemukan di katalog")
            if (detail.parts.isEmpty()) throw EngineError.NotFound("File tidak memiliki bagian Telegram")
            val sortedParts = detail.parts.sortedBy { it.partNo }
            var done = 0L

            streamProvider.openOutput(job.localUri).use { out ->
                for (part in sortedParts) {
                    currentCoroutineContext().ensureActive()
                    var currentPart = part
                    var fileRef = database.loadPartFileRef(part.fileId, part.partNo)
                    if (currentPart.tgDocId == null || currentPart.tgAccessHash == null || currentPart.tgDcId == null || fileRef == null) {
                        refreshPartMetadata(userId, homeDc, listOf(currentPart))
                        currentPart = database.getFileDetail(fileId)?.parts?.firstOrNull { it.partNo == part.partNo } ?: currentPart
                        fileRef = database.loadPartFileRef(part.fileId, part.partNo) ?: ByteArray(0)
                    }
                    val docId = currentPart.tgDocId ?: throw IllegalStateException("Metadata dokumen Telegram tidak ditemukan untuk part ${part.partNo}")
                    val accessHash = currentPart.tgAccessHash ?: throw IllegalStateException("access_hash dokumen tidak ditemukan untuk part ${part.partNo}")
                    val dcId = currentPart.tgDcId ?: homeDc
                    val expectedSize = currentPart.plainSize ?: Long.MAX_VALUE
                    var offset = 0L
                    while (offset < expectedSize) {
                        currentCoroutineContext().ensureActive()
                        val bytes = fetchChunkWithRefresh(
                            userId = userId,
                            homeDc = homeDc,
                            part = currentPart.copy(tgDocId = docId, tgAccessHash = accessHash, tgDcId = dcId),
                            initialFileRef = fileRef ?: ByteArray(0),
                            alignedOffset = offset,
                            limit = UploadGetFileAlignment.ONE_MIB,
                        )
                        fileRef = bytes.second
                        val data = bytes.first
                        if (data.isEmpty()) break
                        val toWrite = if (expectedSize == Long.MAX_VALUE) data.size else minOf(data.size.toLong(), expectedSize - offset).toInt()
                        out.write(data, 0, toWrite)
                        offset += toWrite
                        done += toWrite
                        job = job.copy(doneBytes = done, updatedAtMs = System.currentTimeMillis())
                        database.upsertTransferJob(job)
                        onJobUpdate(job)
                        if (data.size < UploadGetFileAlignment.ONE_MIB) break
                    }
                }
                out.flush()
            }
            job = job.copy(
                doneBytes = done,
                sizeBytes = if (job.sizeBytes <= 0L) done else job.sizeBytes,
                state = JobStateMachine.requireTransition(job.state, JobState.COMPLETED),
                error = null,
                updatedAtMs = System.currentTimeMillis(),
            )
            database.upsertTransferJob(job)
            onJobUpdate(job)
            logger.log("INFO", "Download", "Completed download '${job.name}' ($done bytes)")
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val errMsg = AuthErrorFormatter.format(t)
            logger.log("ERROR", "Download", "Download failed for '${job.name}': $errMsg")
            val failed = job.copy(
                state = if (JobStateMachine.canTransition(job.state, JobState.FAILED)) JobState.FAILED else job.state,
                error = ErrorInfo(
                    code = "DOWNLOAD_FAILED",
                    category = ErrorCategory.TRANSFER,
                    message = errMsg,
                    retrySafe = true,
                ),
                updatedAtMs = System.currentTimeMillis(),
            )
            database.upsertTransferJob(failed)
            onJobUpdate(failed)
        }
    }

    fun createPartChunkFetcher(userId: Long, homeDc: Int): PartChunkFetcher {
        val maxEntries = 16
        val lru = object : LinkedHashMap<String, ByteArray>(maxEntries, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ByteArray>?): Boolean = size > maxEntries
        }
        return object : PartChunkFetcher {
            override fun fetchChunk(part: FilePartRecord, alignedOffset: Long, limit: Int): ByteArray {
                val key = "${part.fileId}:${part.partNo}:$alignedOffset:$limit"
                synchronized(lru) {
                    lru[key]?.let { return it }
                }
                val bytes = runBlocking {
                    var currentPart = part
                    var fileRef = database.loadPartFileRef(part.fileId, part.partNo)
                    if (currentPart.tgDocId == null || currentPart.tgAccessHash == null || fileRef == null) {
                        refreshPartMetadata(userId, homeDc, listOf(currentPart))
                        currentPart = database.getFileDetail(part.fileId)?.parts?.firstOrNull { it.partNo == part.partNo } ?: currentPart
                        fileRef = database.loadPartFileRef(part.fileId, part.partNo) ?: ByteArray(0)
                    }
                    fetchChunkWithRefresh(userId, homeDc, currentPart, fileRef, alignedOffset, limit).first
                }
                synchronized(lru) {
                    lru[key] = bytes
                }
                return bytes
            }
        }
    }

    /**
     * Stage 4 (M-4): downloads one part from a CDN DC after a fileCdnRedirect.
     * Sends upload.getCdnFile on a dedicated CDN connection (endpoint learned from
     * help.getConfig dcOptions with cdn=true), decrypts AES-256-CTR, verifies the
     * redirect SHA-256 hashes, and answers cdnFileReuploadNeeded demands by asking
     * the origin DC to reupload (bounded by [CdnParts.MAX_CDN_REUPLOADS]).
     */
    private suspend fun fetchCdnChunk(
        userId: Long,
        authHomeDc: Int,
        originDc: Int,
        redirect: UploadFileResult.CdnRedirect,
        offset: Long,
        limit: Int,
        expectedRemaining: Int?,
    ): ByteArray {
        var reuploads = 0
        while (true) {
            val conn = clientPool.connection(
                ownerKind = "cdn",
                ownerId = userId,
                dcId = redirect.dcId,
                lane = "cdn",
                cdn = true,
            )
            when (val res = conn.invoke(
                function = ApiFunctions.uploadGetCdnFile(redirect.fileToken, offset, limit),
                methodFamily = "upload",
            )) {
                is CdnFileResult.Data -> return CdnParts.decryptAndTrim(
                    encryptionKey = redirect.encryptionKey,
                    encryptionIv = redirect.encryptionIv,
                    offset = offset,
                    ciphertext = res.bytes,
                    fileHashes = redirect.fileHashes,
                    expectedPlainSize = expectedRemaining,
                )
                is CdnFileResult.ReuploadNeeded -> {
                    if (!CdnParts.shouldReupload(reuploads)) {
                        throw IllegalStateException(
                            "CDN part at offset $offset still demands reupload after $reuploads attempts",
                        )
                    }
                    reuploads++
                    clientPool.invokeWithMigration(
                        ownerKind = "user",
                        ownerId = userId,
                        homeDc = originDc,
                        function = ApiFunctions.uploadReuploadCdnFile(redirect.fileToken, res.requestToken),
                        methodFamily = "upload", mediaDc = true,
                        lane = "dl",
                        authHomeDc = authHomeDc,
                    )
                }
            }
        }
    }

    private suspend fun fetchChunkWithRefresh(
        userId: Long,
        homeDc: Int,
        part: FilePartRecord,
        initialFileRef: ByteArray,
        alignedOffset: Long,
        limit: Int,
    ): Pair<ByteArray, ByteArray> {
        val docId = part.tgDocId ?: throw IllegalStateException("tg_doc_id kosong untuk part ${part.partNo}")
        val accessHash = part.tgAccessHash ?: throw IllegalStateException("tg_access_hash kosong untuk part ${part.partNo}")
        val dcId = part.tgDcId ?: homeDc
        val loc = InputDocumentFileLocation(docId, accessHash, initialFileRef)
        fun expectedRemaining(totalSize: Long?): Int? {
            val remaining = totalSize?.minus(alignedOffset) ?: return null
            return if (remaining in 0..limit.toLong()) remaining.toInt() else null
        }
        return try {
            val res = clientPool.invokeWithMigration(
                ownerKind = "user",
                ownerId = userId,
                homeDc = dcId,
                function = ApiFunctions.uploadGetFile(loc, alignedOffset, limit, precise = false, cdnSupported = true),
                methodFamily = "upload", mediaDc = true,
                lane = "dl",
                authHomeDc = homeDc,
            )
            when (res) {
                is UploadFileResult.Data -> res.bytes to initialFileRef
                is UploadFileResult.CdnRedirect -> fetchCdnChunk(
                    userId = userId,
                    authHomeDc = homeDc,
                    originDc = dcId,
                    redirect = res,
                    offset = alignedOffset,
                    limit = limit,
                    expectedRemaining = expectedRemaining(part.plainSize),
                ) to initialFileRef
            }
        } catch (e: MtprotoRpcException) {
            if (e.rpcMessage.contains("FILE_REFERENCE_", ignoreCase = true)) {
                val refreshedDoc = refreshPartMetadata(userId, homeDc, listOf(part)).values.firstOrNull()
                    ?: throw e
                val retryLoc = InputDocumentFileLocation(refreshedDoc.id, refreshedDoc.accessHash, refreshedDoc.fileReference)
                val retryRes = clientPool.invokeWithMigration(
                    ownerKind = "user",
                    ownerId = userId,
                    homeDc = refreshedDoc.dcId,
                    function = ApiFunctions.uploadGetFile(retryLoc, alignedOffset, limit, precise = false, cdnSupported = true),
                    methodFamily = "upload", mediaDc = true,
                    lane = "dl",
                    authHomeDc = homeDc,
                )
                when (retryRes) {
                    is UploadFileResult.Data -> retryRes.bytes to refreshedDoc.fileReference
                    is UploadFileResult.CdnRedirect -> fetchCdnChunk(
                        userId = userId,
                        authHomeDc = homeDc,
                        originDc = refreshedDoc.dcId,
                        redirect = retryRes,
                        offset = alignedOffset,
                        limit = limit,
                        expectedRemaining = expectedRemaining(refreshedDoc.size),
                    ) to refreshedDoc.fileReference
                }
            } else {
                throw e
            }
        }
    }

    suspend fun refreshPartMetadata(
        userId: Long,
        homeDc: Int,
        parts: List<FilePartRecord>,
    ): Map<Pair<String, Int>, TgDocumentInfo> {
        if (parts.isEmpty()) return emptyMap()
        val updated = LinkedHashMap<Pair<String, Int>, TgDocumentInfo>()
        val byChannel = parts.groupBy { it.channelId }
        for ((channelId, chParts) in byChannel) {
            val chHash = resolveChannelAccessHash("user", userId, channelId) ?: continue
            val inputChannel = InputChannel(channelId, chHash)
            for (batch in chParts.chunked(100)) {
                val ids = batch.map { it.messageId }.distinct()
                val raw = try {
                    clientPool.invokeWithMigration(
                        ownerKind = "user",
                        ownerId = userId,
                        homeDc = homeDc,
                        function = ApiFunctions.channelsGetMessages(inputChannel, ids),
                        methodFamily = "channels",
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    null
                } ?: continue
                val messagesById = DriveTlDecoder.extractMessages(raw).associateBy { it.id }
                for (p in batch) {
                    val doc = messagesById[p.messageId]?.document ?: continue
                    database.updatePartMetadata(p.fileId, p.partNo, doc.id, doc.accessHash, doc.dcId, doc.size, doc.fileReference)
                    updated[p.fileId to p.partNo] = doc
                }
            }
        }
        return updated
    }

    /**
     * Fetches the best available Telegram thumbnail for a document part.
     * Returns (bytes, isStripped) where isStripped=false means a full JPEG/WebP thumbnail.
     */
    suspend fun fetchDocumentThumbnail(
        userId: Long,
        homeDc: Int,
        part: FilePartRecord,
    ): Pair<ByteArray, Boolean>? {
        val doc = refreshPartMetadata(userId, homeDc, listOf(part)).values.firstOrNull() ?: return null
        // Satu retry terikat: bila crisp gagal karena file_reference berputar di antara
        // refresh dan upload.getFile (FILE_REFERENCE_EXPIRED), muat ulang metadata sekali
        // lalu coba lagi dengan reference segar — bukan langsung menyerah ke stripped/null.
        fetchCrispThumbnail(userId, homeDc, doc)?.let { return it }
        val refreshed = refreshPartMetadata(userId, homeDc, listOf(part)).values.firstOrNull() ?: doc
        fetchCrispThumbnail(userId, homeDc, refreshed)?.let { return it }
        return refreshed.strippedThumb?.takeIf { it.size >= 3 }?.let { it to true }
    }

    /** Unduh thumbnail ukuran penuh; null bila gagal (eksal apa pun) — pemanggil yang retry. */
    private suspend fun fetchCrispThumbnail(
        userId: Long,
        homeDc: Int,
        doc: TgDocumentInfo,
    ): Pair<ByteArray, Boolean>? {
        val thumbType = doc.thumbSizeType?.takeIf { it.isNotEmpty() } ?: return null
        run {
            val crisp = runCatching {
                val loc = InputDocumentFileLocation(doc.id, doc.accessHash, doc.fileReference, thumbSize = thumbType)
                val out = java.io.ByteArrayOutputStream()
                var offset = 0L
                val chunkLimit = 128 * 1024
                val maxTotal = 512 * 1024
                while (offset < maxTotal) {
                    val res = clientPool.invokeWithMigration(
                        ownerKind = "user",
                        ownerId = userId,
                        homeDc = doc.dcId,
                        function = ApiFunctions.uploadGetFile(loc, offset, chunkLimit, precise = false),
                        methodFamily = "upload", mediaDc = true,
                        lane = "dl",
                        authHomeDc = homeDc,
                    )
                    when (res) {
                        is UploadFileResult.Data -> {
                            if (res.bytes.isNotEmpty()) out.write(res.bytes)
                            if (res.bytes.size < chunkLimit) break
                            offset += res.bytes.size
                        }
                        is UploadFileResult.CdnRedirect -> {
                            val cdnBytes = fetchCdnChunk(
                                userId = userId,
                                authHomeDc = homeDc,
                                originDc = doc.dcId,
                                redirect = res,
                                offset = offset,
                                limit = chunkLimit,
                                expectedRemaining = null,
                            )
                            if (cdnBytes.isNotEmpty()) out.write(cdnBytes)
                            if (cdnBytes.size < chunkLimit) break
                            offset += cdnBytes.size
                        }
                    }
                }
                out.toByteArray().takeIf { it.size >= 32 }
            }.getOrNull()
            if (crisp != null) return crisp to false
        }
        return null
    }

    suspend fun backfillPartSizes(userId: Long, homeDc: Int): Int {
        var totalUpdated = 0
        while (true) {
            val missing = database.listPartsMissingSize(200)
            if (missing.isEmpty()) break
            val updated = refreshPartMetadata(userId, homeDc, missing)
            totalUpdated += updated.size
            if (updated.isEmpty()) break
        }
        logger.log("INFO", "Backfill", "Updated metadata for $totalUpdated parts from Telegram")
        return totalUpdated
    }

    suspend fun verifyRemoteFileSample(
        userId: Long,
        homeDc: Int,
        detail: FileDetail,
        fullRead: Boolean,
    ): VerificationSampleResult {
        val sortedParts = detail.parts.sortedBy { it.partNo }
        if (sortedParts.isEmpty()) {
            return VerificationSampleResult(
                fileId = detail.item.id,
                fileName = detail.item.name,
                category = detail.item.category.name,
                sizeBytes = detail.item.sizeBytes,
                bytesRead = 0L,
                passed = false,
                integrityMode = "NO_PARTS",
                errorCode = "NO_PARTS",
                errorMessage = "Tidak ada part Telegram",
            )
        }
        var totalRead = 0L
        return try {
            for (part in sortedParts) {
                var p = part
                var ref = database.loadPartFileRef(p.fileId, p.partNo)
                if (p.tgDocId == null || p.tgAccessHash == null || ref == null) {
                    refreshPartMetadata(userId, homeDc, listOf(p))
                    p = database.getFileDetail(detail.item.id)?.parts?.firstOrNull { it.partNo == part.partNo } ?: p
                    ref = database.loadPartFileRef(p.fileId, p.partNo) ?: ByteArray(0)
                }
                val size = p.plainSize ?: return VerificationSampleResult(
                    fileId = detail.item.id,
                    fileName = detail.item.name,
                    category = detail.item.category.name,
                    sizeBytes = detail.item.sizeBytes,
                    bytesRead = totalRead,
                    passed = false,
                    integrityMode = "REMOTE_READ",
                    errorCode = "MISSING_PART_SIZE",
                    errorMessage = "Jalankan Backfill Part Sizes terlebih dahulu",
                )
                var safeRef: ByteArray = ref
                if (fullRead) {
                    var offset = 0L
                    while (offset < size) {
                        val (chunk, newRef) = fetchChunkWithRefresh(userId, homeDc, p, safeRef, offset, UploadGetFileAlignment.ONE_MIB)
                        safeRef = newRef
                        if (chunk.isEmpty()) break
                        totalRead += chunk.size
                        offset += chunk.size
                        if (chunk.size < UploadGetFileAlignment.ONE_MIB) break
                    }
                } else {
                    val (firstChunk, _) = fetchChunkWithRefresh(userId, homeDc, p, safeRef, 0L, UploadGetFileAlignment.ONE_MIB)
                    totalRead += firstChunk.size
                    if (size > UploadGetFileAlignment.ONE_MIB) {
                        val (lastAligned, _) = UploadGetFileAlignment.alignBlockRequest((size - 1L).coerceAtLeast(0L))
                        val (lastChunk, _) = fetchChunkWithRefresh(userId, homeDc, p, safeRef, lastAligned, UploadGetFileAlignment.ONE_MIB)
                        totalRead += lastChunk.size
                    }
                }
            }
            VerificationSampleResult(
                fileId = detail.item.id,
                fileName = detail.item.name,
                category = detail.item.category.name,
                sizeBytes = detail.item.sizeBytes,
                bytesRead = totalRead,
                passed = true,
                integrityMode = if (fullRead) "REMOTE_FULL_READ" else "REMOTE_EDGE_PROBE",
            )
        } catch (t: Throwable) {
            VerificationSampleResult(
                fileId = detail.item.id,
                fileName = detail.item.name,
                category = detail.item.category.name,
                sizeBytes = detail.item.sizeBytes,
                bytesRead = totalRead,
                passed = false,
                integrityMode = if (fullRead) "REMOTE_FULL_READ" else "REMOTE_EDGE_PROBE",
                errorCode = "REMOTE_READ_FAILED",
                errorMessage = AuthErrorFormatter.format(t),
            )
        }
    }

    suspend fun syncIndexChannel(userId: Long, homeDc: Int): SyncStatus {
        val indexChannel = database.getIndexChannel() ?: return database.getSyncStatus()
        val chHash = resolveChannelAccessHash("user", userId, indexChannel.channelId) ?: return database.getSyncStatus()
        val peer = InputPeer.Channel(indexChannel.channelId, chHash)
        val status = database.getSyncStatus()

        run {
            val pending = database.listPendingSyncOutbox(200)
            if (pending.isNotEmpty()) {
                val ops = pending.map { row ->
                    val obj = runCatching { json.parseToJsonElement(row.payloadJson).jsonObject }.getOrNull()
                    SyncOp(
                        opId = row.opId,
                        deviceId = row.deviceId,
                        lamportTs = row.lamportTs,
                        kind = row.opKind,
                        targetId = obj?.get("id")?.jsonPrimitive?.contentOrNull.orEmpty(),
                        name = obj?.get("name")?.jsonPrimitive?.contentOrNull,
                        parentId = obj?.get("parentId")?.jsonPrimitive?.contentOrNull,
                        bookmarked = obj?.get("bookmarked")?.jsonPrimitive?.booleanOrNull,
                        viewPositionMs = obj?.get("pos")?.jsonPrimitive?.longOrNull,
                        viewDurationMs = obj?.get("dur")?.jsonPrimitive?.longOrNull,
                    )
                }
                val (wrapped, sha256) = SyncWireFormat.wrapPayload(merger.exportJsonl(ops))
                val caption = SyncWireFormat.encodeDeltaCaption(
                    devId = status.deviceId,
                    fromLamport = ops.minOf { it.lamportTs },
                    toLamport = ops.maxOf { it.lamportTs },
                    ops = ops.size,
                    sha256 = sha256,
                )
                val tgFileId = rng.nextLong().let { if (it == 0L) 1L else it }
                val sliceCount = TransferPlanner.sliceCount(wrapped.size.toLong().coerceAtLeast(1L))
                val md5 = MessageDigest.getInstance("MD5")
                for (i in 0 until sliceCount) {
                    val start = i * TransferPlanner.SLICE_SIZE_BYTES
                    val end = minOf(wrapped.size, start + TransferPlanner.SLICE_SIZE_BYTES)
                    val chunk = wrapped.copyOfRange(start, end)
                    md5.update(chunk)
                    clientPool.invokeWithMigration(
                        ownerKind = "user",
                        ownerId = userId,
                        homeDc = homeDc,
                        function = ApiFunctions.uploadSaveFilePart(tgFileId, i, chunk),
                        methodFamily = "upload", mediaDc = true,
                    )
                }
                val md5Hex = md5.digest().joinToString("") { "%02x".format(it) }
                val raw = clientPool.invokeWithMigration(
                    ownerKind = "user",
                    ownerId = userId,
                    homeDc = homeDc,
                    function = ApiFunctions.messagesSendUploadedDocument(
                        peer = peer,
                        fileId = tgFileId,
                        parts = sliceCount,
                        storedName = "delta-${ops.maxOf { it.lamportTs }}.tdsy",
                        mimeType = "application/octet-stream",
                        isBig = false,
                        randomId = rng.nextLong().let { if (it == 0L) 1L else it },
                        caption = caption,
                        md5Checksum = md5Hex,
                    ),
                    methodFamily = "messages",
                )
                val msgId = DriveTlDecoder.extractMessageIdsFromUpdates(raw).firstOrNull()
                    ?: DriveTlDecoder.extractMessages(raw).firstOrNull()?.id
                database.markSyncOpsFlushed(pending.map { it.opId })
                database.updateSyncCursors(null, msgId)
                logger.log("INFO", "Sync", "Pushed ${ops.size} sync ops to index channel ${indexChannel.channelId} (msg=$msgId)")
            }
        }

        // Pull recent delta messages from index channel.
        val histRaw = runCatching {
            clientPool.invokeWithMigration(
                ownerKind = "user",
                ownerId = userId,
                homeDc = homeDc,
                function = ApiFunctions.messagesGetHistory(peer, offsetId = 0, limit = 50),
                methodFamily = "messages",
            )
        }.getOrNull() ?: return database.getSyncStatus()

        val messages = DriveTlDecoder.extractMessages(histRaw)
            .filter { it.text.startsWith("#td-delta-v1") && it.document != null }
            .sortedBy { it.id }

        var newestMsgId: Int? = status.lastDeltaMsgId
        var appliedCount = 0
        for (msg in messages) {
            if (status.lastDeltaMsgId != null && msg.id <= status.lastDeltaMsgId!!) continue
            val doc = msg.document ?: continue
            val expectedSha = Regex("sha256=([0-9a-fA-F]{64})").find(msg.text)?.groupValues?.getOrNull(1) ?: continue
            val data = try {
                val loc = InputDocumentFileLocation(doc.id, doc.accessHash, doc.fileReference)
                val totalSize = doc.size.coerceAtLeast(0L)
                val out = ByteArrayOutputStream(totalSize.coerceIn(0L, 4L * 1024L * 1024L).toInt())
                var offset = 0L
                var aborted = false
                while (true) {
                    val res = clientPool.invokeWithMigration(
                        ownerKind = "user",
                        ownerId = userId,
                        homeDc = doc.dcId,
                        function = ApiFunctions.uploadGetFile(loc, offset, UploadGetFileAlignment.ONE_MIB),
                        methodFamily = "upload", mediaDc = true,
                        authHomeDc = homeDc,
                    )
                    val chunk = (res as? UploadFileResult.Data)?.bytes
                    if (chunk == null) {
                        aborted = true
                        break
                    }
                    if (chunk.isEmpty()) break
                    out.write(chunk)
                    offset += chunk.size
                    if (chunk.size < UploadGetFileAlignment.ONE_MIB || (totalSize > 0L && offset >= totalSize)) break
                }
                if (aborted) null else out.toByteArray()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                null
            } ?: continue
            val rawJsonl = runCatching { SyncWireFormat.unwrapPayload(data, expectedSha) }.getOrNull() ?: continue
            val ops = runCatching { merger.parseJsonl(rawJsonl) }.getOrDefault(emptyList())
            for (op in ops) {
                if (database.markOpAppliedIfNew(op.opId)) {
                    appliedCount++
                    runCatching { applyRemoteOp(op) }
                }
            }
            if (newestMsgId == null || msg.id > newestMsgId) newestMsgId = msg.id
        }
        database.updateSyncCursors(null, newestMsgId)
        if (appliedCount > 0) {
            logger.log("INFO", "Sync", "Applied $appliedCount remote sync ops from index channel ${indexChannel.channelId}")
        }
        return database.getSyncStatus()
    }

    private suspend fun applyRemoteOp(op: SyncOp) {
        if (op.targetId.isBlank()) return
        database.applyRemoteSyncOpNoOutbox(
            kind = op.kind,
            targetId = op.targetId,
            lamportTs = op.lamportTs,
            originDeviceId = op.deviceId,
            name = op.name,
            parentId = op.parentId,
            bookmarked = op.bookmarked,
            viewPositionMs = op.viewPositionMs,
            viewDurationMs = op.viewDurationMs,
        )
    }

    /**
     * Read-only paginated channel document scanner using the authenticated USER session.
     * Bots cannot call messages.getHistory, so this strictly uses ownerKind = "user".
     */
    fun createChannelHistorySource(userId: Long, homeDc: Int): ChannelHistorySource =
        object : ChannelHistorySource {
            override suspend fun fetchDocumentPage(
                channelId: Long,
                offsetId: Int,
                limit: Int,
            ): Pair<List<vaultline.model.ScanCandidateMessage>, Boolean> {
                val page = fetchHistoryPage(channelId, offsetId, limit)
                return page.documents to page.hasMore
            }

            override suspend fun fetchHistoryPage(
                channelId: Long,
                offsetId: Int,
                limit: Int,
            ): ChannelHistoryPage {
                val clampedLimit = limit.coerceIn(1, 100)
                val chHash = resolveChannelAccessHash("user", userId, channelId)
                    ?: runCatching {
                        discoverAccountChannels(userId, homeDc, includeArchived = true, maxPagesPerFolder = 5)
                        resolveChannelAccessHash("user", userId, channelId)
                    }.getOrNull()
                    ?: throw IllegalStateException("Access hash channel tidak ditemukan untuk $channelId. Coba jalankan Sinkronisasi Channel Akun terlebih dahulu.")
                val peer = InputPeer.Channel(channelId, chHash)
                val raw = clientPool.invokeWithMigration(
                    ownerKind = "user",
                    ownerId = userId,
                    homeDc = homeDc,
                    function = ApiFunctions.messagesGetHistory(peer, offsetId = offsetId, limit = clampedLimit),
                    methodFamily = "messages",
                )
                val messages = DriveTlDecoder.extractMessages(raw)
                val docs = messages.mapNotNull { msg ->
                    val doc = msg.document ?: return@mapNotNull null
                    val docFileName = doc.fileName?.trim()?.takeIf { it.isNotEmpty() }
                    val captionName = msg.text.lineSequence().firstOrNull()?.trim()?.takeIf { it.isNotEmpty() && !it.startsWith("#") }
                    val ext = when {
                        doc.mimeType.contains("pdf", ignoreCase = true) -> ".pdf"
                        doc.mimeType.contains("mp4", ignoreCase = true) -> ".mp4"
                        doc.mimeType.contains("mkv", ignoreCase = true) || doc.mimeType.contains("matroska", ignoreCase = true) -> ".mkv"
                        doc.mimeType.contains("zip", ignoreCase = true) -> ".zip"
                        doc.mimeType.contains("jpeg", ignoreCase = true) -> ".jpg"
                        doc.mimeType.contains("png", ignoreCase = true) -> ".png"
                        doc.mimeType.contains("epub", ignoreCase = true) -> ".epub"
                        else -> ".bin"
                    }
                    val safeName = vaultline.model.PathSanitizer.sanitizeFileName(
                        docFileName ?: captionName ?: "msg_${msg.id}$ext",
                        fallback = "msg_${msg.id}$ext",
                    )
                    vaultline.model.ScanCandidateMessage(
                        channelId = channelId,
                        messageId = msg.id,
                        docId = doc.id,
                        accessHash = doc.accessHash,
                        dcId = doc.dcId,
                        fileName = safeName,
                        mimeType = doc.mimeType,
                        sizeBytes = doc.size,
                        dateEpochSec = doc.date,
                        fileRefHex = doc.fileReference.joinToString("") { "%02x".format(it) },
                    )
                }
                return ChannelHistoryPage(
                    documents = docs,
                    rawMessageCount = messages.size,
                    oldestMessageId = messages.minOfOrNull { it.id },
                    hasMore = messages.size >= clampedLimit,
                )
            }
        }

    suspend fun executePendingDeletes(userId: Long, homeDc: Int, graceHours: Int): Int {
        val now = System.currentTimeMillis()
        val expired = database.listPendingDeletes(graceHours).filter { it.executeAfterMs <= now }
        if (expired.isEmpty()) return 0
        var deletedCount = 0
        for ((channelId, items) in expired.groupBy { it.channelId }) {
            val chHash = resolveChannelAccessHash("user", userId, channelId) ?: continue
            val inputChannel = InputChannel(channelId, chHash)
            for (batch in items.chunked(100)) {
                val ids = batch.map { it.messageId }
                val res = runCatching {
                    clientPool.invokeWithMigration(
                        ownerKind = "user",
                        ownerId = userId,
                        homeDc = homeDc,
                        function = ApiFunctions.channelsDeleteMessages(inputChannel, ids),
                        methodFamily = "channels",
                    )
                }
                if (res.isSuccess) {
                    for (entry in batch) {
                        database.cancelPendingDelete(entry.channelId, entry.messageId)
                        deletedCount++
                    }
                }
            }
        }
        if (deletedCount > 0) {
            logger.log("INFO", "Purge", "Executed $deletedCount expired remote Telegram deletes")
        }
        return deletedCount
    }

    private fun readExactUpTo(input: InputStream, maxBytes: Int): ByteArray {
        val buf = ByteArray(maxBytes)
        var offset = 0
        while (offset < maxBytes) {
            val n = input.read(buf, offset, maxBytes - offset)
            if (n <= 0) break
            offset += n
        }
        return if (offset == maxBytes) buf else buf.copyOf(offset)
    }

    private fun guessMimeType(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "mov" -> "video/quicktime"
            "webm" -> "video/webm"
            "mp3" -> "audio/mpeg"
            "m4a", "aac" -> "audio/mp4"
            "flac" -> "audio/flac"
            "ogg", "opus" -> "audio/ogg"
            "wav" -> "audio/wav"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "pdf" -> "application/pdf"
            "txt", "md", "log" -> "text/plain"
            "json" -> "application/json"
            "zip" -> "application/zip"
            else -> "application/octet-stream"
        }
    }

    private fun categorize(name: String): FileCategory {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "mp4", "m4v", "mkv", "mov", "webm", "avi" -> FileCategory.VIDEO
            "mp3", "m4a", "aac", "flac", "ogg", "opus", "wav" -> FileCategory.AUDIO
            "jpg", "jpeg", "png", "webp", "gif", "heic", "bmp" -> FileCategory.IMAGE
            "pdf", "txt", "md", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "csv" -> FileCategory.DOCUMENT
            "zip", "rar", "7z", "tar", "gz", "xz" -> FileCategory.ARCHIVE
            else -> FileCategory.OTHER
        }
    }
}
