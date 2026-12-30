/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.model

/**
 * Kumpulan event sealed interface DriveEvent yang dipancarin engine ke UI—dari progres transfer, update daftar unduhan HTTP/torrent, status koneksi DC, cooldown bot, sampe peringatan clock skew dan disk mepet.
 */

sealed interface DriveEvent {
    data class AuthStateChanged(val state: AuthState) : DriveEvent
    data class JobStateChanged(val job: TransferJob) : DriveEvent
    data class AllWorkersCooldown(val retryInSeconds: Int) : DriveEvent
    data class ConnectionStateChanged(val dcId: Int, val state: ConnectionState) : DriveEvent
    data class CatalogChanged(val parentIds: Set<String?>) : DriveEvent
    data class SyncStatusChanged(val status: SyncStatus) : DriveEvent
    data class JobProgress(val jobs: List<TransferJob>) : DriveEvent
    data object DownloadsChanged : DriveEvent
    data class BotStatusChanged(val botId: Long, val status: BotStatus, val detail: String? = null) : DriveEvent
    data class ClockSkewWarning(val skewSeconds: Long) : DriveEvent
    data class LowDiskSpace(val availableBytes: Long, val requiredBytes: Long) : DriveEvent
    data class UpdateRequired(val reason: String) : DriveEvent
}
