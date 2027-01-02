/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.screens

/**
 * Browser berkas Vaultline bergaya Sovereign Expressive: filter full-bleed (Semua selalu di depan), list & grid tanpa border 1dp, VaultlineFabMenu buat Upload/Folder/Catatan, VaultlineHorizontalFloatingToolbar buat aksi multi-select, SaveableStateHolder biar posisi scroll tiap folder aman, dan bottom sheet detail rapi 28dp.
 */

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Preview
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.FilesQuickMode
import com.example.ui.Formatters
import com.example.ui.MainUiState
import com.example.ui.components.DiskThumbnail
import com.example.ui.components.ExpressiveIconBadge
import com.example.ui.components.FabMenuAction
import com.example.ui.components.FilterPillItem
import com.example.ui.components.VaultIcons
import com.example.ui.components.VaultPullToRefreshBox
import com.example.ui.components.VaultlineEmptyState
import com.example.ui.components.VaultlineLoadingIndicator
import com.example.ui.components.VaultlineFabMenu
import com.example.ui.components.VaultlineFilterChipRow
import com.example.ui.components.VaultlineHorizontalFloatingToolbar
import com.example.ui.components.categoryTint
import com.example.ui.components.expressiveGroupShape
import com.example.ui.components.ExpressiveTextField
import com.example.ui.components.ExpressiveAZRail
import com.example.ui.components.ExpressiveIconButton
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.components.vaultCardShape
import com.example.ui.components.vaultControlShape
import com.example.ui.components.vaultSheetShape
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.components.vaultSheetTopRadius
import com.example.ui.components.vaultDialogRadius
import com.example.ui.theme.VaultlineMotion
import vaultline.model.FileCategory
import vaultline.model.FileItem
import vaultline.model.SortDirection
import vaultline.model.SortField
import vaultline.model.SortSpec
import java.io.File

import kotlinx.coroutines.launch

private enum class FileFilterChipKey {
    ALL, VIDEO, AUDIO, IMAGE, DOCUMENT, ARCHIVE, BOOKMARKS, OFFLINE
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun FilesScreen(
    state: MainUiState,
    onSearchChanged: (String) -> Unit,
    onQuickModeChanged: (FilesQuickMode) -> Unit,
    onFilterChanged: (FileCategory?) -> Unit,
    onSortChanged: (SortSpec) -> Unit,
    onToggleView: () -> Unit,
    onOpenFolder: (FileItem) -> Unit,
    onJumpCrumb: (Int) -> Unit,
    onToggleSelect: (String) -> Unit,
    onClearSelection: () -> Unit,
    onShowDetail: (String) -> Unit,
    onDismissDetail: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onNewNote: () -> Unit,
    onOpenNote: (FileItem) -> Unit,
    onPickUpload: () -> Unit,
    onDownload: (FileItem) -> Unit,
    onRename: (String, String) -> Unit,
    onMoveItems: (List<String>, String?) -> Unit,
    onCopyItems: (List<String>, String?) -> Unit,
    onTrashSelected: () -> Unit,
    onTrashItem: (String) -> Unit,
    onToggleBookmark: (FileItem) -> Unit,
    onTogglePin: (FileItem) -> Unit,
    onStreamExternal: (FileItem) -> Unit,
    onOpenInApp: (FileItem) -> Unit = onStreamExternal,
    onLoadPreview: (FileItem) -> Unit = {},
    thumbsDir: File? = null,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    // Sebagai pane di dalam Berkas terpadu, judul besar disembunyikan:
    // segmented switcher sudah menunjukkan konteksnya (nol double top-bar).
    showHeaderTitle: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val folderScrollKey = "${state.breadcrumbs.lastOrNull()?.id.orEmpty()}_${state.filesQuickMode.name}_${state.isGridView}"
    val fileListState = rememberSaveable(folderScrollKey, saver = LazyListState.Saver) { LazyListState() }
    val fileGridState = rememberSaveable(folderScrollKey, saver = LazyGridState.Saver) { LazyGridState() }
    val coroutineScope = rememberCoroutineScope()
    var showSortMenu by remember { mutableStateOf(false) }
    var searchExpanded by rememberSaveable { mutableStateOf(state.searchQuery.isNotBlank()) }
    var showFabMenu by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showTrashConfirm by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<FileItem?>(null) }
    var moveIds by remember { mutableStateOf<List<String>?>(null) }
    var copyIds by remember { mutableStateOf<List<String>?>(null) }
    val folderStateHolder = rememberSaveableStateHolder()

    val activeChip = when {
        state.filesQuickMode == FilesQuickMode.BOOKMARKS -> FileFilterChipKey.BOOKMARKS
        state.filesQuickMode == FilesQuickMode.OFFLINE -> FileFilterChipKey.OFFLINE
        state.categoryFilter == FileCategory.VIDEO -> FileFilterChipKey.VIDEO
        state.categoryFilter == FileCategory.AUDIO -> FileFilterChipKey.AUDIO
        state.categoryFilter == FileCategory.IMAGE -> FileFilterChipKey.IMAGE
        state.categoryFilter == FileCategory.DOCUMENT -> FileFilterChipKey.DOCUMENT
        state.categoryFilter == FileCategory.ARCHIVE -> FileFilterChipKey.ARCHIVE
        else -> FileFilterChipKey.ALL
    }

    val filterItems = listOf(
        FilterPillItem(FileFilterChipKey.ALL, stringResource(R.string.files_filter_all)),
        FilterPillItem(FileFilterChipKey.VIDEO, stringResource(R.string.files_filter_video)),
        FilterPillItem(FileFilterChipKey.AUDIO, stringResource(R.string.files_filter_audio)),
        FilterPillItem(FileFilterChipKey.IMAGE, stringResource(R.string.files_filter_image)),
        FilterPillItem(FileFilterChipKey.DOCUMENT, stringResource(R.string.files_filter_document)),
        FilterPillItem(FileFilterChipKey.ARCHIVE, stringResource(R.string.files_filter_archive)),
        FilterPillItem(FileFilterChipKey.BOOKMARKS, stringResource(R.string.files_filter_bookmarks)),
        FilterPillItem(FileFilterChipKey.OFFLINE, stringResource(R.string.files_filter_offline)),
    )

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 1000.dp)) {
            // Top bar ramping ala TeleDrive File: judul + Search / Folder baru / Sort / View (sentuh >=48dp).
            // Search meluas inline saat diketuk, bukan kotak tinggi permanen.
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 16.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                if (showHeaderTitle) {
                    Text(
                        text = stringResource(R.string.nav_files),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                } else if (state.breadcrumbs.size > 1 || state.filesQuickMode == FilesQuickMode.FOLDER) {
                    val crumbState = rememberLazyListState()
                    val showCrumbFade by remember { derivedStateOf { crumbState.canScrollForward } }
                    val bgColor = MaterialTheme.colorScheme.background
                    Box(modifier = Modifier.weight(1f)) {
                        LazyRow(
                            state = crumbState,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            itemsIndexed(
                                items = state.breadcrumbs,
                                key = { i, c -> "${i}_${c.id ?: "root"}" },
                            ) { index, crumb ->
                                val label = if (crumb.id == null) stringResource(R.string.files_root) else crumb.label
                                val isLast = index == state.breadcrumbs.lastIndex
                                TextButton(
                                    onClick = { onJumpCrumb(index) },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isLast) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (!isLast) {
                                    Text("/", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                                }
                            }
                        }
                        if (showCrumbFade) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .width(24.dp)
                                    .height(36.dp)
                                    .background(Brush.horizontalGradient(listOf(Color.Transparent, bgColor))),
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                IconButton(
                    onClick = { searchExpanded = !searchExpanded },
                    modifier = Modifier.testTag("files_search_toggle_button"),
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.cd_search), tint = if (searchExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(
                    onClick = { showNewFolderDialog = true },
                    modifier = Modifier.testTag("files_new_folder_button"),
                ) {
                    Icon(Icons.Outlined.CreateNewFolder, contentDescription = stringResource(R.string.action_new_folder), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box {
                    ExpressiveIconButton(
                        icon = Icons.AutoMirrored.Outlined.Sort,
                        contentDescription = stringResource(R.string.files_sort_name),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = { showSortMenu = true },
                        modifier = Modifier.testTag("files_sort_button"),
                    )
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false },
                        shape = vaultSheetShape(),
                    ) {
                        listOf(
                            SortField.NAME to R.string.files_sort_name,
                            SortField.SIZE to R.string.files_sort_size,
                            SortField.MODIFIED to R.string.files_sort_modified,
                            SortField.TYPE to R.string.files_sort_type,
                        ).forEach { (field, resId) ->
                            DropdownMenuItem(
                                text = { Text(stringResource(resId)) },
                                onClick = {
                                    val dir = if (state.sortSpec.field == field && state.sortSpec.direction == SortDirection.ASC) {
                                        SortDirection.DESC
                                    } else {
                                        SortDirection.ASC
                                    }
                                    onSortChanged(SortSpec(field, dir))
                                    showSortMenu = false
                                },
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onToggleView,
                    modifier = Modifier.testTag("files_toggle_view_button"),
                ) {
                    Icon(
                        imageVector = if (state.isGridView) Icons.AutoMirrored.Outlined.ViewList else Icons.Outlined.GridView,
                        contentDescription = stringResource(R.string.cd_toggle_view),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            AnimatedVisibility(
                visible = searchExpanded,
                enter = fadeIn(tween(160)) + slideInVertically(VaultlineMotion.fastSpatialSpring()) { -it / 2 },
                exit = fadeOut(tween(120)) + slideOutVertically(tween(120)) { -it / 2 },
            ) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchChanged,
                    placeholder = { Text(stringResource(R.string.files_search_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    shape = vaultControlShape(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                        unfocusedBorderColor = Color.Transparent,
                    ),
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.cd_search), tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChanged("") }) {
                                Icon(Icons.Outlined.Clear, contentDescription = stringResource(R.string.action_close), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("files_search_input"),
                )
            }

            // Separate breadcrumb row only when standalone header title occupies the top bar
            if (showHeaderTitle && (state.breadcrumbs.size > 1 || state.filesQuickMode == FilesQuickMode.FOLDER)) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    itemsIndexed(
                        items = state.breadcrumbs,
                        key = { i, c -> "${i}_${c.id ?: "root"}" },
                    ) { index, crumb ->
                        val label = if (crumb.id == null) stringResource(R.string.files_root) else crumb.label
                        val isLast = index == state.breadcrumbs.lastIndex
                        TextButton(onClick = { onJumpCrumb(index) }) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isLast) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (!isLast) {
                            Text("/", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                        }
                    }
                }
            }

            // Full-bleed filter chip row with "Semua" always first
            VaultlineFilterChipRow(
                items = filterItems,
                selected = activeChip,
                onSelect = { key ->
                    when (key) {
                        FileFilterChipKey.BOOKMARKS -> onQuickModeChanged(
                            if (state.filesQuickMode == FilesQuickMode.BOOKMARKS) FilesQuickMode.FOLDER else FilesQuickMode.BOOKMARKS,
                        )
                        FileFilterChipKey.OFFLINE -> onQuickModeChanged(
                            if (state.filesQuickMode == FilesQuickMode.OFFLINE) FilesQuickMode.FOLDER else FilesQuickMode.OFFLINE,
                        )
                        FileFilterChipKey.ALL -> {
                            onQuickModeChanged(FilesQuickMode.FOLDER)
                            onFilterChanged(null)
                        }
                        FileFilterChipKey.VIDEO -> {
                            onQuickModeChanged(FilesQuickMode.FOLDER)
                            onFilterChanged(FileCategory.VIDEO)
                        }
                        FileFilterChipKey.AUDIO -> {
                            onQuickModeChanged(FilesQuickMode.FOLDER)
                            onFilterChanged(FileCategory.AUDIO)
                        }
                        FileFilterChipKey.IMAGE -> {
                            onQuickModeChanged(FilesQuickMode.FOLDER)
                            onFilterChanged(FileCategory.IMAGE)
                        }
                        FileFilterChipKey.DOCUMENT -> {
                            onQuickModeChanged(FilesQuickMode.FOLDER)
                            onFilterChanged(FileCategory.DOCUMENT)
                        }
                        FileFilterChipKey.ARCHIVE -> {
                            onQuickModeChanged(FilesQuickMode.FOLDER)
                            onFilterChanged(FileCategory.ARCHIVE)
                        }
                    }
                },
                modifier = Modifier.padding(top = 0.dp, bottom = 2.dp),
            )

            val folderViewKey = Triple(
                state.breadcrumbs.lastOrNull()?.id.orEmpty(),
                state.filesQuickMode,
                state.isGridView,
            )
            VaultPullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                AnimatedContent(
                    targetState = folderViewKey,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
                    label = "files_folder_view_switch",
                    modifier = Modifier.fillMaxSize(),
                ) { (keyFolder, keyMode, gridMode) ->
                    folderStateHolder.SaveableStateProvider(key = "${keyFolder}_${keyMode.name}_$gridMode") {
                        if (state.filesInitialLoading && state.files.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                VaultlineLoadingIndicator()
                            }
                        } else if (state.files.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                contentAlignment = Alignment.Center,
                            ) {
                                VaultlineEmptyState(
                                    icon = VaultIcons.Files,
                                    title = stringResource(R.string.files_empty_title),
                                    body = stringResource(R.string.files_empty_body),
                                    actionLabel = stringResource(R.string.files_empty_cta),
                                    actionIcon = Icons.Outlined.UploadFile,
                                    onAction = onPickUpload,
                                )
                            }
                        } else if (gridMode) {
                            LazyVerticalGrid(
                                state = fileGridState,
                                columns = GridCells.Adaptive(minSize = 156.dp),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                items(state.files, key = { it.id }, contentType = { "file" }) { item ->
                                    val selected = item.id in state.selectedIds
                                    Surface(
                                        modifier = Modifier
                                            .animateItem()
                                            .fillMaxWidth()
                                            .clip(vaultCardShape())
                                            .combinedClickable(
                                                onClick = {
                                                    if (state.selectedIds.isNotEmpty()) onToggleSelect(item.id)
                                                    else if (item.isFolder) onOpenFolder(item)
                                                    else onOpenInApp(item)
                                                },
                                                onLongClick = { onToggleSelect(item.id) },
                                            ),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        shape = vaultCardShape(),
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            if (selected) {
                                                ExpressiveIconBadge(
                                                    icon = Icons.Outlined.CheckCircle,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    sizeDp = 42,
                                                )
                                            } else {
                                                androidx.compose.runtime.key(state.thumbnailVersion) {
                                                    DiskThumbnail(
                                                        fileId = item.id,
                                                        thumbsDir = thumbsDir,
                                                        category = item.category,
                                                        tint = categoryTint(item.isFolder, item.category),
                                                        isFolder = item.isFolder,
                                                        iconSize = 22.dp,
                                                        targetPx = 192,
                                                        modifier = Modifier
                                                            .size(44.dp)
                                                            .clip(vaultControlShape()),
                                                    )
                                                }
                                            }
                                            Text(
                                                text = item.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = if (item.isFolder) stringResource(R.string.cd_folder) else Formatters.formatBytes(item.sizeBytes),
                                                style = MonoNumericStyle,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                state = fileListState,
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                itemsIndexed(state.files, key = { _, it -> it.id }) { idx, item ->
                                    val selected = item.id in state.selectedIds
                                    val shape = expressiveGroupShape(idx, state.files.size)
                                    Surface(
                                        modifier = Modifier
                                            .animateItem()
                                            .fillMaxWidth()
                                            .clip(shape)
                                            .combinedClickable(
                                                onClick = {
                                                    if (state.selectedIds.isNotEmpty()) onToggleSelect(item.id)
                                                    else if (item.isFolder) onOpenFolder(item)
                                                    else onOpenInApp(item)
                                                },
                                                onLongClick = { onToggleSelect(item.id) },
                                            ),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        shape = shape,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            if (selected) {
                                                ExpressiveIconBadge(
                                                    icon = Icons.Outlined.CheckCircle,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    sizeDp = 44,
                                                )
                                            } else {
                                                androidx.compose.runtime.key(state.thumbnailVersion) {
                                                    DiskThumbnail(
                                                        fileId = item.id,
                                                        thumbsDir = thumbsDir,
                                                        category = item.category,
                                                        tint = categoryTint(item.isFolder, item.category),
                                                        isFolder = item.isFolder,
                                                        iconSize = 22.dp,
                                                        targetPx = 128,
                                                        modifier = Modifier
                                                            .size(44.dp)
                                                            .clip(vaultControlShape()),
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
                                                    text = if (item.isFolder) {
                                                        Formatters.formatDateTime(item.modifiedMs)
                                                    } else {
                                                        "${Formatters.formatBytes(item.sizeBytes)} · ${item.mimeType}"
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            IconButton(onClick = { onShowDetail(item.id) }) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Info,
                                                    contentDescription = stringResource(R.string.action_info),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                                    modifier = Modifier.size(18.dp),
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

        // A-Z rail expressive: hanya untuk daftar nama terurut naik yang panjang.
        val showAZRail = !state.isGridView &&
            state.sortSpec.field == SortField.NAME &&
            state.sortSpec.direction == SortDirection.ASC &&
            state.files.size > 24
        if (showAZRail) {
            val azLetters = remember(state.files) {
                state.files.mapNotNull { item ->
                    item.name.firstOrNull()?.uppercaseChar()?.takeIf { it.isLetterOrDigit() }?.toString()
                }.distinct().sorted()
            }
            val azSelected = state.files
                .getOrNull(fileListState.firstVisibleItemIndex)
                ?.name
                ?.firstOrNull()
                ?.uppercaseChar()
                ?.toString()
            ExpressiveAZRail(
                letters = azLetters,
                selectedLetter = azSelected,
                onSelect = { letter ->
                    val target = state.files.indexOfFirst { item ->
                        item.name.firstOrNull()?.uppercaseChar()?.toString() == letter
                    }
                    if (target >= 0) {
                        coroutineScope.launch { fileListState.animateScrollToItem(target) }
                    }
                },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 4.dp, top = 72.dp),
            )
        }

        // Contextual floating horizontal toolbar for multi-select
        AnimatedVisibility(
            visible = state.selectedIds.isNotEmpty(),
            enter = fadeIn(tween(180)) + slideInVertically(VaultlineMotion.fastSpatialSpring()) { it },
            exit = fadeOut(tween(140)) + slideOutVertically(tween(140)) { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp, start = 16.dp, end = 16.dp),
        ) {
            VaultlineHorizontalFloatingToolbar(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                IconButton(onClick = onClearSelection) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close))
                }
                Text(
                    text = stringResource(R.string.files_selected_count, state.selectedIds.size),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
                IconButton(onClick = { moveIds = state.selectedIds.toList() }) {
                    Icon(Icons.AutoMirrored.Outlined.DriveFileMove, contentDescription = stringResource(R.string.action_move))
                }
                IconButton(onClick = { copyIds = state.selectedIds.toList() }) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = stringResource(R.string.action_copy))
                }
                IconButton(
                    onClick = { showTrashConfirm = true },
                    modifier = Modifier.testTag("files_trash_selected_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.action_trash),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        // M3 Expressive expandable FAB Menu (hidden during multi-select)
        if (state.selectedIds.isEmpty()) {
            VaultlineFabMenu(
                expanded = showFabMenu,
                onExpandedChange = { showFabMenu = it },
                toggleContentDescription = stringResource(R.string.files_fab_create_cd),
                toggleTestTag = "files_fab",
                items = listOf(
                    FabMenuAction(
                        label = stringResource(R.string.action_upload),
                        icon = Icons.Outlined.UploadFile,
                        onClick = onPickUpload,
                    ),
                    FabMenuAction(
                        label = stringResource(R.string.action_new_folder),
                        icon = Icons.Outlined.CreateNewFolder,
                        onClick = { showNewFolderDialog = true },
                    ),
                    FabMenuAction(
                        label = stringResource(R.string.action_new_note),
                        icon = Icons.AutoMirrored.Outlined.NoteAdd,
                        onClick = onNewNote,
                    ),
                ),
            )
        }
    }

    if (showNewFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            shape = RoundedCornerShape(vaultDialogRadius()),
            title = { Text(stringResource(R.string.dialog_new_folder_title)) },
            text = {
                ExpressiveTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    modifier = Modifier.fillMaxWidth().testTag("new_folder_input"),
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (folderName.isNotBlank()) {
                        onCreateFolder(folderName)
                        showNewFolderDialog = false
                    }
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    if (showTrashConfirm) {
        AlertDialog(
            onDismissRequest = { showTrashConfirm = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            shape = RoundedCornerShape(vaultDialogRadius()),
            title = { Text(stringResource(R.string.action_trash)) },
            text = { Text(stringResource(R.string.files_selected_count, state.selectedIds.size)) },
            confirmButton = {
                Button(onClick = {
                    showTrashConfirm = false
                    onTrashSelected()
                }) { Text(stringResource(R.string.action_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showTrashConfirm = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    renameTarget?.let { target ->
        val stemEnd = if (!target.isFolder) {
            target.name.lastIndexOf('.').takeIf { it > 0 } ?: target.name.length
        } else {
            target.name.length
        }
        var updated by remember(target.id) {
            mutableStateOf(TextFieldValue(text = target.name, selection = TextRange(0, stemEnd)))
        }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            shape = RoundedCornerShape(vaultDialogRadius()),
            title = { Text(stringResource(R.string.dialog_rename_title)) },
            text = {
                OutlinedTextField(
                    value = updated,
                    onValueChange = { updated = it },
                    singleLine = true,
                    shape = vaultControlShape(),
                    modifier = Modifier.fillMaxWidth().testTag("rename_input"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (updated.text.isNotBlank()) {
                            onRename(target.id, updated.text.trim())
                            renameTarget = null
                        }
                    },
                    modifier = Modifier.testTag("rename_confirm_button"),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    moveIds?.let { ids ->
        FolderPickerDialog(
            title = stringResource(R.string.dialog_move_title),
            folders = state.availableFolders.filter { it.id !in ids },
            onPick = { targetId -> onMoveItems(ids, targetId); moveIds = null },
            onDismiss = { moveIds = null },
        )
    }

    copyIds?.let { ids ->
        FolderPickerDialog(
            title = stringResource(R.string.dialog_copy_title),
            folders = state.availableFolders,
            onPick = { targetId -> onCopyItems(ids, targetId); copyIds = null },
            onDismiss = { copyIds = null },
        )
    }

    state.selectedDetail?.let { detail ->
        val isTextNote = !detail.item.isFolder && (
            detail.item.name.endsWith(".md", ignoreCase = true) ||
                detail.item.name.endsWith(".txt", ignoreCase = true)
            )
        ModalBottomSheet(
            onDismissRequest = onDismissDetail,
            sheetMaxWidth = Dp.Unspecified,
            shape = RoundedCornerShape(topStart = vaultSheetTopRadius(), topEnd = vaultSheetTopRadius()),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(detail.item.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    "${Formatters.formatBytes(detail.item.sizeBytes)} · ${detail.item.mimeType}",
                    style = MonoNumericStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    shape = vaultCardShape(),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("${stringResource(R.string.files_detail_parts)}: ${detail.parts.size}", style = MaterialTheme.typography.bodyMedium)
                        val channelIds = remember(detail.parts) { detail.parts.map { it.channelId }.distinct() }
                        if (channelIds.isNotEmpty()) {
                            val channelSummary = remember(channelIds, state.channels) {
                                val lookup = state.channels.associateBy { it.channelId }
                                channelIds.joinToString(", ") { id ->
                                    val title = lookup[id]?.title?.takeIf { it.isNotBlank() }
                                    if (title != null) "$title ($id)" else id.toString()
                                }
                            }
                            Text(
                                "${stringResource(R.string.files_detail_channels)}: $channelSummary",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (detail.parts.any { it.plainSize == null }) {
                            Text(
                                stringResource(R.string.files_missing_part_size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        if (detail.hashValue != null) {
                            Text(
                                "${stringResource(R.string.files_detail_hash)}: ${detail.hashValue}",
                                style = MonoCodeStyle,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = { onToggleBookmark(detail.item) }) {
                        Icon(
                            if (detail.item.bookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = stringResource(R.string.action_bookmark),
                        )
                    }
                    IconButton(onClick = { onTogglePin(detail.item) }) {
                        Icon(
                            imageVector = if (detail.item.offline) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = stringResource(R.string.action_pin_offline),
                            tint = if (detail.item.offline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { renameTarget = detail.item }) {
                        Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = stringResource(R.string.action_rename))
                    }
                    IconButton(onClick = { moveIds = listOf(detail.item.id) }) {
                        Icon(Icons.AutoMirrored.Outlined.DriveFileMove, contentDescription = stringResource(R.string.action_move))
                    }
                    IconButton(onClick = { copyIds = listOf(detail.item.id) }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = stringResource(R.string.action_copy))
                    }
                    IconButton(onClick = { onTrashItem(detail.item.id) }) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.action_trash),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                if (!detail.item.isFolder) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onOpenInApp(detail.item) },
                            shape = vaultControlShape(),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("detail_open_in_app_button"),
                        ) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_open_in_app), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        FilledTonalButton(
                            onClick = { onLoadPreview(detail.item) },
                            shape = vaultControlShape(),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("detail_load_preview_button"),
                        ) {
                            Icon(Icons.Outlined.Preview, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_load_preview), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (isTextNote) {
                        FilledTonalButton(
                            onClick = { onOpenNote(detail.item) },
                            shape = vaultControlShape(),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Outlined.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_edit_note))
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { onDownload(detail.item) },
                            shape = vaultControlShape(),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_download), maxLines = 1)
                        }
                        TextButton(
                            onClick = { onStreamExternal(detail.item) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.action_open_external), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun FolderPickerDialog(
    title: String,
    folders: List<FileItem>,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        shape = RoundedCornerShape(vaultDialogRadius()),
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(
                    shape = expressiveGroupShape(0, folders.size + 1),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth().clickable { onPick(null) },
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(stringResource(R.string.files_root))
                    }
                }
                folders.forEachIndexed { idx, folder ->
                    Surface(
                        shape = expressiveGroupShape(idx + 1, folders.size + 1),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth().clickable { onPick(folder.id) },
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
