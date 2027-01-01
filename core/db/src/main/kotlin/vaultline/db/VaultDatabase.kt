/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.db

/**
 * Inti penyimpanan SQLite WAL Vaultline: dispatcher 1-writer/3-reader, penyegelan session AAD, FTS5 trigram, CRUD katalog, cache LRU per kategori, pause transfer saat ganti akun, dan metadata viewer PDF/media.
 */

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.execSQL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import vaultline.model.AppSettingsSnapshot
import vaultline.model.BackupRule
import vaultline.model.BotItem
import vaultline.model.BotPreset
import vaultline.model.BotStatus
import vaultline.model.CacheCategory
import vaultline.model.CacheStats
import vaultline.model.CategoryStorageStat
import vaultline.model.ChannelItem
import vaultline.model.FileCategory
import vaultline.model.FileDetail
import vaultline.model.FileItem
import vaultline.model.FilePartRecord
import vaultline.model.FileStatus
import vaultline.model.JobState
import vaultline.model.Page
import vaultline.model.PauseReason
import vaultline.model.PendingDeleteItem
import vaultline.model.ProxyItem
import vaultline.model.ProxyKind
import vaultline.model.Redactor
import vaultline.model.SearchFilter
import vaultline.model.SelfCheckItem
import vaultline.model.SelfCheckStatus
import vaultline.model.ShareItem
import vaultline.model.SortDirection
import vaultline.model.NaturalNameComparator
import vaultline.model.SortField
import vaultline.model.SortSpec
import vaultline.model.StorageSummary
import vaultline.model.SyncOutboxItem
import vaultline.model.SyncStatus
import vaultline.model.TransferJob
import vaultline.model.TransferKind
import vaultline.model.Uuids
import java.io.File
import java.util.Locale

data class MergeCatalogOutcome(
    val sourceUserId: Long? = null,
    val activeUserId: Long? = null,
    val sourceAccountMismatch: Boolean = false,
    val boundChannelIds: List<Long> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class VaultDatabase(
    private val driver: SQLiteDriver,
    val dbFile: File,
    private val backupDir: File,
    private val sealer: SecretSealer,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    private val writeDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val readDispatcher = Dispatchers.IO.limitedParallelism(3)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Volatile
    private var writeConn: SQLiteConnection? = null

    @Volatile
    var openedReadOnlyBecauseNewerSchema: Boolean = false
        private set

    @Volatile
    var sqliteVersion: String = "unknown"
        private set

    suspend fun open(): MigrationOutcome = withContext(writeDispatcher) {
        dbFile.parentFile?.mkdirs()
        val conn = driver.open(dbFile.absolutePath)
        configurePragmas(conn)
        sqliteVersion = querySingleText(conn, "SELECT sqlite_version()") ?: "unknown"
        val outcome = VaultMigrations.migrate(conn, dbFile, backupDir, clockMs())
        if (outcome is MigrationOutcome.NewerSchemaReadOnly) {
            openedReadOnlyBecauseNewerSchema = true
        } else {
            ensureSingletonRows(conn)
        }
        writeConn = conn
        outcome
    }

    suspend fun close() = withContext(writeDispatcher) {
        writeConn?.let { conn ->
            runCatching { conn.execSQL("PRAGMA wal_checkpoint(TRUNCATE)") }
            runCatching { conn.close() }
        }
        writeConn = null
    }

    suspend fun <T> withRead(block: (SQLiteConnection) -> T): T = withContext(readDispatcher) {
        val conn = driver.open(dbFile.absolutePath)
        try {
            conn.execSQL("PRAGMA busy_timeout = 5000")
            conn.execSQL("PRAGMA foreign_keys = ON")
            block(conn)
        } finally {
            conn.close()
        }
    }

    suspend fun <T> withWrite(block: (SQLiteConnection) -> T): T = withContext(writeDispatcher) {
        val conn = checkNotNull(writeConn) { "Database is not open" }
        block(conn)
    }

    suspend fun <T> inTransaction(block: (SQLiteConnection) -> T): T = withWrite { conn ->
        conn.execSQL("BEGIN IMMEDIATE")
        try {
            val result = block(conn)
            conn.execSQL("COMMIT")
            result
        } catch (t: Throwable) {
            runCatching { conn.execSQL("ROLLBACK") }
            throw t
        }
    }

    private fun configurePragmas(conn: SQLiteConnection) {
        conn.execSQL("PRAGMA journal_mode = WAL")
        conn.execSQL("PRAGMA synchronous = NORMAL")
        conn.execSQL("PRAGMA foreign_keys = ON")
        conn.execSQL("PRAGMA busy_timeout = 5000")
        conn.execSQL("PRAGMA secure_delete = ON")
    }

    private fun ensureSingletonRows(conn: SQLiteConnection) {
        val now = clockMs()
        conn.prepare(
            """
            INSERT OR IGNORE INTO account_profile(id, read_only_mode, updated_at_ms)
            VALUES ('default', 0, ?)
            """.trimIndent(),
        ).use {
            it.bindLong(1, now)
            it.step()
        }
        conn.execSQL("UPDATE account_profile SET read_only_mode = 0 WHERE id = 'default' AND read_only_mode != 0")
        conn.prepare(
            """
            INSERT OR IGNORE INTO sync_state(id, device_id, lamport_clock, ops_since_snapshot)
            VALUES (1, ?, 0, 0)
            """.trimIndent(),
        ).use {
            it.bindText(1, Uuids.randomString())
            it.step()
        }
    }

    private fun sessionPk(ownerKind: String, ownerId: Long, dcId: Int, isTestDc: Boolean): String =
        if (isTestDc) "$ownerKind:$ownerId:$dcId:test" else "$ownerKind:$ownerId:$dcId"

    suspend fun saveSession(
        ownerKind: String,
        ownerId: Long,
        dcId: Int,
        authKey: ByteArray,
        authKeyId: ByteArray,
        serverSalt: Long,
        timeOffsetMs: Long,
        isTestDc: Boolean = false,
    ) = inTransaction { conn ->
        val pk = sessionPk(ownerKind, ownerId, dcId, isTestDc)
        val sealed = sealer.seal(authKey, sealer.aad("mtproto_sessions", "auth_key_sealed", pk))
        conn.prepare(
            """
            INSERT INTO mtproto_sessions(owner_kind, owner_id, dc_id, is_test_dc, auth_key_sealed, auth_key_id, server_salt, time_offset_ms, updated_at_ms)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(owner_kind, owner_id, dc_id, is_test_dc) DO UPDATE SET
                auth_key_sealed = excluded.auth_key_sealed,
                auth_key_id = excluded.auth_key_id,
                server_salt = excluded.server_salt,
                time_offset_ms = excluded.time_offset_ms,
                updated_at_ms = excluded.updated_at_ms
            """.trimIndent(),
        ).use { s ->
            s.bindText(1, ownerKind)
            s.bindLong(2, ownerId)
            s.bindLong(3, dcId.toLong())
            s.bindLong(4, if (isTestDc) 1L else 0L)
            s.bindBlob(5, sealed)
            s.bindBlob(6, authKeyId)
            s.bindLong(7, serverSalt)
            s.bindLong(8, timeOffsetMs)
            s.bindLong(9, clockMs())
            s.step()
        }
    }

    suspend fun loadSession(ownerKind: String, ownerId: Long, dcId: Int, isTestDc: Boolean = false): SealedSessionRow? = withRead { conn ->
        conn.prepare(
            """
            SELECT auth_key_sealed, auth_key_id, server_salt, time_offset_ms
            FROM mtproto_sessions WHERE owner_kind = ? AND owner_id = ? AND dc_id = ? AND is_test_dc = ?
            """.trimIndent(),
        ).use { s ->
            s.bindText(1, ownerKind)
            s.bindLong(2, ownerId)
            s.bindLong(3, dcId.toLong())
            s.bindLong(4, if (isTestDc) 1L else 0L)
            if (!s.step()) return@use null
            val pk = sessionPk(ownerKind, ownerId, dcId, isTestDc)
            val authKey = sealer.unseal(s.getBlob(0), sealer.aad("mtproto_sessions", "auth_key_sealed", pk))
            SealedSessionRow(
                authKey = authKey,
                authKeyId = s.getBlob(1),
                serverSalt = s.getLong(2),
                timeOffsetMs = s.getLong(3),
            )
        }
    }

    suspend fun updateSessionSalt(ownerKind: String, ownerId: Long, dcId: Int, salt: Long, isTestDc: Boolean = false) = inTransaction { conn ->
        conn.prepare(
            "UPDATE mtproto_sessions SET server_salt = ?, updated_at_ms = ? WHERE owner_kind = ? AND owner_id = ? AND dc_id = ? AND is_test_dc = ?",
        ).use { s ->
            s.bindLong(1, salt)
            s.bindLong(2, clockMs())
            s.bindText(3, ownerKind)
            s.bindLong(4, ownerId)
            s.bindLong(5, dcId.toLong())
            s.bindLong(6, if (isTestDc) 1L else 0L)
            s.step()
        }
    }

    suspend fun updateSessionTimeOffset(ownerKind: String, ownerId: Long, dcId: Int, timeOffsetMs: Long, isTestDc: Boolean = false) = inTransaction { conn ->
        conn.prepare(
            "UPDATE mtproto_sessions SET time_offset_ms = ?, updated_at_ms = ? WHERE owner_kind = ? AND owner_id = ? AND dc_id = ? AND is_test_dc = ?",
        ).use { s ->
            s.bindLong(1, timeOffsetMs)
            s.bindLong(2, clockMs())
            s.bindText(3, ownerKind)
            s.bindLong(4, ownerId)
            s.bindLong(5, dcId.toLong())
            s.bindLong(6, if (isTestDc) 1L else 0L)
            s.step()
        }
    }

    suspend fun deleteSession(ownerKind: String, ownerId: Long, dcId: Int, isTestDc: Boolean = false) = inTransaction { conn ->
        conn.prepare(
            "DELETE FROM mtproto_sessions WHERE owner_kind = ? AND owner_id = ? AND dc_id = ? AND is_test_dc = ?",
        ).use { s ->
            s.bindText(1, ownerKind)
            s.bindLong(2, ownerId)
            s.bindLong(3, dcId.toLong())
            s.bindLong(4, if (isTestDc) 1L else 0L)
            s.step()
        }
    }

    suspend fun clearUserSessions() = inTransaction { conn ->
        conn.execSQL("DELETE FROM mtproto_sessions WHERE owner_kind = 'user'")
        conn.prepare(
            "UPDATE account_profile SET tg_user_id = NULL, username = NULL, display_name = NULL, is_premium = 0, home_dc = NULL, updated_at_ms = ? WHERE id = 'default'",
        ).use { s ->
            s.bindLong(1, clockMs())
            s.step()
        }
    }

    suspend fun saveUserProfile(
        userId: Long,
        username: String?,
        displayName: String?,
        isPremium: Boolean,
        homeDc: Int,
    ) = inTransaction { conn ->
        conn.prepare(
            """
            UPDATE account_profile
            SET tg_user_id = ?, username = ?, display_name = ?, is_premium = ?, home_dc = ?, updated_at_ms = ?
            WHERE id = 'default'
            """.trimIndent(),
        ).use { s ->
            s.bindLong(1, userId)
            if (username == null) s.bindNull(2) else s.bindText(2, username)
            if (displayName == null) s.bindNull(3) else s.bindText(3, displayName)
            s.bindLong(4, if (isPremium) 1L else 0L)
            s.bindLong(5, homeDc.toLong())
            s.bindLong(6, clockMs())
            s.step()
        }
    }

    suspend fun loadUserProfile(): SavedUserProfile? = withRead { conn ->
        conn.prepare(
            "SELECT tg_user_id, username, display_name, is_premium, home_dc FROM account_profile WHERE id = 'default'",
        ).use { s ->
            if (!s.step() || s.isNull(0)) return@use null
            SavedUserProfile(
                userId = s.getLong(0),
                username = if (s.isNull(1)) null else s.getText(1),
                displayName = if (s.isNull(2)) null else s.getText(2),
                isPremium = s.getLong(3) != 0L,
                homeDc = if (s.isNull(4)) 2 else s.getLong(4).toInt(),
            )
        }
    }

    suspend fun promoteUserSessions(newOwnerId: Long, isTestDc: Boolean = false) = inTransaction { conn ->
        data class TempRow(val dcId: Int, val sealed: ByteArray, val authKeyId: ByteArray, val salt: Long, val offsetMs: Long)
        val rows = ArrayList<TempRow>()
        conn.prepare(
            """
            SELECT dc_id, auth_key_sealed, auth_key_id, server_salt, time_offset_ms
            FROM mtproto_sessions WHERE owner_kind = 'user' AND owner_id = 0 AND is_test_dc = ?
            """.trimIndent(),
        ).use { s ->
            s.bindLong(1, if (isTestDc) 1L else 0L)
            while (s.step()) {
                rows.add(TempRow(s.getLong(0).toInt(), s.getBlob(1), s.getBlob(2), s.getLong(3), s.getLong(4)))
            }
        }
        val now = clockMs()
        for (row in rows) {
            val oldPk = sessionPk("user", 0L, row.dcId, isTestDc)
            val plainKey = sealer.unseal(row.sealed, sealer.aad("mtproto_sessions", "auth_key_sealed", oldPk))
            val newPk = sessionPk("user", newOwnerId, row.dcId, isTestDc)
            val newSealed = sealer.seal(plainKey, sealer.aad("mtproto_sessions", "auth_key_sealed", newPk))
            plainKey.fill(0)
            conn.prepare(
                """
                INSERT INTO mtproto_sessions(owner_kind, owner_id, dc_id, is_test_dc, auth_key_sealed, auth_key_id, server_salt, time_offset_ms, updated_at_ms)
                VALUES ('user', ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(owner_kind, owner_id, dc_id, is_test_dc) DO UPDATE SET
                    auth_key_sealed = excluded.auth_key_sealed,
                    auth_key_id = excluded.auth_key_id,
                    server_salt = excluded.server_salt,
                    time_offset_ms = excluded.time_offset_ms,
                    updated_at_ms = excluded.updated_at_ms
                """.trimIndent(),
            ).use { s ->
                s.bindLong(1, newOwnerId)
                s.bindLong(2, row.dcId.toLong())
                s.bindLong(3, if (isTestDc) 1L else 0L)
                s.bindBlob(4, newSealed)
                s.bindBlob(5, row.authKeyId)
                s.bindLong(6, row.salt)
                s.bindLong(7, row.offsetMs)
                s.bindLong(8, now)
                s.step()
            }
        }
        conn.prepare("DELETE FROM mtproto_sessions WHERE owner_kind = 'user' AND owner_id = 0 AND is_test_dc = ?").use { s ->
            s.bindLong(1, if (isTestDc) 1L else 0L)
            s.step()
        }
    }

    suspend fun listFiles(
        parentId: String?,
        sort: SortSpec = SortSpec(),
        cursor: String? = null,
        limit: Int = 100,
        status: FileStatus = FileStatus.ACTIVE,
        categoryFilter: FileCategory? = null,
    ): Page<FileItem> = withRead { conn ->
        val safeLimit = limit.coerceIn(1, 500)
        val orderCol = when (sort.field) {
            SortField.NAME -> "name COLLATE NOCASE"
            SortField.SIZE -> "size_bytes"
            SortField.MODIFIED -> "updated_at_ms"
            SortField.TYPE -> "category"
        }
        val dir = if (sort.direction == SortDirection.DESC) "DESC" else "ASC"
        val offset = cursor?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val where = StringBuilder("status = ?")
        val binds = ArrayList<Any?>()
        binds.add(status.name.lowercase(Locale.ROOT))
        if (status == FileStatus.ACTIVE) {
            if (parentId == null) {
                where.append(" AND parent_id IS NULL")
            } else {
                where.append(" AND parent_id = ?")
                binds.add(Uuids.toBytes(parentId))
            }
        }
        if (categoryFilter != null) {
            where.append(" AND kind = 'file' AND category = ?")
            binds.add(categoryFilter.name.lowercase(Locale.ROOT))
        }
        val sql = """
            SELECT id, parent_id, name, kind, mime_type, category, size_bytes, updated_at_ms, created_at_ms,
                   status, trashed_at_ms, is_bookmarked, is_offline_pinned, is_encrypted, view_position_ms, view_duration_ms,
                   source_origin, encryption_format, encryption_key_id
            FROM files
            WHERE $where
            ORDER BY CASE WHEN kind = 'folder' THEN 0 ELSE 1 END, $orderCol $dir, id ASC
            LIMIT ? OFFSET ?
        """.trimIndent()
        if (sort.field == SortField.NAME) {
            // Pull bounded folder set so natural numeric sorting (e.g. file2 < file10) stays consistent across pages.
            val naturalCap = 10_000
            val countSql = "SELECT COUNT(*) FROM files WHERE $where"
            val totalRows = conn.prepare(countSql).use { stmt ->
                var idx = 1
                for (b in binds) idx = bindDynamic(stmt, idx, b)
                if (stmt.step()) stmt.getLong(0) else 0L
            }
            if (totalRows <= naturalCap.toLong()) {
                val allSql = """
                    SELECT id, parent_id, name, kind, mime_type, category, size_bytes, updated_at_ms, created_at_ms,
                           status, trashed_at_ms, is_bookmarked, is_offline_pinned, is_encrypted, view_position_ms, view_duration_ms,
                           source_origin, encryption_format, encryption_key_id
                    FROM files
                    WHERE $where
                """.trimIndent()
                val allItems = ArrayList<FileItem>()
                conn.prepare(allSql).use { stmt ->
                    var idx = 1
                    for (b in binds) idx = bindDynamic(stmt, idx, b)
                    while (stmt.step()) allItems.add(readFileItem(stmt))
                }
                val comparator = Comparator<FileItem> { a, b ->
                    val folderCmp = (if (a.isFolder) 0 else 1).compareTo(if (b.isFolder) 0 else 1)
                    if (folderCmp != 0) return@Comparator folderCmp
                    val nameCmp = NaturalNameComparator.compare(a.name, b.name)
                    val directed = if (sort.direction == SortDirection.DESC) -nameCmp else nameCmp
                    if (directed != 0) directed else a.id.compareTo(b.id)
                }
                allItems.sortWith(comparator)
                val from = offset.coerceAtMost(allItems.size)
                val to = (from + safeLimit).coerceAtMost(allItems.size)
                val pageItems = allItems.subList(from, to).toList()
                val nextCursor = if (to < allItems.size) to.toString() else null
                return@withRead Page(pageItems, nextCursor)
            }
        }
        val items = ArrayList<FileItem>()
        conn.prepare(sql).use { stmt ->
            var idx = 1
            for (b in binds) idx = bindDynamic(stmt, idx, b)
            stmt.bindLong(idx++, (safeLimit + 1).toLong())
            stmt.bindLong(idx, offset.toLong())
            while (stmt.step()) items.add(readFileItem(stmt))
        }
        val hasMore = items.size > safeLimit
        val pageItems = if (hasMore) items.subList(0, safeLimit) else items
        Page(pageItems, if (hasMore) (offset + safeLimit).toString() else null)
    }

    suspend fun recomputeFolderSizes(): Int = withWrite { conn ->
        val rollupSql = """
            WITH RECURSIVE direct_totals(folder_id, bytes) AS (
                SELECT parent_id, SUM(size_bytes)
                FROM files
                WHERE status = 'active' AND kind = 'file' AND parent_id IS NOT NULL
                GROUP BY parent_id
            ),
            tree(ancestor_id, bytes, depth) AS (
                SELECT folder_id, bytes, 0 FROM direct_totals
                UNION ALL
                SELECT f.parent_id, t.bytes, t.depth + 1
                FROM tree t
                JOIN files f ON f.id = t.ancestor_id
                WHERE f.status = 'active' AND f.kind = 'folder' AND f.parent_id IS NOT NULL AND t.depth < 64
            ),
            totals(folder_id, total_bytes) AS (
                SELECT ancestor_id, SUM(bytes)
                FROM tree
                GROUP BY ancestor_id
            )
            UPDATE files
            SET size_bytes = COALESCE((SELECT total_bytes FROM totals WHERE totals.folder_id = files.id), 0)
            WHERE status = 'active' AND kind = 'folder'
              AND size_bytes != COALESCE((SELECT total_bytes FROM totals WHERE totals.folder_id = files.id), 0)
        """.trimIndent()
        conn.execSQL(rollupSql)
        conn.prepare("SELECT changes()").use { stmt ->
            if (stmt.step()) stmt.getLong(0).toInt() else 0
        }
    }

    suspend fun searchFiles(
        query: String,
        filter: SearchFilter = SearchFilter(),
        limit: Int = 200,
    ): Page<FileItem> = withRead { conn ->
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withRead Page(emptyList())
        val safeLimit = limit.coerceIn(1, 200)
        val statusClause = if (filter.includeTrashed) "f.status IN ('active','trashed')" else "f.status = 'active'"
        val items = ArrayList<FileItem>()
        if (trimmed.length >= 3) {
            val escaped = "\"" + trimmed.replace("\"", "\"\"") + "\""
            val sql = """
                SELECT f.id, f.parent_id, f.name, f.kind, f.mime_type, f.category, f.size_bytes, f.updated_at_ms, f.created_at_ms,
                       f.status, f.trashed_at_ms, f.is_bookmarked, f.is_offline_pinned, f.is_encrypted, f.view_position_ms, f.view_duration_ms,
                       f.source_origin, f.encryption_format, f.encryption_key_id
                FROM files_fts fts
                JOIN files f ON f.rowid = fts.rowid
                WHERE files_fts MATCH ? AND $statusClause
                ${if (filter.category != null) "AND f.category = ?" else ""}
                ${if (filter.parentId != null) "AND f.parent_id = ?" else ""}
                ORDER BY CASE WHEN f.kind = 'folder' THEN 0 ELSE 1 END, f.name COLLATE NOCASE ASC
                LIMIT ?
            """.trimIndent()
            conn.prepare(sql).use { stmt ->
                var idx = 1
                stmt.bindText(idx++, escaped)
                filter.category?.let { stmt.bindText(idx++, it.name.lowercase(Locale.ROOT)) }
                filter.parentId?.let { stmt.bindBlob(idx++, Uuids.toBytes(it)) }
                stmt.bindLong(idx, safeLimit.toLong())
                while (stmt.step()) items.add(readFileItem(stmt))
            }
        } else {
            val likeEscaped = "%" + trimmed.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
            val sql = """
                SELECT f.id, f.parent_id, f.name, f.kind, f.mime_type, f.category, f.size_bytes, f.updated_at_ms, f.created_at_ms,
                       f.status, f.trashed_at_ms, f.is_bookmarked, f.is_offline_pinned, f.is_encrypted, f.view_position_ms, f.view_duration_ms,
                       f.source_origin, f.encryption_format, f.encryption_key_id
                FROM files f
                WHERE f.name LIKE ? ESCAPE '\' AND $statusClause
                ${if (filter.category != null) "AND f.category = ?" else ""}
                ${if (filter.parentId != null) "AND f.parent_id = ?" else ""}
                ORDER BY CASE WHEN f.kind = 'folder' THEN 0 ELSE 1 END, f.name COLLATE NOCASE ASC
                LIMIT ?
            """.trimIndent()
            conn.prepare(sql).use { stmt ->
                var idx = 1
                stmt.bindText(idx++, likeEscaped)
                filter.category?.let { stmt.bindText(idx++, it.name.lowercase(Locale.ROOT)) }
                filter.parentId?.let { stmt.bindBlob(idx++, Uuids.toBytes(it)) }
                stmt.bindLong(idx, safeLimit.toLong())
                while (stmt.step()) items.add(readFileItem(stmt))
            }
        }
        items.sortWith(
            Comparator { a, b ->
                val folderCmp = (if (a.isFolder) 0 else 1).compareTo(if (b.isFolder) 0 else 1)
                if (folderCmp != 0) return@Comparator folderCmp
                val nameCmp = NaturalNameComparator.compare(a.name, b.name)
                if (nameCmp != 0) nameCmp else a.id.compareTo(b.id)
            },
        )
        Page(items)
    }

    suspend fun getFileItem(id: String): FileItem? = withRead { conn ->
        conn.prepare(
            """
            SELECT id, parent_id, name, kind, mime_type, category, size_bytes, updated_at_ms, created_at_ms,
                   status, trashed_at_ms, is_bookmarked, is_offline_pinned, is_encrypted, view_position_ms, view_duration_ms,
                   source_origin, encryption_format, encryption_key_id
            FROM files WHERE id = ?
            """.trimIndent(),
        ).use { s ->
            s.bindBlob(1, Uuids.toBytes(id))
            if (s.step()) readFileItem(s) else null
        }
    }

    suspend fun getFileDetail(id: String): FileDetail? = withRead { conn ->
        val idBytes = Uuids.toBytes(id)
        var item: FileItem? = null
        var hashAlg: String? = null
        var hashValue: String? = null
        conn.prepare(
            """
            SELECT id, parent_id, name, kind, mime_type, category, size_bytes, updated_at_ms, created_at_ms,
                   status, trashed_at_ms, is_bookmarked, is_offline_pinned, is_encrypted, view_position_ms, view_duration_ms,
                   source_origin, encryption_format, encryption_key_id,
                   hash_alg, hash_value
            FROM files WHERE id = ?
            """.trimIndent(),
        ).use { s ->
            s.bindBlob(1, idBytes)
            if (s.step()) {
                item = readFileItem(s)
                hashAlg = if (s.isNull(19)) null else s.getText(19)
                hashValue = if (s.isNull(20)) null else s.getText(20)
            }
        }
        val found = item ?: return@withRead null
        val parts = ArrayList<FilePartRecord>()
        conn.prepare(
            """
            SELECT file_id, part_no, channel_id, message_id, tg_doc_id, tg_access_hash, tg_dc_id,
                   plain_size, stored_size, checksum, salt, stored_name, (block_hashes IS NOT NULL)
            FROM file_parts WHERE file_id = ? ORDER BY part_no ASC
            """.trimIndent(),
        ).use { s ->
            s.bindBlob(1, idBytes)
            while (s.step()) {
                parts.add(
                    FilePartRecord(
                        fileId = Uuids.fromBytes(s.getBlob(0)),
                        partNo = s.getLong(1).toInt(),
                        channelId = s.getLong(2),
                        messageId = s.getLong(3).toInt(),
                        tgDocId = if (s.isNull(4)) null else s.getLong(4),
                        tgAccessHash = if (s.isNull(5)) null else s.getLong(5),
                        tgDcId = if (s.isNull(6)) null else s.getLong(6).toInt(),
                        plainSize = if (s.isNull(7)) null else s.getLong(7),
                        storedSize = if (s.isNull(8)) null else s.getLong(8),
                        checksum = if (s.isNull(9)) null else s.getText(9),
                        salt = if (s.isNull(10)) null else s.getText(10),
                        storedName = if (s.isNull(11)) null else s.getText(11),
                        hasBlockHashes = s.getLong(12) != 0L,
                    ),
                )
            }
        }
        val channelMap = HashMap<Long, String>()
        if (parts.isNotEmpty()) {
            val chIds = parts.map { it.channelId }.distinct()
            val placeholders = chIds.joinToString(",") { "?" }
            conn.prepare("SELECT channel_id, title FROM channels WHERE channel_id IN ($placeholders)").use { s ->
                chIds.forEachIndexed { idx, cid -> s.bindLong(idx + 1, cid) }
                while (s.step()) channelMap[s.getLong(0)] = s.getText(1)
            }
        }
        FileDetail(found, parts, hashAlg, hashValue, channelMap)
    }

    suspend fun listRecent(limit: Int = 25): List<FileItem> = withRead { conn ->
        val out = ArrayList<FileItem>()
        conn.prepare(
            """
            SELECT id, parent_id, name, kind, mime_type, category, size_bytes, updated_at_ms, created_at_ms,
                   status, trashed_at_ms, is_bookmarked, is_offline_pinned, is_encrypted, view_position_ms, view_duration_ms,
                   source_origin, encryption_format, encryption_key_id
            FROM files WHERE status = 'active' AND kind = 'file'
            ORDER BY updated_at_ms DESC LIMIT ?
            """.trimIndent(),
        ).use { s ->
            s.bindLong(1, limit.coerceIn(1, 200).toLong())
            while (s.step()) out.add(readFileItem(s))
        }
        out
    }

    suspend fun listContinueWatching(limit: Int = 10): List<FileItem> = withRead { conn ->
        val out = ArrayList<FileItem>()
        conn.prepare(
            """
            SELECT id, parent_id, name, kind, mime_type, category, size_bytes, updated_at_ms, created_at_ms,
                   status, trashed_at_ms, is_bookmarked, is_offline_pinned, is_encrypted, view_position_ms, view_duration_ms,
                   source_origin, encryption_format, encryption_key_id
            FROM files WHERE status = 'active' AND kind = 'file' AND view_position_ms > 0
            ORDER BY updated_at_ms DESC LIMIT ?
            """.trimIndent(),
        ).use { s ->
            s.bindLong(1, limit.coerceIn(1, 50).toLong())
            while (s.step()) out.add(readFileItem(s))
        }
        out
    }

    suspend fun listBookmarks(limit: Int = 100): List<FileItem> = withRead { conn ->
        val out = ArrayList<FileItem>()
        conn.prepare(
            """
            SELECT id, parent_id, name, kind, mime_type, category, size_bytes, updated_at_ms, created_at_ms,
                   status, trashed_at_ms, is_bookmarked, is_offline_pinned, is_encrypted, view_position_ms, view_duration_ms,
                   source_origin, encryption_format, encryption_key_id
            FROM files WHERE status = 'active' AND is_bookmarked = 1
            ORDER BY updated_at_ms DESC LIMIT ?
            """.trimIndent(),
        ).use { s ->
            s.bindLong(1, limit.coerceIn(1, 500).toLong())
            while (s.step()) out.add(readFileItem(s))
        }
        out
    }

    suspend fun listOfflinePins(limit: Int = 200): List<FileItem> = withRead { conn ->
        val out = ArrayList<FileItem>()
        conn.prepare(
            """
            SELECT id, parent_id, name, kind, mime_type, category, size_bytes, updated_at_ms, created_at_ms,
                   status, trashed_at_ms, is_bookmarked, is_offline_pinned, is_encrypted, view_position_ms, view_duration_ms,
                   source_origin, encryption_format, encryption_key_id
            FROM files WHERE status = 'active' AND is_offline_pinned = 1
            ORDER BY updated_at_ms DESC LIMIT ?
            """.trimIndent(),
        ).use { s ->
            s.bindLong(1, limit.coerceIn(1, 500).toLong())
            while (s.step()) out.add(readFileItem(s))
        }
        out
    }

    suspend fun listGallery(
        limit: Int = 120,
        offset: Int = 0,
        categoryFilter: FileCategory? = null,
    ): Page<FileItem> = withRead { conn ->
        val safeLimit = limit.coerceIn(1, 500)
        val out = ArrayList<FileItem>()
        val categoryClause = when (categoryFilter) {
            FileCategory.IMAGE -> "category = 'image'"
            FileCategory.VIDEO -> "category = 'video'"
            else -> "category IN ('image','video')"
        }
        conn.prepare(
            """
            SELECT id, parent_id, name, kind, mime_type, category, size_bytes, updated_at_ms, created_at_ms,
                   status, trashed_at_ms, is_bookmarked, is_offline_pinned, is_encrypted, view_position_ms, view_duration_ms,
                   source_origin, encryption_format, encryption_key_id
            FROM files WHERE status = 'active' AND kind = 'file' AND $categoryClause
            ORDER BY updated_at_ms DESC LIMIT ? OFFSET ?
            """.trimIndent(),
        ).use { s ->
            s.bindLong(1, (safeLimit + 1).toLong())
            s.bindLong(2, offset.coerceAtLeast(0).toLong())
            while (s.step()) out.add(readFileItem(s))
        }
        val hasMore = out.size > safeLimit
        Page(
            if (hasMore) out.subList(0, safeLimit) else out,
            if (hasMore) (offset.coerceAtLeast(0) + safeLimit).toString() else null,
        )
    }

    suspend fun countGallery(categoryFilter: FileCategory? = null): Long = withRead { conn ->
        val categoryClause = when (categoryFilter) {
            FileCategory.IMAGE -> "category = 'image'"
            FileCategory.VIDEO -> "category = 'video'"
            else -> "category IN ('image','video')"
        }
        conn.prepare(
            "SELECT COUNT(*) FROM files WHERE status = 'active' AND kind = 'file' AND $categoryClause",
        ).use { s ->
            if (s.step()) s.getLong(0) else 0L
        }
    }

    suspend fun insertFolder(parentId: String?, name: String): FileItem = inTransaction { conn ->
        val id = Uuids.randomString()
        val now = clockMs()
        val lamport = bumpLamport(conn)
        val deviceId = getDeviceIdInternal(conn)
        conn.prepare(
            """
            INSERT INTO files(id, parent_id, name, kind, mime_type, category, size_bytes, status, updated_at_ms, created_at_ms, lamport_ts, origin_device_id,
                              lamport_meta, device_meta, lamport_status, device_status, lamport_bookmark, device_bookmark, lamport_view, device_view)
            VALUES (?, ?, ?, 'folder', 'inode/directory', 'other', 0, 'active', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
        ).use { s ->
            s.bindBlob(1, Uuids.toBytes(id))
            if (parentId == null) s.bindNull(2) else s.bindBlob(2, Uuids.toBytes(parentId))
            s.bindText(3, name)
            s.bindLong(4, now)
            s.bindLong(5, now)
            s.bindLong(6, lamport)
            s.bindText(7, deviceId)
            s.bindLong(8, lamport)
            s.bindText(9, deviceId)
            s.bindLong(10, lamport)
            s.bindText(11, deviceId)
            s.bindLong(12, lamport)
            s.bindText(13, deviceId)
            s.bindLong(14, lamport)
            s.bindText(15, deviceId)
            s.step()
        }
        enqueueOutboxInternal(conn, deviceId, lamport, "CreateFolder", """{"id":"$id","parentId":${jsonStr(parentId)},"name":${jsonStr(name)}}""", now)
        FileItem(id, parentId, name, true, "inode/directory", FileCategory.OTHER, 0L, now, now)
    }

    suspend fun insertActiveFileWithParts(
        item: FileItem,
        parts: List<FilePartRecord>,
        hashAlg: String?,
        hashValue: String?,
    ) = inTransaction { conn ->
        val lamport = bumpLamport(conn)
        val deviceId = getDeviceIdInternal(conn)
        conn.prepare(
            """
            INSERT INTO files(id, parent_id, name, kind, mime_type, category, size_bytes, hash_alg, hash_value, is_encrypted, status,
                              is_bookmarked, is_offline_pinned, view_position_ms, view_duration_ms, updated_at_ms, created_at_ms, lamport_ts, origin_device_id,
                              lamport_meta, device_meta, lamport_status, device_status, lamport_bookmark, device_bookmark, lamport_view, device_view,
                              source_origin, encryption_format, encryption_key_id)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
        ).use { s ->
            s.bindBlob(1, Uuids.toBytes(item.id))
            item.parentId?.let { s.bindBlob(2, Uuids.toBytes(it)) } ?: s.bindNull(2)
            s.bindText(3, item.name)
            s.bindText(4, if (item.isFolder) "folder" else "file")
            s.bindText(5, item.mimeType)
            s.bindText(6, item.category.name.lowercase(Locale.ROOT))
            s.bindLong(7, item.sizeBytes)
            if (hashAlg == null) s.bindNull(8) else s.bindText(8, hashAlg)
            if (hashValue == null) s.bindNull(9) else s.bindText(9, hashValue)
            s.bindLong(10, if (item.isEncrypted) 1L else 0L)
            s.bindText(11, item.status.name.lowercase(Locale.ROOT))
            s.bindLong(12, if (item.bookmarked) 1L else 0L)
            s.bindLong(13, if (item.offline) 1L else 0L)
            s.bindLong(14, item.viewPositionMs)
            s.bindLong(15, item.viewDurationMs)
            s.bindLong(16, item.modifiedMs)
            s.bindLong(17, item.createdMs)
            s.bindLong(18, lamport)
            s.bindText(19, deviceId)
            s.bindLong(20, lamport)
            s.bindText(21, deviceId)
            s.bindLong(22, lamport)
            s.bindText(23, deviceId)
            s.bindLong(24, lamport)
            s.bindText(25, deviceId)
            s.bindLong(26, lamport)
            s.bindText(27, deviceId)
            s.bindText(28, item.sourceOrigin)
            s.bindText(29, item.encryptionFormat)
            item.encryptionKeyId?.let { s.bindText(30, it) } ?: s.bindNull(30)
            s.step()
        }
        for (p in parts) {
            conn.prepare(
                """
                INSERT INTO file_parts(file_id, part_no, channel_id, message_id, tg_doc_id, tg_access_hash, tg_dc_id, plain_size, stored_size, checksum, salt, stored_name)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
            ).use { s ->
                s.bindBlob(1, Uuids.toBytes(p.fileId))
                s.bindLong(2, p.partNo.toLong())
                s.bindLong(3, p.channelId)
                s.bindLong(4, p.messageId.toLong())
                p.tgDocId?.let { s.bindLong(5, it) } ?: s.bindNull(5)
                p.tgAccessHash?.let { s.bindLong(6, it) } ?: s.bindNull(6)
                p.tgDcId?.let { s.bindLong(7, it.toLong()) } ?: s.bindNull(7)
                p.plainSize?.let { s.bindLong(8, it) } ?: s.bindNull(8)
                p.storedSize?.let { s.bindLong(9, it) } ?: s.bindNull(9)
                p.checksum?.let { s.bindText(10, it) } ?: s.bindNull(10)
                p.salt?.let { s.bindText(11, it) } ?: s.bindNull(11)
                p.storedName?.let { s.bindText(12, it) } ?: s.bindNull(12)
                s.step()
            }
        }
        enqueueOutboxInternal(conn, deviceId, lamport, "PutFile", """{"id":"${item.id}","name":${jsonStr(item.name)}}""", clockMs())
    }

    /**
     * Stage 2 (aditif): insert satu file + satu part + file_ref dalam SATU
     * transaksi buat indeks referensi chat. Idempotent: id yang sudah ada
     * dikembalikan apa adanya tanpa duplikasi.
     */
    suspend fun insertFileWithPartAndRef(
        item: vaultline.model.FileItem,
        part: vaultline.model.FilePartRecord?,
        fileRefBlob: ByteArray?,
        hashAlg: String?,
        hashValue: String?,
    ): String = inTransaction { conn ->
        val existing = conn.prepare("SELECT id FROM files WHERE id = ?").use { st ->
            st.bindBlob(1, Uuids.toBytes(item.id))
            st.step() && st.getBlob(0).contentEquals(Uuids.toBytes(item.id))
        }
        if (existing) {
            item.id
        } else {
            val lamport = bumpLamport(conn)
            val deviceId = getDeviceIdInternal(conn)
            conn.prepare(
                """
                INSERT INTO files(id, parent_id, name, kind, mime_type, category, size_bytes, hash_alg, hash_value, is_encrypted, status,
                                  is_bookmarked, is_offline_pinned, view_position_ms, view_duration_ms, updated_at_ms, created_at_ms, lamport_ts, origin_device_id,
                                  lamport_meta, device_meta, lamport_status, device_status, lamport_bookmark, device_bookmark, lamport_view, device_view,
                                  source_origin, encryption_format, encryption_key_id)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
            ).use { s ->
                s.bindBlob(1, Uuids.toBytes(item.id))
                item.parentId?.let { s.bindBlob(2, Uuids.toBytes(it)) } ?: s.bindNull(2)
                s.bindText(3, item.name)
                s.bindText(4, if (item.isFolder) "folder" else "file")
                s.bindText(5, item.mimeType)
                s.bindText(6, item.category.name.lowercase(java.util.Locale.ROOT))
                s.bindLong(7, item.sizeBytes)
                if (hashAlg == null) s.bindNull(8) else s.bindText(8, hashAlg)
                if (hashValue == null) s.bindNull(9) else s.bindText(9, hashValue)
                s.bindLong(10, if (item.isEncrypted) 1L else 0L)
                s.bindText(11, item.status.name.lowercase(java.util.Locale.ROOT))
                s.bindLong(12, if (item.bookmarked) 1L else 0L)
                s.bindLong(13, if (item.offline) 1L else 0L)
                s.bindLong(14, item.viewPositionMs)
                s.bindLong(15, item.viewDurationMs)
                s.bindLong(16, item.modifiedMs)
                s.bindLong(17, item.createdMs)
                s.bindLong(18, lamport)
                s.bindText(19, deviceId)
                s.bindLong(20, lamport)
                s.bindText(21, deviceId)
                s.bindLong(22, lamport)
                s.bindText(23, deviceId)
                s.bindLong(24, lamport)
                s.bindText(25, deviceId)
                s.bindLong(26, lamport)
                s.bindText(27, deviceId)
                s.bindText(28, item.sourceOrigin)
                s.bindText(29, item.encryptionFormat)
                item.encryptionKeyId?.let { s.bindText(30, it) } ?: s.bindNull(30)
                s.step()
            }
            if (part != null) {
                conn.prepare(
                    """
                    INSERT INTO file_parts(file_id, part_no, channel_id, message_id, tg_doc_id, tg_access_hash, tg_dc_id, plain_size, stored_size, checksum, salt, stored_name, file_ref_blob)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """.trimIndent(),
                ).use { s ->
                    s.bindBlob(1, Uuids.toBytes(part.fileId))
                    s.bindLong(2, part.partNo.toLong())
                    s.bindLong(3, part.channelId)
                    s.bindLong(4, part.messageId.toLong())
                    part.tgDocId?.let { s.bindLong(5, it) } ?: s.bindNull(5)
                    part.tgAccessHash?.let { s.bindLong(6, it) } ?: s.bindNull(6)
                    part.tgDcId?.let { s.bindLong(7, it.toLong()) } ?: s.bindNull(7)
                    part.plainSize?.let { s.bindLong(8, it) } ?: s.bindNull(8)
                    part.storedSize?.let { s.bindLong(9, it) } ?: s.bindNull(9)
                    part.checksum?.let { s.bindText(10, it) } ?: s.bindNull(10)
                    part.salt?.let { s.bindText(11, it) } ?: s.bindNull(11)
                    part.storedName?.let { s.bindText(12, it) } ?: s.bindNull(12)
                    if (fileRefBlob == null) s.bindNull(13) else s.bindBlob(13, fileRefBlob)
                    s.step()
                }
            }
            enqueueOutboxInternal(conn, deviceId, lamport, "PutFile", """{"id":"${item.id}","name":${jsonStr(item.name)}}""", clockMs())
            item.id
        }
    }

    suspend fun renameFile(id: String, newName: String) = inTransaction { conn ->
        val now = clockMs()
        val lamport = bumpLamport(conn)
        val deviceId = getDeviceIdInternal(conn)
        conn.prepare(
            "UPDATE files SET name = ?, updated_at_ms = ?, lamport_ts = MAX(lamport_ts, ?), lamport_meta = ?, device_meta = ? WHERE id = ?",
        ).use { s ->
            s.bindText(1, newName)
            s.bindLong(2, now)
            s.bindLong(3, lamport)
            s.bindLong(4, lamport)
            s.bindText(5, deviceId)
            s.bindBlob(6, Uuids.toBytes(id))
            s.step()
        }
        enqueueOutboxInternal(conn, deviceId, lamport, "Rename", """{"id":"$id","name":${jsonStr(newName)}}""", now)
    }

    suspend fun updateFileContentMeta(id: String, newName: String, sizeBytes: Long, modifiedMs: Long) = inTransaction { conn ->
        val lamport = bumpLamport(conn)
        val deviceId = getDeviceIdInternal(conn)
        conn.prepare(
            "UPDATE files SET name = ?, size_bytes = ?, updated_at_ms = ?, lamport_ts = MAX(lamport_ts, ?), lamport_meta = ?, device_meta = ? WHERE id = ?",
        ).use { s ->
            s.bindText(1, newName)
            s.bindLong(2, sizeBytes)
            s.bindLong(3, modifiedMs)
            s.bindLong(4, lamport)
            s.bindLong(5, lamport)
            s.bindText(6, deviceId)
            s.bindBlob(7, Uuids.toBytes(id))
            s.step()
        }
        enqueueOutboxInternal(conn, deviceId, lamport, "PutFile", """{"id":"$id","name":${jsonStr(newName)}}""", modifiedMs)
    }

    suspend fun moveItems(ids: List<String>, targetParentId: String?) = inTransaction { conn ->
        if (targetParentId != null) {
            for (id in ids) {
                require(id != targetParentId && !isDescendant(conn, targetParentId, id)) {
                    "Cannot move a folder into itself or its descendant"
                }
            }
        }
        val now = clockMs()
        val lamport = bumpLamport(conn)
        val deviceId = getDeviceIdInternal(conn)
        for (id in ids) {
            conn.prepare(
                "UPDATE files SET parent_id = ?, updated_at_ms = ?, lamport_ts = MAX(lamport_ts, ?), lamport_meta = ?, device_meta = ? WHERE id = ?",
            ).use { s ->
                if (targetParentId == null) s.bindNull(1) else s.bindBlob(1, Uuids.toBytes(targetParentId))
                s.bindLong(2, now)
                s.bindLong(3, lamport)
                s.bindLong(4, lamport)
                s.bindText(5, deviceId)
                s.bindBlob(6, Uuids.toBytes(id))
                s.step()
            }
            enqueueOutboxInternal(conn, deviceId, lamport, "Move", """{"id":"$id","parentId":${jsonStr(targetParentId)}}""", now)
        }
    }

    suspend fun setTrashState(ids: List<String>, trashed: Boolean) = inTransaction { conn ->
        val now = clockMs()
        val lamport = bumpLamport(conn)
        val deviceId = getDeviceIdInternal(conn)
        val status = if (trashed) "trashed" else "active"
        for (id in ids) {
            conn.prepare(
                "UPDATE files SET status = ?, trashed_at_ms = ?, updated_at_ms = ?, lamport_ts = MAX(lamport_ts, ?), lamport_status = ?, device_status = ? WHERE id = ?",
            ).use { s ->
                s.bindText(1, status)
                if (trashed) s.bindLong(2, now) else s.bindNull(2)
                s.bindLong(3, now)
                s.bindLong(4, lamport)
                s.bindLong(5, lamport)
                s.bindText(6, deviceId)
                s.bindBlob(7, Uuids.toBytes(id))
                s.step()
            }
            enqueueOutboxInternal(conn, deviceId, lamport, if (trashed) "Trash" else "Restore", """{"id":"$id"}""", now)
        }
    }

    suspend fun purgeItems(ids: List<String>) = inTransaction { conn ->
        val now = clockMs()
        val lamport = bumpLamport(conn)
        val deviceId = getDeviceIdInternal(conn)
        for (id in ids) {
            val idBytes = Uuids.toBytes(id)
            // Enqueue Telegram deletes BEFORE removing file_parts rows (HC-14 / invariant 10.6.5).
            val toDelete = ArrayList<Pair<Long, Int>>()
            conn.prepare("SELECT channel_id, message_id FROM file_parts WHERE file_id = ?").use { s ->
                s.bindBlob(1, idBytes)
                while (s.step()) toDelete.add(s.getLong(0) to s.getLong(1).toInt())
            }
            for ((ch, msg) in toDelete) {
                conn.prepare(
                    "INSERT OR IGNORE INTO pending_tg_deletes(channel_id, message_id, created_at_ms) VALUES (?, ?, ?)",
                ).use { s ->
                    s.bindLong(1, ch)
                    s.bindLong(2, msg.toLong())
                    s.bindLong(3, now)
                    s.step()
                }
            }
            conn.prepare(
                "INSERT OR REPLACE INTO tombstones(file_id, lamport_ts, device_id, purged_at_ms) VALUES (?, ?, ?, ?)",
            ).use { s ->
                s.bindBlob(1, idBytes)
                s.bindLong(2, lamport)
                s.bindText(3, deviceId)
                s.bindLong(4, now)
                s.step()
            }
            conn.prepare("DELETE FROM files WHERE id = ?").use { s ->
                s.bindBlob(1, idBytes)
                s.step()
            }
            enqueueOutboxInternal(conn, deviceId, lamport, "Purge", """{"id":"$id"}""", now)
        }
    }

    suspend fun listPendingDeletes(graceHours: Int): List<PendingDeleteItem> = withRead { conn ->
        val graceMs = graceHours.toLong() * 3_600_000L
        val out = ArrayList<PendingDeleteItem>()
        conn.prepare("SELECT channel_id, message_id, created_at_ms FROM pending_tg_deletes ORDER BY created_at_ms ASC").use { s ->
            while (s.step()) {
                val created = s.getLong(2)
                out.add(PendingDeleteItem(s.getLong(0), s.getLong(1).toInt(), created, created + graceMs))
            }
        }
        out
    }

    suspend fun cancelPendingDelete(channelId: Long, messageId: Int) = inTransaction { conn ->
        conn.prepare("DELETE FROM pending_tg_deletes WHERE channel_id = ? AND message_id = ?").use { s ->
            s.bindLong(1, channelId)
            s.bindLong(2, messageId.toLong())
            s.step()
        }
    }

    suspend fun setBookmark(id: String, bookmarked: Boolean) = inTransaction { conn ->
        val now = clockMs()
        val lamport = bumpLamport(conn)
        val deviceId = getDeviceIdInternal(conn)
        conn.prepare(
            "UPDATE files SET is_bookmarked = ?, updated_at_ms = ?, lamport_ts = MAX(lamport_ts, ?), lamport_bookmark = ?, device_bookmark = ? WHERE id = ?",
        ).use { s ->
            s.bindLong(1, if (bookmarked) 1L else 0L)
            s.bindLong(2, now)
            s.bindLong(3, lamport)
            s.bindLong(4, lamport)
            s.bindText(5, deviceId)
            s.bindBlob(6, Uuids.toBytes(id))
            s.step()
        }
        enqueueOutboxInternal(conn, deviceId, lamport, "SetBookmark", """{"id":"$id","bookmarked":$bookmarked}""", now)
    }

    suspend fun setOfflinePin(id: String, pinned: Boolean) = inTransaction { conn ->
        conn.prepare("UPDATE files SET is_offline_pinned = ?, updated_at_ms = ? WHERE id = ?").use { s ->
            s.bindLong(1, if (pinned) 1L else 0L)
            s.bindLong(2, clockMs())
            s.bindBlob(3, Uuids.toBytes(id))
            s.step()
        }
    }

    suspend fun setViewState(id: String, positionMs: Long, durationMs: Long) = inTransaction { conn ->
        val now = clockMs()
        val lamport = bumpLamport(conn)
        val deviceId = getDeviceIdInternal(conn)
        conn.prepare(
            "UPDATE files SET view_position_ms = ?, view_duration_ms = ?, updated_at_ms = ?, lamport_ts = MAX(lamport_ts, ?), lamport_view = ?, device_view = ? WHERE id = ?",
        ).use { s ->
            s.bindLong(1, positionMs.coerceAtLeast(0L))
            s.bindLong(2, durationMs.coerceAtLeast(0L))
            s.bindLong(3, now)
            s.bindLong(4, lamport)
            s.bindLong(5, lamport)
            s.bindText(6, deviceId)
            s.bindBlob(7, Uuids.toBytes(id))
            s.step()
        }
        enqueueOutboxInternal(conn, deviceId, lamport, "SetViewState", """{"id":"$id","pos":$positionMs,"dur":$durationMs}""", now)
    }

    suspend fun listChannels(): List<ChannelItem> = withRead { conn ->
        val indexId = conn.prepare("SELECT index_channel_id FROM account_profile WHERE id = 'default'").use { s ->
            if (s.step() && !s.isNull(0)) s.getLong(0) else null
        }
        data class ChStats(val partCount: Long, val fileCount: Long, val totalBytes: Long)
        val statsMap = HashMap<Long, ChStats>()
        conn.prepare(
            """
            SELECT p.channel_id,
                   COUNT(*),
                   COUNT(DISTINCT CASE WHEN f.status = 'active' THEN p.file_id END),
                   COALESCE(SUM(CASE WHEN f.status = 'active' THEN COALESCE(p.plain_size, p.stored_size, 0) ELSE 0 END), 0)
            FROM file_parts p
            LEFT JOIN files f ON f.id = p.file_id
            GROUP BY p.channel_id
            """.trimIndent(),
        ).use { s ->
            while (s.step()) {
                statsMap[s.getLong(0)] = ChStats(
                    partCount = s.getLong(1),
                    fileCount = s.getLong(2),
                    totalBytes = s.getLong(3),
                )
            }
        }
        val out = ArrayList<ChannelItem>()
        conn.prepare(
            """
            SELECT channel_id, access_hash, title, group_prefix, rollover_index, is_selected,
                   part_limit_threshold, part_count_est, admin_count_est, auto_rollover, updated_at_ms
            FROM channels ORDER BY is_selected DESC, rollover_index ASC, title ASC
            """.trimIndent(),
        ).use { s ->
            while (s.step()) {
                val cid = s.getLong(0)
                val dbEst = s.getLong(7).toInt()
                val stats = statsMap[cid]
                val partCount = stats?.partCount ?: 0L
                out.add(
                    ChannelItem(
                        channelId = cid,
                        accessHash = if (s.isNull(1)) null else s.getLong(1),
                        title = s.getText(2),
                        groupPrefix = s.getText(3),
                        rolloverIndex = s.getLong(4).toInt(),
                        isSelected = s.getLong(5) != 0L,
                        isIndexChannel = cid == indexId,
                        partLimitThreshold = s.getLong(6).toInt(),
                        partCountEst = maxOf(dbEst, partCount.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()),
                        adminCountEst = s.getLong(8).toInt(),
                        autoRollover = s.getLong(9) != 0L,
                        updatedAtMs = s.getLong(10),
                        indexedFileCount = stats?.fileCount ?: 0L,
                        indexedPartCount = partCount,
                        indexedBytes = stats?.totalBytes ?: 0L,
                    ),
                )
            }
        }
        out
    }

    suspend fun recomputeChannelPartCounts() = inTransaction { conn ->
        conn.execSQL(
            """
            UPDATE channels
            SET part_count_est = (
                SELECT COUNT(*) FROM file_parts p WHERE p.channel_id = channels.channel_id
            )
            """.trimIndent(),
        )
    }

    suspend fun upsertChannel(ch: ChannelItem) = inTransaction { conn ->
        val now = clockMs()
        if (ch.isSelected) {
            conn.execSQL("UPDATE channels SET is_selected = 0 WHERE is_selected = 1")
        }
        conn.prepare(
            """
            INSERT INTO channels(channel_id, access_hash, title, group_prefix, rollover_index, is_selected, part_limit_threshold, part_count_est, admin_count_est, auto_rollover, created_at_ms, updated_at_ms)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(channel_id) DO UPDATE SET
                access_hash = COALESCE(excluded.access_hash, channels.access_hash),
                title = excluded.title,
                is_selected = excluded.is_selected,
                part_limit_threshold = excluded.part_limit_threshold,
                part_count_est = excluded.part_count_est,
                admin_count_est = excluded.admin_count_est,
                auto_rollover = excluded.auto_rollover,
                updated_at_ms = excluded.updated_at_ms
            """.trimIndent(),
        ).use { s ->
            s.bindLong(1, ch.channelId)
            ch.accessHash?.let { s.bindLong(2, it) } ?: s.bindNull(2)
            s.bindText(3, ch.title)
            s.bindText(4, ch.groupPrefix)
            s.bindLong(5, ch.rolloverIndex.toLong())
            s.bindLong(6, if (ch.isSelected) 1L else 0L)
            s.bindLong(7, ch.partLimitThreshold.toLong())
            s.bindLong(8, ch.partCountEst.toLong())
            s.bindLong(9, ch.adminCountEst.toLong())
            s.bindLong(10, if (ch.autoRollover) 1L else 0L)
            s.bindLong(11, now)
            s.bindLong(12, now)
            s.step()
        }
    }

    suspend fun selectChannel(channelId: Long) = inTransaction { conn ->
        conn.execSQL("UPDATE channels SET is_selected = 0 WHERE is_selected = 1")
        conn.prepare("UPDATE channels SET is_selected = 1, updated_at_ms = ? WHERE channel_id = ?").use { s ->
            s.bindLong(1, clockMs())
            s.bindLong(2, channelId)
            s.step()
        }
    }

    suspend fun setIndexChannel(channelId: Long, accessHash: Long?) = inTransaction { conn ->
        conn.prepare("UPDATE account_profile SET index_channel_id = ?, index_access_hash = ?, updated_at_ms = ? WHERE id = 'default'").use { s ->
            s.bindLong(1, channelId)
            if (accessHash == null) s.bindNull(2) else s.bindLong(2, accessHash)
            s.bindLong(3, clockMs())
            s.step()
        }
    }

    suspend fun listBots(): List<BotItem> = withRead { conn ->
        val out = ArrayList<BotItem>()
        conn.prepare(
            """
            SELECT b.bot_id, b.username, b.status, b.cooldown_until_ms, b.rate_interval_ms, b.rate_burst,
                   b.max_parallel, b.total_uploads, b.total_flood_waits, b.last_error, b.last_health_check_ms,
                   (SELECT COUNT(*) FROM channel_bot_bindings cb WHERE cb.bot_id = b.bot_id),
                   (SELECT COUNT(*) FROM channel_bot_bindings cb WHERE cb.bot_id = b.bot_id AND cb.is_admin_promoted = 1)
            FROM bots b ORDER BY b.created_at_ms ASC
            """.trimIndent(),
        ).use { s ->
            while (s.step()) {
                out.add(
                    BotItem(
                        botId = s.getLong(0),
                        username = if (s.isNull(1)) null else s.getText(1),
                        status = BotStatus.valueOf(s.getText(2).uppercase(Locale.ROOT)),
                        cooldownUntilMs = if (s.isNull(3)) null else s.getLong(3),
                        rateIntervalMs = s.getLong(4),
                        rateBurst = s.getLong(5).toInt(),
                        maxParallel = s.getLong(6).toInt(),
                        totalUploads = s.getLong(7),
                        totalFloodWaits = s.getLong(8),
                        lastError = if (s.isNull(9)) null else s.getText(9),
                        lastHealthCheckMs = if (s.isNull(10)) null else s.getLong(10),
                        boundChannelCount = s.getLong(11).toInt(),
                        promotedChannelCount = s.getLong(12).toInt(),
                    ),
                )
            }
        }
        out
    }

    suspend fun upsertBot(botId: Long, username: String?, tokenPlain: String, preset: BotPreset = BotPreset.BALANCED) =
        inTransaction { conn ->
            val sealed = sealer.seal(
                tokenPlain.toByteArray(Charsets.UTF_8),
                sealer.aad("bots", "token_sealed", botId.toString()),
            )
            val now = clockMs()
            conn.prepare(
                """
                INSERT INTO bots(bot_id, username, token_sealed, status, rate_interval_ms, rate_burst, max_parallel, created_at_ms)
                VALUES (?, ?, ?, 'healthy', ?, ?, ?, ?)
                ON CONFLICT(bot_id) DO UPDATE SET
                    username = excluded.username,
                    token_sealed = excluded.token_sealed,
                    status = 'healthy',
                    last_error = NULL
                """.trimIndent(),
            ).use { s ->
                s.bindLong(1, botId)
                if (username == null) s.bindNull(2) else s.bindText(2, username)
                s.bindBlob(3, sealed)
                s.bindLong(4, preset.rateIntervalMs)
                s.bindLong(5, preset.rateBurst.toLong())
                s.bindLong(6, preset.maxParallel.toLong())
                s.bindLong(7, now)
                s.step()
            }
        }

    suspend fun removeBotAndQueueRevoke(botId: Long) = inTransaction { conn ->
        val channels = ArrayList<Long>()
        conn.prepare("SELECT channel_id FROM channel_bot_bindings WHERE bot_id = ? AND is_admin_promoted = 1").use { s ->
            s.bindLong(1, botId)
            while (s.step()) channels.add(s.getLong(0))
        }
        val now = clockMs()
        for (cid in channels) {
            conn.prepare(
                "INSERT OR IGNORE INTO pending_admin_revokes(channel_id, bot_id, attempts, created_at_ms) VALUES (?, ?, 0, ?)",
            ).use { s ->
                s.bindLong(1, cid)
                s.bindLong(2, botId)
                s.bindLong(3, now)
                s.step()
            }
        }
        conn.prepare("DELETE FROM bots WHERE bot_id = ?").use { s ->
            s.bindLong(1, botId)
            s.step()
        }
    }

    suspend fun updateBotRate(botId: Long?, intervalMs: Long, burst: Int, maxParallel: Int) = inTransaction { conn ->
        if (botId == null) {
            conn.prepare("UPDATE bots SET rate_interval_ms = ?, rate_burst = ?, max_parallel = ?").use { s ->
                s.bindLong(1, intervalMs)
                s.bindLong(2, burst.toLong())
                s.bindLong(3, maxParallel.toLong())
                s.step()
            }
        } else {
            conn.prepare("UPDATE bots SET rate_interval_ms = ?, rate_burst = ?, max_parallel = ? WHERE bot_id = ?").use { s ->
                s.bindLong(1, intervalMs)
                s.bindLong(2, burst.toLong())
                s.bindLong(3, maxParallel.toLong())
                s.bindLong(4, botId)
                s.step()
            }
        }
    }

    suspend fun updateBotStatus(botId: Long, status: BotStatus, cooldownUntilMs: Long? = null, error: String? = null) =
        inTransaction { conn ->
            conn.prepare(
                "UPDATE bots SET status = ?, cooldown_until_ms = ?, last_error = ?, last_health_check_ms = ? WHERE bot_id = ?",
            ).use { s ->
                s.bindText(1, status.name.lowercase(Locale.ROOT))
                if (cooldownUntilMs == null) s.bindNull(2) else s.bindLong(2, cooldownUntilMs)
                if (error == null) s.bindNull(3) else s.bindText(3, Redactor.redact(error))
                s.bindLong(4, clockMs())
                s.bindLong(5, botId)
                s.step()
            }
        }

    suspend fun listPendingRevokes(): List<Pair<Long, Long>> = withRead { conn ->
        val out = ArrayList<Pair<Long, Long>>()
        conn.prepare("SELECT channel_id, bot_id FROM pending_admin_revokes ORDER BY created_at_ms ASC").use { s ->
            while (s.step()) out.add(s.getLong(0) to s.getLong(1))
        }
        out
    }

    suspend fun clearPendingRevoke(channelId: Long, botId: Long) = inTransaction { conn ->
        conn.prepare("DELETE FROM pending_admin_revokes WHERE channel_id = ? AND bot_id = ?").use { s ->
            s.bindLong(1, channelId)
            s.bindLong(2, botId)
            s.step()
        }
    }

    suspend fun listShares(): List<ShareItem> = withRead { conn ->
        val now = clockMs()
        val out = ArrayList<ShareItem>()
        conn.prepare(
            """
            SELECT s.id, s.file_id, f.name, s.label, s.token_hash, s.expires_at_ms, s.created_at_ms
            FROM file_shares s LEFT JOIN files f ON f.id = s.file_id
            ORDER BY s.created_at_ms DESC
            """.trimIndent(),
        ).use { s ->
            while (s.step()) {
                val exp = if (s.isNull(5)) null else s.getLong(5)
                val tok = if (s.isNull(4)) "" else s.getText(4)
                out.add(
                    ShareItem(
                        id = Uuids.fromBytes(s.getBlob(0)),
                        fileId = Uuids.fromBytes(s.getBlob(1)),
                        fileName = if (s.isNull(2)) null else s.getText(2),
                        label = if (s.isNull(3)) null else s.getText(3),
                        tokenPreview = Redactor.previewToken(tok),
                        expiresAtMs = exp,
                        createdAtMs = s.getLong(6),
                        isExpired = exp != null && exp < now,
                    ),
                )
            }
        }
        out
    }

    suspend fun revokeShare(shareId: String) = inTransaction { conn ->
        conn.prepare("DELETE FROM file_shares WHERE id = ?").use { s ->
            s.bindBlob(1, Uuids.toBytes(shareId))
            s.step()
        }
    }

    suspend fun upsertTransferJob(job: TransferJob) = inTransaction { conn ->
        val now = clockMs()
        conn.prepare(
            """
            INSERT INTO transfer_jobs(id, kind, file_id, parent_id, local_path, file_name, size_bytes, bytes_done, state, error_message, pause_reason, created_at_ms, updated_at_ms)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                bytes_done = excluded.bytes_done,
                state = excluded.state,
                error_message = excluded.error_message,
                pause_reason = excluded.pause_reason,
                updated_at_ms = excluded.updated_at_ms
            """.trimIndent(),
        ).use { s ->
            s.bindText(1, job.id)
            s.bindText(2, job.kind.name.lowercase(Locale.ROOT))
            job.fileId?.let { s.bindBlob(3, Uuids.toBytes(it)) } ?: s.bindNull(3)
            job.parentId?.let { s.bindBlob(4, Uuids.toBytes(it)) } ?: s.bindNull(4)
            s.bindText(5, job.localUri)
            s.bindText(6, job.name)
            s.bindLong(7, job.sizeBytes)
            s.bindLong(8, job.doneBytes)
            s.bindText(9, job.state.name.lowercase(Locale.ROOT))
            job.error?.let { s.bindText(10, it.message) } ?: s.bindNull(10)
            job.pauseReason?.let { s.bindText(11, it.name.lowercase(Locale.ROOT)) } ?: s.bindNull(11)
            s.bindLong(12, if (job.createdAtMs > 0L) job.createdAtMs else now)
            s.bindLong(13, now)
            s.step()
        }
    }

    suspend fun listTransferJobs(): List<TransferJob> = withRead { conn ->
        val out = ArrayList<TransferJob>()
        conn.prepare(
            """
            SELECT id, kind, file_id, parent_id, local_path, file_name, size_bytes, bytes_done, state, error_message, pause_reason, created_at_ms, updated_at_ms
            FROM transfer_jobs ORDER BY created_at_ms DESC LIMIT 200
            """.trimIndent(),
        ).use { s ->
            while (s.step()) {
                val errText = if (s.isNull(9)) null else s.getText(9)
                out.add(
                    TransferJob(
                        id = s.getText(0),
                        kind = TransferKind.valueOf(s.getText(1).uppercase(Locale.ROOT)),
                        fileId = if (s.isNull(2)) null else Uuids.fromBytes(s.getBlob(2)),
                        parentId = if (s.isNull(3)) null else Uuids.fromBytes(s.getBlob(3)),
                        localUri = s.getText(4),
                        name = s.getText(5),
                        sizeBytes = s.getLong(6),
                        doneBytes = s.getLong(7),
                        state = JobState.valueOf(s.getText(8).uppercase(Locale.ROOT)),
                        pauseReason = if (s.isNull(10)) null else PauseReason.valueOf(s.getText(10).uppercase(Locale.ROOT)),
                        error = errText?.let {
                            vaultline.model.ErrorInfo(
                                code = "TRANSFER_FAILED",
                                category = vaultline.model.ErrorCategory.TRANSFER,
                                message = it,
                                retrySafe = true,
                            )
                        },
                        createdAtMs = s.getLong(11),
                        updatedAtMs = s.getLong(12),
                    ),
                )
            }
        }
        out
    }

    suspend fun resetInFlightJobsOnStartup() = inTransaction { conn ->
        conn.execSQL("UPDATE transfer_jobs SET state = 'queued' WHERE state IN ('running', 'verifying')")
    }

    suspend fun pauseInFlightJobsForSwitch() = inTransaction { conn ->
        val now = clockMs()
        conn.prepare(
            """
            UPDATE transfer_jobs
            SET state = 'paused', pause_reason = 'system', updated_at_ms = ?
            WHERE state IN ('queued', 'running', 'verifying')
            """.trimIndent(),
        ).use { s ->
            s.bindLong(1, now)
            s.step()
        }
    }

    suspend fun walCheckpoint() = withContext(writeDispatcher) {
        val c = writeConn ?: return@withContext
        runCatching { c.execSQL("PRAGMA wal_checkpoint(TRUNCATE)") }
    }

    /**
     * Merges catalog tables (channels, files, file_parts, file_shares) from a validated staging DB
     * into this live database without ever overwriting mtproto_sessions, app_settings (tg_api_sealed),
     * signed-in account_profile fields, bots, proxies, transfer_jobs, cache_entries, or offline_pins.
     */
    suspend fun mergeCatalogFrom(stagingDbFile: File, backupDir: File) {
        mergeCatalogFromDetailed(stagingDbFile, backupDir)
    }

    suspend fun mergeCatalogFromDetailed(stagingDbFile: File, backupDir: File): MergeCatalogOutcome = withContext(writeDispatcher) {
        val conn = checkNotNull(writeConn) { "Database is not open" }
        require(stagingDbFile.exists()) { "Staging database does not exist: ${stagingDbFile.name}" }
        runCatching { conn.execSQL("PRAGMA wal_checkpoint(TRUNCATE)") }
        backupDir.mkdirs()
        val backupTarget = File(backupDir, "pre_import_${clockMs()}.db")
        val escapedBackup = backupTarget.absolutePath.replace("'", "''")
        runCatching { conn.execSQL("VACUUM INTO '$escapedBackup'") }
        val oldBackups = backupDir.listFiles { f -> f.name.startsWith("pre_import_") && f.name.endsWith(".db") }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
        oldBackups.drop(3).forEach { runCatching { it.delete() } }

        val escapedStaging = stagingDbFile.absolutePath.replace("'", "''")
        conn.execSQL("ATTACH DATABASE '$escapedStaging' AS staging_import")
        try {
            conn.execSQL("BEGIN IMMEDIATE")
            try {
                val signedInUid = conn.prepare(
                    "SELECT tg_user_id FROM account_profile WHERE id = 'default'",
                ).use { s -> if (s.step() && !s.isNull(0)) s.getLong(0) else null }
                val stagedUid = conn.prepare(
                    "SELECT tg_user_id FROM staging_import.account_profile WHERE id = 'default'",
                ).use { s -> if (s.step() && !s.isNull(0)) s.getLong(0) else null }
                val indexChannelId = conn.prepare(
                    "SELECT index_channel_id FROM account_profile WHERE id = 'default'",
                ).use { s -> if (s.step() && !s.isNull(0)) s.getLong(0) else null }
                val mismatch = signedInUid != null && stagedUid != null && signedInUid != stagedUid

                // Only populate account_profile.tg_user_id if no Telegram account is currently signed in.
                if (signedInUid == null) {
                    if (stagedUid != null) {
                        conn.prepare(
                            "UPDATE account_profile SET tg_user_id = ?, read_only_mode = 0, updated_at_ms = ? WHERE id = 'default'",
                        ).use { s ->
                            s.bindLong(1, stagedUid)
                            s.bindLong(2, clockMs())
                            s.step()
                        }
                    } else {
                        conn.execSQL("UPDATE account_profile SET read_only_mode = 0 WHERE id = 'default'")
                    }
                } else {
                    conn.execSQL("UPDATE account_profile SET read_only_mode = 0 WHERE id = 'default'")
                }

                // Merge channels while preserving any existing access_hash, is_selected, prefix, and rollover settings.
                // Never INSERT a row with is_selected = 1 directly because idx_channels_one_selected allows at most
                // ONE row with is_selected = 1 globally — including when the index channel currently holds that flag.
                val existingSelectedId = conn.prepare(
                    "SELECT channel_id FROM channels WHERE is_selected = 1 LIMIT 1",
                ).use { s -> if (s.step()) s.getLong(0) else null }
                val hasSelectedStorage = existingSelectedId != null && existingSelectedId != indexChannelId
                var preferredImportedSelectedId: Long? = null
                val boundChannelIds = LinkedHashSet<Long>()
                data class StagedCh(val id: Long, val title: String, val isSelected: Boolean, val createdMs: Long, val updatedMs: Long)
                val stagedChannels = ArrayList<StagedCh>()
                conn.prepare(
                    "SELECT channel_id, title, is_selected, created_at_ms, updated_at_ms FROM staging_import.channels",
                ).use { s ->
                    while (s.step()) {
                        stagedChannels.add(
                            StagedCh(s.getLong(0), s.getText(1), s.getLong(2) != 0L, s.getLong(3), s.getLong(4)),
                        )
                    }
                }
                for (ch in stagedChannels) {
                    boundChannelIds.add(ch.id)
                    if (ch.isSelected && preferredImportedSelectedId == null && ch.id != indexChannelId) {
                        preferredImportedSelectedId = ch.id
                    }
                    val existingTitle = conn.prepare("SELECT title FROM channels WHERE channel_id = ?").use { s ->
                        s.bindLong(1, ch.id)
                        if (s.step()) s.getText(0) else null
                    }
                    if (existingTitle != null) {
                        val incomingGeneric = ch.title.isBlank() || ch.title == "Channel ${ch.id}"
                        val existingIsReal = existingTitle.isNotBlank() && existingTitle != "Channel ${ch.id}"
                        val titleToKeep = if (incomingGeneric && existingIsReal) existingTitle else ch.title.ifBlank { existingTitle }
                        conn.prepare("UPDATE channels SET title = ?, updated_at_ms = ? WHERE channel_id = ?").use { s ->
                            s.bindText(1, titleToKeep)
                            s.bindLong(2, ch.updatedMs)
                            s.bindLong(3, ch.id)
                            s.step()
                        }
                    } else {
                        conn.prepare(
                            """
                            INSERT INTO channels(channel_id, title, is_selected, created_at_ms, updated_at_ms)
                            VALUES (?, ?, 0, ?, ?)
                            """.trimIndent(),
                        ).use { s ->
                            s.bindLong(1, ch.id)
                            s.bindText(2, ch.title.ifBlank { "Channel ${ch.id}" })
                            s.bindLong(3, ch.createdMs)
                            s.bindLong(4, ch.updatedMs)
                            s.step()
                        }
                    }
                }

                // Auto-register any channel referenced by imported file_parts that had no channels row.
                val nowMs = clockMs()
                conn.prepare("SELECT DISTINCT channel_id FROM staging_import.file_parts").use { s ->
                    while (s.step()) {
                        boundChannelIds.add(s.getLong(0))
                    }
                }
                for (cid in boundChannelIds) {
                    val exists = conn.prepare("SELECT 1 FROM channels WHERE channel_id = ?").use { s ->
                        s.bindLong(1, cid)
                        s.step()
                    }
                    if (!exists) {
                        conn.prepare(
                            """
                            INSERT INTO channels(channel_id, title, is_selected, created_at_ms, updated_at_ms)
                            VALUES (?, ?, 0, ?, ?)
                            """.trimIndent(),
                        ).use { s ->
                            s.bindLong(1, cid)
                            s.bindText(2, "Channel $cid")
                            s.bindLong(3, nowMs)
                            s.bindLong(4, nowMs)
                            s.step()
                        }
                    }
                }

                // Track existing files & active names to avoid idx_files_unique_active_name and FK collisions.
                val existingFileIds = HashSet<String>()
                val activeNames = HashSet<Pair<String?, String>>()
                conn.prepare("SELECT id, parent_id, name, status FROM files").use { s ->
                    while (s.step()) {
                        val idStr = Uuids.fromBytes(s.getBlob(0)).lowercase(Locale.ROOT)
                        existingFileIds.add(idStr)
                        val status = s.getText(3)
                        if (status == "active") {
                            val pStr = if (s.isNull(1)) null else Uuids.fromBytes(s.getBlob(1)).lowercase(Locale.ROOT)
                            activeNames.add(pStr to s.getText(2))
                        }
                    }
                }

                data class StagedFile(
                    val idBytes: ByteArray,
                    val idStr: String,
                    val parentBytes: ByteArray?,
                    val parentStr: String?,
                    val name: String,
                    val kind: String,
                    val mime: String,
                    val category: String,
                    val sizeBytes: Long,
                    val hashAlg: String?,
                    val hashVal: String?,
                    val isEncrypted: Long,
                    val status: String,
                    val trashedMs: Long?,
                    val isBookmarked: Long,
                    val viewPosMs: Long,
                    val viewDurMs: Long,
                    val updatedMs: Long,
                    val createdMs: Long,
                )
                val stagedFiles = ArrayList<StagedFile>()
                conn.prepare(
                    """
                    SELECT id, parent_id, name, kind, mime_type, category, size_bytes, hash_alg, hash_value,
                           is_encrypted, status, trashed_at_ms, is_bookmarked, view_position_ms, view_duration_ms,
                           updated_at_ms, created_at_ms
                    FROM staging_import.files
                    ORDER BY CASE WHEN kind = 'folder' THEN 0 ELSE 1 END, rowid ASC
                    """.trimIndent(),
                ).use { s ->
                    while (s.step()) {
                        val idB = s.getBlob(0)
                        val pB = if (s.isNull(1)) null else s.getBlob(1)
                        stagedFiles.add(
                            StagedFile(
                                idBytes = idB,
                                idStr = Uuids.fromBytes(idB).lowercase(Locale.ROOT),
                                parentBytes = pB,
                                parentStr = pB?.let { Uuids.fromBytes(it).lowercase(Locale.ROOT) },
                                name = s.getText(2),
                                kind = s.getText(3),
                                mime = s.getText(4),
                                category = s.getText(5),
                                sizeBytes = s.getLong(6),
                                hashAlg = if (s.isNull(7)) null else s.getText(7),
                                hashVal = if (s.isNull(8)) null else s.getText(8),
                                isEncrypted = s.getLong(9),
                                status = s.getText(10),
                                trashedMs = if (s.isNull(11)) null else s.getLong(11),
                                isBookmarked = s.getLong(12),
                                viewPosMs = s.getLong(13),
                                viewDurMs = s.getLong(14),
                                updatedMs = s.getLong(15),
                                createdMs = s.getLong(16),
                            ),
                        )
                    }
                }
                val byId = stagedFiles.associateBy { it.idStr }
                val ordered = ArrayList<StagedFile>(stagedFiles.size)
                val visited = HashSet<String>(stagedFiles.size * 2)
                val visiting = HashSet<String>()
                fun visit(f: StagedFile) {
                    if (f.idStr in visited || !visiting.add(f.idStr)) return
                    val p = f.parentStr
                    if (p != null && p != f.idStr) byId[p]?.let { visit(it) }
                    visiting.remove(f.idStr)
                    if (visited.add(f.idStr)) ordered.add(f)
                }
                stagedFiles.forEach { if (it.kind == "folder") visit(it) }
                stagedFiles.forEach { visit(it) }

                for (f in ordered) {
                    if (f.idStr in existingFileIds) continue
                    val safeParentStr = f.parentStr?.takeIf { it != f.idStr && it in existingFileIds }
                    val safeParentBytes = if (safeParentStr == null) null else Uuids.toBytes(safeParentStr)
                    val safeName = if (f.status == "active") {
                        var candidate = f.name
                        if ((safeParentStr to candidate) in activeNames) {
                            val dot = f.name.lastIndexOf('.')
                            val base = if (dot > 0) f.name.substring(0, dot) else f.name
                            val ext = if (dot > 0) f.name.substring(dot) else ""
                            var n = 1
                            candidate = "$base (${f.idStr.take(6)})$ext"
                            while ((safeParentStr to candidate) in activeNames) {
                                n++
                                candidate = "$base (${f.idStr.take(6)}-$n)$ext"
                            }
                        }
                        activeNames.add(safeParentStr to candidate)
                        candidate
                    } else {
                        f.name
                    }
                    conn.prepare(
                        """
                        INSERT OR IGNORE INTO files(
                            id, parent_id, name, kind, mime_type, category, size_bytes, hash_alg, hash_value,
                            is_encrypted, status, trashed_at_ms, is_bookmarked, view_position_ms, view_duration_ms,
                            updated_at_ms, created_at_ms
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """.trimIndent(),
                    ).use { s ->
                        s.bindBlob(1, f.idBytes)
                        if (safeParentBytes == null) s.bindNull(2) else s.bindBlob(2, safeParentBytes)
                        s.bindText(3, safeName)
                        s.bindText(4, f.kind)
                        s.bindText(5, f.mime)
                        s.bindText(6, f.category)
                        s.bindLong(7, f.sizeBytes)
                        if (f.hashAlg == null) s.bindNull(8) else s.bindText(8, f.hashAlg)
                        if (f.hashVal == null) s.bindNull(9) else s.bindText(9, f.hashVal)
                        s.bindLong(10, f.isEncrypted)
                        s.bindText(11, f.status)
                        if (f.trashedMs == null) s.bindNull(12) else s.bindLong(12, f.trashedMs)
                        s.bindLong(13, f.isBookmarked)
                        s.bindLong(14, f.viewPosMs)
                        s.bindLong(15, f.viewDurMs)
                        s.bindLong(16, f.updatedMs)
                        s.bindLong(17, f.createdMs)
                        s.step()
                    }
                    existingFileIds.add(f.idStr)
                }

                // Merge file_parts safely (ignoring duplicates on (file_id, part_no) or (channel_id, message_id)).
                conn.execSQL(
                    """
                    INSERT OR IGNORE INTO file_parts(
                        file_id, part_no, channel_id, message_id, plain_size, stored_size, checksum, salt, block_hashes
                    )
                    SELECT p.file_id, p.part_no, p.channel_id, p.message_id, p.plain_size, p.stored_size, p.checksum, p.salt, p.block_hashes
                    FROM staging_import.file_parts p
                    WHERE EXISTS (SELECT 1 FROM files f WHERE f.id = p.file_id)
                    """.trimIndent(),
                )

                // Merge file_shares safely.
                conn.execSQL(
                    """
                    INSERT OR IGNORE INTO file_shares(id, file_id, label, token_hash, expires_at_ms, created_at_ms)
                    SELECT s.id, s.file_id, s.label, s.token_hash, s.expires_at_ms, s.created_at_ms
                    FROM staging_import.file_shares s
                    WHERE EXISTS (SELECT 1 FROM files f WHERE f.id = s.file_id)
                    """.trimIndent(),
                )

                // Ensure at least one non-index storage channel is selected when no storage channel is currently selected.
                // Clear any existing is_selected = 1 row (e.g., if the index channel held the flag) to avoid SQLITE_CONSTRAINT_UNIQUE (2067).
                if (!hasSelectedStorage) {
                    val targetCid = preferredImportedSelectedId ?: boundChannelIds.firstOrNull { it != indexChannelId }
                    if (targetCid != null) {
                        conn.execSQL("UPDATE channels SET is_selected = 0 WHERE is_selected = 1")
                        conn.prepare("UPDATE channels SET is_selected = 1, updated_at_ms = ? WHERE channel_id = ?").use { s ->
                            s.bindLong(1, nowMs)
                            s.bindLong(2, targetCid)
                            s.step()
                        }
                    }
                }

                // Recompute cached part_count_est from merged file_parts.
                conn.execSQL(
                    """
                    UPDATE channels
                    SET part_count_est = (
                        SELECT COUNT(*) FROM file_parts p WHERE p.channel_id = channels.channel_id
                    )
                    """.trimIndent(),
                )

                conn.execSQL("INSERT INTO files_fts(files_fts) VALUES('rebuild')")
                conn.execSQL("COMMIT")
                MergeCatalogOutcome(
                    sourceUserId = stagedUid,
                    activeUserId = signedInUid,
                    sourceAccountMismatch = mismatch,
                    boundChannelIds = boundChannelIds.toList(),
                )
            } catch (t: Throwable) {
                runCatching { conn.execSQL("ROLLBACK") }
                throw t
            }
        } finally {
            runCatching { conn.execSQL("DETACH DATABASE staging_import") }
            runCatching { conn.execSQL("PRAGMA wal_checkpoint(TRUNCATE)") }
        }
    }

    suspend fun listBackupRules(): List<BackupRule> = withRead { conn ->
        val out = ArrayList<BackupRule>()
        conn.prepare(
            "SELECT id, folder_uri, target_parent_id, wifi_only, charging_only, min_battery_pct, exclusions_json, interval_minutes, enabled, folder_template, sort_by_mime FROM backup_rules ORDER BY id",
        ).use { s ->
            while (s.step()) {
                val excl = runCatching { json.decodeFromString<List<String>>(s.getText(6)) }.getOrDefault(emptyList())
                out.add(
                    BackupRule(
                        id = s.getText(0),
                        folderUri = s.getText(1),
                        targetParentId = if (s.isNull(2)) null else Uuids.fromBytes(s.getBlob(2)),
                        wifiOnly = s.getLong(3) != 0L,
                        chargingOnly = s.getLong(4) != 0L,
                        minBatteryPct = s.getLong(5).toInt(),
                        exclusions = excl,
                        intervalMinutes = s.getLong(7).toInt(),
                        enabled = s.getLong(8) != 0L,
                        folderTemplate = if (s.isNull(9)) "Backups/{device}/{yyyy}/{mm}" else s.getText(9),
                        sortByMime = s.getLong(10) != 0L,
                    ),
                )
            }
        }
        out
    }

    suspend fun upsertBackupRule(rule: BackupRule) = inTransaction { conn ->
        conn.prepare(
            """
            INSERT INTO backup_rules(id, folder_uri, target_parent_id, wifi_only, charging_only, min_battery_pct, exclusions_json, interval_minutes, enabled, folder_template, sort_by_mime)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                folder_uri = excluded.folder_uri,
                target_parent_id = excluded.target_parent_id,
                wifi_only = excluded.wifi_only,
                charging_only = excluded.charging_only,
                min_battery_pct = excluded.min_battery_pct,
                exclusions_json = excluded.exclusions_json,
                interval_minutes = excluded.interval_minutes,
                enabled = excluded.enabled,
                folder_template = excluded.folder_template,
                sort_by_mime = excluded.sort_by_mime
            """.trimIndent(),
        ).use { s ->
            s.bindText(1, rule.id)
            s.bindText(2, rule.folderUri)
            rule.targetParentId?.let { s.bindBlob(3, Uuids.toBytes(it)) } ?: s.bindNull(3)
            s.bindLong(4, if (rule.wifiOnly) 1L else 0L)
            s.bindLong(5, if (rule.chargingOnly) 1L else 0L)
            s.bindLong(6, rule.minBatteryPct.toLong())
            s.bindText(7, json.encodeToString(rule.exclusions))
            s.bindLong(8, rule.intervalMinutes.toLong())
            s.bindLong(9, if (rule.enabled) 1L else 0L)
            s.bindText(10, rule.folderTemplate)
            s.bindLong(11, if (rule.sortByMime) 1L else 0L)
            s.step()
        }
    }

    suspend fun deleteBackupRule(id: String) = inTransaction { conn ->
        conn.prepare("DELETE FROM backup_rules WHERE id = ?").use { s ->
            s.bindText(1, id)
            s.step()
        }
    }

    suspend fun listProxies(): List<ProxyItem> = withRead { conn ->
        val out = ArrayList<ProxyItem>()
        conn.prepare(
            "SELECT id, label, kind, host, port, username, is_active, last_latency_ms FROM proxies ORDER BY is_active DESC, label ASC",
        ).use { s ->
            while (s.step()) {
                out.add(
                    ProxyItem(
                        id = s.getText(0),
                        label = s.getText(1),
                        kind = ProxyKind.valueOf(s.getText(2).uppercase(Locale.ROOT)),
                        host = s.getText(3),
                        port = s.getLong(4).toInt(),
                        username = if (s.isNull(5)) null else s.getText(5),
                        isActive = s.getLong(6) != 0L,
                        lastLatencyMs = if (s.isNull(7)) null else s.getLong(7),
                    ),
                )
            }
        }
        out
    }

    suspend fun upsertProxy(proxy: ProxyItem, secretPlain: String? = null) = inTransaction { conn ->
        if (proxy.isActive) conn.execSQL("UPDATE proxies SET is_active = 0")
        val sealed = secretPlain?.takeIf { it.isNotEmpty() }?.let {
            sealer.seal(it.toByteArray(Charsets.UTF_8), sealer.aad("proxies", "secret_sealed", proxy.id))
        }
        conn.prepare(
            """
            INSERT INTO proxies(id, label, kind, host, port, username, secret_sealed, is_active, last_latency_ms)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                label = excluded.label,
                kind = excluded.kind,
                host = excluded.host,
                port = excluded.port,
                username = excluded.username,
                secret_sealed = COALESCE(excluded.secret_sealed, proxies.secret_sealed),
                is_active = excluded.is_active,
                last_latency_ms = excluded.last_latency_ms
            """.trimIndent(),
        ).use { s ->
            s.bindText(1, proxy.id)
            s.bindText(2, proxy.label)
            s.bindText(3, proxy.kind.name.lowercase(Locale.ROOT))
            s.bindText(4, proxy.host)
            s.bindLong(5, proxy.port.toLong())
            proxy.username?.let { s.bindText(6, it) } ?: s.bindNull(6)
            if (sealed == null) s.bindNull(7) else s.bindBlob(7, sealed)
            s.bindLong(8, if (proxy.isActive) 1L else 0L)
            proxy.lastLatencyMs?.let { s.bindLong(9, it) } ?: s.bindNull(9)
            s.step()
        }
    }

    suspend fun deleteProxy(id: String) = inTransaction { conn ->
        conn.prepare("DELETE FROM proxies WHERE id = ?").use { s ->
            s.bindText(1, id)
            s.step()
        }
    }

    suspend fun getSettings(): AppSettingsSnapshot = withRead { conn ->
        val raw = conn.prepare("SELECT value_json FROM app_settings WHERE key = 'app'").use { s ->
            if (s.step()) s.getText(0) else null
        }
        raw?.let { runCatching { json.decodeFromString<AppSettingsSnapshot>(it) }.getOrNull() }
            ?: AppSettingsSnapshot()
    }

    suspend fun saveSettings(snapshot: AppSettingsSnapshot) = inTransaction { conn ->
        conn.prepare(
            """
            INSERT INTO app_settings(key, value_json, updated_at_ms) VALUES ('app', ?, ?)
            ON CONFLICT(key) DO UPDATE SET value_json = excluded.value_json, updated_at_ms = excluded.updated_at_ms
            """.trimIndent(),
        ).use { s ->
            s.bindText(1, json.encodeToString(snapshot))
            s.bindLong(2, clockMs())
            s.step()
        }
    }

    suspend fun getSettingString(key: String): String? = withRead { conn ->
        conn.prepare("SELECT value_json FROM app_settings WHERE key = ?").use { s ->
            s.bindText(1, key)
            if (s.step()) s.getText(0) else null
        }
    }

    suspend fun putSettingString(key: String, value: String) = inTransaction { conn ->
        conn.prepare(
            """
            INSERT INTO app_settings(key, value_json, updated_at_ms) VALUES (?, ?, ?)
            ON CONFLICT(key) DO UPDATE SET value_json = excluded.value_json, updated_at_ms = excluded.updated_at_ms
            """.trimIndent(),
        ).use { s ->
            s.bindText(1, key)
            s.bindText(2, value)
            s.bindLong(3, clockMs())
            s.step()
        }
    }

    suspend fun getStorageSummary(): StorageSummary = withRead { conn ->
        val totalFiles = querySingleLong(conn, "SELECT COUNT(*) FROM files WHERE status = 'active' AND kind = 'file'")
        val totalFolders = querySingleLong(conn, "SELECT COUNT(*) FROM files WHERE status = 'active' AND kind = 'folder'")
        val totalParts = querySingleLong(conn, "SELECT COUNT(*) FROM file_parts")
        val totalBytes = querySingleLong(conn, "SELECT COALESCE(SUM(size_bytes), 0) FROM files WHERE status = 'active' AND kind = 'file'")
        val trashedFiles = querySingleLong(conn, "SELECT COUNT(*) FROM files WHERE status = 'trashed'")
        val missingSize = querySingleLong(conn, "SELECT COUNT(*) FROM file_parts WHERE plain_size IS NULL")
        val encrypted = querySingleLong(conn, "SELECT COUNT(*) FROM files WHERE is_encrypted = 1")
        val pendingPurge = querySingleLong(conn, "SELECT COUNT(*) FROM pending_tg_deletes")
        val activeChannel = querySingleText(conn, "SELECT title FROM channels WHERE is_selected = 1 LIMIT 1")
        val lastSync = conn.prepare("SELECT last_sync_at_ms FROM sync_state WHERE id = 1").use { s ->
            if (s.step() && !s.isNull(0)) s.getLong(0) else null
        }
        val rawBreakdown = LinkedHashMap<FileCategory, Pair<Long, Long>>()
        FileCategory.entries.forEach { rawBreakdown[it] = 0L to 0L }
        conn.prepare(
            """
            SELECT category, COUNT(*), COALESCE(SUM(size_bytes), 0)
            FROM files
            WHERE status = 'active' AND kind = 'file'
            GROUP BY category
            """.trimIndent(),
        ).use { s ->
            while (s.step()) {
                val catName = s.getText(0).uppercase(Locale.ROOT)
                val cat = runCatching { FileCategory.valueOf(catName) }.getOrDefault(FileCategory.OTHER)
                val prev = rawBreakdown[cat] ?: (0L to 0L)
                rawBreakdown[cat] = (prev.first + s.getLong(1)) to (prev.second + s.getLong(2))
            }
        }
        val orderedCats = listOf(
            FileCategory.VIDEO,
            FileCategory.IMAGE,
            FileCategory.AUDIO,
            FileCategory.DOCUMENT,
            FileCategory.ARCHIVE,
            FileCategory.OTHER,
        )
        val breakdown = orderedCats.map { cat ->
            val (cnt, bytes) = rawBreakdown[cat] ?: (0L to 0L)
            CategoryStorageStat(category = cat, fileCount = cnt, totalBytes = bytes)
        }
        StorageSummary(
            totalFiles = totalFiles,
            totalFolders = totalFolders,
            totalParts = totalParts,
            totalBytes = totalBytes,
            trashedFiles = trashedFiles,
            missingPartSizeCount = missingSize,
            encryptedCount = encrypted,
            pendingPurgeCount = pendingPurge,
            activeChannelTitle = activeChannel,
            lastSyncAtMs = lastSync,
            categoryBreakdown = breakdown,
        )
    }

    suspend fun getSyncStatus(): SyncStatus = withRead { conn ->
        val indexId = conn.prepare("SELECT index_channel_id FROM account_profile WHERE id = 'default'").use { s ->
            if (s.step() && !s.isNull(0)) s.getLong(0) else null
        }
        val pending = querySingleLong(conn, "SELECT COUNT(*) FROM sync_outbox WHERE flushed = 0").toInt()
        conn.prepare(
            "SELECT device_id, lamport_clock, last_snapshot_msg_id, last_delta_msg_id, ops_since_snapshot, last_sync_at_ms FROM sync_state WHERE id = 1",
        ).use { s ->
            if (s.step()) {
                SyncStatus(
                    deviceId = s.getText(0),
                    lamportClock = s.getLong(1),
                    indexChannelId = indexId,
                    lastSnapshotMsgId = if (s.isNull(2)) null else s.getLong(2).toInt(),
                    lastDeltaMsgId = if (s.isNull(3)) null else s.getLong(3).toInt(),
                    opsSinceSnapshot = s.getLong(4).toInt(),
                    pendingOutboxCount = pending,
                    lastSyncAtMs = if (s.isNull(5)) null else s.getLong(5),
                )
            } else {
                SyncStatus("unknown", 0L, indexId, null, null, 0, pending, null)
            }
        }
    }

    suspend fun listSyncOutbox(limit: Int = 100): List<SyncOutboxItem> = withRead { conn ->
        val out = ArrayList<SyncOutboxItem>()
        conn.prepare("SELECT op_id, lamport_ts, op_kind, flushed, created_at_ms FROM sync_outbox ORDER BY lamport_ts DESC LIMIT ?").use { s ->
            s.bindLong(1, limit.coerceIn(1, 500).toLong())
            while (s.step()) {
                out.add(SyncOutboxItem(s.getText(0), s.getLong(1), s.getText(2), s.getLong(3) != 0L, s.getLong(4)))
            }
        }
        out
    }

    suspend fun getCacheStats(quotaBytes: Long): CacheStats = withRead { conn ->
        val map = LinkedHashMap<CacheCategory, Long>()
        CacheCategory.entries.forEach { map[it] = 0L }
        conn.prepare("SELECT category, COALESCE(SUM(size_bytes), 0) FROM cache_entries GROUP BY category").use { s ->
            while (s.step()) {
                val cat = runCatching { CacheCategory.valueOf(s.getText(0).uppercase(Locale.ROOT)) }.getOrNull()
                if (cat != null) map[cat] = s.getLong(1)
            }
        }
        val reclaimable = querySingleLong(conn, "SELECT COALESCE(SUM(size_bytes), 0) FROM cache_entries WHERE is_pinned = 0 AND category != 'log'")
        val pinned = querySingleLong(conn, "SELECT COALESCE(SUM(size_bytes), 0) FROM cache_entries WHERE is_pinned = 1")
        CacheStats(map, dbFile.length(), quotaBytes, reclaimable, pinnedBytes = pinned)
    }

    suspend fun upsertCacheEntry(
        path: String,
        category: CacheCategory,
        sizeBytes: Long,
        isPinned: Boolean = false,
        lastAccessedMs: Long = clockMs(),
    ) = inTransaction { conn ->
        val catStr = category.name.lowercase(Locale.ROOT)
        conn.prepare(
            """
            INSERT INTO cache_entries(path, category, size_bytes, last_accessed_ms, is_pinned)
            VALUES (?, ?, ?, ?, ?)
            ON CONFLICT(path) DO UPDATE SET
                category = excluded.category,
                size_bytes = excluded.size_bytes,
                last_accessed_ms = excluded.last_accessed_ms,
                is_pinned = excluded.is_pinned
            """.trimIndent(),
        ).use { s ->
            s.bindText(1, path)
            s.bindText(2, catStr)
            s.bindLong(3, sizeBytes.coerceAtLeast(0L))
            s.bindLong(4, lastAccessedMs)
            s.bindLong(5, if (isPinned) 1L else 0L)
            s.step()
        }
    }

    suspend fun touchCacheEntry(path: String, nowMs: Long = clockMs()) = inTransaction { conn ->
        conn.prepare("UPDATE cache_entries SET last_accessed_ms = ? WHERE path = ?").use { s ->
            s.bindLong(1, nowMs)
            s.bindText(2, path)
            s.step()
        }
    }

    suspend fun clearCacheEntries(
        categories: Set<CacheCategory>,
        includePinned: Boolean = false,
    ): List<String> = inTransaction { conn ->
        if (categories.isEmpty()) return@inTransaction emptyList()
        val catNames = categories.map { it.name.lowercase(Locale.ROOT) }
        val placeholders = catNames.joinToString(",") { "?" }
        val pinClause = if (includePinned) "" else " AND is_pinned = 0"
        val paths = ArrayList<String>()
        conn.prepare("SELECT path FROM cache_entries WHERE category IN ($placeholders)$pinClause").use { s ->
            catNames.forEachIndexed { idx, name -> s.bindText(idx + 1, name) }
            while (s.step()) paths.add(s.getText(0))
        }
        conn.prepare("DELETE FROM cache_entries WHERE category IN ($placeholders)$pinClause").use { s ->
            catNames.forEachIndexed { idx, name -> s.bindText(idx + 1, name) }
            s.step()
        }
        paths
    }

    suspend fun clearCacheEntriesByPaths(
        paths: Collection<String>,
        includePinned: Boolean = false,
    ): List<String> = inTransaction { conn ->
        if (paths.isEmpty()) return@inTransaction emptyList()
        val deleted = ArrayList<String>(paths.size)
        val pinClause = if (includePinned) "" else " AND is_pinned = 0"
        conn.prepare("DELETE FROM cache_entries WHERE path = ?$pinClause").use { del ->
            conn.prepare("SELECT changes()").use { ch ->
                for (path in paths) {
                    del.reset()
                    del.bindText(1, path)
                    del.step()
                    ch.reset()
                    if (ch.step() && ch.getLong(0) > 0L) deleted.add(path)
                }
            }
        }
        deleted
    }

    suspend fun listCachePaths(categories: Set<CacheCategory>? = null): Set<String> = withRead { conn ->
        val out = HashSet<String>()
        if (categories.isNullOrEmpty()) {
            conn.prepare("SELECT path FROM cache_entries").use { s ->
                while (s.step()) out.add(s.getText(0))
            }
        } else {
            val catNames = categories.map { it.name.lowercase(Locale.ROOT) }
            val placeholders = catNames.joinToString(",") { "?" }
            conn.prepare("SELECT path FROM cache_entries WHERE category IN ($placeholders)").use { s ->
                catNames.forEachIndexed { idx, name -> s.bindText(idx + 1, name) }
                while (s.step()) out.add(s.getText(0))
            }
        }
        out
    }

    suspend fun listPinnedCachePaths(): Set<String> = withRead { conn ->
        val out = HashSet<String>()
        conn.prepare("SELECT path FROM cache_entries WHERE is_pinned = 1").use { s ->
            while (s.step()) out.add(s.getText(0))
        }
        out
    }

    suspend fun evictCacheLru(
        maxTotalBytes: Long,
        categoryMaxBytes: Map<CacheCategory, Long> = emptyMap(),
        keepThumbnailsWhenFull: Boolean = true,
    ): List<String> = inTransaction { conn ->
        val evicted = LinkedHashSet<String>()
        val nowRows = ArrayList<CacheEntryRow>()
        conn.prepare(
            "SELECT path, category, size_bytes, last_accessed_ms, is_pinned FROM cache_entries ORDER BY last_accessed_ms ASC",
        ).use { s ->
            while (s.step()) {
                val cat = runCatching { CacheCategory.valueOf(s.getText(1).uppercase(Locale.ROOT)) }.getOrNull() ?: continue
                nowRows.add(
                    CacheEntryRow(
                        path = s.getText(0),
                        category = cat,
                        sizeBytes = s.getLong(2),
                        lastAccessedMs = s.getLong(3),
                        isPinned = s.getLong(4) != 0L,
                    ),
                )
            }
        }
        val catTotals = HashMap<CacheCategory, Long>()
        for (row in nowRows) {
            catTotals[row.category] = (catTotals[row.category] ?: 0L) + row.sizeBytes
        }
        // Per-category caps first (skipping pinned items and logs).
        for ((cat, limit) in categoryMaxBytes) {
            if (limit <= 0L || cat == CacheCategory.LOG || cat == CacheCategory.OFFLINE) continue
            var total = catTotals[cat] ?: 0L
            if (total <= limit) continue
            for (row in nowRows) {
                if (total <= limit) break
                if (row.category == cat && !row.isPinned && row.path !in evicted) {
                    evicted.add(row.path)
                    total -= row.sizeBytes
                }
            }
            catTotals[cat] = total
        }
        // Total LRU cap (respecting keepThumbnailsWhenFull when possible).
        if (maxTotalBytes > 0L) {
            var totalAll = nowRows.filter {
                it.path !in evicted && it.category != CacheCategory.LOG && it.category != CacheCategory.OFFLINE && !it.isPinned
            }.sumOf { it.sizeBytes }
            if (totalAll > maxTotalBytes) {
                for (row in nowRows) {
                    if (totalAll <= maxTotalBytes) break
                    if (row.path in evicted || row.isPinned || row.category == CacheCategory.LOG || row.category == CacheCategory.OFFLINE) continue
                    if (keepThumbnailsWhenFull && row.category == CacheCategory.THUMBNAIL) continue
                    evicted.add(row.path)
                    totalAll -= row.sizeBytes
                }
            }
            // If still over budget even after non-thumbnails are gone, trim thumbnails too.
            if (totalAll > maxTotalBytes) {
                for (row in nowRows) {
                    if (totalAll <= maxTotalBytes) break
                    if (row.path in evicted || row.isPinned || row.category == CacheCategory.LOG || row.category == CacheCategory.OFFLINE) continue
                    evicted.add(row.path)
                    totalAll -= row.sizeBytes
                }
            }
        }
        if (evicted.isNotEmpty()) {
            conn.prepare("DELETE FROM cache_entries WHERE path = ?").use { del ->
                for (p in evicted) {
                    del.reset()
                    del.bindText(1, p)
                    del.step()
                }
            }
        }
        evicted.toList()
    }

    suspend fun loadFileViewerMeta(fileId: String): FileViewerMeta? = withRead { conn ->
        conn.prepare(
            "SELECT last_page, page_count, rotation_deg, width_px, height_px, duration_ms, updated_at_ms FROM file_viewer_meta WHERE file_id = ?",
        ).use { s ->
            s.bindBlob(1, Uuids.toBytes(fileId))
            if (s.step()) {
                FileViewerMeta(
                    fileId = fileId,
                    lastPage = s.getLong(0).toInt(),
                    pageCount = s.getLong(1).toInt(),
                    rotationDeg = s.getLong(2).toInt(),
                    widthPx = s.getLong(3).toInt(),
                    heightPx = s.getLong(4).toInt(),
                    durationMs = s.getLong(5),
                    updatedAtMs = s.getLong(6),
                )
            } else {
                null
            }
        }
    }

    suspend fun saveFileViewerMeta(meta: FileViewerMeta) = inTransaction { conn ->
        conn.prepare(
            """
            INSERT INTO file_viewer_meta(file_id, last_page, page_count, rotation_deg, width_px, height_px, duration_ms, updated_at_ms)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(file_id) DO UPDATE SET
                last_page = excluded.last_page,
                page_count = excluded.page_count,
                rotation_deg = excluded.rotation_deg,
                width_px = excluded.width_px,
                height_px = excluded.height_px,
                duration_ms = excluded.duration_ms,
                updated_at_ms = excluded.updated_at_ms
            """.trimIndent(),
        ).use { s ->
            s.bindBlob(1, Uuids.toBytes(meta.fileId))
            s.bindLong(2, meta.lastPage.coerceAtLeast(0).toLong())
            s.bindLong(3, meta.pageCount.coerceAtLeast(0).toLong())
            s.bindLong(4, (((meta.rotationDeg % 360) + 360) % 360).toLong())
            s.bindLong(5, meta.widthPx.coerceAtLeast(0).toLong())
            s.bindLong(6, meta.heightPx.coerceAtLeast(0).toLong())
            s.bindLong(7, meta.durationMs.coerceAtLeast(0L))
            s.bindLong(8, meta.updatedAtMs)
            s.step()
        }
    }

    suspend fun runInvariantChecks(): List<SelfCheckItem> = withRead { conn ->
        val checks = ArrayList<SelfCheckItem>()
        val quick = querySingleText(conn, "PRAGMA quick_check") ?: "error"
        checks.add(
            SelfCheckItem(
                key = "sqlite_quick_check",
                status = if (quick == "ok") SelfCheckStatus.OK else SelfCheckStatus.FAIL,
                summary = "SQLite $sqliteVersion ($quick)",
            ),
        )
        val noParts = querySingleLong(
            conn,
            "SELECT COUNT(*) FROM files f WHERE f.kind = 'file' AND f.size_bytes > 0 AND f.status = 'active' AND NOT EXISTS (SELECT 1 FROM file_parts p WHERE p.file_id = f.id)",
        )
        checks.add(
            SelfCheckItem(
                key = "files_have_parts",
                status = if (noParts == 0L) SelfCheckStatus.OK else SelfCheckStatus.WARN,
                summary = if (noParts == 0L) "All non-empty files have parts" else "$noParts files missing parts",
            ),
        )
        val folderParts = querySingleLong(
            conn,
            "SELECT COUNT(*) FROM file_parts p JOIN files f ON f.id = p.file_id WHERE f.kind = 'folder'",
        )
        checks.add(
            SelfCheckItem(
                key = "folders_without_parts",
                status = if (folderParts == 0L) SelfCheckStatus.OK else SelfCheckStatus.FAIL,
                summary = if (folderParts == 0L) "No parts attached to folders" else "$folderParts folder part anomalies",
            ),
        )
        val encrypted = querySingleLong(conn, "SELECT COUNT(*) FROM files WHERE is_encrypted = 1")
        checks.add(
            SelfCheckItem(
                key = "zero_encrypted",
                status = if (encrypted == 0L) SelfCheckStatus.OK else SelfCheckStatus.WARN,
                summary = if (encrypted == 0L) "0% encrypted archive confirmed" else "$encrypted encrypted items detected",
            ),
        )
        checks
    }

    private fun readFileItem(s: SQLiteStatement): FileItem = FileItem(
        id = Uuids.fromBytes(s.getBlob(0)),
        parentId = if (s.isNull(1)) null else Uuids.fromBytes(s.getBlob(1)),
        name = s.getText(2),
        isFolder = s.getText(3) == "folder",
        mimeType = s.getText(4),
        category = runCatching { FileCategory.valueOf(s.getText(5).uppercase(Locale.ROOT)) }.getOrDefault(FileCategory.OTHER),
        sizeBytes = s.getLong(6),
        modifiedMs = s.getLong(7),
        createdMs = s.getLong(8),
        status = runCatching { FileStatus.valueOf(s.getText(9).uppercase(Locale.ROOT)) }.getOrDefault(FileStatus.ACTIVE),
        trashedAtMs = if (s.isNull(10)) null else s.getLong(10),
        bookmarked = s.getLong(11) != 0L,
        offline = s.getLong(12) != 0L,
        isEncrypted = s.getLong(13) != 0L,
        viewPositionMs = s.getLong(14),
        viewDurationMs = s.getLong(15),
        sourceOrigin = if (s.getColumnCount() > 16 && !s.isNull(16)) s.getText(16) else "app",
        encryptionFormat = if (s.getColumnCount() > 17 && !s.isNull(17)) s.getText(17) else "none",
        encryptionKeyId = if (s.getColumnCount() > 18 && !s.isNull(18)) s.getText(18) else null,
    )

    private fun isDescendant(conn: SQLiteConnection, candidateId: String, ancestorId: String): Boolean {
        var cur: String? = candidateId
        var depth = 0
        while (cur != null && depth < 128) {
            if (cur == ancestorId) return true
            val idNow = cur
            cur = conn.prepare("SELECT parent_id FROM files WHERE id = ?").use { s ->
                s.bindBlob(1, Uuids.toBytes(idNow))
                if (s.step() && !s.isNull(0)) Uuids.fromBytes(s.getBlob(0)) else null
            }
            depth++
        }
        return false
    }

    private fun bumpLamport(conn: SQLiteConnection): Long {
        val next = querySingleLong(conn, "SELECT lamport_clock FROM sync_state WHERE id = 1") + 1L
        conn.prepare("UPDATE sync_state SET lamport_clock = ?, ops_since_snapshot = ops_since_snapshot + 1 WHERE id = 1").use {
            it.bindLong(1, next)
            it.step()
        }
        return next
    }

    private fun getDeviceIdInternal(conn: SQLiteConnection): String =
        querySingleText(conn, "SELECT device_id FROM sync_state WHERE id = 1") ?: "local"

    private fun enqueueOutboxInternal(
        conn: SQLiteConnection,
        deviceId: String,
        lamport: Long,
        kind: String,
        payloadJson: String,
        now: Long,
    ) {
        conn.prepare(
            "INSERT INTO sync_outbox(op_id, device_id, lamport_ts, op_kind, payload_json, flushed, created_at_ms) VALUES (?, ?, ?, ?, ?, 0, ?)",
        ).use { s ->
            s.bindText(1, Uuids.uuidV7String(now))
            s.bindText(2, deviceId)
            s.bindLong(3, lamport)
            s.bindText(4, kind)
            s.bindText(5, payloadJson)
            s.bindLong(6, now)
            s.step()
        }
    }

    private fun bindDynamic(stmt: SQLiteStatement, idx: Int, value: Any?): Int {
        when (value) {
            null -> stmt.bindNull(idx)
            is String -> stmt.bindText(idx, value)
            is ByteArray -> stmt.bindBlob(idx, value)
            is Long -> stmt.bindLong(idx, value)
            is Int -> stmt.bindLong(idx, value.toLong())
        }
        return idx + 1
    }

    private fun querySingleLong(conn: SQLiteConnection, sql: String): Long =
        conn.prepare(sql).use { if (it.step() && !it.isNull(0)) it.getLong(0) else 0L }

    private fun querySingleText(conn: SQLiteConnection, sql: String): String? =
        conn.prepare(sql).use { if (it.step() && !it.isNull(0)) it.getText(0) else null }

    suspend fun getActiveProxyRecord(): ActiveProxyRecord? = withRead { conn ->
        conn.prepare(
            "SELECT id, kind, host, port, username, secret_sealed FROM proxies WHERE is_active = 1 LIMIT 1",
        ).use { s ->
            if (!s.step()) return@use null
            readProxyRecord(s)
        }
    }

    suspend fun getProxyRecord(proxyId: String): ActiveProxyRecord? = withRead { conn ->
        conn.prepare(
            "SELECT id, kind, host, port, username, secret_sealed FROM proxies WHERE id = ? LIMIT 1",
        ).use { s ->
            s.bindText(1, proxyId)
            if (!s.step()) return@use null
            readProxyRecord(s)
        }
    }

    private fun readProxyRecord(s: SQLiteStatement): ActiveProxyRecord {
        val id = s.getText(0)
        val secretPlain = if (s.isNull(5)) null else runCatching {
            sealer.unseal(s.getBlob(5), sealer.aad("proxies", "secret_sealed", id))
        }.getOrNull()
        return ActiveProxyRecord(
            id = id,
            kind = ProxyKind.valueOf(s.getText(1).uppercase(Locale.ROOT)),
            host = s.getText(2),
            port = s.getLong(3).toInt(),
            username = if (s.isNull(4)) null else s.getText(4),
            secretBytes = secretPlain,
        )
    }

    suspend fun getBotTokenPlain(botId: Long): String? = withRead { conn ->
        conn.prepare("SELECT token_sealed FROM bots WHERE bot_id = ?").use { s ->
            s.bindLong(1, botId)
            if (!s.step() || s.isNull(0)) return@use null
            runCatching {
                String(sealer.unseal(s.getBlob(0), sealer.aad("bots", "token_sealed", botId.toString())), Charsets.UTF_8)
            }.getOrNull()
        }
    }

    suspend fun bindBotToChannel(channelId: Long, botId: Long, promoted: Boolean) = inTransaction { conn ->
        conn.prepare(
            """
            INSERT INTO channel_bot_bindings(channel_id, bot_id, is_admin_promoted, added_at_ms)
            VALUES (?, ?, ?, ?)
            ON CONFLICT(channel_id, bot_id) DO UPDATE SET is_admin_promoted = excluded.is_admin_promoted
            """.trimIndent(),
        ).use { s ->
            s.bindLong(1, channelId)
            s.bindLong(2, botId)
            s.bindLong(3, if (promoted) 1L else 0L)
            s.bindLong(4, clockMs())
            s.step()
        }
        val adminCount = querySingleLong(conn, "SELECT COUNT(*) FROM channel_bot_bindings WHERE channel_id = $channelId AND is_admin_promoted = 1")
        conn.prepare("UPDATE channels SET admin_count_est = ?, updated_at_ms = ? WHERE channel_id = ?").use { s ->
            s.bindLong(1, adminCount)
            s.bindLong(2, clockMs())
            s.bindLong(3, channelId)
            s.step()
        }
    }

    suspend fun incrementBotUploadCount(botId: Long, floodWaitDelta: Int = 0) = inTransaction { conn ->
        conn.prepare("UPDATE bots SET total_uploads = total_uploads + 1, total_flood_waits = total_flood_waits + ? WHERE bot_id = ?").use { s ->
            s.bindLong(1, floodWaitDelta.toLong())
            s.bindLong(2, botId)
            s.step()
        }
    }

    suspend fun getSelectedChannel(): ChannelItem? = listChannels().firstOrNull { it.isSelected }

    suspend fun getIndexChannel(): ChannelItem? = listChannels().firstOrNull { it.isIndexChannel }

    suspend fun getChannel(channelId: Long): ChannelItem? = listChannels().firstOrNull { it.channelId == channelId }

    suspend fun updateChannelPartCount(channelId: Long, delta: Int) = inTransaction { conn ->
        conn.prepare("UPDATE channels SET part_count_est = MAX(0, part_count_est + ?), updated_at_ms = ? WHERE channel_id = ?").use { s ->
            s.bindLong(1, delta.toLong())
            s.bindLong(2, clockMs())
            s.bindLong(3, channelId)
            s.step()
        }
    }

    suspend fun savePeerAccess(ownerKind: String, ownerId: Long, channelId: Long, accessHash: Long) = inTransaction { conn ->
        conn.prepare(
            """
            INSERT INTO peer_access(owner_kind, owner_id, channel_id, access_hash, updated_at_ms)
            VALUES (?, ?, ?, ?, ?)
            ON CONFLICT(owner_kind, owner_id, channel_id) DO UPDATE SET
                access_hash = excluded.access_hash, updated_at_ms = excluded.updated_at_ms
            """.trimIndent(),
        ).use { s ->
            s.bindText(1, ownerKind)
            s.bindLong(2, ownerId)
            s.bindLong(3, channelId)
            s.bindLong(4, accessHash)
            s.bindLong(5, clockMs())
            s.step()
        }
    }

    suspend fun loadPeerAccess(ownerKind: String, ownerId: Long, channelId: Long): Long? = withRead { conn ->
        conn.prepare("SELECT access_hash FROM peer_access WHERE owner_kind = ? AND owner_id = ? AND channel_id = ?").use { s ->
            s.bindText(1, ownerKind)
            s.bindLong(2, ownerId)
            s.bindLong(3, channelId)
            if (s.step()) s.getLong(0) else null
        }
    }

    suspend fun listPartsMissingSize(limit: Int = 200): List<FilePartRecord> = withRead { conn ->
        val out = ArrayList<FilePartRecord>()
        conn.prepare(
            """
            SELECT file_id, part_no, channel_id, message_id, tg_doc_id, tg_access_hash, tg_dc_id, plain_size, stored_size, checksum, salt, stored_name
            FROM file_parts WHERE plain_size IS NULL LIMIT ?
            """.trimIndent(),
        ).use { s ->
            s.bindLong(1, limit.toLong())
            while (s.step()) {
                out.add(
                    FilePartRecord(
                        fileId = Uuids.fromBytes(s.getBlob(0)),
                        partNo = s.getLong(1).toInt(),
                        channelId = s.getLong(2),
                        messageId = s.getLong(3).toInt(),
                        tgDocId = if (s.isNull(4)) null else s.getLong(4),
                        tgAccessHash = if (s.isNull(5)) null else s.getLong(5),
                        tgDcId = if (s.isNull(6)) null else s.getLong(6).toInt(),
                        plainSize = null,
                        storedSize = if (s.isNull(8)) null else s.getLong(8),
                        checksum = if (s.isNull(9)) null else s.getText(9),
                        salt = if (s.isNull(10)) null else s.getText(10),
                        storedName = if (s.isNull(11)) null else s.getText(11),
                    ),
                )
            }
        }
        out
    }

    suspend fun updatePartMetadata(
        fileId: String,
        partNo: Int,
        tgDocId: Long,
        tgAccessHash: Long,
        tgDcId: Int,
        plainSize: Long,
        fileRefBlob: ByteArray,
    ) = inTransaction { conn ->
        conn.prepare(
            """
            UPDATE file_parts
            SET tg_doc_id = ?, tg_access_hash = ?, tg_dc_id = ?, plain_size = ?, file_ref_blob = ?
            WHERE file_id = ? AND part_no = ?
            """.trimIndent(),
        ).use { s ->
            s.bindLong(1, tgDocId)
            s.bindLong(2, tgAccessHash)
            s.bindLong(3, tgDcId.toLong())
            s.bindLong(4, plainSize)
            s.bindBlob(5, fileRefBlob)
            s.bindBlob(6, Uuids.toBytes(fileId))
            s.bindLong(7, partNo.toLong())
            s.step()
        }
    }

    suspend fun loadPartFileRef(fileId: String, partNo: Int): ByteArray? = withRead { conn ->
        conn.prepare("SELECT file_ref_blob FROM file_parts WHERE file_id = ? AND part_no = ?").use { s ->
            s.bindBlob(1, Uuids.toBytes(fileId))
            s.bindLong(2, partNo.toLong())
            if (s.step() && !s.isNull(0)) s.getBlob(0) else null
        }
    }

    suspend fun listPendingSyncOutbox(limit: Int = 500): List<PendingSyncOpRow> = withRead { conn ->
        val out = ArrayList<PendingSyncOpRow>()
        conn.prepare(
            "SELECT op_id, device_id, lamport_ts, op_kind, payload_json FROM sync_outbox WHERE flushed = 0 ORDER BY lamport_ts ASC LIMIT ?",
        ).use { s ->
            s.bindLong(1, limit.toLong())
            while (s.step()) {
                out.add(PendingSyncOpRow(s.getText(0), s.getText(1), s.getLong(2), s.getText(3), s.getText(4)))
            }
        }
        out
    }

    suspend fun markSyncOpsFlushed(opIds: List<String>) = inTransaction { conn ->
        for (id in opIds) {
            conn.prepare("UPDATE sync_outbox SET flushed = 1 WHERE op_id = ?").use { s ->
                s.bindText(1, id)
                s.step()
            }
        }
    }

    suspend fun updateSyncCursors(lastSnapshotMsgId: Int?, lastDeltaMsgId: Int?, opsSinceSnapshot: Int? = null) =
        inTransaction { conn ->
            val now = clockMs()
            conn.prepare(
                """
                UPDATE sync_state
                SET last_snapshot_msg_id = COALESCE(?, last_snapshot_msg_id),
                    last_delta_msg_id = COALESCE(?, last_delta_msg_id),
                    ops_since_snapshot = COALESCE(?, ops_since_snapshot),
                    last_sync_at_ms = ?
                WHERE id = 1
                """.trimIndent(),
            ).use { s ->
                if (lastSnapshotMsgId == null) s.bindNull(1) else s.bindLong(1, lastSnapshotMsgId.toLong())
                if (lastDeltaMsgId == null) s.bindNull(2) else s.bindLong(2, lastDeltaMsgId.toLong())
                if (opsSinceSnapshot == null) s.bindNull(3) else s.bindLong(3, opsSinceSnapshot.toLong())
                s.bindLong(4, now)
                s.step()
            }
        }

    suspend fun markOpAppliedIfNew(opId: String): Boolean = inTransaction { conn ->
        val exists = conn.prepare("SELECT 1 FROM applied_ops WHERE op_id = ?").use { s ->
            s.bindText(1, opId)
            s.step()
        }
        if (exists) return@inTransaction false
        conn.prepare("INSERT INTO applied_ops(op_id, applied_at_ms) VALUES (?, ?)").use { s ->
            s.bindText(1, opId)
            s.bindLong(2, clockMs())
            s.step()
        }
        true
    }

    suspend fun applyRemoteSyncOpNoOutbox(
        kind: String,
        targetId: String,
        lamportTs: Long,
        name: String?,
        parentId: String?,
        bookmarked: Boolean?,
        viewPositionMs: Long?,
        viewDurationMs: Long?,
        originDeviceId: String = "remote",
    ) = inTransaction { conn ->
        val idBytes = runCatching { Uuids.toBytes(targetId) }.getOrNull() ?: return@inTransaction
        val now = clockMs()
        when (kind) {
            "Rename" -> if (name != null) {
                conn.prepare(
                    """
                    UPDATE files
                    SET name = ?, updated_at_ms = ?, lamport_ts = MAX(lamport_ts, ?), lamport_meta = ?, device_meta = ?
                    WHERE id = ? AND (lamport_meta < ? OR (lamport_meta = ? AND device_meta <= ?))
                    """.trimIndent(),
                ).use { s ->
                    s.bindText(1, name)
                    s.bindLong(2, now)
                    s.bindLong(3, lamportTs)
                    s.bindLong(4, lamportTs)
                    s.bindText(5, originDeviceId)
                    s.bindBlob(6, idBytes)
                    s.bindLong(7, lamportTs)
                    s.bindLong(8, lamportTs)
                    s.bindText(9, originDeviceId)
                    s.step()
                }
            }
            "Move" -> {
                if (parentId != null && (parentId == targetId || isDescendant(conn, parentId, targetId))) return@inTransaction
                conn.prepare(
                    """
                    UPDATE files
                    SET parent_id = ?, updated_at_ms = ?, lamport_ts = MAX(lamport_ts, ?), lamport_meta = ?, device_meta = ?
                    WHERE id = ? AND (lamport_meta < ? OR (lamport_meta = ? AND device_meta <= ?))
                    """.trimIndent(),
                ).use { s ->
                    if (parentId == null) s.bindNull(1) else s.bindBlob(1, Uuids.toBytes(parentId))
                    s.bindLong(2, now)
                    s.bindLong(3, lamportTs)
                    s.bindLong(4, lamportTs)
                    s.bindText(5, originDeviceId)
                    s.bindBlob(6, idBytes)
                    s.bindLong(7, lamportTs)
                    s.bindLong(8, lamportTs)
                    s.bindText(9, originDeviceId)
                    s.step()
                }
            }
            "Trash" -> {
                conn.prepare(
                    """
                    UPDATE files
                    SET status = 'trashed', trashed_at_ms = ?, updated_at_ms = ?, lamport_ts = MAX(lamport_ts, ?), lamport_status = ?, device_status = ?
                    WHERE id = ? AND (lamport_status < ? OR (lamport_status = ? AND device_status <= ?))
                    """.trimIndent(),
                ).use { s ->
                    s.bindLong(1, now)
                    s.bindLong(2, now)
                    s.bindLong(3, lamportTs)
                    s.bindLong(4, lamportTs)
                    s.bindText(5, originDeviceId)
                    s.bindBlob(6, idBytes)
                    s.bindLong(7, lamportTs)
                    s.bindLong(8, lamportTs)
                    s.bindText(9, originDeviceId)
                    s.step()
                }
            }
            "Restore" -> {
                conn.prepare(
                    """
                    UPDATE files
                    SET status = 'active', trashed_at_ms = NULL, updated_at_ms = ?, lamport_ts = MAX(lamport_ts, ?), lamport_status = ?, device_status = ?
                    WHERE id = ? AND status != 'deletion_pending' AND (lamport_status < ? OR (lamport_status = ? AND device_status <= ?))
                    """.trimIndent(),
                ).use { s ->
                    s.bindLong(1, now)
                    s.bindLong(2, lamportTs)
                    s.bindLong(3, lamportTs)
                    s.bindText(4, originDeviceId)
                    s.bindBlob(5, idBytes)
                    s.bindLong(6, lamportTs)
                    s.bindLong(7, lamportTs)
                    s.bindText(8, originDeviceId)
                    s.step()
                }
            }
            "SetBookmark" -> if (bookmarked != null) {
                conn.prepare(
                    """
                    UPDATE files
                    SET is_bookmarked = ?, updated_at_ms = ?, lamport_ts = MAX(lamport_ts, ?), lamport_bookmark = ?, device_bookmark = ?
                    WHERE id = ? AND (lamport_bookmark < ? OR (lamport_bookmark = ? AND device_bookmark <= ?))
                    """.trimIndent(),
                ).use { s ->
                    s.bindLong(1, if (bookmarked) 1L else 0L)
                    s.bindLong(2, now)
                    s.bindLong(3, lamportTs)
                    s.bindLong(4, lamportTs)
                    s.bindText(5, originDeviceId)
                    s.bindBlob(6, idBytes)
                    s.bindLong(7, lamportTs)
                    s.bindLong(8, lamportTs)
                    s.bindText(9, originDeviceId)
                    s.step()
                }
            }
            "SetViewState" -> {
                conn.prepare(
                    """
                    UPDATE files
                    SET view_position_ms = ?, view_duration_ms = ?, updated_at_ms = ?, lamport_ts = MAX(lamport_ts, ?), lamport_view = ?, device_view = ?
                    WHERE id = ? AND (lamport_view < ? OR (lamport_view = ? AND device_view <= ?))
                    """.trimIndent(),
                ).use { s ->
                    s.bindLong(1, (viewPositionMs ?: 0L).coerceAtLeast(0L))
                    s.bindLong(2, (viewDurationMs ?: 0L).coerceAtLeast(0L))
                    s.bindLong(3, now)
                    s.bindLong(4, lamportTs)
                    s.bindLong(5, lamportTs)
                    s.bindText(6, originDeviceId)
                    s.bindBlob(7, idBytes)
                    s.bindLong(8, lamportTs)
                    s.bindLong(9, lamportTs)
                    s.bindText(10, originDeviceId)
                    s.step()
                }
            }
        }
        conn.prepare("UPDATE sync_state SET lamport_clock = MAX(lamport_clock, ?) WHERE id = 1").use { s ->
            s.bindLong(1, lamportTs)
            s.step()
        }
    }

    suspend fun saveUploadBitmask(jobId: String, partNo: Int, tgFileId: Long, workerBotId: Long?, sliceCount: Int, mask: ByteArray) =
        inTransaction { conn ->
            conn.prepare(
                """
                INSERT INTO transfer_part_bitmask(job_id, part_no, tg_file_id, worker_bot_id, slice_count, done_bitmask)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT(job_id, part_no) DO UPDATE SET done_bitmask = excluded.done_bitmask, worker_bot_id = excluded.worker_bot_id
                """.trimIndent(),
            ).use { s ->
                s.bindText(1, jobId)
                s.bindLong(2, partNo.toLong())
                s.bindLong(3, tgFileId)
                if (workerBotId == null) s.bindNull(4) else s.bindLong(4, workerBotId)
                s.bindLong(5, sliceCount.toLong())
                s.bindBlob(6, mask)
                s.step()
            }
        }

    suspend fun loadUploadBitmask(jobId: String, partNo: Int): UploadBitmaskRow? = withRead { conn ->
        conn.prepare(
            "SELECT tg_file_id, worker_bot_id, slice_count, done_bitmask FROM transfer_part_bitmask WHERE job_id = ? AND part_no = ?",
        ).use { s ->
            s.bindText(1, jobId)
            s.bindLong(2, partNo.toLong())
            if (!s.step()) return@use null
            UploadBitmaskRow(
                tgFileId = s.getLong(0),
                workerBotId = if (s.isNull(1)) null else s.getLong(1),
                sliceCount = s.getLong(2).toInt(),
                bitmask = s.getBlob(3),
            )
        }
    }

    suspend fun deleteJobBitmasks(jobId: String) = inTransaction { conn ->
        conn.prepare("DELETE FROM transfer_part_bitmask WHERE job_id = ?").use { s ->
            s.bindText(1, jobId)
            s.step()
        }
    }

    suspend fun deleteUploadBitmask(jobId: String, partNo: Int) = inTransaction { conn ->
        conn.prepare("DELETE FROM transfer_part_bitmask WHERE job_id = ? AND part_no = ?").use { s ->
            s.bindText(1, jobId)
            s.bindLong(2, partNo.toLong())
            s.step()
        }
    }

    suspend fun saveUploadIntent(row: UploadIntentRow) = inTransaction { conn ->
        conn.prepare(
            """
            INSERT INTO upload_intents(random_id, job_id, part_no, channel_id, message_id, state, created_at_ms)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(random_id) DO UPDATE SET
                job_id = excluded.job_id,
                part_no = excluded.part_no,
                channel_id = excluded.channel_id,
                message_id = excluded.message_id,
                state = excluded.state
            """.trimIndent(),
        ).use { s ->
            s.bindLong(1, row.randomId)
            s.bindText(2, row.jobId)
            s.bindLong(3, row.partNo.toLong())
            s.bindLong(4, row.channelId)
            if (row.messageId == null) s.bindNull(5) else s.bindLong(5, row.messageId.toLong())
            s.bindText(6, row.state)
            s.bindLong(7, row.createdAtMs)
            s.step()
        }
    }

    suspend fun loadReusableUploadIntent(
        jobId: String,
        partNo: Int,
        channelId: Long,
    ): UploadIntentRow? = withRead { conn ->
        conn.prepare(
            """
            SELECT random_id, job_id, part_no, channel_id, message_id, state, created_at_ms
            FROM upload_intents
            WHERE job_id = ? AND part_no = ? AND channel_id = ? AND state IN ('prepared', 'sent')
            ORDER BY created_at_ms DESC
            LIMIT 1
            """.trimIndent(),
        ).use { s ->
            s.bindText(1, jobId)
            s.bindLong(2, partNo.toLong())
            s.bindLong(3, channelId)
            if (!s.step()) return@use null
            UploadIntentRow(
                randomId = s.getLong(0),
                jobId = s.getText(1),
                partNo = s.getLong(2).toInt(),
                channelId = s.getLong(3),
                messageId = if (s.isNull(4)) null else s.getLong(4).toInt(),
                state = s.getText(5),
                createdAtMs = s.getLong(6),
            )
        }
    }

    suspend fun updateUploadIntentState(
        randomId: Long,
        state: String,
        messageId: Int? = null,
    ) = inTransaction { conn ->
        conn.prepare(
            """
            UPDATE upload_intents
            SET state = ?, message_id = COALESCE(?, message_id)
            WHERE random_id = ?
            """.trimIndent(),
        ).use { s ->
            s.bindText(1, state)
            if (messageId == null) s.bindNull(2) else s.bindLong(2, messageId.toLong())
            s.bindLong(3, randomId)
            s.step()
        }
    }

    suspend fun listUploadIntentsForJob(jobId: String): List<UploadIntentRow> = withRead { conn ->
        val out = ArrayList<UploadIntentRow>()
        conn.prepare(
            """
            SELECT random_id, job_id, part_no, channel_id, message_id, state, created_at_ms
            FROM upload_intents
            WHERE job_id = ?
            ORDER BY created_at_ms ASC
            """.trimIndent(),
        ).use { s ->
            s.bindText(1, jobId)
            while (s.step()) {
                out.add(
                    UploadIntentRow(
                        randomId = s.getLong(0),
                        jobId = s.getText(1),
                        partNo = s.getLong(2).toInt(),
                        channelId = s.getLong(3),
                        messageId = if (s.isNull(4)) null else s.getLong(4).toInt(),
                        state = s.getText(5),
                        createdAtMs = s.getLong(6),
                    ),
                )
            }
        }
        out
    }

    suspend fun deleteJobUploadIntents(jobId: String) = inTransaction { conn ->
        conn.prepare("DELETE FROM upload_intents WHERE job_id = ?").use { s ->
            s.bindText(1, jobId)
            s.step()
        }
    }

    private fun jsonStr(value: String?): String = if (value == null) "null" else json.encodeToString(value)
}

data class SealedSessionRow(
    val authKey: ByteArray,
    val authKeyId: ByteArray,
    val serverSalt: Long,
    val timeOffsetMs: Long,
) {
    override fun toString(): String = "[REDACTED]"
}

data class SavedUserProfile(
    val userId: Long,
    val username: String?,
    val displayName: String?,
    val isPremium: Boolean,
    val homeDc: Int,
)

data class ActiveProxyRecord(
    val id: String,
    val kind: ProxyKind,
    val host: String,
    val port: Int,
    val username: String?,
    val secretBytes: ByteArray?,
) {
    override fun toString(): String = "ActiveProxyRecord(id=$id, kind=$kind, host=$host, port=$port)"
}

data class PendingSyncOpRow(
    val opId: String,
    val deviceId: String,
    val lamportTs: Long,
    val opKind: String,
    val payloadJson: String,
)

data class UploadBitmaskRow(
    val tgFileId: Long,
    val workerBotId: Long?,
    val sliceCount: Int,
    val bitmask: ByteArray,
)

data class UploadIntentRow(
    val randomId: Long,
    val jobId: String,
    val partNo: Int,
    val channelId: Long,
    val messageId: Int?,
    val state: String,
    val createdAtMs: Long,
)

private data class CacheEntryRow(
    val path: String,
    val category: CacheCategory,
    val sizeBytes: Long,
    val lastAccessedMs: Long,
    val isPinned: Boolean,
)

data class FileViewerMeta(
    val fileId: String,
    val lastPage: Int = 0,
    val pageCount: Int = 0,
    val rotationDeg: Int = 0,
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val durationMs: Long = 0L,
    val updatedAtMs: Long = System.currentTimeMillis(),
)
