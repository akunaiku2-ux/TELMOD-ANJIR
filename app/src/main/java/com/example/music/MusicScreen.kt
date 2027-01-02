/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveableStateHolder

/**
 * Layar tab Musik ala Aeri × BitChord: header bersih dengan tombol pengaturan YTM dan avatar akun Google multi-akun di kanan atas (tanpa tumpang tindih dengan Alat), tab atas Beranda/Jelajah/Cari/Koleksi berikon Vaultline + label aktif, pull-to-refresh di feed & Koleksi buat sinkronisasi akun, manajemen playlist akun/lokal, recap statistik, dan pemindai audio lokal MediaStore.
 */

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import com.example.R
import com.example.ui.Formatters
import com.example.ui.components.VaultIcons
import com.example.ui.components.vaultCardShape
import com.example.ui.components.vaultControlShape
import com.example.ui.components.vaultSheetShape
import com.example.ui.components.vaultTagShape
import com.example.ui.theme.MonoNumericStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class LocalCollectionKind {
    LIKED,
    OFFLINE,
    ACCOUNT_HISTORY,
    LOCAL_AUDIO,
}

@Composable
fun MusicScreen(
    state: MusicUiState,
    vm: MusicViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()

    var playlistBatchTarget by remember { mutableStateOf<List<MusicTrack>?>(null) }
    var showNewPlaylistDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var localCollectionView by remember { mutableStateOf<LocalCollectionKind?>(null) }
    var openLocalPlaylistId by remember { mutableStateOf<String?>(null) }
    val musicSubTabStateHolder = rememberSaveableStateHolder()
    BackHandler(enabled = openLocalPlaylistId != null) { openLocalPlaylistId = null }
    BackHandler(enabled = localCollectionView != null) { localCollectionView = null }
    var pendingExport by remember { mutableStateOf<Pair<MusicPlaylist, String>?>(null) }
    var showFxFromSettings by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val content = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                }.getOrNull()
            }
            if (!content.isNullOrBlank()) {
                val fallbackName = uri.lastPathSegment
                    ?.substringAfterLast('/')
                    ?.substringBeforeLast('.')
                    ?.takeIf { it.isNotBlank() }
                    ?: resources.getString(R.string.music_playlists)
                vm.importPlaylistRaw(content, fallbackName)
            } else {
                vm.notifySnack(R.string.music_playlist_import_failed)
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*"),
    ) { uri ->
        val task = pendingExport
        pendingExport = null
        if (uri == null || task == null) return@rememberLauncherForActivityResult
        val (playlist, format) = task
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val data = if (format == "m3u") vm.buildExportM3u(playlist) else vm.buildExportJson(playlist)
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(data) }
                    true
                }.getOrDefault(false)
            }
            if (ok) vm.notifySnack(R.string.music_playlist_exported)
        }
    }

    val audioPermission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            vm.setLocalAudioPermissionDenied(false)
            vm.scanLocalDeviceAudio()
        } else {
            vm.setLocalAudioPermissionDenied(true)
        }
    }

    val requestLocalScan: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            vm.setLocalAudioPermissionDenied(false)
            vm.scanLocalDeviceAudio()
        } else {
            audioPermissionLauncher.launch(audioPermission)
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1000.dp),
        ) {
            // Clean Header: Title + YTM Client Settings Button + Google Account Avatar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.nav_music),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { vm.setMusicSettingsSheetOpen(true) },
                    modifier = Modifier.testTag("music_settings_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = VaultIcons.MusicSettings,
                            contentDescription = stringResource(R.string.music_settings_title),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                IconButton(
                    onClick = {
                        if (state.account.isSignedIn || state.savedAccounts.isNotEmpty()) {
                            vm.openAccountSheet()
                        } else {
                            vm.openLoginSheet()
                        }
                    },
                    modifier = Modifier.testTag("music_account_button"),
                ) {
                    if (state.account.isSignedIn && !state.account.avatarUrl.isNullOrBlank()) {
                        MusicArtwork(
                            url = state.account.avatarUrl,
                            contentDescription = state.account.displayName
                                ?: stringResource(R.string.music_account_avatar_cd),
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), CircleShape),
                            iconSize = 18.dp,
                        )
                    } else if (state.account.isSignedIn) {
                        val initial = (state.account.displayName ?: state.account.handle)
                            ?.trim()
                            ?.firstOrNull()
                            ?.uppercaseChar()
                            ?.toString()
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!initial.isNullOrBlank()) {
                                Text(
                                    text = initial,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.AccountCircle,
                                    contentDescription = stringResource(R.string.music_account_avatar_cd),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.AccountCircle,
                            contentDescription = stringResource(R.string.music_account_avatar_cd),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }

            // Vaultline-style icon + label underline tab bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 6.dp),
            ) {
                data class MusicTabSpec(
                    val tab: MusicSubTab,
                    val labelRes: Int,
                    val icon: ImageVector,
                    val activeIcon: ImageVector,
                )
                val tabs = listOf(
                    MusicTabSpec(MusicSubTab.HOME, R.string.music_tab_home, VaultIcons.Home, VaultIcons.HomeActive),
                    MusicTabSpec(MusicSubTab.EXPLORE, R.string.music_tab_explore, VaultIcons.MusicExplore, VaultIcons.MusicExploreActive),
                    MusicTabSpec(MusicSubTab.SEARCH, R.string.music_tab_search, VaultIcons.MusicSearch, VaultIcons.MusicSearchActive),
                    MusicTabSpec(MusicSubTab.LIBRARY, R.string.music_tab_library, VaultIcons.MusicLibrary, VaultIcons.MusicLibraryActive),
                )
                tabs.forEach { spec ->
                    val selected = state.activeSubTab == spec.tab
                    val tint by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(180),
                        label = "music_tab_tint_${spec.tab.name}",
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { vm.selectSubTab(spec.tab) }
                            .testTag("music_tab_${spec.tab.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Spacer(Modifier.height(4.dp))
                        Icon(
                            imageVector = if (selected) spec.activeIcon else spec.icon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(spec.labelRes),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = 5.dp),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(if (selected) 0.56f else 0f)
                                .height(3.dp)
                                .clip(vaultTagShape())
                                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent),
                        )
                    }
                }
            }
            HorizontalDivider()

            musicSubTabStateHolder.SaveableStateProvider(key = state.activeSubTab.name) {
            when (state.activeSubTab) {
                MusicSubTab.HOME -> FeedTabContent(
                    moods = state.homeMoods,
                    selectedMoodParams = state.selectedMoodParams,
                    onSelectMood = { params -> vm.loadHome(if (params == state.selectedMoodParams) null else params) },
                    shelves = state.homeShelves,
                    isLoading = state.isLoadingHome,
                    isLoadingMore = state.isLoadingMoreHome,
                    hasMore = !state.homeContinuation.isNullOrBlank(),
                    error = state.homeError,
                    onRetry = { vm.loadHome(state.selectedMoodParams) },
                    onLoadMore = vm::loadMoreHome,
                    onItemClick = vm::openBrowseItem,
                    onPlayNext = vm::playNextInQueue,
                    onAddQueue = vm::addToQueue,
                    onAddPlaylist = { playlistBatchTarget = listOf(it) },
                    onDownloadOffline = vm::downloadTrackOffline,
                )

                MusicSubTab.EXPLORE -> FeedTabContent(
                    moods = emptyList(),
                    selectedMoodParams = null,
                    onSelectMood = {},
                    shelves = state.exploreShelves,
                    isLoading = state.isLoadingExplore,
                    isLoadingMore = state.isLoadingMoreExplore,
                    hasMore = !state.exploreContinuation.isNullOrBlank(),
                    error = state.exploreError,
                    onRetry = vm::loadExplore,
                    onLoadMore = vm::loadMoreExplore,
                    onItemClick = vm::openBrowseItem,
                    onPlayNext = vm::playNextInQueue,
                    onAddQueue = vm::addToQueue,
                    onAddPlaylist = { playlistBatchTarget = listOf(it) },
                    onDownloadOffline = vm::downloadTrackOffline,
                )

                MusicSubTab.SEARCH -> SearchTabContent(
                    state = state,
                    onQueryChange = vm::onSearchQueryChanged,
                    onSubmit = { vm.submitSearch() },
                    onSuggestionClick = { vm.submitSearch(it) },
                    onRemoveHistory = vm::removeSearchHistoryItem,
                    onClearHistory = vm::clearSearchHistory,
                    onFilterSelect = vm::selectSearchFilter,
                    onLoadMore = vm::loadMoreSearch,
                    onItemClick = vm::openBrowseItem,
                    onPlayNext = vm::playNextInQueue,
                    onAddQueue = vm::addToQueue,
                    onAddPlaylist = { playlistBatchTarget = listOf(it) },
                    onDownloadOffline = vm::downloadTrackOffline,
                )

                MusicSubTab.LIBRARY -> LibraryTabContent(
                    state = state,
                    onNewPlaylist = { showNewPlaylistDialog = true },
                    onImportPlaylist = {
                        importLauncher.launch(arrayOf("application/json", "text/plain", "audio/x-mpegurl", "*/*"))
                    },
                    onOpenStats = { vm.setStatsSheetOpen(true) },
                    onSyncAccount = { vm.syncAccountLibrary(silent = false) },
                    onOpenCollection = { kind -> localCollectionView = kind },
                    onOpenLocalPlaylist = { pl -> openLocalPlaylistId = pl.id },
                    onRenamePlaylist = { pl -> renameTarget = pl.id to pl.name },
                    onExportPlaylist = { pl, fmt ->
                        pendingExport = pl to fmt
                        val safeName = pl.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "playlist" }
                        exportLauncher.launch("$safeName.$fmt")
                    },
                    onDeletePlaylist = vm::deletePlaylist,
                    onOpenBrowseItem = vm::openBrowseItem,
                    onScanLocalAudio = requestLocalScan,
                    onPlayTrack = { t, ctx -> vm.playTrack(t, queueContext = ctx, startRadio = false) },
                    onPlayNext = vm::playNextInQueue,
                    onAddQueue = vm::addToQueue,
                    onAddPlaylist = { playlistBatchTarget = listOf(it) },
                    onDownloadOffline = vm::downloadTrackOffline,
                    onOpenAccount = { if (state.account.isSignedIn) vm.openAccountSheet() else vm.openLoginSheet() },
                )
            }
            }
        }
    }

    // Remote browse detail sheet
    state.activeDetail?.let { detail ->
        MusicDetailBottomSheet(
            detail = detail,
            isLoading = state.isLoadingDetail,
            isLoadingMore = state.isLoadingMoreDetail,
            error = state.detailError,
            fullscreenAlbumCover = state.library.fullscreenAlbumCover,
            onDismiss = vm::dismissDetail,
            onPlayAll = {
                if (detail.tracks.isNotEmpty()) {
                    vm.playTrack(detail.tracks.first(), queueContext = detail.tracks, startRadio = false)
                    vm.dismissDetail()
                }
            },
            onShuffle = {
                if (detail.tracks.isNotEmpty()) {
                    val shuffled = detail.tracks.shuffled()
                    vm.playTrack(shuffled.first(), queueContext = shuffled, startRadio = false)
                    vm.dismissDetail()
                }
            },
            onPlayAllNext = { vm.playAllNext(detail.tracks) },
            onAddAllPlaylist = {
                if (detail.tracks.isNotEmpty()) playlistBatchTarget = detail.tracks
            },
            onLoadMore = vm::loadMoreDetail,
            onPlayTrack = { track ->
                vm.playTrack(track, queueContext = detail.tracks, startRadio = false)
            },
            onPlayNext = vm::playNextInQueue,
            onAddQueue = vm::addToQueue,
            onAddPlaylist = { playlistBatchTarget = listOf(it) },
            onDownloadOffline = vm::downloadTrackOffline,
            onItemClick = vm::openBrowseItem,
            onRenameAccountPlaylist = { pid, currentTitle -> renameTarget = pid to currentTitle },
            onDeleteAccountPlaylist = { pid -> vm.deletePlaylist(pid) },
            onRemoveFromAccountPlaylist = { pid, vid, setVid -> vm.removeTrackFromPlaylist(pid, vid, setVid) },
            onMoveAccountTrack = vm::moveTrackInPlaylist,
        )
    }

    // Live local playlist sheet (reflects renames, removals, reorders instantly)
    openLocalPlaylistId?.let { pid ->
        val pl = state.library.playlists.find { it.id == pid }
        if (pl == null) {
            // Jangan tulis state di tengah komposisi: jadwalkan setelah frame ini.
            LaunchedEffect(pid) { openLocalPlaylistId = null }
        } else {
            MusicDetailBottomSheet(
                detail = MusicBrowseDetail(
                    browseId = pl.id,
                    title = pl.name,
                    subtitle = stringResource(R.string.music_tracks_count, pl.tracks.size),
                    thumbnailUrl = pl.tracks.firstOrNull()?.thumbnailUrl,
                    kind = MusicItemKind.PLAYLIST,
                    tracks = pl.tracks,
                    isLocalPlaylist = true,
                    localPlaylistId = pl.id,
                ),
                isLoading = false,
                error = null,
                fullscreenAlbumCover = state.library.fullscreenAlbumCover,
                onDismiss = { openLocalPlaylistId = null },
                onPlayAll = {
                    if (pl.tracks.isNotEmpty()) {
                        vm.playTrack(pl.tracks.first(), queueContext = pl.tracks, startRadio = false)
                        openLocalPlaylistId = null
                    }
                },
                onShuffle = {
                    if (pl.tracks.isNotEmpty()) {
                        val shuffled = pl.tracks.shuffled()
                        vm.playTrack(shuffled.first(), queueContext = shuffled, startRadio = false)
                        openLocalPlaylistId = null
                    }
                },
                onPlayAllNext = { vm.playAllNext(pl.tracks) },
                onAddAllPlaylist = {
                    if (pl.tracks.isNotEmpty()) playlistBatchTarget = pl.tracks
                },
                onPlayTrack = { track -> vm.playTrack(track, queueContext = pl.tracks, startRadio = false) },
                onPlayNext = vm::playNextInQueue,
                onAddQueue = vm::addToQueue,
                onAddPlaylist = { playlistBatchTarget = listOf(it) },
                onDownloadOffline = vm::downloadTrackOffline,
                onRemoveFromLocalPlaylist = { pid, vid -> vm.removeTrackFromPlaylist(pid, vid) },
                onMoveLocalTrack = vm::moveTrackInPlaylist,
            )
        }
    }

    // Live local collection sheet (Liked / Offline / Synced History / Local Audio):
    // isinya dibaca dari state terbaru tiap recompose, bukan snapshot Pair yang membeku
    // saat sheet dibuka (unduh/hapus offline atau sync di belakang layar tidak terlihat).
    localCollectionView?.let { kind ->
        val lib = state.library
        val (title, tracks) = when (kind) {
            LocalCollectionKind.LIKED -> stringResource(R.string.music_liked_songs) to lib.likedTracks
            LocalCollectionKind.OFFLINE -> {
                val byId = (lib.offlineTrackMetas.values.toList() + lib.likedTracks + lib.history + lib.playlists.flatMap { it.tracks })
                    .associateBy { it.videoId }
                stringResource(R.string.music_offline_tracks) to lib.offlinePaths.keys.mapNotNull { byId[it] }
            }
            LocalCollectionKind.ACCOUNT_HISTORY -> stringResource(R.string.music_account_history) to lib.syncedHistory
            LocalCollectionKind.LOCAL_AUDIO -> stringResource(R.string.music_local_audio_title) to state.localAudioTracks
        }
        MusicDetailBottomSheet(
            detail = MusicBrowseDetail(
                browseId = "local",
                title = title,
                subtitle = stringResource(R.string.music_tracks_count, tracks.size),
                thumbnailUrl = tracks.firstOrNull()?.thumbnailUrl,
                kind = MusicItemKind.PLAYLIST,
                tracks = tracks,
            ),
            isLoading = false,
            error = null,
            fullscreenAlbumCover = state.library.fullscreenAlbumCover,
            onDismiss = { localCollectionView = null },
            onPlayAll = {
                if (tracks.isNotEmpty()) {
                    vm.playTrack(tracks.first(), queueContext = tracks, startRadio = false)
                    localCollectionView = null
                }
            },
            onShuffle = {
                if (tracks.isNotEmpty()) {
                    val shuffled = tracks.shuffled()
                    vm.playTrack(shuffled.first(), queueContext = shuffled, startRadio = false)
                    localCollectionView = null
                }
            },
            onPlayAllNext = { vm.playAllNext(tracks) },
            onAddAllPlaylist = {
                if (tracks.isNotEmpty()) playlistBatchTarget = tracks
            },
            onPlayTrack = { track -> vm.playTrack(track, queueContext = tracks, startRadio = false) },
            onPlayNext = vm::playNextInQueue,
            onAddQueue = vm::addToQueue,
            onAddPlaylist = { playlistBatchTarget = listOf(it) },
            onDownloadOffline = vm::downloadTrackOffline,
        )
    }

    if (state.showStatsSheet) {
        MusicStatsSheet(
            library = state.library,
            onDismiss = { vm.setStatsSheetOpen(false) },
            onPlayTrack = { t, ctx -> vm.playTrack(t, queueContext = ctx, startRadio = false) },
        )
    }

    if (showNewPlaylistDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewPlaylistDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            shape = vaultSheetShape(),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.music_new_playlist)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = { Text(stringResource(R.string.music_playlist_name_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (state.account.isSignedIn) {
                        Text(
                            text = stringResource(R.string.music_playlist_create_account_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.createPlaylist(name)
                        showNewPlaylistDialog = false
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.music_new_playlist))
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewPlaylistDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    renameTarget?.let { (targetId, targetName) ->
        var newName by remember(targetId) { mutableStateOf(targetName) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            shape = vaultSheetShape(),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.music_playlist_rename)) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text(stringResource(R.string.music_playlist_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.renamePlaylist(targetId, newName)
                        renameTarget = null
                    },
                    enabled = newName.isNotBlank(),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.music_action_rename))
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    playlistBatchTarget?.let { targets ->
        AddToPlaylistDialog(
            tracks = targets,
            playlists = state.library.playlists,
            accountPlaylists = state.library.syncedAccountPlaylists,
            isSignedIn = state.account.isSignedIn,
            onDismiss = { playlistBatchTarget = null },
            onAdd = { pid ->
                vm.addTracksToPlaylist(pid, targets)
                playlistBatchTarget = null
            },
            onCreateAndAdd = { name ->
                vm.createPlaylistAndAddTracks(name, targets)
                playlistBatchTarget = null
            },
        )
    }

    if (state.showMusicSettingsSheet) {
        MusicSettingsSheet(
            state = state,
            vm = vm,
            onDismiss = { vm.setMusicSettingsSheetOpen(false) },
            onOpenAudioFx = { showFxFromSettings = true },
        )
    }

    if (showFxFromSettings) {
        AudioFxBottomSheet(
            state = state,
            vm = vm,
            palette = ArtworkPalette(),
            onDismiss = { showFxFromSettings = false },
        )
    }
}

@Composable
private fun SleekTonalPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                )
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
private fun stripShelfEmojiResidue(text: String): String {
    val cleaned = StringBuilder()
    var i = 0
    while (i < text.length) {
        val cp = text.codePointAt(i)
        if (cp < 0x1F000 && cp !in 0x2190..0x2BFF && cp !in 0xFE00..0xFE0F) cleaned.appendCodePoint(cp)
        i += Character.charCount(cp)
    }
    return cleaned.toString().replace(Regex("\\s{2,}"), " ").trim()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeedTabContent(
    moods: List<MusicMoodChip>,
    selectedMoodParams: String?,
    onSelectMood: (String) -> Unit,
    shelves: List<MusicShelf>,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    hasMore: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onItemClick: (MusicBrowseItem) -> Unit,
    onPlayNext: (MusicTrack) -> Unit,
    onAddQueue: (MusicTrack) -> Unit,
    onAddPlaylist: (MusicTrack) -> Unit,
    onDownloadOffline: (MusicTrack) -> Unit,
) {
    val featuredItem = remember(shelves) {
        shelves.firstNotNullOfOrNull { s ->
            s.items.firstOrNull { it.thumbnailUrl != null && it.kind != MusicItemKind.ARTIST }
        }
    }

    PullToRefreshBox(
        isRefreshing = isLoading && shelves.isNotEmpty(),
        onRefresh = onRetry,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 86.dp, top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (moods.isNotEmpty()) {
                item {
                    val moodListState = rememberLazyListState()
                    val showMoodEndFade by remember { derivedStateOf { moodListState.canScrollForward } }
                    val fadeBg = MaterialTheme.colorScheme.background
                    Box(modifier = Modifier.fillMaxWidth()) {
                        LazyRow(
                            state = moodListState,
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(moods, key = { it.params }) { mood ->
                                SleekTonalPill(
                                    label = mood.title,
                                    selected = selectedMoodParams == mood.params,
                                    onClick = { onSelectMood(mood.params) },
                                )
                            }
                        }
                        if (showMoodEndFade) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .width(28.dp)
                                    .height(48.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(Color.Transparent, fadeBg),
                                        ),
                                    ),
                            )
                        }
                    }
                }
            }

            if (isLoading && shelves.isEmpty()) {
                item(key = "feed_shimmer") { FeedShimmerPlaceholder() }
            } else if (error != null && shelves.isEmpty()) {
                item {
                    Surface(
                        shape = vaultCardShape(),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                stringResource(R.string.music_error_feed),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Button(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.music_retry))
                            }
                        }
                    }
                }
            }

            if (featuredItem != null && !isLoading) {
                item(key = "hero_featured_${featuredItem.id}") {
                    HeroFeaturedCard(
                        item = featuredItem,
                        onClick = { onItemClick(featuredItem) },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }

            itemsIndexed(shelves, key = { idx, s -> "${s.title}_${s.items.firstOrNull()?.id}_${s.items.lastOrNull()?.id}_${s.items.size}_$idx" }) { _, shelf ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (shelf.title.isNotBlank()) {
                        Text(
                            text = stripShelfEmojiResidue(shelf.title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                    if (shelf.isHorizontal) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(shelf.items, key = { "${it.kind}_${it.id}" }) { item ->
                                MusicCarouselCard(item = item, onClick = { onItemClick(item) })
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            shelf.items.forEach { item ->
                                MusicBrowseRow(
                                    item = item,
                                    onClick = { onItemClick(item) },
                                    onPlayNext = onPlayNext,
                                    onAddQueue = onAddQueue,
                                    onAddPlaylist = onAddPlaylist,
                                    onDownloadOffline = onDownloadOffline,
                                )
                            }
                        }
                    }
                }
            }

            if (hasMore && shelves.isNotEmpty()) {
                item(key = "feed_pagination") {
                    LaunchedEffect(shelves.size) {
                        if (!isLoadingMore) onLoadMore()
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isLoadingMore) {
                            CircularProgressIndicator(modifier = Modifier.size(26.dp))
                        } else {
                            FilledTonalButton(
                                onClick = onLoadMore,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("music_load_more_button"),
                            ) {
                                Text(stringResource(R.string.music_action_load_more))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchTabContent(
    state: MusicUiState,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onSuggestionClick: (String) -> Unit,
    onRemoveHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onFilterSelect: (MusicSearchFilter) -> Unit,
    onLoadMore: () -> Unit,
    onItemClick: (MusicBrowseItem) -> Unit,
    onPlayNext: (MusicTrack) -> Unit,
    onAddQueue: (MusicTrack) -> Unit,
    onAddPlaylist: (MusicTrack) -> Unit,
    onDownloadOffline: (MusicTrack) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onQueryChange,
            placeholder = { Text(stringResource(R.string.music_search_hint)) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                if (state.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.music_action_clear))
                    }
                }
            },
            singleLine = true,
            shape = vaultCardShape(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("music_search_input"),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val filters = listOf(
                MusicSearchFilter.ALL to R.string.music_filter_all,
                MusicSearchFilter.SONGS to R.string.music_filter_songs,
                MusicSearchFilter.VIDEOS to R.string.music_filter_videos,
                MusicSearchFilter.ALBUMS to R.string.music_filter_albums,
                MusicSearchFilter.ARTISTS to R.string.music_filter_artists,
                MusicSearchFilter.PLAYLISTS to R.string.music_filter_playlists,
            )
            items(filters, key = { it.first.name }) { (filter, res) ->
                SleekTonalPill(
                    label = stringResource(res),
                    selected = state.searchFilter == filter,
                    onClick = { onFilterSelect(filter) },
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // Live suggestions when typing
            if (state.searchSuggestions.isNotEmpty() && state.searchResults.isEmpty()) {
                items(state.searchSuggestions, key = { "sug_$it" }) { sug ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSuggestionClick(sug) }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(sug, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // Local search history when query empty and no results
            if (state.searchQuery.isBlank() && state.searchResults.isEmpty() && state.library.searchHistory.isNotEmpty()) {
                item(key = "hist_hdr") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.music_search_history),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                        TextButton(
                            onClick = onClearHistory,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.music_search_clear_history))
                        }
                    }
                }
                items(state.library.searchHistory, key = { "sh_$it" }) { q ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSuggestionClick(q) }
                            .padding(start = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = q,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { onRemoveHistory(q) }) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.music_action_remove),
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (state.isSearching) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else if (state.searchError != null) {
                item(key = "search_err") {
                    Surface(
                        shape = vaultCardShape(),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(state.searchError, color = MaterialTheme.colorScheme.onErrorContainer, textAlign = TextAlign.Center)
                            Button(onClick = onSubmit, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.music_retry))
                            }
                        }
                    }
                }
            } else if (state.searchQuery.isNotBlank() && state.searchResults.isEmpty() && state.searchSuggestions.isEmpty()) {
                item(key = "search_empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.music_search_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            items(state.searchResults, key = { "${it.kind}_${it.id}_${it.title}" }) { item ->
                MusicBrowseRow(
                    item = item,
                    onClick = { onItemClick(item) },
                    onPlayNext = onPlayNext,
                    onAddQueue = onAddQueue,
                    onAddPlaylist = onAddPlaylist,
                    onDownloadOffline = onDownloadOffline,
                )
            }

            if (!state.searchContinuation.isNullOrBlank() && state.searchResults.isNotEmpty()) {
                item(key = "search_load_more") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (state.isLoadingMoreSearch) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        } else {
                            FilledTonalButton(
                                onClick = onLoadMore,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.music_action_load_more))
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(78.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryTabContent(
    state: MusicUiState,
    onNewPlaylist: () -> Unit,
    onImportPlaylist: () -> Unit,
    onOpenStats: () -> Unit,
    onSyncAccount: () -> Unit,
    onOpenCollection: (LocalCollectionKind) -> Unit,
    onOpenLocalPlaylist: (MusicPlaylist) -> Unit,
    onRenamePlaylist: (MusicPlaylist) -> Unit,
    onExportPlaylist: (MusicPlaylist, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onOpenBrowseItem: (MusicBrowseItem) -> Unit,
    onScanLocalAudio: () -> Unit,
    onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
    onPlayNext: (MusicTrack) -> Unit,
    onAddQueue: (MusicTrack) -> Unit,
    onAddPlaylist: (MusicTrack) -> Unit,
    onDownloadOffline: (MusicTrack) -> Unit,
    onOpenAccount: () -> Unit,
) {
    val lib = state.library
    val offlineTracks = remember(lib.offlinePaths, lib.offlineTrackMetas, lib.history, lib.likedTracks, lib.playlists) {
        // Metas offline didahulukan: lagu yang sudah terlempar dari history (cap 100)
        // tetap punya judul/artis/thumbnail dari metadata unduhan tersendiri.
        val byId = (lib.offlineTrackMetas.values.toList() + lib.likedTracks + lib.history + lib.playlists.flatMap { it.tracks }).associateBy { it.videoId }
        lib.offlinePaths.keys.mapNotNull { byId[it] }
    }
    val likedLabel = stringResource(R.string.music_liked_songs)
    val offlineLabel = stringResource(R.string.music_offline_tracks)
    val totalPlays = remember(lib.playCounts) { lib.playCounts.values.sum() }

    PullToRefreshBox(
        isRefreshing = state.isSyncingAccount,
        onRefresh = onSyncAccount,
        modifier = Modifier.fillMaxSize(),
    ) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!state.account.isSignedIn) {
            item {
                Surface(
                    shape = vaultCardShape(),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(vaultCardShape())
                        .clickable(onClick = onOpenAccount),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Outlined.AccountCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.music_sign_in_ytm), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.music_sign_in_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        } else {
            item {
                FilledTonalButton(
                    onClick = onSyncAccount,
                    enabled = !state.isSyncingAccount,
                    shape = vaultCardShape(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("music_sync_account_button"),
                ) {
                    if (state.isSyncingAccount) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.music_syncing))
                    } else {
                        Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.music_sync_account))
                    }
                }
            }
        }

        // Liked & Offline cards
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LibraryStatCard(
                    icon = Icons.Outlined.Favorite,
                    title = likedLabel,
                    subtitle = "${lib.likedTracks.size}",
                    onClick = { onOpenCollection(LocalCollectionKind.LIKED) },
                    modifier = Modifier.weight(1f),
                )
                val offlineSubtitle = if (state.offlineStorageBytes > 0L) {
                    stringResource(
                        R.string.music_offline_size,
                        offlineTracks.size,
                        Formatters.formatBytes(state.offlineStorageBytes),
                    )
                } else {
                    "${offlineTracks.size}"
                }
                LibraryStatCard(
                    icon = Icons.Outlined.DownloadDone,
                    title = offlineLabel,
                    subtitle = offlineSubtitle,
                    onClick = { onOpenCollection(LocalCollectionKind.OFFLINE) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Stats / Recap card
        item {
            Surface(
                shape = vaultCardShape(),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 68.dp)
                    .clip(vaultCardShape())
                    .clickable(onClick = onOpenStats)
                    .testTag("music_stats_card"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Rounded.BarChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.music_stats_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.music_stats_recap_subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        text = stringResource(R.string.music_stats_plays, totalPlays),
                        style = MonoNumericStyle,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        // Playlists Header + Import + New
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.music_playlists),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onImportPlaylist,
                    modifier = Modifier.testTag("music_import_playlist_button"),
                ) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = stringResource(R.string.music_playlist_import))
                }
                FilledTonalButton(
                    onClick = onNewPlaylist,
                    shape = vaultControlShape(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("music_new_playlist_button"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.music_new_playlist))
                }
            }
        }

        items(lib.playlists, key = { it.id }) { pl ->
            var menuOpen by remember { mutableStateOf(false) }
            Surface(
                shape = vaultCardShape(),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .clip(vaultCardShape())
                    .clickable { onOpenLocalPlaylist(pl) },
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.LibraryMusic, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(pl.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(stringResource(R.string.music_tracks_count, pl.tracks.size), style = MonoNumericStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.music_action_more))
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.music_action_rename)) },
                                onClick = {
                                    menuOpen = false
                                    onRenamePlaylist(pl)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.music_playlist_export_json)) },
                                onClick = {
                                    menuOpen = false
                                    onExportPlaylist(pl, "json")
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.music_playlist_export_m3u)) },
                                onClick = {
                                    menuOpen = false
                                    onExportPlaylist(pl, "m3u")
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_delete)) },
                                leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    onDeletePlaylist(pl.id)
                                },
                            )
                        }
                    }
                }
            }
        }

        // Synced Account Collections
        if (lib.syncedAccountPlaylists.isNotEmpty()) {
            item(key = "sync_pl_hdr") {
                Text(
                    stringResource(R.string.music_account_playlists),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp, start = 2.dp),
                )
            }
            item(key = "sync_pl_row") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(lib.syncedAccountPlaylists, key = { "sap_${it.id}" }) { item ->
                        MusicCarouselCard(item = item, onClick = { onOpenBrowseItem(item) })
                    }
                }
            }
        }
        if (lib.syncedAlbums.isNotEmpty()) {
            item(key = "sync_alb_hdr") {
                Text(
                    stringResource(R.string.music_saved_albums),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp, start = 2.dp),
                )
            }
            item(key = "sync_alb_row") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(lib.syncedAlbums, key = { "sal_${it.id}" }) { item ->
                        MusicCarouselCard(item = item, onClick = { onOpenBrowseItem(item) })
                    }
                }
            }
        }
        if (lib.syncedArtists.isNotEmpty()) {
            item(key = "sync_art_hdr") {
                Text(
                    stringResource(R.string.music_followed_artists),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp, start = 2.dp),
                )
            }
            item(key = "sync_art_row") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(lib.syncedArtists, key = { "sar_${it.id}" }) { item ->
                        MusicCarouselCard(item = item, onClick = { onOpenBrowseItem(item) })
                    }
                }
            }
        }
        if (lib.syncedHistory.isNotEmpty()) {
            item(key = "sync_hist_btn") {
                val accHistLabel = stringResource(R.string.music_account_history)
                Surface(
                    shape = vaultCardShape(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(vaultCardShape())
                        .clickable { onOpenCollection(LocalCollectionKind.ACCOUNT_HISTORY) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(accHistLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(stringResource(R.string.music_tracks_count, lib.syncedHistory.size), style = MonoNumericStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Local Device Audio Scanner section
        item(key = "local_audio_hdr") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, start = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.AudioFile, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.music_local_audio_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                TextButton(
                    onClick = onScanLocalAudio,
                    enabled = !state.isScanningLocalAudio,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("music_scan_local_audio_button"),
                ) {
                    Text(
                        stringResource(
                            if (state.localAudioScannedOnce) R.string.music_local_audio_rescan else R.string.music_local_audio_scan,
                        ),
                    )
                }
            }
        }
        if (state.isScanningLocalAudio) {
            item(key = "local_audio_loading") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text(stringResource(R.string.music_local_audio_scanning), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else if (state.localAudioPermissionDenied) {
            item(key = "local_audio_denied") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.music_local_audio_permission_denied),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        } else if (state.localAudioScannedOnce && state.localAudioTracks.isEmpty()) {
            item(key = "local_audio_empty") {
                Text(
                    text = stringResource(R.string.music_local_audio_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }
        } else if (state.localAudioTracks.isNotEmpty()) {
            item(key = "local_audio_count") {
                Surface(
                    shape = vaultCardShape(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .clip(vaultCardShape())
                        .clickable { onOpenCollection(LocalCollectionKind.LOCAL_AUDIO) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.music_local_audio_found, state.localAudioTracks.size),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(stringResource(R.string.music_play_all), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            items(state.localAudioTracks.take(10), key = { "loc_${it.videoId}" }) { track ->
                MusicBrowseRow(
                    item = MusicBrowseItem(
                        id = track.videoId,
                        title = track.title,
                        subtitle = listOfNotNull(track.artist.takeIf { it.isNotBlank() }, track.durationText).joinToString(" · "),
                        thumbnailUrl = track.thumbnailUrl,
                        kind = MusicItemKind.SONG,
                        track = track,
                    ),
                    onClick = { onPlayTrack(track, state.localAudioTracks) },
                    onPlayNext = onPlayNext,
                    onAddQueue = onAddQueue,
                    onAddPlaylist = onAddPlaylist,
                    onDownloadOffline = onDownloadOffline,
                )
            }
        }

        // Recent Listening History
        if (lib.history.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.music_recent_history), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
            items(lib.history.take(20), key = { "hist_${it.videoId}" }) { track ->
                val count = lib.playCounts[track.videoId] ?: 1
                MusicBrowseRow(
                    item = MusicBrowseItem(
                        id = track.videoId,
                        title = track.title,
                        subtitle = "${track.artist} · ${stringResource(R.string.music_stats_plays, count)}",
                        thumbnailUrl = track.thumbnailUrl,
                        kind = MusicItemKind.SONG,
                        track = track,
                    ),
                    onClick = { onPlayTrack(track, lib.history) },
                    onPlayNext = onPlayNext,
                    onAddQueue = onAddQueue,
                    onAddPlaylist = onAddPlaylist,
                    onDownloadOffline = onDownloadOffline,
                )
            }
        } else if (lib.likedTracks.isEmpty() && lib.playlists.isEmpty() && state.localAudioTracks.isEmpty()) {
            item {
                Surface(
                    shape = vaultCardShape(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.music_empty_library),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }
        }
        item { Spacer(modifier = Modifier.height(80.dp)) }
    }
    }
}

@Composable
private fun LibraryStatCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = vaultCardShape(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .heightIn(min = 82.dp)
            .clip(vaultCardShape())
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MonoNumericStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
