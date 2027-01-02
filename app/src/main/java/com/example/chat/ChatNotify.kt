/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.chat

/**
 * Pengurus channel & notifikasi chat lokal biar pesan baru dan status sync tetep kelihatan jelas tanpa Firebase atau telemetri luar.
 */

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity

/** Stage 4: notifikasi chat lokal (Firebase-Free, tanpa telemetri). */
object ChatNotify {
    const val CHANNEL_MESSAGES: String = "vaultline-chat-messages"
    const val CHANNEL_SYNC: String = "vaultline-chat-sync"

    fun ensureChannels(context: Context) {
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_MESSAGES,
                context.getString(com.example.R.string.chat_s4_noti_messages),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = context.getString(com.example.R.string.chat_s4_noti_new_message) },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_SYNC,
                context.getString(com.example.R.string.chat_s4_noti_sync),
                NotificationManager.IMPORTANCE_LOW,
            ).apply { description = context.getString(com.example.R.string.chat_s4_noti_sync) },
        )
    }

    fun openIntent(context: Context, peerKey: String, topicId: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_CHAT_PEER_KEY, peerKey)
            putExtra(MainActivity.EXTRA_CHAT_TOPIC_ID, topicId)
        }
        return PendingIntent.getActivity(
            context,
            (peerKey.hashCode() * 31 + topicId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** Notifikasi gaya MessagingStyle dengan privasi lockscreen adaptif. */
    fun showMessage(
        context: Context,
        peerKey: String,
        topicId: Int,
        senderName: String,
        messageText: String,
        unreadCount: Int,
        lockscreenPrivate: Boolean,
    ) {
        ensureChannels(context)
        val content = if (lockscreenPrivate) context.getString(com.example.R.string.chat_s4_noti_new_message) else messageText
        val title = if (lockscreenPrivate) context.getString(com.example.R.string.chat_s4_noti_new_message) else senderName
        val style = NotificationCompat.MessagingStyle("Vaultline")
            .addMessage(content, System.currentTimeMillis(), senderName)
        val builder = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(style)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(
                if (lockscreenPrivate) NotificationCompat.VISIBILITY_SECRET else NotificationCompat.VISIBILITY_PRIVATE,
            )
            .setAutoCancel(true)
            .setContentIntent(openIntent(context, peerKey, topicId))
            .setNumber(unreadCount.coerceAtLeast(1))
        try {
            NotificationManagerCompat.from(context).notify(peerKey.hashCode(), builder.build())
        } catch (_: SecurityException) {
            // Tanpa izin POST_NOTIFICATIONS: tidak ada notifikasi (jujur).
        }
    }

    fun cancel(context: Context, peerKey: String) {
        runCatching { NotificationManagerCompat.from(context).cancel(peerKey.hashCode()) }
    }
}
