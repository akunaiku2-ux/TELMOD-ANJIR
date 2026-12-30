/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.importer

/**
 * Ngelola staging impor Teldrive (.sql/.jsonl) ke SQLite sementara dengan FK dimatiin dulu, ngecek baris yatim/duplikat pesan/parity byte, bangun ulang FTS5, baru dipromosiin setelah backup DB lama.
 */

import androidx.sqlite.SQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import vaultline.db.SecretSealer
import vaultline.db.VaultDatabase
import vaultline.model.FileNames
import vaultline.model.ImportReport
import vaultline.model.ImportVerdict
import vaultline.model.Uuids
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.security.DigestInputStream
import java.security.MessageDigest
import java.time.Instant
import java.time.OffsetDateTime
import java.util.Locale

class TeldriveImporter(
    private val driver: SQLiteDriver,
    private val sealer: SecretSealer,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    private val json = Json { ignoreUnknownKeys = true }

    private val ignoredTables = setOf(
        "sessions", "api_keys", "upload_sessions", "upload_parts", "uploads",
        "audit_events", "idempotency_keys", "telegram_login_flows",
        "river_job", "river_leader", "river_migration", "river_queue", "river_client", "river_client_queue",
    )

    suspend fun importPlainDump(
        sourceFile: File,
        stagingDbFile: File,
        targetDbFile: File,
        backupDir: File,
        selectedUserId: Long? = null,
        promoteOnPass: Boolean = true,
    ): ImportReport = withContext(Dispatchers.IO) {
        val startMs = clockMs()
        if (stagingDbFile.exists()) stagingDbFile.delete()
        val stagingDb = VaultDatabase(driver, stagingDbFile, backupDir, sealer, clockMs)
        stagingDb.open()

        val md = MessageDigest.getInstance("SHA-256")
        val warnings = ArrayList<String>()
        val errors = ArrayList<String>()
        val botsSkipped = ArrayList<String>()
        val seenIgnored = LinkedHashSet<String>()
        val userIdsFound = LinkedHashSet<Long>()
        val encryptedIdsSample = ArrayList<String>()

        var sourceFormat = "unknown"
        var channelsSrc = 0L
        var foldersSrc = 0L
        var filesSrc = 0L
        var partsSrc = 0L
        var bytesSrc = 0L
        var encryptedRows = 0L
        var partsMissingSize = 0L
        var duplicateMessages = 0L
        var detectedV1PartsColumn = false

        val stagedChannels = ArrayList<Map<String, String?>>()
        val stagedFiles = ArrayList<Map<String, String?>>()
        val stagedParts = ArrayList<Map<String, String?>>()
        val bookmarkedIds = HashSet<String>()
        val viewStates = HashMap<String, Pair<Long, Long>>()
        val stagedShares = ArrayList<Map<String, String?>>()

        try {
            DigestInputStream(BufferedInputStream(FileInputStream(sourceFile), 64 * 1024), md).use { din ->
                val lowerName = sourceFile.name.lowercase(Locale.ROOT)
                if (lowerName.endsWith(".jsonl")) {
                    sourceFormat = "jsonl"
                    parseJsonl(BufferedInputStream(din, 64 * 1024)) { table, map ->
                        when (table) {
                            "users" -> map["user_id"]?.toLongOrNull()?.let { userIdsFound.add(it) }
                            "bots" -> botsSkipped.add(map["username"] ?: "unknown_bot")
                            "channels" -> stagedChannels.add(map)
                            "files" -> {
                                if (map.containsKey("parts")) detectedV1PartsColumn = true
                                stagedFiles.add(map)
                            }
                            "file_parts" -> stagedParts.add(map)
                            "file_bookmarks" -> normalizeUuid(map["file_id"])?.let { bookmarkedIds.add(it) }
                            "file_view_states" -> parseViewState(map, viewStates, warnings)
                            "file_shares" -> stagedShares.add(map)
                            else -> if (table in ignoredTables) seenIgnored.add(table)
                        }
                    }
                } else {
                    sourceFormat = PgDumpCopyParser.parseStream(din) { row ->
                        val map = row.columns.zip(row.values).toMap()
                        when (row.table) {
                            "users" -> map["user_id"]?.toLongOrNull()?.let { userIdsFound.add(it) }
                            "bots" -> botsSkipped.add(map["username"] ?: "unknown_bot")
                            "channels" -> stagedChannels.add(map)
                            "files" -> {
                                if (map.containsKey("parts")) detectedV1PartsColumn = true
                                stagedFiles.add(map)
                            }
                            "file_parts" -> stagedParts.add(map)
                            "file_bookmarks" -> normalizeUuid(map["file_id"])?.let { bookmarkedIds.add(it) }
                            "file_view_states" -> parseViewState(map, viewStates, warnings)
                            "file_shares" -> stagedShares.add(map)
                            else -> if (row.table in ignoredTables) seenIgnored.add(row.table)
                        }
                    }
                }
            }

            if (detectedV1PartsColumn) {
                errors.add("Detected teldrive v1 schema (files.parts JSON). Migrate to v2.0.21 first.")
            }
            if (userIdsFound.size > 1 && selectedUserId == null) {
                errors.add("Multiple user accounts found in dump; select one user_id to import.")
            }
            val effectiveUserId = selectedUserId ?: userIdsFound.firstOrNull()

            var channelsImported = 0L
            var foldersImported = 0L
            var filesImported = 0L
            var partsImported = 0L
            var bytesImported = 0L
            var orphanParts = 0L
            var filesWithPartGaps = 0L
            var zeroBasedNormalizedFiles = 0L
            var sawZeroBased = false
            var sawOneBased = false
            val seenChannelMsg = HashSet<Pair<Long, Int>>()
            val importedFileIds = HashSet<String>()
            val allBoundChannelIds = LinkedHashSet<Long>()

            stagingDb.inTransaction { conn ->
                if (effectiveUserId != null) {
                    conn.prepare("UPDATE account_profile SET tg_user_id = ?, read_only_mode = 0, updated_at_ms = ? WHERE id = 'default'").use { s ->
                        s.bindLong(1, effectiveUserId)
                        s.bindLong(2, clockMs())
                        s.step()
                    }
                }
                val importedChannelIds = LinkedHashSet<Long>()
                val channelMetaById = LinkedHashMap<Long, Pair<String, Boolean>>()
                for (ch in stagedChannels) {
                    val uid = ch["user_id"]?.toLongOrNull()
                    if (effectiveUserId != null && uid != null && uid != effectiveUserId) continue
                    val cid = ch["channel_id"]?.toLongOrNull() ?: continue
                    channelsSrc++
                    val rawTitle = (ch["name"] ?: ch["title"])?.trim().orEmpty()
                    val selectedRaw = parseBool(ch["selected"])
                    val prev = channelMetaById[cid]
                    if (prev == null) {
                        channelMetaById[cid] = (rawTitle.ifEmpty { "Channel $cid" }) to selectedRaw
                    } else {
                        val mergedTitle = if (prev.first == "Channel $cid" && rawTitle.isNotEmpty()) rawTitle else prev.first
                        channelMetaById[cid] = mergedTitle to (prev.second || selectedRaw)
                    }
                }
                var preferredSelectedChannelId: Long? = null
                for ((cid, meta) in channelMetaById) {
                    val (title, selectedRaw) = meta
                    if (selectedRaw && preferredSelectedChannelId == null) {
                        preferredSelectedChannelId = cid
                    }
                    conn.prepare(
                        """
                        INSERT OR IGNORE INTO channels(channel_id, title, is_selected, created_at_ms, updated_at_ms)
                        VALUES (?, ?, 0, ?, ?)
                        """.trimIndent(),
                    ).use { s ->
                        s.bindLong(1, cid)
                        s.bindText(2, title)
                        s.bindLong(3, clockMs())
                        s.bindLong(4, clockMs())
                        s.step()
                    }
                    importedChannelIds.add(cid)
                    channelsImported++
                }
                val partChannelIds = LinkedHashSet<Long>()

                // Build valid ID map and topologically sort folders so parent rows are always inserted
                // before children. (Note: PRAGMA foreign_keys = OFF is a no-op inside a SQLite transaction.)
                val filteredFiles = stagedFiles.filter { row ->
                    val uid = row["user_id"]?.toLongOrNull()
                    effectiveUserId == null || uid == null || uid == effectiveUserId
                }
                val parsedRows = ArrayList<Triple<String, ByteArray, Map<String, String?>>>(filteredFiles.size)
                val validFileIds = HashSet<String>(filteredFiles.size * 2)
                for (row in filteredFiles) {
                    val rawId = row["id"]?.trim()?.takeIf { it.isNotEmpty() } ?: continue
                    val idBytes = runCatching { Uuids.toBytes(rawId) }.getOrNull() ?: continue
                    val normId = Uuids.fromBytes(idBytes).lowercase(Locale.ROOT)
                    if (validFileIds.add(normId)) {
                        parsedRows.add(Triple(normId, idBytes, row))
                    }
                }
                val byId = parsedRows.associateBy { it.first }
                val ordered = ArrayList<Triple<String, ByteArray, Map<String, String?>>>(parsedRows.size)
                val visited = HashSet<String>(parsedRows.size * 2)
                val visiting = HashSet<String>()
                fun visit(entry: Triple<String, ByteArray, Map<String, String?>>) {
                    val id = entry.first
                    if (id in visited || !visiting.add(id)) return
                    val parentId = normalizeUuid(entry.third["parent_id"])
                    if (parentId != null && parentId != id) {
                        byId[parentId]?.let { visit(it) }
                    }
                    visiting.remove(id)
                    if (visited.add(id)) ordered.add(entry)
                }
                // Visit folders first so hierarchy stays clean, then regular files.
                for (entry in parsedRows) {
                    if ((entry.third["kind"] ?: "file").lowercase(Locale.ROOT) == "folder") visit(entry)
                }
                for (entry in parsedRows) {
                    visit(entry)
                }

                // Track rows already inserted so missing, self-referencing, or cyclic parent_id links
                // are cleanly detached to root, and colliding active filenames are disambiguated
                // instead of being silently ignored by INSERT OR IGNORE (which caused FK 787 on file_parts).
                val insertedFileIds = HashSet<String>(ordered.size * 2)
                val activeNamesByParent = HashSet<Pair<String?, String>>(ordered.size * 2)
                var detachedOrphanParents = 0L
                var renamedCollisions = 0L
                for ((normId, idBytes, f) in ordered) {
                    val rawParent = normalizeUuid(f["parent_id"])
                    val safeParentStr = when {
                        rawParent == null -> null
                        rawParent == normId || rawParent !in insertedFileIds -> {
                            detachedOrphanParents++
                            null
                        }
                        else -> rawParent
                    }
                    val parentBytes = safeParentStr?.let { runCatching { Uuids.toBytes(it) }.getOrNull() }
                    val kind = if ((f["kind"] ?: "file").lowercase(Locale.ROOT) == "folder") "folder" else "file"
                    val rawName = f["name"] ?: "unnamed"
                    val mime = f["mime_type"] ?: "application/octet-stream"
                    val category = FileNames.inferCategory(mime, rawName).name.lowercase(Locale.ROOT)
                    val size = if (kind == "folder") 0L else (f["size"]?.toLongOrNull() ?: 0L)
                    val encrypted = parseBool(f["encryption"])
                    if (encrypted) {
                        encryptedRows++
                        if (encryptedIdsSample.size < 20) encryptedIdsSample.add(normId)
                    }
                    val status = when ((f["status"] ?: "active").lowercase(Locale.ROOT)) {
                        "trashed" -> "trashed"
                        "deletion_pending" -> "deletion_pending"
                        else -> "active"
                    }
                    val name = if (status == "active") {
                        var candidate = rawName
                        if ((safeParentStr to candidate) in activeNamesByParent) {
                            renamedCollisions++
                            val dot = rawName.lastIndexOf('.')
                            val base = if (dot > 0) rawName.substring(0, dot) else rawName
                            val ext = if (dot > 0) rawName.substring(dot) else ""
                            var attempt = 1
                            candidate = "$base (${normId.take(6)})$ext"
                            while ((safeParentStr to candidate) in activeNamesByParent) {
                                attempt++
                                candidate = "$base (${normId.take(6)}-$attempt)$ext"
                            }
                        }
                        activeNamesByParent.add(safeParentStr to candidate)
                        candidate
                    } else {
                        rawName
                    }
                    val rawAlg = f["hash_algorithm"]?.lowercase(Locale.ROOT)
                    val normAlg = if (rawAlg == "blake3" || rawAlg == "blake3-tree") "blake3-tree" else rawAlg
                    val hashVal = f["hash_value"]
                    val updatedMs = parseTimestampMs(f["mod_time"] ?: f["updated_at"]) ?: clockMs()
                    val createdMs = parseTimestampMs(f["created_at"]) ?: updatedMs
                    val trashedMs = parseTimestampMs(f["deleted_at"])
                    val bookmarked = normId in bookmarkedIds
                    val (posMs, durMs) = if (category == "video" || category == "audio") {
                        viewStates[normId] ?: (0L to 0L)
                    } else 0L to 0L

                    if (kind == "folder") foldersSrc++ else {
                        filesSrc++
                        bytesSrc += size
                    }

                    conn.prepare(
                        """
                        INSERT OR IGNORE INTO files(id, parent_id, name, kind, mime_type, category, size_bytes, hash_alg, hash_value,
                            is_encrypted, status, trashed_at_ms, is_bookmarked, view_position_ms, view_duration_ms, updated_at_ms, created_at_ms)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """.trimIndent(),
                    ).use { s ->
                        s.bindBlob(1, idBytes)
                        if (parentBytes == null) s.bindNull(2) else s.bindBlob(2, parentBytes)
                        s.bindText(3, name)
                        s.bindText(4, kind)
                        s.bindText(5, mime)
                        s.bindText(6, category)
                        s.bindLong(7, size)
                        if (normAlg == null) s.bindNull(8) else s.bindText(8, normAlg)
                        if (hashVal == null) s.bindNull(9) else s.bindText(9, hashVal)
                        s.bindLong(10, if (encrypted) 1L else 0L)
                        s.bindText(11, status)
                        if (trashedMs == null) s.bindNull(12) else s.bindLong(12, trashedMs)
                        s.bindLong(13, if (bookmarked) 1L else 0L)
                        s.bindLong(14, posMs)
                        s.bindLong(15, durMs)
                        s.bindLong(16, updatedMs)
                        s.bindLong(17, createdMs)
                        s.step()
                    }
                    insertedFileIds.add(normId)
                    importedFileIds.add(normId)
                    if (kind == "folder") foldersImported++ else {
                        filesImported++
                        bytesImported += size
                    }
                }
                if (detachedOrphanParents > 0L) {
                    warnings.add("Detached $detachedOrphanParents item(s) with missing or cyclic parent folder to root.")
                }
                if (renamedCollisions > 0L) {
                    warnings.add("Disambiguated $renamedCollisions duplicate active filename(s) in the same folder.")
                }

                val minPartByFile = HashMap<String, Int>()
                val partsByFile = HashMap<String, MutableList<Int>>()
                for (p in stagedParts) {
                    val fid = normalizeUuid(p["file_id"]) ?: continue
                    val pno = p["part_no"]?.toIntOrNull() ?: continue
                    if (fid !in importedFileIds) continue
                    val curMin = minPartByFile[fid]
                    if (curMin == null || pno < curMin) minPartByFile[fid] = pno
                }
                for ((_, minPno) in minPartByFile) {
                    if (minPno == 0) {
                        sawZeroBased = true
                        zeroBasedNormalizedFiles++
                    } else if (minPno == 1) {
                        sawOneBased = true
                    }
                }
                if (zeroBasedNormalizedFiles > 0L) {
                    warnings.add("Normalized $zeroBasedNormalizedFiles file(s) from 0-based part_no to 1..N.")
                }

                val seenFilePart = HashSet<Pair<String, Int>>(stagedParts.size * 2)
                for (p in stagedParts) {
                    partsSrc++
                    val fileIdStr = normalizeUuid(p["file_id"]) ?: continue
                    if (fileIdStr !in importedFileIds) {
                        orphanParts++
                        continue
                    }
                    val fileIdBytes = runCatching { Uuids.toBytes(fileIdStr) }.getOrNull() ?: continue
                    val rawPartNo = p["part_no"]?.toIntOrNull() ?: continue
                    val minPartNo = minPartByFile[fileIdStr] ?: 1
                    val partNo = if (minPartNo == 0) rawPartNo + 1 else rawPartNo
                    val chId = p["channel_id"]?.toLongOrNull() ?: continue
                    val msgId = p["message_id"]?.toIntOrNull() ?: continue
                    if (!seenChannelMsg.add(chId to msgId) || !seenFilePart.add(fileIdStr to partNo)) {
                        duplicateMessages++
                        continue
                    }
                    partChannelIds.add(chId)
                    partsByFile.getOrPut(fileIdStr) { ArrayList() }.add(partNo)
                    val plainSize = p["plain_size"]?.toLongOrNull()
                    if (plainSize == null) partsMissingSize++
                    val storedSize = p["stored_size"]?.toLongOrNull()
                    val checksum = p["checksum"]
                    val salt = p["salt"]
                    val blockHashes = PgDumpCopyParser.decodeBytea(p["block_hashes"])

                    conn.prepare(
                        """
                        INSERT OR IGNORE INTO file_parts(file_id, part_no, channel_id, message_id, plain_size, stored_size, checksum, salt, block_hashes)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """.trimIndent(),
                    ).use { s ->
                        s.bindBlob(1, fileIdBytes)
                        s.bindLong(2, partNo.toLong())
                        s.bindLong(3, chId)
                        s.bindLong(4, msgId.toLong())
                        if (plainSize == null) s.bindNull(5) else s.bindLong(5, plainSize)
                        if (storedSize == null) s.bindNull(6) else s.bindLong(6, storedSize)
                        if (checksum == null) s.bindNull(7) else s.bindText(7, checksum)
                        if (salt == null) s.bindNull(8) else s.bindText(8, salt)
                        if (blockHashes == null) s.bindNull(9) else s.bindBlob(9, blockHashes)
                        s.step()
                    }
                    partsImported++
                }
                for ((fid, list) in partsByFile) {
                    val sorted = list.sorted()
                    val hasGap = sorted.withIndex().any { (idx, value) -> value != idx + 1 }
                    if (hasGap) {
                        filesWithPartGaps++
                        warnings.add("File $fid has non-contiguous part numbering after normalization: $sorted")
                    }
                }
                // Auto-register any channel referenced by imported file_parts when missing from the channels table.
                var autoRegisteredChannels = 0
                for (cid in partChannelIds) {
                    if (cid !in importedChannelIds) {
                        conn.prepare(
                            """
                            INSERT OR IGNORE INTO channels(channel_id, title, is_selected, created_at_ms, updated_at_ms)
                            VALUES (?, ?, 0, ?, ?)
                            """.trimIndent(),
                        ).use { s ->
                            s.bindLong(1, cid)
                            s.bindText(2, "Channel $cid")
                            s.bindLong(3, clockMs())
                            s.bindLong(4, clockMs())
                            s.step()
                        }
                        importedChannelIds.add(cid)
                        autoRegisteredChannels++
                    }
                }
                if (autoRegisteredChannels > 0) {
                    warnings.add("Registered $autoRegisteredChannels channel(s) referenced by file_parts that had no metadata row.")
                }
                val selectedChannelToMark = preferredSelectedChannelId ?: importedChannelIds.firstOrNull()
                if (selectedChannelToMark != null) {
                    conn.execSQL("UPDATE channels SET is_selected = 0 WHERE is_selected = 1")
                    conn.prepare("UPDATE channels SET is_selected = 1 WHERE channel_id = ?").use { s ->
                        s.bindLong(1, selectedChannelToMark)
                        s.step()
                    }
                }
                conn.execSQL(
                    """
                    UPDATE channels SET part_count_est = (
                        SELECT COUNT(*) FROM file_parts p WHERE p.channel_id = channels.channel_id
                    )
                    """.trimIndent(),
                )
                val boundChannelIdsFinal = importedChannelIds.toList()

                for (sh in stagedShares) {
                    if (sh["revoked_at"] != null) continue
                    val idBytes = sh["id"]?.trim()?.let { runCatching { Uuids.toBytes(it) }.getOrNull() } ?: continue
                    val fId = normalizeUuid(sh["file_id"]) ?: continue
                    if (fId !in importedFileIds) continue
                    if (!sh["password_hash"].isNullOrEmpty()) {
                        warnings.add("Share password hash omitted for share ${sh["id"]}")
                    }
                    conn.prepare(
                        """
                        INSERT OR IGNORE INTO file_shares(id, file_id, label, token_hash, expires_at_ms, created_at_ms)
                        VALUES (?, ?, ?, ?, ?, ?)
                        """.trimIndent(),
                    ).use { s ->
                        s.bindBlob(1, idBytes)
                        s.bindBlob(2, Uuids.toBytes(fId))
                        if (sh["label"] == null) s.bindNull(3) else s.bindText(3, sh["label"] ?: "")
                        if (sh["token_hash"] == null) s.bindNull(4) else s.bindText(4, sh["token_hash"] ?: "")
                        val exp = parseTimestampMs(sh["expires_at"])
                        if (exp == null) s.bindNull(5) else s.bindLong(5, exp)
                        s.bindLong(6, parseTimestampMs(sh["created_at"]) ?: clockMs())
                        s.step()
                    }
                }
                conn.execSQL("INSERT INTO files_fts(files_fts) VALUES('rebuild')")
                conn.execSQL("UPDATE account_profile SET read_only_mode = 0 WHERE id = 'default'")
                allBoundChannelIds.addAll(boundChannelIdsFinal)
            }

            if (encryptedRows > 0L) errors.add("Found $encryptedRows encrypted rows; import aborted.")
            if (orphanParts > 0L) errors.add("Found $orphanParts orphan parts.")
            if (duplicateMessages > 0L) {
                warnings.add("Skipped $duplicateMessages duplicate file_parts row(s) with repeated (channel_id, message_id) or (file_id, part_no).")
            }
            if (bytesSrc != bytesImported) errors.add("Byte mismatch: source=$bytesSrc imported=$bytesImported")
            if (filesSrc != filesImported || foldersSrc != foldersImported || (partsSrc - duplicateMessages) != partsImported) {
                errors.add("Row count mismatch between source and SQLite staging.")
            }
            if (partsMissingSize > 0L) {
                warnings.add("$partsMissingSize parts missing plain_size")
            }

            val verdict = when {
                errors.isNotEmpty() -> ImportVerdict.FAILED
                warnings.isNotEmpty() -> ImportVerdict.PASSED_WITH_WARNINGS
                else -> ImportVerdict.PASSED
            }

            stagingDb.close()
            if (verdict != ImportVerdict.FAILED && promoteOnPass) {
                if (targetDbFile.exists()) {
                    // Merge into existing DB so mtproto_sessions, tg_api_sealed, account_profile, bots, and proxies survive.
                    val targetDb = VaultDatabase(driver, targetDbFile, backupDir, sealer, clockMs)
                    targetDb.open()
                    try {
                        targetDb.mergeCatalogFrom(stagingDbFile, backupDir)
                    } finally {
                        targetDb.close()
                    }
                } else {
                    stagingDbFile.copyTo(targetDbFile, overwrite = true)
                }
                deleteSqliteArtifacts(stagingDbFile)
            }

            val shaHex = md.digest().joinToString("") { "%02x".format(it) }
            ImportReport(
                sourceSha256 = shaHex,
                sourceFormat = sourceFormat,
                userId = effectiveUserId,
                availableUserIds = userIdsFound.toList(),
                channelsSource = channelsSrc,
                channelsImported = channelsImported,
                foldersSource = foldersSrc,
                foldersImported = foldersImported,
                filesSource = filesSrc,
                filesImported = filesImported,
                partsSource = partsSrc,
                partsImported = partsImported,
                bytesSource = bytesSrc,
                bytesImported = bytesImported,
                encryptedRows = encryptedRows,
                encryptedIdsSample = encryptedIdsSample,
                partsMissingSize = partsMissingSize,
                orphanParts = orphanParts,
                filesWithPartGaps = filesWithPartGaps,
                sizeMismatchFiles = if (bytesSrc != bytesImported) 1L else 0L,
                duplicateMessages = duplicateMessages,
                botsSkipped = botsSkipped,
                ignoredTables = seenIgnored.sorted(),
                warnings = warnings,
                errors = errors,
                durationMs = (clockMs() - startMs).coerceAtLeast(1L),
                verdict = verdict,
                partNumberingDetected = when {
                    sawZeroBased && sawOneBased -> "mixed (normalized to 1-based)"
                    sawZeroBased -> "0-based (normalized to 1-based)"
                    else -> "1-based"
                },
                zeroBasedPartFilesNormalized = zeroBasedNormalizedFiles,
                boundChannelIds = allBoundChannelIds.toList(),
            )
        } catch (t: Throwable) {
            runCatching { stagingDb.close() }
            deleteSqliteArtifacts(stagingDbFile)
            val shaHex = md.digest().joinToString("") { "%02x".format(it) }
            val errDetail = "${t::class.simpleName}: ${t.message ?: "Import failed"}"
            ImportReport(
                sourceSha256 = shaHex,
                sourceFormat = sourceFormat,
                userId = selectedUserId,
                availableUserIds = userIdsFound.toList(),
                channelsSource = channelsSrc,
                channelsImported = 0L,
                foldersSource = foldersSrc,
                foldersImported = 0L,
                filesSource = filesSrc,
                filesImported = 0L,
                partsSource = partsSrc,
                partsImported = 0L,
                bytesSource = bytesSrc,
                bytesImported = 0L,
                encryptedRows = encryptedRows,
                encryptedIdsSample = encryptedIdsSample,
                partsMissingSize = partsMissingSize,
                orphanParts = 0L,
                filesWithPartGaps = 0L,
                sizeMismatchFiles = 0L,
                duplicateMessages = duplicateMessages,
                botsSkipped = botsSkipped,
                ignoredTables = seenIgnored.sorted(),
                warnings = warnings,
                errors = errors + errDetail,
                durationMs = (clockMs() - startMs).coerceAtLeast(1L),
                verdict = ImportVerdict.FAILED,
            )
        }
    }

    private fun parseJsonl(input: BufferedInputStream, onRow: (String, Map<String, String?>) -> Unit) {
        val reader = BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8))
        while (true) {
            val line = reader.readLine()?.trim() ?: break
            if (line.isEmpty()) continue
            val obj = json.parseToJsonElement(line).jsonObject
            val table = obj["table"]?.jsonPrimitive?.content?.lowercase(Locale.ROOT) ?: continue
            val rowObj = obj["row"]?.jsonObject ?: obj
            val map = rowObj.entries.associate { (k, v) ->
                k.lowercase(Locale.ROOT) to if (v.toString() == "null") null else v.jsonPrimitive.content
            }
            onRow(table, map)
        }
    }

    private fun parseViewState(
        map: Map<String, String?>,
        out: MutableMap<String, Pair<Long, Long>>,
        warnings: MutableList<String>,
    ) {
        val fid = normalizeUuid(map["file_id"]) ?: return
        val raw = map["position"] ?: return
        val asLong = raw.toLongOrNull()
        if (asLong != null) {
            out[fid] = asLong to 0L
            return
        }
        runCatching {
            val obj = json.parseToJsonElement(raw).jsonObject
            val pos = obj["position"]?.jsonPrimitive?.longOrNull
                ?: obj["position_ms"]?.jsonPrimitive?.longOrNull
                ?: 0L
            val dur = obj["duration"]?.jsonPrimitive?.longOrNull
                ?: obj["duration_ms"]?.jsonPrimitive?.longOrNull
                ?: 0L
            val knownKeys = setOf("position", "position_ms", "duration", "duration_ms")
            val unknown = obj.keys - knownKeys
            if (unknown.isNotEmpty()) warnings.add("Unknown view_state keys: $unknown")
            out[fid] = pos to dur
        }.onFailure {
            warnings.add("Unrecognized view_state format for $fid")
        }
    }

    private fun normalizeUuid(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching { Uuids.fromBytes(Uuids.toBytes(trimmed)).lowercase(Locale.ROOT) }
            .getOrElse { trimmed.lowercase(Locale.ROOT) }
    }

    private fun parseBool(raw: String?): Boolean =
        raw != null && (raw == "t" || raw.equals("true", ignoreCase = true) || raw == "1")

    private fun parseTimestampMs(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        raw.toLongOrNull()?.let { return it }
        var normalized = raw.trim().replace(' ', 'T')
        // PostgreSQL often outputs short offsets like "+00" or "+07"; Java OffsetDateTime expects "+00:00".
        if (normalized.matches(Regex(""".*[+-]\d{2}$"""))) {
            normalized += ":00"
        }
        return runCatching { Instant.parse(normalized).toEpochMilli() }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(normalized).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching { java.time.LocalDateTime.parse(normalized).toInstant(java.time.ZoneOffset.UTC).toEpochMilli() }.getOrNull()
    }

    private fun deleteSqliteArtifacts(dbFile: File) {
        runCatching { if (dbFile.exists()) dbFile.delete() }
        runCatching { File("${dbFile.absolutePath}-wal").takeIf { it.exists() }?.delete() }
        runCatching { File("${dbFile.absolutePath}-shm").takeIf { it.exists() }?.delete() }
    }
}
