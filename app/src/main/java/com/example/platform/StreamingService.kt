/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.platform

/**
 * Foreground service ringan buat jagain LoopbackRangeServer tetep hidup waktu VLC/MX Player/mpv muter video di luar Vaultline; otomatis berhenti sendiri begitu stream nganggur 5 menit atau tombol Stop ditekan.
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
import kotlinx.coroutines.launch

class StreamingService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var watcherJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopStreaming()
            return START_NOT_STICKY
        }
        val fileName = intent?.getStringExtra(EXTRA_FILE_NAME).orEmpty().ifBlank { getString(R.string.app_name) }
        val notification = buildNotification(fileName)
        val started = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(NOTIF_ID, notification)
            }
        }.isSuccess
        if (!started) {
            stopSelf()
            return START_NOT_STICKY
        }
        val app = applicationContext as VaultlineApp
        watcherJob?.cancel()
        watcherJob = serviceScope.launch {
            while (true) {
                delay(CHECK_INTERVAL_MS)
                val idleMs = System.currentTimeMillis() - app.engine.lastStreamActivityMs()
                if (!app.engine.isRangeServerServing() || (!app.engine.isStreamingBusy() && idleMs >= IDLE_TIMEOUT_MS)) {
                    stopStreaming()
                    break
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        stopStreaming()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        watcherJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun stopStreaming() {
        val app = applicationContext as VaultlineApp
        app.engine.revokeAllStreamUrls()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotification(fileName: String) =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.streaming_notification_title, fileName))
            .setOngoing(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            .addAction(
                0,
                getString(R.string.streaming_notification_stop),
                PendingIntent.getService(
                    this,
                    1,
                    Intent(this, StreamingService::class.java).setAction(ACTION_STOP),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            .build()

    companion object {
        const val CHANNEL_ID = "vaultline_streaming"
        const val NOTIF_ID = 1002
        const val ACTION_STOP = "vaultline.action.STOP_STREAMING"
        const val EXTRA_FILE_NAME = "extra_file_name"
        private const val CHECK_INTERVAL_MS = 30_000L
        private const val IDLE_TIMEOUT_MS = 5L * 60_000L

        fun ensureChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        context.getString(R.string.streaming_channel_name),
                        NotificationManager.IMPORTANCE_LOW,
                    ),
                )
            }
        }

        fun start(context: Context, fileName: String) {
            val intent = Intent(context, StreamingService::class.java).apply {
                putExtra(EXTRA_FILE_NAME, fileName)
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }
    }
}
