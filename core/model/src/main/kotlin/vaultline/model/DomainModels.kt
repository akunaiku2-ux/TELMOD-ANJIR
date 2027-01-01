/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.model

/**
 * Kontrak data @Serializable lintas modul Vaultline: model katalog, transfer, bot, sync, viewer/open preference, daftar 12 palet aksen termasuk Senja Tropis, sampai kebijakan cache dan auto-clear saat ganti akun.
 */

import kotlinx.serialization.Serializable

@Serializable
enum class FileCategory {
    VIDEO,
    AUDIO,
    IMAGE,
    DOCUMENT,
    ARCHIVE,
    OTHER,
}

@Serializable
enum class FileStatus {
    ACTIVE,
    TRASHED,
    DELETION_PENDING,
}

@Serializable
enum class SortField {
    NAME,
    SIZE,
    MODIFIED,
    TYPE,
}

@Serializable
enum class SortDirection {
    ASC,
    DESC,
}

@Serializable
data class SortSpec(
    val field: SortField = SortField.NAME,
    val direction: SortDirection = SortDirection.ASC,
)

@Serializable
data class SearchFilter(
    val category: FileCategory? = null,
    val parentId: String? = null,
    val includeTrashed: Boolean = false,
)

@Serializable
data class FileItem(
    val id: String,
    val parentId: String?,
    val name: String,
    val isFolder: Boolean,
    val mimeType: String,
    val category: FileCategory,
    val sizeBytes: Long,
    val modifiedMs: Long,
    val createdMs: Long = modifiedMs,
    val status: FileStatus = FileStatus.ACTIVE,
    val trashedAtMs: Long? = null,
    val bookmarked: Boolean = false,
    val offline: Boolean = false,
    val isEncrypted: Boolean = false,
    val viewPositionMs: Long = 0L,
    val viewDurationMs: Long = 0L,
    val sourceOrigin: String = "app",
    val encryptionFormat: String = "none",
    val encryptionKeyId: String? = null,
)

@Serializable
data class FilePartRecord(
    val fileId: String,
    val partNo: Int,
    val channelId: Long,
    val messageId: Int,
    val tgDocId: Long? = null,
    val tgAccessHash: Long? = null,
    val tgDcId: Int? = null,
    val plainSize: Long? = null,
    val storedSize: Long? = null,
    val checksum: String? = null,
    val salt: String? = null,
    val storedName: String? = null,
    val hasBlockHashes: Boolean = false,
)

@Serializable
data class FileDetail(
    val item: FileItem,
    val parts: List<FilePartRecord>,
    val hashAlg: String?,
    val hashValue: String?,
    val channelTitles: Map<Long, String> = emptyMap(),
)

@Serializable
data class Page<T>(
    val items: List<T>,
    val nextCursor: String? = null,
)

@Serializable
enum class TransferKind {
    UPLOAD,
    DOWNLOAD,
}

@Serializable
enum class JobState {
    QUEUED,
    RUNNING,
    PAUSED,
    VERIFYING,
    COMPLETED,
    FAILED,
    CANCELLED,
}

@Serializable
enum class PauseReason {
    USER,
    SYSTEM,
}

@Serializable
data class TransferJob(
    val id: String,
    val kind: TransferKind,
    val fileId: String?,
    val parentId: String?,
    val localUri: String,
    val name: String,
    val sizeBytes: Long,
    val doneBytes: Long,
    val speedBytesPerSecond: Long? = null,
    val etaSeconds: Long? = null,
    val state: JobState,
    val pauseReason: PauseReason? = null,
    val workerBotId: Long? = null,
    val retryCount: Int = 0,
    val floodWaitSeconds: Int? = null,
    val completedSlices: Int = 0,
    val totalSlices: Int = 0,
    val error: ErrorInfo? = null,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
)

@Serializable
data class ChannelItem(
    val channelId: Long,
    val accessHash: Long? = null,
    val title: String,
    val groupPrefix: String = "vaultline",
    val rolloverIndex: Int = 0,
    val isSelected: Boolean = false,
    val isIndexChannel: Boolean = false,
    val partLimitThreshold: Int = 500_000,
    val partCountEst: Int = 0,
    val adminCountEst: Int = 0,
    val autoRollover: Boolean = true,
    val updatedAtMs: Long = 0L,
    val indexedFileCount: Long = 0L,
    val indexedPartCount: Long = 0L,
    val indexedBytes: Long = 0L,
)

@Serializable
enum class BotStatus {
    HEALTHY,
    COOLDOWN,
    REVOKED,
    BANNED,
    DISABLED,
}

@Serializable
enum class BotPreset(
    val rateIntervalMs: Long,
    val rateBurst: Int,
    val maxParallel: Int,
) {
    GENTLE(200L, 4, 2),
    BALANCED(80L, 8, 4),
    FAST(40L, 12, 8),
}

@Serializable
data class BotItem(
    val botId: Long,
    val username: String?,
    val status: BotStatus,
    val cooldownUntilMs: Long? = null,
    val rateIntervalMs: Long = 50L,
    val rateBurst: Int = 10,
    val maxParallel: Int = 4,
    val totalUploads: Long = 0L,
    val totalFloodWaits: Long = 0L,
    val lastError: String? = null,
    val lastHealthCheckMs: Long? = null,
    val boundChannelCount: Int = 0,
    val promotedChannelCount: Int = 0,
)

@Serializable
data class ShareItem(
    val id: String,
    val fileId: String,
    val fileName: String? = null,
    val label: String?,
    val tokenPreview: String,
    val expiresAtMs: Long?,
    val createdAtMs: Long,
    val isExpired: Boolean = false,
    val source: String = "app",
)

@Serializable
enum class ProxyKind {
    SOCKS5,
    HTTP,
    MTPROTO,
}

@Serializable
data class ProxyItem(
    val id: String,
    val label: String,
    val kind: ProxyKind,
    val host: String,
    val port: Int,
    val username: String? = null,
    val isActive: Boolean = false,
    val lastLatencyMs: Long? = null,
)

@Serializable
data class ProxyProbeResult(
    val proxyId: String,
    val reachable: Boolean,
    val latencyMs: Long?,
    val errorMessage: String? = null,
)

@Serializable
data class BackupRule(
    val id: String,
    val folderUri: String,
    val targetParentId: String?,
    val wifiOnly: Boolean = true,
    val chargingOnly: Boolean = false,
    val minBatteryPct: Int = 20,
    val exclusions: List<String> = emptyList(),
    val intervalMinutes: Int = 360,
    val enabled: Boolean = true,
    val folderTemplate: String = "Backups/{device}/{yyyy}/{mm}",
    val sortByMime: Boolean = false,
)

@Serializable
data class BackupCandidate(
    val sourceUri: String,
    val displayName: String,
    val sizeBytes: Long,
    val mtimeMs: Long,
)

@Serializable
/** Referensi dokumen Telegram tunggal untuk kirim-ulang nol-byte (Stage 4). */
data class ChatExistingDocRef(
    val docId: Long,
    val accessHash: Long,
    val fileReference: ByteArray,
) {
    override fun equals(other: Any?): Boolean =
        other is ChatExistingDocRef && docId == other.docId && accessHash == other.accessHash &&
            fileReference.contentEquals(other.fileReference)

    override fun hashCode(): Int {
        var r = docId.hashCode()
        r = 31 * r + accessHash.hashCode()
        r = 31 * r + fileReference.contentHashCode()
        return r
    }
}

enum class CacheCategory {
    MEDIA,
    THUMBNAIL,
    DOCS,
    PARTIAL,
    OFFLINE,
    LOG,
}

@Serializable
data class CacheStats(
    val categoryBytes: Map<CacheCategory, Long>,
    val databaseBytes: Long,
    val quotaBytes: Long,
    val totalReclaimableBytes: Long,
    val freeStorageBytes: Long = 0L,
    val totalStorageBytes: Long = 0L,
    val orphanSpoolBytes: Long = 0L,
    val pinnedBytes: Long = 0L,
    val unlimitedQuota: Boolean = false,
)

@Serializable
data class CategoryStorageStat(
    val category: FileCategory,
    val fileCount: Long,
    val totalBytes: Long,
)

@Serializable
data class StorageSummary(
    val totalFiles: Long,
    val totalFolders: Long,
    val totalParts: Long,
    val totalBytes: Long,
    val trashedFiles: Long,
    val missingPartSizeCount: Long,
    val encryptedCount: Long,
    val pendingPurgeCount: Long,
    val activeChannelTitle: String?,
    val lastSyncAtMs: Long?,
    val categoryBreakdown: List<CategoryStorageStat> = emptyList(),
)

@Serializable
data class SyncOutboxItem(
    val opId: String,
    val lamportTs: Long,
    val opKind: String,
    val flushed: Boolean,
    val createdAtMs: Long,
)

@Serializable
data class SyncStatus(
    val deviceId: String,
    val lamportClock: Long,
    val indexChannelId: Long?,
    val lastSnapshotMsgId: Int?,
    val lastDeltaMsgId: Int?,
    val opsSinceSnapshot: Int,
    val pendingOutboxCount: Int,
    val lastSyncAtMs: Long?,
    val isSyncing: Boolean = false,
)

@Serializable
enum class SelfCheckStatus {
    OK,
    WARN,
    FAIL,
}

@Serializable
data class SelfCheckItem(
    val key: String,
    val status: SelfCheckStatus,
    val summary: String,
    val detail: String? = null,
)

@Serializable
data class VerificationSampleResult(
    val fileId: String,
    val fileName: String,
    val category: String,
    val sizeBytes: Long,
    val bytesRead: Long,
    val passed: Boolean,
    val integrityMode: String,
    val errorCode: String? = null,
    val errorMessage: String? = null,
)

@Serializable
data class VerificationReport(
    val databaseSha256: String,
    val seed: Long,
    val createdAtMs: Long,
    val durationMs: Long,
    val fullRead: Boolean,
    val totalBytesRead: Long,
    val samples: List<VerificationSampleResult>,
    val missingCategories: List<String>,
    val passed: Boolean,
)

@Serializable
enum class ImportVerdict {
    PASSED,
    PASSED_WITH_WARNINGS,
    FAILED,
}

@Serializable
data class ImportReport(
    val sourceSha256: String,
    val sourceFormat: String,
    val userId: Long?,
    val availableUserIds: List<Long> = emptyList(),
    val channelsSource: Long,
    val channelsImported: Long,
    val foldersSource: Long,
    val foldersImported: Long,
    val filesSource: Long,
    val filesImported: Long,
    val partsSource: Long,
    val partsImported: Long,
    val bytesSource: Long,
    val bytesImported: Long,
    val encryptedRows: Long,
    val encryptedIdsSample: List<String> = emptyList(),
    val partsMissingSize: Long,
    val orphanParts: Long,
    val filesWithPartGaps: Long,
    val sizeMismatchFiles: Long,
    val duplicateMessages: Long,
    val botsSkipped: List<String>,
    val ignoredTables: List<String>,
    val warnings: List<String>,
    val errors: List<String>,
    val durationMs: Long,
    val verdict: ImportVerdict,
    val partNumberingDetected: String = "1-based",
    val zeroBasedPartFilesNormalized: Long = 0L,
    val sourceAccountMismatch: Boolean = false,
    val activeAccountUserId: Long? = null,
    val boundChannelIds: List<Long> = emptyList(),
)

@Serializable
enum class AuthStep {
    UNCONFIGURED,
    SIGNED_OUT,
    CODE_SENT,
    PASSWORD_REQUIRED,
    QR_WAITING,
    CHANNEL_SETUP,
    AUTHENTICATED,
}

@Serializable
data class AuthState(
    val step: AuthStep = AuthStep.UNCONFIGURED,
    val userId: Long? = null,
    val username: String? = null,
    val displayName: String? = null,
    val isPremium: Boolean = false,
    val homeDc: Int? = null,
    val phoneMasked: String? = null,
    val codeDeliveryType: String? = null,
    val codeNextType: String? = null,
    val codeLength: Int? = null,
    val codeResendAvailableAtMs: Long? = null,
    val codeEmailPattern: String? = null,
    val codeFragmentUrl: String? = null,
    val passwordHint: String? = null,
    val qrUri: String? = null,
    val qrExpiresAtMs: Long? = null,
    val useTestDc: Boolean = false,
    val isBusy: Boolean = false,
    val authBusyMessage: String? = null,
    val authError: String? = null,
) {
    /** Satu-satunya sumber kebenaran status masuk untuk semua layar (Beranda, Pusat Kontrol, Auth). */
    val isSignedIn: Boolean get() = step == AuthStep.AUTHENTICATED
}

@Serializable
enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    HANDSHAKING,
    INITIALIZING,
    READY,
    DRAINING,
}

@Serializable
data class PendingDeleteItem(
    val channelId: Long,
    val messageId: Int,
    val createdAtMs: Long,
    val executeAfterMs: Long,
)

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    AMOLED,
}

@Serializable
enum class AccentPalette {
    BLUE,
    TEAL,
    INDIGO,
    VIOLET,
    EMERALD,
    AMBER,
    CORAL,
    TROPICAL_DUSK,
    CYAN,
    CRIMSON,
    SAGE,
    SLATE,
}

@Serializable
enum class ColorStyle {
    VIBRANT,
    TONAL_SPOT,
    EXPRESSIVE,
}

@Serializable
enum class FileOpenMode {
    IN_APP,
    ASK,
}

@Serializable
data class AppSettingsSnapshot(
    val partSizeMib: Int = 512,
    val uploadThreads: Int = 8,
    val parallelFiles: Int = 2,
    val bufferBudgetMib: Int = 64,
    val randomizeNames: Boolean = true,
    val allowUserAsWorker: Boolean = false,
    val streamTokenTtlSeconds: Int = 21600,
    val syncFlushOps: Int = 200,
    val syncFlushIntervalSeconds: Int = 10,
    val syncSnapshotEveryOps: Int = 500,
    val cacheMaxMib: Int = 2048,
    val cacheUnlimited: Boolean = false,
    val cacheMediaMaxMib: Int = 1024,
    val cacheThumbMaxMib: Int = 256,
    val cacheDocMaxMib: Int = 256,
    val clearStreamCacheOnClose: Boolean = false,
    val keepThumbnailsWhenFull: Boolean = true,
    val autoClearCacheOnAccountSwitch: Boolean = true,
    val autoClearPinsOnAccountSwitch: Boolean = false,
    val fileOpenMode: FileOpenMode = FileOpenMode.IN_APP,
    val purgeGraceHours: Int = 24,
    val sntpEnabled: Boolean = true,
    val driveProviderEnabled: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPalette: AccentPalette = AccentPalette.BLUE,
    val colorStyle: ColorStyle = ColorStyle.TONAL_SPOT,
    val dynamicColor: Boolean = true,
    val languageTag: String = "in",
    val biometricLockEnabled: Boolean = false,
    val flagSecureEnabled: Boolean = false,
    // DriveWriteGate (Stage 1): true = terkunci read-only. Default terkunci
    // sesuai SPEC untuk basis data baru / hasil impor / preferensi hilang.
    val readOnlyMode: Boolean = true,
    // ChatWriteGate (Stage 1): kunci tulis chat, disimpan terpisah dari Drive
    // dan default terkunci. Membuka kunci chat tidak pernah membuka drive.
    val chatWriteLocked: Boolean = true,
)
