/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.screens

/**
 * Hub Transfer & Unduhan yang sekarang menyatu rapi di Beranda bergaya kartu Ukuran Katalog, lengkap dengan ringkasan Aktif/Antre/Selesai, filter semua kanal transfer, kontrol pause-resume-cancel instan, dan ModalBottomSheet pemilih berkas torrent ber-checkbox biar user bisa pilih file yang mau diunduh tanpa ribet.
 */

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SyncAlt
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.Formatters
import com.example.ui.MainUiState
import com.example.ui.components.ExpressiveGroupCard
import com.example.ui.components.ExpressiveIconBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.VaultIcons
import com.example.ui.components.VaultPullToRefreshBox
import com.example.ui.components.VaultlineEmptyState
import com.example.ui.components.VaultlineWavyLinearProgressIndicator
import com.example.ui.components.expressiveGroupShape
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.VaultlineExpressiveShapes
import vaultline.model.DownloadTaskItem
import vaultline.model.DownloadTaskState
import vaultline.model.JobState
import vaultline.model.PauseReason
import vaultline.model.SelfCheckStatus
import vaultline.model.TorrentFilePriority
import vaultline.model.TorrentItem
import vaultline.model.TransferJob
import vaultline.model.TransferKind

@Composable
fun TransfersScreen(
    state: MainUiState,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onCancel: (String) -> Unit,
    onRetry: (String) -> Unit,
    onOpenAddDownload: () -> Unit = {},
    onPauseDownload: (String) -> Unit = {},
    onResumeDownload: (String) -> Unit = {},
    onCancelDownload: (String) -> Unit = {},
    onSetTorrentPriority: (String, Int, TorrentFilePriority) -> Unit = { _, _, _ -> },
    onPauseTorrent: (String) -> Unit = {},
    onResumeTorrent: (String) -> Unit = {},
    onCancelTorrent: (String) -> Unit = {},
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    VaultPullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().widthIn(max = 1000.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    HomeTransfersHub(
                        state = state,
                        onPause = onPause,
                        onResume = onResume,
                        onCancel = onCancel,
                        onRetry = onRetry,
                        onOpenAddDownload = onOpenAddDownload,
                        onPauseDownload = onPauseDownload,
                        onResumeDownload = onResumeDownload,
                        onCancelDownload = onCancelDownload,
                        onSetTorrentPriority = onSetTorrentPriority,
                        onPauseTorrent = onPauseTorrent,
                        onResumeTorrent = onResumeTorrent,
                        onCancelTorrent = onCancelTorrent,
                    )
                }
            }
        }
    }
}

@Composable
fun HomeTransfersHub(
    state: MainUiState,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onCancel: (String) -> Unit,
    onRetry: (String) -> Unit,
    onOpenAddDownload: () -> Unit = {},
    onPauseDownload: (String) -> Unit = {},
    onResumeDownload: (String) -> Unit = {},
    onCancelDownload: (String) -> Unit = {},
    onSetTorrentPriority: (String, Int, TorrentFilePriority) -> Unit = { _, _, _ -> },
    onPauseTorrent: (String) -> Unit = {},
    onResumeTorrent: (String) -> Unit = {},
    onCancelTorrent: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var activeFilesTorrentId by remember { mutableStateOf<String?>(null) }

    val activeCount = remember(state.transferJobs, state.downloadTasks, state.torrents) {
        state.transferJobs.count { it.state == JobState.RUNNING || it.state == JobState.VERIFYING } +
            state.downloadTasks.count {
                it.state == DownloadTaskState.PROBING ||
                    it.state == DownloadTaskState.DOWNLOADING ||
                    it.state == DownloadTaskState.UPLOADING ||
                    it.state == DownloadTaskState.VERIFYING ||
                    it.state == DownloadTaskState.ENCRYPTING
            } +
            state.torrents.count {
                it.state == DownloadTaskState.PROBING ||
                    it.state == DownloadTaskState.DOWNLOADING ||
                    it.state == DownloadTaskState.UPLOADING ||
                    it.state == DownloadTaskState.VERIFYING
            }
    }
    val queuedCount = remember(state.transferJobs, state.downloadTasks, state.torrents) {
        state.transferJobs.count { it.state == JobState.QUEUED || it.state == JobState.PAUSED } +
            state.downloadTasks.count { it.state == DownloadTaskState.QUEUED || it.state == DownloadTaskState.PAUSED } +
            state.torrents.count { it.state == DownloadTaskState.QUEUED || it.state == DownloadTaskState.PAUSED }
    }
    val doneCount = remember(state.transferJobs, state.downloadTasks, state.torrents) {
        state.transferJobs.count { it.state == JobState.COMPLETED } +
            state.downloadTasks.count { it.state == DownloadTaskState.COMPLETED } +
            state.torrents.count { it.state == DownloadTaskState.COMPLETED }
    }

    val tabSpecs = listOf(
        0 to stringResource(R.string.transfers_tab_all),
        1 to stringResource(R.string.transfers_tab_uploads),
        2 to stringResource(R.string.transfers_tab_downloads),
        3 to stringResource(R.string.transfers_tab_http),
        4 to stringResource(R.string.transfers_tab_torrents),
    )

    val filteredJobs = when (selectedTab) {
        0 -> state.transferJobs
        1 -> state.transferJobs.filter { it.kind == TransferKind.UPLOAD }
        2 -> state.transferJobs.filter { it.kind == TransferKind.DOWNLOAD }
        else -> emptyList()
    }
    val filteredHttp = if (selectedTab == 0 || selectedTab == 3) state.downloadTasks else emptyList()
    val filteredTorrents = if (selectedTab == 0 || selectedTab == 4) state.torrents else emptyList()
    val isEmpty = filteredJobs.isEmpty() && filteredHttp.isEmpty() && filteredTorrents.isEmpty()

    val selectedTorrentForSheet = activeFilesTorrentId?.let { id ->
        state.torrents.firstOrNull { it.id == id }
    }

    Surface(
        modifier = modifier.fillMaxWidth().testTag("home_transfers_hub"),
        shape = RoundedCornerShape(VaultlineExpressiveShapes.cardHero),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header mirroring "Ukuran Katalog" card
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.home_transfers_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.torrent_dht_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onOpenAddDownload,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("add_download_button")
                        .dpadActivatable(onOpenAddDownload),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.transfers_add_download),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // 3 summary metric tiles mirroring HeroStatTile
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TransferMetricTile(
                    value = activeCount.toString(),
                    label = stringResource(R.string.home_transfers_active),
                    highlight = activeCount > 0,
                    modifier = Modifier.weight(1f),
                )
                TransferMetricTile(
                    value = queuedCount.toString(),
                    label = stringResource(R.string.home_transfers_queued),
                    highlight = false,
                    modifier = Modifier.weight(1f),
                )
                TransferMetricTile(
                    value = doneCount.toString(),
                    label = stringResource(R.string.home_transfers_done),
                    highlight = false,
                    modifier = Modifier.weight(1f),
                )
            }

            // Interactive filter pills
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(tabSpecs, key = { it.first }) { (idx, label) ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                            )
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("transfers_tab_$idx"),
                    )
                }
            }

            // Task list or compact empty state
            if (isEmpty) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    VaultlineEmptyState(
                        icon = VaultIcons.Transfers,
                        title = stringResource(R.string.home_transfers_empty_title),
                        body = if (selectedTab >= 3) {
                            stringResource(R.string.downloads_empty)
                        } else {
                            stringResource(R.string.home_transfers_empty_body)
                        },
                        actionLabel = stringResource(R.string.transfers_add_download),
                        actionIcon = Icons.Outlined.Add,
                        actionTestTag = "home_transfers_empty_add_button",
                        onAction = onOpenAddDownload,
                        tonalAction = true,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    filteredJobs.forEachIndexed { idx, job ->
                        TransferJobCard(
                            job = job,
                            idx = idx,
                            total = filteredJobs.size,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            onPause = onPause,
                            onResume = onResume,
                            onCancel = onCancel,
                            onRetry = onRetry,
                        )
                    }
                    filteredHttp.forEachIndexed { idx, task ->
                        HttpTaskCard(
                            task = task,
                            idx = idx,
                            total = filteredHttp.size,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            onPause = onPauseDownload,
                            onResume = onResumeDownload,
                            onCancel = onCancelDownload,
                        )
                    }
                    filteredTorrents.forEachIndexed { idx, torrent ->
                        TorrentCard(
                            torrent = torrent,
                            idx = idx,
                            total = filteredTorrents.size,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            onOpenFiles = { activeFilesTorrentId = torrent.id },
                            onPause = onPauseTorrent,
                            onResume = onResumeTorrent,
                            onCancel = onCancelTorrent,
                        )
                    }
                }
            }
        }
    }

    if (selectedTorrentForSheet != null) {
        TorrentFilesBottomSheet(
            torrent = selectedTorrentForSheet,
            onDismiss = { activeFilesTorrentId = null },
            onSetPriority = onSetTorrentPriority,
        )
    }
}

@Composable
private fun TransferMetricTile(
    value: String,
    label: String,
    highlight: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = if (highlight) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold,
                ),
                color = if (highlight) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlight) {
                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun localizedTaskState(state: DownloadTaskState): Pair<String, SelfCheckStatus> = when (state) {
    DownloadTaskState.QUEUED -> stringResource(R.string.transfers_state_queued) to SelfCheckStatus.WARN
    DownloadTaskState.PROBING, DownloadTaskState.DOWNLOADING, DownloadTaskState.UPLOADING ->
        stringResource(R.string.transfers_state_running) to SelfCheckStatus.OK
    DownloadTaskState.ENCRYPTING, DownloadTaskState.VERIFYING -> stringResource(R.string.transfers_state_verifying) to SelfCheckStatus.OK
    DownloadTaskState.PAUSED -> stringResource(R.string.transfers_state_paused_user) to SelfCheckStatus.WARN
    DownloadTaskState.COMPLETED -> stringResource(R.string.transfers_state_completed) to SelfCheckStatus.OK
    DownloadTaskState.FAILED -> stringResource(R.string.transfers_state_failed) to SelfCheckStatus.FAIL
    DownloadTaskState.CANCELLED -> stringResource(R.string.transfers_state_cancelled) to SelfCheckStatus.FAIL
}

@Composable
private fun TransferJobCard(
    job: TransferJob,
    idx: Int,
    total: Int,
    containerColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceContainerLow,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onCancel: (String) -> Unit,
    onRetry: (String) -> Unit,
) {
    val progress = if (job.sizeBytes > 0L) (job.doneBytes.toFloat() / job.sizeBytes.toFloat()).coerceIn(0f, 1f) else 0f
    val (labelRes, pillStatus) = when (job.state) {
        JobState.QUEUED -> R.string.transfers_state_queued to SelfCheckStatus.WARN
        JobState.RUNNING -> R.string.transfers_state_running to SelfCheckStatus.OK
        JobState.PAUSED -> (if (job.pauseReason == PauseReason.SYSTEM) R.string.transfers_state_paused_system else R.string.transfers_state_paused_user) to SelfCheckStatus.WARN
        JobState.VERIFYING -> R.string.transfers_state_verifying to SelfCheckStatus.OK
        JobState.COMPLETED -> R.string.transfers_state_completed to SelfCheckStatus.OK
        JobState.FAILED -> R.string.transfers_state_failed to SelfCheckStatus.FAIL
        JobState.CANCELLED -> R.string.transfers_state_cancelled to SelfCheckStatus.FAIL
    }
    ExpressiveGroupCard(shape = expressiveGroupShape(idx, total), containerColor = containerColor) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ExpressiveIconBadge(
                    icon = if (job.kind == TransferKind.UPLOAD) Icons.Outlined.Upload else Icons.Outlined.Download,
                    tint = if (job.kind == TransferKind.UPLOAD) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    sizeDp = 38,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = job.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(6.dp))
                StatusPill(text = stringResource(labelRes), status = pillStatus)
            }
            VaultlineWavyLinearProgressIndicator(
                progress = progress,
                animateWave = job.state == JobState.RUNNING,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${Formatters.formatBytes(job.doneBytes)} / ${Formatters.formatBytes(job.sizeBytes)}",
                    style = MonoNumericStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (job.state == JobState.RUNNING || job.state == JobState.QUEUED) {
                    IconButton(onClick = { onPause(job.id) }) {
                        Icon(Icons.Outlined.Pause, contentDescription = stringResource(R.string.action_pause))
                    }
                }
                if (job.state == JobState.PAUSED) {
                    IconButton(onClick = { onResume(job.id) }) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = stringResource(R.string.action_resume))
                    }
                }
                if (job.state == JobState.FAILED || job.state == JobState.CANCELLED) {
                    IconButton(onClick = { onRetry(job.id) }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.action_retry))
                    }
                }
                if (job.state !in setOf(JobState.COMPLETED, JobState.CANCELLED)) {
                    IconButton(onClick = { onCancel(job.id) }) {
                        Icon(Icons.Outlined.Cancel, contentDescription = stringResource(R.string.action_cancel))
                    }
                }
            }
            job.error?.let { err ->
                Text(text = err.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun HttpTaskCard(
    task: DownloadTaskItem,
    idx: Int,
    total: Int,
    containerColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceContainerLow,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onCancel: (String) -> Unit,
) {
    val progress = if (task.totalBytes > 0L) (task.doneBytes.toFloat() / task.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    val (label, status) = localizedTaskState(task.state)
    ExpressiveGroupCard(shape = expressiveGroupShape(idx, total), containerColor = containerColor) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ExpressiveIconBadge(
                    icon = Icons.Outlined.Public,
                    tint = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    sizeDp = 38,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(task.targetFileName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${task.connections} seg · ${task.folderTemplate}", style = MonoNumericStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(modifier = Modifier.width(6.dp))
                StatusPill(text = label, status = status)
            }
            VaultlineWavyLinearProgressIndicator(
                progress = progress,
                animateWave = task.state == DownloadTaskState.DOWNLOADING || task.state == DownloadTaskState.PROBING || task.state == DownloadTaskState.UPLOADING,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${Formatters.formatBytes(task.doneBytes)} / ${if (task.totalBytes > 0) Formatters.formatBytes(task.totalBytes) else "?"}",
                    style = MonoNumericStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                when (task.state) {
                    DownloadTaskState.QUEUED, DownloadTaskState.DOWNLOADING, DownloadTaskState.PROBING -> {
                        IconButton(onClick = { onPause(task.id) }) {
                            Icon(Icons.Outlined.Pause, contentDescription = stringResource(R.string.downloads_pause))
                        }
                    }
                    DownloadTaskState.PAUSED, DownloadTaskState.FAILED -> {
                        IconButton(onClick = { onResume(task.id) }) {
                            Icon(
                                if (task.state == DownloadTaskState.FAILED) Icons.Outlined.Refresh else Icons.Outlined.PlayArrow,
                                contentDescription = stringResource(R.string.downloads_resume),
                            )
                        }
                    }
                    else -> Unit
                }
                if (task.state !in setOf(DownloadTaskState.COMPLETED, DownloadTaskState.CANCELLED)) {
                    IconButton(onClick = { onCancel(task.id) }) {
                        Icon(Icons.Outlined.Cancel, contentDescription = stringResource(R.string.downloads_cancel))
                    }
                }
            }
            task.errorMessage?.let { err ->
                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun TorrentCard(
    torrent: TorrentItem,
    idx: Int,
    total: Int,
    containerColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceContainerLow,
    onOpenFiles: () -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onCancel: (String) -> Unit,
) {
    val progress = if (torrent.totalPieces > 0) (torrent.completedPieces.toFloat() / torrent.totalPieces.toFloat()).coerceIn(0f, 1f) else 0f
    val (label, status) = localizedTaskState(torrent.state)
    val selectedFilesCount = torrent.files.count { it.priority != TorrentFilePriority.SKIP }
    val totalFilesCount = torrent.files.size

    ExpressiveGroupCard(shape = expressiveGroupShape(idx, total), containerColor = containerColor) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ExpressiveIconBadge(
                    icon = Icons.Outlined.SyncAlt,
                    tint = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    sizeDp = 38,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(torrent.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "${torrent.completedPieces}/${torrent.totalPieces} pcs · ${torrent.peerCount} peers",
                        style = MonoNumericStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (torrent.isPrivate) {
                    StatusPill(text = stringResource(R.string.downloads_private_badge), status = SelfCheckStatus.WARN)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                StatusPill(text = label, status = status)
            }
            VaultlineWavyLinearProgressIndicator(
                progress = progress,
                animateWave = torrent.state == DownloadTaskState.DOWNLOADING || torrent.state == DownloadTaskState.PROBING || torrent.state == DownloadTaskState.QUEUED,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${Formatters.formatBytes(torrent.doneBytes)} / ${if (torrent.totalBytes > 0) Formatters.formatBytes(torrent.totalBytes) else "?"}",
                    style = MonoNumericStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                FilledTonalButton(
                    onClick = onOpenFiles,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("torrent_files_${torrent.id}"),
                ) {
                    Icon(Icons.Outlined.Checklist, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.torrent_files_button, selectedFilesCount, totalFilesCount),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                    )
                }
                when (torrent.state) {
                    DownloadTaskState.QUEUED, DownloadTaskState.PROBING, DownloadTaskState.DOWNLOADING -> {
                        IconButton(
                            onClick = { onPause(torrent.id) },
                            modifier = Modifier.testTag("torrent_pause_${torrent.id}"),
                        ) {
                            Icon(Icons.Outlined.Pause, contentDescription = stringResource(R.string.downloads_pause))
                        }
                    }
                    DownloadTaskState.PAUSED, DownloadTaskState.FAILED -> {
                        IconButton(
                            onClick = { onResume(torrent.id) },
                            modifier = Modifier.testTag("torrent_resume_${torrent.id}"),
                        ) {
                            Icon(
                                if (torrent.state == DownloadTaskState.FAILED) Icons.Outlined.Refresh else Icons.Outlined.PlayArrow,
                                contentDescription = stringResource(R.string.downloads_resume),
                            )
                        }
                    }
                    else -> Unit
                }
                if (torrent.state !in setOf(DownloadTaskState.COMPLETED, DownloadTaskState.CANCELLED)) {
                    IconButton(
                        onClick = { onCancel(torrent.id) },
                        modifier = Modifier.testTag("torrent_cancel_${torrent.id}"),
                    ) {
                        Icon(Icons.Outlined.Cancel, contentDescription = stringResource(R.string.downloads_cancel))
                    }
                }
            }
            torrent.errorMessage?.let { err ->
                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TorrentFilesBottomSheet(
    torrent: TorrentItem,
    onDismiss: () -> Unit,
    onSetPriority: (String, Int, TorrentFilePriority) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectedFiles = torrent.files.filter { it.priority != TorrentFilePriority.SKIP }
    val selectedBytes = selectedFiles.sumOf { it.sizeBytes }
    val totalBytes = torrent.files.sumOf { it.sizeBytes }.takeIf { it > 0L } ?: torrent.totalBytes

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = Dp.Unspecified,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.torrent_files_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = torrent.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close))
                }
            }

            if (torrent.files.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Text(
                            text = stringResource(R.string.torrent_files_waiting),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(
                            R.string.torrent_files_summary,
                            selectedFiles.size,
                            Formatters.formatBytes(selectedBytes),
                            Formatters.formatBytes(totalBytes),
                        ),
                        style = MonoNumericStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            torrent.files.forEach { f ->
                                if (f.priority == TorrentFilePriority.SKIP) {
                                    onSetPriority(torrent.id, f.fileIndex, TorrentFilePriority.NORMAL)
                                }
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("torrent_select_all_files"),
                    ) {
                        Text(stringResource(R.string.torrent_files_select_all), maxLines = 1)
                    }
                    TextButton(
                        onClick = {
                            torrent.files.forEach { f ->
                                if (f.priority != TorrentFilePriority.SKIP) {
                                    onSetPriority(torrent.id, f.fileIndex, TorrentFilePriority.SKIP)
                                }
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("torrent_skip_all_files"),
                    ) {
                        Text(stringResource(R.string.torrent_files_select_none), maxLines = 1)
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(torrent.files, key = { it.fileIndex }) { f ->
                        val isSelected = f.priority != TorrentFilePriority.SKIP
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onSetPriority(
                                        torrent.id,
                                        f.fileIndex,
                                        if (isSelected) TorrentFilePriority.SKIP else TorrentFilePriority.NORMAL,
                                    )
                                },
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { checked ->
                                            onSetPriority(
                                                torrent.id,
                                                f.fileIndex,
                                                if (checked) TorrentFilePriority.NORMAL else TorrentFilePriority.SKIP,
                                            )
                                        },
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = f.relativePath,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = Formatters.formatBytes(f.sizeBytes),
                                            style = MonoNumericStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.padding(start = 48.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    TorrentFilePriority.entries.forEach { p ->
                                        FilterChip(
                                            selected = f.priority == p,
                                            onClick = { onSetPriority(torrent.id, f.fileIndex, p) },
                                            label = {
                                                Text(
                                                    when (p) {
                                                        TorrentFilePriority.SKIP -> stringResource(R.string.downloads_priority_skip)
                                                        TorrentFilePriority.NORMAL -> stringResource(R.string.downloads_priority_normal)
                                                        TorrentFilePriority.HIGH -> stringResource(R.string.downloads_priority_high)
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                )
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
