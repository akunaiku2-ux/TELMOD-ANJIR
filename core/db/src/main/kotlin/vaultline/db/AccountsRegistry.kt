/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.db

/**
 * Registri multi-akun Telegram terisolasi (accounts_registry.db) yang mindahin index.db versi tunggal ke accounts/<id>/ dan nyiapin folder cache terpisah per akun biar auto-clear saat ganti akun nggak nyenggol DB atau session.
 */

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import vaultline.model.AccountSummary
import vaultline.model.Uuids
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

data class AccountPaths(
    val rootDir: File,
    val dbFile: File,
    val backupsDir: File,
    val cacheDir: File,
    val spoolDir: File,
    val logsDir: File,
    val lockFile: File,
) {
    fun ensureCreated() {
        rootDir.mkdirs()
        backupsDir.mkdirs()
        cacheDir.mkdirs()
        spoolDir.mkdirs()
        logsDir.mkdirs()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AccountsRegistry(
    private val driver: SQLiteDriver,
    private val appRootDir: File,
    private val appCacheRootDir: File,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    private val registryDbFile = File(appRootDir, "accounts_registry.db")
    private val accountsBaseDir = File(appRootDir, "accounts")
    private val dispatcher = Dispatchers.IO.limitedParallelism(1)

    @Volatile
    private var conn: SQLiteConnection? = null

    suspend fun open(): AccountSummary = withContext(dispatcher) {
        appRootDir.mkdirs()
        accountsBaseDir.mkdirs()
        val opened = driver.open(registryDbFile.absolutePath)
        opened.execSQL("PRAGMA journal_mode = WAL")
        opened.execSQL("PRAGMA synchronous = NORMAL")
        opened.execSQL("PRAGMA foreign_keys = ON")
        opened.execSQL("PRAGMA busy_timeout = 5000")
        opened.execSQL(
            """
            CREATE TABLE IF NOT EXISTS accounts (
                account_id      TEXT    PRIMARY KEY,
                tg_user_id      INTEGER,
                username        TEXT,
                display_name    TEXT,
                is_premium      INTEGER NOT NULL DEFAULT 0 CHECK (is_premium IN (0, 1)),
                is_active       INTEGER NOT NULL DEFAULT 0 CHECK (is_active IN (0, 1)),
                read_only_mode  INTEGER NOT NULL DEFAULT 1 CHECK (read_only_mode IN (0, 1)),
                created_at_ms   INTEGER NOT NULL,
                last_active_ms  INTEGER NOT NULL
            ) STRICT
            """.trimIndent(),
        )
        conn = opened
        migrateLegacySingleDbIfNeeded(opened)
        val existing = listAccountsInternal(opened)
        if (existing.isEmpty()) {
            val defaultAcc = createAccountInternal(opened, displayName = "Primary", setActive = true)
            pathsFor(defaultAcc.accountId).ensureCreated()
            defaultAcc
        } else {
            val active = existing.firstOrNull { it.isActive } ?: existing.first().also {
                setActiveInternal(opened, it.accountId)
            }
            pathsFor(active.accountId).ensureCreated()
            active.copy(isActive = true)
        }
    }

    suspend fun close() = withContext(dispatcher) {
        conn?.let {
            runCatching { it.execSQL("PRAGMA wal_checkpoint(TRUNCATE)") }
            runCatching { it.close() }
        }
        conn = null
    }

    fun pathsFor(accountId: String): AccountPaths {
        val safeId = accountId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val root = File(accountsBaseDir, safeId)
        val cache = File(appCacheRootDir, "accounts/$safeId/cache")
        return AccountPaths(
            rootDir = root,
            dbFile = File(root, "index.db"),
            backupsDir = File(root, "backups"),
            cacheDir = cache,
            spoolDir = File(root, "spool"),
            logsDir = File(root, "logs"),
            lockFile = File(root, "engine.lock"),
        )
    }

    suspend fun listAccounts(): List<AccountSummary> = withContext(dispatcher) {
        listAccountsInternal(requireConn())
    }

    suspend fun createAccount(displayName: String? = null, setActive: Boolean = false): AccountSummary = withContext(dispatcher) {
        val created = createAccountInternal(requireConn(), displayName, setActive)
        pathsFor(created.accountId).ensureCreated()
        created
    }

    suspend fun setActiveAccount(accountId: String): AccountSummary = withContext(dispatcher) {
        val c = requireConn()
        setActiveInternal(c, accountId)
        pathsFor(accountId).ensureCreated()
        listAccountsInternal(c).first { it.accountId == accountId }
    }

    suspend fun updateAccountProfile(
        accountId: String,
        tgUserId: Long?,
        username: String?,
        displayName: String?,
        isPremium: Boolean,
        readOnlyMode: Boolean,
    ) = withContext(dispatcher) {
        val c = requireConn()
        c.prepare(
            """
            UPDATE accounts
            SET tg_user_id = ?, username = ?, display_name = ?, is_premium = ?, read_only_mode = ?, last_active_ms = ?
            WHERE account_id = ?
            """.trimIndent(),
        ).use { s ->
            if (tgUserId == null) s.bindNull(1) else s.bindLong(1, tgUserId)
            if (username == null) s.bindNull(2) else s.bindText(2, username)
            if (displayName == null) s.bindNull(3) else s.bindText(3, displayName)
            s.bindLong(4, if (isPremium) 1L else 0L)
            s.bindLong(5, if (readOnlyMode) 1L else 0L)
            s.bindLong(6, clockMs())
            s.bindText(7, accountId)
            s.step()
        }
    }

    suspend fun updateReadOnlyMode(accountId: String, readOnlyMode: Boolean) = withContext(dispatcher) {
        val c = requireConn()
        c.prepare("UPDATE accounts SET read_only_mode = ?, last_active_ms = ? WHERE account_id = ?").use { s ->
            s.bindLong(1, if (readOnlyMode) 1L else 0L)
            s.bindLong(2, clockMs())
            s.bindText(3, accountId)
            s.step()
        }
    }

    suspend fun removeAccount(accountId: String, deleteLocalData: Boolean) = withContext(dispatcher) {
        val c = requireConn()
        c.prepare("DELETE FROM accounts WHERE account_id = ?").use { s ->
            s.bindText(1, accountId)
            s.step()
        }
        if (deleteLocalData) {
            val safeId = accountId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val paths = pathsFor(accountId)
            paths.rootDir.deleteRecursively()
            paths.cacheDir.deleteRecursively()
            File(appCacheRootDir, "accounts/$safeId").deleteRecursively()
        }
        val remaining = listAccountsInternal(c)
        if (remaining.isNotEmpty() && remaining.none { it.isActive }) {
            setActiveInternal(c, remaining.first().accountId)
        }
    }

    private fun migrateLegacySingleDbIfNeeded(c: SQLiteConnection) {
        val legacyDb = File(appRootDir, "index.db")
        if (!legacyDb.exists()) return
        val existingCount = c.prepare("SELECT COUNT(*) FROM accounts").use { s ->
            if (s.step()) s.getLong(0) else 0L
        }
        if (existingCount > 0L) return
        val acc = createAccountInternal(c, displayName = "Primary", setActive = true)
        val paths = pathsFor(acc.accountId)
        paths.ensureCreated()
        moveIfExists(legacyDb, paths.dbFile)
        moveIfExists(File(appRootDir, "index.db-wal"), File(paths.rootDir, "index.db-wal"))
        moveIfExists(File(appRootDir, "index.db-shm"), File(paths.rootDir, "index.db-shm"))
        val legacyBackups = File(appRootDir, "backups")
        if (legacyBackups.isDirectory) {
            legacyBackups.listFiles()?.forEach { f ->
                moveIfExists(f, File(paths.backupsDir, f.name))
            }
        }
        val legacyLogs = File(appRootDir, "logs")
        if (legacyLogs.isDirectory) {
            legacyLogs.listFiles()?.forEach { f ->
                moveIfExists(f, File(paths.logsDir, f.name))
            }
        }
    }

    private fun moveIfExists(src: File, dst: File) {
        if (!src.exists()) return
        dst.parentFile?.mkdirs()
        runCatching {
            Files.move(src.toPath(), dst.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        }.onFailure {
            src.copyTo(dst, overwrite = true)
            src.delete()
        }
    }

    private fun createAccountInternal(c: SQLiteConnection, displayName: String?, setActive: Boolean): AccountSummary {
        val id = "acc_${Uuids.randomString().replace("-", "").take(12)}"
        val now = clockMs()
        if (setActive) c.execSQL("UPDATE accounts SET is_active = 0")
        c.prepare(
            """
            INSERT INTO accounts(account_id, display_name, is_premium, is_active, read_only_mode, created_at_ms, last_active_ms)
            VALUES (?, ?, 0, ?, 1, ?, ?)
            """.trimIndent(),
        ).use { s ->
            s.bindText(1, id)
            if (displayName == null) s.bindNull(2) else s.bindText(2, displayName)
            s.bindLong(3, if (setActive) 1L else 0L)
            s.bindLong(4, now)
            s.bindLong(5, now)
            s.step()
        }
        return AccountSummary(
            accountId = id,
            displayName = displayName,
            isActive = setActive,
            readOnlyMode = true,
            createdAtMs = now,
            lastActiveMs = now,
        )
    }

    private fun setActiveInternal(c: SQLiteConnection, accountId: String) {
        val now = clockMs()
        c.execSQL("BEGIN IMMEDIATE")
        try {
            c.execSQL("UPDATE accounts SET is_active = 0")
            c.prepare("UPDATE accounts SET is_active = 1, last_active_ms = ? WHERE account_id = ?").use { s ->
                s.bindLong(1, now)
                s.bindText(2, accountId)
                s.step()
            }
            c.execSQL("COMMIT")
        } catch (t: Throwable) {
            runCatching { c.execSQL("ROLLBACK") }
            throw t
        }
    }

    private fun listAccountsInternal(c: SQLiteConnection): List<AccountSummary> {
        val out = ArrayList<AccountSummary>()
        c.prepare(
            """
            SELECT account_id, tg_user_id, username, display_name, is_premium, is_active, read_only_mode, created_at_ms, last_active_ms
            FROM accounts ORDER BY is_active DESC, last_active_ms DESC
            """.trimIndent(),
        ).use { s ->
            while (s.step()) {
                out.add(
                    AccountSummary(
                        accountId = s.getText(0),
                        tgUserId = if (s.isNull(1)) null else s.getLong(1),
                        username = if (s.isNull(2)) null else s.getText(2),
                        displayName = if (s.isNull(3)) null else s.getText(3),
                        isPremium = s.getLong(4) != 0L,
                        isActive = s.getLong(5) != 0L,
                        readOnlyMode = s.getLong(6) != 0L,
                        createdAtMs = s.getLong(7),
                        lastActiveMs = s.getLong(8),
                    ),
                )
            }
        }
        return out
    }

    private fun requireConn(): SQLiteConnection = checkNotNull(conn) { "AccountsRegistry is not open" }
}
