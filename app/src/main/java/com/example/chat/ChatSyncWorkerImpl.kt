package com.example.chat

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * Stage 4: worker sinkronisasi chat lokal. Memanggil hook yang dipasang
 * ViewModel; tanpa hook (app belum pernah dibuka sesi ini) hasilnya sukses
 * tanpa notifikasi palsu — deretan berikutnya akan menyusul saat app aktif.
 */
class ChatSyncWorkerImpl(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val hook = ChatSyncWorker.hook ?: return Result.success()
        val hasUpdates = runCatching { hook() }.getOrDefault(false)
        return if (hasUpdates) Result.success() else Result.retry()
    }
}
