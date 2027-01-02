/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.screens

/**
 * Beranda Sovereign Expressive Vaultline: hero Katalog Arsip tanpa border 1dp, header bebas titik ganda, tombol cepat ringkas (Hubungkan/Impor Teldrive), strip status full-bleed, hub Transfer & Unduhan interaktif bergaya Ukuran Katalog (gantiin tab Transfer & Mulai Cepat), continue watching, dan berkas terbaru.
 */

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.AppDestination
import com.example.ui.Formatters
import com.example.ui.MainUiState
import com.example.ui.components.AnimatedMetricText
import com.example.ui.components.ExpressiveGroupedItem
import com.example.ui.components.ExpressiveGroupedList
import com.example.ui.components.ExpressiveSegmentedBar
import com.example.ui.components.DiskThumbnail
import com.example.ui.components.ExpressiveGroupCard
import com.example.ui.components.ExpressiveIconBadge
import com.example.ui.components.StorageSegment
import com.example.ui.components.VaultIcons
import com.example.ui.components.VaultPullToRefreshBox
import com.example.ui.components.VaultlineEmptyState
import com.example.ui.components.VaultlineLoadingIndicator
import com.example.ui.components.VaultlineWavyLinearProgressIndicator
import com.example.ui.components.categoryTint
import com.example.ui.components.expressiveGroupShape
import com.example.ui.components.ExpressiveLoadingState
import com.example.ui.components.ExpressivePanel
import com.example.ui.components.ExpressivePrimaryButton
import com.example.ui.components.ExpressiveTonalButton
import com.example.ui.components.ExpressiveSectionHeader
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.ExpressiveMetricSmall
import com.example.ui.theme.ExpressiveRadii
import com.example.ui.components.fluidCardShape
import com.example.ui.components.fluidControlShape
import com.example.ui.components.fluidGroupedShape
import com.example.ui.components.fluidSheetShape
import com.example.ui.components.fluidTagShape
import com.example.ui.theme.StatusOkColor
import com.example.ui.theme.StatusWarnColor
import com.example.ui.theme.VaultlineMotion
import com.example.ui.theme.pressScale
import com.example.ui.motion.fluidPressFeedback
import com.example.ui.components.isAppleFluid
import com.example.ui.components.FluidInsetHairline
import com.example.ui.theme.LocalAppleFluidColors
import androidx.compose.foundation.border
import com.example.ui.theme.staggeredEntrance
import com.example.ui.theme.statusOkForeground
import vaultline.model.CategoryStorageStat
import vaultline.model.FileCategory
import vaultline.model.FileItem
import vaultline.model.TorrentFilePriority
import java.io.File
import java.util.Locale

@Composable
fun HomeScreen(
    state: MainUiState,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit,
    onNavigate: (AppDestination) -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onOpenCategory: (FileCategory?) -> Unit = { onNavigate(AppDestination.FILES) },
    onPauseTransfer: (String) -> Unit = {},
    onResumeTransfer: (String) -> Unit = {},
    onCancelTransfer: (String) -> Unit = {},
    onRetryTransfer: (String) -> Unit = {},
    onOpenAddDownload: () -> Unit = {},
    onPauseDownload: (String) -> Unit = {},
    onResumeDownload: (String) -> Unit = {},
    onCancelDownload: (String) -> Unit = {},
    onSetTorrentPriority: (String, Int, TorrentFilePriority) -> Unit = { _, _, _ -> },
    onPauseTorrent: (String) -> Unit = {},
    onResumeTorrent: (String) -> Unit = {},
    onCancelTorrent: (String) -> Unit = {},
    thumbsDir: File? = null,
    modifier: Modifier = Modifier,
) {
    val appLocale = LocalConfiguration.current.locales.get(0)
    val homeIsFluid = isAppleFluid()
    val fluidColors = LocalAppleFluidColors.current
    val isSignedIn = state.authState.isSignedIn
    val recentSlice = state.recentFiles.take(12)
    val orderedCategories = remember {
        listOf(
            FileCategory.VIDEO,
            FileCategory.IMAGE,
            FileCategory.AUDIO,
            FileCategory.DOCUMENT,
            FileCategory.ARCHIVE,
            FileCategory.OTHER,
        )
    }
    val breakdown = remember(state.summary.categoryBreakdown) {
        val byCat = state.summary.categoryBreakdown.associateBy { it.category }
        orderedCategories.map { cat -> byCat[cat] ?: CategoryStorageStat(cat, 0L, 0L) }
    }
    val breakdownTotalBytes = remember(breakdown, state.summary.totalBytes) {
        maxOf(state.summary.totalBytes, breakdown.sumOf { it.totalBytes })
    }
    val otherColor = MaterialTheme.colorScheme.outline
    val ladderPrimary = MaterialTheme.colorScheme.primary
    val ladderVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val segments = remember(breakdown, breakdownTotalBytes, otherColor, ladderPrimary, ladderVariant) {
        val denom = breakdownTotalBytes.coerceAtLeast(1L).toFloat()
        breakdown.map { stat ->
            // Tangga monokrom satu aksen: makna dibaca dari baris berlabel di bawahnya,
            // bukan dari warna pelangi per kategori.
            val color = when (stat.category) {
                FileCategory.VIDEO -> ladderPrimary
                FileCategory.IMAGE -> ladderVariant.copy(alpha = 0.8f)
                FileCategory.AUDIO -> ladderVariant.copy(alpha = 0.6f)
                FileCategory.DOCUMENT -> ladderVariant.copy(alpha = 0.45f)
                FileCategory.ARCHIVE -> otherColor.copy(alpha = 0.8f)
                FileCategory.OTHER -> otherColor.copy(alpha = 0.55f)
            }
            StorageSegment((stat.totalBytes.toFloat() / denom).coerceIn(0f, 1f), color)
        }
    }

    var spinTarget by remember { mutableFloatStateOf(0f) }
    val spinAngle by animateFloatAsState(
        targetValue = spinTarget,
        animationSpec = tween(durationMillis = 520),
        label = "refresh_spin",
    )

    VaultPullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            val homeListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
            LazyColumn(
                state = homeListState,
                modifier = Modifier.fillMaxSize().widthIn(max = 1000.dp),
                // APPLE_FLUID: ruang bawah ekstra supaya catatan footer tidak
                // ditelan scrim dock klasik (bug legibilitas 15.54).
                contentPadding = PaddingValues(top = 12.dp, bottom = if (homeIsFluid) 64.dp else 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header: single clean status pill (no redundant dot beside app name)
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.home_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        val accountLabel = if (isSignedIn) {
                            state.authState.displayName?.takeIf { it.isNotBlank() }
                                ?: state.authState.username?.let { "@$it" }
                                ?: stringResource(R.string.auth_status_connected)
                        } else {
                            stringResource(R.string.home_sign_in_chip)
                        }
                        // Satu resolver sadar-gaya: APPLE_FLUID 12.dp, M3E tetap 16.dp.
                        val accountChipShape = fluidControlShape()
                        val accountChipColor = when {
                            homeIsFluid -> fluidColors.secondaryWell
                            isSignedIn -> StatusOkColor.copy(alpha = 0.14f)
                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                        Surface(
                            shape = accountChipShape,
                            color = accountChipColor,
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .widthIn(max = 156.dp)
                                .clip(accountChipShape)
                                .clickable {
                                    onNavigate(if (isSignedIn) AppDestination.ACCOUNTS else AppDestination.AUTH)
                                }
                                .fluidPressFeedback()
                                .testTag("home_account_switcher_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                if (homeIsFluid) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isSignedIn) MaterialTheme.colorScheme.primary
                                                else fluidColors.secondaryLabel,
                                            ),
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (isSignedIn) StatusOkColor else StatusWarnColor),
                                    )
                                }
                                Text(
                                    text = accountLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = when {
                                        homeIsFluid -> fluidColors.onCanvas
                                        isSignedIn -> statusOkForeground()
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        // Satu resolver sadar-gaya: APPLE_FLUID 12.dp, M3E tetap 16.dp.
                        val refreshShape = fluidControlShape()
                        Surface(
                            shape = refreshShape,
                            color = if (homeIsFluid) fluidColors.secondaryWell else MaterialTheme.colorScheme.surfaceContainerLow,
                            shadowElevation = 0.dp,
                            modifier = if (homeIsFluid) Modifier.clip(refreshShape) else Modifier,
                        ) {
                            IconButton(
                                onClick = {
                                    spinTarget += 360f
                                    onRefresh()
                                },
                                modifier = Modifier
                                    // 48.dp tetap: target sentuh Android tidak boleh menyusut.
                                    .size(48.dp)
                                    .fluidPressFeedback()
                                    .testTag("home_refresh_button"),
                            ) {
                                Icon(
                                    imageVector = VaultIcons.Refresh,
                                    contentDescription = stringResource(R.string.action_refresh),
                                    tint = if (homeIsFluid) fluidColors.onCanvas else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = spinAngle },
                                )
                            }
                        }
                    }
                }

                // Hero Catalog Size Card (TeleDrive-inspired full-DB breakdown with tappable categories)
                item {
                    ExpressivePanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .then(
                                if (homeIsFluid) {
                                    // Hairline kartu klasik mengikuti bentuk kartu
                                    // yang sama supaya border tidak menyimpang dari
                                    // radius permukaannya.
                                    Modifier.border(
                                        fluidColors.hairlineWidth,
                                        fluidColors.hairline,
                                        fluidCardShape(),
                                    )
                                } else {
                                    Modifier
                                },
                            )
                            .staggeredEntrance(0),
                        shape = fluidCardShape(),
                        color = if (homeIsFluid) fluidColors.groupedCard else MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.home_storage_size),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    AnimatedMetricText(
                                        text = Formatters.formatBytes(state.summary.totalBytes, appLocale),
                                        style = MaterialTheme.typography.displayMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                val channelInteraction = remember { MutableInteractionSource() }
                                if (homeIsFluid) {
                                    // APPLE_FLUID: satu baris klasik inline di dalam panel
                                    // (bukan pill biru raksasa + label menggantung di bawah).
                                    Column(horizontalAlignment = Alignment.End) {
                                        Row(
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable(
                                                    interactionSource = channelInteraction,
                                                    indication = null,
                                                    onClick = { onNavigate(AppDestination.CHANNELS) },
                                                )
                                                .padding(horizontal = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = stringResource(R.string.home_primary_channel_label),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = fluidColors.secondaryLabel,
                                                    maxLines = 1,
                                                )
                                                Text(
                                                    text = state.summary.activeChannelTitle ?: stringResource(R.string.home_none),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.widthIn(max = 168.dp),
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.Outlined.ChevronRight,
                                                contentDescription = null,
                                                tint = fluidColors.secondaryLabel,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                } else {
                                Column(horizontalAlignment = Alignment.End) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = fluidControlShape(),
                                        shadowElevation = 0.dp,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .widthIn(max = 172.dp)
                                            .pressScale(channelInteraction, pressedScale = 0.96f)
                                            .clip(fluidControlShape())
                                            .clickable(
                                                interactionSource = channelInteraction,
                                                indication = ripple(),
                                                onClick = { onNavigate(AppDestination.CHANNELS) },
                                            )
                                            .fluidPressFeedback()
                                            .testTag("home_channel_pill"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Dns,
                                                contentDescription = stringResource(R.string.home_primary_channel_label),
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = state.summary.activeChannelTitle ?: stringResource(R.string.home_none),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Text(
                                        text = stringResource(R.string.home_primary_channel_label),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 2.dp, end = 6.dp),
                                    )
                                }
                                }
                            }

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = if (homeIsFluid) fluidColors.secondaryWell else MaterialTheme.colorScheme.surfaceContainer,
                                shape = fluidControlShape(),
                                shadowElevation = 0.dp,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    HeroStatTile(
                                        value = Formatters.formatCount(state.summary.totalFiles, appLocale),
                                        label = stringResource(R.string.home_storage_files),
                                        modifier = Modifier.weight(1f),
                                    )
                                    Box(modifier = Modifier.width(if (homeIsFluid) fluidColors.hairlineWidth else 1.dp).height(40.dp).background(if (homeIsFluid) fluidColors.hairline else MaterialTheme.colorScheme.outlineVariant))
                                    HeroStatTile(
                                        value = Formatters.formatCount(state.summary.totalFolders, appLocale),
                                        label = stringResource(R.string.home_storage_folders),
                                        modifier = Modifier.weight(1f),
                                    )
                                    Box(modifier = Modifier.width(if (homeIsFluid) fluidColors.hairlineWidth else 1.dp).height(40.dp).background(if (homeIsFluid) fluidColors.hairline else MaterialTheme.colorScheme.outlineVariant))
                                    HeroStatTile(
                                        value = Formatters.formatCount(state.summary.totalParts, appLocale),
                                        label = stringResource(R.string.home_storage_parts),
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.home_storage_breakdown_title),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (breakdownTotalBytes <= 0L) {
                                        Text(
                                            text = stringResource(R.string.home_storage_empty_breakdown),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                ExpressiveSegmentedBar(
                                    segments = segments,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                )
                                if (homeIsFluid) {
                                    // APPLE_FLUID: baris inset datar dipisah hairline 0.5.dp
                                    // yang mulai setelah ikon (32.dp), bukan kartu tonal terpisah.
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        breakdown.forEachIndexed { idx, stat ->
                                            val pct = if (breakdownTotalBytes > 0L) {
                                                (stat.totalBytes.toDouble() / breakdownTotalBytes.toDouble()) * 100.0
                                            } else {
                                                0.0
                                            }
                                            StorageCategoryTile(
                                                stat = stat,
                                                sharePercent = pct,
                                                onClick = { onOpenCategory(stat.category) },
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                            if (idx < breakdown.lastIndex) {
                                                FluidInsetHairline(leadingInset = 32.dp)
                                            }
                                        }
                                    }
                                } else {
                                    ExpressiveGroupedList(modifier = Modifier.fillMaxWidth()) {
                                        breakdown.forEachIndexed { idx, stat ->
                                            val pct = if (breakdownTotalBytes > 0L) {
                                                (stat.totalBytes.toDouble() / breakdownTotalBytes.toDouble()) * 100.0
                                            } else {
                                                0.0
                                            }
                                            ExpressiveGroupedItem(
                                                index = idx,
                                                count = breakdown.size,
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                StorageCategoryTile(
                                                    stat = stat,
                                                    sharePercent = pct,
                                                    onClick = { onOpenCategory(stat.category) },
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Storage,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp),
                                )
                                val footerText = if (state.summary.encryptedCount > 0L) {
                                    stringResource(R.string.home_encrypted_files_note, state.summary.encryptedCount)
                                } else {
                                    stringResource(R.string.home_encryption_note)
                                }
                                Text(
                                    text = footerText,
                                    style = MaterialTheme.typography.bodySmall,
                                    // APPLE_FLUID: abu sekunder 0.72 (bukan 0.60 redup)
                                    // agar tetap >= 4.5:1 di atas kanvas #000000.
                                    color = if (homeIsFluid) fluidColors.onCanvas.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // Quick Actions: zero duplicate Files button, zero truncated labels
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .staggeredEntrance(1),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ExpressivePrimaryButton(
                            shape = if (isAppleFluid()) fluidControlShape() else RoundedCornerShape(8.dp),
                            text = stringResource(R.string.home_quick_import),
                            onClick = { onNavigate(AppDestination.IMPORTER) },
                            modifier = Modifier.weight(1f).testTag("home_import_button"),
                        )
                        if (!isSignedIn) {
                            ExpressiveTonalButton(
                                shape = if (isAppleFluid()) fluidControlShape() else RoundedCornerShape(8.dp),
                                text = stringResource(R.string.home_quick_connect),
                                onClick = { onNavigate(AppDestination.AUTH) },
                                modifier = Modifier.weight(1f).testTag("home_auth_button"),
                            )
                        } else {
                            ExpressiveTonalButton(
                                shape = if (isAppleFluid()) fluidControlShape() else RoundedCornerShape(8.dp),
                                text = stringResource(R.string.home_quick_channels),
                                onClick = { onNavigate(AppDestination.CHANNELS) },
                                modifier = Modifier.weight(1f).testTag("home_channels_button"),
                            )
                        }
                    }
                }

                // Full-width evenly spaced pulse status chips
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .staggeredEntrance(3),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        HomeStatusTile(
                            icon = Icons.Outlined.SmartToy,
                            label = stringResource(R.string.home_chip_bots),
                            count = state.bots.size,
                            highlight = state.bots.isNotEmpty(),
                            onClick = { onNavigate(AppDestination.BOTS) },
                            modifier = Modifier.weight(1f),
                        )
                        val pending = state.syncStatus?.pendingOutboxCount ?: 0
                        HomeStatusTile(
                            icon = Icons.Outlined.Sync,
                            label = stringResource(R.string.home_chip_sync),
                            count = pending,
                            highlight = pending > 0,
                            onClick = { onNavigate(AppDestination.SYNC) },
                            modifier = Modifier.weight(1f).testTag("home_sync_button"),
                        )
                        HomeStatusTile(
                            icon = Icons.Outlined.DeleteOutline,
                            label = stringResource(R.string.home_chip_trash),
                            count = state.trashItems.size,
                            highlight = false,
                            onClick = { onNavigate(AppDestination.TRASH) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Full embedded Transfers & Downloads hub styled like Ukuran Katalog
                item(key = "home_transfers_hub_item") {
                    HomeTransfersHub(
                        state = state,
                        onPause = onPauseTransfer,
                        onResume = onResumeTransfer,
                        onCancel = onCancelTransfer,
                        onRetry = onRetryTransfer,
                        onOpenAddDownload = onOpenAddDownload,
                        onPauseDownload = onPauseDownload,
                        onResumeDownload = onResumeDownload,
                        onCancelDownload = onCancelDownload,
                        onSetTorrentPriority = onSetTorrentPriority,
                        onPauseTorrent = onPauseTorrent,
                        onResumeTorrent = onResumeTorrent,
                        onCancelTorrent = onCancelTorrent,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }

                if (state.continueWatching.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ExpressiveSectionHeader(
                                title = stringResource(R.string.home_continue_watching),
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(state.continueWatching, key = { it.id }) { item ->
                                    val progress = if (item.viewDurationMs > 0L) {
                                        (item.viewPositionMs.toFloat() / item.viewDurationMs.toFloat()).coerceIn(0f, 1f)
                                    } else {
                                        0f
                                    }
                                    val cardInteraction = remember { MutableInteractionSource() }
                                    Surface(
                                        modifier = Modifier
                                            .width(236.dp)
                                            .pressScale(cardInteraction, pressedScale = 0.97f)
                                            .clip(fluidCardShape())
                                            .clickable(
                                                interactionSource = cardInteraction,
                                                indication = ripple(),
                                                onClick = { onOpenFile(item) },
                                            )
                                            .fluidPressFeedback()
                                            .testTag("continue_watching_card"),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        shape = fluidCardShape(),
                                        shadowElevation = 0.dp,
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                androidx.compose.runtime.key(state.thumbnailVersion) {
                                                    DiskThumbnail(
                                                        fileId = item.id,
                                                        thumbsDir = thumbsDir,
                                                        category = item.category,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        iconSize = 20.dp,
                                                        targetPx = 128,
                                                        modifier = Modifier
                                                            .size(42.dp)
                                                            .clip(fluidControlShape()),
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Text(
                                                    text = item.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                            LinearProgressIndicator(
                                                progress = { progress },
                                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(fluidTagShape()),
                                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            )
                                            Text(
                                                text = "${Formatters.formatDuration(item.viewPositionMs)} / ${Formatters.formatDuration(item.viewDurationMs)}",
                                                style = MonoNumericStyle,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    ExpressiveSectionHeader(
                        title = stringResource(R.string.home_recent),
                        countText = recentSlice.size.toString(),
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }

                if (state.homeInitialLoading && recentSlice.isEmpty()) {
                    item {
                        ExpressiveLoadingState(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                        )
                    }
                } else if (recentSlice.isEmpty()) {
                    item {
                        VaultlineEmptyState(
                            icon = VaultIcons.Files,
                            title = stringResource(R.string.home_empty_title),
                            body = stringResource(R.string.home_empty_body),
                            actionLabel = stringResource(R.string.home_quick_import),
                            actionIcon = Icons.Outlined.CloudUpload,
                            onAction = { onNavigate(AppDestination.IMPORTER) },
                        )
                    }
                } else {
                    item(key = "recent_group") {
                        Column(
                            modifier = Modifier.padding(horizontal = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            recentSlice.forEachIndexed { index, item ->
                                CompactFileRow(
                                    item = item,
                                    thumbsDir = thumbsDir,
                                    thumbnailVersion = state.thumbnailVersion,
                                    shape = expressiveGroupShape(index, recentSlice.size),
                                    onClick = { onOpenFile(item) },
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
private fun HeroStatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StorageCategoryTile(
    stat: CategoryStorageStat,
    sharePercent: Double,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val labelRes = when (stat.category) {
        FileCategory.VIDEO -> R.string.home_category_video
        FileCategory.IMAGE -> R.string.home_category_image
        FileCategory.AUDIO -> R.string.home_category_audio
        FileCategory.DOCUMENT -> R.string.home_category_document
        FileCategory.ARCHIVE -> R.string.home_category_archive
        FileCategory.OTHER -> R.string.home_category_other
    }
    val icon = when (stat.category) {
        FileCategory.VIDEO -> Icons.Outlined.VideoFile
        FileCategory.IMAGE -> Icons.Outlined.Image
        FileCategory.AUDIO -> Icons.Outlined.AudioFile
        FileCategory.DOCUMENT -> Icons.Outlined.Description
        FileCategory.ARCHIVE -> Icons.Outlined.FolderZip
        FileCategory.OTHER -> Icons.Outlined.InsertDriveFile
    }
    val tileLocale = LocalConfiguration.current.locales.get(0)
    val pctLabel = remember(sharePercent, tileLocale) {
        Formatters.formatPercent(sharePercent, tileLocale)
    }
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .heightIn(min = 52.dp)
            .pressScale(interaction, pressedScale = 0.98f)
            .clip(if (isAppleFluid()) RoundedCornerShape(8.dp) else fluidTagShape())
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                onClick = onClick,
            )
            .padding(horizontal = 4.dp, vertical = 8.dp)
            .testTag("home_cat_${stat.category.name.lowercase(Locale.ROOT)}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${Formatters.formatBytes(stat.totalBytes, tileLocale)} · ${stringResource(R.string.home_storage_file_count, stat.fileCount)}",
                style = MonoNumericStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = pctLabel,
            style = ExpressiveMetricSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun HomeStatusTile(
    icon: ImageVector,
    label: String,
    count: Int,
    highlight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .pressScale(interactionSource, pressedScale = 0.97f)
            .clip(fluidControlShape())
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            ),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = fluidControlShape(),
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = count.toString(),
                style = ExpressiveMetricSmall,
                color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun CompactFileRow(
    item: FileItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    thumbsDir: File? = null,
    thumbnailVersion: Int = 0,
    shape: androidx.compose.ui.graphics.Shape = ExpressiveRadii.card,
) {
    val resolvedShape = if (shape === ExpressiveRadii.card) fluidCardShape() else shape
    ExpressiveGroupCard(shape = resolvedShape, onClick = onClick, modifier = modifier) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.runtime.key(thumbnailVersion) {
                DiskThumbnail(
                    fileId = item.id,
                    thumbsDir = thumbsDir,
                    category = item.category,
                    tint = categoryTint(item.isFolder, item.category),
                    isFolder = item.isFolder,
                    iconSize = 21.dp,
                    targetPx = 128,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(fluidControlShape()),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (item.isFolder) {
                        Formatters.formatDateTime(item.modifiedMs)
                    } else {
                        "${Formatters.formatBytes(item.sizeBytes)} · ${Formatters.formatDateTime(item.modifiedMs)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = VaultIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
