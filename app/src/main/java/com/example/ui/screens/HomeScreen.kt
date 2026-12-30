/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.screens

/**
 * Beranda Sovereign Expressive Vaultline: hero Katalog Arsip tanpa border 1dp, header bebas titik ganda, tombol cepat ringkas (Hubungkan/Impor Teldrive/Mode Aman), strip status full-bleed, kartu Mulai Cepat 3 langkah pas masih kosong & belum login, progress transfer bergelombang, continue watching, dan berkas terbaru.
 */

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Key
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.ui.components.CategoryBreakdownBar
import com.example.ui.components.DiskThumbnail
import com.example.ui.components.ExpressiveGroupCard
import com.example.ui.components.ExpressiveIconBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StorageSegment
import com.example.ui.components.VaultIcons
import com.example.ui.components.VaultPullToRefreshBox
import com.example.ui.components.VaultlineEmptyState
import com.example.ui.components.VaultlineWavyLinearProgressIndicator
import com.example.ui.components.categoryTint
import com.example.ui.components.expressiveGroupShape
import com.example.ui.theme.CategoryArchiveColor
import com.example.ui.theme.CategoryAudioColor
import com.example.ui.theme.CategoryDocColor
import com.example.ui.theme.CategoryImageColor
import com.example.ui.theme.CategoryVideoColor
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.StatusOkColor
import com.example.ui.theme.StatusWarnColor
import com.example.ui.theme.VaultlineExpressiveShapes
import com.example.ui.theme.VaultlineMotion
import com.example.ui.theme.pressScale
import com.example.ui.theme.staggeredEntrance
import com.example.ui.theme.statusOkForeground
import vaultline.model.AuthStep
import vaultline.model.CategoryStorageStat
import vaultline.model.FileCategory
import vaultline.model.FileItem
import vaultline.model.JobState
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
    thumbsDir: File? = null,
    modifier: Modifier = Modifier,
) {
    val isSignedIn = state.authState.step == AuthStep.AUTHENTICATED
    val recentSlice = state.recentFiles.take(12)
    val isFreshStart = !isSignedIn && state.summary.totalBytes == 0L && recentSlice.isEmpty()

    val activeTransfer = state.transferJobs.firstOrNull {
        it.state == JobState.RUNNING || it.state == JobState.QUEUED || it.state == JobState.PAUSED
    }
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
    val segments = remember(breakdown, breakdownTotalBytes, otherColor) {
        val denom = breakdownTotalBytes.coerceAtLeast(1L).toFloat()
        breakdown.map { stat ->
            val color = when (stat.category) {
                FileCategory.VIDEO -> CategoryVideoColor
                FileCategory.IMAGE -> CategoryImageColor
                FileCategory.AUDIO -> CategoryAudioColor
                FileCategory.DOCUMENT -> CategoryDocColor
                FileCategory.ARCHIVE -> CategoryArchiveColor
                FileCategory.OTHER -> otherColor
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
            LazyColumn(
                modifier = Modifier.fillMaxSize().widthIn(max = 760.dp),
                contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Header: single clean status pill (no redundant dot beside app name)
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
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
                        Surface(
                            shape = CircleShape,
                            color = if (isSignedIn) {
                                StatusOkColor.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .widthIn(max = 156.dp)
                                .clip(CircleShape)
                                .clickable {
                                    onNavigate(if (isSignedIn) AppDestination.ACCOUNTS else AppDestination.AUTH)
                                }
                                .testTag("home_account_switcher_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (isSignedIn) StatusOkColor else StatusWarnColor),
                                )
                                Text(
                                    text = accountLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSignedIn) statusOkForeground() else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            IconButton(
                                onClick = {
                                    spinTarget += 360f
                                    onRefresh()
                                },
                                modifier = Modifier.testTag("home_refresh_button"),
                            ) {
                                Icon(
                                    imageVector = VaultIcons.Refresh,
                                    contentDescription = stringResource(R.string.action_refresh),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = spinAngle },
                                )
                            }
                        }
                    }
                }

                // Hero Catalog Size Card (TeleDrive-inspired full-DB breakdown with tappable categories)
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .staggeredEntrance(0),
                        shape = RoundedCornerShape(VaultlineExpressiveShapes.cardHero),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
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
                                        text = Formatters.formatBytes(state.summary.totalBytes),
                                        style = MaterialTheme.typography.displayMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                val channelInteraction = remember { MutableInteractionSource() }
                                Column(horizontalAlignment = Alignment.End) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .widthIn(max = 172.dp)
                                            .pressScale(channelInteraction, pressedScale = 0.96f)
                                            .clip(CircleShape)
                                            .clickable(
                                                interactionSource = channelInteraction,
                                                indication = ripple(),
                                                onClick = { onNavigate(AppDestination.CHANNELS) },
                                            )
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
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = state.summary.activeChannelTitle ?: stringResource(R.string.home_none),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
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

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HeroStatTile(
                                    value = state.summary.totalFiles.toString(),
                                    label = stringResource(R.string.home_storage_files),
                                    modifier = Modifier.weight(1f),
                                )
                                HeroStatTile(
                                    value = state.summary.totalFolders.toString(),
                                    label = stringResource(R.string.home_storage_folders),
                                    modifier = Modifier.weight(1f),
                                )
                                HeroStatTile(
                                    value = state.summary.totalParts.toString(),
                                    label = stringResource(R.string.home_storage_parts),
                                    modifier = Modifier.weight(1f),
                                )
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
                                CategoryBreakdownBar(
                                    segments = segments,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                )
                                val rows = remember(breakdown) { breakdown.chunked(2) }
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    rows.forEach { pair ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            pair.forEach { stat ->
                                                val accent = when (stat.category) {
                                                    FileCategory.VIDEO -> CategoryVideoColor
                                                    FileCategory.IMAGE -> CategoryImageColor
                                                    FileCategory.AUDIO -> CategoryAudioColor
                                                    FileCategory.DOCUMENT -> CategoryDocColor
                                                    FileCategory.ARCHIVE -> CategoryArchiveColor
                                                    FileCategory.OTHER -> otherColor
                                                }
                                                val pct = if (breakdownTotalBytes > 0L) {
                                                    (stat.totalBytes.toDouble() / breakdownTotalBytes.toDouble()) * 100.0
                                                } else {
                                                    0.0
                                                }
                                                StorageCategoryTile(
                                                    stat = stat,
                                                    accentColor = accent,
                                                    sharePercent = pct,
                                                    onClick = { onOpenCategory(stat.category) },
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                            if (pair.size == 1) {
                                                Spacer(modifier = Modifier.weight(1f))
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
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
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
                            .padding(horizontal = 16.dp)
                            .staggeredEntrance(1),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ExpressiveActionPill(
                            icon = Icons.Outlined.CloudUpload,
                            label = stringResource(R.string.home_quick_import),
                            isPrimary = true,
                            onClick = { onNavigate(AppDestination.IMPORTER) },
                            modifier = Modifier.weight(1.2f).testTag("home_import_button"),
                        )
                        if (!isSignedIn) {
                            ExpressiveActionPill(
                                icon = Icons.Outlined.Key,
                                label = stringResource(R.string.home_quick_connect),
                                isPrimary = false,
                                onClick = { onNavigate(AppDestination.AUTH) },
                                modifier = Modifier.weight(1f).testTag("home_auth_button"),
                            )
                        } else {
                            ExpressiveActionPill(
                                icon = Icons.Outlined.Dns,
                                label = stringResource(R.string.tool_channels),
                                isPrimary = false,
                                onClick = { onNavigate(AppDestination.CHANNELS) },
                                modifier = Modifier.weight(1f).testTag("home_channels_button"),
                            )
                        }
                    }
                }

                // Full-bleed edge-to-edge pulse status chips (no redundant dots beside icons)
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().staggeredEntrance(3),
                    ) {
                        item {
                            PulseChip(
                                icon = Icons.Outlined.SmartToy,
                                label = stringResource(R.string.home_chip_bots),
                                count = state.bots.size,
                                highlight = state.bots.isNotEmpty(),
                                onClick = { onNavigate(AppDestination.BOTS) },
                            )
                        }
                        item {
                            val pending = state.syncStatus?.pendingOutboxCount ?: 0
                            PulseChip(
                                icon = Icons.Outlined.Sync,
                                label = stringResource(R.string.home_chip_sync),
                                count = pending,
                                highlight = pending > 0,
                                onClick = { onNavigate(AppDestination.SYNC) },
                                modifier = Modifier.testTag("home_sync_button"),
                            )
                        }
                        item {
                            PulseChip(
                                icon = Icons.Outlined.DeleteOutline,
                                label = stringResource(R.string.home_chip_trash),
                                count = state.trashItems.size,
                                highlight = false,
                                onClick = { onNavigate(AppDestination.TRASH) },
                            )
                        }
                    }
                }

                // Active transfer card with expressive wavy progress bar
                if (activeTransfer != null) {
                    item {
                        AnimatedVisibility(
                            visible = true,
                            enter = expandVertically(VaultlineMotion.spatialSpring()) + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            val progress = if (activeTransfer.sizeBytes > 0L) {
                                (activeTransfer.doneBytes.toFloat() / activeTransfer.sizeBytes.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            ExpressiveGroupCard(
                                shape = RoundedCornerShape(VaultlineExpressiveShapes.cardStandard),
                                onClick = { onNavigate(AppDestination.TRANSFERS) },
                                modifier = Modifier.padding(horizontal = 16.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        ExpressiveIconBadge(
                                            icon = VaultIcons.Transfers,
                                            tint = MaterialTheme.colorScheme.primary,
                                            sizeDp = 36,
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = activeTransfer.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "${Formatters.formatBytes(activeTransfer.doneBytes)} / ${Formatters.formatBytes(activeTransfer.sizeBytes)}",
                                            style = MonoNumericStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    VaultlineWavyLinearProgressIndicator(
                                        progress = progress,
                                        animateWave = activeTransfer.state == JobState.RUNNING,
                                    )
                                }
                            }
                        }
                    }
                }

                // Adaptive Home: 3-step onboarding checklist when signed out & 0 B
                if (isFreshStart) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(VaultlineExpressiveShapes.cardHero),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.home_onboard_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                OnboardingStepRow(
                                    stepNumber = "1",
                                    text = stringResource(R.string.home_onboard_step1),
                                    onClick = { onNavigate(AppDestination.AUTH) },
                                )
                                OnboardingStepRow(
                                    stepNumber = "2",
                                    text = stringResource(R.string.home_onboard_step2),
                                    onClick = { onNavigate(AppDestination.IMPORTER) },
                                )
                                OnboardingStepRow(
                                    stepNumber = "3",
                                    text = stringResource(R.string.home_onboard_step3),
                                    onClick = { onNavigate(AppDestination.SETTINGS) },
                                )
                            }
                        }
                    }
                }

                if (state.continueWatching.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionHeader(
                                title = stringResource(R.string.home_continue_watching),
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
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
                                            .clip(RoundedCornerShape(20.dp))
                                            .clickable(
                                                interactionSource = cardInteraction,
                                                indication = ripple(),
                                                onClick = { onOpenFile(item) },
                                            )
                                            .testTag("continue_watching_card"),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        shape = RoundedCornerShape(20.dp),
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
                                                        tint = CategoryVideoColor,
                                                        iconSize = 20.dp,
                                                        targetPx = 128,
                                                        modifier = Modifier
                                                            .size(42.dp)
                                                            .clip(RoundedCornerShape(12.dp)),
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
                                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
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

                if (!isFreshStart) {
                    item {
                        SectionHeader(
                            title = stringResource(R.string.home_recent),
                            trailing = recentSlice.size.toString(),
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }

                    if (recentSlice.isEmpty()) {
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
                                modifier = Modifier.padding(horizontal = 16.dp),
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
}

@Composable
private fun OnboardingStepRow(
    stepNumber: String,
    text: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            )
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stepNumber,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = VaultIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun HeroStatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainer,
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
}

@Composable
private fun StorageCategoryTile(
    stat: CategoryStorageStat,
    accentColor: Color,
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
    val pctLabel = remember(sharePercent) {
        when {
            sharePercent <= 0.0 -> "0%"
            sharePercent < 0.1 -> "<0.1%"
            else -> String.format(Locale.US, "%.1f%%", sharePercent)
        }
    }
    val interaction = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .heightIn(min = 60.dp)
            .pressScale(interaction, pressedScale = 0.97f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                onClick = onClick,
            )
            .testTag("home_cat_${stat.category.name.lowercase(Locale.ROOT)}"),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentColor),
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(labelRes),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = pctLabel,
                    style = MonoNumericStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = Formatters.formatBytes(stat.totalBytes),
                    style = MonoNumericStyle.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = stringResource(R.string.home_storage_file_count, stat.fileCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ExpressiveActionPill(
    icon: ImageVector,
    label: String,
    isPrimary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val bg = if (isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
    val fg = if (isPrimary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Surface(
        modifier = modifier
            .heightIn(min = 50.dp)
            .pressScale(interactionSource, pressedScale = 0.965f)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            ),
        color = bg,
        shape = CircleShape,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PulseChip(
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
            .pressScale(interactionSource, pressedScale = 0.95f)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            ),
        color = if (highlight) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f) else MaterialTheme.colorScheme.surfaceContainerLow,
        shape = CircleShape,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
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
                color = if (highlight) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = count.toString(),
                style = MonoNumericStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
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
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(18.dp),
) {
    ExpressiveGroupCard(shape = shape, onClick = onClick, modifier = modifier) {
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
                        .clip(RoundedCornerShape(percent = 30)),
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
