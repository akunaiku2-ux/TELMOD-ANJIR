/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.screens

/**
 * Layar Transfer Vaultline bergaya Sovereign Expressive: 5 filter full-bleed (Semua, Unggahan, Unduhan, Tautan, Torrent), progress bar bergelombang M3E buat tugas aktif, badge status terlokalisasi tanpa enum mentah huruf besar, sama empty state langsung di kanvas dengan CTA Tambah Unduhan.
 */

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SyncAlt
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.Formatters
import com.example.ui.MainUiState
import com.example.ui.components.ExpressiveGroupCard
import com.example.ui.components.ExpressiveIconBadge
import com.example.ui.components.FilterPillItem
import com.example.ui.components.StatusPill
import com.example.ui.components.VaultIcons
import com.example.ui.components.VaultPullToRefreshBox
import com.example.ui.components.VaultlineEmptyState
import com.example.ui.components.VaultlineFilterChipRow
import com.example.ui.components.VaultlineWavyLinearProgressIndicator
import com.example.ui.components.expressiveGroupShape
import com.example.ui.theme.MonoNumericStyle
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
    onCancelDownload: (String) -> Unit = {},
    onSetTorrentPriority: (String, Int, TorrentFilePriority) -> Unit = { _, _, _ -> },
    onPauseTorrent: (String) -> Unit = {},
    onResumeTorrent: (String) -> Unit = {},
    onCancelTorrent: (String) -> Unit = {},
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabItems = listOf(
        FilterPillItem(0, stringResource(R.string.transfers_tab_all), testTag = "transfers_tab_0"),
        FilterPillItem(1, stringResource(R.string.transfers_tab_uploads), testTag = "transfers_tab_1"),
        FilterPillItem(2, stringResource(R.string.transfers_tab_downloads), testTag = "transfers_tab_2"),
        FilterPillItem(3, stringResource(R.string.transfers_tab_http), testTag = "transfers_tab_3"),
        FilterPillItem(4, stringResource(R.string.transfers_tab_torrents), testTag = "transfers_tab_4"),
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

    VaultPullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().widthIn(max = 760.dp),
                contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.nav_transfers),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = onOpenAddDownload,
                            shape = CircleShape,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("add_download_button")
                                .dpadActivatable(onOpenAddDownload),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.transfers_add_download), maxLines = 1)
                        }
                    }
                }

                item {
                    VaultlineFilterChipRow(
                        items = tabItems,
                        selected = selectedTab,
                        onSelect = { selectedTab = it },
                    )
                }

                if (isEmpty) {
                    item {
                        VaultlineEmptyState(
                            icon = VaultIcons.Transfers,
                            title = stringResource(R.string.transfers_empty_title),
                            body = if (selectedTab >= 3) {
                                stringResource(R.string.downloads_empty)
                            } else {
                                stringResource(R.string.transfers_empty_body)
                            },
                            actionLabel = stringResource(R.string.transfers_add_download),
                            actionIcon = Icons.Outlined.Add,
                            onAction = onOpenAddDownload,
                            modifier = Modifier.padding(top = 24.dp),
                        )
                    }
                }

                if (filteredJobs.isNotEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            filteredJobs.forEachIndexed { idx, job ->
                                TransferJobCard(job, idx, filteredJobs.size, onPause, onResume, onCancel, onRetry)
                            }
                        }
                    }
                }

                if (filteredHttp.isNotEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            filteredHttp.forEachIndexed { idx, task ->
                                HttpTaskCard(task, idx, filteredHttp.size, onPauseDownload, onCancelDownload)
                            }
                        }
                    }
                }

                if (filteredTorrents.isNotEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            filteredTorrents.forEachIndexed { idx, torrent ->
                                TorrentCard(
                                    torrent = torrent,
                                    idx = idx,
                                    total = filteredTorrents.size,
                                    onSetPriority = onSetTorrentPriority,
                                    onPause = onPauseTorrent,
                                    onResume = onResumeTorrent,
                                    onCancel = onCancelTorrent,
                                )
                            }
                        }
                    }
                }
            }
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
    ExpressiveGroupCard(shape = expressiveGroupShape(idx, total)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ExpressiveIconBadge(
                    icon = if (job.kind == TransferKind.UPLOAD) Icons.Outlined.Upload else Icons.Outlined.Download,
                    tint = if (job.kind == TransferKind.UPLOAD) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    sizeDp = 38,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = job.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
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
    onPause: (String) -> Unit,
    onCancel: (String) -> Unit,
) {
    val progress = if (task.totalBytes > 0L) (task.doneBytes.toFloat() / task.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    val (label, status) = localizedTaskState(task.state)
    ExpressiveGroupCard(shape = expressiveGroupShape(idx, total)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ExpressiveIconBadge(
                    icon = Icons.Outlined.Public,
                    tint = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    sizeDp = 38,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(task.targetFileName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${task.connections} seg · ${task.folderTemplate}", style = MonoNumericStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusPill(text = label, status = status)
            }
            VaultlineWavyLinearProgressIndicator(
                progress = progress,
                animateWave = task.state == DownloadTaskState.DOWNLOADING || task.state == DownloadTaskState.UPLOADING,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${Formatters.formatBytes(task.doneBytes)} / ${if (task.totalBytes > 0) Formatters.formatBytes(task.totalBytes) else "?"}",
                    style = MonoNumericStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (task.state == DownloadTaskState.DOWNLOADING || task.state == DownloadTaskState.PROBING) {
                    IconButton(onClick = { onPause(task.id) }) {
                        Icon(Icons.Outlined.Pause, contentDescription = stringResource(R.string.downloads_pause))
                    }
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
    onSetPriority: (String, Int, TorrentFilePriority) -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onCancel: (String) -> Unit,
) {
    val progress = if (torrent.totalPieces > 0) (torrent.completedPieces.toFloat() / torrent.totalPieces.toFloat()).coerceIn(0f, 1f) else 0f
    val (label, status) = localizedTaskState(torrent.state)
    ExpressiveGroupCard(shape = expressiveGroupShape(idx, total)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ExpressiveIconBadge(
                    icon = Icons.Outlined.SyncAlt,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    sizeDp = 38,
                )
                Spacer(modifier = Modifier.width(12.dp))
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
                animateWave = torrent.state == DownloadTaskState.DOWNLOADING,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${Formatters.formatBytes(torrent.doneBytes)} / ${if (torrent.totalBytes > 0) Formatters.formatBytes(torrent.totalBytes) else "?"}",
                    style = MonoNumericStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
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
                            Icon(Icons.Outlined.PlayArrow, contentDescription = stringResource(R.string.downloads_resume))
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
            if (torrent.files.size > 1) {
                torrent.files.take(6).forEach { f ->
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = f.relativePath,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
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
                                )
                            }
                        }
                    }
                }
                if (torrent.files.size > 6) {
                    Text(
                        text = stringResource(R.string.torrent_more_files, torrent.files.size - 6),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            torrent.errorMessage?.let { err ->
                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
