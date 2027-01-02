/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.screens

/**
 * Layar Galeri Sovereign Expressive: jumlah media jadi subtitle di bawah judul, tombol kolom grid (2/3/4) dan toggle Grid/List nyatu dalam pill tonal rapi, filter full-bleed (Semua/Foto/Video), ubin dan baris tanpa border 1dp, plus paginasi penuh buat ribuan file.
 */

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.ViewComfy
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material.icons.outlined.ViewModule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.Formatters
import com.example.ui.MainUiState
import com.example.ui.components.DiskThumbnail
import com.example.ui.components.FilterPillItem
import com.example.ui.components.SectionHeader
import com.example.ui.components.VaultIcons
import com.example.ui.components.VaultPullToRefreshBox
import com.example.ui.components.VaultlineEmptyState
import androidx.compose.ui.platform.LocalConfiguration
import com.example.ui.components.VaultSegmentedFilter
import com.example.ui.components.VaultlineLoadingIndicator
import com.example.ui.components.categoryTint
import com.example.ui.components.expressiveGroupShape
import com.example.ui.theme.ExpressiveRadii
import com.example.ui.components.fluidControlShape
import com.example.ui.components.isAppleFluid
import com.example.ui.components.resolveFluidCornerDp
import com.example.ui.theme.AppleFluidRadii
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.pressScale
import vaultline.model.FileCategory
import vaultline.model.FileItem
import java.io.File

@Composable
fun GalleryScreen(
    state: MainUiState,
    onOpenFile: (FileItem) -> Unit,
    onLoadMore: () -> Unit = {},
    onFilterChange: (FileCategory?) -> Unit = {},
    onOpenBackupHub: (() -> Unit)? = null,
    thumbsDir: File? = null,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    // Sebagai pane GALERI di dalam Berkas terpadu, judul besar disembunyikan
    // (subjudul hitungan media + kontrol tetap tampil penuh).
    showHeaderTitle: Boolean = true,
    modifier: Modifier = Modifier,
) {
    var gridColumns by rememberSaveable { mutableIntStateOf(4) }
    var isListMode by rememberSaveable { mutableStateOf(false) }

    val gridStateSaver = remember {
        Saver<LazyGridState, Int>(
            save = { it.firstVisibleItemIndex },
            restore = { LazyGridState(firstVisibleItemIndex = it) },
        )
    }
    val gridState = rememberSaveable(saver = gridStateSaver) { LazyGridState() }
    val listStateSaver = remember {
        Saver<LazyListState, Int>(
            save = { it.firstVisibleItemIndex },
            restore = { LazyListState(firstVisibleItemIndex = it) },
        )
    }
    val listState = rememberSaveable(saver = listStateSaver) { LazyListState() }

    val grouped = remember(state.galleryItems) {
        state.galleryItems.groupBy { Formatters.formatDayHeader(it.modifiedMs) }
    }
    val totalCount = remember(state.galleryItems.size, state.galleryTotalCount) {
        maxOf(state.galleryTotalCount, state.galleryItems.size.toLong())
    }
    val galleryLocale = LocalConfiguration.current.locales.get(0)
    val subtitleText = if (state.galleryHasMore && totalCount > state.galleryItems.size) {
        "${Formatters.formatCount(state.galleryItems.size, galleryLocale)} / ${Formatters.formatCount(totalCount, galleryLocale)}"
    } else {
        stringResource(R.string.gallery_media_count, totalCount.toInt())
    }

    val shouldLoadMoreGrid by remember {
        derivedStateOf {
            val total = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 18
        }
    }
    val shouldLoadMoreList by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 12
        }
    }

    LaunchedEffect(shouldLoadMoreGrid, isListMode, state.galleryHasMore, state.galleryLoadingMore, state.galleryItems.size) {
        if (!isListMode && shouldLoadMoreGrid && state.galleryHasMore && !state.galleryLoadingMore) {
            onLoadMore()
        }
    }
    LaunchedEffect(shouldLoadMoreList, isListMode, state.galleryHasMore, state.galleryLoadingMore, state.galleryItems.size) {
        if (isListMode && shouldLoadMoreList && state.galleryHasMore && !state.galleryLoadingMore) {
            onLoadMore()
        }
    }

    val filterItems = listOf(
        FilterPillItem<FileCategory?>(null, stringResource(R.string.gallery_filter_all), testTag = "gallery_filter_all"),
        FilterPillItem<FileCategory?>(FileCategory.IMAGE, stringResource(R.string.gallery_filter_photo), testTag = "gallery_filter_image"),
        FilterPillItem<FileCategory?>(FileCategory.VIDEO, stringResource(R.string.gallery_filter_video), testTag = "gallery_filter_video"),
    )

    VaultPullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 1000.dp)
                    .padding(top = 12.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        if (showHeaderTitle) {
                            Text(
                                text = stringResource(R.string.nav_gallery),
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    // Compact unified view controls pill
                    Surface(
                        shape = fluidControlShape(),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!isListMode) {
                                IconButton(
                                    onClick = {
                                        gridColumns = when (gridColumns) {
                                            3 -> 4
                                            4 -> 5
                                            else -> 3
                                        }
                                    },
                                    modifier = Modifier.testTag("gallery_grid_size_button"),
                                ) {
                                    Icon(
                                        imageVector = when (gridColumns) {
                                            3 -> Icons.Outlined.ViewAgenda
                                            4 -> Icons.Outlined.ViewModule
                                            else -> Icons.Outlined.ViewComfy
                                        },
                                        contentDescription = stringResource(R.string.gallery_grid_size_cd, gridColumns),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            IconButton(
                                onClick = { isListMode = !isListMode },
                                modifier = Modifier.testTag("gallery_view_mode_button"),
                            ) {
                                Icon(
                                    imageVector = if (isListMode) Icons.Outlined.GridView else Icons.Outlined.ViewList,
                                    contentDescription = stringResource(R.string.gallery_toggle_view_cd),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                // Kapsul filter tersegmentasi menyatu ala TeleDrive (visual 40dp, sentuh 48dp)
                VaultSegmentedFilter(
                    items = filterItems,
                    selected = state.galleryFilter,
                    onSelect = onFilterChange,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                )
            }

            if (state.galleryInitialLoading && grouped.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    VaultlineLoadingIndicator()
                }
            } else if (grouped.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center,
                ) {
                    VaultlineEmptyState(
                        icon = VaultIcons.Gallery,
                        title = stringResource(R.string.gallery_empty_title),
                        body = stringResource(R.string.gallery_empty_body),
                        actionLabel = if (onOpenBackupHub != null) stringResource(R.string.gallery_empty_cta) else null,
                        actionIcon = Icons.Outlined.Backup,
                        onAction = onOpenBackupHub,
                    )
                }
            } else if (isListMode) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth().widthIn(max = 1000.dp),
                    contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    grouped.forEach { (date, items) ->
                        item(key = "hdr_$date") {
                            SectionHeader(
                                title = date,
                                trailing = Formatters.formatCount(items.size, galleryLocale),
                                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                            )
                        }
                        itemsIndexed(items, key = { _, it -> it.id }, contentType = { _, _ -> "media" }) { idx, item ->
                            MediaListRow(
                                item = item,
                                thumbsDir = thumbsDir,
                                thumbnailVersion = state.thumbnailVersion,
                                shape = expressiveGroupShape(idx, items.size),
                                onClick = { onOpenFile(item) },
                            )
                        }
                    }
                    if (state.galleryLoadingMore) {
                        item(key = "gallery_loading_more") {
                            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
                                VaultlineLoadingIndicator(size = 32.dp)
                            }
                        }
                    }
                }
            } else {
                val showCaptions = gridColumns <= 3
                val spacing = 4.dp
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(gridColumns),
                    modifier = Modifier.weight(1f).fillMaxWidth().widthIn(max = 1000.dp),
                    contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 28.dp),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                    verticalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    grouped.forEach { (date, items) ->
                        item(key = "hdr_$date", span = { GridItemSpan(maxLineSpan) }) {
                            SectionHeader(
                                title = date,
                                trailing = Formatters.formatCount(items.size, galleryLocale),
                                modifier = Modifier.padding(top = 12.dp, start = 4.dp, end = 4.dp, bottom = 4.dp),
                            )
                        }
                        items(items, key = { it.id }, contentType = { "media" }) { item ->
                            MediaTile(
                                item = item,
                                thumbsDir = thumbsDir,
                                thumbnailVersion = state.thumbnailVersion,
                                showCaption = showCaptions,
                                compact = gridColumns >= 4,
                                onClick = { onOpenFile(item) },
                            )
                        }
                    }
                    if (state.galleryLoadingMore) {
                        item(key = "gallery_loading_more", span = { GridItemSpan(maxLineSpan) }) {
                            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
                                VaultlineLoadingIndicator(size = 32.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaTile(
    item: FileItem,
    thumbsDir: File?,
    thumbnailVersion: Int,
    showCaption: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
) {
    val tint = categoryTint(false, item.category)
    val isVideo = item.category == FileCategory.VIDEO
    val interactionSource = remember { MutableInteractionSource() }
    // APPLE_FLUID: tile foto memakai radius kartu klasik 14.dp (bukan 28.dp
    // expressive). M3E tetap 28.dp persis seperti sebelumnya. Resolver murni
    // dipakai supaya tidak ada token mentah yang lolos dari audit.
    val corner = if (compact) 10.dp else resolveFluidCornerDp(ExpressiveRadii.lg, AppleFluidRadii.card, isAppleFluid())
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(if (showCaption) 0.92f else 1f)
            .pressScale(interactionSource, pressedScale = 0.96f)
            .clip(RoundedCornerShape(corner))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            ),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(corner),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                androidx.compose.runtime.key(thumbnailVersion) {
                    DiskThumbnail(
                        fileId = item.id,
                        thumbsDir = thumbsDir,
                        category = item.category,
                        tint = tint,
                        iconSize = if (compact) 22.dp else 28.dp,
                        targetPx = if (compact) 200 else 360,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                if (isVideo) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(if (compact) 4.dp else 6.dp)
                            .size(if (compact) 18.dp else 24.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.56f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(if (compact) 12.dp else 15.dp),
                        )
                    }
                    if (!showCaption && item.viewDurationMs > 0L) {
                        Text(
                            text = Formatters.formatDuration(item.viewDurationMs),
                            style = MaterialTheme.typography.labelSmall.copy(color = Color.White),
                            maxLines = 1,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(5.dp)
                                .background(Color.Black.copy(alpha = 0.62f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 5.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            if (showCaption) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = if (isVideo && item.viewDurationMs > 0L) {
                            Formatters.formatDuration(item.viewDurationMs)
                        } else {
                            Formatters.formatBytes(item.sizeBytes)
                        },
                        style = MonoNumericStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaListRow(
    item: FileItem,
    thumbsDir: File?,
    thumbnailVersion: Int,
    shape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit,
) {
    val tint = categoryTint(false, item.category)
    val isVideo = item.category == FileCategory.VIDEO
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = shape,
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp)),
            ) {
                androidx.compose.runtime.key(thumbnailVersion) {
                    DiskThumbnail(
                        fileId = item.id,
                        thumbsDir = thumbsDir,
                        category = item.category,
                        tint = tint,
                        iconSize = 22.dp,
                        targetPx = 160,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                if (isVideo) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(18.dp)
                            .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                            .padding(2.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        append(Formatters.formatBytes(item.sizeBytes))
                        if (isVideo && item.viewDurationMs > 0L) {
                            append(" · ")
                            append(Formatters.formatDuration(item.viewDurationMs))
                        }
                    },
                    style = MonoNumericStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}
