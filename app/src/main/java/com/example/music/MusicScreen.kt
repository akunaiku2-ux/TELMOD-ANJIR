/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Layar tab Musik ala Aeri × BitChord: header bersih lengkap sama avatar login YouTube Music (WebView terenkripsi Keystore), tab strip underline minimalis tanpa tumpukan chip kaku, mood pills tonal halus, carousel ber-badge play, dan pustaka offline/suka/playlist.
 */

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.StatusOkColor
import com.example.ui.theme.VaultlineExpressiveShapes

@Composable
fun MusicScreen(
    state: MusicUiState,
    vm: MusicViewModel,
    modifier: Modifier = Modifier,
) {
    var playlistTarget by remember { mutableStateOf<MusicTrack?>(null) }
    var showNewPlaylistDialog by remember { mutableStateOf(false) }
    var localCollectionView by remember { mutableStateOf<Pair<String, List<MusicTrack>>?>(null) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier.fillMaxSize().widthIn(max = 1000.dp),
        ) {
            // Sleek Header: Title + Sign-in Avatar Pill + Search/Refresh
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 2.dp),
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
                // Account / Sign-in pill
                Surface(
                    shape = CircleShape,
                    color = if (state.account.isSignedIn) {
                        StatusOkColor.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .clickable {
                            if (state.account.isSignedIn) vm.openAccountSheet() else vm.openLoginSheet()
                        }
                        .testTag("music_account_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (!state.account.avatarUrl.isNullOrBlank()) {
                            MusicArtwork(
                                url = state.account.avatarUrl,
                                contentDescription = state.account.displayName,
                                modifier = Modifier.size(22.dp).clip(CircleShape),
                                iconSize = 14.dp,
                            )
                        } else {
                            Icon(
                                Icons.Outlined.AccountCircle,
                                contentDescription = null,
                                tint = if (state.account.isSignedIn) StatusOkColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Text(
                            text = if (state.account.isSignedIn) {
                                state.account.displayName?.substringBefore(" ")?.take(12) ?: "YT Music"
                            } else {
                                stringResource(R.string.music_sign_in)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
                IconButton(
                    onClick = {
                        when (state.activeSubTab) {
                            MusicSubTab.HOME -> vm.loadHome(state.selectedMoodParams)
                            MusicSubTab.EXPLORE -> vm.loadExplore()
                            else -> vm.selectSubTab(MusicSubTab.SEARCH)
                        }
                    },
                    modifier = Modifier.testTag("music_refresh_button"),
                ) {
                    Icon(
                        imageVector = if (state.activeSubTab == MusicSubTab.SEARCH) Icons.Outlined.Search else Icons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.action_refresh),
                    )
                }
            }

            // Minimal underline tab bar (eliminates cluttered double bordered chips!)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            ) {
                val tabs = listOf(
                    MusicSubTab.HOME to R.string.music_tab_home,
                    MusicSubTab.EXPLORE to R.string.music_tab_explore,
                    MusicSubTab.SEARCH to R.string.music_tab_search,
                    MusicSubTab.LIBRARY to R.string.music_tab_library,
                )
                tabs.forEach { (tab, labelRes) ->
                    val selected = state.activeSubTab == tab
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clickable { vm.selectSubTab(tab) }
                            .testTag("music_tab_${tab.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.56f)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent),
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))

            when (state.activeSubTab) {
                MusicSubTab.HOME -> FeedTabContent(
                    moods = state.homeMoods,
                    selectedMoodParams = state.selectedMoodParams,
                    onSelectMood = { params -> vm.loadHome(if (params == state.selectedMoodParams) null else params) },
                    shelves = state.homeShelves,
                    isLoading = state.isLoadingHome,
                    error = state.homeError,
                    onRetry = { vm.loadHome(state.selectedMoodParams) },
                    onItemClick = vm::openBrowseItem,
                    onPlayNext = vm::playNextInQueue,
                    onAddQueue = vm::addToQueue,
                    onAddPlaylist = { playlistTarget = it },
                    onDownloadOffline = vm::downloadTrackOffline,
                )

                MusicSubTab.EXPLORE -> FeedTabContent(
                    moods = emptyList(),
                    selectedMoodParams = null,
                    onSelectMood = {},
                    shelves = state.exploreShelves,
                    isLoading = state.isLoadingExplore,
                    error = state.exploreError,
                    onRetry = vm::loadExplore,
                    onItemClick = vm::openBrowseItem,
                    onPlayNext = vm::playNextInQueue,
                    onAddQueue = vm::addToQueue,
                    onAddPlaylist = { playlistTarget = it },
                    onDownloadOffline = vm::downloadTrackOffline,
                )

                MusicSubTab.SEARCH -> SearchTabContent(
                    state = state,
                    onQueryChange = vm::onSearchQueryChanged,
                    onSubmit = { vm.submitSearch() },
                    onSuggestionClick = { vm.submitSearch(it) },
                    onFilterSelect = vm::selectSearchFilter,
                    onItemClick = vm::openBrowseItem,
                    onPlayNext = vm::playNextInQueue,
                    onAddQueue = vm::addToQueue,
                    onAddPlaylist = { playlistTarget = it },
                    onDownloadOffline = vm::downloadTrackOffline,
                )

                MusicSubTab.LIBRARY -> LibraryTabContent(
                    state = state,
                    onNewPlaylist = { showNewPlaylistDialog = true },
                    onOpenCollection = { title, tracks -> localCollectionView = title to tracks },
                    onDeletePlaylist = vm::deletePlaylist,
                    onPlayTrack = { t, ctx -> vm.playTrack(t, queueContext = ctx, startRadio = false) },
                    onPlayNext = vm::playNextInQueue,
                    onAddQueue = vm::addToQueue,
                    onAddPlaylist = { playlistTarget = it },
                    onDownloadOffline = vm::downloadTrackOffline,
                    onOpenAccount = { if (state.account.isSignedIn) vm.openAccountSheet() else vm.openLoginSheet() },
                )
            }
        }
    }

    state.activeDetail?.let { detail ->
        MusicDetailBottomSheet(
            detail = detail,
            isLoading = state.isLoadingDetail,
            error = state.detailError,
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
            onPlayTrack = { track ->
                vm.playTrack(track, queueContext = detail.tracks, startRadio = false)
            },
            onPlayNext = vm::playNextInQueue,
            onAddQueue = vm::addToQueue,
            onAddPlaylist = { playlistTarget = it },
            onDownloadOffline = vm::downloadTrackOffline,
        )
    }

    localCollectionView?.let { (title, tracks) ->
        MusicDetailBottomSheet(
            detail = MusicBrowseDetail(
                browseId = "local",
                title = title,
                subtitle = "${tracks.size} tracks",
                tracks = tracks,
            ),
            isLoading = false,
            error = null,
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
            onPlayTrack = { track -> vm.playTrack(track, queueContext = tracks, startRadio = false) },
            onPlayNext = vm::playNextInQueue,
            onAddQueue = vm::addToQueue,
            onAddPlaylist = { playlistTarget = it },
            onDownloadOffline = vm::downloadTrackOffline,
        )
    }

    if (showNewPlaylistDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewPlaylistDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            shape = RoundedCornerShape(VaultlineExpressiveShapes.dialog),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.music_new_playlist)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text(stringResource(R.string.music_playlist_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.createPlaylist(name)
                        showNewPlaylistDialog = false
                    },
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

    playlistTarget?.let { target ->
        AddToPlaylistDialog(
            track = target,
            playlists = state.library.playlists,
            onDismiss = { playlistTarget = null },
            onAdd = { pid ->
                vm.addTrackToPlaylist(pid, target)
                playlistTarget = null
            },
            onCreateAndAdd = { name ->
                vm.createPlaylistAndAddTrack(name, target)
                playlistTarget = null
            },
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

@Composable
private fun FeedTabContent(
    moods: List<MusicMoodChip>,
    selectedMoodParams: String?,
    onSelectMood: (String) -> Unit,
    shelves: List<MusicShelf>,
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit,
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
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 86.dp, top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        if (moods.isNotEmpty()) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 8.dp),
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
            }
        }

        if (isLoading && shelves.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 56.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator()
                        Text(stringResource(R.string.music_loading_feed), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else if (error != null && shelves.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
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
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        }

        items(shelves, key = { "${it.title}_${it.items.firstOrNull()?.id}" }) { shelf ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (shelf.title.isNotBlank()) {
                    Text(
                        text = shelf.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp),
                    )
                }
                if (shelf.isHorizontal) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(shelf.items, key = { "${it.kind}_${it.id}" }) { item ->
                            MusicCarouselCard(item = item, onClick = { onItemClick(item) })
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp),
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
    }
}

@Composable
private fun SearchTabContent(
    state: MusicUiState,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onSuggestionClick: (String) -> Unit,
    onFilterSelect: (MusicSearchFilter) -> Unit,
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
                        Icon(Icons.Outlined.Close, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .testTag("music_search_input"),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 8.dp),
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
            items(filters) { (filter, res) ->
                SleekTonalPill(
                    label = stringResource(res),
                    selected = state.searchFilter == filter,
                    onClick = { onFilterSelect(filter) },
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (state.searchSuggestions.isNotEmpty() && state.searchResults.isEmpty()) {
                items(state.searchSuggestions) { sug ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSuggestionClick(sug) }
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(sug, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            if (state.isSearching) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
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
            item { Spacer(modifier = Modifier.height(78.dp)) }
        }
    }
}

@Composable
private fun LibraryTabContent(
    state: MusicUiState,
    onNewPlaylist: () -> Unit,
    onOpenCollection: (String, List<MusicTrack>) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
    onPlayNext: (MusicTrack) -> Unit,
    onAddQueue: (MusicTrack) -> Unit,
    onAddPlaylist: (MusicTrack) -> Unit,
    onDownloadOffline: (MusicTrack) -> Unit,
    onOpenAccount: () -> Unit,
) {
    val lib = state.library
    val offlineTracks = remember(lib.offlinePaths, lib.history, lib.likedTracks) {
        val byId = (lib.likedTracks + lib.history + lib.playlists.flatMap { it.tracks }).associateBy { it.videoId }
        lib.offlinePaths.keys.mapNotNull { byId[it] }
    }
    val likedLabel = stringResource(R.string.music_liked_songs)
    val offlineLabel = stringResource(R.string.music_offline_tracks)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!state.account.isSignedIn) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(onClick = onOpenAccount),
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
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LibraryStatCard(
                    icon = Icons.Outlined.Favorite,
                    title = likedLabel,
                    subtitle = "${lib.likedTracks.size}",
                    onClick = { onOpenCollection(likedLabel, lib.likedTracks) },
                    modifier = Modifier.weight(1f),
                )
                LibraryStatCard(
                    icon = Icons.Outlined.DownloadDone,
                    title = offlineLabel,
                    subtitle = "${offlineTracks.size}",
                    onClick = { onOpenCollection(offlineLabel, offlineTracks) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.music_playlists), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                FilledTonalButton(
                    onClick = onNewPlaylist,
                    shape = CircleShape,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("music_new_playlist_button"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.music_new_playlist))
                }
            }
        }

        items(lib.playlists, key = { it.id }) { pl ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable {
                    onOpenCollection(pl.name, pl.tracks)
                },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.LibraryMusic, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(pl.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("${pl.tracks.size} tracks", style = MonoNumericStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete")
                    }
                }
            }
        }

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
        } else if (lib.likedTracks.isEmpty() && lib.playlists.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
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

@Composable
private fun LibraryStatCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.heightIn(min = 82.dp).clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MonoNumericStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HeroFeaturedCard(
    item: MusicBrowseItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var palette by remember(item.thumbnailUrl) { mutableStateOf(ArtworkPalette()) }
    LaunchedEffect(item.thumbnailUrl) {
        palette = MusicArtworkLoader.loadPalette(context.cacheDir, item.thumbnailUrl)
    }
    val gradStart = lerp(palette.dominant, palette.deep, 0.10f)
    val gradEnd = palette.deep

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = gradEnd,
        border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.14f)),
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(gradStart, lerp(gradStart, palette.accent, 0.24f), gradEnd),
                    ),
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                MusicArtwork(
                    url = item.thumbnailUrl,
                    contentDescription = item.title,
                    modifier = Modifier
                        .size(118.dp)
                        .shadow(14.dp, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp)),
                    iconSize = 36.dp,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.kind.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.subtitle.isNotBlank()) {
                        Text(
                            text = item.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .shadow(10.dp, CircleShape)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.music_play_all),
                        tint = gradEnd,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MusicCarouselCard(
    item: MusicBrowseItem,
    onClick: () -> Unit,
) {
    val isArtist = item.kind == MusicItemKind.ARTIST
    Column(
        modifier = Modifier
            .width(152.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(modifier = Modifier.size(152.dp)) {
            MusicArtwork(
                url = item.thumbnailUrl,
                contentDescription = item.title,
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(6.dp, if (isArtist) CircleShape else RoundedCornerShape(16.dp))
                    .clip(if (isArtist) CircleShape else RoundedCornerShape(16.dp)),
                iconSize = 36.dp,
            )
            if (!isArtist) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.62f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (isArtist) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.fillMaxWidth(),
        )
        if (item.subtitle.isNotBlank() && !isArtist) {
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MusicBrowseRow(
    item: MusicBrowseItem,
    onClick: () -> Unit,
    onPlayNext: (MusicTrack) -> Unit,
    onAddQueue: (MusicTrack) -> Unit,
    onAddPlaylist: (MusicTrack) -> Unit,
    onDownloadOffline: (MusicTrack) -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val track = item.track

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MusicArtwork(
            url = item.thumbnailUrl,
            contentDescription = item.title,
            modifier = Modifier
                .size(52.dp)
                .clip(if (item.kind == MusicItemKind.ARTIST) CircleShape else RoundedCornerShape(10.dp)),
            iconSize = 20.dp,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.subtitle.isNotBlank()) {
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (track != null) {
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = "More", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.music_play_next)) },
                        onClick = {
                            menuExpanded = false
                            onPlayNext(track)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.music_add_to_queue)) },
                        onClick = {
                            menuExpanded = false
                            onAddQueue(track)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.music_add_to_playlist)) },
                        onClick = {
                            menuExpanded = false
                            onAddPlaylist(track)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.music_offline_badge)) },
                        onClick = {
                            menuExpanded = false
                            onDownloadOffline(track)
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MusicDetailBottomSheet(
    detail: MusicBrowseDetail,
    isLoading: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onPlayTrack: (MusicTrack) -> Unit,
    onPlayNext: (MusicTrack) -> Unit,
    onAddQueue: (MusicTrack) -> Unit,
    onAddPlaylist: (MusicTrack) -> Unit,
    onDownloadOffline: (MusicTrack) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MusicArtwork(
                    url = detail.thumbnailUrl,
                    contentDescription = detail.title,
                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(14.dp)),
                    iconSize = 28.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(detail.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (detail.subtitle.isNotBlank()) {
                        Text(detail.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close))
                }
            }

            if (detail.tracks.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onPlayAll, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.music_play_all))
                    }
                    FilledTonalButton(onClick = onShuffle, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.music_shuffle))
                    }
                }
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (error != null) {
                Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(detail.tracks, key = { it.videoId }) { track ->
                        MusicBrowseRow(
                            item = MusicBrowseItem(
                                id = track.videoId,
                                title = track.title,
                                subtitle = listOfNotNull(track.artist.takeIf { it.isNotBlank() }, track.durationText).joinToString(" · "),
                                thumbnailUrl = track.thumbnailUrl,
                                kind = MusicItemKind.SONG,
                                track = track,
                            ),
                            onClick = { onPlayTrack(track) },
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
}
