/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example

/**
 * Titik start Application yang ngebangun BundledSQLiteDriver, AndroidKeystoreSealer, streamProvider, DriveEngine, WorkManager, sekaligus mantau event transfer di semua akun aktif buat nyalain TransferService otomatis pas ada job jalan.
 */

import android.app.Application
import android.net.Uri
import android.os.Build
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.example.platform.AndroidKeystoreSealer
import com.example.platform.BackgroundWorkScheduler
import com.example.platform.TransferService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import vaultline.client.MtprotoClientMetadata
import vaultline.db.VaultDatabase
import vaultline.engine.AccountEngineManager
import vaultline.engine.DriveEngine
import vaultline.engine.LocalStreamProvider
import vaultline.model.AccountSummary
import vaultline.model.DriveEvent
import vaultline.model.JobState
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale

class VaultlineApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var accountManager: AccountEngineManager
        private set

    lateinit var engine: DriveEngine
        private set

    private val _engineFlow = MutableStateFlow<DriveEngine?>(null)
    val engineFlow: StateFlow<DriveEngine?> = _engineFlow.asStateFlow()

    private val _isEngineReady = MutableStateFlow(false)
    val isEngineReady: StateFlow<Boolean> = _isEngineReady.asStateFlow()

    private val _startupError = MutableStateFlow<String?>(null)
    val startupError: StateFlow<String?> = _startupError.asStateFlow()

    private val _isAppLockedFlow = MutableStateFlow(false)
    val isAppLockedFlow: StateFlow<Boolean> = _isAppLockedFlow.asStateFlow()

    val accounts: StateFlow<List<AccountSummary>>
        get() = accountManager.accounts

    val activeAccount: StateFlow<AccountSummary?>
        get() = accountManager.activeAccount

    var isAppLocked: Boolean
        get() = _isAppLockedFlow.value
        set(value) {
            _isAppLockedFlow.value = value
        }

    override fun onCreate() {
        super.onCreate()
        val driver = BundledSQLiteDriver()
        val sealer = AndroidKeystoreSealer(this)
        val streamProvider = object : LocalStreamProvider {
            override fun openInput(uri: String): InputStream {
                return if (uri.startsWith("content://", ignoreCase = true) || uri.startsWith("file://", ignoreCase = true)) {
                    contentResolver.openInputStream(Uri.parse(uri))
                        ?: error("Tidak dapat membuka file sumber: $uri")
                } else {
                    FileInputStream(File(uri))
                }
            }

            override fun openOutput(uri: String): OutputStream {
                return if (uri.startsWith("content://", ignoreCase = true) || uri.startsWith("file://", ignoreCase = true)) {
                    contentResolver.openOutputStream(Uri.parse(uri), "wt")
                        ?: error("Tidak dapat membuka lokasi tujuan: $uri")
                } else {
                    val file = File(uri)
                    file.parentFile?.mkdirs()
                    FileOutputStream(file)
                }
            }
        }
        val appVersion = runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName
        }.getOrNull().orEmpty().ifBlank { "1.0.0" }
        val lang = Locale.getDefault().language.orEmpty().ifBlank { "en" }
        val deviceModel = listOfNotNull(
            Build.MANUFACTURER?.trim()?.takeIf { it.isNotEmpty() },
            Build.MODEL?.trim()?.takeIf { it.isNotEmpty() },
        ).joinToString(" ").ifBlank { "Android" }
        val systemVersion = "Android ${Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT}"
        val clientMetadata = MtprotoClientMetadata(
            deviceModel = deviceModel,
            systemVersion = systemVersion,
            appVersion = appVersion,
            systemLangCode = lang,
            langCode = lang,
            langPack = "",
        )
        accountManager = AccountEngineManager(
            driver = driver,
            sealer = sealer,
            appRootDir = filesDir,
            appCacheRootDir = cacheDir,
            streamProvider = streamProvider,
            clientMetadata = clientMetadata,
        )
        val bootstrapRoot = File(filesDir, "accounts/bootstrap")
        val bootstrapDb = VaultDatabase(driver, File(bootstrapRoot, "index.db"), File(bootstrapRoot, "backups"), sealer)
        val bootstrapEngine = DriveEngine(
            database = bootstrapDb,
            sealer = sealer,
            dataDir = bootstrapRoot,
            cacheDir = File(cacheDir, "accounts/bootstrap"),
            spoolDir = File(bootstrapRoot, "spool"),
            driver = driver,
            streamProvider = streamProvider,
            clientMetadata = clientMetadata,
        )
        engine = bootstrapEngine
        _engineFlow.value = bootstrapEngine

        observeTransferEvents()
        startEngineInit()
    }

    private fun observeTransferEvents() {
        appScope.launch {
            _engineFlow.collectLatest { active ->
                if (active == null) return@collectLatest
                active.events.collect { event ->
                    if (event is DriveEvent.JobStateChanged &&
                        (event.job.state == JobState.QUEUED || event.job.state == JobState.RUNNING)
                    ) {
                        TransferService.start(this@VaultlineApp)
                    }
                }
            }
        }
    }

    fun retryStartup() {
        if (_isEngineReady.value) return
        startEngineInit()
    }

    private fun startEngineInit() {
        _startupError.value = null
        appScope.launch {
            runCatching {
                val initial = accountManager.openInitial()
                engine = initial
                _engineFlow.value = initial
                if (initial.settings.value.biometricLockEnabled) {
                    isAppLocked = true
                }
                _isEngineReady.value = true
                BackgroundWorkScheduler.scheduleAll(this@VaultlineApp)
            }.onFailure { err ->
                _startupError.value = err.message ?: err.javaClass.simpleName
            }
        }
    }

    suspend fun switchAccount(accountId: String): DriveEngine {
        com.example.platform.ThumbnailPipeline.clearMemoryCache()
        val next = accountManager.switchAccount(accountId)
        engine = next
        _engineFlow.value = next
        return next
    }

    suspend fun addAccount(displayName: String): DriveEngine {
        com.example.platform.ThumbnailPipeline.clearMemoryCache()
        accountManager.addAccount(displayName, switchImmediately = true)
        val next = accountManager.currentEngine
        engine = next
        _engineFlow.value = next
        return next
    }

    suspend fun removeAccount(accountId: String, deleteLocalData: Boolean): DriveEngine? {
        com.example.platform.ThumbnailPipeline.clearMemoryCache()
        val next = accountManager.removeAccount(accountId, deleteLocalData)
        if (next != null) {
            engine = next
            _engineFlow.value = next
        }
        return next
    }
}
