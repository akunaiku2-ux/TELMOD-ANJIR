/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.engine

/**
 * Pengelola pergantian multi-akun Telegram (AccountSwitchCoordinator): hentiin player & tutup stream, pause transfer dengan pause_reason=system (bitmask aman), shutdown engine, WAL checkpoint, lalu opsional auto-clear cache akun lama tanpa pernah nyentuh index.db, session, atau bot.
 */

import androidx.sqlite.SQLiteDriver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import vaultline.client.MtprotoClientMetadata
import vaultline.db.AccountPaths
import vaultline.db.AccountsRegistry
import vaultline.db.SecretSealer
import vaultline.db.VaultDatabase
import vaultline.model.AccountSummary
import java.io.File

class AccountEngineManager(
    private val driver: SQLiteDriver,
    private val sealer: SecretSealer,
    private val appRootDir: File,
    private val appCacheRootDir: File,
    private val streamProvider: LocalStreamProvider = FileLocalStreamProvider,
    private val clientMetadata: MtprotoClientMetadata = MtprotoClientMetadata(),
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    var beforeSwitchHook: (suspend () -> Unit)? = null,
) {
    private val switchMutex = Mutex()
    private val registry = AccountsRegistry(driver, appRootDir, appCacheRootDir, clockMs)

    private val _accounts = MutableStateFlow<List<AccountSummary>>(emptyList())
    val accounts: StateFlow<List<AccountSummary>> = _accounts.asStateFlow()

    private val _activeAccount = MutableStateFlow<AccountSummary?>(null)
    val activeAccount: StateFlow<AccountSummary?> = _activeAccount.asStateFlow()

    @Volatile
    private var currentEngineRef: DriveEngine? = null

    val currentEngine: DriveEngine
        get() = checkNotNull(currentEngineRef) { "AccountEngineManager is not initialized" }

    fun activePaths(): AccountPaths? = _activeAccount.value?.let { registry.pathsFor(it.accountId) }

    suspend fun openInitial(): DriveEngine = switchMutex.withLock {
        val active = registry.open()
        val engine = buildAndOpenEngine(active)
        currentEngineRef = engine
        _activeAccount.value = active
        _accounts.value = registry.listAccounts()
        engine
    }

    suspend fun addAccount(displayName: String, switchImmediately: Boolean = true): AccountSummary = switchMutex.withLock {
        val created = registry.createAccount(displayName = displayName.trim().ifEmpty { "Account" }, setActive = false)
        _accounts.value = registry.listAccounts()
        if (switchImmediately) {
            switchAccountLocked(created.accountId)
            registry.listAccounts().first { it.accountId == created.accountId }
        } else {
            created
        }
    }

    suspend fun switchAccount(accountId: String): DriveEngine = switchMutex.withLock {
        switchAccountLocked(accountId)
    }

    suspend fun refreshAccounts() = switchMutex.withLock {
        val active = _activeAccount.value
        val eng = currentEngineRef
        if (active != null && eng != null) {
            val auth = eng.authState.value
            val readOnly = eng.settings.value.readOnlyMode
            registry.updateAccountProfile(
                accountId = active.accountId,
                tgUserId = auth.userId,
                username = auth.username,
                displayName = auth.displayName ?: active.displayName,
                isPremium = auth.isPremium,
                readOnlyMode = readOnly,
            )
        }
        val list = registry.listAccounts()
        _accounts.value = list
        _activeAccount.value = list.firstOrNull { it.isActive }
    }

    suspend fun removeAccount(accountId: String, deleteLocalData: Boolean): DriveEngine? = switchMutex.withLock {
        val wasActive = _activeAccount.value?.accountId == accountId
        if (wasActive) {
            shutdownCurrentSafely()
        }
        registry.removeAccount(accountId, deleteLocalData)
        val list = registry.listAccounts()
        if (list.isEmpty()) {
            val fresh = registry.createAccount(displayName = "Primary", setActive = true)
            val engine = buildAndOpenEngine(fresh)
            currentEngineRef = engine
            _activeAccount.value = fresh
            _accounts.value = registry.listAccounts()
            return@withLock engine
        }
        _accounts.value = list
        if (wasActive) {
            val next = list.firstOrNull { it.isActive } ?: list.first()
            registry.setActiveAccount(next.accountId)
            val engine = buildAndOpenEngine(next)
            currentEngineRef = engine
            _activeAccount.value = next.copy(isActive = true)
            _accounts.value = registry.listAccounts()
            engine
        } else {
            currentEngineRef
        }
    }

    suspend fun shutdown() = switchMutex.withLock {
        shutdownCurrentSafely()
        registry.close()
    }

    private suspend fun switchAccountLocked(targetId: String): DriveEngine {
        val current = _activeAccount.value
        if (current?.accountId == targetId && currentEngineRef != null) {
            return checkNotNull(currentEngineRef)
        }
        // 1. Stop active UI players / PDF renderers / stream handles before teardown.
        runCatching { beforeSwitchHook?.invoke() }

        // 2. Persist old profile, pause transfers safely (bitmasks kept), checkpoint WAL, and auto-clear cache if enabled.
        val oldSettings = currentEngineRef?.settings?.value
        if (current != null && currentEngineRef != null) {
            val eng = checkNotNull(currentEngineRef)
            val auth = eng.authState.value
            registry.updateAccountProfile(
                accountId = current.accountId,
                tgUserId = auth.userId,
                username = auth.username,
                displayName = auth.displayName ?: current.displayName,
                isPremium = auth.isPremium,
                readOnlyMode = eng.settings.value.readOnlyMode,
            )
            runCatching {
                eng.prepareForAccountSwitch(
                    clearCache = oldSettings?.autoClearCacheOnAccountSwitch ?: true,
                    clearPins = oldSettings?.autoClearPinsOnAccountSwitch ?: false,
                )
            }
        }
        val oldPaths = current?.let { registry.pathsFor(it.accountId) }
        shutdownCurrentSafely()

        // Double-check old cache directory wipe when auto-clear is ON (never touches index.db, mtproto_sessions, or bots).
        if (oldPaths != null && (oldSettings?.autoClearCacheOnAccountSwitch ?: true)) {
            runCatching {
                if (oldPaths.cacheDir.exists()) {
                    oldPaths.cacheDir.listFiles().orEmpty().forEach { it.deleteRecursively() }
                }
                // Clean safe orphan spool files (.tdpart/.tmp/.part) while preserving DB & sessions.
                oldPaths.spoolDir.listFiles().orEmpty()
                    .filter { it.isFile && (it.name.endsWith(".tdpart") || it.name.endsWith(".part") || it.name.endsWith(".tmp")) }
                    .forEach { it.delete() }
            }
        }

        val next = registry.setActiveAccount(targetId)
        val engine = buildAndOpenEngine(next)
        currentEngineRef = engine
        _activeAccount.value = next
        _accounts.value = registry.listAccounts()
        return engine
    }

    private suspend fun shutdownCurrentSafely() {
        val old = currentEngineRef ?: return
        currentEngineRef = null
        withTimeoutOrNull(10_000L) {
            old.shutdown()
        }
    }

    private suspend fun buildAndOpenEngine(account: AccountSummary): DriveEngine {
        val paths = registry.pathsFor(account.accountId)
        paths.ensureCreated()
        val database = VaultDatabase(driver, paths.dbFile, paths.backupsDir, sealer, clockMs)
        val engine = DriveEngine(
            database = database,
            sealer = sealer,
            dataDir = paths.rootDir,
            cacheDir = paths.cacheDir,
            spoolDir = paths.spoolDir,
            driver = driver,
            streamProvider = streamProvider,
            clientMetadata = clientMetadata,
        )
        engine.open()
        return engine
    }
}
