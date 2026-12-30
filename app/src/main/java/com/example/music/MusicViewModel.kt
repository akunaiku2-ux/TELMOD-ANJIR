/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * ViewModel pusat klien Musik Vaultline: nyambungin InnerTubeClient, LyricsClient, MusicLibraryStore, MusicAuthManager terenkripsi Android Keystore, ExoPlayer, serta fallback WebView audio bridge ke StateFlow MusicUiState lengkap sama sinkronisasi like, radio tuning, memori FX per lagu, dan sleep timer.
 */

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

class MusicViewModel(app: Application) : AndroidViewModel(app) {
    private val innerTube = InnerTubeClient()
    private val lyricsClient = LyricsClient()
    private val store = MusicLibraryStore(app.filesDir)
    val authManager = MusicAuthManager(app.applicationContext)

    private val _state = MutableStateFlow(MusicUiState())
    val state: StateFlow<MusicUiState> = _state.asStateFlow()

    private var positionJob: Job? = null
    private var sleepJob: Job? = null
    private var suggestionsJob: Job? = null
    private var playJob: Job? = null
    private var lyricsJob: Job? = null
    private var radioJob: Job? = null

    private val engine: MusicPlaybackEngine = MusicPlaybackEngine(
        context = app.applicationContext,
        callback = object : MusicPlayerCallback {
            override fun onStateChanged(isPlaying: Boolean, isBuffering: Boolean) {
                if (_state.value.useWebViewFallback) return
                _state.update {
                    it.copy(
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        durationMs = if (engine.durationMs() > 0L) engine.durationMs() else it.durationMs,
                    )
                }
            }

            override fun onTrackEnded() {
                if (!_state.value.useWebViewFallback) handleTrackEnded()
            }

            override fun onError(message: String) {
                if (_state.value.useWebViewFallback) return
                _state.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        playbackError = message,
                        isBotCheckError = message.contains("bot", ignoreCase = true) ||
                            message.contains("403", ignoreCase = true),
                    )
                }
            }

            override fun onAudioSessionReady(bandFreqsHz: List<Int>) {
                if (bandFreqsHz.isNotEmpty()) {
                    _state.update { it.copy(eqBandFreqsHz = bandFreqsHz) }
                }
            }
        },
    )

    init {
        viewModelScope.launch {
            val loadedLib = store.load()
            _state.update { it.copy(library = loadedLib) }
            val session = authManager.loadSession()
            if (session != null) {
                innerTube.authSession = session
                _state.update {
                    it.copy(
                        account = MusicAccountState(
                            isSignedIn = true,
                            displayName = session.accountName,
                            handle = session.accountHandle,
                            avatarUrl = session.avatarUrl,
                        ),
                    )
                }
                refreshAccountProfile()
            }
            loadHome()
        }
        startPositionTicker()
    }

    private fun refreshAccountProfile() {
        viewModelScope.launch {
            val profile = runCatching { innerTube.fetchAccountInfo() }.getOrNull() ?: return@launch
            _state.update { it.copy(account = profile) }
            val current = innerTube.authSession ?: return@launch
            authManager.saveSession(
                current.copy(
                    accountName = profile.displayName ?: current.accountName,
                    accountHandle = profile.handle ?: current.accountHandle,
                    avatarUrl = profile.avatarUrl ?: current.avatarUrl,
                ),
            )
        }
    }

    fun openLoginSheet() {
        _state.update { it.copy(showLoginSheet = true, showAccountSheet = false) }
    }

    fun closeLoginSheet() {
        _state.update { it.copy(showLoginSheet = false) }
    }

    fun openAccountSheet() {
        _state.update { it.copy(showAccountSheet = true) }
    }

    fun closeAccountSheet() {
        _state.update { it.copy(showAccountSheet = false) }
    }

    fun onWebViewSessionCaptured(session: MusicAuthSession) {
        viewModelScope.launch {
            innerTube.authSession = session
            authManager.saveSession(session)
            _state.update {
                it.copy(
                    showLoginSheet = false,
                    account = MusicAccountState(isSignedIn = true, displayName = "YouTube Music"),
                    snackMessage = "YouTube Music connected",
                )
            }
            refreshAccountProfile()
            loadHome(_state.value.selectedMoodParams)
            // Automatically retry blocked track after successful login
            if (_state.value.playbackError != null || _state.value.isBotCheckError) {
                retryCurrentTrack()
            }
        }
    }

    fun signOutYouTubeMusic() {
        viewModelScope.launch {
            innerTube.authSession = null
            authManager.clearSession()
            _state.update {
                it.copy(
                    account = MusicAccountState(),
                    showAccountSheet = false,
                    snackMessage = "Signed out from YouTube Music",
                )
            }
            loadHome(null)
        }
    }

    fun activateWebViewPlaybackFallback() {
        val track = _state.value.currentTrack ?: return
        engine.pause()
        _state.update {
            it.copy(
                useWebViewFallback = true,
                playbackError = null,
                isBotCheckError = false,
                isBuffering = true,
                isPlaying = true,
                webViewCommandSeq = it.webViewCommandSeq + 1,
                webViewSeekTargetMs = -1L,
            )
        }
        // Keep radio queue populated even in WebView mode
        if (_state.value.queue.size <= 1) {
            loadRadioFor(track.videoId, _state.value.radioMode)
        }
    }

    fun onWebViewProgress(posMs: Long, durMs: Long, playing: Boolean, buffering: Boolean = false) {
        if (!_state.value.useWebViewFallback) return
        _state.update {
            it.copy(
                positionMs = posMs.coerceAtLeast(0L),
                durationMs = if (durMs > 0L) durMs else it.durationMs,
                isPlaying = playing,
                isBuffering = buffering,
                playbackError = null,
            )
        }
    }

    fun onWebViewStreamIntercepted(url: String, userAgent: String, headers: Map<String, String>) {
        // Keep a note for potential future native handoff; WebView itself is already streaming cleanly.
        val current = _state.value.currentTrack ?: return
        if (current.videoId.isBlank() || !url.startsWith("http")) return
        // If user currently isn't actively playing yet via WebView, we can let WebView continue
        // without interrupting BotGuard/PO token playback.
    }

    fun onWebViewEnded() {
        if (_state.value.useWebViewFallback) handleTrackEnded()
    }

    fun onWebViewError(message: String) {
        if (!_state.value.useWebViewFallback) return
        _state.update {
            it.copy(
                isBuffering = false,
                isPlaying = false,
                playbackError = message,
            )
        }
    }

    private fun handleTrackEnded() {
        if (_state.value.sleepAtEndOfTrack) {
            _state.update { it.copy(sleepAtEndOfTrack = false, isPlaying = false) }
            engine.pause()
            return
        }
        when (_state.value.repeatMode) {
            RepeatMode.ONE -> {
                _state.value.currentTrack?.let { playTrackInternal(it, fetchRadioIfNeeded = false) }
            }
            else -> skipNext()
        }
    }

    private fun startPositionTicker() {
        positionJob?.cancel()
        positionJob = viewModelScope.launch {
            while (isActive) {
                if (!_state.value.useWebViewFallback && (_state.value.isPlaying || _state.value.isBuffering)) {
                    val pos = engine.currentPositionMs()
                    val dur = engine.durationMs()
                    _state.update {
                        it.copy(
                            positionMs = pos,
                            durationMs = if (dur > 0L) dur else it.durationMs,
                        )
                    }
                }
                delay(350L)
            }
        }
    }

    fun selectSubTab(tab: MusicSubTab) {
        _state.update { it.copy(activeSubTab = tab) }
        if (tab == MusicSubTab.EXPLORE && _state.value.exploreShelves.isEmpty() && !_state.value.isLoadingExplore) {
            loadExplore()
        }
    }

    fun loadHome(moodParams: String? = null) {
        viewModelScope.launch {
            _state.update { it.copy(isLoadingHome = true, homeError = null, selectedMoodParams = moodParams) }
            runCatching { innerTube.fetchHome(moodParams) }
                .onSuccess { res ->
                    _state.update {
                        it.copy(
                            isLoadingHome = false,
                            homeMoods = if (moodParams == null && res.moods.isNotEmpty()) res.moods else it.homeMoods,
                            homeShelves = res.shelves,
                            homeError = null,
                        )
                    }
                }
                .onFailure { err ->
                    _state.update { it.copy(isLoadingHome = false, homeError = err.message ?: "Failed to load home") }
                }
        }
    }

    fun loadExplore() {
        viewModelScope.launch {
            _state.update { it.copy(isLoadingExplore = true, exploreError = null) }
            runCatching { innerTube.fetchExplore() }
                .onSuccess { shelves ->
                    _state.update { it.copy(isLoadingExplore = false, exploreShelves = shelves, exploreError = null) }
                }
                .onFailure { err ->
                    _state.update { it.copy(isLoadingExplore = false, exploreError = err.message ?: "Failed to load explore") }
                }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _state.update { it.copy(searchQuery = query) }
        suggestionsJob?.cancel()
        if (query.isBlank()) {
            _state.update { it.copy(searchSuggestions = emptyList(), searchResults = emptyList(), searchError = null) }
            return
        }
        suggestionsJob = viewModelScope.launch {
            delay(280L)
            val sug = runCatching { innerTube.fetchSearchSuggestions(query) }.getOrDefault(emptyList())
            _state.update { it.copy(searchSuggestions = sug) }
        }
    }

    fun submitSearch(query: String = _state.value.searchQuery, filter: MusicSearchFilter = _state.value.searchFilter) {
        val q = query.trim()
        if (q.isEmpty()) return
        _state.update {
            it.copy(
                searchQuery = q,
                searchFilter = filter,
                searchSuggestions = emptyList(),
                isSearching = true,
                searchError = null,
            )
        }
        viewModelScope.launch {
            runCatching { innerTube.search(q, filter) }
                .onSuccess { items ->
                    _state.update { it.copy(isSearching = false, searchResults = items, searchError = null) }
                }
                .onFailure { err ->
                    _state.update { it.copy(isSearching = false, searchError = err.message ?: "Search failed") }
                }
        }
    }

    fun selectSearchFilter(filter: MusicSearchFilter) {
        _state.update { it.copy(searchFilter = filter) }
        if (_state.value.searchQuery.isNotBlank()) submitSearch(_state.value.searchQuery, filter)
    }

    fun openBrowseItem(item: MusicBrowseItem) {
        if (item.track != null && (item.kind == MusicItemKind.SONG || item.kind == MusicItemKind.VIDEO)) {
            playTrack(item.track, startRadio = true)
            return
        }
        viewModelScope.launch {
            _state.update {
                it.copy(
                    isLoadingDetail = true,
                    detailError = null,
                    activeDetail = MusicBrowseDetail(
                        browseId = item.id,
                        title = item.title,
                        subtitle = item.subtitle,
                        thumbnailUrl = item.thumbnailUrl,
                        kind = item.kind,
                    ),
                )
            }
            runCatching { innerTube.fetchBrowseDetail(item.id, item.kind) }
                .onSuccess { detail ->
                    _state.update { it.copy(isLoadingDetail = false, activeDetail = detail, detailError = null) }
                }
                .onFailure { err ->
                    _state.update { it.copy(isLoadingDetail = false, detailError = err.message ?: "Failed to load") }
                }
        }
    }

    fun dismissDetail() {
        _state.update { it.copy(activeDetail = null, detailError = null, isLoadingDetail = false) }
    }

    fun playTrack(track: MusicTrack, queueContext: List<MusicTrack>? = null, startRadio: Boolean = queueContext == null) {
        val nextQueue = when {
            !queueContext.isNullOrEmpty() -> queueContext
            else -> listOf(track)
        }
        val idx = nextQueue.indexOfFirst { it.videoId == track.videoId }.coerceAtLeast(0)
        _state.update {
            it.copy(
                queue = nextQueue,
                queueIndex = idx,
                isNowPlayingOpen = true,
                playbackError = null,
                isBotCheckError = false,
            )
        }
        playTrackInternal(track, fetchRadioIfNeeded = startRadio)
    }

    fun playQueueAt(index: Int) {
        val q = _state.value.queue
        val track = q.getOrNull(index) ?: return
        _state.update { it.copy(queueIndex = index, playbackError = null, isBotCheckError = false) }
        playTrackInternal(track, fetchRadioIfNeeded = false)
    }

    fun playNextInQueue(track: MusicTrack) {
        val current = _state.value.queue.toMutableList()
        val insertIdx = (_state.value.queueIndex + 1).coerceIn(0, current.size)
        current.add(insertIdx, track)
        _state.update { it.copy(queue = current, snackMessage = "Added to play next") }
    }

    fun addToQueue(track: MusicTrack) {
        val current = _state.value.queue.toMutableList()
        current.add(track)
        _state.update { it.copy(queue = current, snackMessage = "Added to queue") }
    }

    fun removeFromQueue(index: Int) {
        val q = _state.value.queue.toMutableList()
        if (index !in q.indices || index == _state.value.queueIndex) return
        q.removeAt(index)
        val newIdx = if (index < _state.value.queueIndex) _state.value.queueIndex - 1 else _state.value.queueIndex
        _state.update { it.copy(queue = q, queueIndex = newIdx) }
    }

    private fun playTrackInternal(track: MusicTrack, fetchRadioIfNeeded: Boolean) {
        playJob?.cancel()
        val remembered = _state.value.library.trackFx[track.videoId]
        if (remembered != null) {
            engine.applyFxPreset(remembered.fxPreset)
            engine.applyEqualizer(_state.value.eqEnabled, remembered.eqPreset.gainsDb, remembered.eqPreset.bassStrength)
        }

        _state.update {
            it.copy(
                currentTrack = track,
                isBuffering = true,
                isPlaying = false,
                useWebViewFallback = false,
                positionMs = 0L,
                durationMs = track.durationMs,
                playbackError = null,
                isBotCheckError = false,
                lyrics = emptyList(),
                plainLyrics = null,
                fxPreset = remembered?.fxPreset ?: it.fxPreset,
                eqPreset = remembered?.eqPreset ?: it.eqPreset,
                eqBandLevels = remembered?.eqPreset?.gainsDb ?: it.eqBandLevels,
                bassBoostStrength = remembered?.eqPreset?.bassStrength ?: it.bassBoostStrength,
            )
        }

        recordHistoryAndPlayCount(track)
        loadLyricsFor(track)
        if (fetchRadioIfNeeded) {
            loadRadioFor(track.videoId, _state.value.radioMode)
        }

        playJob = viewModelScope.launch {
            val offlinePath = _state.value.library.offlinePaths[track.videoId]
            val localFile = offlinePath?.let { File(it) }?.takeIf { it.exists() && it.length() > 1024L }
            if (localFile != null) {
                engine.playLocal(localFile)
                return@launch
            }
            runCatching { innerTube.resolveAudioStream(track.videoId) }
                .onSuccess { stream ->
                    if (_state.value.currentTrack?.videoId == track.videoId) {
                        if (stream.durationMs > 0L && _state.value.durationMs <= 0L) {
                            _state.update { it.copy(durationMs = stream.durationMs) }
                        }
                        engine.playRemote(stream.url, stream.userAgent, stream.headers)
                    }
                }
                .onFailure { err ->
                    if (_state.value.currentTrack?.videoId != track.videoId) return@onFailure
                    val isBot = err is BotCheckException ||
                        err.message.orEmpty().contains("bot", ignoreCase = true) ||
                        err.message.orEmpty().contains("sign in", ignoreCase = true) ||
                        err.message.orEmpty().contains("403", ignoreCase = true) ||
                        err.message.orEmpty().contains("LOGIN_REQUIRED", ignoreCase = true)
                    // Seamlessly hand off to the signed-in Chromium WebView audio engine
                    // instead of dead-ending on a giant blocking error banner!
                    if (isBot || _state.value.account.isSignedIn) {
                        activateWebViewPlaybackFallback()
                    } else {
                        _state.update {
                            it.copy(
                                isBuffering = false,
                                isPlaying = false,
                                playbackError = err.message ?: "Stream unavailable",
                                isBotCheckError = isBot,
                            )
                        }
                    }
                }
        }
    }

    fun retryCurrentTrack() {
        _state.value.currentTrack?.let { playTrackInternal(it, fetchRadioIfNeeded = false) }
    }

    private fun loadLyricsFor(track: MusicTrack) {
        lyricsJob?.cancel()
        lyricsJob = viewModelScope.launch {
            _state.update { it.copy(isLoadingLyrics = true, lyrics = emptyList(), plainLyrics = null) }
            val res = runCatching { lyricsClient.fetchLyrics(track, innerTube) }.getOrDefault(LyricsResult())
            if (_state.value.currentTrack?.videoId == track.videoId) {
                _state.update {
                    it.copy(
                        isLoadingLyrics = false,
                        lyrics = res.synced,
                        plainLyrics = res.plain,
                    )
                }
            }
        }
    }

    fun setRadioMode(mode: RadioMode) {
        _state.update { it.copy(radioMode = mode) }
        _state.value.currentTrack?.let { loadRadioFor(it.videoId, mode) }
    }

    private fun loadRadioFor(videoId: String, mode: RadioMode) {
        radioJob?.cancel()
        radioJob = viewModelScope.launch {
            _state.update { it.copy(isLoadingRadio = true) }
            val items = runCatching { innerTube.fetchRadioQueue(videoId, mode) }.getOrDefault(emptyList())
            val current = _state.value.currentTrack
            if (current?.videoId == videoId && items.isNotEmpty()) {
                val merged = listOf(current) + items.filter { it.videoId != videoId }
                _state.update { it.copy(queue = merged, queueIndex = 0, isLoadingRadio = false) }
            } else {
                _state.update { it.copy(isLoadingRadio = false) }
            }
        }
    }

    fun togglePlayPause() {
        if (_state.value.currentTrack == null) return
        if (_state.value.useWebViewFallback) {
            _state.update {
                it.copy(
                    isPlaying = !it.isPlaying,
                    webViewCommandSeq = it.webViewCommandSeq + 1,
                )
            }
            return
        }
        if (_state.value.playbackError != null) {
            retryCurrentTrack()
            return
        }
        engine.togglePlayPause()
    }

    fun seekTo(positionMs: Long) {
        if (_state.value.useWebViewFallback) {
            _state.update {
                it.copy(
                    positionMs = positionMs,
                    webViewSeekTargetMs = positionMs,
                    webViewCommandSeq = it.webViewCommandSeq + 1,
                )
            }
            return
        }
        engine.seekTo(positionMs)
        _state.update { it.copy(positionMs = positionMs) }
    }

    fun skipNext() {
        val q = _state.value.queue
        if (q.isEmpty()) return
        val nextIdx = if (_state.value.shuffleEnabled && q.size > 1) {
            q.indices.filter { it != _state.value.queueIndex }.random()
        } else {
            val candidate = _state.value.queueIndex + 1
            if (candidate < q.size) candidate
            else if (_state.value.repeatMode == RepeatMode.ALL) 0
            else return
        }
        playQueueAt(nextIdx)
    }

    fun skipPrevious() {
        val curPos = if (_state.value.useWebViewFallback) _state.value.positionMs else engine.currentPositionMs()
        if (curPos > 4000L) {
            seekTo(0L)
            return
        }
        val q = _state.value.queue
        if (q.isEmpty()) return
        val prevIdx = (_state.value.queueIndex - 1).coerceAtLeast(0)
        playQueueAt(prevIdx)
    }

    fun toggleShuffle() {
        _state.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeatMode() {
        val next = when (_state.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        _state.update { it.copy(repeatMode = next) }
    }

    fun setNowPlayingOpen(open: Boolean) {
        _state.update { it.copy(isNowPlayingOpen = open) }
    }

    fun setNowPlayingTab(tab: NowPlayingTab) {
        _state.update { it.copy(nowPlayingTab = tab) }
    }

    fun setFxPreset(preset: AudioFxPreset) {
        engine.applyFxPreset(preset)
        _state.update { it.copy(fxPreset = preset) }
        saveCurrentTrackFx()
    }

    fun setEqEnabled(enabled: Boolean) {
        val s = _state.value
        engine.applyEqualizer(enabled, s.eqBandLevels, s.bassBoostStrength)
        _state.update { it.copy(eqEnabled = enabled) }
    }

    fun setEqPreset(preset: EqPreset) {
        engine.applyEqualizer(true, preset.gainsDb, preset.bassStrength)
        _state.update {
            it.copy(
                eqEnabled = true,
                eqPreset = preset,
                eqBandLevels = preset.gainsDb,
                bassBoostStrength = preset.bassStrength,
            )
        }
        saveCurrentTrackFx()
    }

    fun setEqBandLevel(bandIndex: Int, gainDb: Int) {
        val levels = _state.value.eqBandLevels.toMutableList()
        if (bandIndex !in levels.indices) return
        levels[bandIndex] = gainDb.coerceIn(-12, 12)
        engine.applyEqualizer(_state.value.eqEnabled, levels, _state.value.bassBoostStrength)
        _state.update { it.copy(eqBandLevels = levels) }
    }

    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        engine.applyEqualizer(_state.value.eqEnabled, _state.value.eqBandLevels, clamped)
        _state.update { it.copy(bassBoostStrength = clamped) }
    }

    private fun saveCurrentTrackFx() {
        val vid = _state.value.currentTrack?.videoId ?: return
        val mem = TrackFxMemory(fxPreset = _state.value.fxPreset, eqPreset = _state.value.eqPreset)
        updateLibrary { lib ->
            lib.copy(trackFx = lib.trackFx + (vid to mem))
        }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingMs = 0L, sleepAtEndOfTrack = false) }
            return
        }
        var remaining = minutes * 60_000L
        _state.update { it.copy(sleepTimerRemainingMs = remaining, sleepAtEndOfTrack = false) }
        sleepJob = viewModelScope.launch {
            while (remaining > 0L) {
                delay(1000L)
                remaining -= 1000L
                _state.update { it.copy(sleepTimerRemainingMs = remaining.coerceAtLeast(0L)) }
            }
            if (_state.value.useWebViewFallback) {
                _state.update { it.copy(isPlaying = false, webViewCommandSeq = it.webViewCommandSeq + 1, sleepTimerRemainingMs = 0L) }
            } else {
                engine.pause()
                _state.update { it.copy(isPlaying = false, sleepTimerRemainingMs = 0L) }
            }
        }
    }

    fun setSleepAtEndOfTrack() {
        sleepJob?.cancel()
        _state.update { it.copy(sleepTimerRemainingMs = 0L, sleepAtEndOfTrack = true) }
    }

    fun toggleLike(track: MusicTrack) {
        val willLike = _state.value.library.likedTracks.none { it.videoId == track.videoId }
        updateLibrary { lib ->
            val next = if (!willLike) lib.likedTracks.filterNot { it.videoId == track.videoId } else listOf(track) + lib.likedTracks
            lib.copy(likedTracks = next)
        }
        if (_state.value.account.isSignedIn) {
            viewModelScope.launch { innerTube.setLikeStatus(track.videoId, willLike) }
        }
    }

    fun createPlaylist(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val playlist = MusicPlaylist(id = UUID.randomUUID().toString(), name = clean)
        updateLibrary { lib -> lib.copy(playlists = listOf(playlist) + lib.playlists) }
    }

    fun createPlaylistAndAddTrack(name: String, track: MusicTrack) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val playlist = MusicPlaylist(
            id = UUID.randomUUID().toString(),
            name = clean,
            tracks = listOf(track),
        )
        updateLibrary { lib -> lib.copy(playlists = listOf(playlist) + lib.playlists) }
        _state.update { it.copy(snackMessage = "Added to $clean") }
    }

    fun deletePlaylist(playlistId: String) {
        updateLibrary { lib -> lib.copy(playlists = lib.playlists.filterNot { it.id == playlistId }) }
    }

    fun addTrackToPlaylist(playlistId: String, track: MusicTrack) {
        updateLibrary { lib ->
            val updated = lib.playlists.map { p ->
                if (p.id == playlistId && p.tracks.none { it.videoId == track.videoId }) {
                    p.copy(tracks = p.tracks + track)
                } else {
                    p
                }
            }
            lib.copy(playlists = updated)
        }
        _state.update { it.copy(snackMessage = "Added to playlist") }
    }

    fun removeTrackFromPlaylist(playlistId: String, videoId: String) {
        updateLibrary { lib ->
            val updated = lib.playlists.map { p ->
                if (p.id == playlistId) p.copy(tracks = p.tracks.filterNot { it.videoId == videoId }) else p
            }
            lib.copy(playlists = updated)
        }
    }

    fun downloadTrackOffline(track: MusicTrack) {
        if (track.videoId in _state.value.downloadingIds) return
        if (_state.value.library.offlinePaths.containsKey(track.videoId)) {
            val path = _state.value.library.offlinePaths[track.videoId]
            if (path != null) runCatching { File(path).delete() }
            updateLibrary { lib -> lib.copy(offlinePaths = lib.offlinePaths - track.videoId) }
            return
        }
        _state.update { it.copy(downloadingIds = it.downloadingIds + track.videoId) }
        viewModelScope.launch {
            runCatching {
                val stream = innerTube.resolveAudioStream(track.videoId)
                val target = store.offlineFileFor(track.videoId)
                engine.downloadToFile(stream.url, stream.userAgent, target, stream.headers).getOrThrow()
            }.onSuccess { file ->
                updateLibrary { lib ->
                    val history = if (lib.history.none { it.videoId == track.videoId }) listOf(track) + lib.history else lib.history
                    lib.copy(offlinePaths = lib.offlinePaths + (track.videoId to file.absolutePath), history = history)
                }
                _state.update { it.copy(downloadingIds = it.downloadingIds - track.videoId, snackMessage = "Saved offline") }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        downloadingIds = it.downloadingIds - track.videoId,
                        snackMessage = err.message ?: "Offline download failed",
                    )
                }
            }
        }
    }

    fun consumeSnackMessage() {
        _state.update { it.copy(snackMessage = null) }
    }

    private fun recordHistoryAndPlayCount(track: MusicTrack) {
        updateLibrary { lib ->
            val nextHistory = (listOf(track) + lib.history.filterNot { it.videoId == track.videoId }).take(80)
            val nextCounts = lib.playCounts.toMutableMap()
            nextCounts[track.videoId] = (nextCounts[track.videoId] ?: 0) + 1
            lib.copy(history = nextHistory, playCounts = nextCounts)
        }
    }

    private fun updateLibrary(transform: (MusicLibrarySnapshot) -> MusicLibrarySnapshot) {
        val next = transform(_state.value.library)
        _state.update { it.copy(library = next) }
        viewModelScope.launch { store.save(next) }
    }

    override fun onCleared() {
        positionJob?.cancel()
        sleepJob?.cancel()
        suggestionsJob?.cancel()
        playJob?.cancel()
        lyricsJob?.cancel()
        radioJob?.cancel()
        engine.release()
        super.onCleared()
    }
}
