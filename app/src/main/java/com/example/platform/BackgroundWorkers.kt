/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 */
package com.example.platform

/**
 * Jadwalin tiga CoroutineWorker lewat WorkManager: DeltaSyncWorker tiap 30 menit buat sync plus cek kesehatan bot, TrashPurgeWorker tiap 6 jam buat nguras pending_tg_deletes yang udah lewat masa tenggang (skip kalau read-only), sama BackupScheduleWorker buat evaluasi aturan backup berdasar status baterai asli.
 */

import android.content.Context
import android.os.BatteryManager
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

class TrashPurgeWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? VaultlineApp ?: return Result.failure()
        if (app.engine.settings.value.readOnlyMode) return Result.success()
        return runCatching {
            val removed = app.engine.drainPendingDeletes()
            if (removed > 0) {
                app.engine.logger.log("INFO", "TrashPurgeWorker", "Drained $removed expired pending Telegram deletes")
            }
            Result.success()
        }.getOrElse { Result.retry() }
    }
}

class BackupScheduleWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? VaultlineApp ?: return Result.failure()
        if (app.engine.settings.value.readOnlyMode) return Result.success()
        return runCatching {
            val bm = applicationContext.getSystemService(BatteryManager::class.java)
            val batteryPct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
            val charging = bm?.isCharging ?: false
            val rules = app.engine.backupRules().filter { it.enabled }
            val eligible = rules.count { rule ->
                (!rule.chargingOnly || charging) && batteryPct >= rule.minBatteryPct
            }
            app.engine.logger.log(
                "INFO",
                "BackupWorker",
                "Evaluated ${rules.size} enabled backup rule(s): $eligible eligible (battery=$batteryPct%, charging=$charging)",
            )
            Result.success()
        }.getOrElse { Result.retry() }
    }
}

object BackgroundWorkScheduler {
    private const val WORK_SYNC = "vaultline_periodic_sync"
    private const val WORK_BACKUP = "vaultline_periodic_backup"
    private const val WORK_TRASH_PURGE = "vaultline_periodic_trash_purge"

    fun scheduleAll(context: Context, wifiOnlyBackup: Boolean = true) {
        val wm = WorkManager.getInstance(context)
        val syncReq = PeriodicWorkRequestBuilder<DeltaSyncWorker>(30, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        wm.enqueueUniquePeriodicWork(WORK_SYNC, ExistingPeriodicWorkPolicy.KEEP, syncReq)

        val purgeReq = PeriodicWorkRequestBuilder<TrashPurgeWorker>(6, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        wm.enqueueUniquePeriodicWork(WORK_TRASH_PURGE, ExistingPeriodicWorkPolicy.KEEP, purgeReq)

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
