/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.model

/**
 * Kontrak data tambahan buat fitur multi-akun, channel scanner, downloader HTTP/BitTorrent, enkripsi opt-in TDE1, template folder otomatis, dan backup konfigurasi terenkripsi—sengaja dipisah biar DomainModels nggak makin gendut.
 */

import kotlinx.serialization.Serializable

@Serializable
data class AccountSummary(
    val accountId: String,
    val tgUserId: Long? = null,
    val username: String? = null,
    val displayName: String? = null,
    val isPremium: Boolean = false,
    val isActive: Boolean = false,
    val readOnlyMode: Boolean = true,
    val createdAtMs: Long = 0L,
    val lastActiveMs: Long = 0L,
)

@Serializable
data class ScanCandidateMessage(
    val channelId: Long,
    val messageId: Int,
    val docId: Long,
    val accessHash: Long,
    val dcId: Int,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val dateEpochSec: Int,
    val fileRefHex: String = "",
)

@Serializable
data class ScanCandidateGroup(
    val groupId: String,
    val displayName: String,
    val isSplitArchive: Boolean,
    val totalBytes: Long,
    val parts: List<ScanCandidateMessage>,
    val selected: Boolean = true,
)

@Serializable
data class ChannelScanCursorState(
    val channelId: Long,
    val lastMessageId: Int = 0,
    val oldestMessageId: Int = 0,
    val scannedCount: Long = 0L,
    val foundCount: Long = 0L,
    val isComplete: Boolean = false,
    val updatedAtMs: Long = 0L,
)

@Serializable
data class DiscoveredChannelMeta(
    val channelId: Long,
    val username: String? = null,
    val isCreator: Boolean = false,
    val isBroadcast: Boolean = false,
    val isMegagroup: Boolean = false,
    val isLeft: Boolean = false,
    val isArchived: Boolean = false,
)

@Serializable
data class ChannelDiscoveryResult(
    val channels: List<ChannelItem>,
    val discoveredCount: Int,
    val addedCount: Int,
    val updatedCount: Int,
    val creatorCount: Int,
    val metadata: Map<Long, DiscoveredChannelMeta> = emptyMap(),
)

@Serializable
data class ChannelScanSummary(
    val channelId: Long,
    val channelTitle: String,
    val groupsFound: Int,
    val scannedCount: Long,
    val isComplete: Boolean,
    val error: String? = null,
)

@Serializable
data class AllChannelsScanReport(
    val channelsDiscovered: Int,
    val channelsAdded: Int,
    val channelsScanned: Int,
    val totalGroupsFound: Int,
    val summaries: List<ChannelScanSummary>,
    val candidates: List<ScanCandidateGroup>,
)

@Serializable
enum class DownloadTaskKind {
    HTTP,
    TORRENT,
}

@Serializable
enum class DownloadTaskState {
    QUEUED,
    PROBING,
    DOWNLOADING,
    VERIFYING,
    ENCRYPTING,
    UPLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED,
}

@Serializable
data class DownloadTaskItem(
    val id: String,
    val kind: DownloadTaskKind,
    val sourceUri: String,
    val targetFileName: String,
    val localPath: String,
    val totalBytes: Long = -1L,
    val doneBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val connections: Int = 4,
    val supportsRanges: Boolean = false,
    val etag: String? = null,
    val lastModified: String? = null,
    val expectedChecksum: String? = null,
    val checksumAlg: String? = null,
    val autoUpload: Boolean = false,
    val deleteLocalAfterUpload: Boolean = false,
    val encryptTde1KeyId: String? = null,
    val directPipeToTelegram: Boolean = false,
    val allowLan: Boolean = false,
    val folderTemplate: String = "Downloads/HTTP",
    val sortByMime: Boolean = false,
    val targetParentId: String? = null,
    val speedLimitBps: Long = 0L,
    val state: DownloadTaskState = DownloadTaskState.QUEUED,
    val errorMessage: String? = null,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
)

@Serializable
data class DownloadSegmentRecord(
    val taskId: String,
    val segmentIndex: Int,
    val startOffset: Long,
    val endInclusive: Long,
    val downloadedOffset: Long,
    val completed: Boolean = false,
)

@Serializable
enum class TorrentFilePriority {
    SKIP,
    NORMAL,
    HIGH,
}

@Serializable
data class TorrentFileItem(
    val torrentId: String,
    val fileIndex: Int,
    val relativePath: String,
    val sizeBytes: Long,
    val offsetInTorrent: Long,
    val priority: TorrentFilePriority = TorrentFilePriority.NORMAL,
    val bytesDone: Long = 0L,
)

@Serializable
data class TorrentItem(
    val id: String,
    val infoHashHex: String,
    val name: String,
    val magnetOrSource: String,
    val isPrivate: Boolean = false,
    val sequential: Boolean = false,
    val autoStopSeeding: Boolean = true,
    val maxPeers: Int = 24,
    val dlLimitBps: Long = 0L,
    val ulLimitBps: Long = 0L,
    val pieceLength: Long = 0L,
    val totalPieces: Int = 0,
    val completedPieces: Int = 0,
    val totalBytes: Long = 0L,
    val doneBytes: Long = 0L,
    val peerCount: Int = 0,
    val state: DownloadTaskState = DownloadTaskState.QUEUED,
    val autoUpload: Boolean = false,
    val deleteLocalAfterUpload: Boolean = false,
    val encryptTde1KeyId: String? = null,
    val folderTemplate: String = "Downloads/Torrents/{name}",
    val sortByMime: Boolean = false,
    val saveDir: String = "",
    val errorMessage: String? = null,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
    val files: List<TorrentFileItem> = emptyList(),
)

@Serializable
data class DriveEncryptionKeyItem(
    val keyId: String,
    val label: String,
    val channelId: Long? = null,
    val formatVersion: Int = 1,
    val hint: String = "",
    val kdfIterations: Int = 600_000,
    val hasBackupInChannel: Boolean = false,
    val backupMessageId: Int? = null,
    val isActiveForNewUploads: Boolean = false,
    val createdAtMs: Long = 0L,
)

@Serializable
data class EncryptedConfigPayload(
    val schemaVersion: Int = 1,
    val exportedAtMs: Long,
    val backupRules: List<BackupRule> = emptyList(),
    val proxies: List<ProxyItem> = emptyList(),
    val settings: AppSettingsSnapshot = AppSettingsSnapshot(),
    val folderTemplates: List<String> = listOf(
        "Backups/{device}/{yyyy}/{mm}",
        "Downloads/HTTP",
        "Downloads/Torrents/{name}",
    ),
)

object PathSanitizer {
    private val illegalChars = Regex("""[\\:*?"<>|\u0000-\u001F]""")
    private val reservedWindows = setOf(
        "CON", "PRN", "AUX", "NUL",
        "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
        "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9",
    )

    fun sanitizeFileName(raw: String, fallback: String = "download.bin"): String {
        val stripped = raw.replace('\\', '/').substringAfterLast('/').trim()
        val cleaned = stripped
            .replace("..", "_")
            .replace(illegalChars, "_")
            .trim('.', ' ')
        if (cleaned.isEmpty()) return fallback
        val base = cleaned.substringBefore('.').uppercase()
        val safe = if (base in reservedWindows) "_$cleaned" else cleaned
        return safe.take(200)
    }

    fun sanitizeRelativePath(rawSegments: List<String>): List<String>? {
        if (rawSegments.isEmpty()) return null
        val cleaned = ArrayList<String>(rawSegments.size)
        for (seg in rawSegments) {
            val trimmed = seg.trim()
            if (trimmed.isEmpty() || trimmed == "." || trimmed == "..") return null
            if (trimmed.contains('/') || trimmed.contains('\\') || trimmed.contains('\u0000')) return null
            val safe = sanitizeFileName(trimmed, fallback = "")
            if (safe.isEmpty() || safe == "." || safe == "..") return null
            cleaned.add(safe)
        }
        return cleaned
    }
}

object AutoFolderTemplate {
    private val allowedPlaceholders = setOf("device", "yyyy", "mm", "dd", "name")
    private val placeholderRegex = Regex("""\{([a-zA-Z0-9_]+)\}""")

    fun validate(template: String): Boolean {
        val normalized = template.trim().replace('\\', '/')
        if (normalized.isEmpty() || normalized.startsWith('/')) return false
        if (normalized.contains("..")) return false
        val matches = placeholderRegex.findAll(normalized)
        for (m in matches) {
            if (m.groupValues[1].lowercase() !in allowedPlaceholders) return false
        }
        val segments = normalized.split('/')
        for (seg in segments) {
            if (seg.isEmpty() || seg == "." || seg == "..") return false
            if (seg.contains('\u0000') || seg.any { it in ":*?\"<>|" }) return false
        }
        return true
    }

    fun expand(
        template: String,
        deviceName: String,
        year: Int,
        month: Int,
        day: Int,
        itemName: String = "",
        mimeType: String? = null,
        sortByMime: Boolean = false,
    ): List<String> {
        require(validate(template)) { "Invalid folder template: $template" }
        val safeDevice = PathSanitizer.sanitizeFileName(deviceName, "android")
        val safeItem = PathSanitizer.sanitizeFileName(itemName, "item")
        val replaced = template.trim().replace('\\', '/')
            .replace("{device}", safeDevice, ignoreCase = true)
            .replace("{yyyy}", "%04d".format(year), ignoreCase = true)
            .replace("{mm}", "%02d".format(month.coerceIn(1, 12)), ignoreCase = true)
            .replace("{dd}", "%02d".format(day.coerceIn(1, 31)), ignoreCase = true)
            .replace("{name}", safeItem, ignoreCase = true)
        val segments = replaced.split('/').mapNotNull { raw ->
            val safe = PathSanitizer.sanitizeFileName(raw, "")
            safe.takeIf { it.isNotEmpty() && it != "." && it != ".." }
        }.toMutableList()
        if (sortByMime && mimeType != null) {
            val bucket = mimeBucket(mimeType, itemName)
            segments.add(bucket)
        }
        return segments
    }

    fun mimeBucket(mimeType: String, fileName: String): String = when (FileNames.inferCategory(mimeType, fileName)) {
        FileCategory.IMAGE -> "Images"
        FileCategory.VIDEO -> "Videos"
        FileCategory.AUDIO -> "Audio"
        FileCategory.DOCUMENT -> "Documents"
        FileCategory.ARCHIVE -> "Archives"
        FileCategory.OTHER -> "Other"
    }
}
