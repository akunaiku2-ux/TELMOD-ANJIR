/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package com.example.platform

/**
 * Jadwalin dua CoroutineWorker lewat WorkManager: DeltaSyncWorker tiap 30 menit buat sync plus cek kesehatan bot, sama BackupScheduleWorker tiap 6 jam dengan constraint baterai aman. Catatan jujur: worker backup sekarang baru nyatet log evaluasi aturan doang.
 */

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.VaultlineApp
import java.util.concurrent.TimeUnit

class DeltaSyncWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? VaultlineApp ?: return Result.failure()
        return runCatching {
            app.engine.syncNow()
            app.engine.botHealthCheck()
            Result.success()
        }.getOrElse { Result.retry() }
    }
}

class BackupScheduleWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? VaultlineApp ?: return Result.failure()
        if (app.engine.settings.value.readOnlyMode) return Result.success()
        return runCatching {
            app.engine.logger.log("INFO", "BackupWorker", "Evaluated scheduled backup rules")
            Result.success()
        }.getOrElse { Result.retry() }
    }
}

object BackgroundWorkScheduler {
    private const val WORK_SYNC = "vaultline_periodic_sync"
    private const val WORK_BACKUP = "vaultline_periodic_backup"

    fun scheduleAll(context: Context, wifiOnlyBackup: Boolean = true) {
        val wm = WorkManager.getInstance(context)
        val syncReq = PeriodicWorkRequestBuilder<DeltaSyncWorker>(30, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        wm.enqueueUniquePeriodicWork(WORK_SYNC, ExistingPeriodicWorkPolicy.KEEP, syncReq)

        val backupNet = if (wifiOnlyBackup) NetworkType.UNMETERED else NetworkType.CONNECTED
        val backupReq = PeriodicWorkRequestBuilder<BackupScheduleWorker>(6, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(backupNet)
                    .setRequiresBatteryNotLow(true)
                    .build(),
            )
            .build()
        wm.enqueueUniquePeriodicWork(WORK_BACKUP, ExistingPeriodicWorkPolicy.KEEP, backupReq)
    }
}
