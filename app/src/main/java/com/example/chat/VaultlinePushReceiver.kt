/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.chat

/**
 * Penerima UnifiedPush (Firebase-Free) buat ngubah endpoint base64-url jadi token WebPush Telegram tanpa pernah nge-log rahasia endpoint.
 */

import android.content.Context
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import org.unifiedpush.android.connector.MessagingReceiver
import org.unifiedpush.android.connector.data.PushEndpoint
import org.unifiedpush.android.connector.data.PushMessage
import java.util.Base64

/**
 * Stage 4: penerima UnifiedPush (opsional, Firebase-Free).
 *
 * - NEW_ENDPOINT: kunci diurai base64-url -> raw bytes -> b64 standar untuk
 *   token WebPush Telegram (p256dh/auth). Endpoint tidak pernah di-log.
 * - MESSAGE: menjadwalkan [ChatSyncWorker] untuk sinkronisasi akurat;
 *   konten push tidak dipercaya sebagai isi pesan.
 * - UNREGISTERED / REGISTRATION_FAILED: mengatur ulang state push lokal.
 */
class VaultlinePushReceiver : MessagingReceiver() {

    override fun onNewEndpoint(context: Context, endpoint: PushEndpoint, instance: String) {
        val pubKey = decodeBase64Url(endpoint.pubKeySet?.pubKey)
        val auth = decodeBase64Url(endpoint.pubKeySet?.auth)
        val appContext = context.applicationContext
        UnifiedPushBridgeHolder.dispatchEndpoint(appContext, endpoint.url, pubKey, auth)
    }

    override fun onMessage(context: Context, message: PushMessage, instance: String) {
        ChatSyncWorker.enqueue(
            context.applicationContext,
            ChatSyncWorker.REASON_PUSH,
        )
    }

    override fun onRegistrationFailed(
        context: Context,
        reason: org.unifiedpush.android.connector.FailedReason,
        instance: String,
    ) {
        UnifiedPushBridgeHolder.dispatchFailure(context.applicationContext, reason.name)
    }

    override fun onUnregistered(context: Context, instance: String) {
        UnifiedPushBridgeHolder.dispatchUnregistered(context.applicationContext)
    }

    private fun decodeBase64Url(value: String?): String {
        if (value.isNullOrBlank()) return ""
        val bytes = runCatching { Base64.getUrlDecoder().decode(value) }.getOrNull() ?: return ""
        return Base64.getEncoder().encodeToString(bytes)
    }
}

/** Jembatan statis dari receiver ke ViewModel aktif (tanpa singleton bocor). */
object UnifiedPushBridgeHolder {
    @Volatile
    var handler: ((endpoint: String, pubKeyB64: String, authB64: String) -> Unit)? = null

    @Volatile
    var failureHandler: ((reason: String) -> Unit)? = null

    @Volatile
    var unregisterHandler: (() -> Unit)? = null

    fun dispatchEndpoint(context: Context, endpoint: String, pubKeyB64: String, authB64: String) {
        val h = handler
        if (h != null) {
            h(endpoint, pubKeyB64, authB64)
        } else {
            ChatSyncWorker.enqueue(context, ChatSyncWorker.REASON_PUSH)
        }
    }

    fun dispatchFailure(context: Context, reason: String) {
        failureHandler?.invoke(reason) ?: Unit
    }

    fun dispatchUnregistered(context: Context) {
        unregisterHandler?.invoke() ?: Unit
    }
}

object ChatSyncWorker {
    const val REASON_PUSH: String = "unifiedpush"
    const val REASON_PERIODIC: String = "periodic"

    /** Dipasang ViewModel: mengembalikan true bila ada pesan baru disinkron. */
    @Volatile
    var hook: (suspend () -> Boolean)? = null

    fun enqueue(context: Context, reason: String) {
        val request = OneTimeWorkRequestBuilder<ChatSyncWorkerImpl>()
            .setInputData(Data.Builder().putString("reason", reason).build())
            .build()
        runCatching { WorkManager.getInstance(context).enqueue(request) }
    }
}
