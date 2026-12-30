/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.screens

/**
 * Hub manajemen sistem YouTube Music khusus di tab Alat Vaultline — sengaja terpisah total dari pengaturan pemutar di header tab Musik biar nol tumpang tindih: ngurus akses akun Google, resolusi streaming (Low/Medium/High + Wi-Fi Only), batas & pembersihan cache (artwork/lirik/temp), serta daftar file unduhan musik offline.
 */

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.music.MusicArtwork
import com.example.music.MusicTrack
import com.example.music.MusicUiState
import com.example.music.MusicViewModel
import com.example.music.StreamingQuality
import com.example.ui.Formatters
import com.example.ui.components.ExpressiveGroupCard
import com.example.ui.components.ExpressiveIconBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.VaultIcons
import com.example.ui.components.expressiveGroupShape
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.StatusFailColor
import com.example.ui.theme.StatusOkColor
import com.example.ui.theme.VaultlineExpressiveShapes
import com.example.ui.theme.VaultlineSquircleShape
import com.example.ui.theme.staggeredEntrance
import com.example.ui.theme.statusForegroundFor
import com.example.ui.theme.statusOkForeground
import java.io.File

private data class OfflineEntry(
    val track: MusicTrack,
    val file: File,
    val sizeBytes: Long,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MusicToolsScreen(
    musicState: MusicUiState,
    musicVm: MusicViewModel,
    onOpenMusicTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(Unit) {
        musicVm.refreshCacheStats()
    }

    val lib = musicState.library
    val account = musicState.account
    var confirmClearAllCache by remember { mutableStateOf(false) }
    var confirmDeleteAllOffline by remember { mutableStateOf(false) }

    val offlineEntries = remember(
        lib.offlinePaths,
        lib.likedTracks,
        lib.history,
        lib.syncedHistory,
        lib.playlists,
    ) {
        val known = buildMap<String, MusicTrack> {
            lib.syncedHistory.forEach { putIfAbsent(it.videoId, it) }
            lib.history.forEach { putIfAbsent(it.videoId, it) }
            lib.likedTracks.forEach { putIfAbsent(it.videoId, it) }
            lib.playlists.forEach { pl ->
                pl.tracks.forEach { putIfAbsent(it.videoId, it) }
            }
        }
        lib.offlinePaths.mapNotNull { (videoId, path) ->
            val file = File(path)
            if (!file.exists() || file.length() <= 1024L) return@mapNotNull null
            val track = known[videoId] ?: MusicTrack(
                videoId = videoId,
                title = videoId,
                artist = file.name,
            )
            OfflineEntry(track = track, file = file, sizeBytes = file.length())
        }.sortedByDescending { it.file.lastModified() }
    }

    val totalCacheBytes = musicState.totalCacheBytes

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1000.dp)
                .testTag("music_tools_list"),
            contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // 1. Google Account Access
            item(key = "sec_account") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.staggeredEntrance(0),
                ) {
                    SectionHeader(
                        title = stringResource(R.string.music_tools_sec_account),
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                    ExpressiveGroupCard(
                        shape = expressiveGroupShape(0, 1),
                        modifier = Modifier.testTag("music_tools_account_card"),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                if (!account.avatarUrl.isNullOrBlank()) {
                                    MusicArtwork(
                                        url = account.avatarUrl,
                                        contentDescription = account.displayName,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape),
                                        iconSize = 24.dp,
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(VaultlineSquircleShape)
                                            .background(
                                                if (account.isSignedIn) {
                                                    StatusOkColor.copy(alpha = 0.14f)
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                                },
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AccountCircle,
                                            contentDescription = null,
                                            tint = if (account.isSignedIn) {
                                                statusOkForeground()
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(26.dp),
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (account.isSignedIn) {
                                            account.displayName?.takeIf { it.isNotBlank() }
                                                ?: stringResource(R.string.music_tools_account_connected)
                                        } else {
                                            stringResource(R.string.music_tools_account_guest)
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (account.isSignedIn) {
                                            account.handle?.takeIf { it.isNotBlank() }
                                                ?: stringResource(R.string.music_tools_account_connected_desc)
                                        } else {
                                            stringResource(R.string.music_tools_account_guest_desc)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = {
                                        if (account.isSignedIn) {
                                            musicVm.openAccountSheet()
                                        } else {
                                            musicVm.openLoginSheet()
                                        }
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("music_tools_account_action_btn"),
                                ) {
                                    Text(
                                        stringResource(
                                            if (account.isSignedIn) {
                                                R.string.music_tools_manage_account
                                            } else {
                                                R.string.music_sign_in
                                            },
                                        ),
                                    )
                                }
                                if (account.isSignedIn) {
                                    OutlinedButton(
                                        onClick = { musicVm.syncAccountLibrary(silent = false) },
                                        enabled = !musicState.isSyncingAccount,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("music_tools_sync_btn"),
                                    ) {
                                        if (musicState.isSyncingAccount) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                            )
                                        } else {
                                            Icon(
                                                Icons.Outlined.Sync,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.music_sync_account))
                                    }
                                    OutlinedButton(
                                        onClick = musicVm::signOutYouTubeMusic,
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = statusForegroundFor(StatusFailColor),
                                        ),
                                        border = BorderStroke(
                                            1.dp,
                                            StatusFailColor.copy(alpha = 0.4f),
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("music_tools_signout_btn"),
                                    ) {
                                        Text(stringResource(R.string.music_sign_out))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Audio Resolution & Data
            item(key = "sec_quality") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.staggeredEntrance(1),
                ) {
                    SectionHeader(
                        title = stringResource(R.string.music_tools_sec_quality),
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                    ExpressiveGroupCard(
                        shape = expressiveGroupShape(0, 2),
                        modifier = Modifier.testTag("music_tools_quality_card"),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                ExpressiveIconBadge(
                                    icon = Icons.Outlined.GraphicEq,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.music_tools_quality_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = stringResource(R.string.music_tools_quality_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                val tiers = listOf(
                                    Triple(
                                        StreamingQuality.LOW,
                                        R.string.music_quality_low,
                                        R.string.music_quality_low_desc,
                                    ),
                                    Triple(
                                        StreamingQuality.MEDIUM,
                                        R.string.music_quality_medium,
                                        R.string.music_quality_medium_desc,
                                    ),
                                    Triple(
                                        StreamingQuality.HIGH,
                                        R.string.music_quality_high,
                                        R.string.music_quality_high_desc,
                                    ),
                                )
                                tiers.forEach { (q, labelRes, _) ->
                                    FilterChip(
                                        selected = lib.streamingQuality == q,
                                        onClick = { musicVm.setStreamingQuality(q) },
                                        label = { Text(stringResource(labelRes)) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("music_tools_quality_${q.name.lowercase()}"),
                                    )
                                }
                            }
                            val activeDescRes = when (lib.streamingQuality) {
                                StreamingQuality.LOW -> R.string.music_quality_low_desc
                                StreamingQuality.MEDIUM -> R.string.music_quality_medium_desc
                                StreamingQuality.HIGH -> R.string.music_quality_high_desc
                            }
                            Text(
                                text = stringResource(activeDescRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    ExpressiveGroupCard(
                        shape = expressiveGroupShape(1, 2),
                        onClick = { musicVm.setStreamWifiOnly(!lib.streamWifiOnly) },
                        modifier = Modifier.testTag("music_tools_wifi_only_row"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 60.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ExpressiveIconBadge(
                                icon = Icons.Outlined.Wifi,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.music_tools_wifi_only),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = stringResource(R.string.music_tools_wifi_only_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = lib.streamWifiOnly,
                                onCheckedChange = musicVm::setStreamWifiOnly,
                                modifier = Modifier.testTag("music_tools_wifi_only_switch"),
                            )
                        }
                    }
                }
            }

            // 3. Cache Management
            item(key = "sec_cache") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.staggeredEntrance(2),
                ) {
                    SectionHeader(
                        title = stringResource(R.string.music_tools_sec_cache),
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                    // Artwork cache + limit chips
                    ExpressiveGroupCard(shape = expressiveGroupShape(0, 4)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CacheHeaderRow(
                                icon = Icons.Outlined.Image,
                                title = stringResource(R.string.music_tools_cache_artwork),
                                sizeBytes = musicState.artworkCacheBytes,
                                onClear = musicVm::clearArtworkCache,
                                clearEnabled = musicState.artworkCacheBytes > 0L,
                                clearTag = "music_tools_clear_artwork_btn",
                            )
                            Text(
                                text = stringResource(R.string.music_tools_cache_limit_label, lib.artworkCacheMaxMb),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(20, 40, 80, 160).forEach { mb ->
                                    FilterChip(
                                        selected = lib.artworkCacheMaxMb == mb,
                                        onClick = { musicVm.setArtworkCacheMaxMb(mb) },
                                        label = { Text("$mb MB") },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("music_tools_art_limit_$mb"),
                                    )
                                }
                            }
                        }
                    }

                    // Lyrics cache + limit chips
                    ExpressiveGroupCard(shape = expressiveGroupShape(1, 4)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CacheHeaderRow(
                                icon = Icons.Outlined.Lyrics,
                                title = stringResource(R.string.music_tools_cache_lyrics),
                                sizeBytes = musicState.lyricsCacheBytes,
                                onClear = musicVm::clearLyricsCache,
                                clearEnabled = musicState.lyricsCacheBytes > 0L,
                                clearTag = "music_tools_clear_lyrics_btn",
                            )
                            Text(
                                text = stringResource(R.string.music_tools_cache_limit_label, lib.lyricsCacheMaxMb),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(2, 4, 8, 16).forEach { mb ->
                                    FilterChip(
                                        selected = lib.lyricsCacheMaxMb == mb,
                                        onClick = { musicVm.setLyricsCacheMaxMb(mb) },
                                        label = { Text("$mb MB") },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("music_tools_lyrics_limit_$mb"),
                                    )
                                }
                            }
                        }
                    }

                    // Temp/Orphan cache
                    ExpressiveGroupCard(shape = expressiveGroupShape(2, 4)) {
                        Box(modifier = Modifier.padding(16.dp)) {
                            CacheHeaderRow(
                                icon = Icons.Outlined.CleaningServices,
                                title = stringResource(R.string.music_tools_cache_temp),
                                sizeBytes = musicState.tempCacheBytes,
                                onClear = musicVm::clearTempCache,
                                clearEnabled = musicState.tempCacheBytes > 0L,
                                clearTag = "music_tools_clear_temp_btn",
                            )
                        }
                    }

                    // Clear All Cache
                    ExpressiveGroupCard(shape = expressiveGroupShape(3, 4)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.music_tools_cache_total),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = Formatters.formatBytes(totalCacheBytes),
                                    style = MonoNumericStyle.copy(
                                        fontSize = MaterialTheme.typography.bodySmall.fontSize,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Button(
                                onClick = { confirmClearAllCache = true },
                                enabled = totalCacheBytes > 0L,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("music_tools_clear_all_cache_btn"),
                            ) {
                                Text(stringResource(R.string.music_tools_clear_all_cache))
                            }
                        }
                    }
                }
            }

            // 4. Offline Music Downloads
            item(key = "sec_offline_hdr") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .staggeredEntrance(3),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        SectionHeader(title = stringResource(R.string.music_tools_sec_offline))
                        Text(
                            text = stringResource(
                                R.string.music_offline_size,
                                offlineEntries.size,
                                Formatters.formatBytes(musicState.offlineStorageBytes),
                            ),
                            style = MonoNumericStyle.copy(
                                fontSize = MaterialTheme.typography.bodySmall.fontSize,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                    if (offlineEntries.isNotEmpty()) {
                        TextButton(
                            onClick = { confirmDeleteAllOffline = true },
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = statusForegroundFor(StatusFailColor),
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("music_tools_delete_all_offline_btn"),
                        ) {
                            Text(stringResource(R.string.music_tools_delete_all_offline))
                        }
                    }
                }
            }

            if (offlineEntries.isEmpty()) {
                item(key = "offline_empty") {
                    ExpressiveGroupCard(shape = expressiveGroupShape(0, 1)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ExpressiveIconBadge(
                                icon = Icons.Outlined.DownloadDone,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            )
                            Text(
                                text = stringResource(R.string.music_tools_offline_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = offlineEntries,
                    key = { _, e -> "off_${e.track.videoId}" },
                ) { idx, entry ->
                    ExpressiveGroupCard(
                        shape = expressiveGroupShape(idx, offlineEntries.size),
                        onClick = {
                            musicVm.playTrack(
                                track = entry.track,
                                queueContext = offlineEntries.map { it.track },
                                startRadio = false,
                            )
                        },
                        modifier = Modifier.testTag("music_tools_offline_row_$idx"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp)
                                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MusicArtwork(
                                url = entry.track.thumbnailUrl,
                                contentDescription = entry.track.title,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                                iconSize = 20.dp,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.track.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${entry.track.artist} · ${Formatters.formatBytes(entry.sizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = {
                                    musicVm.playTrack(
                                        track = entry.track,
                                        queueContext = offlineEntries.map { it.track },
                                        startRadio = false,
                                    )
                                },
                                modifier = Modifier.testTag("music_tools_offline_play_$idx"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PlayArrow,
                                    contentDescription = stringResource(R.string.music_tools_play_track),
                                )
                            }
                            IconButton(
                                onClick = { musicVm.downloadTrackOffline(entry.track) },
                                modifier = Modifier.testTag("music_tools_offline_delete_$idx"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(R.string.music_remove_offline),
                                    tint = statusForegroundFor(StatusFailColor),
                                )
                            }
                        }
                    }
                }
            }

            // 5. Shortcut to YouTube Music tab
            item(key = "sec_open_music") {
                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onOpenMusicTab,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("music_tools_open_music_btn"),
                ) {
                    Icon(
                        imageVector = VaultIcons.Music,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.music_tools_open_player))
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Outlined.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.music_tools_player_settings_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        }
    }

    if (confirmClearAllCache) {
        AlertDialog(
            onDismissRequest = { confirmClearAllCache = false },
            shape = RoundedCornerShape(VaultlineExpressiveShapes.dialog),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.music_tools_clear_all_cache)) },
            text = { Text(stringResource(R.string.music_tools_clear_all_cache_confirm)) },
            confirmButton = {
                Button(
                    onClick = {
                        musicVm.clearAllMusicCache()
                        confirmClearAllCache = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.music_tools_clear_btn))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAllCache = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (confirmDeleteAllOffline) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAllOffline = false },
            shape = RoundedCornerShape(VaultlineExpressiveShapes.dialog),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.music_tools_delete_all_offline)) },
            text = { Text(stringResource(R.string.music_tools_delete_all_offline_confirm)) },
            confirmButton = {
                Button(
                    onClick = {
                        musicVm.deleteAllOfflineDownloads()
                        confirmDeleteAllOffline = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.music_tools_delete_btn))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAllOffline = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun CacheHeaderRow(
    icon: ImageVector,
    title: String,
    sizeBytes: Long,
    onClear: () -> Unit,
    clearEnabled: Boolean,
    clearTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExpressiveIconBadge(
            icon = icon,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = Formatters.formatBytes(sizeBytes),
                style = MonoNumericStyle.copy(
                    fontSize = MaterialTheme.typography.bodySmall.fontSize,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(
            onClick = onClear,
            enabled = clearEnabled,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag(clearTag),
        ) {
            Text(stringResource(R.string.music_tools_clear_btn))
        }
    }
}
