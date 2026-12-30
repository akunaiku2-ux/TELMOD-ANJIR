/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.platform

/**
 * Tiga CoroutineWorker WorkManager plus BackupExecutor asli: DeltaSyncWorker buat sync dan cek bot, TrashPurgeWorker buat nguras pending delete, sama BackupScheduleWorker yang beneran nyusurin folder SAF/lokal, ngefilter glob, cek duplikat, dan nge-queue upload tanpa ngasal.
 */

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.provider.DocumentsContract
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.VaultlineApp
import java.io.File
import java.util.ArrayDeque
import java.util.concurrent.TimeUnit
import vaultline.engine.BackupMatcher
import vaultline.engine.DriveGateway
import vaultline.model.AuthStep
import vaultline.model.BackupCandidate
import vaultline.model.BackupRule

data class BackupRunSummary(
    val rulesEvaluated: Int = 0,
    val rulesEligible: Int = 0,
    val queuedUploads: Int = 0,
    val skippedDuplicates: Int = 0,
    val skippedReadOnly: Boolean = false,
    val skippedUnauthenticated: Boolean = false,
)

object BackupExecutor {
    private const val MAX_DEPTH = 4
    private const val MAX_FILES_PER_RULE = 500

    suspend fun runRules(
        context: Context,
        engine: DriveGateway,
        force: Boolean = false,
    ): BackupRunSummary {
        if (engine.settings.value.readOnlyMode) {
            return BackupRunSummary(skippedReadOnly = true)
        }
        if (engine.authState.value.step != AuthStep.AUTHENTICATED) {
            return BackupRunSummary(skippedUnauthenticated = true)
        }
        val rules = engine.backupRules().filter { it.enabled }
        if (rules.isEmpty()) {
            return BackupRunSummary()
        }
        val bm = context.getSystemService(BatteryManager::class.java)
        val batteryPct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            ?.takeIf { it in 0..100 } ?: 100
        val charging = bm?.isCharging ?: false
        val unmetered = isUnmeteredNetwork(context)

        var eligibleCount = 0
        var queued = 0
        var duplicates = 0

        for (rule in rules) {
            val deviceEligible = (!rule.chargingOnly || charging) &&
                batteryPct >= rule.minBatteryPct &&
                (!rule.wifiOnly || unmetered)
            if (!force && !deviceEligible) continue
            eligibleCount++

            val candidates = scanFolder(context, rule.folderUri)
            val matched = BackupMatcher.evaluate(candidates, rule)
            for (candidate in matched) {
                val mime = MediaMimeHelper.resolveMime(candidate.displayName)
                val targetParentId = resolveTargetFolder(engine, rule, candidate.displayName, mime)
                if (engine.hasFileMatching(targetParentId, candidate.displayName, candidate.sizeBytes)) {
                    duplicates++
                    continue
                }
                runCatching {
                    engine.enqueueUpload(
                        localUri = candidate.sourceUri,
                        name = candidate.displayName,
                        sizeBytes = candidate.sizeBytes,
                        parentId = targetParentId,
                    )
                    queued++
                }.onFailure { err ->
                    engine.logger.log(
                        "WARN",
                        "BackupExecutor",
                        "Failed to queue backup ${candidate.displayName}: ${err.message ?: err.javaClass.simpleName}",
                    )
                }
            }
        }

        engine.logger.log(
            "INFO",
            "BackupExecutor",
            "Evaluated ${rules.size} rule(s), eligible=$eligibleCount, queued=$queued, skippedDuplicates=$duplicates (force=$force, battery=$batteryPct%, charging=$charging, unmetered=$unmetered)",
        )
        return BackupRunSummary(
            rulesEvaluated = rules.size,
            rulesEligible = eligibleCount,
            queuedUploads = queued,
            skippedDuplicates = duplicates,
        )
    }

    private suspend fun resolveTargetFolder(
        engine: DriveGateway,
        rule: BackupRule,
        fileName: String,
        mimeType: String,
    ): String? {
        val template = rule.folderTemplate.trim()
        if (template.isEmpty() && !rule.sortByMime) return rule.targetParentId
        return engine.resolveBackupFolder(
            template = template.ifEmpty { "Backups/{device}/{yyyy}/{mm}" },
            itemName = fileName,
            mimeType = mimeType,
            sortByMime = rule.sortByMime,
            baseParentId = rule.targetParentId,
        ) ?: rule.targetParentId
    }

    private fun isUnmeteredNetwork(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return true
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    internal fun scanFolder(context: Context, folderUriString: String): List<BackupCandidate> {
        val trimmed = folderUriString.trim()
        if (trimmed.isEmpty()) return emptyList()
        return if (trimmed.startsWith("file://", ignoreCase = true) || trimmed.startsWith("/")) {
            val root = if (trimmed.startsWith("file://", ignoreCase = true)) {
                Uri.parse(trimmed).path?.let { File(it) } ?: return emptyList()
            } else {
                File(trimmed)
            }
            scanLocalDirectory(root)
        } else {
            val treeUri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return emptyList()
            scanSafTree(context, treeUri)
        }
    }

    private fun scanLocalDirectory(root: File): List<BackupCandidate> {
        if (!root.exists() || !root.isDirectory) return emptyList()
        val out = ArrayList<BackupCandidate>()
        val queue = ArrayDeque<Pair<File, Int>>()
        queue.add(root to 0)
        while (queue.isNotEmpty() && out.size < MAX_FILES_PER_RULE) {
            val (dir, depth) = queue.removeFirst()
            val children = dir.listFiles() ?: continue
            for (child in children) {
                if (out.size >= MAX_FILES_PER_RULE) break
                if (child.isDirectory) {
                    if (depth < MAX_DEPTH) queue.add(child to depth + 1)
                } else if (child.isFile && child.length() > 0L) {
                    out.add(
                        BackupCandidate(
                            sourceUri = Uri.fromFile(child).toString(),
                            displayName = child.name,
                            sizeBytes = child.length(),
                            mtimeMs = child.lastModified(),
                        ),
                    )
                }
            }
        }
        return out
    }

    private fun scanSafTree(context: Context, treeUri: Uri): List<BackupCandidate> {
        val resolver = context.contentResolver
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return emptyList()
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        val out = ArrayList<BackupCandidate>()
        val queue = ArrayDeque<Pair<String, Int>>()
        queue.add(rootDocId to 0)
        while (queue.isNotEmpty() && out.size < MAX_FILES_PER_RULE) {
            val (docId, depth) = queue.removeFirst()
            val childrenUri = runCatching {
                DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            }.getOrNull() ?: continue
            runCatching {
                resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    while (cursor.moveToNext() && out.size < MAX_FILES_PER_RULE) {
                        val childId = cursor.getString(0) ?: continue
                        val name = cursor.getString(1) ?: continue
                        val mime = cursor.getString(2).orEmpty()
                        val size = if (cursor.isNull(3)) 0L else cursor.getLong(3)
                        val mtime = if (cursor.isNull(4)) 0L else cursor.getLong(4)
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (depth < MAX_DEPTH) queue.add(childId to depth + 1)
                        } else if (size > 0L) {
                            val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                            out.add(
                                BackupCandidate(
                                    sourceUri = fileUri.toString(),
                                    displayName = name,
                                    sizeBytes = size,
                                    mtimeMs = mtime,
                                ),
                            )
                        }
                    }
                }
            }
        }
        return out
    }
}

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
        return runCatching {
            BackupExecutor.runRules(applicationContext, app.engine, force = false)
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
