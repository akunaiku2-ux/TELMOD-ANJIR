/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.platform

/**
 * Foreground Service dataSync yang ngawal transfer biar nggak dibunuh OS, udah pakai guard startForeground, watcher otomatis yang berentiin notifikasi pas antrean kosong, handler onTimeout rapi, sama helper start() yang aman dipanggil dari mana aja.
 */

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.VaultlineApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import vaultline.model.JobState
import vaultline.model.PauseReason

class TransferService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var watcherJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = applicationContext as VaultlineApp
        val nm = getSystemService(NotificationManager::class.java)
        val initialNotification = buildNotification(getString(R.string.transfer_notification_title), hasPaused = false)
        val promoted = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIF_ID, initialNotification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(NOTIF_ID, initialNotification)
            }
        }.isSuccess
        if (!promoted) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        when (intent?.action) {
            ACTION_PAUSE_ALL -> {
                serviceScope.launch {
                    app.engine.jobs().forEach { app.engine.pauseJob(it.id, PauseReason.USER) }
                    nm.notify(NOTIF_ID, buildNotification(getString(R.string.transfers_state_paused_user), hasPaused = true))
                }
            }
            ACTION_RESUME_ALL -> {
                serviceScope.launch {
                    app.engine.jobs().forEach { app.engine.resumeJob(it.id) }
                    nm.notify(NOTIF_ID, buildNotification(getString(R.string.transfer_notification_title), hasPaused = false))
                }
            }
            ACTION_CANCEL_ALL -> {
                serviceScope.launch {
                    app.engine.jobs().forEach { app.engine.cancelJob(it.id) }
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
                return START_NOT_STICKY
            }
        }
        startWatcher(app, nm)
        return START_NOT_STICKY
    }

    private fun startWatcher(app: VaultlineApp, nm: NotificationManager) {
        if (watcherJob?.isActive == true) return
        watcherJob = serviceScope.launch {
            var idleTicks = 0
            while (isActive) {
                delay(2_000L)
                val jobs = runCatching { app.engine.jobs() }.getOrDefault(emptyList())
                val activeCount = jobs.count {
                    it.state == JobState.QUEUED || it.state == JobState.RUNNING || it.state == JobState.VERIFYING
                }
                val pausedCount = jobs.count { it.state == JobState.PAUSED }
                if (activeCount == 0 && pausedCount == 0) {
                    idleTicks++
                    if (idleTicks >= 2) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                        break
                    }
                } else {
                    idleTicks = 0
                    val allPaused = activeCount == 0 && pausedCount > 0
                    val text = getString(
                        if (allPaused) R.string.transfers_state_paused_user else R.string.transfer_notification_title,
                    )
                    nm.notify(NOTIF_ID, buildNotification(text, hasPaused = allPaused))
                }
            }
        }
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        val app = applicationContext as VaultlineApp
        serviceScope.launch {
            app.engine.jobs().forEach { app.engine.pauseJob(it.id, PauseReason.SYSTEM) }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        watcherJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun buildNotification(text: String, hasPaused: Boolean) =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            .apply {
                if (hasPaused) {
                    addAction(
                        0,
                        getString(R.string.action_resume),
                        PendingIntent.getService(
                            this@TransferService,
                            3,
                            Intent(this@TransferService, TransferService::class.java).setAction(ACTION_RESUME_ALL),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                        ),
                    )
                } else {
                    addAction(
                        0,
                        getString(R.string.action_pause),
                        PendingIntent.getService(
                            this@TransferService,
                            1,
                            Intent(this@TransferService, TransferService::class.java).setAction(ACTION_PAUSE_ALL),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                        ),
                    )
                }
            }
            .addAction(
                0,
                getString(R.string.action_cancel),
                PendingIntent.getService(
                    this,
                    2,
                    Intent(this, TransferService::class.java).setAction(ACTION_CANCEL_ALL),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            .build()

    companion object {
        const val CHANNEL_ID = "vaultline_transfers"
        const val NOTIF_ID = 1001
        const val ACTION_PAUSE_ALL = "vaultline.action.PAUSE_ALL"
        const val ACTION_RESUME_ALL = "vaultline.action.RESUME_ALL"
        const val ACTION_CANCEL_ALL = "vaultline.action.CANCEL_ALL"

        fun start(context: Context) {
            runCatching {
                ensureChannel(context)
                ContextCompat.startForegroundService(context, Intent(context, TransferService::class.java))
            }
        }

        fun ensureChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        context.getString(R.string.transfer_channel_name),
                        NotificationManager.IMPORTANCE_LOW,
                    ),
                )
            }
        }
    }
}
