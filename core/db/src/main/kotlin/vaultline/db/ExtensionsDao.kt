/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.db

/**
 * DAO tambahan buat tabel V005: antrean downloader HTTP multi-segmen, state torrent plus blob metainfo buat resume, kunci enkripsi opt-in TDE1 yang disegel, dan kursor scan channel biar bisa lanjut tanpa ngulang.
 */

import androidx.sqlite.execSQL
import vaultline.model.ChannelScanCursorState
import vaultline.model.DownloadSegmentRecord
import vaultline.model.DownloadTaskItem
import vaultline.model.DownloadTaskKind
import vaultline.model.DownloadTaskState
import vaultline.model.DriveEncryptionKeyItem
import vaultline.model.TorrentFileItem
import vaultline.model.TorrentFilePriority
import vaultline.model.TorrentItem
import vaultline.model.Uuids
import java.util.Locale

suspend fun VaultDatabase.upsertDownloadTask(task: DownloadTaskItem) = inTransaction { conn ->
    conn.prepare(
        """
        INSERT INTO download_tasks(
            id, kind, source_uri, target_file_name, local_path, total_bytes, done_bytes, connections,
            supports_ranges, etag, last_modified, expected_checksum, checksum_alg, auto_upload,
            delete_local_after, encrypt_tde1_key_id, direct_pipe, allow_lan, folder_template,
            sort_by_mime, target_parent_id, speed_limit_bps, state, error_message, created_at_ms, updated_at_ms
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        ON CONFLICT(id) DO UPDATE SET
            target_file_name = excluded.target_file_name,
            local_path = excluded.local_path,
            total_bytes = excluded.total_bytes,
            done_bytes = excluded.done_bytes,
            connections = excluded.connections,
            supports_ranges = excluded.supports_ranges,
            etag = excluded.etag,
            last_modified = excluded.last_modified,
            state = excluded.state,
            error_message = excluded.error_message,
            updated_at_ms = excluded.updated_at_ms
        """.trimIndent(),
    ).use { s ->
        s.bindText(1, task.id)
        s.bindText(2, task.kind.name.lowercase(Locale.ROOT))
        s.bindText(3, task.sourceUri)
        s.bindText(4, task.targetFileName)
        s.bindText(5, task.localPath)
        s.bindLong(6, task.totalBytes)
        s.bindLong(7, task.doneBytes)
        s.bindLong(8, task.connections.toLong())
        s.bindLong(9, if (task.supportsRanges) 1L else 0L)
        task.etag?.let { s.bindText(10, it) } ?: s.bindNull(10)
        task.lastModified?.let { s.bindText(11, it) } ?: s.bindNull(11)
        task.expectedChecksum?.let { s.bindText(12, it) } ?: s.bindNull(12)
        task.checksumAlg?.let { s.bindText(13, it) } ?: s.bindNull(13)
        s.bindLong(14, if (task.autoUpload) 1L else 0L)
        s.bindLong(15, if (task.deleteLocalAfterUpload) 1L else 0L)
        task.encryptTde1KeyId?.let { s.bindText(16, it) } ?: s.bindNull(16)
        s.bindLong(17, if (task.directPipeToTelegram) 1L else 0L)
        s.bindLong(18, if (task.allowLan) 1L else 0L)
        s.bindText(19, task.folderTemplate)
        s.bindLong(20, if (task.sortByMime) 1L else 0L)
        task.targetParentId?.let { s.bindBlob(21, Uuids.toBytes(it)) } ?: s.bindNull(21)
        s.bindLong(22, task.speedLimitBps)
        s.bindText(23, task.state.name.lowercase(Locale.ROOT))
        task.errorMessage?.let { s.bindText(24, it) } ?: s.bindNull(24)
        s.bindLong(25, task.createdAtMs)
        s.bindLong(26, task.updatedAtMs)
        s.step()
    }
}

suspend fun VaultDatabase.listDownloadTasks(kindFilter: DownloadTaskKind? = null): List<DownloadTaskItem> = withRead { conn ->
    val sql = if (kindFilter == null) {
        """
        SELECT id, kind, source_uri, target_file_name, local_path, total_bytes, done_bytes, connections,
               supports_ranges, etag, last_modified, expected_checksum, checksum_alg, auto_upload,
               delete_local_after, encrypt_tde1_key_id, direct_pipe, allow_lan, folder_template,
               sort_by_mime, target_parent_id, speed_limit_bps, state, error_message, created_at_ms, updated_at_ms
        FROM download_tasks ORDER BY created_at_ms DESC
        """.trimIndent()
    } else {
        """
        SELECT id, kind, source_uri, target_file_name, local_path, total_bytes, done_bytes, connections,
               supports_ranges, etag, last_modified, expected_checksum, checksum_alg, auto_upload,
               delete_local_after, encrypt_tde1_key_id, direct_pipe, allow_lan, folder_template,
               sort_by_mime, target_parent_id, speed_limit_bps, state, error_message, created_at_ms, updated_at_ms
        FROM download_tasks WHERE kind = ? ORDER BY created_at_ms DESC
        """.trimIndent()
    }
    val out = ArrayList<DownloadTaskItem>()
    conn.prepare(sql).use { s ->
        if (kindFilter != null) s.bindText(1, kindFilter.name.lowercase(Locale.ROOT))
        while (s.step()) {
            out.add(
                DownloadTaskItem(
                    id = s.getText(0),
                    kind = runCatching { DownloadTaskKind.valueOf(s.getText(1).uppercase(Locale.ROOT)) }.getOrDefault(DownloadTaskKind.HTTP),
                    sourceUri = s.getText(2),
                    targetFileName = s.getText(3),
                    localPath = s.getText(4),
                    totalBytes = s.getLong(5),
                    doneBytes = s.getLong(6),
                    connections = s.getLong(7).toInt(),
                    supportsRanges = s.getLong(8) != 0L,
                    etag = if (s.isNull(9)) null else s.getText(9),
                    lastModified = if (s.isNull(10)) null else s.getText(10),
                    expectedChecksum = if (s.isNull(11)) null else s.getText(11),
                    checksumAlg = if (s.isNull(12)) null else s.getText(12),
                    autoUpload = s.getLong(13) != 0L,
                    deleteLocalAfterUpload = s.getLong(14) != 0L,
                    encryptTde1KeyId = if (s.isNull(15)) null else s.getText(15),
                    directPipeToTelegram = s.getLong(16) != 0L,
                    allowLan = s.getLong(17) != 0L,
                    folderTemplate = s.getText(18),
                    sortByMime = s.getLong(19) != 0L,
                    targetParentId = if (s.isNull(20)) null else Uuids.fromBytes(s.getBlob(20)),
                    speedLimitBps = s.getLong(21),
                    state = runCatching { DownloadTaskState.valueOf(s.getText(22).uppercase(Locale.ROOT)) }.getOrDefault(DownloadTaskState.QUEUED),
                    errorMessage = if (s.isNull(23)) null else s.getText(23),
                    createdAtMs = s.getLong(24),
                    updatedAtMs = s.getLong(25),
                ),
            )
        }
    }
    out
}

suspend fun VaultDatabase.replaceDownloadSegments(taskId: String, segments: List<DownloadSegmentRecord>) = inTransaction { conn ->
    conn.prepare("DELETE FROM download_segments WHERE task_id = ?").use { s ->
        s.bindText(1, taskId)
        s.step()
    }
    for (seg in segments) {
        conn.prepare(
            """
            INSERT INTO download_segments(task_id, segment_index, start_offset, end_inclusive, downloaded_offset, completed)
            VALUES (?, ?, ?, ?, ?, ?)
            """.trimIndent(),
        ).use { s ->
            s.bindText(1, taskId)
            s.bindLong(2, seg.segmentIndex.toLong())
            s.bindLong(3, seg.startOffset)
            s.bindLong(4, seg.endInclusive)
            s.bindLong(5, seg.downloadedOffset)
            s.bindLong(6, if (seg.completed) 1L else 0L)
            s.step()
        }
    }
}

suspend fun VaultDatabase.loadDownloadSegments(taskId: String): List<DownloadSegmentRecord> = withRead { conn ->
    val out = ArrayList<DownloadSegmentRecord>()
    conn.prepare(
        "SELECT task_id, segment_index, start_offset, end_inclusive, downloaded_offset, completed FROM download_segments WHERE task_id = ? ORDER BY segment_index ASC",
    ).use { s ->
        s.bindText(1, taskId)
        while (s.step()) {
            out.add(
                DownloadSegmentRecord(
                    taskId = s.getText(0),
                    segmentIndex = s.getLong(1).toInt(),
                    startOffset = s.getLong(2),
                    endInclusive = s.getLong(3),
                    downloadedOffset = s.getLong(4),
                    completed = s.getLong(5) != 0L,
                ),
            )
        }
    }
    out
}

suspend fun VaultDatabase.upsertTorrent(item: TorrentItem, metainfoBlob: ByteArray? = null, pieceBitmask: ByteArray = ByteArray(0)) = inTransaction { conn ->
    conn.prepare(
        """
        INSERT INTO bt_torrents(
            id, info_hash_hex, name, magnet_or_source, metainfo_blob, is_private, sequential, auto_stop_seeding,
            max_peers, dl_limit_bps, ul_limit_bps, piece_length, total_pieces, piece_bitmask, total_bytes, done_bytes,
            state, auto_upload, delete_local_after, encrypt_tde1_key_id, folder_template, sort_by_mime, save_dir,
            error_message, created_at_ms, updated_at_ms
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        ON CONFLICT(id) DO UPDATE SET
            name = excluded.name,
            metainfo_blob = COALESCE(excluded.metainfo_blob, bt_torrents.metainfo_blob),
            piece_length = excluded.piece_length,
            total_pieces = excluded.total_pieces,
            piece_bitmask = excluded.piece_bitmask,
            total_bytes = excluded.total_bytes,
            done_bytes = excluded.done_bytes,
            state = excluded.state,
            sequential = excluded.sequential,
            auto_stop_seeding = excluded.auto_stop_seeding,
            error_message = excluded.error_message,
            updated_at_ms = excluded.updated_at_ms
        """.trimIndent(),
    ).use { s ->
        s.bindText(1, item.id)
        s.bindText(2, item.infoHashHex.lowercase(Locale.ROOT))
        s.bindText(3, item.name)
        s.bindText(4, item.magnetOrSource)
        if (metainfoBlob == null) s.bindNull(5) else s.bindBlob(5, metainfoBlob)
        s.bindLong(6, if (item.isPrivate) 1L else 0L)
        s.bindLong(7, if (item.sequential) 1L else 0L)
        s.bindLong(8, if (item.autoStopSeeding) 1L else 0L)
        s.bindLong(9, item.maxPeers.toLong())
        s.bindLong(10, item.dlLimitBps)
        s.bindLong(11, item.ulLimitBps)
        s.bindLong(12, item.pieceLength)
        s.bindLong(13, item.totalPieces.toLong())
        s.bindBlob(14, pieceBitmask)
        s.bindLong(15, item.totalBytes)
        s.bindLong(16, item.doneBytes)
        s.bindText(17, item.state.name.lowercase(Locale.ROOT))
        s.bindLong(18, if (item.autoUpload) 1L else 0L)
        s.bindLong(19, if (item.deleteLocalAfterUpload) 1L else 0L)
        item.encryptTde1KeyId?.let { s.bindText(20, it) } ?: s.bindNull(20)
        s.bindText(21, item.folderTemplate)
        s.bindLong(22, if (item.sortByMime) 1L else 0L)
        s.bindText(23, item.saveDir)
        item.errorMessage?.let { s.bindText(24, it) } ?: s.bindNull(24)
        s.bindLong(25, item.createdAtMs)
        s.bindLong(26, item.updatedAtMs)
        s.step()
    }
    for (f in item.files) {
        conn.prepare(
            """
            INSERT INTO bt_files(torrent_id, file_index, relative_path, size_bytes, offset_in_torrent, priority, bytes_done)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(torrent_id, file_index) DO UPDATE SET
                priority = excluded.priority,
                bytes_done = excluded.bytes_done
            """.trimIndent(),
        ).use { s ->
            s.bindText(1, item.id)
            s.bindLong(2, f.fileIndex.toLong())
            s.bindText(3, f.relativePath)
            s.bindLong(4, f.sizeBytes)
            s.bindLong(5, f.offsetInTorrent)
            s.bindText(6, f.priority.name.lowercase(Locale.ROOT))
            s.bindLong(7, f.bytesDone)
            s.step()
        }
    }
}

suspend fun VaultDatabase.listTorrents(): List<TorrentItem> = withRead { conn ->
    val filesByTorrent = HashMap<String, MutableList<TorrentFileItem>>()
    conn.prepare(
        "SELECT torrent_id, file_index, relative_path, size_bytes, offset_in_torrent, priority, bytes_done FROM bt_files ORDER BY file_index ASC",
    ).use { s ->
        while (s.step()) {
            val tid = s.getText(0)
            val list = filesByTorrent.getOrPut(tid) { ArrayList() }
            list.add(
                TorrentFileItem(
                    torrentId = tid,
                    fileIndex = s.getLong(1).toInt(),
                    relativePath = s.getText(2),
                    sizeBytes = s.getLong(3),
                    offsetInTorrent = s.getLong(4),
                    priority = runCatching { TorrentFilePriority.valueOf(s.getText(5).uppercase(Locale.ROOT)) }.getOrDefault(TorrentFilePriority.NORMAL),
                    bytesDone = s.getLong(6),
                ),
            )
        }
    }
    val out = ArrayList<TorrentItem>()
    conn.prepare(
        """
        SELECT id, info_hash_hex, name, magnet_or_source, is_private, sequential, auto_stop_seeding,
               max_peers, dl_limit_bps, ul_limit_bps, piece_length, total_pieces, piece_bitmask,
               total_bytes, done_bytes, state, auto_upload, delete_local_after, encrypt_tde1_key_id,
               folder_template, sort_by_mime, save_dir, error_message, created_at_ms, updated_at_ms
        FROM bt_torrents ORDER BY created_at_ms DESC
        """.trimIndent(),
    ).use { s ->
        while (s.step()) {
            val tid = s.getText(0)
            val bitmask = s.getBlob(12)
            var donePieces = 0
            for (b in bitmask) donePieces += Integer.bitCount(b.toInt() and 0xFF)
            out.add(
                TorrentItem(
                    id = tid,
                    infoHashHex = s.getText(1),
                    name = s.getText(2),
                    magnetOrSource = s.getText(3),
                    isPrivate = s.getLong(4) != 0L,
                    sequential = s.getLong(5) != 0L,
                    autoStopSeeding = s.getLong(6) != 0L,
                    maxPeers = s.getLong(7).toInt(),
                    dlLimitBps = s.getLong(8),
                    ulLimitBps = s.getLong(9),
                    pieceLength = s.getLong(10),
                    totalPieces = s.getLong(11).toInt(),
                    completedPieces = donePieces,
                    totalBytes = s.getLong(13),
                    doneBytes = s.getLong(14),
                    state = runCatching { DownloadTaskState.valueOf(s.getText(15).uppercase(Locale.ROOT)) }.getOrDefault(DownloadTaskState.QUEUED),
                    autoUpload = s.getLong(16) != 0L,
                    deleteLocalAfterUpload = s.getLong(17) != 0L,
                    encryptTde1KeyId = if (s.isNull(18)) null else s.getText(18),
                    folderTemplate = s.getText(19),
                    sortByMime = s.getLong(20) != 0L,
                    saveDir = s.getText(21),
                    errorMessage = if (s.isNull(22)) null else s.getText(22),
                    createdAtMs = s.getLong(23),
                    updatedAtMs = s.getLong(24),
                    files = filesByTorrent[tid].orEmpty(),
                ),
            )
        }
    }
    out
}

suspend fun VaultDatabase.updateTorrentFilePriority(torrentId: String, fileIndex: Int, priority: TorrentFilePriority) = inTransaction { conn ->
    conn.prepare("UPDATE bt_files SET priority = ? WHERE torrent_id = ? AND file_index = ?").use { s ->
        s.bindText(1, priority.name.lowercase(Locale.ROOT))
        s.bindText(2, torrentId)
        s.bindLong(3, fileIndex.toLong())
        s.step()
    }
}

suspend fun VaultDatabase.loadTorrentBitmask(torrentId: String): ByteArray = withRead { conn ->
    conn.prepare("SELECT piece_bitmask FROM bt_torrents WHERE id = ?").use { s ->
        s.bindText(1, torrentId)
        if (s.step() && !s.isNull(0)) s.getBlob(0) else ByteArray(0)
    }
}

suspend fun VaultDatabase.loadTorrentMetainfo(torrentId: String): ByteArray? = withRead { conn ->
    conn.prepare("SELECT metainfo_blob FROM bt_torrents WHERE id = ?").use { s ->
        s.bindText(1, torrentId)
        if (s.step() && !s.isNull(0)) s.getBlob(0) else null
    }
}

suspend fun VaultDatabase.saveDriveEncryptionKey(
    item: DriveEncryptionKeyItem,
    rawContentKey: ByteArray,
    sealer: SecretSealer,
) = inTransaction { conn ->
    require(rawContentKey.size == 32) { "TDE1 content key must be 32 bytes" }
    if (item.isActiveForNewUploads) {
        conn.execSQL("UPDATE drive_encryption_keys SET is_active = 0")
    }
    val sealed = sealer.seal(rawContentKey, sealer.aad("drive_encryption_keys", "wrapped_key_sealed", item.keyId))
    conn.prepare(
        """
        INSERT INTO drive_encryption_keys(
            key_id, label, channel_id, format_version, wrapped_key_sealed, hint, kdf_iterations,
            has_backup, backup_message_id, is_active, created_at_ms
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        ON CONFLICT(key_id) DO UPDATE SET
            label = excluded.label,
            channel_id = excluded.channel_id,
            hint = excluded.hint,
            has_backup = excluded.has_backup,
            backup_message_id = excluded.backup_message_id,
            is_active = excluded.is_active
        """.trimIndent(),
    ).use { s ->
        s.bindText(1, item.keyId)
        s.bindText(2, item.label)
        item.channelId?.let { s.bindLong(3, it) } ?: s.bindNull(3)
        s.bindLong(4, item.formatVersion.toLong())
        s.bindBlob(5, sealed)
        s.bindText(6, item.hint)
        s.bindLong(7, item.kdfIterations.toLong())
        s.bindLong(8, if (item.hasBackupInChannel) 1L else 0L)
        item.backupMessageId?.let { s.bindLong(9, it.toLong()) } ?: s.bindNull(9)
        s.bindLong(10, if (item.isActiveForNewUploads) 1L else 0L)
        s.bindLong(11, item.createdAtMs)
        s.step()
    }
}

suspend fun VaultDatabase.listDriveEncryptionKeys(): List<DriveEncryptionKeyItem> = withRead { conn ->
    val out = ArrayList<DriveEncryptionKeyItem>()
    conn.prepare(
        """
        SELECT key_id, label, channel_id, format_version, hint, kdf_iterations, has_backup, backup_message_id, is_active, created_at_ms
        FROM drive_encryption_keys ORDER BY created_at_ms DESC
        """.trimIndent(),
    ).use { s ->
        while (s.step()) {
            out.add(
                DriveEncryptionKeyItem(
                    keyId = s.getText(0),
                    label = s.getText(1),
                    channelId = if (s.isNull(2)) null else s.getLong(2),
                    formatVersion = s.getLong(3).toInt(),
                    hint = s.getText(4),
                    kdfIterations = s.getLong(5).toInt(),
                    hasBackupInChannel = s.getLong(6) != 0L,
                    backupMessageId = if (s.isNull(7)) null else s.getLong(7).toInt(),
                    isActiveForNewUploads = s.getLong(8) != 0L,
                    createdAtMs = s.getLong(9),
                ),
            )
        }
    }
    out
}

suspend fun VaultDatabase.loadDriveEncryptionKeyBytes(keyId: String, sealer: SecretSealer): ByteArray? = withRead { conn ->
    conn.prepare("SELECT wrapped_key_sealed FROM drive_encryption_keys WHERE key_id = ?").use { s ->
        s.bindText(1, keyId)
        if (!s.step() || s.isNull(0)) return@use null
        sealer.unseal(s.getBlob(0), sealer.aad("drive_encryption_keys", "wrapped_key_sealed", keyId))
    }
}

suspend fun VaultDatabase.setActiveDriveEncryptionKey(keyId: String?) = inTransaction { conn ->
    conn.execSQL("UPDATE drive_encryption_keys SET is_active = 0")
    if (keyId != null) {
        conn.prepare("UPDATE drive_encryption_keys SET is_active = 1 WHERE key_id = ?").use { s ->
            s.bindText(1, keyId)
            s.step()
        }
    }
}

suspend fun VaultDatabase.upsertChannelScanCursor(cursor: ChannelScanCursorState) = inTransaction { conn ->
    conn.prepare(
        """
        INSERT INTO channel_scan_cursors(channel_id, last_message_id, oldest_message_id, scanned_count, found_count, is_complete, updated_at_ms)
        VALUES (?, ?, ?, ?, ?, ?, ?)
        ON CONFLICT(channel_id) DO UPDATE SET
            last_message_id = excluded.last_message_id,
            oldest_message_id = excluded.oldest_message_id,
            scanned_count = excluded.scanned_count,
            found_count = excluded.found_count,
            is_complete = excluded.is_complete,
            updated_at_ms = excluded.updated_at_ms
        """.trimIndent(),
    ).use { s ->
        s.bindLong(1, cursor.channelId)
        s.bindLong(2, cursor.lastMessageId.toLong())
        s.bindLong(3, cursor.oldestMessageId.toLong())
        s.bindLong(4, cursor.scannedCount)
        s.bindLong(5, cursor.foundCount)
        s.bindLong(6, if (cursor.isComplete) 1L else 0L)
        s.bindLong(7, cursor.updatedAtMs)
        s.step()
    }
}

suspend fun VaultDatabase.loadChannelScanCursor(channelId: Long): ChannelScanCursorState? = withRead { conn ->
    conn.prepare(
        "SELECT channel_id, last_message_id, oldest_message_id, scanned_count, found_count, is_complete, updated_at_ms FROM channel_scan_cursors WHERE channel_id = ?",
    ).use { s ->
        s.bindLong(1, channelId)
        if (!s.step()) return@use null
        ChannelScanCursorState(
            channelId = s.getLong(0),
            lastMessageId = s.getLong(1).toInt(),
            oldestMessageId = s.getLong(2).toInt(),
            scannedCount = s.getLong(3),
            foundCount = s.getLong(4),
            isComplete = s.getLong(5) != 0L,
            updatedAtMs = s.getLong(6),
        )
    }
}

suspend fun VaultDatabase.hasPartChannelMessage(channelId: Long, messageId: Int): Boolean = withRead { conn ->
    conn.prepare("SELECT 1 FROM file_parts WHERE channel_id = ? AND message_id = ? LIMIT 1").use { s ->
        s.bindLong(1, channelId)
        s.bindLong(2, messageId.toLong())
        s.step()
    }
}
