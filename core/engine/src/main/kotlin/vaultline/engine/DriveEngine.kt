/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.engine

/**
 * Mesin utama Vaultline yang nyambungin SQLite, MTProto pool, scheduler bot, LoopbackRangeServer, downloader HTTP/torrent lengkap sama pause-resume-cancel, resolver folder backup, importer, dan pembersihan aman pas ganti akun.
 */

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.Closeable
import java.util.concurrent.atomic.AtomicReference
import vaultline.downloader.bt.MainlineDhtClient
import vaultline.botpool.BotPoolScheduler
import vaultline.client.FloodWaitController
import vaultline.client.MtprotoClientMetadata
import vaultline.client.MtprotoClientPool
import vaultline.client.MtprotoRpcException
import vaultline.client.ProxyConfig
import vaultline.client.ProxyProbe
import vaultline.client.ScopedWriteGateState
import vaultline.client.SessionStore
import vaultline.client.SntpClock
import vaultline.db.FileViewerMeta
import vaultline.db.SecretSealer
import vaultline.db.VaultDatabase
import vaultline.importer.PostgresDirectImporter
import vaultline.importer.TeldriveImporter
import vaultline.model.AppSettingsSnapshot
import vaultline.model.AuthState
import vaultline.model.AuthStep
import vaultline.model.BackupCandidate
import vaultline.model.BackupRule
import vaultline.model.BotItem
import vaultline.model.BotPreset
import vaultline.model.BotStatus
import vaultline.model.CacheCategory
import vaultline.model.CacheStats
import vaultline.model.ChannelItem
import vaultline.model.ConnectionState
import vaultline.model.DriveEvent
import vaultline.model.EngineError
import vaultline.model.FileCategory
import vaultline.model.FileDetail
import vaultline.model.FileItem
import vaultline.model.FileNames
import vaultline.model.FileStatus
import vaultline.model.ImportReport
import vaultline.model.JobState
import vaultline.model.Page
import vaultline.model.PauseReason
import vaultline.model.PendingDeleteItem
import vaultline.model.ProxyItem
import vaultline.model.ProxyProbeResult
import vaultline.model.Redactor
import vaultline.model.SearchFilter
import vaultline.model.SelfCheckItem
import vaultline.model.SelfCheckStatus
import vaultline.model.ShareItem
import vaultline.model.SortSpec
import vaultline.model.StorageSummary
import vaultline.model.SyncOutboxItem
import vaultline.model.SyncStatus
import vaultline.model.TransferJob
import vaultline.model.TransferKind
import vaultline.model.Uuids
import vaultline.model.VerificationReport
import vaultline.model.VerificationSampleResult
import vaultline.mtproto.AuthKeyRecord
import vaultline.mtproto.Srp6a
import vaultline.stream.LoopbackRangeServer
import vaultline.stream.PartChunkFetcher
import vaultline.stream.RangeReader
import vaultline.sync.DeterministicMerger
import vaultline.tl.AccountPasswordInfo
import vaultline.tl.ApiFunctions
import vaultline.tl.AuthAuthorizationResult
import vaultline.tl.AuthLoginTokenResult
import vaultline.tl.AuthSentCodeResult
import vaultline.tl.QrLoginUri
import vaultline.tl.TL_LAYER
import vaultline.tl.TgUserInfo
import vaultline.tl.DriveTlDecoder
import vaultline.tl.TlUpdateInspector
import vaultline.db.listDownloadTasks
import vaultline.db.listDriveEncryptionKeys
import vaultline.db.listTorrents
import vaultline.db.loadChannelScanCursor
import vaultline.db.loadDownloadSegments
import vaultline.db.loadDriveEncryptionKeyBytes
import vaultline.db.loadTorrentBitmask
import vaultline.db.loadTorrentMetainfo
import vaultline.db.replaceDownloadSegments
import vaultline.db.saveDriveEncryptionKey
import vaultline.db.setActiveDriveEncryptionKey
import vaultline.db.updateTorrentFilePriority
import vaultline.db.upsertDownloadTask
import vaultline.db.upsertTorrent
import vaultline.downloader.bt.BitTorrentPeerDownloader
import vaultline.downloader.bt.MagnetParser
import vaultline.downloader.bt.PeerWireProtocol
import vaultline.downloader.bt.TorrentMetadataParser
import vaultline.downloader.bt.TrackerClient
import vaultline.downloader.http.HttpDownloadRequest
import vaultline.downloader.http.HttpSegmentDownloader
import vaultline.model.AllChannelsScanReport
import vaultline.model.AutoFolderTemplate
import vaultline.model.ChannelDiscoveryResult
import vaultline.model.ChannelScanCursorState
import vaultline.model.ChannelScanSummary
import vaultline.model.DownloadTaskItem
import vaultline.model.DownloadTaskKind
import vaultline.model.DownloadTaskState
import vaultline.model.DriveEncryptionKeyItem
import vaultline.model.EncryptedConfigPayload
import vaultline.model.PathSanitizer
import vaultline.model.ScanCandidateGroup
import vaultline.model.TorrentFileItem
import vaultline.model.TorrentFilePriority
import vaultline.model.TorrentItem
import vaultline.stream.PlainRangeInterceptor
import java.io.File
import java.net.InetSocketAddress
import java.net.Proxy
import java.security.MessageDigest
import java.util.Base64
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedDeque
import kotlin.random.Random

class RingLogger(private val maxEntries: Int = 2000) {
    private val entries = ConcurrentLinkedDeque<String>()

    fun log(level: String, tag: String, message: String) {
        val redacted = Redactor.redact(message)
        val line = "${System.currentTimeMillis()} [$level/$tag] $redacted"
        entries.addLast(line)
        while (entries.size > maxEntries) entries.pollFirst()
    }

    fun snapshot(): List<String> = entries.toList()

    fun exportText(): String = buildString {
        appendLine("Vaultline Diagnostic Export (TL_LAYER=$TL_LAYER)")
        for (line in entries) appendLine(line)
    }

    fun approxBytes(): Long = entries.sumOf { it.length.toLong() + 1L }

    fun clear() = entries.clear()
}

object BackupMatcher {
    fun shouldExclude(name: String, globs: List<String>): Boolean =
        globs.any { globToRegex(it).matches(name) }

    fun evaluate(candidates: List<BackupCandidate>, rule: BackupRule): List<BackupCandidate> =
        candidates.filter { !shouldExclude(it.displayName, rule.exclusions) }

    private fun globToRegex(glob: String): Regex {
        val sb = StringBuilder("^")
        for (ch in glob.trim()) {
            when (ch) {
                '*' -> sb.append(".*")
                '?' -> sb.append('.')
                '\\', '.', '(', ')', '+', '|', '^', '$', '@', '%', '[', ']', '{', '}' -> sb.append('\\').append(ch)
                else -> sb.append(ch)
            }
        }
        sb.append('$')
        return Regex(sb.toString(), RegexOption.IGNORE_CASE)
    }
}

interface DriveGateway {
    val authState: StateFlow<AuthState>
    val connectionState: StateFlow<ConnectionState>
    val settings: StateFlow<AppSettingsSnapshot>
    val events: SharedFlow<DriveEvent>
    val logger: RingLogger

    suspend fun open()
    suspend fun shutdown()
    suspend fun saveApiCredentials(apiId: Int, apiHash: String, useTestDc: Boolean)
    suspend fun setTestDcEnabled(enabled: Boolean)
    suspend fun hasApiCredentials(): Boolean
    suspend fun startQrLogin(): AuthState
    suspend fun cancelQrLogin()
    suspend fun sendCode(phone: String): AuthState
    suspend fun resendCode(): AuthState
    suspend fun submitCode(code: String): AuthState
    suspend fun submitPassword(password: CharArray): AuthState
    suspend fun logout()
    suspend fun completeChannelSetup()

    suspend fun list(parentId: String?, sort: SortSpec = SortSpec(), cursor: String? = null, limit: Int = 100, categoryFilter: FileCategory? = null): Page<FileItem>
    suspend fun getDetail(fileId: String): FileDetail?
    suspend fun search(query: String, filter: SearchFilter = SearchFilter()): Page<FileItem>
    suspend fun recent(): List<FileItem>
    suspend fun continueWatching(): List<FileItem>
    suspend fun bookmarks(): List<FileItem>
    suspend fun offlinePins(): List<FileItem>
    suspend fun trashList(): List<FileItem>
    suspend fun gallery(offset: Int = 0, limit: Int = 120, categoryFilter: FileCategory? = null): Page<FileItem>
    suspend fun galleryCount(categoryFilter: FileCategory? = null): Long
    suspend fun storageSummary(): StorageSummary

    suspend fun createFolder(parentId: String?, name: String): FileItem
    suspend fun saveNote(parentId: String?, fileName: String, content: String, existingFileId: String? = null): FileItem
    suspend fun readNoteContent(fileId: String): String?
    suspend fun rename(fileId: String, newName: String)
    suspend fun moveItems(ids: List<String>, targetParentId: String?)
    suspend fun copyItems(ids: List<String>, targetParentId: String?)
    suspend fun trash(ids: List<String>)
    suspend fun restore(ids: List<String>)
    suspend fun purge(ids: List<String>)
    suspend fun pendingDeletes(): List<PendingDeleteItem>
    suspend fun cancelPurge(channelId: Long, messageId: Int)
    suspend fun setBookmark(fileId: String, bookmarked: Boolean)
    suspend fun setOfflinePin(fileId: String, pinned: Boolean)
    suspend fun setViewState(fileId: String, positionMs: Long, durationMs: Long)

    suspend fun enqueueUpload(localUri: String, name: String, sizeBytes: Long, parentId: String?): TransferJob
    suspend fun enqueueDownload(fileId: String, localUri: String): TransferJob
    suspend fun pauseJob(jobId: String, reason: PauseReason = PauseReason.USER)
    suspend fun resumeJob(jobId: String)
    suspend fun cancelJob(jobId: String)
    suspend fun retryJob(jobId: String)
    suspend fun jobs(): List<TransferJob>

    suspend fun createStreamUrl(fileId: String, ttlSeconds: Int = 21_600): String
    fun revokeStreamUrl(url: String)
    fun revokeAllStreamUrls()
    fun isRangeServerServing(): Boolean = false
    fun isStreamingBusy(): Boolean = false
    fun lastStreamActivityMs(): Long = 0L
    suspend fun readFileRange(fileId: String, offset: Long, length: Int): ByteArray
    suspend fun downloadFileToCache(
        fileId: String,
        category: CacheCategory,
        fileNameHint: String? = null,
        onProgress: (Long, Long) -> Unit = { _, _ -> },
    ): File
    suspend fun fetchLightStrippedThumb(fileId: String): ByteArray?
    suspend fun fetchRemoteThumbnail(fileId: String): Pair<ByteArray, Boolean>? = null
    suspend fun loadFileViewerMeta(fileId: String): FileViewerMeta?
    suspend fun saveFileViewerMeta(meta: FileViewerMeta)
    suspend fun clearStreamCacheForFile(fileId: String)
    suspend fun evictCacheIfNeeded()

    suspend fun addBot(token: String, preset: BotPreset = BotPreset.BALANCED): BotItem
    suspend fun removeBot(botId: Long)
    suspend fun bots(): List<BotItem>
    suspend fun setBotPreset(preset: BotPreset)
    suspend fun updateBotRate(botId: Long?, intervalMs: Long, burst: Int, maxParallel: Int)
    suspend fun botHealthCheck(): List<BotItem>

    suspend fun channels(): List<ChannelItem>
    suspend fun createChannel(title: String, prefix: String, asIndexChannel: Boolean = false, makePrimary: Boolean = false): ChannelItem
    suspend fun selectChannel(channelId: Long)
    suspend fun setIndexChannel(channelId: Long) {}
    suspend fun setAutoRollover(channelId: Long, enabled: Boolean, threshold: Int)

    suspend fun shares(): List<ShareItem>
    suspend fun revokeShare(shareId: String)

    suspend fun syncStatus(): SyncStatus
    suspend fun syncOutbox(): List<SyncOutboxItem>
    suspend fun syncNow(): SyncStatus
    suspend fun exportSnapshot(targetFile: File): File
    suspend fun importSnapshot(sourceFile: File): Int

    suspend fun importDump(sourceFile: File, selectedUserId: Long? = null): ImportReport
    suspend fun importFromPostgres(
        connectionUri: String,
        selectedUserId: Long? = null,
        onProgress: (String) -> Unit = {},
    ): ImportReport
    suspend fun verifySample(sampleCount: Int = 10, seed: Long = Random.nextLong(), fullRead: Boolean = false): VerificationReport
    suspend fun latestVerificationReport(): VerificationReport?
    suspend fun backfillPartSizes(): Int

    suspend fun proxies(): List<ProxyItem>
    suspend fun upsertProxy(proxy: ProxyItem, secret: String? = null)
    suspend fun deleteProxy(proxyId: String)
    suspend fun probeProxy(proxy: ProxyItem): ProxyProbeResult
    suspend fun rotateToNextProxy(): ProxyItem? = null
    suspend fun drainPendingDeletes(): Int = 0
    suspend fun updateSettings(transform: (AppSettingsSnapshot) -> AppSettingsSnapshot)
    suspend fun cacheStats(): CacheStats
    suspend fun clearCache(categories: Set<CacheCategory>)
    suspend fun clearCache(categories: Set<CacheCategory>, includePinned: Boolean)
    suspend fun backupRules(): List<BackupRule>
    suspend fun upsertBackupRule(rule: BackupRule)
    suspend fun deleteBackupRule(ruleId: String)
    suspend fun resolveBackupFolder(template: String, itemName: String, mimeType: String?, sortByMime: Boolean, baseParentId: String? = null): String? = null
    suspend fun hasFileMatching(parentId: String?, name: String, sizeBytes: Long): Boolean = false
    suspend fun selfCheck(): List<SelfCheckItem>

    suspend fun downloadTasks(): List<DownloadTaskItem> = emptyList()
    suspend fun enqueueHttpDownload(
        url: String,
        connections: Int = 4,
        allowLan: Boolean = false,
        expectedChecksum: String? = null,
        checksumAlg: String? = null,
        autoUpload: Boolean = false,
        deleteLocalAfterUpload: Boolean = false,
        directPipe: Boolean = false,
        encryptTde1KeyId: String? = null,
        folderTemplate: String = "Downloads/HTTP",
        sortByMime: Boolean = false,
    ): DownloadTaskItem
    suspend fun pauseDownloadTask(taskId: String) {}
    suspend fun resumeDownloadTask(taskId: String): Boolean = false
    suspend fun cancelDownloadTask(taskId: String) {}

    suspend fun torrents(): List<TorrentItem> = emptyList()
    suspend fun enqueueMagnet(
        magnetUri: String,
        sequential: Boolean = false,
        autoStopSeeding: Boolean = true,
        autoUpload: Boolean = false,
        deleteLocalAfterUpload: Boolean = false,
        encryptTde1KeyId: String? = null,
        folderTemplate: String = "Downloads/Torrents/{name}",
        sortByMime: Boolean = false,
    ): TorrentItem
    suspend fun enqueueTorrentBytes(
        bytes: ByteArray,
        sequential: Boolean = false,
        autoStopSeeding: Boolean = true,
        autoUpload: Boolean = false,
        deleteLocalAfterUpload: Boolean = false,
        encryptTde1KeyId: String? = null,
        folderTemplate: String = "Downloads/Torrents/{name}",
        sortByMime: Boolean = false,
    ): TorrentItem
    suspend fun setTorrentFilePriority(torrentId: String, fileIndex: Int, priority: TorrentFilePriority) {}
    suspend fun pauseTorrent(torrentId: String) {}
    suspend fun resumeTorrent(torrentId: String): Boolean = false
    suspend fun cancelTorrent(torrentId: String) {}

    suspend fun encryptionKeys(): List<DriveEncryptionKeyItem> = emptyList()
    suspend fun createEncryptionKey(label: String, hint: String, passphrase: CharArray, iterations: Int = TdkbKeyBackup.DEFAULT_ITERATIONS): Pair<DriveEncryptionKeyItem, ByteArray>
    suspend fun setActiveEncryptionKey(keyId: String?) {}

    suspend fun exportEncryptedConfig(passphrase: CharArray, includeProxies: Boolean = true, iterations: Int = TdkbKeyBackup.DEFAULT_ITERATIONS): ByteArray
    suspend fun importEncryptedConfig(blob: ByteArray, passphrase: CharArray): Int

    suspend fun syncAccountChannels(includeArchived: Boolean = true): ChannelDiscoveryResult =
        ChannelDiscoveryResult(emptyList(), 0, 0, 0, 0)
    suspend fun scanAllChannels(
        maxPagesPerChannel: Int = 3,
        pageSize: Int = 50,
        syncFirst: Boolean = true,
        includeArchived: Boolean = true,
    ): AllChannelsScanReport = AllChannelsScanReport(0, 0, 0, 0, emptyList(), emptyList())
    suspend fun channelScanCursor(channelId: Long): ChannelScanCursorState? = null
    suspend fun scanChannel(
        channelId: Long,
        maxPages: Int = 5,
        pageSize: Int = 50,
        scanFromNewest: Boolean = false,
    ): Pair<List<ScanCandidateGroup>, ChannelScanCursorState> =
        emptyList<ScanCandidateGroup>() to ChannelScanCursorState(channelId = channelId)
    suspend fun importScannedGroups(groups: List<ScanCandidateGroup>, parentId: String? = null): Int = 0
}

/**
 * Kebijakan "online" khusus sinkron chat Stage 2.
 *
 * Keputusan dibuat dari keberadaan sesi terautentikasi (userId + home DC),
 * BUKAN dari ConnectivityManager/NetworkCapabilities dan BUKAN dari
 * ConnectionState alur login. Alasan: Mode Pesawat + Wi-Fi menyala adalah
 * ONLINE untuk MTProto (socket TCP lewat Wi-Fi tetap jalan), dan lapisan
 * MTProto sendiri yang memutuskan keterjangkauan DC saat RPC dijalankan —
 * kegagalan nyata muncul sebagai error RPC yang jujur, bukan tebakan
 * transport di lapisan UI/engine. Tidak ada syarat TRANSPORT_CELLULAR.
 */
object ChatSessionPolicy {
    fun isOnline(userId: Long?, homeDc: Int?): Boolean = userId != null && homeDc != null
}

class DriveEngine(
    private val database: VaultDatabase,
    private val sealer: SecretSealer,
    private val dataDir: File,
    private val cacheDir: File,
    private val spoolDir: File,
    private val driver: androidx.sqlite.SQLiteDriver,
    private val useTestDc: Boolean = false,
    private val streamProvider: LocalStreamProvider = FileLocalStreamProvider,
    private val clientMetadata: MtprotoClientMetadata = MtprotoClientMetadata(),
) : DriveGateway {
    override val logger = RingLogger()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        // Stage 7 (M-7): structural TL decoding is primary; surface every byte-scan
        // fallback engagement in the engine log instead of failing silently.
        DriveTlDecoder.structuralFallbackLogger = { msg -> logger.log("WARN", "TlDecode", msg) }
    }
    private val _authState = MutableStateFlow(AuthState(useTestDc = useTestDc))
    override val authState: StateFlow<AuthState> = _authState.asStateFlow()
    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()
    private val _settings = MutableStateFlow(AppSettingsSnapshot())
    override val settings: StateFlow<AppSettingsSnapshot> = _settings.asStateFlow()
    private val _events = MutableSharedFlow<DriveEvent>(extraBufferCapacity = 64)
    override val events: SharedFlow<DriveEvent> = _events.asSharedFlow()

    private val botScheduler = BotPoolScheduler()
    private val floodWait = FloodWaitController()
    private val merger = DeterministicMerger()

    @Volatile
    private var testDcEnabled: Boolean = useTestDc

    @Volatile
    private var apiId: Int = 0

    @Volatile
    private var apiHash: String = ""

    @Volatile
    private var pendingPhone: String? = null

    @Volatile
    private var pendingPhoneCodeHash: String? = null

    @Volatile
    private var pendingAuthDc: Int = 2

    @Volatile
    private var cachedPasswordInfo: AccountPasswordInfo? = null

    @Volatile
    private var qrLoginJob: Job? = null

    private val qrWakeChannel = Channel<Unit>(capacity = Channel.CONFLATED)

    @Volatile
    private var lastVerification: VerificationReport? = null

    private val sessionStore = object : SessionStore {
        override suspend fun load(ownerKind: String, ownerId: Long, dcId: Int, isTestDc: Boolean): AuthKeyRecord? {
            val row = database.loadSession(ownerKind, ownerId, dcId, isTestDc) ?: return null
            return AuthKeyRecord(row.authKey, row.authKeyId, row.serverSalt, row.timeOffsetMs)
        }

        override suspend fun save(ownerKind: String, ownerId: Long, dcId: Int, record: AuthKeyRecord, isTestDc: Boolean) {
            database.saveSession(ownerKind, ownerId, dcId, record.authKey, record.authKeyId, record.serverSalt, record.timeOffsetMs, isTestDc)
            database.walCheckpoint()
        }

        override suspend fun updateSalt(ownerKind: String, ownerId: Long, dcId: Int, salt: Long, isTestDc: Boolean) {
            database.updateSessionSalt(ownerKind, ownerId, dcId, salt, isTestDc)
        }

        override suspend fun updateTimeOffset(ownerKind: String, ownerId: Long, dcId: Int, timeOffsetMs: Long, isTestDc: Boolean) {
            database.updateSessionTimeOffset(ownerKind, ownerId, dcId, timeOffsetMs, isTestDc)
        }

        override suspend fun delete(ownerKind: String, ownerId: Long, dcId: Int, isTestDc: Boolean) {
            database.deleteSession(ownerKind, ownerId, dcId, isTestDc)
        }
    }

    // Stage 2: listener frame update mentah buat core/chat (aditif, nol efek ke jalur drive).
    private val chatUpdateListeners = java.util.Collections.synchronizedList(mutableListOf<(ByteArray) -> Unit>())

    private val clientPool = MtprotoClientPool(
        apiIdProvider = { apiId },
        useTestDcProvider = { testDcEnabled },
        writeGateStateProvider = {
            ScopedWriteGateState(
                driveLocked = _settings.value.readOnlyMode,
                chatLocked = _settings.value.chatWriteLocked,
            )
        },
        sessionStore = sessionStore,
        proxyProvider = { activeProxyConfig },
        scope = scope,
        floodWait = floodWait,
        clientMetadata = clientMetadata,
        onUpdate = { raw ->
            if (TlUpdateInspector.containsLoginToken(raw)) {
                qrWakeChannel.trySend(Unit)
            }
            if (TlUpdateInspector.containsUpdatesTooLong(raw)) {
                scheduleUpdatesRecovery()
            }
            // Stage 2 (aditif): fan-out frame mentah ke listener chat terdaftar.
            synchronized(chatUpdateListeners) {
                for (listener in chatUpdateListeners) {
                    runCatching { listener(raw) }
                }
            }
        },
        onLog = { level, tag, msg -> logger.log(level, tag, msg) },
        sntpSeedProvider = {
            // L-2: seed SNTP hanya bila setting aktif; null berarti tanpa seed.
            if (_settings.value.sntpEnabled) SntpClock.queryOffsetMs() else null
        },
    )

    private val telegramOps = TelegramDriveOps(
        database = database,
        clientPool = clientPool,
        botScheduler = botScheduler,
        floodWait = floodWait,
        settingsProvider = { _settings.value },
        logger = logger,
        streamProvider = streamProvider,
        apiIdProvider = { apiId },
        apiHashProvider = { apiHash },
    )

    private val updatesRecoveryInFlight = java.util.concurrent.atomic.AtomicBoolean(false)

    /** Daftarkan listener frame update tak-terjadwal untuk sinkron chat Stage 2. */
    fun addChatUpdateListener(listener: (ByteArray) -> Unit) {
        chatUpdateListeners.add(listener)
    }

    fun removeChatUpdateListener(listener: (ByteArray) -> Unit) {
        chatUpdateListeners.remove(listener)
    }

    /**
     * True bila sesi user terautentikasi ada (dipakai EngineChatBridge.isOnline).
     * Sengaja tidak membaca _connectionState: nilai itu hanya diubah alur login,
     * sehingga sesi hasil restore cold-start selamanya tampak DISCONNECTED.
     */
    fun isChatSessionOnline(): Boolean =
        ChatSessionPolicy.isOnline(_authState.value.userId, _authState.value.homeDc)

    /** Passthrough RPC khusus core/chat: owner selalu user aktif + DC rumahnya. */
    suspend fun chatRpc(function: vaultline.tl.TlFunction<ByteArray>, methodFamily: String): ByteArray {
        val (userId, homeDc) = requireAuthenticatedSession()
        return clientPool.invokeWithMigration(
            ownerKind = "user",
            ownerId = userId,
            homeDc = homeDc,
            function = function,
            methodFamily = methodFamily,
        )
    }

    /**
     * Stage 4: passthrough RPC bertipe untuk core/chat (upload.getFile,
     * saveFilePart, getCdnFileHashes, registerDevice, …). DC tujuan boleh
     * ditimpa untuk file media; migrasi standar tetap berlaku.
     */
    suspend fun <R> chatRpcTyped(
        function: vaultline.tl.TlFunction<R>,
        methodFamily: String,
        mediaDc: Boolean = false,
        dcId: Int? = null,
    ): R {
        val (userId, homeDc) = requireAuthenticatedSession()
        return clientPool.invokeWithMigration(
            ownerKind = "user",
            ownerId = userId,
            homeDc = dcId ?: homeDc,
            function = function,
            methodFamily = methodFamily,
            mediaDc = mediaDc,
            authHomeDc = homeDc,
            lane = "dl",
        )
    }

    /**
     * Stage 4: satu fragmen `upload.getCdnFile` mentah dari DC CDN khusus.
     * Dekripsi AES-256-CTR + verifikasi SHA-256 adalah tanggung jawab
     * pemanggil (core/chat memakai vaultline.tl.CdnParts yang sama).
     */
    suspend fun chatCdnFetch(
        fileToken: ByteArray,
        offset: Long,
        limit: Int,
        dcId: Int,
    ): vaultline.tl.CdnFileResult {
        val (userId, _) = requireAuthenticatedSession()
        val conn = clientPool.connection(
            ownerKind = "cdn",
            ownerId = userId,
            dcId = dcId,
            lane = "cdn",
            cdn = true,
        )
        return conn.invoke(
            function = vaultline.tl.ApiFunctions.uploadGetCdnFile(fileToken, offset, limit),
            methodFamily = "upload",
        )
    }

    /**
     * Stage 4: referensi dokumen Telegram tunggal untuk berkas katalog
     * (kirim-ulang nol-byte via inputMediaDocument). Null bila berkas
     * multi-part, lokal saja, atau referensinya tak lengkap — pemanggil
     * wajib jatuh ke jalur unduh-lalu-unggah yang jujur.
     */
    suspend fun chatExistingDocumentRef(fileId: String): vaultline.model.ChatExistingDocRef? {
        val detail = database.getFileDetail(fileId) ?: return null
        if (detail.parts.size != 1) return null
        val part = detail.parts[0]
        val docId = part.tgDocId ?: return null
        val accessHash = part.tgAccessHash ?: return null
        val ref = database.loadPartFileRef(fileId, part.partNo) ?: return null
        return vaultline.model.ChatExistingDocRef(docId, accessHash, ref)
    }

    /** Stage 4: unduh berkas katalog ke cache lokal untuk diunggah ke chat. */
    suspend fun chatDownloadCatalogFile(fileId: String, fileNameHint: String?): java.io.File =
        downloadFileToCache(fileId, vaultline.model.CacheCategory.DOCS, fileNameHint)

    /** Sisa cooldown FLOOD_WAIT global (detik) buat indikator UI chat. 0 = bebas. */
    fun chatFloodWaitRemainingSeconds(): Int {
        val (userId, homeDc) = try {
            requireAuthenticatedSession()
        } catch (_: Throwable) {
            return 0
        }
        return floodWait.remainingSeconds(ownerKey = "user:$userId", methodFamily = "messages", dcId = homeDc)
    }

    /**
     * Stage 2 Mode-1: indeks referensi katalog lokal (nol byte jaringan) —
     * satu FileItem + satu part yang menunjuk dokumen Telegram sumber.
     * Idempotent lewat id deterministik dari pemanggil.
     */
    suspend fun indexChatReference(
        item: vaultline.model.FileItem,
        part: vaultline.model.FilePartRecord,
        fileRefBlob: ByteArray?,
    ): String = database.insertFileWithPartAndRef(item, part, fileRefBlob, null, null)

    /**
     * Stage 2 Mode-1 foto: indeks katalog lokal tanpa part unduhan — foto
     * Telegram tidak punya lokasi dokumen, jadi tidak pernah dipalsukan.
     */
    suspend fun indexChatPhoto(item: vaultline.model.FileItem): String =
        database.insertFileWithPartAndRef(item, null, null, null, null)

    /** Benar bila DriveWriteGate sedang terbuka (syarat mutlak forward Mode-2). */
    fun isDriveWriteUnlocked(): Boolean = !_settings.value.readOnlyMode

    /** Channel penyimpanan terpilih buat tujuan forward Mode-2 chat; null bila belum dipilih/ter-hash. */
    suspend fun chatForwardTargetPeer(): vaultline.tl.InputPeer? {
        val channel = database.getSelectedChannel() ?: return null
        val hash = channel.accessHash ?: return null
        return vaultline.tl.InputPeer.Channel(channel.channelId, hash)
    }

    /**
     * Stage 3 (M-3): when the server answers updatesTooLong the local update gap cannot be
     * replayed, so resync via updates.getState + getDifference. Single-flight: concurrent
     * tooLong pushes coalesce into one recovery.
     */
    private fun scheduleUpdatesRecovery() {
        val state = _authState.value
        val userId = state.userId ?: return
        val homeDc = state.homeDc ?: return
        if (!updatesRecoveryInFlight.compareAndSet(false, true)) return
        scope.launch {
            try {
                val recovered = telegramOps.recoverUpdates(userId, homeDc)
                logger.log(
                    "INFO", "Updates",
                    "Recovered after updatesTooLong: pts=${recovered.pts} seq=${recovered.seq}",
                )
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (t: Throwable) {
                logger.log("WARN", "Updates", "updatesTooLong recovery failed: ${t.message}")
            } finally {
                updatesRecoveryInFlight.set(false)
            }
        }
    }

    private val activeTransferJobs = ConcurrentHashMap<String, Job>()
    private val transferWaitQueue = java.util.concurrent.ConcurrentLinkedQueue<TransferJob>()
    private val transferDispatchLock = Any()
    private val activeDownloadJobs = ConcurrentHashMap<String, Job>()
    private val pausedDownloadIds = ConcurrentHashMap.newKeySet<String>()
    private val activeTorrentJobs = ConcurrentHashMap<String, Job>()
    private val activeTorrentSockets = ConcurrentHashMap<String, MutableSet<Closeable>>()
    private val torrentPriorityCache = ConcurrentHashMap<String, ConcurrentHashMap<Int, TorrentFilePriority>>()
    private val pausedTorrentIds = ConcurrentHashMap.newKeySet<String>()
    private val cancelledTorrentIds = ConcurrentHashMap.newKeySet<String>()
    private val httpDownloader = HttpSegmentDownloader()
    private val trackerClient = TrackerClient()
    private val btDownloader = BitTorrentPeerDownloader()
    private val channelScanner = ChannelScanner(database)

    @Volatile
    private var activeProxyConfig: ProxyConfig? = null

    private val rangeServer = LoopbackRangeServer(
        readerProvider = { fileId ->
            cachedReaders[fileId]
        },
    )
    private val cachedReaders = ConcurrentHashMap<String, Pair<String, RangeReader>>()

    fun mediaCacheDir(): File = File(cacheDir, "media").apply { mkdirs() }
    fun thumbsCacheDir(): File = File(cacheDir, "thumbs").apply { mkdirs() }
    fun docsCacheDir(): File = File(cacheDir, "docs").apply { mkdirs() }
    fun tmpCacheDir(): File = File(cacheDir, "tmp").apply { mkdirs() }

    override suspend fun open() {
        dataDir.mkdirs()
        cacheDir.mkdirs()
        mediaCacheDir()
        thumbsCacheDir()
        docsCacheDir()
        tmpCacheDir()
        spoolDir.mkdirs()
        database.open()
        database.resetInFlightJobsOnStartup()
        val loaded = database.getSettings()
        _settings.value = loaded
        loadCredentials()
        refreshActiveProxy(resetConnections = false)
        val savedProfile = database.loadUserProfile()
        val hasCreds = apiId > 0 && apiHash.isNotEmpty()
        val channelCount = if (savedProfile != null) database.listChannels().size else 0
        _authState.value = when {
            !hasCreds -> AuthState(step = AuthStep.UNCONFIGURED, useTestDc = testDcEnabled)
            savedProfile != null -> AuthState(
                step = if (channelCount > 0) AuthStep.AUTHENTICATED else AuthStep.CHANNEL_SETUP,
                userId = savedProfile.userId,
                username = savedProfile.username,
                displayName = savedProfile.displayName,
                isPremium = savedProfile.isPremium,
                homeDc = savedProfile.homeDc,
                useTestDc = testDcEnabled,
            )
            else -> AuthState(step = AuthStep.SIGNED_OUT, useTestDc = testDcEnabled)
        }
        // Sesi hasil restore = siap tersambung (socket MTProto lazy per RPC).
        // Tanpa ini _connectionState selamanya DISCONNECTED sejak cold start
        // hanya karena hanya alur login yang dulu pernah menyentuhnya.
        _connectionState.value = if (
            _authState.value.step == AuthStep.AUTHENTICATED ||
            _authState.value.step == AuthStep.CHANNEL_SETUP
        ) {
            ConnectionState.CONNECTING
        } else {
            ConnectionState.DISCONNECTED
        }
        logger.log(
            "INFO",
            "Engine",
            "Opened SQLite ${database.sqliteVersion}, testDc=$testDcEnabled, hasCreds=$hasCreds, hasProfile=${savedProfile != null}, userId=${savedProfile?.userId}, channels=$channelCount, step=${_authState.value.step}",
        )
    }

    override suspend fun shutdown() {
        cancelQrPolling()
        activeTransferJobs.values.forEach { it.cancel() }
        activeTransferJobs.clear()
        activeDownloadJobs.values.forEach { it.cancel() }
        activeDownloadJobs.clear()
        activeTorrentJobs.values.forEach { it.cancel() }
        activeTorrentJobs.clear()
        rangeServer.stop()
        clientPool.shutdown()
        database.close()
        scope.cancel()
    }

    override suspend fun saveApiCredentials(apiId: Int, apiHash: String, useTestDc: Boolean) {
        val cleanHash = apiHash.trim()
        require(apiId > 0) { "API ID harus berupa angka positif" }
        require(cleanHash.length >= 16) { "API Hash tidak valid (minimal 16 karakter)" }
        val envChanged = this.testDcEnabled != useTestDc || (this.apiId != 0 && this.apiId != apiId)
        this.apiId = apiId
        this.apiHash = cleanHash
        this.testDcEnabled = useTestDc
        val sealed = sealer.seal(
            "${this.apiId}:${this.apiHash}".toByteArray(Charsets.UTF_8),
            sealer.aad("app_settings", "tg_api", "default"),
        )
        database.putSettingString("tg_api_sealed", Base64.getEncoder().encodeToString(sealed))
        database.putSettingString("tg_use_test_dc", useTestDc.toString())
        database.walCheckpoint()
        if (envChanged) {
            cancelQrPolling()
            pendingPhone = null
            pendingPhoneCodeHash = null
            cachedPasswordInfo = null
            pendingAuthDc = 2
            clientPool.resetConnections()
        }
        val currentStep = _authState.value.step
        val nextStep = if (envChanged || currentStep == AuthStep.UNCONFIGURED) AuthStep.SIGNED_OUT else currentStep
        val next = _authState.value.copy(
            step = nextStep,
            useTestDc = useTestDc,
            authError = null,
            qrUri = if (envChanged) null else _authState.value.qrUri,
            qrExpiresAtMs = if (envChanged) null else _authState.value.qrExpiresAtMs,
        )
        _authState.value = next
        _events.tryEmit(DriveEvent.AuthStateChanged(next))
        logger.log("INFO", "Auth", "API credentials saved securely (sealed, testDc=$useTestDc)")
    }

    override suspend fun setTestDcEnabled(enabled: Boolean) {
        if (this.testDcEnabled == enabled) return
        this.testDcEnabled = enabled
        database.putSettingString("tg_use_test_dc", enabled.toString())
        cancelQrPolling()
        pendingPhone = null
        pendingPhoneCodeHash = null
        cachedPasswordInfo = null
        pendingAuthDc = 2
        clientPool.resetConnections()
        val nextStep = if (apiId > 0 && apiHash.isNotEmpty()) AuthStep.SIGNED_OUT else AuthStep.UNCONFIGURED
        val next = _authState.value.copy(
            step = nextStep,
            useTestDc = enabled,
            homeDc = null,
            qrUri = null,
            qrExpiresAtMs = null,
            authError = null,
        )
        _authState.value = next
        _connectionState.value = ConnectionState.DISCONNECTED
        _events.tryEmit(DriveEvent.AuthStateChanged(next))
        logger.log("WARN", "Auth", "Telegram DC environment switched: testDc=$enabled")
    }

    override suspend fun hasApiCredentials(): Boolean = apiId > 0 && apiHash.isNotEmpty()

    private suspend fun loadCredentials() {
        val savedTest = database.getSettingString("tg_use_test_dc")
        if (savedTest != null) {
            testDcEnabled = savedTest.equals("true", ignoreCase = true)
        }
        val raw = database.getSettingString("tg_api_sealed") ?: return
        runCatching {
            val sealed = Base64.getDecoder().decode(raw)
            val plain = String(sealer.unseal(sealed, sealer.aad("app_settings", "tg_api", "default")), Charsets.UTF_8)
            val parts = plain.split(':', limit = 2)
            if (parts.size == 2) {
                apiId = parts[0].toIntOrNull() ?: 0
                apiHash = parts[1]
            } else {
                logger.log("ERROR", "Auth", "Unsealed API credentials have unexpected format (parts=${parts.size})")
            }
        }.onFailure { err ->
            logger.log(
                "ERROR",
                "Auth",
                "Failed to unseal saved API credentials: ${err::class.simpleName}: ${Redactor.redact(err.message.orEmpty())}",
            )
        }
    }

    private fun ensureApiCredentials() {
        if (apiId <= 0 || apiHash.isEmpty()) {
            throw EngineError.AuthRequired("Simpan API ID & API Hash dari my.telegram.org terlebih dahulu.")
        }
    }

    private fun normalizePhone(raw: String): String {
        val trimmed = raw.trim()
        val digits = trimmed.filter { it.isDigit() }
        require(digits.length in 7..15) {
            "Nomor telepon tidak valid. Gunakan format internasional, misalnya +628123456789."
        }
        return "+$digits"
    }

    private fun cancelQrPolling() {
        qrLoginJob?.cancel()
        qrLoginJob = null
    }

    private fun updateAuthBusy(busy: Boolean, message: String? = null) {
        _authState.value = _authState.value.copy(
            isBusy = busy,
            authBusyMessage = message,
            authError = if (busy) null else _authState.value.authError,
        )
    }

    private fun emitAuthFailure(throwable: Throwable, stage: String? = null, dcId: Int? = null): Nothing {
        val friendly = AuthErrorFormatter.format(throwable, stage = stage, dcId = dcId, useTestDc = testDcEnabled)
        val next = _authState.value.copy(
            isBusy = false,
            authBusyMessage = null,
            authError = friendly,
        )
        _authState.value = next
        _events.tryEmit(DriveEvent.AuthStateChanged(next))
        logger.log(
            "WARN",
            "Auth",
            "stage=${stage ?: "unknown"} dc=${dcId ?: -1} env=${if (testDcEnabled) "TEST" else "PROD"} err=$friendly",
        )
        throw IllegalStateException(friendly, throwable)
    }

    override suspend fun startQrLogin(): AuthState {
        ensureApiCredentials()
        cancelQrPolling()
        pendingPhone = null
        pendingPhoneCodeHash = null
        cachedPasswordInfo = null
        var activeDc = pendingAuthDc.takeIf { it in 1..5 } ?: 2
        var currentStage = "auth.exportLoginToken"
        _connectionState.value = ConnectionState.CONNECTING
        updateAuthBusy(true, "Meminta token QR dari Telegram…")
        return try {
            val res = clientPool.invokeWithMigrationDetailed(
                ownerKind = "user",
                ownerId = 0L,
                homeDc = activeDc,
                function = ApiFunctions.authExportLoginToken(apiId, apiHash, emptyList()),
                methodFamily = "auth",
                allowExportAuth = false,
            )
            activeDc = res.dcId
            pendingAuthDc = activeDc
            _connectionState.value = ConnectionState.READY
            val tokenResult = AuthLoginTokenResult.decode(res.value)
            if (tokenResult is AuthLoginTokenResult.MigrateTo) {
                currentStage = "auth.importLoginToken"
            }
            val state = handleQrTokenResult(tokenResult, activeDc)
            if (state.step == AuthStep.QR_WAITING) {
                launchQrPollingLoop(pendingAuthDc)
            }
            state
        } catch (e: MtprotoRpcException) {
            if (e.rpcMessage.trim() == "SESSION_PASSWORD_NEEDED") {
                val targetDc = pendingAuthDc.takeIf { it in 1..5 } ?: activeDc
                return runCatching { enterTwoFactorStep(targetDc) }
                    .getOrElse { err -> emitAuthFailure(err, stage = "account.getPassword", dcId = targetDc) }
            }
            emitAuthFailure(e, stage = currentStage, dcId = pendingAuthDc.takeIf { it in 1..5 } ?: activeDc)
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            emitAuthFailure(t, stage = currentStage, dcId = pendingAuthDc.takeIf { it in 1..5 } ?: activeDc)
        }
    }

    override suspend fun cancelQrLogin() {
        cancelQrPolling()
        val next = _authState.value.copy(
            step = AuthStep.SIGNED_OUT,
            qrUri = null,
            qrExpiresAtMs = null,
            isBusy = false,
            authBusyMessage = null,
            authError = null,
        )
        _authState.value = next
        _events.tryEmit(DriveEvent.AuthStateChanged(next))
    }

    private suspend fun handleQrTokenResult(
        result: AuthLoginTokenResult,
        dcId: Int,
        depth: Int = 0,
    ): AuthState {
        return when (result) {
            is AuthLoginTokenResult.Token -> {
                val uri = QrLoginUri.encode(result.token)
                pendingAuthDc = dcId
                val next = _authState.value.copy(
                    step = AuthStep.QR_WAITING,
                    homeDc = dcId,
                    qrUri = uri,
                    qrExpiresAtMs = result.expiresUnixSec.toLong() * 1000L,
                    isBusy = false,
                    authBusyMessage = null,
                    authError = null,
                )
                _authState.value = next
                _events.tryEmit(DriveEvent.AuthStateChanged(next))
                logger.log("INFO", "Auth", "QR login token exported from DC$dcId (expires=${result.expiresUnixSec})")
                next
            }
            is AuthLoginTokenResult.MigrateTo -> {
                if (depth >= 3) {
                    throw IllegalStateException("Terlalu banyak pengalihan data center Telegram saat login QR.")
                }
                val targetDc = result.dcId
                pendingAuthDc = targetDc
                logger.log("INFO", "Auth", "QR login migrating to DC$targetDc via auth.importLoginToken")
                val importedRaw = clientPool.connection("user", 0L, targetDc, "ctrl")
                    .invoke(ApiFunctions.authImportLoginToken(result.token), "auth")
                val imported = AuthLoginTokenResult.decode(importedRaw)
                handleQrTokenResult(imported, targetDc, depth + 1)
            }
            is AuthLoginTokenResult.Success -> {
                when (val auth = result.authorization) {
                    is AuthAuthorizationResult.Authorized -> finalizeUserLogin(auth.user, dcId)
                    AuthAuthorizationResult.SignUpRequired ->
                        throw IllegalStateException("Akun belum terdaftar di Telegram. Daftarkan dulu di aplikasi Telegram resmi.")
                }
            }
        }
    }

    private fun launchQrPollingLoop(initialDc: Int) {
        qrLoginJob = scope.launch {
            var currentDc = initialDc
            while (isActive && _authState.value.step == AuthStep.QR_WAITING) {
                val expiresMs = _authState.value.qrExpiresAtMs ?: (System.currentTimeMillis() + 30_000L)
                val waitMs = (expiresMs - System.currentTimeMillis()).coerceIn(500L, 2_000L)
                withTimeoutOrNull(waitMs) { qrWakeChannel.receive() }
                if (!isActive || _authState.value.step != AuthStep.QR_WAITING) break
                var currentStage = "auth.exportLoginToken"
                try {
                    val res = clientPool.invokeWithMigrationDetailed(
                        ownerKind = "user",
                        ownerId = 0L,
                        homeDc = currentDc,
                        function = ApiFunctions.authExportLoginToken(apiId, apiHash, emptyList()),
                        methodFamily = "auth",
                        allowExportAuth = false,
                    )
                    currentDc = res.dcId
                    pendingAuthDc = currentDc
                    val decoded = AuthLoginTokenResult.decode(res.value)
                    if (decoded is AuthLoginTokenResult.MigrateTo) {
                        currentStage = "auth.importLoginToken"
                    }
                    val nextState = handleQrTokenResult(decoded, currentDc)
                    currentDc = pendingAuthDc.takeIf { it in 1..5 } ?: currentDc
                    if (nextState.step != AuthStep.QR_WAITING) break
                } catch (e: MtprotoRpcException) {
                    val errDc = pendingAuthDc.takeIf { it in 1..5 } ?: currentDc
                    currentDc = errDc
                    if (e.rpcMessage.trim() == "SESSION_PASSWORD_NEEDED") {
                        runCatching { enterTwoFactorStep(errDc) }
                            .onFailure { err ->
                                _authState.value = _authState.value.copy(
                                    step = AuthStep.SIGNED_OUT,
                                    qrUri = null,
                                    qrExpiresAtMs = null,
                                    authError = AuthErrorFormatter.format(
                                        err,
                                        stage = "account.getPassword",
                                        dcId = errDc,
                                        useTestDc = testDcEnabled,
                                    ),
                                )
                            }
                        break
                    }
                    if (e.rpcMessage.trim() == "AUTH_TOKEN_EXPIRED") {
                        logger.log("INFO", "Auth", "QR token expired on DC$currentDc; refreshing automatically")
                        continue
                    }
                    val friendly = AuthErrorFormatter.format(
                        e,
                        stage = currentStage,
                        dcId = errDc,
                        useTestDc = testDcEnabled,
                    )
                    logger.log("WARN", "Auth", "QR poll failed: $friendly")
                    _authState.value = _authState.value.copy(authError = friendly)
                    break
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    val errDc = pendingAuthDc.takeIf { it in 1..5 } ?: currentDc
                    val friendly = AuthErrorFormatter.format(
                        t,
                        stage = currentStage,
                        dcId = errDc,
                        useTestDc = testDcEnabled,
                    )
                    logger.log("WARN", "Auth", "QR poll transient error: $friendly")
                    _authState.value = _authState.value.copy(authError = friendly)
                    kotlinx.coroutines.delay(2_500L)
                }
            }
        }
    }

    override suspend fun sendCode(phone: String): AuthState {
        ensureApiCredentials()
        cancelQrPolling()
        val normalized = normalizePhone(phone)
        val masked = Redactor.maskPhone(normalized)
        val initialDc = 2
        _connectionState.value = ConnectionState.CONNECTING
        updateAuthBusy(true, "Menghubungi server Telegram dan mengirim kode…")
        return try {
            val res = clientPool.invokeWithMigrationDetailed(
                ownerKind = "user",
                ownerId = 0L,
                homeDc = initialDc,
                function = ApiFunctions.authSendCode(normalized, apiId, apiHash),
                methodFamily = "auth",
                allowExportAuth = false,
            )
            pendingAuthDc = res.dcId
            _connectionState.value = ConnectionState.READY
            val sent = AuthSentCodeResult.decode(res.value)
            applySentCodeResult(sent, normalized, masked, res.dcId)
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            emitAuthFailure(t, stage = "auth.sendCode", dcId = pendingAuthDc.takeIf { it in 1..5 } ?: initialDc)
        }
    }

    override suspend fun resendCode(): AuthState {
        ensureApiCredentials()
        val phone = pendingPhone ?: throw IllegalStateException("Nomor telepon belum dikirim. Kirim kode terlebih dahulu.")
        val hash = pendingPhoneCodeHash ?: throw IllegalStateException("Hash pengiriman kode tidak tersedia. Kirim kode ulang.")
        val masked = Redactor.maskPhone(phone)
        updateAuthBusy(true, "Meminta pengiriman ulang kode…")
        return try {
            val res = clientPool.invokeWithMigrationDetailed(
                ownerKind = "user",
                ownerId = 0L,
                homeDc = pendingAuthDc,
                function = ApiFunctions.authResendCode(phone, hash),
                methodFamily = "auth",
                allowExportAuth = false,
            )
            pendingAuthDc = res.dcId
            val sent = AuthSentCodeResult.decode(res.value)
            applySentCodeResult(sent, phone, masked, res.dcId)
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            emitAuthFailure(t, stage = "auth.resendCode", dcId = pendingAuthDc)
        }
    }

    private suspend fun applySentCodeResult(
        result: AuthSentCodeResult,
        phone: String,
        masked: String,
        dcId: Int,
    ): AuthState {
        return when (result) {
            is AuthSentCodeResult.Sent -> {
                pendingPhone = phone
                pendingPhoneCodeHash = result.phoneCodeHash
                pendingAuthDc = dcId
                val resendAt = result.timeoutSeconds?.takeIf { it > 0 }?.let { System.currentTimeMillis() + (it * 1000L) }
                val next = _authState.value.copy(
                    step = AuthStep.CODE_SENT,
                    homeDc = dcId,
                    phoneMasked = masked,
                    codeDeliveryType = result.typeName,
                    codeNextType = result.nextTypeName,
                    codeLength = result.codeLength,
                    codeResendAvailableAtMs = resendAt,
                    codeEmailPattern = result.emailPattern,
                    codeFragmentUrl = result.fragmentUrl,
                    qrUri = null,
                    qrExpiresAtMs = null,
                    isBusy = false,
                    authBusyMessage = null,
                    authError = null,
                )
                _authState.value = next
                _events.tryEmit(DriveEvent.AuthStateChanged(next))
                logger.log("INFO", "Auth", "Login code sent for $masked via ${result.typeName} on DC$dcId (len=${result.codeLength ?: "?"})")
                next
            }
            is AuthSentCodeResult.Success -> {
                when (val auth = result.authorization) {
                    is AuthAuthorizationResult.Authorized -> finalizeUserLogin(auth.user, dcId)
                    AuthAuthorizationResult.SignUpRequired ->
                        throw IllegalStateException("Nomor ini belum terdaftar di Telegram. Daftarkan dulu di aplikasi Telegram resmi.")
                }
            }
            is AuthSentCodeResult.PaymentRequired -> {
                throw IllegalStateException(
                    "Telegram mewajibkan langganan Premium (${result.currency} ${result.amount}) untuk mengirim SMS ke nomor ini. Coba login lewat QR atau perangkat Telegram aktif.",
                )
            }
        }
    }

    override suspend fun submitCode(code: String): AuthState {
        ensureApiCredentials()
        val cleanCode = code.trim()
        require(cleanCode.isNotEmpty()) { "Kode OTP tidak boleh kosong" }
        val phone = pendingPhone ?: throw IllegalStateException("Kirim kode OTP terlebih dahulu.")
        val hash = pendingPhoneCodeHash ?: throw IllegalStateException("Sesi OTP tidak ditemukan. Kirim ulang kode.")
        updateAuthBusy(true, "Memverifikasi kode OTP…")
        return try {
            val res = clientPool.invokeWithMigrationDetailed(
                ownerKind = "user",
                ownerId = 0L,
                homeDc = pendingAuthDc,
                function = ApiFunctions.authSignIn(phone, hash, cleanCode),
                methodFamily = "auth",
                allowExportAuth = false,
            )
            pendingAuthDc = res.dcId
            when (val auth = AuthAuthorizationResult.decode(res.value)) {
                is AuthAuthorizationResult.Authorized -> finalizeUserLogin(auth.user, res.dcId)
                AuthAuthorizationResult.SignUpRequired ->
                    throw IllegalStateException("Nomor ini belum terdaftar di Telegram. Daftarkan akun terlebih dahulu di aplikasi Telegram resmi.")
            }
        } catch (e: MtprotoRpcException) {
            if (e.rpcMessage.trim() == "SESSION_PASSWORD_NEEDED") {
                return runCatching { enterTwoFactorStep(pendingAuthDc) }
                    .getOrElse { err -> emitAuthFailure(err, stage = "account.getPassword", dcId = pendingAuthDc) }
            }
            emitAuthFailure(e, stage = "auth.signIn", dcId = pendingAuthDc)
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            emitAuthFailure(t, stage = "auth.signIn", dcId = pendingAuthDc)
        }
    }

    private suspend fun enterTwoFactorStep(dcId: Int): AuthState {
        updateAuthBusy(true, "Mengambil parameter 2FA (SRP-6a)…")
        val raw = clientPool.connection("user", 0L, dcId, "ctrl")
            .invoke(ApiFunctions.accountGetPassword(), "auth")
        val pwInfo = AccountPasswordInfo.decode(raw)
        cachedPasswordInfo = pwInfo
        pendingAuthDc = dcId
        val next = _authState.value.copy(
            step = AuthStep.PASSWORD_REQUIRED,
            homeDc = dcId,
            passwordHint = pwInfo.hint,
            qrUri = null,
            qrExpiresAtMs = null,
            isBusy = false,
            authBusyMessage = null,
            authError = null,
        )
        _authState.value = next
        _events.tryEmit(DriveEvent.AuthStateChanged(next))
        logger.log("INFO", "Auth", "Two-factor password required on DC$dcId (hintPresent=${!pwInfo.hint.isNullOrBlank()})")
        return next
    }

    override suspend fun submitPassword(password: CharArray): AuthState {
        ensureApiCredentials()
        val passwordBytes = String(password).toByteArray(Charsets.UTF_8)
        password.fill('\u0000')
        updateAuthBusy(true, "Menghitung bukti SRP-6a dan memverifikasi 2FA…")
        return try {
            require(passwordBytes.isNotEmpty()) { "Kata sandi 2FA tidak boleh kosong" }
            val info = cachedPasswordInfo ?: run {
                val raw = clientPool.connection("user", 0L, pendingAuthDc, "ctrl")
                    .invoke(ApiFunctions.accountGetPassword(), "auth")
                AccountPasswordInfo.decode(raw).also { cachedPasswordInfo = it }
            }
            val algo = info.currentAlgo
                ?: throw IllegalStateException("Algoritma KDF 2FA tidak didukung oleh versi ini.")
            val srpB = info.srpB ?: throw IllegalStateException("Parameter SRP server tidak tersedia.")
            val srpId = info.srpId ?: throw IllegalStateException("ID sesi SRP tidak tersedia.")

            val proof = withContext(Dispatchers.Default) {
                Srp6a.computeProof(
                    passwordUtf8 = passwordBytes,
                    salt1 = algo.salt1,
                    salt2 = algo.salt2,
                    g = algo.g,
                    pBytes = algo.p,
                    bServerBytes = srpB,
                )
            }
            val rawAuth = clientPool.connection("user", 0L, pendingAuthDc, "ctrl")
                .invoke(ApiFunctions.authCheckPassword(srpId, proof.a, proof.m1), "auth")
            when (val auth = AuthAuthorizationResult.decode(rawAuth)) {
                is AuthAuthorizationResult.Authorized -> finalizeUserLogin(auth.user, pendingAuthDc)
                AuthAuthorizationResult.SignUpRequired ->
                    throw IllegalStateException("Registrasi akun diperlukan di aplikasi Telegram resmi.")
            }
        } catch (e: MtprotoRpcException) {
            if (e.rpcMessage.trim() == "SRP_ID_INVALID") {
                cachedPasswordInfo = null
            }
            emitAuthFailure(e, stage = "auth.checkPassword", dcId = pendingAuthDc)
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            emitAuthFailure(t, stage = "auth.checkPassword", dcId = pendingAuthDc)
        } finally {
            passwordBytes.fill(0)
        }
    }

    private suspend fun finalizeUserLogin(user: TgUserInfo, homeDc: Int): AuthState {
        cancelQrPolling()
        pendingPhone = null
        pendingPhoneCodeHash = null
        cachedPasswordInfo = null
        pendingAuthDc = homeDc
        database.promoteUserSessions(user.id, testDcEnabled)
        database.saveUserProfile(
            userId = user.id,
            username = user.username,
            displayName = user.displayName,
            isPremium = user.isPremium,
            homeDc = homeDc,
        )
        database.walCheckpoint()
        clientPool.resetConnections()
        val hasChannels = database.listChannels().isNotEmpty()
        val next = AuthState(
            step = if (hasChannels) AuthStep.AUTHENTICATED else AuthStep.CHANNEL_SETUP,
            userId = user.id,
            username = user.username,
            displayName = user.displayName,
            isPremium = user.isPremium,
            homeDc = homeDc,
            useTestDc = testDcEnabled,
            isBusy = false,
            authBusyMessage = null,
            authError = null,
        )
        _authState.value = next
        _connectionState.value = ConnectionState.READY
        _events.tryEmit(DriveEvent.AuthStateChanged(next))
        logger.log("INFO", "Auth", "Authenticated as ${user.displayName} (id=${user.id}, dc=$homeDc)")
        return next
    }

    override suspend fun completeChannelSetup() {
        val next = _authState.value.copy(step = AuthStep.AUTHENTICATED)
        _authState.value = next
        _events.tryEmit(DriveEvent.AuthStateChanged(next))
    }

    override suspend fun logout() {
        cancelQrPolling()
        pendingPhone = null
        pendingPhoneCodeHash = null
        cachedPasswordInfo = null
        runCatching {
            val uid = _authState.value.userId ?: 0L
            if (uid != 0L) {
                clientPool.connection("user", uid, _authState.value.homeDc ?: 2).invoke(ApiFunctions.authLogOut(), "auth")
            }
        }
        clientPool.resetConnections()
        database.clearUserSessions()
        database.walCheckpoint()
        rangeServer.revokeAll()
        val next = AuthState(step = AuthStep.SIGNED_OUT, useTestDc = testDcEnabled)
        _authState.value = next
        _connectionState.value = ConnectionState.DISCONNECTED
        _events.tryEmit(DriveEvent.AuthStateChanged(next))
        logger.log("INFO", "Auth", "User logged out and local sessions cleared")
    }

    override suspend fun list(
        parentId: String?,
        sort: SortSpec,
        cursor: String?,
        limit: Int,
        categoryFilter: FileCategory?,
    ): Page<FileItem> = database.listFiles(parentId, sort, cursor, limit, FileStatus.ACTIVE, categoryFilter)

    override suspend fun getDetail(fileId: String): FileDetail? = database.getFileDetail(fileId)
    override suspend fun search(query: String, filter: SearchFilter): Page<FileItem> = database.searchFiles(query, filter)
    override suspend fun recent(): List<FileItem> = database.listRecent()
    override suspend fun continueWatching(): List<FileItem> = database.listContinueWatching()
    override suspend fun bookmarks(): List<FileItem> = database.listBookmarks()
    override suspend fun offlinePins(): List<FileItem> = database.listOfflinePins()
    override suspend fun trashList(): List<FileItem> = database.listFiles(null, status = FileStatus.TRASHED).items
    override suspend fun gallery(offset: Int, limit: Int, categoryFilter: FileCategory?): Page<FileItem> =
        database.listGallery(limit = limit, offset = offset, categoryFilter = categoryFilter)
    override suspend fun galleryCount(categoryFilter: FileCategory?): Long = database.countGallery(categoryFilter)
    override suspend fun storageSummary(): StorageSummary = database.getStorageSummary()

    override suspend fun createFolder(parentId: String?, name: String): FileItem {
        val safeName = FileNames.validateNewName(name)
        val created = database.insertFolder(parentId, safeName)
        _events.tryEmit(DriveEvent.CatalogChanged(setOf(parentId)))
        return created
    }

    override suspend fun saveNote(parentId: String?, fileName: String, content: String, existingFileId: String?): FileItem {
        val safeName = FileNames.validateNewName(if (fileName.endsWith(".md") || fileName.endsWith(".txt")) fileName else "$fileName.md")
        val bytes = content.toByteArray(Charsets.UTF_8)
        val fileId = existingFileId ?: Uuids.randomString()
        val notesDir = File(spoolDir, "notes").apply { mkdirs() }
        File(notesDir, "$fileId.md").writeBytes(bytes)
        val now = System.currentTimeMillis()
        if (existingFileId != null) {
            val existing = database.getFileItem(existingFileId)
            if (existing != null) {
                database.updateFileContentMeta(existingFileId, safeName, bytes.size.toLong(), now)
                _events.tryEmit(DriveEvent.CatalogChanged(setOf(existing.parentId)))
                return existing.copy(name = safeName, sizeBytes = bytes.size.toLong(), modifiedMs = now)
            }
        }
        val item = FileItem(
            id = fileId,
            parentId = parentId,
            name = safeName,
            isFolder = false,
            mimeType = if (safeName.endsWith(".txt")) "text/plain" else "text/markdown",
            category = FileCategory.DOCUMENT,
            sizeBytes = bytes.size.toLong(),
            modifiedMs = now,
            createdMs = now,
        )
        database.insertActiveFileWithParts(item, emptyList(), null, null)
        _events.tryEmit(DriveEvent.CatalogChanged(setOf(parentId)))
        return item
    }

    override suspend fun readNoteContent(fileId: String): String? {
        val f = File(File(spoolDir, "notes"), "$fileId.md")
        return if (f.exists()) f.readText(Charsets.UTF_8) else null
    }

    override suspend fun rename(fileId: String, newName: String) {
        database.renameFile(fileId, FileNames.validateNewName(newName))
        _events.tryEmit(DriveEvent.CatalogChanged(setOf(null)))
    }

    override suspend fun moveItems(ids: List<String>, targetParentId: String?) {
        database.moveItems(ids, targetParentId)
        runCatching { database.recomputeFolderSizes() }
        _events.tryEmit(DriveEvent.CatalogChanged(setOf(targetParentId)))
    }

    override suspend fun copyItems(ids: List<String>, targetParentId: String?) {
        val now = System.currentTimeMillis()
        for (id in ids) {
            val detail = database.getFileDetail(id) ?: continue
            if (detail.parts.isNotEmpty()) {
                throw IllegalStateException("Salin file berbasis part Telegram belum didukung tanpa unggah ulang agar tidak membuat entri kosong.")
            }
            val copyName = FileNames.conflictName(detail.item.name, "copy")
            val copyId = Uuids.randomString()
            if (!detail.item.isFolder) {
                val srcNote = File(File(spoolDir, "notes"), "$id.md")
                if (srcNote.exists()) {
                    val notesDir = File(spoolDir, "notes").apply { mkdirs() }
                    srcNote.copyTo(File(notesDir, "$copyId.md"), overwrite = true)
                }
            }
            database.insertActiveFileWithParts(
                detail.item.copy(id = copyId, parentId = targetParentId, name = copyName, modifiedMs = now, createdMs = now),
                emptyList(),
                detail.hashAlg,
                detail.hashValue,
            )
        }
        _events.tryEmit(DriveEvent.CatalogChanged(setOf(targetParentId)))
    }

    override suspend fun trash(ids: List<String>) {
        database.setTrashState(ids, trashed = true)
        runCatching { database.recomputeFolderSizes() }
        _events.tryEmit(DriveEvent.CatalogChanged(setOf(null)))
    }

    override suspend fun restore(ids: List<String>) {
        database.setTrashState(ids, trashed = false)
        runCatching { database.recomputeFolderSizes() }
        _events.tryEmit(DriveEvent.CatalogChanged(setOf(null)))
    }

    override suspend fun purge(ids: List<String>) {
        database.purgeItems(ids)
        runCatching { database.recomputeFolderSizes() }
        val userId = _authState.value.userId
        val homeDc = _authState.value.homeDc ?: 2
        if (userId != null && _settings.value.purgeGraceHours <= 0) {
            runCatching { telegramOps.executePendingDeletes(userId, homeDc, 0) }
        }
        _events.tryEmit(DriveEvent.CatalogChanged(setOf(null)))
    }

    override suspend fun pendingDeletes(): List<PendingDeleteItem> =
        database.listPendingDeletes(_settings.value.purgeGraceHours)

    override suspend fun cancelPurge(channelId: Long, messageId: Int) {
        database.cancelPendingDelete(channelId, messageId)
    }

    override suspend fun setBookmark(fileId: String, bookmarked: Boolean) {
        database.setBookmark(fileId, bookmarked)
        _events.tryEmit(DriveEvent.CatalogChanged(setOf(null)))
    }

    override suspend fun setOfflinePin(fileId: String, pinned: Boolean) {
        database.setOfflinePin(fileId, pinned)
        _events.tryEmit(DriveEvent.CatalogChanged(setOf(null)))
    }

    override suspend fun setViewState(fileId: String, positionMs: Long, durationMs: Long) {
        database.setViewState(fileId, positionMs, durationMs)
    }

    private fun requireAuthenticatedSession(): Pair<Long, Int> {
        val uid = _authState.value.userId
            ?: throw EngineError.AuthRequired("Masuk ke akun Telegram terlebih dahulu.")
        val dc = _authState.value.homeDc ?: 2
        return uid to dc
    }

    private fun launchTransferJob(job: TransferJob) {
        synchronized(transferDispatchLock) {
            if (_authState.value.userId == null) return
            activeTransferJobs.remove(job.id)?.cancel()
            transferWaitQueue.removeAll { it.id == job.id }
            val maxParallel = _settings.value.parallelFiles.coerceIn(1, 6)
            if (activeTransferJobs.size >= maxParallel) {
                transferWaitQueue.offer(job)
                return
            }
            startTransferJobLocked(job)
        }
    }

    private fun startTransferJobLocked(job: TransferJob) {
        val uid = _authState.value.userId ?: return
        val homeDc = _authState.value.homeDc ?: 2
        val launched = scope.launch {
            try {
                if (job.kind == TransferKind.UPLOAD) {
                    telegramOps.uploadJob(job, uid, homeDc) { updated ->
                        _events.tryEmit(DriveEvent.JobStateChanged(updated))
                        if (updated.state == JobState.COMPLETED) {
                            _events.tryEmit(DriveEvent.CatalogChanged(setOf(updated.parentId)))
                        }
                    }
                } else {
                    telegramOps.downloadJob(job, uid, homeDc) { updated ->
                        _events.tryEmit(DriveEvent.JobStateChanged(updated))
                    }
                }
            } finally {
                synchronized(transferDispatchLock) {
                    activeTransferJobs.remove(job.id)
                    drainTransferQueueLocked()
                }
            }
        }
        activeTransferJobs[job.id] = launched
    }

    private fun drainTransferQueueLocked() {
        val maxParallel = _settings.value.parallelFiles.coerceIn(1, 6)
        while (activeTransferJobs.size < maxParallel) {
            val next = transferWaitQueue.poll() ?: break
            startTransferJobLocked(next)
        }
    }

    override suspend fun enqueueUpload(localUri: String, name: String, sizeBytes: Long, parentId: String?): TransferJob {
        requireAuthenticatedSession()
        val now = System.currentTimeMillis()
        val job = TransferJob(
            id = Uuids.randomString(),
            kind = TransferKind.UPLOAD,
            fileId = null,
            parentId = parentId,
            localUri = localUri,
            name = name,
            sizeBytes = sizeBytes,
            doneBytes = 0L,
            state = JobState.QUEUED,
            createdAtMs = now,
            updatedAtMs = now,
        )
        database.upsertTransferJob(job)
        _events.tryEmit(DriveEvent.JobStateChanged(job))
        launchTransferJob(job)
        return job
    }

    override suspend fun enqueueDownload(fileId: String, localUri: String): TransferJob {
        requireAuthenticatedSession()
        val item = database.getFileItem(fileId) ?: throw EngineError.NotFound()
        val now = System.currentTimeMillis()
        val job = TransferJob(
            id = Uuids.randomString(),
            kind = TransferKind.DOWNLOAD,
            fileId = fileId,
            parentId = null,
            localUri = localUri,
            name = item.name,
            sizeBytes = item.sizeBytes,
            doneBytes = 0L,
            state = JobState.QUEUED,
            createdAtMs = now,
            updatedAtMs = now,
        )
        database.upsertTransferJob(job)
        _events.tryEmit(DriveEvent.JobStateChanged(job))
        launchTransferJob(job)
        return job
    }

    override suspend fun pauseJob(jobId: String, reason: PauseReason) {
        activeTransferJobs.remove(jobId)?.cancel()
        val job = database.listTransferJobs().firstOrNull { it.id == jobId } ?: return
        val updated = job.copy(state = JobState.PAUSED, pauseReason = reason, updatedAtMs = System.currentTimeMillis())
        database.upsertTransferJob(updated)
        _events.tryEmit(DriveEvent.JobStateChanged(updated))
    }

    override suspend fun resumeJob(jobId: String) {
        val job = database.listTransferJobs().firstOrNull { it.id == jobId } ?: return
        val updated = job.copy(state = JobState.QUEUED, pauseReason = null, updatedAtMs = System.currentTimeMillis())
        database.upsertTransferJob(updated)
        _events.tryEmit(DriveEvent.JobStateChanged(updated))
        launchTransferJob(updated)
    }

    override suspend fun cancelJob(jobId: String) {
        activeTransferJobs.remove(jobId)?.cancel()
        val job = database.listTransferJobs().firstOrNull { it.id == jobId } ?: return
        val updated = job.copy(state = JobState.CANCELLED, updatedAtMs = System.currentTimeMillis())
        database.upsertTransferJob(updated)
        database.deleteJobBitmasks(jobId)
        _events.tryEmit(DriveEvent.JobStateChanged(updated))
    }

    override suspend fun retryJob(jobId: String) {
        val job = database.listTransferJobs().firstOrNull { it.id == jobId } ?: return
        val updated = job.copy(state = JobState.QUEUED, error = null, updatedAtMs = System.currentTimeMillis())
        database.upsertTransferJob(updated)
        _events.tryEmit(DriveEvent.JobStateChanged(updated))
        launchTransferJob(updated)
    }

    override suspend fun jobs(): List<TransferJob> = database.listTransferJobs()

    override suspend fun createStreamUrl(fileId: String, ttlSeconds: Int): String {
        val (detail, reader) = buildRangeReader(fileId)
        cachedReaders[fileId] = detail.item.name to reader
        return rangeServer.createStreamUrl(fileId, detail.item.name, ttlSeconds)
    }

    override fun revokeStreamUrl(url: String) {
        rangeServer.revokeUrl(url)
    }

    override fun revokeAllStreamUrls() {
        rangeServer.revokeAll()
        cachedReaders.clear()
    }

    override fun isRangeServerServing(): Boolean = rangeServer.isServing()
    override fun isStreamingBusy(): Boolean = rangeServer.isBusy()
    override fun lastStreamActivityMs(): Long = rangeServer.lastActivityMs()

    private suspend fun ensurePartMetadataReady(userId: Long, homeDc: Int, initialDetail: FileDetail): FileDetail {
        val missingParts = initialDetail.parts.filter {
            it.tgDocId == null || it.tgAccessHash == null || it.plainSize == null
        }
        if (missingParts.isEmpty()) return initialDetail
        val neededChannelIds = missingParts.map { it.channelId }.toSet()
        val channelsById = database.listChannels().associateBy { it.channelId }
        val lacksChannelAccess = neededChannelIds.any { channelsById[it]?.accessHash == null }
        if (lacksChannelAccess) {
            runCatching { telegramOps.discoverAccountChannels(userId, homeDc, includeArchived = true) }
                .onFailure { err ->
                    logger.log("WARN", "Stream", "Auto-discover channel gagal: ${err::class.simpleName}: ${Redactor.redact(err.message.orEmpty())}")
                }
        }
        runCatching { telegramOps.refreshPartMetadata(userId, homeDc, missingParts) }
            .onFailure { err ->
                logger.log("WARN", "Stream", "Refresh metadata part gagal: ${err::class.simpleName}: ${Redactor.redact(err.message.orEmpty())}")
            }
        return database.getFileDetail(initialDetail.item.id) ?: throw EngineError.NotFound()
    }

    private suspend fun buildRangeReader(fileId: String): Pair<FileDetail, RangeReader> {
        val (userId, homeDc) = requireAuthenticatedSession()
        val rawDetail = database.getFileDetail(fileId) ?: throw EngineError.NotFound()
        if (rawDetail.parts.isEmpty()) throw EngineError.NotFound("No Telegram parts attached to file")
        val detail = ensurePartMetadataReady(userId, homeDc, rawDetail)
        if (detail.parts.any { it.tgDocId == null || it.tgAccessHash == null }) {
            throw IllegalStateException(
                "Metadata dokumen Telegram belum lengkap untuk file ini. Buka Alat → Channel dan sinkronkan channel akun Telegram terlebih dahulu.",
            )
        }
        if (detail.parts.any { it.plainSize == null }) throw EngineError.MissingPartSize()
        val fetcher = telegramOps.createPartChunkFetcher(userId, homeDc)
        val interceptor = if (detail.item.encryptionFormat == "tde1" && detail.item.encryptionKeyId != null) {
            val keyBytes = database.loadDriveEncryptionKeyBytes(detail.item.encryptionKeyId!!, sealer)
            if (keyBytes != null) {
                val encSize = detail.parts.sumOf { it.plainSize ?: 0L }
                object : PlainRangeInterceptor {
                    override val plainTotalSize: Long = detail.item.sizeBytes
                    override fun readPlain(startInclusive: Long, length: Int, rawReader: (Long, Int) -> ByteArray): ByteArray =
                        Tde1Cipher.readPlainRange(keyBytes, startInclusive, length, detail.item.sizeBytes, encSize, rawReader)
                }
            } else {
                null
            }
        } else {
            null
        }
        val reader = RangeReader(
            parts = detail.parts,
            fetcher = fetcher,
            interceptor = interceptor,
        )
        return detail to reader
    }

    override suspend fun readFileRange(fileId: String, offset: Long, length: Int): ByteArray {
        val cached = cachedReaders[fileId]?.second
        val reader = cached ?: buildRangeReader(fileId).let { (detail, r) ->
            cachedReaders[fileId] = detail.item.name to r
            r
        }
        return kotlinx.coroutines.withContext(Dispatchers.IO) {
            reader.readRange(offset, length)
        }
    }

    override suspend fun downloadFileToCache(
        fileId: String,
        category: CacheCategory,
        fileNameHint: String?,
        onProgress: (Long, Long) -> Unit,
    ): File = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val targetDir = when (category) {
            CacheCategory.DOCS -> docsCacheDir()
            CacheCategory.THUMBNAIL -> thumbsCacheDir()
            else -> mediaCacheDir()
        }
        val detail = database.getFileDetail(fileId) ?: throw EngineError.NotFound()
        val safeExt = (fileNameHint ?: detail.item.name).substringAfterLast('.', "").lowercase()
            .replace(Regex("[^a-z0-9]"), "").take(8)
        val fileName = if (safeExt.isNotEmpty()) "${fileId.replace("-", "")}.$safeExt" else fileId.replace("-", "")
        val finalFile = File(targetDir, fileName)
        if (finalFile.exists() && finalFile.length() == detail.item.sizeBytes && detail.item.sizeBytes > 0L) {
            database.touchCacheEntry(finalFile.absolutePath)
            onProgress(finalFile.length(), detail.item.sizeBytes)
            return@withContext finalFile
        }
        val (_, reader) = buildRangeReader(fileId)
        val total = reader.totalSize
        // Ensure free space guard before writing large cached files to disk.
        val usable = runCatching { cacheDir.usableSpace }.getOrDefault(Long.MAX_VALUE)
        val minHeadroom = 64L * 1024L * 1024L
        if (total > 0L && usable < total + minHeadroom) {
            evictCacheIfNeeded()
            val afterEvict = runCatching { cacheDir.usableSpace }.getOrDefault(Long.MAX_VALUE)
            if (afterEvict < total + minHeadroom) {
                throw java.io.IOException("Ruang penyimpanan cache tidak cukup untuk menyimpan file ini.")
            }
        }
        tmpCacheDir().mkdirs()
        val tmpFile = File(tmpCacheDir(), "${fileName}_${System.nanoTime()}.part")
        try {
            tmpFile.outputStream().buffered(64 * 1024).use { out ->
                var pos = 0L
                val chunk = 256 * 1024
                while (pos < total) {
                    if (!kotlin.coroutines.coroutineContext.isActive) {
                        throw kotlinx.coroutines.CancellationException("Cache download cancelled")
                    }
                    val readLen = minOf(chunk.toLong(), total - pos).toInt()
                    val data = reader.readRange(pos, readLen)
                    if (data.isEmpty()) break
                    out.write(data)
                    pos += data.size
                    onProgress(pos, total)
                }
            }
            if (finalFile.exists()) finalFile.delete()
            if (!tmpFile.renameTo(finalFile)) {
                tmpFile.copyTo(finalFile, overwrite = true)
                tmpFile.delete()
            }
            database.upsertCacheEntry(
                path = finalFile.absolutePath,
                category = category,
                sizeBytes = finalFile.length(),
                isPinned = detail.item.offline,
            )
            evictCacheIfNeeded()
            finalFile
        } catch (t: Throwable) {
            runCatching { tmpFile.delete() }
            throw t
        }
    }

    override suspend fun fetchLightStrippedThumb(fileId: String): ByteArray? {
        val (userId, homeDc) = runCatching { requireAuthenticatedSession() }.getOrNull() ?: return null
        val detail = database.getFileDetail(fileId) ?: return null
        val firstPart = detail.parts.firstOrNull() ?: return null
        return runCatching {
            telegramOps.refreshPartMetadata(userId, homeDc, listOf(firstPart))
                .values.firstOrNull()?.strippedThumb
        }.getOrNull()
    }

    override suspend fun fetchRemoteThumbnail(fileId: String): Pair<ByteArray, Boolean>? {
        val (userId, homeDc) = runCatching { requireAuthenticatedSession() }.getOrNull() ?: return null
        val detail = database.getFileDetail(fileId) ?: return null
        val firstPart = detail.parts.firstOrNull() ?: return null
        return runCatching {
            telegramOps.fetchDocumentThumbnail(userId, homeDc, firstPart)
        }.getOrNull()
    }

    override suspend fun loadFileViewerMeta(fileId: String): FileViewerMeta? =
        database.loadFileViewerMeta(fileId)

    override suspend fun saveFileViewerMeta(meta: FileViewerMeta) {
        database.saveFileViewerMeta(meta)
    }

    override suspend fun clearStreamCacheForFile(fileId: String) {
        cachedReaders.remove(fileId)
        val prefix = fileId.replace("-", "")
        val pinnedPaths = runCatching { database.listPinnedCachePaths() }.getOrDefault(emptySet())
        val matchingFiles = mediaCacheDir().listFiles().orEmpty()
            .filter { it.isFile && it.name.startsWith(prefix) }
        val dbPaths = database.listCachePaths(setOf(CacheCategory.MEDIA))
            .filter { File(it).name.startsWith(prefix) }
        val allPaths = (matchingFiles.map { it.absolutePath } + dbPaths).toSet()
        val removedFromDb = database.clearCacheEntriesByPaths(allPaths, includePinned = false).toSet()
        for (path in allPaths) {
            if (path in pinnedPaths && path !in removedFromDb) continue
            runCatching { File(path).delete() }
        }
    }

    override suspend fun addBot(token: String, preset: BotPreset): BotItem {
        val (userId, homeDc) = requireAuthenticatedSession()
        val trimmed = token.trim()
        val botId = trimmed.substringBefore(':').toLongOrNull()
            ?: throw IllegalArgumentException("Bot token harus diawali angka ID bot.")
        require(trimmed.contains(':') && trimmed.length >= 25) { "Format bot token tidak valid." }
        val activeChannel = database.getSelectedChannel()
        if (activeChannel != null && !BotPoolScheduler.canPromoteAnotherAdmin(activeChannel.adminCountEst)) {
            throw EngineError.PermissionDenied("Channel sudah mencapai batas 50 admin Telegram.")
        }
        val bot = telegramOps.importAndBindBot(userId, homeDc, botId, trimmed, preset, activeChannel)
        _events.tryEmit(DriveEvent.BotStatusChanged(botId, bot.status))
        return bot
    }

    override suspend fun removeBot(botId: Long) {
        database.removeBotAndQueueRevoke(botId)
        scope.launch { runCatching { clientPool.stopAllForOwner("bot", botId) } }
        val userId = _authState.value.userId
        val homeDc = _authState.value.homeDc ?: 2
        if (userId != null) {
            runCatching { telegramOps.drainPendingBotRevokes(userId, homeDc) }
        }
        _events.tryEmit(DriveEvent.BotStatusChanged(botId, BotStatus.DISABLED, "Dicabut / masuk antrean auto-demote"))
    }

    override suspend fun bots(): List<BotItem> = database.listBots()

    override suspend fun setBotPreset(preset: BotPreset) {
        val current = database.listBots()
        botScheduler.applyPreset(preset, current)
        database.updateBotRate(null, preset.rateIntervalMs, preset.rateBurst, preset.maxParallel)
    }

    override suspend fun updateBotRate(botId: Long?, intervalMs: Long, burst: Int, maxParallel: Int) {
        database.updateBotRate(
            botId,
            intervalMs.coerceIn(10L, 2000L),
            burst.coerceIn(1, 50),
            maxParallel.coerceIn(1, 16),
        )
    }

    override suspend fun botHealthCheck(): List<BotItem> {
        val list = database.listBots()
        val userId = _authState.value.userId
        val homeDc = _authState.value.homeDc ?: 2
        for (bot in list) {
            if (userId != null) {
                val status = telegramOps.checkBotHealth(bot, homeDc)
                _events.tryEmit(DriveEvent.BotStatusChanged(bot.botId, status))
            } else if (bot.status == BotStatus.COOLDOWN && (bot.cooldownUntilMs ?: 0L) <= System.currentTimeMillis()) {
                database.updateBotStatus(bot.botId, BotStatus.HEALTHY, null, null)
            }
        }
        return database.listBots()
    }

    override suspend fun channels(): List<ChannelItem> = database.listChannels()

    override suspend fun createChannel(title: String, prefix: String, asIndexChannel: Boolean, makePrimary: Boolean): ChannelItem {
        val (userId, homeDc) = requireAuthenticatedSession()
        return telegramOps.createChannel(userId, homeDc, title, prefix, asIndexChannel, makePrimary)
    }

    override suspend fun selectChannel(channelId: Long) {
        database.selectChannel(channelId)
        _events.tryEmit(DriveEvent.CatalogChanged(setOf(null)))
    }

    override suspend fun setIndexChannel(channelId: Long) {
        val ch = database.listChannels().firstOrNull { it.channelId == channelId }
            ?: throw IllegalArgumentException("Channel tidak ditemukan: $channelId")
        database.setIndexChannel(ch.channelId, ch.accessHash)
        _events.tryEmit(DriveEvent.SyncStatusChanged(database.getSyncStatus()))
    }

    override suspend fun setAutoRollover(channelId: Long, enabled: Boolean, threshold: Int) {
        val existing = database.listChannels().firstOrNull { it.channelId == channelId } ?: return
        database.upsertChannel(existing.copy(autoRollover = enabled, partLimitThreshold = threshold.coerceIn(1_000, 1_000_000)))
    }

    override suspend fun shares(): List<ShareItem> = database.listShares()
    override suspend fun revokeShare(shareId: String) {
        database.revokeShare(shareId)
    }

    override suspend fun syncStatus(): SyncStatus = database.getSyncStatus()
    override suspend fun syncOutbox(): List<SyncOutboxItem> = database.listSyncOutbox()

    override suspend fun syncNow(): SyncStatus {
        val userId = _authState.value.userId
        val homeDc = _authState.value.homeDc ?: 2
        val status = if (userId != null) {
            runCatching { telegramOps.drainPendingBotRevokes(userId, homeDc) }
            runCatching { telegramOps.executePendingDeletes(userId, homeDc, _settings.value.purgeGraceHours) }
            telegramOps.syncIndexChannel(userId, homeDc)
        } else {
            database.getSyncStatus()
        }
        _events.tryEmit(DriveEvent.SyncStatusChanged(status))
        _events.tryEmit(DriveEvent.CatalogChanged(setOf(null)))
        return status
    }

    override suspend fun exportSnapshot(targetFile: File): File {
        val ops = database.listSyncOutbox(500)
        val lines = ops.joinToString("\n") {
            """{"opId":"${it.opId}","lamportTs":${it.lamportTs},"kind":"${it.opKind}"}"""
        }
        val (payload, _) = vaultline.sync.SyncWireFormat.wrapPayload(lines.toByteArray(Charsets.UTF_8))
        targetFile.parentFile?.mkdirs()
        targetFile.writeBytes(payload)
        return targetFile
    }

    override suspend fun importSnapshot(sourceFile: File): Int {
        val bytes = sourceFile.readBytes()
        val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val unwrapped = vaultline.sync.SyncWireFormat.unwrapPayload(bytes, sha)
        val count = unwrapped.toString(Charsets.UTF_8).lineSequence().count { it.isNotBlank() }
        merger.appliedOps.clear()
        return count
    }

    override suspend fun importDump(sourceFile: File, selectedUserId: Long?): ImportReport {
        val staging = File(dataDir, "import_staging.db")
        val backupDir = File(dataDir, "backups")
        val report = try {
            val imported = TeldriveImporter(driver, sealer).importPlainDump(
                sourceFile = sourceFile,
                stagingDbFile = staging,
                targetDbFile = database.dbFile,
                backupDir = backupDir,
                selectedUserId = selectedUserId,
                promoteOnPass = false,
            )
            if (imported.verdict != vaultline.model.ImportVerdict.FAILED && staging.exists()) {
                val merge = database.mergeCatalogFromDetailed(staging, backupDir)
                runCatching { database.recomputeFolderSizes() }
                _settings.value = database.getSettings()
                _events.tryEmit(DriveEvent.CatalogChanged(setOf(null)))
                val updatedWarnings = if (merge.sourceAccountMismatch) {
                    imported.warnings + "Akun sumber DB (user_id=${merge.sourceUserId}) berbeda dengan akun Telegram aktif (${merge.activeUserId}). File tetap terikat ke channel aslinya; unduh/stream hanya berhasil jika akun aktif memiliki akses ke channel tersebut."
                } else {
                    imported.warnings
                }
                imported.copy(
                    warnings = updatedWarnings,
                    verdict = if (merge.sourceAccountMismatch && imported.verdict == vaultline.model.ImportVerdict.PASSED) {
                        vaultline.model.ImportVerdict.PASSED_WITH_WARNINGS
                    } else {
                        imported.verdict
                    },
                    sourceAccountMismatch = merge.sourceAccountMismatch,
                    activeAccountUserId = merge.activeUserId,
                    boundChannelIds = merge.boundChannelIds.ifEmpty { imported.boundChannelIds },
                )
            } else {
                imported
            }
        } finally {
            deleteSqliteTempFiles(staging)
        }
        logger.log("INFO", "Importer", "Import finished verdict=${report.verdict} files=${report.filesImported}")
        return report
    }

    override suspend fun importFromPostgres(
        connectionUri: String,
        selectedUserId: Long?,
        onProgress: (String) -> Unit,
    ): ImportReport {
        val staging = File(dataDir, "import_staging.db")
        val backupDir = File(dataDir, "backups")
        val tempDump = File(spoolDir, "pg_direct_import.sql")
        logger.log("INFO", "Importer", "Starting direct read-only PostgreSQL TLS import")
        val report = try {
            val imported = PostgresDirectImporter(driver, sealer).importFromConnectionString(
                rawConnectionUri = connectionUri,
                stagingDbFile = staging,
                targetDbFile = database.dbFile,
                backupDir = backupDir,
                tempDumpFile = tempDump,
                selectedUserId = selectedUserId,
                promoteOnPass = false,
                onProgress = onProgress,
            )
            if (imported.verdict != vaultline.model.ImportVerdict.FAILED && staging.exists()) {
                onProgress("Merging catalog into active vault (preserving session)…")
                val merge = database.mergeCatalogFromDetailed(staging, backupDir)
                runCatching { database.recomputeFolderSizes() }
                _settings.value = database.getSettings()
                _events.tryEmit(DriveEvent.CatalogChanged(setOf(null)))
                val updatedWarnings = if (merge.sourceAccountMismatch) {
                    imported.warnings + "Akun sumber DB (user_id=${merge.sourceUserId}) berbeda dengan akun Telegram aktif (${merge.activeUserId}). File tetap terikat ke channel aslinya; unduh/stream hanya berhasil jika akun aktif memiliki akses ke channel tersebut."
                } else {
                    imported.warnings
                }
                imported.copy(
                    warnings = updatedWarnings,
                    verdict = if (merge.sourceAccountMismatch && imported.verdict == vaultline.model.ImportVerdict.PASSED) {
                        vaultline.model.ImportVerdict.PASSED_WITH_WARNINGS
                    } else {
                        imported.verdict
                    },
                    sourceAccountMismatch = merge.sourceAccountMismatch,
                    activeAccountUserId = merge.activeUserId,
                    boundChannelIds = merge.boundChannelIds.ifEmpty { imported.boundChannelIds },
                )
            } else {
                imported
            }
        } finally {
            deleteSqliteTempFiles(staging)
        }
        logger.log("INFO", "Importer", "Direct PostgreSQL import finished verdict=${report.verdict} files=${report.filesImported}")
        return report
    }

    private fun deleteSqliteTempFiles(dbFile: File) {
        runCatching { if (dbFile.exists()) dbFile.delete() }
        runCatching { File("${dbFile.absolutePath}-wal").takeIf { it.exists() }?.delete() }
        runCatching { File("${dbFile.absolutePath}-shm").takeIf { it.exists() }?.delete() }
    }

    override suspend fun verifySample(sampleCount: Int, seed: Long, fullRead: Boolean): VerificationReport {
        val start = System.currentTimeMillis()
        val rng = Random(seed)
        val allItems = database.listRecent(500).filter { !it.isFolder && !it.isEncrypted }
        val picked = allItems.shuffled(rng).take(sampleCount.coerceAtLeast(1))
        val results = ArrayList<VerificationSampleResult>()
        val missingCategories = ArrayList<String>()
        if (picked.none { it.sizeBytes < 10L * 1024 * 1024 }) missingCategories.add("small_file")
        if (picked.none { it.sizeBytes > 2L * 1024 * 1024 * 1024 }) missingCategories.add("multi_part_gt_2gb")

        val userId = _authState.value.userId
        val homeDc = _authState.value.homeDc ?: 2
        var totalBytesRead = 0L
        for (item in picked) {
            val detail = database.getFileDetail(item.id)
            if (detail == null) {
                results.add(
                    VerificationSampleResult(
                        fileId = item.id,
                        fileName = item.name,
                        category = item.category.name,
                        sizeBytes = item.sizeBytes,
                        bytesRead = 0L,
                        passed = false,
                        integrityMode = "MISSING_DETAIL",
                        errorCode = "NOT_FOUND",
                        errorMessage = "Detail file tidak ditemukan",
                    ),
                )
                continue
            }
            if (userId != null && detail.parts.isNotEmpty()) {
                val res = telegramOps.verifyRemoteFileSample(userId, homeDc, detail, fullRead)
                totalBytesRead += res.bytesRead
                results.add(res)
            } else {
                val missingSize = detail.parts.any { it.plainSize == null }
                results.add(
                    VerificationSampleResult(
                        fileId = item.id,
                        fileName = item.name,
                        category = item.category.name,
                        sizeBytes = item.sizeBytes,
                        bytesRead = 0L,
                        passed = !missingSize,
                        integrityMode = if (detail.hashValue != null) "METADATA_ONLY_OFFLINE_HASH" else "METADATA_ONLY_OFFLINE",
                        errorCode = if (missingSize) "MISSING_PART_SIZE" else null,
                        errorMessage = if (missingSize) "Jalankan Backfill Part Sizes terlebih dahulu" else null,
                    ),
                )
            }
        }
        val dbSha = hashDbFile()
        val report = VerificationReport(
            databaseSha256 = dbSha,
            seed = seed,
            createdAtMs = start,
            durationMs = (System.currentTimeMillis() - start).coerceAtLeast(1L),
            fullRead = fullRead,
            totalBytesRead = totalBytesRead,
            samples = results,
            missingCategories = missingCategories,
            passed = results.all { it.passed },
        )
        lastVerification = report
        return report
    }

    override suspend fun latestVerificationReport(): VerificationReport? = lastVerification

    override suspend fun backfillPartSizes(): Int {
        val (userId, homeDc) = requireAuthenticatedSession()
        val count = telegramOps.backfillPartSizes(userId, homeDc)
        if (count > 0) _events.tryEmit(DriveEvent.CatalogChanged(setOf(null)))
        return count
    }

    override suspend fun proxies(): List<ProxyItem> = database.listProxies()
    override suspend fun upsertProxy(proxy: ProxyItem, secret: String?) {
        database.upsertProxy(proxy, secret)
        refreshActiveProxy(resetConnections = true)
    }

    override suspend fun deleteProxy(proxyId: String) {
        database.deleteProxy(proxyId)
        refreshActiveProxy(resetConnections = true)
    }

    private suspend fun refreshActiveProxy(resetConnections: Boolean) {
        val record = database.getActiveProxyRecord()
        val next = record?.let { rec ->
            when (rec.kind) {
                vaultline.model.ProxyKind.MTPROTO -> {
                    val secret = decodeMtProxySecret(rec.secretBytes)
                    ProxyConfig(
                        kind = rec.kind,
                        host = rec.host,
                        port = rec.port,
                        mtProxySecret = secret,
                    )
                }
                vaultline.model.ProxyKind.SOCKS5, vaultline.model.ProxyKind.HTTP -> {
                    ProxyConfig(
                        kind = rec.kind,
                        host = rec.host,
                        port = rec.port,
                        username = rec.username,
                        password = rec.secretBytes?.let { String(it, Charsets.UTF_8) },
                    )
                }
            }
        }
        val changed = next?.host != activeProxyConfig?.host ||
            next?.port != activeProxyConfig?.port ||
            next?.kind != activeProxyConfig?.kind ||
            next?.username != activeProxyConfig?.username ||
            next?.password != activeProxyConfig?.password ||
            !(next?.mtProxySecret?.contentEquals(activeProxyConfig?.mtProxySecret) ?: (activeProxyConfig?.mtProxySecret == null))
        activeProxyConfig = next
        if (resetConnections && changed) {
            clientPool.resetConnections()
            logger.log("INFO", "Proxy", "Active proxy updated (${next?.kind ?: "DIRECT"}) — reconnecting")
        }
    }

    private fun decodeMtProxySecret(bytes: ByteArray?): ByteArray? {
        if (bytes == null || bytes.isEmpty()) return null
        if (bytes.size == 16 || bytes.size == 17) return bytes
        val text = String(bytes, Charsets.UTF_8).trim()
        if ((text.length == 32 || text.length == 34) && text.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
            return ByteArray(text.length / 2) { i -> text.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
        }
        return bytes
    }

    override suspend fun probeProxy(proxy: ProxyItem): ProxyProbeResult {
        val record = database.getProxyRecord(proxy.id)
        val config = record?.let { rec ->
            when (rec.kind) {
                vaultline.model.ProxyKind.MTPROTO -> ProxyConfig(
                    kind = rec.kind,
                    host = rec.host,
                    port = rec.port,
                    mtProxySecret = decodeMtProxySecret(rec.secretBytes),
                )
                vaultline.model.ProxyKind.SOCKS5, vaultline.model.ProxyKind.HTTP -> ProxyConfig(
                    kind = rec.kind,
                    host = rec.host,
                    port = rec.port,
                    username = rec.username,
                    password = rec.secretBytes?.let { String(it, Charsets.UTF_8) },
                )
            }
        }
        val result = ProxyProbe.probe(proxy, proxyConfig = config)
        database.upsertProxy(proxy.copy(lastLatencyMs = result.latencyMs))
        return result
    }

    override suspend fun rotateToNextProxy(): ProxyItem? {
        val saved = database.listProxies()
        val next = ProxyFailoverPolicy.selectNext(saved) ?: return null
        val activated = next.copy(isActive = true)
        database.upsertProxy(activated)
        refreshActiveProxy(resetConnections = true)
        logger.log("INFO", "ProxyFailover", "Rotated active proxy to ${activated.label} (${activated.kind})")
        return activated
    }

    override suspend fun drainPendingDeletes(): Int {
        val userId = _authState.value.userId ?: return 0
        val homeDc = _authState.value.homeDc ?: 2
        val deleted = telegramOps.executePendingDeletes(userId, homeDc, _settings.value.purgeGraceHours)
        if (deleted > 0) {
            runCatching { database.recomputeFolderSizes() }
            _events.tryEmit(DriveEvent.CatalogChanged(setOf(null)))
        }
        return deleted
    }

    override suspend fun updateSettings(transform: (AppSettingsSnapshot) -> AppSettingsSnapshot) {
        val next = transform(_settings.value)
        database.saveSettings(next)
        _settings.value = next
    }

    override suspend fun cacheStats(): CacheStats {
        val s = _settings.value
        val dbStats = database.getCacheStats(
            if (s.cacheUnlimited) Long.MAX_VALUE else s.cacheMaxMib.toLong() * 1024L * 1024L,
        )
        val mediaBytes = maxOf(dirSizeBytes(mediaCacheDir()), dbStats.categoryBytes[CacheCategory.MEDIA] ?: 0L)
        val thumbBytes = maxOf(dirSizeBytes(thumbsCacheDir()), dbStats.categoryBytes[CacheCategory.THUMBNAIL] ?: 0L)
        val docBytes = maxOf(dirSizeBytes(docsCacheDir()), dbStats.categoryBytes[CacheCategory.DOCS] ?: 0L)
        val spoolBytes = dirSizeBytes(spoolDir)
        val orphanSpoolBytes = spoolDir.listFiles().orEmpty()
            .filter { it.isFile && (it.name.endsWith(".tdpart") || it.name.endsWith(".part") || it.name.endsWith(".tmp")) }
            .sumOf { it.length() } + dirSizeBytes(tmpCacheDir())
        val logBytes = logger.approxBytes()
        val offlineBytes = dbStats.categoryBytes[CacheCategory.OFFLINE] ?: 0L
        val merged = linkedMapOf(
            CacheCategory.MEDIA to mediaBytes,
            CacheCategory.THUMBNAIL to thumbBytes,
            CacheCategory.DOCS to docBytes,
            CacheCategory.PARTIAL to spoolBytes,
            CacheCategory.OFFLINE to offlineBytes,
            CacheCategory.LOG to logBytes,
        )
        val reclaimable = (mediaBytes + thumbBytes + docBytes + orphanSpoolBytes + logBytes - dbStats.pinnedBytes).coerceAtLeast(0L)
        val freeBytes = runCatching { cacheDir.usableSpace }.getOrDefault(0L)
        val totalBytes = runCatching { cacheDir.totalSpace }.getOrDefault(0L)
        return CacheStats(
            categoryBytes = merged,
            databaseBytes = dbStats.databaseBytes,
            quotaBytes = dbStats.quotaBytes,
            totalReclaimableBytes = reclaimable,
            freeStorageBytes = freeBytes,
            totalStorageBytes = totalBytes,
            orphanSpoolBytes = orphanSpoolBytes,
            pinnedBytes = dbStats.pinnedBytes,
            unlimitedQuota = s.cacheUnlimited,
        )
    }

    override suspend fun clearCache(categories: Set<CacheCategory>) {
        clearCache(categories, includePinned = false)
    }

    override suspend fun clearCache(categories: Set<CacheCategory>, includePinned: Boolean) {
        val activeJobs = activeTransferJobs.keys
        if (CacheCategory.PARTIAL in categories) {
            spoolDir.listFiles().orEmpty().forEach { f ->
                val isActive = activeJobs.any { jid -> f.name.contains(jid) }
                if (!isActive && (f.name.endsWith(".tdpart") || f.name.endsWith(".part") || f.name.endsWith(".tmp") || f.isFile)) {
                    runCatching { f.deleteRecursively() }
                }
            }
            tmpCacheDir().listFiles().orEmpty().forEach { runCatching { it.deleteRecursively() } }
        }
        if (CacheCategory.MEDIA in categories) {
            cachedReaders.clear()
            val dbPaths = database.clearCacheEntries(setOf(CacheCategory.MEDIA), includePinned)
            dbPaths.forEach { runCatching { File(it).delete() } }
            if (includePinned) {
                mediaCacheDir().listFiles().orEmpty().forEach { runCatching { it.deleteRecursively() } }
            } else {
                // Keep any file still marked pinned in DB; delete untracked/unpinned files.
                val pinnedSet = runCatching { database.listOfflinePins(limit = 10_000).map { it.id.replace("-", "") }.toSet() }.getOrDefault(emptySet())
                mediaCacheDir().listFiles().orEmpty().forEach { f ->
                    val prefix = f.name.substringBefore('.')
                    if (prefix !in pinnedSet) runCatching { f.deleteRecursively() }
                }
            }
        }
        if (CacheCategory.THUMBNAIL in categories) {
            val dbPaths = database.clearCacheEntries(setOf(CacheCategory.THUMBNAIL), includePinned)
            dbPaths.forEach { runCatching { File(it).delete() } }
            thumbsCacheDir().listFiles().orEmpty().forEach { runCatching { it.deleteRecursively() } }
        }
        if (CacheCategory.DOCS in categories) {
            val dbPaths = database.clearCacheEntries(setOf(CacheCategory.DOCS), includePinned)
            dbPaths.forEach { runCatching { File(it).delete() } }
            if (includePinned) {
                docsCacheDir().listFiles().orEmpty().forEach { runCatching { it.deleteRecursively() } }
            } else {
                val pinnedSet = runCatching { database.listOfflinePins(limit = 10_000).map { it.id.replace("-", "") }.toSet() }.getOrDefault(emptySet())
                docsCacheDir().listFiles().orEmpty().forEach { f ->
                    val prefix = f.name.substringBefore('.')
                    if (prefix !in pinnedSet) runCatching { f.deleteRecursively() }
                }
            }
        }
        if (CacheCategory.LOG in categories) {
            logger.clear()
        }
        if (CacheCategory.OFFLINE in categories && includePinned) {
            val dbPaths = database.clearCacheEntries(setOf(CacheCategory.OFFLINE), includePinned = true)
            dbPaths.forEach { runCatching { File(it).delete() } }
        }
    }

    override suspend fun evictCacheIfNeeded() {
        val s = _settings.value
        val nowMs = System.currentTimeMillis()
        // 1. Clean stale temporary files older than 30 minutes so interrupted downloads never leak space.
        val staleThresholdMs = 30L * 60L * 1000L
        tmpCacheDir().listFiles().orEmpty().forEach { f ->
            if (f.isFile && nowMs - f.lastModified() > staleThresholdMs) {
                runCatching { f.delete() }
            }
        }
        // 2. Prune DB rows whose underlying disk file is already gone.
        val trackedPaths = runCatching { database.listCachePaths() }.getOrDefault(emptySet())
        val missingPaths = trackedPaths.filter { path ->
            val f = File(path)
            !f.exists() || f.length() == 0L
        }
        if (missingPaths.isNotEmpty()) {
            database.clearCacheEntriesByPaths(missingPaths, includePinned = true)
        }
        // 3. Register untracked thumbnail/media/doc files as unpinned? No, prune unpinned orphans when over category cap.
        val maxTotal = if (s.cacheUnlimited) 0L else s.cacheMaxMib.toLong() * 1024L * 1024L
        val catLimits = mapOf(
            CacheCategory.MEDIA to s.cacheMediaMaxMib.toLong() * 1024L * 1024L,
            CacheCategory.THUMBNAIL to s.cacheThumbMaxMib.toLong() * 1024L * 1024L,
            CacheCategory.DOCS to s.cacheDocMaxMib.toLong() * 1024L * 1024L,
        )
        val evicted = database.evictCacheLru(
            maxTotalBytes = maxTotal,
            categoryMaxBytes = catLimits,
            keepThumbnailsWhenFull = s.keepThumbnailsWhenFull,
        )
        evicted.forEach { path -> runCatching { File(path).delete() } }

        // 4. Trim oldest untracked/orphan files in each cache directory if still exceeding its cap.
        val pinnedSet = runCatching {
            database.listOfflinePins(limit = 10_000).map { it.id.replace("-", "") }.toSet()
        }.getOrDefault(emptySet())
        val trackedAfter = trackedPaths - missingPaths.toSet() - evicted.toSet()
        trimOrphanDir(mediaCacheDir(), catLimits[CacheCategory.MEDIA] ?: 0L, trackedAfter, pinnedSet)
        trimOrphanDir(thumbsCacheDir(), catLimits[CacheCategory.THUMBNAIL] ?: 0L, trackedAfter, pinnedSet)
        trimOrphanDir(docsCacheDir(), catLimits[CacheCategory.DOCS] ?: 0L, trackedAfter, pinnedSet)
    }

    private fun trimOrphanDir(dir: File, limitBytes: Long, trackedPaths: Set<String>, pinnedPrefixes: Set<String>) {
        if (limitBytes <= 0L || !dir.exists()) return
        val files = dir.listFiles().orEmpty().filter { it.isFile }
        var total = files.sumOf { it.length() }
        if (total <= limitBytes) return
        val orphans = files
            .filter { it.absolutePath !in trackedPaths && it.name.substringBefore('.') !in pinnedPrefixes }
            .sortedBy { it.lastModified() }
        for (f in orphans) {
            if (total <= limitBytes) break
            val len = f.length()
            if (runCatching { f.delete() }.getOrDefault(false)) {
                total -= len
            }
        }
    }

    suspend fun pauseAllActiveTransfersForSwitch() {
        activeTransferJobs.values.forEach { it.cancel() }
        activeTransferJobs.clear()
        database.pauseInFlightJobsForSwitch()
    }

    suspend fun prepareForAccountSwitch(clearCache: Boolean, clearPins: Boolean) {
        revokeAllStreamUrls()
        pauseAllActiveTransfersForSwitch()
        if (clearCache) {
            val targets = if (clearPins) {
                setOf(CacheCategory.MEDIA, CacheCategory.THUMBNAIL, CacheCategory.DOCS, CacheCategory.PARTIAL, CacheCategory.OFFLINE)
            } else {
                setOf(CacheCategory.MEDIA, CacheCategory.THUMBNAIL, CacheCategory.DOCS, CacheCategory.PARTIAL)
            }
            clearCache(targets, includePinned = clearPins)
        }
        database.walCheckpoint()
    }

    private fun dirSizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        var sum = 0L
        dir.walkTopDown().forEach { f ->
            if (f.isFile) sum += f.length()
        }
        return sum
    }

    override suspend fun backupRules(): List<BackupRule> = database.listBackupRules()
    override suspend fun upsertBackupRule(rule: BackupRule) {
        database.upsertBackupRule(rule)
    }

    override suspend fun deleteBackupRule(ruleId: String) {
        database.deleteBackupRule(ruleId)
    }

    override suspend fun selfCheck(): List<SelfCheckItem> {
        val list = database.runInvariantChecks().toMutableList()
        val freeMb = dataDir.usableSpace / (1024L * 1024L)
        list.add(
            SelfCheckItem(
                key = "disk_space",
                status = when {
                    freeMb < 256L -> SelfCheckStatus.FAIL
                    freeMb < 1024L -> SelfCheckStatus.WARN
                    else -> SelfCheckStatus.OK
                },
                summary = "${freeMb} MiB free internal storage",
            ),
        )
        if (_settings.value.sntpEnabled) {
            val skewMs = SntpClock.queryOffsetMs()
            list.add(
                SelfCheckItem(
                    key = "clock_skew",
                    status = when {
                        skewMs == null -> SelfCheckStatus.WARN
                        kotlin.math.abs(skewMs) > 30_000L -> SelfCheckStatus.WARN
                        else -> SelfCheckStatus.OK
                    },
                    summary = skewMs?.let { "Clock offset ${it / 1000L}s" } ?: "SNTP unreachable (offline)",
                ),
            )
        }
        list.add(
            SelfCheckItem(
                key = "tl_layer",
                status = SelfCheckStatus.OK,
                summary = "MTProto 2.0 native · TL Layer $TL_LAYER",
            ),
        )
        list.add(
            SelfCheckItem(
                key = "tg_environment",
                status = if (testDcEnabled) SelfCheckStatus.WARN else SelfCheckStatus.OK,
                summary = if (testDcEnabled) {
                    "TEST DC enabled (149.154.167.40:443) — test phone numbers only"
                } else {
                    "Production DC1–DC5 (port 443)"
                },
            ),
        )
        return list
    }

    override suspend fun downloadTasks(): List<DownloadTaskItem> =
        database.listDownloadTasks()

    override suspend fun enqueueHttpDownload(
        url: String,
        connections: Int,
        allowLan: Boolean,
        expectedChecksum: String?,
        checksumAlg: String?,
        autoUpload: Boolean,
        deleteLocalAfterUpload: Boolean,
        directPipe: Boolean,
        encryptTde1KeyId: String?,
        folderTemplate: String,
        sortByMime: Boolean,
    ): DownloadTaskItem {
        val safeTemplate = if (AutoFolderTemplate.validate(folderTemplate)) folderTemplate.trim() else "Downloads/HTTP"
        val now = System.currentTimeMillis()
        val taskId = Uuids.randomString()
        val rawName = url.substringBefore('?').substringBefore('#').substringAfterLast('/').ifBlank { "download_$taskId.bin" }
        val safeName = PathSanitizer.sanitizeFileName(rawName, "download_$taskId.bin")
        val dlDir = File(spoolDir, "http_downloads").apply { mkdirs() }
        val targetFile = File(dlDir, "${taskId.take(8)}_$safeName")
        val task = DownloadTaskItem(
            id = taskId,
            kind = DownloadTaskKind.HTTP,
            sourceUri = url.trim(),
            targetFileName = safeName,
            localPath = targetFile.absolutePath,
            connections = connections.coerceIn(1, 16),
            expectedChecksum = expectedChecksum?.trim()?.takeIf { it.isNotEmpty() },
            checksumAlg = checksumAlg?.trim()?.takeIf { it.isNotEmpty() },
            autoUpload = autoUpload,
            deleteLocalAfterUpload = deleteLocalAfterUpload,
            encryptTde1KeyId = encryptTde1KeyId,
            directPipeToTelegram = directPipe,
            allowLan = allowLan,
            folderTemplate = safeTemplate,
            sortByMime = sortByMime,
            state = DownloadTaskState.QUEUED,
            createdAtMs = now,
            updatedAtMs = now,
        )
        database.upsertDownloadTask(task)
        _events.tryEmit(DriveEvent.DownloadsChanged)
        pausedDownloadIds.remove(taskId)
        val launched = scope.launch {
            runHttpDownloadTask(task)
        }
        activeDownloadJobs[taskId] = launched
        return task
    }

    private fun buildJavaProxy(): Proxy? {
        val cfg = activeProxyConfig ?: return null
        return when (cfg.kind) {
            vaultline.model.ProxyKind.HTTP -> Proxy(Proxy.Type.HTTP, InetSocketAddress(cfg.host, cfg.port))
            vaultline.model.ProxyKind.SOCKS5 -> Proxy(Proxy.Type.SOCKS, InetSocketAddress(cfg.host, cfg.port))
            vaultline.model.ProxyKind.MTPROTO -> null
        }
    }

    private suspend fun ensureFolderPath(
        template: String,
        itemName: String,
        mimeType: String?,
        sortByMime: Boolean,
        baseParentId: String? = null,
    ): String? {
        val cal = Calendar.getInstance()
        val segments = AutoFolderTemplate.expand(
            template = template,
            deviceName = "android",
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH),
            itemName = itemName,
            mimeType = mimeType,
            sortByMime = sortByMime,
        )
        var parentId: String? = baseParentId
        for (seg in segments) {
            val existing = database.listFiles(parentId, limit = 200).items.firstOrNull { it.isFolder && it.name.equals(seg, ignoreCase = true) }
            parentId = existing?.id ?: database.insertFolder(parentId, seg).id
        }
        return parentId
    }

    override suspend fun resolveBackupFolder(
        template: String,
        itemName: String,
        mimeType: String?,
        sortByMime: Boolean,
        baseParentId: String?,
    ): String? = ensureFolderPath(template, itemName, mimeType, sortByMime, baseParentId)

    override suspend fun hasFileMatching(parentId: String?, name: String, sizeBytes: Long): Boolean {
        val existingInFolder = database.listFiles(parentId, limit = 500).items.any { item ->
            !item.isFolder && item.name.equals(name, ignoreCase = true) && item.sizeBytes == sizeBytes
        }
        if (existingInFolder) return true
        return database.listTransferJobs().any { job ->
            job.kind == TransferKind.UPLOAD &&
                job.parentId == parentId &&
                job.name.equals(name, ignoreCase = true) &&
                job.sizeBytes == sizeBytes &&
                job.state != JobState.CANCELLED &&
                job.state != JobState.FAILED
        }
    }

    private suspend fun runHttpDownloadTask(initial: DownloadTaskItem) {
        var current = initial.copy(state = DownloadTaskState.PROBING, errorMessage = null, updatedAtMs = System.currentTimeMillis())
        database.upsertDownloadTask(current)
        _events.tryEmit(DriveEvent.DownloadsChanged)
        var lastEmitMs = System.currentTimeMillis()
        fun emitThrottled(force: Boolean = false) {
            val now = System.currentTimeMillis()
            if (force || now - lastEmitMs >= 300L) {
                lastEmitMs = now
                _events.tryEmit(DriveEvent.DownloadsChanged)
            }
        }
        try {
            val proxy = buildJavaProxy()
            val targetFile = File(initial.localPath)
            val existingSegments = database.loadDownloadSegments(initial.id)
            if (initial.directPipeToTelegram) {
                requireAuthenticatedSession()
                val pipeDir = File(spoolDir, "pipe_${initial.id.take(8)}").apply { mkdirs() }
                val pipeFile = File(pipeDir, initial.targetFileName)
                var totalRead = 0L
                pipeFile.outputStream().use { out ->
                    totalRead = httpDownloader.streamDirectToSink(
                        rawUrl = initial.sourceUri,
                        allowLan = initial.allowLan,
                        proxy = proxy,
                        speedLimitBps = initial.speedLimitBps,
                    ) { _, bytes, readSoFar ->
                        if (pausedDownloadIds.contains(initial.id)) throw kotlinx.coroutines.CancellationException("Paused")
                        out.write(bytes)
                        current = current.copy(
                            state = DownloadTaskState.DOWNLOADING,
                            doneBytes = readSoFar,
                            updatedAtMs = System.currentTimeMillis(),
                        )
                        database.upsertDownloadTask(current)
                        emitThrottled()
                    }
                }
                val parentId = ensureFolderPath(initial.folderTemplate, initial.targetFileName, null, initial.sortByMime)
                current = current.copy(state = DownloadTaskState.UPLOADING, doneBytes = totalRead, totalBytes = totalRead, localPath = pipeFile.absolutePath, updatedAtMs = System.currentTimeMillis())
                database.upsertDownloadTask(current)
                emitThrottled(force = true)
                enqueueUpload(pipeFile.absolutePath, initial.targetFileName, totalRead, parentId)
                current = current.copy(state = DownloadTaskState.COMPLETED, updatedAtMs = System.currentTimeMillis())
                database.upsertDownloadTask(current)
                emitThrottled(force = true)
                return
            }

            current = current.copy(state = DownloadTaskState.DOWNLOADING, updatedAtMs = System.currentTimeMillis())
            database.upsertDownloadTask(current)
            emitThrottled(force = true)
            val result = httpDownloader.download(
                request = HttpDownloadRequest(
                    taskId = initial.id,
                    url = initial.sourceUri,
                    targetFile = targetFile,
                    connections = initial.connections,
                    allowLan = initial.allowLan,
                    expectedChecksum = initial.expectedChecksum,
                    checksumAlg = initial.checksumAlg,
                    speedLimitBps = initial.speedLimitBps,
                    existingEtag = initial.etag,
                    existingLastModified = initial.lastModified,
                    existingSegments = existingSegments,
                    proxy = proxy,
                ),
                onProgress = { done, total, segments ->
                    database.replaceDownloadSegments(initial.id, segments)
                    current = current.copy(
                        doneBytes = done,
                        totalBytes = total,
                        updatedAtMs = System.currentTimeMillis(),
                    )
                    database.upsertDownloadTask(current)
                    emitThrottled()
                },
                isPaused = { pausedDownloadIds.contains(initial.id) },
            )
            val finalName = PathSanitizer.sanitizeFileName(result.fileName, initial.targetFileName)
            var uploadFile = targetFile
            var uploadName = finalName
            val keyId = initial.encryptTde1KeyId
            if (!keyId.isNullOrBlank()) {
                val keyBytes = database.loadDriveEncryptionKeyBytes(keyId, sealer)
                if (keyBytes != null) {
                    current = current.copy(state = DownloadTaskState.ENCRYPTING, updatedAtMs = System.currentTimeMillis())
                    database.upsertDownloadTask(current)
                    emitThrottled(force = true)
                    val encFile = File(targetFile.parentFile, "${targetFile.name}.tde1")
                    targetFile.inputStream().use { inp ->
                        encFile.outputStream().use { out ->
                            Tde1Cipher.encryptStream(inp, out, keyBytes)
                        }
                    }
                    keyBytes.fill(0)
                    uploadFile = encFile
                    uploadName = "$finalName.tde1"
                }
            }

            if (initial.autoUpload && _authState.value.userId != null) {
                current = current.copy(
                    state = DownloadTaskState.UPLOADING,
                    targetFileName = finalName,
                    totalBytes = result.totalBytes,
                    doneBytes = result.totalBytes,
                    etag = result.etag,
                    lastModified = result.lastModified,
                    updatedAtMs = System.currentTimeMillis(),
                )
                database.upsertDownloadTask(current)
                emitThrottled(force = true)
                val parentId = ensureFolderPath(initial.folderTemplate, finalName, null, initial.sortByMime)
                val job = enqueueUpload(uploadFile.absolutePath, uploadName, uploadFile.length(), parentId)
                // Only delete local file if explicitly requested after job is verified complete (handled by caller/UI or watcher).
                logger.log("INFO", "Downloader", "Auto-upload enqueued job=${job.id} deleteLocal=${initial.deleteLocalAfterUpload}")
            }

            current = current.copy(
                state = DownloadTaskState.COMPLETED,
                targetFileName = finalName,
                totalBytes = result.totalBytes,
                doneBytes = result.totalBytes,
                etag = result.etag,
                lastModified = result.lastModified,
                errorMessage = null,
                updatedAtMs = System.currentTimeMillis(),
            )
            database.upsertDownloadTask(current)
            emitThrottled(force = true)
        } catch (ce: kotlinx.coroutines.CancellationException) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                if (pausedDownloadIds.contains(initial.id)) {
                    database.upsertDownloadTask(current.copy(state = DownloadTaskState.PAUSED, updatedAtMs = System.currentTimeMillis()))
                } else {
                    database.upsertDownloadTask(current.copy(state = DownloadTaskState.CANCELLED, updatedAtMs = System.currentTimeMillis()))
                }
                emitThrottled(force = true)
            }
            throw ce
        } catch (t: Throwable) {
            val msg = Redactor.redact(t.message ?: t::class.java.simpleName)
            logger.log("WARN", "Downloader", "HTTP download failed id=${initial.id}: $msg")
            database.upsertDownloadTask(current.copy(state = DownloadTaskState.FAILED, errorMessage = msg, updatedAtMs = System.currentTimeMillis()))
            emitThrottled(force = true)
        } finally {
            activeDownloadJobs.remove(initial.id)
        }
    }

    override suspend fun pauseDownloadTask(taskId: String) {
        pausedDownloadIds.add(taskId)
        activeDownloadJobs.remove(taskId)?.cancel()
        val existing = database.listDownloadTasks().firstOrNull { it.id == taskId } ?: return
        database.upsertDownloadTask(existing.copy(state = DownloadTaskState.PAUSED, updatedAtMs = System.currentTimeMillis()))
        _events.tryEmit(DriveEvent.DownloadsChanged)
    }

    override suspend fun resumeDownloadTask(taskId: String): Boolean {
        val existing = database.listDownloadTasks().firstOrNull { it.id == taskId } ?: return false
        if (existing.state == DownloadTaskState.COMPLETED || existing.state == DownloadTaskState.CANCELLED) return false
        if (activeDownloadJobs[taskId]?.isActive == true) return true
        pausedDownloadIds.remove(taskId)
        val queued = existing.copy(state = DownloadTaskState.QUEUED, errorMessage = null, updatedAtMs = System.currentTimeMillis())
        database.upsertDownloadTask(queued)
        _events.tryEmit(DriveEvent.DownloadsChanged)
        val launched = scope.launch {
            runHttpDownloadTask(queued)
        }
        activeDownloadJobs[taskId] = launched
        return true
    }

    override suspend fun cancelDownloadTask(taskId: String) {
        pausedDownloadIds.remove(taskId)
        activeDownloadJobs.remove(taskId)?.cancel()
        val existing = database.listDownloadTasks().firstOrNull { it.id == taskId } ?: return
        database.upsertDownloadTask(existing.copy(state = DownloadTaskState.CANCELLED, updatedAtMs = System.currentTimeMillis()))
        _events.tryEmit(DriveEvent.DownloadsChanged)
    }

    override suspend fun torrents(): List<TorrentItem> = database.listTorrents()

    override suspend fun enqueueMagnet(
        magnetUri: String,
        sequential: Boolean,
        autoStopSeeding: Boolean,
        autoUpload: Boolean,
        deleteLocalAfterUpload: Boolean,
        encryptTde1KeyId: String?,
        folderTemplate: String,
        sortByMime: Boolean,
    ): TorrentItem {
        val parsed = MagnetParser.parse(magnetUri)
        val safeTemplate = if (AutoFolderTemplate.validate(folderTemplate)) folderTemplate.trim() else "Downloads/Torrents/{name}"
        val now = System.currentTimeMillis()
        val id = Uuids.randomString()
        val saveDir = File(spoolDir, "torrents/${parsed.infoHashHex.take(12)}").apply { mkdirs() }
        val item = TorrentItem(
            id = id,
            infoHashHex = parsed.infoHashHex,
            name = parsed.displayName ?: "magnet_${parsed.infoHashHex.take(8)}",
            magnetOrSource = magnetUri.trim(),
            sequential = sequential,
            autoStopSeeding = autoStopSeeding,
            state = DownloadTaskState.QUEUED,
            autoUpload = autoUpload,
            deleteLocalAfterUpload = deleteLocalAfterUpload,
            encryptTde1KeyId = encryptTde1KeyId,
            folderTemplate = safeTemplate,
            sortByMime = sortByMime,
            saveDir = saveDir.absolutePath,
            errorMessage = null,
            createdAtMs = now,
            updatedAtMs = now,
        )
        database.upsertTorrent(item)
        _events.tryEmit(DriveEvent.DownloadsChanged)
        pausedTorrentIds.remove(id)
        cancelledTorrentIds.remove(id)
        val job = scope.launch {
            runMagnetDownload(item, parsed)
        }
        activeTorrentJobs[id] = job
        return item
    }

    override suspend fun enqueueTorrentBytes(
        bytes: ByteArray,
        sequential: Boolean,
        autoStopSeeding: Boolean,
        autoUpload: Boolean,
        deleteLocalAfterUpload: Boolean,
        encryptTde1KeyId: String?,
        folderTemplate: String,
        sortByMime: Boolean,
    ): TorrentItem {
        val parsed = TorrentMetadataParser.parseTorrentBytes(bytes)
        val safeTemplate = if (AutoFolderTemplate.validate(folderTemplate)) folderTemplate.trim() else "Downloads/Torrents/{name}"
        val now = System.currentTimeMillis()
        val id = Uuids.randomString()
        val saveDir = File(spoolDir, "torrents/${parsed.infoHashHex.take(12)}").apply { mkdirs() }
        val files = parsed.files.map { f ->
            TorrentFileItem(
                torrentId = id,
                fileIndex = f.index,
                relativePath = f.relativePath,
                sizeBytes = f.sizeBytes,
                offsetInTorrent = f.offsetInTorrent,
                priority = TorrentFilePriority.NORMAL,
            )
        }
        val item = TorrentItem(
            id = id,
            infoHashHex = parsed.infoHashHex,
            name = parsed.name,
            magnetOrSource = "torrent:${parsed.infoHashHex}",
            isPrivate = parsed.isPrivate,
            sequential = sequential,
            autoStopSeeding = autoStopSeeding,
            pieceLength = parsed.pieceLength,
            totalPieces = parsed.pieceHashes.size,
            totalBytes = parsed.totalBytes,
            state = DownloadTaskState.QUEUED,
            autoUpload = autoUpload,
            deleteLocalAfterUpload = deleteLocalAfterUpload,
            encryptTde1KeyId = encryptTde1KeyId,
            folderTemplate = safeTemplate,
            sortByMime = sortByMime,
            saveDir = saveDir.absolutePath,
            createdAtMs = now,
            updatedAtMs = now,
            files = files,
        )
        database.upsertTorrent(item, metainfoBlob = bytes, pieceBitmask = ByteArray((parsed.pieceHashes.size + 7) / 8))
        _events.tryEmit(DriveEvent.DownloadsChanged)
        pausedTorrentIds.remove(id)
        val job = scope.launch {
            runTorrentDownload(item, parsed)
        }
        activeTorrentJobs[id] = job
        return item
    }

    private fun registerTorrentSocket(torrentId: String, closeable: Closeable) {
        val set = activeTorrentSockets.computeIfAbsent(torrentId) { ConcurrentHashMap.newKeySet() }
        set.add(closeable)
        if (pausedTorrentIds.contains(torrentId) || cancelledTorrentIds.contains(torrentId)) {
            runCatching { closeable.close() }
        }
    }

    private fun closeAllTorrentSockets(torrentId: String) {
        activeTorrentSockets.remove(torrentId)?.forEach { runCatching { it.close() } }
    }

    private suspend fun discoverSwarmPeers(
        torrentId: String,
        infoHash: ByteArray,
        trackers: List<String>,
        isPrivate: Boolean,
        myPeerId: ByteArray,
        downloaded: Long,
        left: Long,
        maxPeers: Int,
        onProgressPeers: suspend (Int, String?) -> Unit,
    ): Pair<Set<vaultline.downloader.bt.PeerEndpoint>, String?> = coroutineScope {
        val discovered = ConcurrentHashMap.newKeySet<vaultline.downloader.bt.PeerEndpoint>()
        val lastError = AtomicReference<String?>(null)
        val mergedTrackers = LinkedHashSet<String>().apply {
            addAll(trackers)
            if (!isPrivate) addAll(TrackerClient.DEFAULT_PUBLIC_TRACKERS)
        }.toList()
        val trackerLimit = Semaphore(6)
        val isStopped = { pausedTorrentIds.contains(torrentId) || cancelledTorrentIds.contains(torrentId) }

        val trackerJobs = mergedTrackers.map { tr ->
            async(Dispatchers.IO) {
                trackerLimit.withPermit {
                    if (isStopped() || discovered.size >= maxPeers) return@withPermit
                    val res = runCatching {
                        trackerClient.announce(
                            trackerUrl = tr,
                            infoHash = infoHash,
                            peerId = myPeerId,
                            downloaded = downloaded,
                            left = left,
                            uploaded = 0L,
                        )
                    }.onFailure { err ->
                        lastError.compareAndSet(null, Redactor.redact(err.message ?: err::class.java.simpleName))
                    }.getOrNull()
                    if (res != null && res.peers.isNotEmpty()) {
                        var added = false
                        for (p in res.peers) {
                            if (discovered.size < maxPeers && discovered.add(p)) added = true
                        }
                        if (added) onProgressPeers(discovered.size, null)
                    }
                }
            }
        }

        val dhtJob = if (!isPrivate) {
            async(Dispatchers.IO) {
                if (isStopped()) return@async
                runCatching {
                    MainlineDhtClient.findPeers(
                        infoHash = infoHash,
                        maxPeers = maxPeers,
                        maxRounds = 4,
                        timeoutMs = 14_000L,
                        onSocketCreated = { sock -> registerTorrentSocket(torrentId, sock) },
                        onPeersFound = { found ->
                            var added = false
                            for (p in found) {
                                if (discovered.size < maxPeers && discovered.add(p)) added = true
                            }
                            if (added) {
                                scope.launch { onProgressPeers(discovered.size, null) }
                            }
                        },
                        isStopped = { isStopped() || discovered.size >= maxPeers },
                    )
                }.onFailure { err ->
                    lastError.compareAndSet(null, "DHT: " + Redactor.redact(err.message ?: err::class.java.simpleName))
                }
            }
        } else {
            null
        }

        trackerJobs.awaitAll()
        if (discovered.isEmpty()) {
            dhtJob?.await()
        } else {
            dhtJob?.cancel()
        }
        LinkedHashSet(discovered) to lastError.get()
    }

    private suspend fun runMagnetDownload(initial: TorrentItem, magnet: vaultline.downloader.bt.MagnetLink) {
        var current = initial.copy(state = DownloadTaskState.PROBING, errorMessage = null, updatedAtMs = System.currentTimeMillis())
        val stateMutex = Mutex()
        database.upsertTorrent(current)
        _events.tryEmit(DriveEvent.DownloadsChanged)
        try {
            val myPeerId = PeerWireProtocol.generatePeerId()
            val (discoveredPeers, lastTrackerError) = discoverSwarmPeers(
                torrentId = initial.id,
                infoHash = magnet.infoHash,
                trackers = magnet.trackers,
                isPrivate = false,
                myPeerId = myPeerId,
                downloaded = 0L,
                left = 1_000_000L, // Non-zero so public trackers return seeders, not only leechers
                maxPeers = initial.maxPeers.coerceAtLeast(48),
                onProgressPeers = { count, _ ->
                    stateMutex.withLock {
                        current = current.copy(peerCount = count, updatedAtMs = System.currentTimeMillis())
                        database.upsertTorrent(current)
                        _events.tryEmit(DriveEvent.DownloadsChanged)
                    }
                },
            )

            if (cancelledTorrentIds.contains(initial.id)) {
                database.upsertTorrent(current.copy(state = DownloadTaskState.CANCELLED, errorMessage = null, updatedAtMs = System.currentTimeMillis()))
                _events.tryEmit(DriveEvent.DownloadsChanged)
                return
            }
            if (pausedTorrentIds.contains(initial.id)) {
                database.upsertTorrent(current.copy(state = DownloadTaskState.PAUSED, errorMessage = null, updatedAtMs = System.currentTimeMillis()))
                _events.tryEmit(DriveEvent.DownloadsChanged)
                return
            }
            if (discoveredPeers.isEmpty()) {
                val msg = lastTrackerError?.let { "Tidak ada peer dari tracker/DHT ($it)." } ?: "Tidak ada peer aktif dari tracker maupun DHT."
                database.upsertTorrent(current.copy(state = DownloadTaskState.FAILED, errorMessage = msg, updatedAtMs = System.currentTimeMillis()))
                _events.tryEmit(DriveEvent.DownloadsChanged)
                return
            }
            current = current.copy(peerCount = discoveredPeers.size, updatedAtMs = System.currentTimeMillis())
            database.upsertTorrent(current)
            _events.tryEmit(DriveEvent.DownloadsChanged)

            val rawInfoRef = AtomicReference<ByteArray?>(null)
            val lastMetaError = AtomicReference<String?>(null)
            val metaSem = Semaphore(6)
            coroutineScope {
                val metaJobs = discoveredPeers.take(36).map { peer ->
                    async(Dispatchers.IO) {
                        metaSem.withPermit {
                            if (rawInfoRef.get() != null || pausedTorrentIds.contains(initial.id) || cancelledTorrentIds.contains(initial.id)) {
                                return@withPermit
                            }
                            val fetched = runCatching {
                                btDownloader.fetchMetadataFromPeer(
                                    peer = peer,
                                    infoHash = magnet.infoHash,
                                    onSocketCreated = { sock -> registerTorrentSocket(initial.id, sock) },
                                    isPaused = {
                                        rawInfoRef.get() != null ||
                                            pausedTorrentIds.contains(initial.id) ||
                                            cancelledTorrentIds.contains(initial.id)
                                    },
                                )
                            }.onFailure { err ->
                                lastMetaError.compareAndSet(null, Redactor.redact(err.message ?: err::class.java.simpleName))
                            }.getOrNull()
                            if (fetched != null && rawInfoRef.compareAndSet(null, fetched)) {
                                closeAllTorrentSockets(initial.id)
                            }
                        }
                    }
                }
                metaJobs.awaitAll()
            }
            val rawInfo = rawInfoRef.get()
            if (cancelledTorrentIds.contains(initial.id)) {
                database.upsertTorrent(current.copy(state = DownloadTaskState.CANCELLED, errorMessage = null, updatedAtMs = System.currentTimeMillis()))
                _events.tryEmit(DriveEvent.DownloadsChanged)
                return
            }
            if (pausedTorrentIds.contains(initial.id)) {
                database.upsertTorrent(current.copy(state = DownloadTaskState.PAUSED, errorMessage = null, updatedAtMs = System.currentTimeMillis()))
                _events.tryEmit(DriveEvent.DownloadsChanged)
                return
            }
            if (rawInfo == null) {
                val msg = lastMetaError.get()?.let { "Gagal mengambil metadata magnet ($it)." } ?: "Tidak ada peer yang menyediakan metadata magnet (ut_metadata)."
                database.upsertTorrent(current.copy(state = DownloadTaskState.FAILED, errorMessage = msg, updatedAtMs = System.currentTimeMillis()))
                _events.tryEmit(DriveEvent.DownloadsChanged)
                return
            }

            val infoVal = vaultline.downloader.bt.Bencode.decode(rawInfo, enforceTorrentSizeLimit = true, requireSortedKeys = false)
                as? vaultline.downloader.bt.BencodeValue.DictVal
                ?: error("Metadata info dict tidak valid.")
            val allTrackers = LinkedHashSet<String>().apply {
                addAll(magnet.trackers)
                addAll(TrackerClient.DEFAULT_PUBLIC_TRACKERS)
            }.toList()
            val parsed = TorrentMetadataParser.parseFromInfoDict(infoVal, rawInfo, allTrackers)
            val metainfoDict = linkedMapOf<String, vaultline.downloader.bt.BencodeValue>("info" to infoVal)
            if (allTrackers.isNotEmpty()) {
                metainfoDict["announce"] = vaultline.downloader.bt.BencodeValue.BytesVal(allTrackers.first().toByteArray(Charsets.UTF_8))
                metainfoDict["announce-list"] = vaultline.downloader.bt.BencodeValue.ListVal(
                    allTrackers.map { tr ->
                        vaultline.downloader.bt.BencodeValue.ListVal(listOf(vaultline.downloader.bt.BencodeValue.BytesVal(tr.toByteArray(Charsets.UTF_8))))
                    },
                )
            }
            val syntheticTorrentBytes = vaultline.downloader.bt.Bencode.encode(vaultline.downloader.bt.BencodeValue.DictVal(metainfoDict))
            val files = parsed.files.map { f ->
                TorrentFileItem(
                    torrentId = initial.id,
                    fileIndex = f.index,
                    relativePath = f.relativePath,
                    sizeBytes = f.sizeBytes,
                    offsetInTorrent = f.offsetInTorrent,
                    priority = TorrentFilePriority.NORMAL,
                )
            }
            val hydrated = current.copy(
                name = parsed.name,
                isPrivate = parsed.isPrivate,
                pieceLength = parsed.pieceLength,
                totalPieces = parsed.pieceHashes.size,
                totalBytes = parsed.totalBytes,
                state = DownloadTaskState.DOWNLOADING,
                errorMessage = null,
                files = files,
                updatedAtMs = System.currentTimeMillis(),
            )
            database.upsertTorrent(hydrated, metainfoBlob = syntheticTorrentBytes, pieceBitmask = ByteArray((parsed.pieceHashes.size + 7) / 8))
            _events.tryEmit(DriveEvent.DownloadsChanged)
            runTorrentDownload(hydrated, parsed, discoveredPeers)
        } catch (ce: kotlinx.coroutines.CancellationException) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                if (cancelledTorrentIds.contains(initial.id)) {
                    database.upsertTorrent(current.copy(state = DownloadTaskState.CANCELLED, errorMessage = null, updatedAtMs = System.currentTimeMillis()))
                } else if (pausedTorrentIds.contains(initial.id)) {
                    database.upsertTorrent(current.copy(state = DownloadTaskState.PAUSED, errorMessage = null, updatedAtMs = System.currentTimeMillis()))
                }
                _events.tryEmit(DriveEvent.DownloadsChanged)
            }
            throw ce
        } catch (t: Throwable) {
            val msg = Redactor.redact(t.message ?: t::class.java.simpleName)
            logger.log("WARN", "Downloader", "Magnet fetch failed id=${initial.id}: $msg")
            database.upsertTorrent(current.copy(state = DownloadTaskState.FAILED, errorMessage = msg, updatedAtMs = System.currentTimeMillis()))
            _events.tryEmit(DriveEvent.DownloadsChanged)
        } finally {
            closeAllTorrentSockets(initial.id)
            activeTorrentJobs.remove(initial.id)
        }
    }

    private suspend fun runTorrentDownload(
        initial: TorrentItem,
        parsed: vaultline.downloader.bt.ParsedTorrent,
        preDiscoveredPeers: Set<vaultline.downloader.bt.PeerEndpoint> = emptySet(),
    ) {
        var current = initial.copy(state = DownloadTaskState.DOWNLOADING, errorMessage = null, updatedAtMs = System.currentTimeMillis())
        val stateMutex = Mutex()
        database.upsertTorrent(current)
        var lastEmitMs = System.currentTimeMillis()
        _events.tryEmit(DriveEvent.DownloadsChanged)
        fun emitThrottled(force: Boolean = false) {
            val now = System.currentTimeMillis()
            if (force || now - lastEmitMs >= 300L) {
                lastEmitMs = now
                _events.tryEmit(DriveEvent.DownloadsChanged)
            }
        }
        try {
            val myPeerId = PeerWireProtocol.generatePeerId()
            val discoveredPeers = LinkedHashSet<vaultline.downloader.bt.PeerEndpoint>(preDiscoveredPeers)
            var lastTrackerError: String? = null
            if (discoveredPeers.isEmpty()) {
                val (found, err) = discoverSwarmPeers(
                    torrentId = initial.id,
                    infoHash = parsed.infoHash,
                    trackers = parsed.trackers,
                    isPrivate = parsed.isPrivate,
                    myPeerId = myPeerId,
                    downloaded = current.doneBytes,
                    left = (parsed.totalBytes - current.doneBytes).coerceAtLeast(1L),
                    maxPeers = initial.maxPeers.coerceAtLeast(48),
                    onProgressPeers = { count, _ ->
                        stateMutex.withLock {
                            current = current.copy(peerCount = count, updatedAtMs = System.currentTimeMillis())
                            database.upsertTorrent(current)
                            emitThrottled()
                        }
                    },
                )
                discoveredPeers.addAll(found)
                lastTrackerError = err
            }
            if (cancelledTorrentIds.contains(initial.id)) {
                database.upsertTorrent(current.copy(state = DownloadTaskState.CANCELLED, errorMessage = null, updatedAtMs = System.currentTimeMillis()))
                emitThrottled(force = true)
                return
            }
            if (pausedTorrentIds.contains(initial.id)) {
                database.upsertTorrent(current.copy(state = DownloadTaskState.PAUSED, errorMessage = null, updatedAtMs = System.currentTimeMillis()))
                emitThrottled(force = true)
                return
            }
            if (discoveredPeers.isEmpty()) {
                val msg = lastTrackerError?.let { "Tidak ada peer aktif dari tracker/DHT ($it)." } ?: "Tidak ada peer aktif dari tracker maupun DHT."
                database.upsertTorrent(current.copy(state = DownloadTaskState.FAILED, errorMessage = msg, updatedAtMs = System.currentTimeMillis()))
                emitThrottled(force = true)
                return
            }

            val maskSize = (parsed.pieceHashes.size + 7) / 8
            val loadedMask = database.loadTorrentBitmask(initial.id)
            val sharedMask = if (loadedMask.size == maskSize) loadedMask.copyOf() else ByteArray(maskSize)
            val prioCache = torrentPriorityCache.computeIfAbsent(initial.id) { ConcurrentHashMap() }
            val dbPriorities = database.listTorrents().firstOrNull { it.id == initial.id }?.files?.associate { it.fileIndex to it.priority } ?: emptyMap()
            dbPriorities.forEach { (idx, prio) -> prioCache[idx] = prio }

            val saveDir = File(initial.saveDir).apply { mkdirs() }
            val lastPeerError = AtomicReference<String?>(null)
            val claimedPieces = ConcurrentHashMap.newKeySet<Int>()
            val peerSem = Semaphore(6)
            val totalPieces = parsed.pieceHashes.size

            current = current.copy(peerCount = discoveredPeers.size, updatedAtMs = System.currentTimeMillis())
            database.upsertTorrent(current)
            emitThrottled(force = true)

            coroutineScope {
                val workerJobs = discoveredPeers.take(48).map { peer ->
                    async(Dispatchers.IO) {
                        peerSem.withPermit {
                            if (pausedTorrentIds.contains(initial.id) || cancelledTorrentIds.contains(initial.id)) return@withPermit
                            val alreadyDone = stateMutex.withLock { countBits(sharedMask, totalPieces) >= totalPieces }
                            if (alreadyDone) return@withPermit
                            val maskSnapshot = stateMutex.withLock { sharedMask.copyOf() }
                            runCatching {
                                btDownloader.downloadFromPeer(
                                    peer = peer,
                                    torrent = parsed,
                                    saveDir = saveDir,
                                    existingBitmask = maskSnapshot,
                                    filePrioritiesProvider = { prioCache.toMap() },
                                    sequential = initial.sequential,
                                    claimedPieces = claimedPieces,
                                    onSocketCreated = { sock -> registerTorrentSocket(initial.id, sock) },
                                    onPieceCompleted = { pieceIdx, _, _ ->
                                        stateMutex.withLock {
                                            val byteIdx = pieceIdx / 8
                                            val bitIdx = 7 - (pieceIdx % 8)
                                            if (byteIdx < sharedMask.size) {
                                                sharedMask[byteIdx] = (sharedMask[byteIdx].toInt() or (1 shl bitIdx)).toByte()
                                            }
                                            val completedCount = countBits(sharedMask, totalPieces)
                                            var doneBytes = 0L
                                            for (p in 0 until totalPieces) {
                                                val bi = p / 8
                                                val bit = 7 - (p % 8)
                                                if (bi < sharedMask.size && ((sharedMask[bi].toInt() and 0xFF) and (1 shl bit)) != 0) {
                                                    val pStart = p.toLong() * parsed.pieceLength
                                                    doneBytes += minOf(parsed.pieceLength, parsed.totalBytes - pStart)
                                                }
                                            }
                                            current = current.copy(
                                                completedPieces = completedCount,
                                                doneBytes = doneBytes.coerceAtMost(parsed.totalBytes),
                                                updatedAtMs = System.currentTimeMillis(),
                                            )
                                            database.upsertTorrent(current, pieceBitmask = sharedMask.copyOf())
                                            emitThrottled()
                                            if (completedCount >= totalPieces) {
                                                closeAllTorrentSockets(initial.id)
                                            }
                                        }
                                    },
                                    isPaused = { pausedTorrentIds.contains(initial.id) || cancelledTorrentIds.contains(initial.id) },
                                )
                            }.onFailure { err ->
                                lastPeerError.compareAndSet(null, Redactor.redact(err.message ?: err::class.java.simpleName))
                            }
                        }
                    }
                }
                workerJobs.awaitAll()
            }

            val donePieces = countBits(sharedMask, totalPieces)
            val wantedRemaining = countRemainingWantedPieces(parsed, prioCache.toMap(), sharedMask)
            val finalState = when {
                cancelledTorrentIds.contains(initial.id) -> DownloadTaskState.CANCELLED
                pausedTorrentIds.contains(initial.id) -> DownloadTaskState.PAUSED
                donePieces >= totalPieces || wantedRemaining == 0 -> DownloadTaskState.COMPLETED
                else -> DownloadTaskState.FAILED
            }
            val failMsg = if (finalState == DownloadTaskState.FAILED) {
                lastPeerError.get()?.let { "Gagal menyelesaikan torrent ($it)." } ?: "Sebagian piece belum lengkap dari peer yang tersedia."
            } else {
                null
            }
            database.upsertTorrent(
                current.copy(
                    state = finalState,
                    completedPieces = donePieces,
                    errorMessage = failMsg,
                    updatedAtMs = System.currentTimeMillis(),
                ),
                pieceBitmask = sharedMask,
            )
            emitThrottled(force = true)
        } catch (ce: kotlinx.coroutines.CancellationException) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                if (cancelledTorrentIds.contains(initial.id)) {
                    database.upsertTorrent(current.copy(state = DownloadTaskState.CANCELLED, errorMessage = null, updatedAtMs = System.currentTimeMillis()))
                } else if (pausedTorrentIds.contains(initial.id)) {
                    database.upsertTorrent(current.copy(state = DownloadTaskState.PAUSED, errorMessage = null, updatedAtMs = System.currentTimeMillis()))
                }
                emitThrottled(force = true)
            }
            throw ce
        } catch (t: Throwable) {
            val msg = Redactor.redact(t.message ?: t::class.java.simpleName)
            database.upsertTorrent(current.copy(state = DownloadTaskState.FAILED, errorMessage = msg, updatedAtMs = System.currentTimeMillis()))
            emitThrottled(force = true)
        } finally {
            closeAllTorrentSockets(initial.id)
            activeTorrentJobs.remove(initial.id)
        }
    }

    private fun countRemainingWantedPieces(
        parsed: vaultline.downloader.bt.ParsedTorrent,
        priorities: Map<Int, TorrentFilePriority>,
        mask: ByteArray,
    ): Int {
        var remaining = 0
        for (p in parsed.pieceHashes.indices) {
            val bi = p / 8
            val bit = 7 - (p % 8)
            val done = bi < mask.size && ((mask[bi].toInt() and 0xFF) and (1 shl bit)) != 0
            if (done) continue
            val pStart = p.toLong() * parsed.pieceLength
            val pEnd = minOf(pStart + parsed.pieceLength, parsed.totalBytes)
            var wanted = false
            for (f in parsed.files) {
                if (f.offsetInTorrent < pEnd && f.offsetInTorrent + f.sizeBytes > pStart) {
                    if ((priorities[f.index] ?: TorrentFilePriority.NORMAL) != TorrentFilePriority.SKIP) {
                        wanted = true
                        break
                    }
                }
            }
            if (wanted) remaining++
        }
        return remaining
    }

    private fun countBits(mask: ByteArray, limit: Int): Int {
        var total = 0
        for (i in 0 until limit) {
            val byteIdx = i / 8
            if (byteIdx >= mask.size) break
            val bit = 7 - (i % 8)
            if (((mask[byteIdx].toInt() shr bit) and 1) == 1) total++
        }
        return total
    }

    override suspend fun setTorrentFilePriority(torrentId: String, fileIndex: Int, priority: TorrentFilePriority) {
        torrentPriorityCache.computeIfAbsent(torrentId) { ConcurrentHashMap() }[fileIndex] = priority
        database.updateTorrentFilePriority(torrentId, fileIndex, priority)
        _events.tryEmit(DriveEvent.DownloadsChanged)
    }

    override suspend fun pauseTorrent(torrentId: String) {
        cancelledTorrentIds.remove(torrentId)
        pausedTorrentIds.add(torrentId)
        closeAllTorrentSockets(torrentId)
        activeTorrentJobs.remove(torrentId)?.cancel()
        val existing = database.listTorrents().firstOrNull { it.id == torrentId } ?: return
        if (existing.state != DownloadTaskState.COMPLETED && existing.state != DownloadTaskState.CANCELLED) {
            database.upsertTorrent(existing.copy(state = DownloadTaskState.PAUSED, errorMessage = null, updatedAtMs = System.currentTimeMillis()))
            _events.tryEmit(DriveEvent.DownloadsChanged)
        }
    }

    override suspend fun resumeTorrent(torrentId: String): Boolean {
        val existing = database.listTorrents().firstOrNull { it.id == torrentId } ?: return false
        if (existing.state == DownloadTaskState.COMPLETED || existing.state == DownloadTaskState.CANCELLED) return false
        if (activeTorrentJobs[torrentId]?.isActive == true) return true
        val metainfo = database.loadTorrentMetainfo(torrentId)
        if (metainfo != null) {
            val parsed = runCatching { TorrentMetadataParser.parseTorrentBytes(metainfo) }.getOrNull() ?: return false
            cancelledTorrentIds.remove(torrentId)
            pausedTorrentIds.remove(torrentId)
            val queued = existing.copy(state = DownloadTaskState.QUEUED, errorMessage = null, updatedAtMs = System.currentTimeMillis())
            database.upsertTorrent(queued)
            _events.tryEmit(DriveEvent.DownloadsChanged)
            val job = scope.launch {
                runTorrentDownload(queued, parsed)
            }
            activeTorrentJobs[torrentId] = job
            return true
        }
        val magnet = runCatching { MagnetParser.parse(existing.magnetOrSource) }.getOrNull() ?: return false
        cancelledTorrentIds.remove(torrentId)
        pausedTorrentIds.remove(torrentId)
        val queued = existing.copy(state = DownloadTaskState.QUEUED, errorMessage = null, updatedAtMs = System.currentTimeMillis())
        database.upsertTorrent(queued)
        _events.tryEmit(DriveEvent.DownloadsChanged)
        val job = scope.launch {
            runMagnetDownload(queued, magnet)
        }
        activeTorrentJobs[torrentId] = job
        return true
    }

    override suspend fun cancelTorrent(torrentId: String) {
        pausedTorrentIds.remove(torrentId)
        cancelledTorrentIds.add(torrentId)
        closeAllTorrentSockets(torrentId)
        activeTorrentJobs.remove(torrentId)?.cancel()
        torrentPriorityCache.remove(torrentId)
        val existing = database.listTorrents().firstOrNull { it.id == torrentId } ?: return
        database.upsertTorrent(existing.copy(state = DownloadTaskState.CANCELLED, errorMessage = null, updatedAtMs = System.currentTimeMillis()))
        _events.tryEmit(DriveEvent.DownloadsChanged)
    }

    override suspend fun encryptionKeys(): List<DriveEncryptionKeyItem> = database.listDriveEncryptionKeys()

    override suspend fun createEncryptionKey(
        label: String,
        hint: String,
        passphrase: CharArray,
        iterations: Int,
    ): Pair<DriveEncryptionKeyItem, ByteArray> {
        require(label.isNotBlank()) { "Label kunci enkripsi wajib diisi." }
        require(passphrase.size >= 8) { "Passphrase minimal 8 karakter." }
        val keyBytes = Tde1Cipher.generateContentKey()
        val keyId = Uuids.randomString()
        val item = DriveEncryptionKeyItem(
            keyId = keyId,
            label = label.trim(),
            channelId = database.getSelectedChannel()?.channelId,
            formatVersion = 1,
            hint = hint.trim(),
            kdfIterations = iterations.coerceIn(TdkbKeyBackup.MIN_ITERATIONS, TdkbKeyBackup.MAX_ITERATIONS),
            isActiveForNewUploads = false,
            createdAtMs = System.currentTimeMillis(),
        )
        return try {
            database.saveDriveEncryptionKey(item, keyBytes, sealer)
            val backupBlob = TdkbKeyBackup.sealKey(keyBytes, passphrase, item.hint, item.kdfIterations)
            item to backupBlob
        } finally {
            keyBytes.fill(0)
            passphrase.fill('\u0000')
        }
    }

    override suspend fun setActiveEncryptionKey(keyId: String?) {
        database.setActiveDriveEncryptionKey(keyId)
    }

    override suspend fun exportEncryptedConfig(
        passphrase: CharArray,
        includeProxies: Boolean,
        iterations: Int,
    ): ByteArray {
        require(passphrase.size >= 8) { "Passphrase minimal 8 karakter." }
        val proxies = if (includeProxies) {
            // ProxyItem stores host/port/kind only; secrets live sealed in DB and are never exported.
            database.listProxies()
        } else {
            emptyList()
        }
        val payload = EncryptedConfigPayload(
            exportedAtMs = System.currentTimeMillis(),
            backupRules = database.listBackupRules(),
            proxies = proxies,
            settings = _settings.value,
        )
        return try {
            EncryptedConfigCodec.exportConfig(payload, passphrase, iterations.coerceIn(TdkbKeyBackup.MIN_ITERATIONS, TdkbKeyBackup.MAX_ITERATIONS))
        } finally {
            passphrase.fill('\u0000')
        }
    }

    override suspend fun importEncryptedConfig(blob: ByteArray, passphrase: CharArray): Int {
        val payload = try {
            EncryptedConfigCodec.importConfig(blob, passphrase)
        } finally {
            passphrase.fill('\u0000')
        }
        var applied = 0
        for (rule in payload.backupRules) {
            if (AutoFolderTemplate.validate(rule.folderTemplate)) {
                database.upsertBackupRule(rule)
                applied++
            }
        }
        for (proxy in payload.proxies) {
            database.upsertProxy(proxy)
            applied++
        }
        val mergedSettings = payload.settings
        database.saveSettings(mergedSettings)
        _settings.value = mergedSettings
        applied++
        return applied
    }

    override suspend fun syncAccountChannels(includeArchived: Boolean): ChannelDiscoveryResult {
        val (userId, homeDc) = requireAuthenticatedSession()
        return telegramOps.discoverAccountChannels(userId, homeDc, includeArchived = includeArchived)
    }

    override suspend fun scanAllChannels(
        maxPagesPerChannel: Int,
        pageSize: Int,
        syncFirst: Boolean,
        includeArchived: Boolean,
    ): AllChannelsScanReport {
        val (userId, homeDc) = requireAuthenticatedSession()
        var discoveredCount = 0
        var addedCount = 0
        val channels = if (syncFirst || database.listChannels().isEmpty()) {
            val discovery = telegramOps.discoverAccountChannels(userId, homeDc, includeArchived = includeArchived)
            discoveredCount = discovery.discoveredCount
            addedCount = discovery.addedCount
            discovery.channels
        } else {
            val existing = database.listChannels()
            discoveredCount = existing.size
            existing
        }

        val source = telegramOps.createChannelHistorySource(userId, homeDc)
        val summaries = ArrayList<ChannelScanSummary>()
        val mergedGroups = LinkedHashMap<String, ScanCandidateGroup>()
        var scannedChannels = 0

        for ((idx, ch) in channels.withIndex()) {
            if (idx > 0) kotlinx.coroutines.delay(500L)
            try {
                val (groups, cursor) = channelScanner.scanChannel(
                    channelId = ch.channelId,
                    source = source,
                    maxPages = maxPagesPerChannel,
                    pageSize = pageSize,
                    delayMsBetweenPages = { kotlinx.coroutines.delay(650L) },
                )
                scannedChannels++
                for (g in groups) mergedGroups[g.groupId] = g
                summaries.add(
                    ChannelScanSummary(
                        channelId = ch.channelId,
                        channelTitle = ch.title,
                        groupsFound = groups.size,
                        scannedCount = cursor.scannedCount,
                        isComplete = cursor.isComplete,
                    ),
                )
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (t: Throwable) {
                val formatted = AuthErrorFormatter.format(t, "Scan channel ${ch.title}")
                logger.log("WARN", "Scanner", "Failed scanning channel ${ch.channelId} (${ch.title}): $formatted")
                summaries.add(
                    ChannelScanSummary(
                        channelId = ch.channelId,
                        channelTitle = ch.title,
                        groupsFound = 0,
                        scannedCount = 0L,
                        isComplete = false,
                        error = formatted,
                    ),
                )
            }
        }
        return AllChannelsScanReport(
            channelsDiscovered = discoveredCount,
            channelsAdded = addedCount,
            channelsScanned = scannedChannels,
            totalGroupsFound = mergedGroups.size,
            summaries = summaries,
            candidates = mergedGroups.values.toList(),
        )
    }

    override suspend fun channelScanCursor(channelId: Long): ChannelScanCursorState? =
        database.loadChannelScanCursor(channelId)

    override suspend fun scanChannel(
        channelId: Long,
        maxPages: Int,
        pageSize: Int,
        scanFromNewest: Boolean,
    ): Pair<List<ScanCandidateGroup>, ChannelScanCursorState> {
        val (userId, homeDc) = requireAuthenticatedSession()
        val source = telegramOps.createChannelHistorySource(userId, homeDc)
        return channelScanner.scanChannel(
            channelId = channelId,
            source = source,
            maxPages = maxPages,
            pageSize = pageSize,
            scanFromNewest = scanFromNewest,
            delayMsBetweenPages = { kotlinx.coroutines.delay(900L) },
        )
    }

    override suspend fun importScannedGroups(groups: List<ScanCandidateGroup>, parentId: String?): Int {
        val count = channelScanner.importSelectedGroups(groups, parentId)
        if (count > 0) {
            runCatching { database.recomputeChannelPartCounts() }
            _events.tryEmit(DriveEvent.CatalogChanged(setOf(parentId)))
        }
        return count
    }

    private fun hashDbFile(): String {
        if (!database.dbFile.exists()) return "empty"
        val md = MessageDigest.getInstance("SHA-256")
        database.dbFile.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
