/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * ViewModel pusat klien Musik Vaultline 100% native Kotlin adaptasi Aeri × BitChord: nyambungin InnerTubeClient, manajemen multi-akun (tambah/switch/hapus/keluar semua), sinkronisasi dua arah playlist & lagu disukai langsung ke akun YouTube Music, auto-cache stream aktif buat unduhan offline, pemulihan otomatis tombol Play, LyricsClient (ELRC/TTML karaoke), ExoPlayer chunked Range/crossfade/gapless, dan pemindai audio lokal MediaStore.
 */

import android.Manifest
import android.app.Application
import android.content.ContentUris
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

class MusicViewModel(private val app: Application) : AndroidViewModel(app) {
    private val innerTube = InnerTubeClient()
    private val webViewBridge = YtWebViewBridge(app.applicationContext)
    private val lyricsClient = LyricsClient()
    private val store = MusicLibraryStore(app.filesDir)
    val authManager = MusicAuthManager(app.applicationContext)
    private val accountSyncRequests = MusicRequestGeneration()
    private val searchRequests = MusicRequestGeneration()
    private val librarySaveRevision = AtomicLong()

    private val _state = MutableStateFlow(MusicUiState())
    val state: StateFlow<MusicUiState> = _state.asStateFlow()

    private val failedClientsByTrack = mutableMapOf<String, MutableSet<String>>()
    private var activeStreamSource: String? = null

    private var positionJob: Job? = null
    private var sleepJob: Job? = null
    private var suggestionsJob: Job? = null
    private var searchJob: Job? = null
    private var searchMoreJob: Job? = null
    private var playJob: Job? = null
    private var lyricsJob: Job? = null
    private var sponsorJob: Job? = null
    private var radioJob: Job? = null
    private var fxSaveJob: Job? = null
    private var preloadJob: Job? = null
    private var preloadedStreamStats: Pair<String, StreamStats>? = null
    private var lastResolvedStream: Pair<String, ResolvedStream>? = null
    private var lastSkippedSegmentKey: String? = null
    private var lastServiceSyncMs = 0L
    private var lastSessionCapturedAtMs = 0L

    private val transportDelegate = object : MusicTransportDelegate {
        override fun onRemotePlayPause() = togglePlayPause()
        override fun onRemotePlay() {
            if (!_state.value.isPlaying && !_state.value.isBuffering) togglePlayPause()
        }
        override fun onRemotePause() {
            if (_state.value.isPlaying || _state.value.isBuffering) pausePlayback()
        }
        override fun onRemoteNext() = skipNext()
        override fun onRemotePrevious() = skipPrevious()
        override fun onRemoteSeekTo(posMs: Long) = seekTo(posMs)
        override fun onRemoteStop() {
            pausePlayback()
        }
        override fun onRemoteDuckVolume(volume: Float) {
            engine.setVolumeScale(volume)
        }
        override fun onRemoteToggleLike() {
            _state.value.currentTrack?.let(::toggleLike)
        }
        override fun onRemoteToggleShuffle() {
            toggleShuffle()
        }
        override fun onRemoteBluetoothConnected() {
            refreshAudioOutputStatus()
            val s = _state.value
            if (s.library.autoPlayOnBluetooth && s.currentTrack != null && !s.isPlaying && !userManuallyPaused) {
                engine.play()
            }
        }
        override fun onRemoteSystemPause() {
            if (_state.value.isPlaying || _state.value.isBuffering) pausePlayback()
        }
        override fun onRemoteAudioDevicesChanged() {
            refreshAudioOutputStatus()
        }
    }

    private var userManuallyPaused = false
    private var lastRequestedSeekMs: Long? = null
    private val connectivityManager = app.getSystemService(ConnectivityManager::class.java)
    private val audioManager = app.getSystemService(AudioManager::class.java)
    private var networkCallbackRegistered = false

    private fun setAuthSession(session: MusicAuthSession?) {
        accountSyncRequests.invalidate()
        setAuthSession(session)
        _state.update { it.copy(isSyncingAccount = false) }
    }
    private var audioDeviceCallbackRegistered = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = updateWifiStatusLive()
        override fun onLost(network: Network) = updateWifiStatusLive()
        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            val wifi = networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
            if (_state.value.isOnWifi != wifi) {
                _state.update { it.copy(isOnWifi = wifi) }
            }
        }
    }

    private val vmAudioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            refreshAudioOutputStatus()
            val s = _state.value
            if (!s.library.autoPlayOnBluetooth || s.currentTrack == null || s.isPlaying || userManuallyPaused) return
            val hasBt = addedDevices.any { dev ->
                dev.isSink && (
                    dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                        dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                            (dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                                dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
                    )
            }
            if (hasBt && MusicPlaybackBridge.activeServiceInstance == null) {
                engine.play()
            }
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            refreshAudioOutputStatus()
        }
    }

    private fun updateWifiStatusLive() {
        val wifiNow = isOnWifi()
        if (_state.value.isOnWifi != wifiNow) {
            _state.update { it.copy(isOnWifi = wifiNow) }
        }
    }

    private val engine: MusicPlaybackEngine = MusicPlaybackEngine(
        context = app.applicationContext,
        callback = object : MusicPlayerCallback {
            override fun onStateChanged(isPlaying: Boolean, isBuffering: Boolean) {
                val decoder = if (!isBuffering) engine.getAudioDecoderStats() else null
                _state.update {
                    val updatedStats = it.streamStats?.let { st ->
                        if (decoder != null) {
                            st.copy(
                                sampleRateHz = if (decoder.first > 0) decoder.first else st.sampleRateHz,
                                channels = if (decoder.second > 0) decoder.second else st.channels,
                                bitrateKbps = if (decoder.third > 0) decoder.third / 1000 else st.bitrateKbps,
                            )
                        } else {
                            st
                        }
                    }
                    val safeDur = if (engine.hasPlayableMedia()) engine.durationMs() else 0L
                    it.copy(
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        durationMs = if (safeDur > 0L) safeDur else it.durationMs,
                        streamStats = updatedStats,
                    )
                }
                pushMediaServiceSnapshot(force = true)
            }

            override fun onTrackEnded() {
                handleTrackEnded()
            }

            override fun onError(message: String, httpStatusCode: Int?) {
                val cur = _state.value.currentTrack
                val isStreamReject = httpStatusCode in listOf(400, 403, 404, 410, 416, 429) ||
                    message.contains("403", ignoreCase = true) ||
                    message.contains("410", ignoreCase = true) ||
                    message.contains("416", ignoreCase = true) ||
                    message.contains("2004", ignoreCase = true) ||
                    message.contains("Source error", ignoreCase = true) ||
                    message.contains("UnexpectedLoaderException", ignoreCase = true) ||
                    message.contains("expired", ignoreCase = true)
                val isRemote = cur != null && cur.localUri == null && !_state.value.library.offlinePaths.containsKey(cur.videoId)
                if (isRemote && cur != null && isStreamReject) {
                    val failed = failedClientsByTrack.getOrPut(cur.videoId) { linkedSetOf() }
                    activeStreamSource?.takeIf { it.isNotBlank() }?.let { failed.add(it) }
                    if (failed.size < 16) {
                        val resumeAt = engine.currentPositionMs().takeIf { it > 0L }
                            ?: lastRequestedSeekMs
                            ?: _state.value.positionMs
                        playTrackInternal(
                            track = cur,
                            fetchRadioIfNeeded = false,
                            startPositionMs = resumeAt,
                            isFailover = true,
                        )
                        return
                    }
                }
                val errText = message.ifBlank { app.getString(R.string.music_error_playback) }
                val failDiag = buildString {
                    val prev = _state.value.lastDiagnostics
                    if (!prev.isNullOrBlank()) appendLine(prev)
                    append("ExoPlayer: $errText")
                    if (httpStatusCode != null) append(" (HTTP $httpStatusCode)")
                }
                _state.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        playbackError = errText,
                        isBotCheckError = message.contains("bot", ignoreCase = true) ||
                            message.contains("sign in", ignoreCase = true) ||
                            message.contains("LOGIN_REQUIRED", ignoreCase = true) ||
                            (httpStatusCode == 403 && !_state.value.account.isSignedIn),
                        lastDiagnostics = failDiag,
                        streamStats = it.streamStats?.copy(diagnostics = failDiag),
                    )
                }
                if (cur != null && lastResolvedStream?.first == cur.videoId) {
                    lastResolvedStream = null
                }
                pushMediaServiceSnapshot(force = true)
            }

            override fun onAudioSessionReady(bandFreqsHz: List<Int>) {
                val outStatus = engine.getOutputStatus()
                _state.update {
                    it.copy(
                        eqBandFreqsHz = if (bandFreqsHz.isNotEmpty()) bandFreqsHz else it.eqBandFreqsHz,
                        audioOutputInfo = outStatus.readout,
                        isUsbDacConnected = outStatus.usbDevice != null,
                    )
                }
            }
        },
    )

    init {
        innerTube.attachWebViewBridge(webViewBridge)
        MusicPlaybackBridge.delegate = transportDelegate
        runCatching {
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager?.registerNetworkCallback(req, networkCallback)
            networkCallbackRegistered = true
        }
        runCatching {
            audioManager?.registerAudioDeviceCallback(vmAudioDeviceCallback, null)
            audioDeviceCallbackRegistered = true
        }
        viewModelScope.launch {
            val loadedLib = store.load()
            applyLibraryConfigToClients(loadedLib)
            val totalOfflineBytes = store.cleanupOrphanedParts()
            val artBytes = withContext(Dispatchers.IO) { MusicArtworkLoader.getDiskCacheBytes(app.cacheDir) }
            val lyricsBytes = withContext(Dispatchers.IO) { lyricsClient.getCacheBytes(app.cacheDir) }
            val tempBytes = withContext(Dispatchers.IO) { store.tempPartsBytes() }
            engine.setCrossfadeSeconds(loadedLib.crossfadeSec)
            engine.setNormalizeVolume(loadedLib.normalizeVolumeEnabled)
            engine.setDisableLoudnessOnSpeaker(loadedLib.disableLoudnessOnSpeaker)
            engine.setSkipSilence(loadedLib.skipSilenceEnabled)
            engine.setOutputPrecisionFloat(loadedLib.outputPrecisionFloat)
            engine.setSmartTrackBuffering(loadedLib.smartTrackBuffering)
            engine.setPreferUsbDac(loadedLib.preferUsbDac)
            engine.setFadeOutBeforePause(loadedLib.fadeOutBeforePause)
            engine.setSpatialAudio(loadedLib.spatialAudioEnabled)
            engine.setStereoBalance(loadedLib.stereoBalance)
            engine.applyEqualizer(loadedLib.eqEnabled, loadedLib.eqBandLevels, loadedLib.bassBoostStrength)
            val outStatus = engine.getOutputStatus()
            val wifiNow = isOnWifi()
            _state.update {
                it.copy(
                    library = loadedLib,
                    offlineStorageBytes = totalOfflineBytes,
                    artworkCacheBytes = artBytes,
                    lyricsCacheBytes = lyricsBytes,
                    tempCacheBytes = tempBytes,
                    eqEnabled = loadedLib.eqEnabled,
                    eqPreset = loadedLib.eqPreset,
                    eqBandLevels = loadedLib.eqBandLevels,
                    bassBoostStrength = loadedLib.bassBoostStrength,
                    stereoBalance = loadedLib.stereoBalance,
                    spatialAudioEnabled = loadedLib.spatialAudioEnabled,
                    audioOutputInfo = outStatus.readout,
                    isUsbDacConnected = outStatus.usbDevice != null,
                    isOnWifi = wifiNow,
                )
            }
            if (loadedLib.autoLoadLocalAudio && hasLocalAudioPermission()) {
                scanLocalDeviceAudio()
            }
            val accountStore = authManager.loadAccountStore()
            val session = accountStore.activeSession
            if (session != null) {
                innerTube.authSession = session
                innerTube.syncVisitorData(session.visitorData)
                launch { authManager.restoreCookiesToWebViewIfMissing(session) }
                _state.update {
                    it.copy(
                        account = MusicAccountState(
                            isSignedIn = true,
                            displayName = session.accountName,
                            handle = session.accountHandle,
                            avatarUrl = session.avatarUrl,
                        ),
                        savedAccounts = accountStore.toSavedSummaries(),
                        activeAccountId = session.resolvedId(),
                    )
                }
                refreshAccountProfile()
                syncAccountLibrary(silent = true, force = true)
            } else {
                // Non-blocking cold-start browseVisitorData bootstrap (Aeri × BitChord pattern)
                launch { innerTube.ensureVisitorData() }
            }
            loadHome()
        }
        startPositionTicker()
    }

    private fun refreshAccountProfile() {
        viewModelScope.launch {
            refreshAccountProfileNow()
        }
    }

    private suspend fun refreshAccountProfileNow() {
        when (val res = runCatching { innerTube.fetchAccountInfoResult() }.getOrElse { AccountMenuResult.NetworkUnavailable() }) {
            is AccountMenuResult.Valid -> {
                val profile = res.account
                val current = innerTube.authSession
                if (current == null) {
                    _state.update { it.copy(account = profile) }
                    return
                }
                val oldId = current.resolvedId()
                val updatedRaw = current.copy(
                    accountName = profile.displayName ?: current.accountName,
                    accountHandle = profile.handle ?: current.accountHandle,
                    avatarUrl = profile.avatarUrl ?: current.avatarUrl,
                    visitorData = innerTube.visitorData ?: current.visitorData,
                )
                val updatedId = updatedRaw.canonicalIdentityKey() ?: oldId
                val updated = updatedRaw.copy(id = updatedId)
                setAuthSession(updated)
                val (_, nextStore) = authManager.upsertSession(
                    session = updated,
                    setActive = true,
                    replaceAccountId = oldId,
                )
                _state.update {
                    it.copy(
                        account = profile,
                        savedAccounts = nextStore.toSavedSummaries(),
                        activeAccountId = nextStore.activeAccountId,
                    )
                }
            }
            AccountMenuResult.SessionExpired -> {
                val capturedRecently = lastSessionCapturedAtMs > 0L &&
                    (System.currentTimeMillis() - lastSessionCapturedAtMs) < 10_000L
                if (capturedRecently) {
                    // Guard against transient 401/403 immediately after WebView sign-in redirect
                    return
                }
                lastSessionCapturedAtMs = 0L
                val expiredId = innerTube.authSession?.resolvedId()
                val nextStore = if (expiredId != null) {
                    authManager.removeAccount(expiredId)
                } else {
                    authManager.clearSession()
                    MusicAccountStoreState()
                }
                val fallback = nextStore.activeSession
                setAuthSession(fallback)
                innerTube.syncVisitorData(fallback?.visitorData)
                failedClientsByTrack.clear()
                activeStreamSource = null
                lastResolvedStream = null
                updateLibrary { lib ->
                    lib.copy(
                        likedTracks = lib.likedTracks.filter { it.localUri != null },
                        syncedAccountPlaylists = emptyList(),
                        syncedAlbums = emptyList(),
                        syncedArtists = emptyList(),
                        syncedHistory = emptyList(),
                    )
                }
                _state.update {
                    it.copy(
                        account = if (fallback != null) {
                            MusicAccountState(
                                isSignedIn = true,
                                displayName = fallback.accountName,
                                handle = fallback.accountHandle,
                                avatarUrl = fallback.avatarUrl,
                            )
                        } else {
                            MusicAccountState()
                        },
                        savedAccounts = nextStore.toSavedSummaries(),
                        activeAccountId = nextStore.activeAccountId,
                        snackMessage = app.getString(R.string.music_session_expired),
                    )
                }
                if (fallback != null) {
                    syncAccountLibrary(silent = true, force = true)
                }
            }
            is AccountMenuResult.NetworkUnavailable -> {
                // Keep cached encrypted session when offline or experiencing transient network failure
            }
        }
    }

    fun openLoginSheet() {
        _state.update {
            it.copy(
                showLoginSheet = true,
                loginForAccountSwitch = false,
                loginForAddAccount = false,
                showAccountSheet = false,
            )
        }
    }

    fun openAccountSwitchSheet() {
        _state.update {
            it.copy(
                showLoginSheet = true,
                loginForAccountSwitch = true,
                loginForAddAccount = false,
                showAccountSheet = false,
            )
        }
    }

    fun openAddAccountLogin() {
        _state.update {
            it.copy(
                showLoginSheet = true,
                loginForAccountSwitch = false,
                loginForAddAccount = true,
                showAccountSheet = false,
            )
        }
    }

    fun closeLoginSheet() {
        _state.update {
            it.copy(
                showLoginSheet = false,
                loginForAccountSwitch = false,
                loginForAddAccount = false,
            )
        }
    }

    fun openAccountSheet() {
        _state.update { it.copy(showAccountSheet = true) }
    }

    fun closeAccountSheet() {
        _state.update { it.copy(showAccountSheet = false) }
    }

    fun setStatsSheetOpen(open: Boolean) {
        _state.update { it.copy(showStatsSheet = open) }
    }

    fun setStreamStatsSheetOpen(open: Boolean) {
        _state.update { it.copy(showStreamStatsSheet = open) }
    }

    fun onWebViewSessionCaptured(session: MusicAuthSession) {
        viewModelScope.launch {
            val wasAddFlow = _state.value.loginForAddAccount
            val prevActiveId = innerTube.authSession?.resolvedId()
            lastSessionCapturedAtMs = System.currentTimeMillis()
            val (saved, nextStore) = authManager.upsertSession(
                session = session,
                setActive = true,
                replaceAccountId = if (wasAddFlow) null else prevActiveId,
            )
            val activeSession = nextStore.activeSession ?: session
            setAuthSession(activeSession)
            innerTube.syncVisitorData(activeSession.visitorData)
            failedClientsByTrack.clear()
            activeStreamSource = null
            lastResolvedStream = null
            val switchedAccount = wasAddFlow || (prevActiveId != null && prevActiveId != activeSession.resolvedId())
            if (switchedAccount) {
                updateLibrary { lib ->
                    lib.copy(
                        likedTracks = lib.likedTracks.filter { it.localUri != null },
                        syncedAccountPlaylists = emptyList(),
                        syncedAlbums = emptyList(),
                        syncedArtists = emptyList(),
                        syncedHistory = emptyList(),
                    )
                }
            }
            _state.update {
                it.copy(
                    showLoginSheet = false,
                    loginForAccountSwitch = false,
                    loginForAddAccount = false,
                    account = MusicAccountState(
                        isSignedIn = true,
                        displayName = activeSession.accountName ?: "YouTube Music",
                        handle = activeSession.accountHandle,
                        avatarUrl = activeSession.avatarUrl,
                    ),
                    savedAccounts = nextStore.toSavedSummaries(),
                    activeAccountId = nextStore.activeAccountId,
                    snackMessage = app.getString(
                        if (saved) R.string.music_sign_in_done else R.string.music_sign_in_save_failed,
                    ),
                )
            }
            // Hydrate account profile/visitorData/dataSyncId before syncing library and home
            refreshAccountProfileNow()
            syncAccountLibrary(silent = true, force = true)
            loadHome(_state.value.selectedMoodParams)
            if (_state.value.playbackError != null || _state.value.isBotCheckError) {
                retryCurrentTrack()
            }
        }
    }

    fun switchAccount(accountId: String) {
        viewModelScope.launch {
            val nextStore = authManager.switchToAccount(accountId)
            val target = nextStore.activeSession ?: return@launch
            lastSessionCapturedAtMs = System.currentTimeMillis()
            setAuthSession(target)
            innerTube.syncVisitorData(target.visitorData)
            authManager.restoreCookiesToWebViewForce(target)
            failedClientsByTrack.clear()
            activeStreamSource = null
            lastResolvedStream = null
            updateLibrary { lib ->
                lib.copy(
                    likedTracks = lib.likedTracks.filter { it.localUri != null },
                    syncedAccountPlaylists = emptyList(),
                    syncedAlbums = emptyList(),
                    syncedArtists = emptyList(),
                    syncedHistory = emptyList(),
                )
            }
            val label = target.accountName ?: target.accountHandle ?: "YouTube Music"
            _state.update {
                it.copy(
                    showAccountSheet = false,
                    activeDetail = null,
                    account = MusicAccountState(
                        isSignedIn = true,
                        displayName = target.accountName ?: "YouTube Music",
                        handle = target.accountHandle,
                        avatarUrl = target.avatarUrl,
                    ),
                    savedAccounts = nextStore.toSavedSummaries(),
                    activeAccountId = nextStore.activeAccountId,
                    snackMessage = app.getString(R.string.music_switch_account_done, label),
                )
            }
            refreshAccountProfileNow()
            syncAccountLibrary(silent = true, force = true)
            loadHome(null)
        }
    }

    fun removeAccount(accountId: String) {
        viewModelScope.launch {
            val wasActive = _state.value.activeAccountId == accountId
            val nextStore = authManager.removeAccount(accountId)
            val nextActive = nextStore.activeSession
            if (wasActive) {
                lastSessionCapturedAtMs = 0L
                setAuthSession(nextActive)
                innerTube.syncVisitorData(nextActive?.visitorData)
                failedClientsByTrack.clear()
                activeStreamSource = null
                lastResolvedStream = null
                updateLibrary { lib ->
                    lib.copy(
                        likedTracks = lib.likedTracks.filter { it.localUri != null },
                        syncedAccountPlaylists = emptyList(),
                        syncedAlbums = emptyList(),
                        syncedArtists = emptyList(),
                        syncedHistory = emptyList(),
                    )
                }
            }
            _state.update {
                it.copy(
                    account = if (nextActive != null) {
                        MusicAccountState(
                            isSignedIn = true,
                            displayName = nextActive.accountName ?: "YouTube Music",
                            handle = nextActive.accountHandle,
                            avatarUrl = nextActive.avatarUrl,
                        )
                    } else {
                        MusicAccountState()
                    },
                    savedAccounts = nextStore.toSavedSummaries(),
                    activeAccountId = nextStore.activeAccountId,
                    showAccountSheet = if (nextActive == null) false else it.showAccountSheet,
                    activeDetail = if (wasActive) null else it.activeDetail,
                    snackMessage = if (nextActive == null) {
                        app.getString(R.string.music_signed_out_done)
                    } else if (wasActive) {
                        app.getString(
                            R.string.music_switch_account_done,
                            nextActive.accountName ?: nextActive.accountHandle ?: "YouTube Music",
                        )
                    } else {
                        it.snackMessage
                    },
                )
            }
            if (wasActive) {
                if (nextActive != null) {
                    refreshAccountProfileNow()
                    syncAccountLibrary(silent = true, force = true)
                }
                loadHome(null)
            }
        }
    }

    fun signOutYouTubeMusic() {
        val activeId = _state.value.activeAccountId ?: innerTube.authSession?.resolvedId()
        if (activeId != null && _state.value.savedAccounts.size > 1) {
            removeAccount(activeId)
            return
        }
        signOutAllAccounts()
    }

    fun signOutAllAccounts() {
        viewModelScope.launch {
            lastSessionCapturedAtMs = 0L
            setAuthSession(null)
            webViewBridge.clearSessionState()
            authManager.clearSession()
            failedClientsByTrack.clear()
            activeStreamSource = null
            lastResolvedStream = null
            updateLibrary { lib ->
                lib.copy(
                    likedTracks = lib.likedTracks.filter { it.localUri != null },
                    syncedAccountPlaylists = emptyList(),
                    syncedAlbums = emptyList(),
                    syncedArtists = emptyList(),
                    syncedHistory = emptyList(),
                )
            }
            _state.update {
                it.copy(
                    account = MusicAccountState(),
                    savedAccounts = emptyList(),
                    activeAccountId = null,
                    showAccountSheet = false,
                    activeDetail = null,
                    snackMessage = app.getString(R.string.music_signed_out_done),
                )
            }
            loadHome(null)
        }
    }

    fun syncAccountLibrary(silent: Boolean = false, force: Boolean = false) {
        val stateAtStart = _state.value
        if (!stateAtStart.account.isSignedIn) return
        if (!force && stateAtStart.isSyncingAccount) return
        val requestGeneration = accountSyncRequests.next()
        val requestedAccountId = stateAtStart.activeAccountId
        val requestedSessionId = innerTube.authSession?.resolvedId()
        viewModelScope.launch {
            if (!accountSyncRequests.isCurrent(requestGeneration)) return@launch
            _state.update { it.copy(isSyncingAccount = true) }
            val result = runCatching { innerTube.fetchAccountLibrary() }
            if (
                !accountSyncRequests.isCurrent(requestGeneration) ||
                !_state.value.account.isSignedIn ||
                _state.value.activeAccountId != requestedAccountId ||
                innerTube.authSession?.resolvedId() != requestedSessionId
            ) {
                return@launch
            }
            result
                .onSuccess { synced ->
                    updateLibrary { lib -> mergeAccountLibrary(lib, synced) }
                    _state.update {
                        it.copy(
                            isSyncingAccount = false,
                            snackMessage = if (silent) {
                                it.snackMessage
                            } else {
                                app.getString(
                                    if (synced.isComplete) R.string.music_sync_done else R.string.music_sync_failed,
                                )
                            },
                        )
                    }
                }
                .onFailure {
                    _state.update {
                        it.copy(
                            isSyncingAccount = false,
                            snackMessage = if (silent) it.snackMessage else app.getString(R.string.music_sync_failed),
                        )
                    }
                }
        }
    }

    private fun handleTrackEnded() {
        if (_state.value.sleepAtEndOfTrack) {
            _state.update { it.copy(sleepAtEndOfTrack = false, isPlaying = false) }
            engine.pause()
            pushMediaServiceSnapshot(force = true)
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
                if (_state.value.isPlaying || _state.value.isBuffering) {
                    if (engine.hasPlayableMedia()) {
                        val pos = engine.currentPositionMs()
                        val dur = engine.durationMs()
                        _state.update {
                            it.copy(
                                positionMs = pos,
                                durationMs = if (dur > 0L) dur else it.durationMs,
                            )
                        }
                        maybeSkipSponsorSegment(pos)
                        maybePreloadAndCrossfade(pos, dur)
                    }
                    pushMediaServiceSnapshot(force = false)
                }
                val st = _state.value
                val fastKaraoke = st.isPlaying &&
                    st.isNowPlayingOpen &&
                    st.nowPlayingTab == NowPlayingTab.LYRICS &&
                    st.library.karaokeLyricsEnabled &&
                    st.lyrics.isNotEmpty()
                delay(if (fastKaraoke) 80L else 350L)
            }
        }
    }

    private fun maybeSkipSponsorSegment(posMs: Long) {
        val st = _state.value
        if (!st.library.sponsorBlockEnabled) return
        val cur = st.currentTrack ?: return
        if (cur.localUri != null || st.sponsorSegments.isEmpty()) return
        val activeCats = st.library.sponsorBlockCategories
        val match = st.sponsorSegments.firstOrNull { seg ->
            seg.category in activeCats && posMs >= seg.startMs && posMs < seg.endMs - 400L
        } ?: return
        val segKey = "${cur.videoId}:${match.startMs}-${match.endMs}"
        if (segKey == lastSkippedSegmentKey) return
        lastSkippedSegmentKey = segKey
        engine.seekTo(match.endMs)
        _state.update {
            it.copy(
                positionMs = match.endMs,
                snackMessage = app.getString(R.string.music_sponsorblock_skipped, formatSponsorCategory(match.category)),
            )
        }
    }

    private fun formatSponsorCategory(category: String): String = when (category) {
        "sponsor" -> app.getString(R.string.music_sb_sponsor)
        "intro" -> app.getString(R.string.music_sb_intro)
        "outro" -> app.getString(R.string.music_sb_outro)
        "music_offtopic" -> app.getString(R.string.music_sb_offtopic)
        else -> category
    }

    private fun maybePreloadAndCrossfade(posMs: Long, durMs: Long) {
        if (durMs <= 8000L) return
        val state = _state.value
        if (state.shuffleEnabled || state.repeatMode == RepeatMode.ONE) return
        val remaining = durMs - posMs
        val lib = state.library
        val nextIdx = peekNextIndex() ?: return
        val nextTrack = state.queue.getOrNull(nextIdx) ?: return
        if (lib.gaplessEnabled && remaining in 8_000L..20_000L && !engine.isPreloadedFor(nextTrack.videoId)) {
            preloadNextTrack(nextTrack)
        }
        val cfMs = lib.crossfadeSec * 1000L
        if (cfMs > 0 && remaining in 250L..cfMs.toLong() && engine.isPreloadedFor(nextTrack.videoId)) {
            if (engine.promotePreloadedIfMatches(nextTrack.videoId, lib.crossfadeSec)) {
                val restoredStats = preloadedStreamStats?.takeIf { it.first == nextTrack.videoId }?.second
                preloadedStreamStats = null
                val restoredLabel = restoredStats?.let { st ->
                    val kHz = if (st.sampleRateHz > 0) "%.1f kHz".format(st.sampleRateHz / 1000f) else null
                    val kbps = if (st.bitrateKbps > 0) "${st.bitrateKbps} kbps" else null
                    listOfNotNull(st.audioCodec, kHz, kbps).joinToString(" · ").takeIf { it.isNotBlank() }
                }
                if (restoredStats != null) {
                    activeStreamSource = restoredStats.sourceClient
                }
                engine.setTrackLoudnessDb(restoredStats?.loudnessDb)
                _state.update {
                    it.copy(
                        currentTrack = nextTrack,
                        queueIndex = nextIdx,
                        positionMs = 0L,
                        durationMs = nextTrack.durationMs,
                        trackLoudnessDb = restoredStats?.loudnessDb,
                        audioStreamInfo = restoredLabel,
                        streamStats = restoredStats,
                    )
                }
                recordHistoryAndPlayCount(nextTrack)
                loadLyricsFor(nextTrack)
                pushMediaServiceSnapshot(force = true)
            }
        }
    }

    private fun peekNextIndex(): Int? {
        val q = _state.value.queue
        if (q.size <= 1) return null
        val nextIdx = _state.value.queueIndex + 1
        return when {
            nextIdx in q.indices -> nextIdx
            _state.value.repeatMode == RepeatMode.ALL -> 0
            else -> null
        }
    }

    private fun preloadNextTrack(nextTrack: MusicTrack) {
        preloadJob?.cancel()
        preloadJob = viewModelScope.launch {
            val localUri = nextTrack.localUri?.let(Uri::parse)
            if (localUri != null) {
                engine.preloadLocal(nextTrack.videoId, localUri)
                return@launch
            }
            val offlinePath = _state.value.library.offlinePaths[nextTrack.videoId]
            val localFile = offlinePath?.let(::File)?.takeIf { it.exists() && it.length() > 1024L }
            if (localFile != null) {
                engine.preloadLocal(nextTrack.videoId, Uri.fromFile(localFile))
                return@launch
            }
            if (_state.value.library.streamWifiOnly && !isOnWifi()) return@launch
            val resolved = runCatching {
                innerTube.resolveAudioStream(nextTrack.videoId, effectiveStreamingQuality())
            }.onFailure { if (it is CancellationException) throw it }.getOrNull() ?: return@launch
            preloadedStreamStats = nextTrack.videoId to StreamStats(
                sourceClient = resolved.source,
                audioCodec = resolved.audioCodec,
                container = resolved.mimeType.substringBefore(';').substringAfter('/').uppercase(),
                itag = resolved.itag,
                bitrateKbps = if (resolved.bitrate > 0) resolved.bitrate / 1000 else 0,
                sampleRateHz = resolved.sampleRateHz,
                channels = resolved.channels,
                loudnessDb = resolved.loudnessDb,
                contentLengthBytes = resolved.contentLengthBytes,
                streamMode = if (resolved.useQueryRange) "Query range 1 MiB" else "Range 1 MiB",
                diagnostics = resolved.diagnostics,
            )
            engine.preloadRemote(
                nextTrack.videoId,
                resolved.url,
                resolved.userAgent,
                resolved.headers,
                contentLengthHint = resolved.contentLengthBytes,
                mimeTypeHint = resolved.mimeType.substringBefore(';').trim(),
                useQueryRange = resolved.useQueryRange,
            )
        }
    }

    private fun pushMediaServiceSnapshot(force: Boolean) {
        val now = System.currentTimeMillis()
        if (!force && now - lastServiceSyncMs < 1000L) return
        lastServiceSyncMs = now
        val s = _state.value
        val track = s.currentTrack
        val snap = track?.let {
            val isLiked = s.library.likedTracks.any { liked -> liked.videoId == it.videoId }
            MusicMediaSnapshot(
                videoId = it.videoId,
                title = it.title,
                artist = it.artist,
                album = it.album,
                thumbnailUrl = it.thumbnailUrl,
                isPlaying = s.isPlaying,
                isBuffering = s.isBuffering,
                positionMs = s.positionMs,
                durationMs = s.durationMs,
                playbackSpeed = s.fxPreset.speed,
                queueIndex = s.queueIndex.coerceAtLeast(0),
                queueSize = s.queue.size,
                isLiked = isLiked,
                shuffleEnabled = s.shuffleEnabled,
                showNotifFavorite = s.library.showNotifFavorite,
                showNotifShuffle = s.library.showNotifShuffle,
                showLockScreenArt = s.library.showLockScreenArt,
                notifSeekEnabled = s.library.notifSeekEnabled,
                autoPlayOnBluetooth = s.library.autoPlayOnBluetooth,
            )
        }
        MusicPlaybackBridge.syncState(app.applicationContext, snap)
    }

    private fun effectiveStreamingQuality(): StreamingQuality {
        val wifi = isOnWifi()
        if (_state.value.isOnWifi != wifi) {
            _state.update { it.copy(isOnWifi = wifi) }
        }
        val lib = _state.value.library
        return if (wifi) lib.streamingQualityWifi else lib.streamingQualityCellular
    }

    private fun hasLocalAudioPermission(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(app, perm) == PackageManager.PERMISSION_GRANTED
    }

    fun refreshAudioOutputStatus() {
        val outStatus = engine.refreshAudioOutputDevice()
        val wifiNow = isOnWifi()
        _state.update {
            it.copy(
                audioOutputInfo = outStatus.readout,
                isUsbDacConnected = outStatus.usbDevice != null,
                isOnWifi = wifiNow,
            )
        }
    }

    private fun isOnWifi(): Boolean {
        val cm = app.getSystemService(ConnectivityManager::class.java) ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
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
                            homeContinuation = res.continuation,
                            homeError = null,
                        )
                    }
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            isLoadingHome = false,
                            homeError = err.message?.takeIf { m -> m.isNotBlank() } ?: app.getString(R.string.music_error_home),
                        )
                    }
                }
        }
    }

    fun loadMoreHome() {
        val token = _state.value.homeContinuation ?: return
        if (_state.value.isLoadingMoreHome) return
        viewModelScope.launch {
            _state.update { it.copy(isLoadingMoreHome = true) }
            runCatching { innerTube.fetchHome(continuation = token) }
                .onSuccess { res ->
                    _state.update {
                        it.copy(
                            isLoadingMoreHome = false,
                            homeShelves = (it.homeShelves + res.shelves).distinctBy { s -> "${s.title}_${s.items.firstOrNull()?.id}" },
                            homeContinuation = res.continuation,
                        )
                    }
                }
                .onFailure {
                    _state.update { it.copy(isLoadingMoreHome = false) }
                }
        }
    }

    fun loadExplore() {
        viewModelScope.launch {
            _state.update { it.copy(isLoadingExplore = true, exploreError = null) }
            runCatching { innerTube.fetchExplore() }
                .onSuccess { res ->
                    _state.update {
                        it.copy(
                            isLoadingExplore = false,
                            exploreShelves = res.shelves,
                            exploreContinuation = res.continuation,
                            exploreError = null,
                        )
                    }
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            isLoadingExplore = false,
                            exploreError = err.message?.takeIf { m -> m.isNotBlank() } ?: app.getString(R.string.music_error_explore),
                        )
                    }
                }
        }
    }

    fun loadMoreExplore() {
        val token = _state.value.exploreContinuation ?: return
        if (_state.value.isLoadingMoreExplore) return
        viewModelScope.launch {
            _state.update { it.copy(isLoadingMoreExplore = true) }
            runCatching { innerTube.fetchExplore(continuation = token) }
                .onSuccess { res ->
                    _state.update {
                        it.copy(
                            isLoadingMoreExplore = false,
                            exploreShelves = (it.exploreShelves + res.shelves).distinctBy { s -> "${s.title}_${s.items.firstOrNull()?.id}" },
                            exploreContinuation = res.continuation,
                        )
                    }
                }
                .onFailure {
                    _state.update { it.copy(isLoadingMoreExplore = false) }
                }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _state.update {
            it.copy(
                searchQuery = query,
                isSearching = false,
                isLoadingMoreSearch = false,
                searchContinuation = null,
                searchError = null,
            )
        }
        searchRequests.invalidate()
        searchJob?.cancel()
        searchMoreJob?.cancel()
        suggestionsJob?.cancel()
        if (query.isBlank()) {
            _state.update {
                it.copy(
                    searchSuggestions = emptyList(),
                    searchResults = emptyList(),
                    searchContinuation = null,
                    searchError = null,
                    isSearching = false,
                    isLoadingMoreSearch = false,
                )
            }
            return
        }
        val requestGeneration = searchRequests.next()
        suggestionsJob = viewModelScope.launch {
            delay(280L)
            val sug = runCatching { innerTube.fetchSearchSuggestions(query) }.getOrDefault(emptyList())
            if (searchRequests.isCurrent(requestGeneration) && _state.value.searchQuery == query) {
                _state.update { it.copy(searchSuggestions = sug) }
            }
        }
    }

    fun submitSearch(query: String = _state.value.searchQuery, filter: MusicSearchFilter = _state.value.searchFilter) {
        val q = query.trim()
        if (q.isEmpty()) return
        suggestionsJob?.cancel()
        searchJob?.cancel()
        searchMoreJob?.cancel()
        val requestGeneration = searchRequests.next()
        updateLibrary { lib ->
            lib.copy(searchHistory = (listOf(q) + lib.searchHistory.filterNot { it.equals(q, ignoreCase = true) }).take(20))
        }
        _state.update {
            it.copy(
                searchQuery = q,
                searchFilter = filter,
                searchSuggestions = emptyList(),
                isSearching = true,
                isLoadingMoreSearch = false,
                searchContinuation = null,
                searchError = null,
            )
        }
        searchJob = viewModelScope.launch {
            val result = runCatching { innerTube.search(q, filter) }
            if (!searchRequests.isCurrent(requestGeneration)) return@launch
            result
                .onSuccess { res ->
                    _state.update {
                        it.copy(
                            isSearching = false,
                            searchResults = res.items,
                            searchContinuation = res.continuation,
                            searchError = null,
                        )
                    }
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            isSearching = false,
                            searchError = err.message?.takeIf { m -> m.isNotBlank() } ?: app.getString(R.string.music_error_search),
                        )
                    }
                }
        }
    }

    fun loadMoreSearch() {
        val token = _state.value.searchContinuation ?: return
        if (_state.value.isLoadingMoreSearch) return
        val requestGeneration = searchRequests.current()
        val query = _state.value.searchQuery
        val filter = _state.value.searchFilter
        searchMoreJob?.cancel()
        searchMoreJob = viewModelScope.launch {
            _state.update { it.copy(isLoadingMoreSearch = true) }
            val result = runCatching { innerTube.search(query, filter, continuation = token) }
            if (!searchRequests.isCurrent(requestGeneration)) return@launch
            result
                .onSuccess { res ->
                    _state.update {
                        it.copy(
                            isLoadingMoreSearch = false,
                            searchResults = (it.searchResults + res.items).distinctBy { r -> "${r.kind}_${r.id}_${r.title}" },
                            searchContinuation = res.continuation,
                        )
                    }
                }
                .onFailure {
                    _state.update { it.copy(isLoadingMoreSearch = false) }
                }
        }
    }

    fun removeSearchHistoryItem(query: String) {
        updateLibrary { lib -> lib.copy(searchHistory = lib.searchHistory.filterNot { it == query }) }
    }

    fun clearSearchHistory() {
        updateLibrary { lib -> lib.copy(searchHistory = emptyList()) }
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
                    _state.update {
                        it.copy(
                            isLoadingDetail = false,
                            detailError = err.message?.takeIf { m -> m.isNotBlank() } ?: app.getString(R.string.music_error_detail),
                        )
                    }
                }
        }
    }

    fun openArtistById(artistId: String, artistName: String) {
        _state.update { it.copy(isNowPlayingOpen = false) }
        openBrowseItem(
            MusicBrowseItem(
                id = artistId,
                title = artistName,
                subtitle = app.getString(R.string.music_kind_artist),
                kind = MusicItemKind.ARTIST,
            ),
        )
    }

    fun openAlbumById(albumId: String, albumName: String, thumbUrl: String? = null) {
        _state.update { it.copy(isNowPlayingOpen = false) }
        openBrowseItem(
            MusicBrowseItem(
                id = albumId,
                title = albumName,
                subtitle = app.getString(R.string.music_kind_album),
                thumbnailUrl = thumbUrl,
                kind = MusicItemKind.ALBUM,
            ),
        )
    }

    fun loadMoreDetail() {
        val detail = _state.value.activeDetail ?: return
        val token = detail.continuation ?: return
        if (_state.value.isLoadingMoreDetail) return
        viewModelScope.launch {
            _state.update { it.copy(isLoadingMoreDetail = true) }
            runCatching { innerTube.fetchBrowseDetail(detail.browseId, detail.kind, continuation = token) }
                .onSuccess { nextPage ->
                    _state.update {
                        val cur = it.activeDetail
                        if (cur != null && cur.browseId == detail.browseId) {
                            it.copy(
                                isLoadingMoreDetail = false,
                                activeDetail = cur.copy(
                                    tracks = (cur.tracks + nextPage.tracks).distinctBy { t -> t.videoId },
                                    continuation = nextPage.continuation,
                                ),
                            )
                        } else {
                            it.copy(isLoadingMoreDetail = false)
                        }
                    }
                }
                .onFailure {
                    _state.update { it.copy(isLoadingMoreDetail = false) }
                }
        }
    }

    fun dismissDetail() {
        _state.update { it.copy(activeDetail = null, detailError = null, isLoadingDetail = false, isLoadingMoreDetail = false) }
    }

    fun playTrack(track: MusicTrack, queueContext: List<MusicTrack>? = null, startRadio: Boolean = queueContext == null) {
        userManuallyPaused = false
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

    fun playQueueAt(index: Int, allowCrossfadeOnSkip: Boolean = false) {
        val q = _state.value.queue
        val track = q.getOrNull(index) ?: return
        userManuallyPaused = false
        _state.update { it.copy(queueIndex = index, playbackError = null, isBotCheckError = false) }
        playTrackInternal(track, fetchRadioIfNeeded = false, allowCrossfadeOnSkip = allowCrossfadeOnSkip)
    }

    fun playNextInQueue(track: MusicTrack) {
        val current = _state.value.queue.toMutableList()
        val insertIdx = (_state.value.queueIndex + 1).coerceIn(0, current.size)
        current.add(insertIdx, track)
        _state.update { it.copy(queue = current, snackMessage = app.getString(R.string.music_added_play_next)) }
    }

    fun playAllNext(tracks: List<MusicTrack>) {
        if (tracks.isEmpty()) return
        val current = _state.value.queue.toMutableList()
        val insertIdx = (_state.value.queueIndex + 1).coerceIn(0, current.size)
        current.addAll(insertIdx, tracks)
        _state.update {
            it.copy(
                queue = current,
                snackMessage = app.getString(R.string.music_all_added_play_next, tracks.size),
            )
        }
    }

    fun addToQueue(track: MusicTrack) {
        val current = _state.value.queue.toMutableList()
        current.add(track)
        _state.update { it.copy(queue = current, snackMessage = app.getString(R.string.music_added_queue)) }
    }

    fun removeFromQueue(index: Int) {
        val q = _state.value.queue.toMutableList()
        if (index !in q.indices || index == _state.value.queueIndex) return
        q.removeAt(index)
        val newIdx = if (index < _state.value.queueIndex) _state.value.queueIndex - 1 else _state.value.queueIndex
        _state.update { it.copy(queue = q, queueIndex = newIdx) }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val q = _state.value.queue.toMutableList()
        if (fromIndex !in q.indices || toIndex !in q.indices || fromIndex == toIndex) return
        val moved = q.removeAt(fromIndex)
        q.add(toIndex, moved)
        val curIdx = _state.value.queueIndex
        val newCurIdx = when {
            curIdx == fromIndex -> toIndex
            fromIndex < curIdx && toIndex >= curIdx -> curIdx - 1
            fromIndex > curIdx && toIndex <= curIdx -> curIdx + 1
            else -> curIdx
        }
        _state.update { it.copy(queue = q, queueIndex = newCurIdx) }
    }

    fun clearQueue() {
        val cur = _state.value.currentTrack
        val kept = if (cur != null) listOf(cur) else emptyList()
        _state.update { it.copy(queue = kept, queueIndex = if (cur != null) 0 else -1) }
    }

    fun saveQueueAsPlaylist(name: String) {
        val q = _state.value.queue
        val clean = name.trim()
        if (clean.isEmpty() || q.isEmpty()) return
        val playlist = MusicPlaylist(id = UUID.randomUUID().toString(), name = clean, tracks = q)
        updateLibrary { lib -> lib.copy(playlists = listOf(playlist) + lib.playlists) }
        _state.update { it.copy(snackMessage = app.getString(R.string.music_queue_saved, clean)) }
    }

    private fun playTrackInternal(
        track: MusicTrack,
        fetchRadioIfNeeded: Boolean,
        allowCrossfadeOnSkip: Boolean = false,
        startPositionMs: Long = 0L,
        isFailover: Boolean = false,
    ) {
        playJob?.cancel()
        if (!isFailover) {
            lastRequestedSeekMs = startPositionMs.takeIf { it > 0L }
            failedClientsByTrack.remove(track.videoId)
            activeStreamSource = null
            lastResolvedStream = null
            if (!engine.isPreloadedFor(track.videoId)) {
                engine.stopAndClear()
            }
        }
        val remembered = _state.value.library.trackFx[track.videoId]
        val bandLevels = remembered?.customBandLevels ?: remembered?.eqPreset?.gainsDb ?: _state.value.eqBandLevels
        val bass = remembered?.bassBoostStrength ?: remembered?.eqPreset?.bassStrength ?: _state.value.bassBoostStrength
        val fxPreset = remembered?.fxPreset ?: _state.value.fxPreset
        val eqPreset = remembered?.eqPreset ?: _state.value.eqPreset
        engine.applyFxPreset(fxPreset)
        engine.applyEqualizer(_state.value.eqEnabled, bandLevels, bass)
        engine.setTrackLoudnessDb(null)
        engine.setVolumeScale(1.0f)

        _state.update {
            it.copy(
                currentTrack = track,
                isBuffering = true,
                isPlaying = isFailover && it.isPlaying,
                positionMs = if (isFailover) startPositionMs else 0L,
                durationMs = if (isFailover && it.durationMs > 0L) it.durationMs else track.durationMs,
                playbackError = null,
                isBotCheckError = false,
                lyrics = if (isFailover) it.lyrics else emptyList(),
                plainLyrics = if (isFailover) it.plainLyrics else null,
                lyricsSource = if (isFailover) it.lyricsSource else null,
                sponsorSegments = if (isFailover) it.sponsorSegments else emptyList(),
                audioStreamInfo = if (isFailover) it.audioStreamInfo else null,
                streamStats = if (isFailover) it.streamStats else null,
                lastDiagnostics = if (isFailover) it.lastDiagnostics else null,
                trackLoudnessDb = if (isFailover) it.trackLoudnessDb else null,
                fxPreset = fxPreset,
                eqPreset = eqPreset,
                eqBandLevels = bandLevels,
                bassBoostStrength = bass,
            )
        }
        pushMediaServiceSnapshot(force = true)

        if (!isFailover) {
            lastSkippedSegmentKey = null
            recordHistoryAndPlayCount(track)
            if (track.localUri == null) {
                loadLyricsFor(track)
                loadSponsorSegmentsFor(track)
                if (fetchRadioIfNeeded && _state.value.library.autoplayEnabled) {
                    loadRadioFor(track.videoId, _state.value.radioMode)
                }
            }
        }

        if (!isFailover && startPositionMs == 0L && _state.value.library.gaplessEnabled && engine.isPreloadedFor(track.videoId)) {
            if (engine.promotePreloadedIfMatches(track.videoId, crossfadeSec = if (allowCrossfadeOnSkip) _state.value.library.crossfadeSec.coerceAtMost(4) else 0)) {
                val restoredStats = preloadedStreamStats?.takeIf { it.first == track.videoId }?.second
                preloadedStreamStats = null
                if (restoredStats != null) {
                    activeStreamSource = restoredStats.sourceClient
                    engine.setTrackLoudnessDb(restoredStats.loudnessDb)
                    val restoredLabel = listOfNotNull(
                        restoredStats.audioCodec,
                        if (restoredStats.sampleRateHz > 0) "%.1f kHz".format(restoredStats.sampleRateHz / 1000f) else null,
                        if (restoredStats.bitrateKbps > 0) "${restoredStats.bitrateKbps} kbps" else null,
                    ).joinToString(" · ").takeIf { it.isNotBlank() }
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            isPlaying = true,
                            trackLoudnessDb = restoredStats.loudnessDb,
                            audioStreamInfo = restoredLabel,
                            streamStats = restoredStats,
                        )
                    }
                } else if (track.localUri != null) {
                    activeStreamSource = "local"
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            isPlaying = true,
                            audioStreamInfo = app.getString(R.string.music_audio_info_local),
                            streamStats = StreamStats(
                                sourceClient = "LOCAL",
                                streamMode = app.getString(R.string.music_stream_mode_local),
                            ),
                        )
                    }
                } else {
                    activeStreamSource = "offline"
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            isPlaying = true,
                            audioStreamInfo = app.getString(R.string.music_audio_info_offline, "AUDIO"),
                            streamStats = StreamStats(
                                sourceClient = "OFFLINE",
                                streamMode = app.getString(R.string.music_stream_mode_local),
                            ),
                        )
                    }
                }
                pushMediaServiceSnapshot(force = true)
                return
            }
        }

        playJob = viewModelScope.launch {
            val localUri = track.localUri?.let(Uri::parse)
            if (localUri != null) {
                activeStreamSource = "local"
                val localInfo = app.getString(R.string.music_audio_info_local)
                _state.update {
                    it.copy(
                        audioStreamInfo = localInfo,
                        streamStats = StreamStats(
                            sourceClient = "LOCAL",
                            streamMode = app.getString(R.string.music_stream_mode_local),
                        ),
                    )
                }
                engine.playUri(localUri, allowCrossfadeOnSkip = allowCrossfadeOnSkip)
                return@launch
            }
            val offlinePath = _state.value.library.offlinePaths[track.videoId]
            val localFile = offlinePath?.let(::File)?.takeIf { it.exists() && it.length() > 1024L }
            if (localFile != null) {
                activeStreamSource = "offline"
                val extLabel = localFile.extension.uppercase().ifBlank { "M4A" }
                _state.update {
                    it.copy(
                        audioStreamInfo = app.getString(R.string.music_audio_info_offline, extLabel),
                        streamStats = StreamStats(
                            sourceClient = "OFFLINE",
                            container = extLabel,
                            contentLengthBytes = localFile.length(),
                            streamMode = app.getString(R.string.music_stream_mode_local),
                        ),
                    )
                }
                engine.playLocal(localFile, allowCrossfadeOnSkip = allowCrossfadeOnSkip)
                return@launch
            }

            if (_state.value.library.streamWifiOnly && !isOnWifi()) {
                _state.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        playbackError = app.getString(R.string.music_quality_wifi_blocked),
                    )
                }
                pushMediaServiceSnapshot(force = true)
                return@launch
            }

            val excluded = failedClientsByTrack[track.videoId]?.toSet().orEmpty()
            runCatching {
                innerTube.resolveAudioStream(
                    videoId = track.videoId,
                    quality = effectiveStreamingQuality(),
                    excludeClients = excluded,
                )
            }
                .onSuccess { stream ->
                    if (_state.value.currentTrack?.videoId == track.videoId) {
                        activeStreamSource = stream.source
                        lastResolvedStream = track.videoId to stream
                        engine.setTrackLoudnessDb(stream.loudnessDb)
                        val container = stream.mimeType
                            .substringBefore(';')
                            .substringAfter('/', "")
                            .uppercase()
                            .ifBlank { null }
                        val infoParts = buildList {
                            stream.audioCodec?.takeIf { it.isNotBlank() }?.let { add(it) }
                            if (stream.bitrate > 0) add("${stream.bitrate / 1000} kbps")
                            add(stream.source)
                        }
                        val modeLabel = if (stream.useQueryRange) {
                            app.getString(R.string.music_stream_mode_qrange)
                        } else {
                            app.getString(R.string.music_stream_mode_chunked)
                        }
                        val stats = StreamStats(
                            sourceClient = stream.source,
                            audioCodec = stream.audioCodec,
                            container = container,
                            itag = stream.itag,
                            bitrateKbps = if (stream.bitrate > 0) stream.bitrate / 1000 else 0,
                            sampleRateHz = stream.sampleRateHz,
                            channels = stream.channels,
                            loudnessDb = stream.loudnessDb,
                            contentLengthBytes = stream.contentLengthBytes,
                            streamMode = modeLabel,
                            diagnostics = stream.diagnostics,
                        )
                        _state.update {
                            it.copy(
                                durationMs = if (stream.durationMs > 0L && it.durationMs <= 0L) stream.durationMs else it.durationMs,
                                trackLoudnessDb = stream.loudnessDb,
                                audioStreamInfo = infoParts.joinToString(" · "),
                                streamStats = stats,
                                lastDiagnostics = stream.diagnostics,
                            )
                        }
                        engine.playRemote(
                            url = stream.url,
                            userAgent = stream.userAgent,
                            headers = stream.headers,
                            startPositionMs = startPositionMs,
                            allowCrossfadeOnSkip = allowCrossfadeOnSkip && !isFailover,
                            contentLengthHint = stream.contentLengthBytes,
                            mimeTypeHint = stream.mimeType.substringBefore(';').trim(),
                            useQueryRange = stream.useQueryRange,
                        )
                    }
                }
                .onFailure { err ->
                    if (err is CancellationException) throw err
                    if (_state.value.currentTrack?.videoId != track.videoId) return@onFailure
                    val rawMsg = err.message.orEmpty()
                    val firstLine = rawMsg.substringBefore("\n\n").trim()
                    val diagBlock = rawMsg.substringAfter("\n\n", "").trim().ifBlank { rawMsg.trim() }
                    val isBot = err is BotCheckException ||
                        rawMsg.contains("bot", ignoreCase = true) ||
                        rawMsg.contains("sign in", ignoreCase = true) ||
                        (rawMsg.contains("403", ignoreCase = true) && !_state.value.account.isSignedIn) ||
                        rawMsg.contains("LOGIN_REQUIRED", ignoreCase = true)
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            isPlaying = false,
                            playbackError = firstLine.ifBlank { app.getString(R.string.music_error_playback) },
                            isBotCheckError = isBot,
                            lastDiagnostics = diagBlock.ifBlank { null },
                            streamStats = StreamStats(
                                sourceClient = "FAILED",
                                diagnostics = diagBlock.ifBlank { null },
                            ),
                        )
                    }
                    pushMediaServiceSnapshot(force = true)
                }
        }
    }

    fun retryCurrentTrack() {
        val cur = _state.value.currentTrack ?: return
        userManuallyPaused = false
        failedClientsByTrack.remove(cur.videoId)
        activeStreamSource = null
        playTrackInternal(cur, fetchRadioIfNeeded = false)
    }

    fun refreshLyrics() {
        val cur = _state.value.currentTrack ?: return
        loadLyricsFor(cur, forceRefresh = true)
    }

    private fun loadLyricsFor(track: MusicTrack, forceRefresh: Boolean = false) {
        lyricsJob?.cancel()
        lyricsJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    isLoadingLyrics = true,
                    lyrics = emptyList(),
                    plainLyrics = null,
                    lyricsSource = null,
                )
            }
            val pref = _state.value.library.lyricsProviderPref
            val res = runCatching {
                lyricsClient.fetchLyrics(
                    track = track,
                    innerTubeClient = innerTube,
                    cacheDir = app.cacheDir,
                    forceRefresh = forceRefresh,
                    preferredProvider = pref,
                )
            }.getOrDefault(LyricsResult())
            val lyricsBytes = withContext(Dispatchers.IO) { lyricsClient.getCacheBytes(app.cacheDir) }
            if (_state.value.currentTrack?.videoId == track.videoId) {
                _state.update {
                    it.copy(
                        isLoadingLyrics = false,
                        lyrics = res.synced,
                        plainLyrics = res.plain,
                        lyricsSource = res.source,
                        lyricsCacheBytes = lyricsBytes,
                    )
                }
            }
        }
    }

    private fun loadSponsorSegmentsFor(track: MusicTrack) {
        sponsorJob?.cancel()
        val lib = _state.value.library
        if (!lib.sponsorBlockEnabled || track.localUri != null) {
            _state.update { it.copy(sponsorSegments = emptyList()) }
            return
        }
        sponsorJob = viewModelScope.launch {
            val segments = SponsorBlockClient.fetchSegments(track.videoId, lib.sponsorBlockCategories)
            if (_state.value.currentTrack?.videoId == track.videoId) {
                _state.update { it.copy(sponsorSegments = segments) }
            }
        }
    }

    fun adjustLyricOffset(deltaMs: Long) {
        val vid = _state.value.currentTrack?.videoId ?: return
        updateLibrary { lib ->
            val next = ((lib.lyricOffsets[vid] ?: 0L) + deltaMs).coerceIn(-15_000L, 15_000L)
            lib.copy(lyricOffsets = lib.lyricOffsets + (vid to next))
        }
    }

    fun resetLyricOffset() {
        val vid = _state.value.currentTrack?.videoId ?: return
        updateLibrary { lib -> lib.copy(lyricOffsets = lib.lyricOffsets - vid) }
    }

    fun toggleRomanizeLyrics() {
        updateLibrary { lib -> lib.copy(romanizeLyrics = !lib.romanizeLyrics) }
    }

    fun toggleBlurInactiveLyrics() {
        updateLibrary { lib -> lib.copy(blurInactiveLyrics = !lib.blurInactiveLyrics) }
    }

    fun setRadioMode(mode: RadioMode) {
        _state.update { it.copy(radioMode = mode) }
        if (_state.value.library.autoplayEnabled) {
            _state.value.currentTrack?.let { loadRadioFor(it.videoId, mode) }
        }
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
        val current = _state.value
        if (current.currentTrack == null) return
        if (current.isBuffering) {
            pausePlayback()
            return
        }
        if (current.playbackError != null || !engine.hasPlayableMedia()) {
            retryCurrentTrack()
            return
        }
        if (current.isPlaying) {
            pausePlayback()
        } else {
            userManuallyPaused = false
            if (!engine.play()) {
                retryCurrentTrack()
            }
        }
    }

    private fun pausePlayback() {
        userManuallyPaused = true
        if (_state.value.isBuffering && !engine.hasPlayableMedia()) {
            playJob?.cancel()
        } else {
            engine.pause()
        }
        _state.update { it.copy(isPlaying = false, isBuffering = false) }
        pushMediaServiceSnapshot(force = true)
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        lastRequestedSeekMs = clamped
        engine.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
        pushMediaServiceSnapshot(force = true)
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
        playQueueAt(nextIdx, allowCrossfadeOnSkip = true)
    }

    fun skipPrevious() {
        if (engine.currentPositionMs() > 4000L) {
            seekTo(0L)
            return
        }
        val q = _state.value.queue
        if (q.isEmpty()) return
        val prevIdx = (_state.value.queueIndex - 1).coerceAtLeast(0)
        playQueueAt(prevIdx, allowCrossfadeOnSkip = true)
    }

    fun toggleShuffle() {
        _state.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
        pushMediaServiceSnapshot(force = true)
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

    fun setMusicSettingsSheetOpen(open: Boolean) {
        if (open) refreshAudioOutputStatus()
        _state.update { it.copy(showMusicSettingsSheet = open) }
    }

    fun setStreamingQuality(quality: StreamingQuality) {
        updateLibrary { lib ->
            lib.copy(
                streamingQuality = quality,
                streamingQualityWifi = quality,
                streamingQualityCellular = quality,
            )
        }
    }

    fun setStreamingQualityWifi(quality: StreamingQuality) {
        updateLibrary { lib -> lib.copy(streamingQualityWifi = quality, streamingQuality = quality) }
    }

    fun setStreamingQualityCellular(quality: StreamingQuality) {
        updateLibrary { lib -> lib.copy(streamingQualityCellular = quality) }
    }

    fun setDirectSourceStream(enabled: Boolean) {
        innerTube.directSourceStream = enabled
        updateLibrary { lib -> lib.copy(directSourceStream = enabled) }
    }

    fun setStreamWifiOnly(enabled: Boolean) {
        updateLibrary { lib -> lib.copy(streamWifiOnly = enabled) }
    }

    fun setLyricsProviderPref(pref: LyricsProviderPref) {
        updateLibrary { lib -> lib.copy(lyricsProviderPref = pref) }
        _state.value.currentTrack?.let { loadLyricsFor(it, forceRefresh = true) }
    }

    fun toggleKaraokeLyrics() {
        updateLibrary { lib -> lib.copy(karaokeLyricsEnabled = !lib.karaokeLyricsEnabled) }
    }

    fun setLyricsFontScale(scale: Float) {
        val clamped = scale.coerceIn(0.85f, 1.35f)
        updateLibrary { lib -> lib.copy(lyricsFontScale = clamped) }
    }

    fun toggleLyricsCenterAlign() {
        updateLibrary { lib -> lib.copy(lyricsCenterAlign = !lib.lyricsCenterAlign) }
    }

    fun setAdBlockEnabled(enabled: Boolean) {
        innerTube.adBlockEnabled = enabled
        updateLibrary { lib -> lib.copy(adBlockEnabled = enabled) }
        loadHome(_state.value.selectedMoodParams)
        if (_state.value.exploreShelves.isNotEmpty()) loadExplore()
    }

    fun setStripTrackingEnabled(enabled: Boolean) {
        innerTube.stripTrackingEnabled = enabled
        updateLibrary { lib -> lib.copy(stripTrackingEnabled = enabled) }
    }

    fun setSponsorBlockEnabled(enabled: Boolean) {
        updateLibrary { lib -> lib.copy(sponsorBlockEnabled = enabled) }
        if (enabled) {
            _state.value.currentTrack?.let(::loadSponsorSegmentsFor)
        } else {
            _state.update { it.copy(sponsorSegments = emptyList()) }
        }
    }

    fun toggleSponsorBlockCategory(category: String) {
        updateLibrary { lib ->
            val next = lib.sponsorBlockCategories.toMutableSet().apply {
                if (contains(category)) remove(category) else add(category)
            }
            lib.copy(sponsorBlockCategories = next)
        }
        _state.value.currentTrack?.let(::loadSponsorSegmentsFor)
    }

    fun setAutoplayEnabled(enabled: Boolean) {
        updateLibrary { lib -> lib.copy(autoplayEnabled = enabled) }
    }

    fun setPreferAudioOnly(enabled: Boolean) {
        innerTube.preferAudioOnly = enabled
        updateLibrary { lib -> lib.copy(preferAudioOnly = enabled) }
    }

    fun setRegionOverride(code: String?) {
        val normalized = code?.trim()?.uppercase()?.takeIf { it.length == 2 }
        innerTube.regionOverride = normalized
        updateLibrary { lib -> lib.copy(regionOverride = normalized) }
        loadHome(_state.value.selectedMoodParams)
        if (_state.value.exploreShelves.isNotEmpty()) loadExplore()
    }

    fun setLanguageOverride(code: String?) {
        val normalized = code?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
        innerTube.languageOverride = normalized
        updateLibrary { lib -> lib.copy(languageOverride = normalized) }
        loadHome(_state.value.selectedMoodParams)
        if (_state.value.exploreShelves.isNotEmpty()) loadExplore()
    }

    fun setArtworkCacheMaxMb(mb: Int) {
        val clamped = mb.coerceIn(10, 250)
        MusicArtworkLoader.setMaxDiskCacheMb(clamped)
        updateLibrary { lib -> lib.copy(artworkCacheMaxMb = clamped) }
        viewModelScope.launch {
            val remaining = withContext(Dispatchers.IO) {
                MusicArtworkLoader.enforceDiskCacheLimit(app.cacheDir)
                MusicArtworkLoader.getDiskCacheBytes(app.cacheDir)
            }
            _state.update { it.copy(artworkCacheBytes = remaining) }
        }
    }

    fun setLyricsCacheMaxMb(mb: Int) {
        val clamped = mb.coerceIn(2, 24)
        lyricsClient.setMaxDiskCacheMb(clamped)
        updateLibrary { lib -> lib.copy(lyricsCacheMaxMb = clamped) }
        viewModelScope.launch {
            val remaining = withContext(Dispatchers.IO) {
                lyricsClient.enforceDiskCacheLimit(app.cacheDir)
                lyricsClient.getCacheBytes(app.cacheDir)
            }
            _state.update { it.copy(lyricsCacheBytes = remaining) }
        }
    }

    fun refreshCacheStats() {
        viewModelScope.launch {
            val art = withContext(Dispatchers.IO) { MusicArtworkLoader.getDiskCacheBytes(app.cacheDir) }
            val lyr = withContext(Dispatchers.IO) { lyricsClient.getCacheBytes(app.cacheDir) }
            val tmp = withContext(Dispatchers.IO) { store.tempPartsBytes() }
            val off = withContext(Dispatchers.IO) { store.offlineTotalBytes() }
            _state.update {
                it.copy(
                    artworkCacheBytes = art,
                    lyricsCacheBytes = lyr,
                    tempCacheBytes = tmp,
                    offlineStorageBytes = off,
                )
            }
        }
    }

    fun clearArtworkCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { MusicArtworkLoader.clearCache(app.cacheDir) }
            _state.update {
                it.copy(
                    artworkCacheBytes = 0L,
                    snackMessage = app.getString(R.string.music_tools_cache_cleared),
                )
            }
        }
    }

    fun clearLyricsCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { lyricsClient.clearCache(app.cacheDir) }
            _state.update {
                it.copy(
                    lyricsCacheBytes = 0L,
                    snackMessage = app.getString(R.string.music_tools_cache_cleared),
                )
            }
        }
    }

    fun clearTempCache() {
        viewModelScope.launch {
            val off = store.cleanupOrphanedParts()
            _state.update {
                it.copy(
                    tempCacheBytes = 0L,
                    offlineStorageBytes = off,
                    snackMessage = app.getString(R.string.music_tools_cache_cleared),
                )
            }
        }
    }

    fun clearAllMusicCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                MusicArtworkLoader.clearCache(app.cacheDir)
                lyricsClient.clearCache(app.cacheDir)
                SponsorBlockClient.clearCache()
            }
            val off = store.cleanupOrphanedParts()
            _state.update {
                it.copy(
                    artworkCacheBytes = 0L,
                    lyricsCacheBytes = 0L,
                    tempCacheBytes = 0L,
                    offlineStorageBytes = off,
                    snackMessage = app.getString(R.string.music_tools_cache_cleared),
                )
            }
        }
    }

    fun deleteAllOfflineDownloads() {
        viewModelScope.launch {
            store.deleteAllOfflineFiles()
            updateLibrary { lib -> lib.copy(offlinePaths = emptyMap()) }
            _state.update {
                it.copy(
                    offlineStorageBytes = 0L,
                    snackMessage = app.getString(R.string.music_tools_offline_cleared),
                )
            }
        }
    }

    fun resetListeningStats() {
        updateLibrary { lib -> lib.copy(history = emptyList(), playCounts = emptyMap()) }
        _state.update { it.copy(snackMessage = app.getString(R.string.music_settings_stats_reset_done)) }
    }

    private fun applyLibraryConfigToClients(lib: MusicLibrarySnapshot) {
        innerTube.adBlockEnabled = lib.adBlockEnabled
        innerTube.stripTrackingEnabled = lib.stripTrackingEnabled
        innerTube.preferAudioOnly = lib.preferAudioOnly
        innerTube.directSourceStream = lib.directSourceStream
        innerTube.regionOverride = lib.regionOverride
        innerTube.languageOverride = lib.languageOverride
        MusicArtworkLoader.setMaxDiskCacheMb(lib.artworkCacheMaxMb)
        lyricsClient.setMaxDiskCacheMb(lib.lyricsCacheMaxMb)
    }

    fun setPlayerLayout(style: PlayerLayoutStyle) {
        updateLibrary { lib -> lib.copy(playerLayout = style) }
    }

    fun togglePlayerLayout() {
        val next = if (_state.value.library.playerLayout == PlayerLayoutStyle.CLASSIC) {
            PlayerLayoutStyle.CENTERED
        } else {
            PlayerLayoutStyle.CLASSIC
        }
        setPlayerLayout(next)
    }

    fun setPlayerThemeMode(mode: PlayerThemeMode) {
        updateLibrary { lib -> lib.copy(playerThemeMode = mode) }
    }

    fun setLyricsFontStyle(style: LyricsFontStyle) {
        updateLibrary { lib -> lib.copy(lyricsFontStyle = style) }
    }

    fun setReduceAnimation(enabled: Boolean) {
        updateLibrary { lib -> lib.copy(reduceAnimation = enabled) }
    }

    fun setReduceDynamicBlur(enabled: Boolean) {
        updateLibrary { lib -> lib.copy(reduceDynamicBlur = enabled) }
    }

    fun setDisableBlendEffects(enabled: Boolean) {
        updateLibrary { lib -> lib.copy(disableBlendEffects = enabled) }
    }

    fun setFullscreenCoverArt(enabled: Boolean) {
        updateLibrary { lib -> lib.copy(fullscreenCoverArt = enabled) }
    }

    fun setCoverArt4By3(enabled: Boolean) {
        updateLibrary { lib -> lib.copy(coverArt4By3 = enabled) }
    }

    fun setFullscreenAlbumCover(enabled: Boolean) {
        updateLibrary { lib -> lib.copy(fullscreenAlbumCover = enabled) }
    }

    fun setShowTotalDuration(enabled: Boolean) {
        updateLibrary { lib -> lib.copy(showTotalDuration = enabled) }
    }

    fun setHideLyricsPreview(enabled: Boolean) {
        updateLibrary { lib -> lib.copy(hideLyricsPreview = enabled) }
    }

    fun setShowNotifFavorite(enabled: Boolean) {
        updateLibrary { lib -> lib.copy(showNotifFavorite = enabled) }
        pushMediaServiceSnapshot(force = true)
    }

    fun setShowNotifShuffle(enabled: Boolean) {
        updateLibrary { lib -> lib.copy(showNotifShuffle = enabled) }
        pushMediaServiceSnapshot(force = true)
    }

    fun setShowLockScreenArt(enabled: Boolean) {
        updateLibrary { lib -> lib.copy(showLockScreenArt = enabled) }
        pushMediaServiceSnapshot(force = true)
    }

    fun setNotifSeekEnabled(enabled: Boolean) {
        updateLibrary { lib -> lib.copy(notifSeekEnabled = enabled) }
        pushMediaServiceSnapshot(force = true)
    }

    fun setAutoLoadLocalAudio(enabled: Boolean) {
        updateLibrary { lib -> lib.copy(autoLoadLocalAudio = enabled) }
        if (enabled && hasLocalAudioPermission() && !_state.value.localAudioScannedOnce) {
            scanLocalDeviceAudio()
        }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(0, 12)
        engine.setCrossfadeSeconds(clamped)
        updateLibrary { lib -> lib.copy(crossfadeSec = clamped) }
    }

    fun setGaplessEnabled(enabled: Boolean) {
        updateLibrary { lib -> lib.copy(gaplessEnabled = enabled) }
    }

    fun setNormalizeVolume(enabled: Boolean) {
        engine.setNormalizeVolume(enabled)
        updateLibrary { lib -> lib.copy(normalizeVolumeEnabled = enabled) }
    }

    fun setDisableLoudnessOnSpeaker(enabled: Boolean) {
        engine.setDisableLoudnessOnSpeaker(enabled)
        updateLibrary { lib -> lib.copy(disableLoudnessOnSpeaker = enabled) }
    }

    fun setSkipSilence(enabled: Boolean) {
        engine.setSkipSilence(enabled)
        updateLibrary { lib -> lib.copy(skipSilenceEnabled = enabled) }
    }

    fun setOutputPrecisionFloat(enabled: Boolean) {
        engine.setOutputPrecisionFloat(enabled)
        updateLibrary { lib -> lib.copy(outputPrecisionFloat = enabled) }
        refreshAudioOutputStatus()
    }

    fun setPreferUsbDac(enabled: Boolean) {
        engine.setPreferUsbDac(enabled)
        updateLibrary { lib -> lib.copy(preferUsbDac = enabled) }
        refreshAudioOutputStatus()
    }

    fun setSmartTrackBuffering(enabled: Boolean) {
        engine.setSmartTrackBuffering(enabled)
        updateLibrary { lib -> lib.copy(smartTrackBuffering = enabled) }
    }

    fun setHapticFeedbackEnabled(enabled: Boolean) {
        updateLibrary { lib -> lib.copy(hapticFeedbackEnabled = enabled) }
    }

    fun setFadeOutBeforePause(enabled: Boolean) {
        engine.setFadeOutBeforePause(enabled)
        updateLibrary { lib -> lib.copy(fadeOutBeforePause = enabled) }
    }

    fun setAutoPlayOnBluetooth(enabled: Boolean) {
        updateLibrary { lib -> lib.copy(autoPlayOnBluetooth = enabled) }
        pushMediaServiceSnapshot(force = true)
    }

    fun setSpatialAudioEnabled(enabled: Boolean) {
        engine.setSpatialAudio(enabled)
        _state.update { it.copy(spatialAudioEnabled = enabled) }
        updateLibrary { lib -> lib.copy(spatialAudioEnabled = enabled) }
    }

    fun setStereoBalance(balance: Float) {
        val clamped = balance.coerceIn(-1f, 1f)
        engine.setStereoBalance(clamped)
        _state.update { it.copy(stereoBalance = clamped) }
        updateLibrary { lib -> lib.copy(stereoBalance = clamped) }
    }

    fun setFxPreset(preset: AudioFxPreset) {
        engine.applyFxPreset(preset)
        _state.update { it.copy(fxPreset = preset) }
        saveCurrentTrackFxDebounced(immediate = true)
    }

    fun setEqEnabled(enabled: Boolean) {
        val s = _state.value
        engine.applyEqualizer(enabled, s.eqBandLevels, s.bassBoostStrength)
        _state.update { it.copy(eqEnabled = enabled) }
        updateLibrary { lib -> lib.copy(eqEnabled = enabled) }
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
        updateLibrary { lib ->
            lib.copy(
                eqEnabled = true,
                eqPreset = preset,
                eqBandLevels = preset.gainsDb,
                bassBoostStrength = preset.bassStrength,
            )
        }
        saveCurrentTrackFxDebounced(immediate = true)
    }

    fun setEqBandLevel(bandIndex: Int, gainDb: Int) {
        val levels = _state.value.eqBandLevels.toMutableList()
        if (bandIndex !in levels.indices) return
        levels[bandIndex] = gainDb.coerceIn(-12, 12)
        engine.applyEqualizer(_state.value.eqEnabled, levels, _state.value.bassBoostStrength)
        _state.update { it.copy(eqBandLevels = levels) }
        updateLibrary { lib -> lib.copy(eqBandLevels = levels) }
        saveCurrentTrackFxDebounced(immediate = false)
    }

    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        engine.applyEqualizer(_state.value.eqEnabled, _state.value.eqBandLevels, clamped)
        _state.update { it.copy(bassBoostStrength = clamped) }
        updateLibrary { lib -> lib.copy(bassBoostStrength = clamped) }
        saveCurrentTrackFxDebounced(immediate = false)
    }

    fun exportFullBackupJson(): String = store.exportFullBackupJson(_state.value.library)

    fun importFullBackupRaw(raw: String) {
        val restored = store.importFullBackupJson(raw, _state.value.library)
        if (restored == null) {
            _state.update { it.copy(snackMessage = app.getString(R.string.music_backup_restore_failed)) }
            return
        }
        applyLibraryConfigToClients(restored)
        engine.setCrossfadeSeconds(restored.crossfadeSec)
        engine.setNormalizeVolume(restored.normalizeVolumeEnabled)
        engine.setDisableLoudnessOnSpeaker(restored.disableLoudnessOnSpeaker)
        engine.setSkipSilence(restored.skipSilenceEnabled)
        engine.setOutputPrecisionFloat(restored.outputPrecisionFloat)
        engine.setSmartTrackBuffering(restored.smartTrackBuffering)
        engine.setPreferUsbDac(restored.preferUsbDac)
        engine.setFadeOutBeforePause(restored.fadeOutBeforePause)
        engine.setSpatialAudio(restored.spatialAudioEnabled)
        engine.setStereoBalance(restored.stereoBalance)
        engine.applyEqualizer(restored.eqEnabled, restored.eqBandLevels, restored.bassBoostStrength)
        val outStatus = engine.getOutputStatus()
        _state.update {
            it.copy(
                library = restored,
                eqEnabled = restored.eqEnabled,
                eqPreset = restored.eqPreset,
                eqBandLevels = restored.eqBandLevels,
                bassBoostStrength = restored.bassBoostStrength,
                stereoBalance = restored.stereoBalance,
                spatialAudioEnabled = restored.spatialAudioEnabled,
                audioOutputInfo = outStatus.readout,
                isUsbDacConnected = outStatus.usbDevice != null,
                snackMessage = app.getString(R.string.music_backup_restore_done),
            )
        }
        val revision = librarySaveRevision.incrementAndGet()
        persistLibrarySnapshot(restored, revision)
        pushMediaServiceSnapshot(force = true)
    }

    private fun saveCurrentTrackFxDebounced(immediate: Boolean) {
        fxSaveJob?.cancel()
        fxSaveJob = viewModelScope.launch {
            if (!immediate) delay(350L)
            val s = _state.value
            val vid = s.currentTrack?.videoId ?: return@launch
            val mem = TrackFxMemory(
                fxPreset = s.fxPreset,
                eqPreset = s.eqPreset,
                customBandLevels = s.eqBandLevels,
                bassBoostStrength = s.bassBoostStrength,
            )
            updateLibrary { lib -> lib.copy(trackFx = lib.trackFx + (vid to mem)) }
        }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        sleepJob?.cancel()
        engine.setVolumeScale(1.0f)
        if (minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingMs = 0L, sleepAtEndOfTrack = false) }
            return
        }
        var remaining = minutes * 60_000L
        _state.update { it.copy(sleepTimerRemainingMs = remaining, sleepAtEndOfTrack = false) }
        sleepJob = viewModelScope.launch {
            while (remaining > 5_000L) {
                delay(1000L)
                remaining -= 1000L
                _state.update { it.copy(sleepTimerRemainingMs = remaining.coerceAtLeast(0L)) }
            }
            // Smooth 5-second fade-out before pausing (BitChord-inspired)
            val fadeSteps = 20
            val stepMs = 250L
            for (step in fadeSteps downTo 1) {
                if (remaining <= 0L) break
                val scale = step.toFloat() / fadeSteps.toFloat()
                engine.setVolumeScale(scale)
                delay(stepMs)
                remaining = (remaining - stepMs).coerceAtLeast(0L)
                _state.update { it.copy(sleepTimerRemainingMs = remaining) }
            }
            engine.pause()
            engine.setVolumeScale(1.0f)
            _state.update { it.copy(isPlaying = false, sleepTimerRemainingMs = 0L) }
            pushMediaServiceSnapshot(force = true)
        }
    }

    fun setSleepAtEndOfTrack() {
        sleepJob?.cancel()
        engine.setVolumeScale(1.0f)
        _state.update { it.copy(sleepTimerRemainingMs = 0L, sleepAtEndOfTrack = true) }
    }

    fun isAccountPlaylistId(playlistId: String): Boolean {
        val norm = innerTube.normalizePlaylistId(playlistId)
        return norm.startsWith("PL") ||
            _state.value.library.syncedAccountPlaylists.any { innerTube.normalizePlaylistId(it.id) == norm }
    }

    fun toggleLike(track: MusicTrack) {
        val prevLiked = _state.value.library.likedTracks
        val prevDisliked = _state.value.library.dislikedIds
        val willLike = prevLiked.none { it.videoId == track.videoId }
        updateLibrary { lib ->
            val next = if (!willLike) lib.likedTracks.filterNot { it.videoId == track.videoId } else listOf(track) + lib.likedTracks
            lib.copy(
                likedTracks = next,
                dislikedIds = if (willLike) lib.dislikedIds - track.videoId else lib.dislikedIds,
            )
        }
        if (_state.value.account.isSignedIn && track.localUri == null) {
            viewModelScope.launch {
                val ok = innerTube.setLikeStatus(track.videoId, willLike)
                if (!ok) {
                    updateLibrary { lib -> lib.copy(likedTracks = prevLiked, dislikedIds = prevDisliked) }
                    _state.update { it.copy(snackMessage = app.getString(R.string.music_like_sync_failed)) }
                    pushMediaServiceSnapshot(force = true)
                }
            }
        }
        pushMediaServiceSnapshot(force = true)
    }

    fun toggleDislike(track: MusicTrack) {
        val prevLiked = _state.value.library.likedTracks
        val prevDisliked = _state.value.library.dislikedIds
        val willDislike = track.videoId !in prevDisliked
        updateLibrary { lib ->
            lib.copy(
                dislikedIds = if (willDislike) lib.dislikedIds + track.videoId else lib.dislikedIds - track.videoId,
                likedTracks = if (willDislike) lib.likedTracks.filterNot { it.videoId == track.videoId } else lib.likedTracks,
            )
        }
        if (_state.value.account.isSignedIn && track.localUri == null) {
            viewModelScope.launch {
                val ok = innerTube.setDislikeStatus(track.videoId, willDislike)
                if (!ok) {
                    updateLibrary { lib -> lib.copy(likedTracks = prevLiked, dislikedIds = prevDisliked) }
                    _state.update { it.copy(snackMessage = app.getString(R.string.music_like_sync_failed)) }
                }
            }
        }
    }

    fun createPlaylist(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        if (_state.value.account.isSignedIn) {
            viewModelScope.launch {
                innerTube.createAccountPlaylist(title = clean)
                    .onSuccess { rawPid ->
                        val browseId = innerTube.ensureBrowsePlaylistId(rawPid)
                        val newItem = MusicBrowseItem(
                            id = browseId,
                            title = clean,
                            subtitle = app.getString(R.string.music_playlist_account_badge),
                            kind = MusicItemKind.PLAYLIST,
                        )
                        updateLibrary { lib ->
                            val filtered = lib.syncedAccountPlaylists.filterNot {
                                innerTube.normalizePlaylistId(it.id) == innerTube.normalizePlaylistId(browseId)
                            }
                            lib.copy(syncedAccountPlaylists = listOf(newItem) + filtered)
                        }
                        _state.update {
                            it.copy(snackMessage = app.getString(R.string.music_playlist_created_account, clean))
                        }
                        syncAccountLibrary(silent = true, force = true)
                    }
                    .onFailure {
                        val playlist = MusicPlaylist(id = UUID.randomUUID().toString(), name = clean)
                        updateLibrary { lib -> lib.copy(playlists = listOf(playlist) + lib.playlists) }
                        _state.update {
                            it.copy(snackMessage = app.getString(R.string.music_playlist_create_account_failed))
                        }
                    }
            }
            return
        }
        val playlist = MusicPlaylist(id = UUID.randomUUID().toString(), name = clean)
        updateLibrary { lib -> lib.copy(playlists = listOf(playlist) + lib.playlists) }
    }

    fun createPlaylistAndAddTracks(name: String, tracks: List<MusicTrack>) {
        val clean = name.trim()
        if (clean.isEmpty() || tracks.isEmpty()) return
        val deduped = tracks.distinctBy { it.videoId }
        val remoteIds = deduped.filter { it.localUri == null }.map { it.videoId }
        if (_state.value.account.isSignedIn && remoteIds.isNotEmpty()) {
            viewModelScope.launch {
                innerTube.createAccountPlaylist(title = clean, videoIds = remoteIds)
                    .onSuccess { rawPid ->
                        val browseId = innerTube.ensureBrowsePlaylistId(rawPid)
                        val newItem = MusicBrowseItem(
                            id = browseId,
                            title = clean,
                            subtitle = app.getString(R.string.music_tracks_count, remoteIds.size),
                            thumbnailUrl = deduped.firstOrNull()?.thumbnailUrl,
                            kind = MusicItemKind.PLAYLIST,
                        )
                        updateLibrary { lib ->
                            val filtered = lib.syncedAccountPlaylists.filterNot {
                                innerTube.normalizePlaylistId(it.id) == innerTube.normalizePlaylistId(browseId)
                            }
                            lib.copy(syncedAccountPlaylists = listOf(newItem) + filtered)
                        }
                        _state.update {
                            it.copy(snackMessage = app.getString(R.string.music_playlist_created_account, clean))
                        }
                        syncAccountLibrary(silent = true, force = true)
                    }
                    .onFailure {
                        val playlist = MusicPlaylist(
                            id = UUID.randomUUID().toString(),
                            name = clean,
                            tracks = deduped,
                        )
                        updateLibrary { lib -> lib.copy(playlists = listOf(playlist) + lib.playlists) }
                        _state.update {
                            it.copy(snackMessage = app.getString(R.string.music_playlist_create_account_failed))
                        }
                    }
            }
            return
        }
        val playlist = MusicPlaylist(
            id = UUID.randomUUID().toString(),
            name = clean,
            tracks = deduped,
        )
        updateLibrary { lib -> lib.copy(playlists = listOf(playlist) + lib.playlists) }
        _state.update {
            it.copy(
                snackMessage = if (deduped.size == 1) {
                    app.getString(R.string.music_added_playlist_named, clean)
                } else {
                    app.getString(R.string.music_all_added_playlist, deduped.size)
                },
            )
        }
    }

    fun createPlaylistAndAddTrack(name: String, track: MusicTrack) {
        createPlaylistAndAddTracks(name, listOf(track))
    }

    fun renamePlaylist(playlistId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        if (isAccountPlaylistId(playlistId) && _state.value.account.isSignedIn) {
            val norm = innerTube.normalizePlaylistId(playlistId)
            viewModelScope.launch {
                innerTube.renameAccountPlaylist(playlistId, clean)
                    .onSuccess {
                        updateLibrary { lib ->
                            lib.copy(
                                syncedAccountPlaylists = lib.syncedAccountPlaylists.map { item ->
                                    if (innerTube.normalizePlaylistId(item.id) == norm) item.copy(title = clean) else item
                                },
                            )
                        }
                        _state.update { st ->
                            st.copy(
                                activeDetail = st.activeDetail?.let { d ->
                                    if (innerTube.normalizePlaylistId(d.browseId) == norm) d.copy(title = clean) else d
                                },
                                snackMessage = app.getString(R.string.music_playlist_renamed),
                            )
                        }
                    }
                    .onFailure {
                        _state.update { it.copy(snackMessage = app.getString(R.string.music_playlist_sync_failed)) }
                    }
            }
            return
        }
        updateLibrary { lib ->
            lib.copy(playlists = lib.playlists.map { if (it.id == playlistId) it.copy(name = clean) else it })
        }
        _state.update { it.copy(snackMessage = app.getString(R.string.music_playlist_renamed)) }
    }

    fun deletePlaylist(playlistId: String) {
        if (isAccountPlaylistId(playlistId) && _state.value.account.isSignedIn) {
            val norm = innerTube.normalizePlaylistId(playlistId)
            viewModelScope.launch {
                innerTube.deleteAccountPlaylist(playlistId)
                    .onSuccess {
                        updateLibrary { lib ->
                            lib.copy(
                                syncedAccountPlaylists = lib.syncedAccountPlaylists.filterNot {
                                    innerTube.normalizePlaylistId(it.id) == norm
                                },
                            )
                        }
                        _state.update { st ->
                            st.copy(
                                activeDetail = st.activeDetail?.takeUnless {
                                    innerTube.normalizePlaylistId(it.browseId) == norm
                                },
                                snackMessage = app.getString(R.string.music_playlist_deleted),
                            )
                        }
                    }
                    .onFailure {
                        _state.update { it.copy(snackMessage = app.getString(R.string.music_playlist_sync_failed)) }
                    }
            }
            return
        }
        updateLibrary { lib -> lib.copy(playlists = lib.playlists.filterNot { it.id == playlistId }) }
    }

    fun addTrackToPlaylist(playlistId: String, track: MusicTrack) {
        addTracksToPlaylist(playlistId, listOf(track))
    }

    fun addTracksToPlaylist(playlistId: String, tracks: List<MusicTrack>) {
        if (tracks.isEmpty()) return
        if (isAccountPlaylistId(playlistId) && _state.value.account.isSignedIn) {
            val remoteIds = tracks.filter { it.localUri == null }.map { it.videoId }.distinct()
            if (remoteIds.isEmpty()) {
                _state.update { it.copy(snackMessage = app.getString(R.string.music_playlist_sync_failed)) }
                return
            }
            val norm = innerTube.normalizePlaylistId(playlistId)
            viewModelScope.launch {
                innerTube.addTracksToAccountPlaylist(playlistId, remoteIds)
                    .onSuccess {
                        _state.update { st ->
                            st.copy(
                                snackMessage = if (remoteIds.size == 1) {
                                    app.getString(R.string.music_added_playlist)
                                } else {
                                    app.getString(R.string.music_all_added_playlist, remoteIds.size)
                                },
                            )
                        }
                        val detail = _state.value.activeDetail
                        if (detail != null && innerTube.normalizePlaylistId(detail.browseId) == norm) {
                            openBrowseItem(
                                MusicBrowseItem(
                                    id = detail.browseId,
                                    title = detail.title,
                                    subtitle = detail.subtitle,
                                    thumbnailUrl = detail.thumbnailUrl,
                                    kind = MusicItemKind.PLAYLIST,
                                ),
                            )
                        }
                    }
                    .onFailure {
                        _state.update { it.copy(snackMessage = app.getString(R.string.music_playlist_sync_failed)) }
                    }
            }
            return
        }
        updateLibrary { lib ->
            val updated = lib.playlists.map { p ->
                if (p.id == playlistId) {
                    val existingIds = p.tracks.map { it.videoId }.toSet()
                    val toAdd = tracks.filter { it.videoId !in existingIds }.distinctBy { it.videoId }
                    p.copy(tracks = p.tracks + toAdd)
                } else {
                    p
                }
            }
            lib.copy(playlists = updated)
        }
        _state.update {
            it.copy(
                snackMessage = if (tracks.size == 1) {
                    app.getString(R.string.music_added_playlist)
                } else {
                    app.getString(R.string.music_all_added_playlist, tracks.size)
                },
            )
        }
    }

    fun removeTrackFromPlaylist(playlistId: String, videoId: String, setVideoId: String? = null) {
        if (isAccountPlaylistId(playlistId) && _state.value.account.isSignedIn) {
            val norm = innerTube.normalizePlaylistId(playlistId)
            viewModelScope.launch {
                innerTube.removeTrackFromAccountPlaylist(playlistId, videoId, setVideoId)
                    .onSuccess {
                        _state.update { st ->
                            st.copy(
                                activeDetail = st.activeDetail?.let { d ->
                                    if (innerTube.normalizePlaylistId(d.browseId) == norm) {
                                        d.copy(tracks = d.tracks.filterNot { it.videoId == videoId })
                                    } else {
                                        d
                                    }
                                },
                                snackMessage = app.getString(R.string.music_removed_from_playlist),
                            )
                        }
                    }
                    .onFailure {
                        _state.update { it.copy(snackMessage = app.getString(R.string.music_playlist_sync_failed)) }
                    }
            }
            return
        }
        updateLibrary { lib ->
            val updated = lib.playlists.map { p ->
                if (p.id == playlistId) p.copy(tracks = p.tracks.filterNot { it.videoId == videoId }) else p
            }
            lib.copy(playlists = updated)
        }
        _state.update { it.copy(snackMessage = app.getString(R.string.music_removed_from_playlist)) }
    }

    fun moveTrackInPlaylist(playlistId: String, fromIndex: Int, toIndex: Int) {
        updateLibrary { lib ->
            val updated = lib.playlists.map { p ->
                if (p.id == playlistId && fromIndex in p.tracks.indices && toIndex in p.tracks.indices && fromIndex != toIndex) {
                    val list = p.tracks.toMutableList()
                    val item = list.removeAt(fromIndex)
                    list.add(toIndex, item)
                    p.copy(tracks = list)
                } else {
                    p
                }
            }
            lib.copy(playlists = updated)
        }
    }

    fun buildExportJson(playlist: MusicPlaylist): String = store.exportPlaylistJson(playlist)
    fun buildExportM3u(playlist: MusicPlaylist): String = store.exportPlaylistM3u(playlist)

    fun importPlaylistRaw(rawContent: String, fallbackName: String = "Imported Playlist") {
        val parsed = store.importPlaylistContent(rawContent, fallbackName)
        if (parsed == null || parsed.tracks.isEmpty()) {
            _state.update { it.copy(snackMessage = app.getString(R.string.music_playlist_import_failed)) }
            return
        }
        updateLibrary { lib -> lib.copy(playlists = listOf(parsed) + lib.playlists) }
        _state.update { it.copy(snackMessage = app.getString(R.string.music_playlist_imported, parsed.tracks.size)) }
    }

    fun notifySnack(resId: Int) {
        _state.update { it.copy(snackMessage = app.getString(resId)) }
    }

    fun downloadTrackOffline(track: MusicTrack) {
        if (track.localUri != null) return
        if (track.videoId in _state.value.downloadingIds) return
        if (_state.value.library.offlinePaths.containsKey(track.videoId)) {
            val path = _state.value.library.offlinePaths[track.videoId]
            if (path != null && store.isInsideOfflineDir(path)) runCatching { File(path).delete() }
            updateLibrary { lib -> lib.copy(offlinePaths = lib.offlinePaths - track.videoId) }
            viewModelScope.launch {
                val bytes = withContext(Dispatchers.IO) { store.offlineTotalBytes() }
                _state.update {
                    it.copy(
                        offlineStorageBytes = bytes,
                        snackMessage = app.getString(R.string.music_offline_removed),
                    )
                }
            }
            return
        }
        if (_state.value.library.streamWifiOnly && !isOnWifi()) {
            _state.update { it.copy(snackMessage = app.getString(R.string.music_quality_wifi_blocked)) }
            return
        }
        _state.update {
            it.copy(
                downloadingIds = it.downloadingIds + track.videoId,
                snackMessage = app.getString(R.string.music_downloading_offline),
            )
        }
        viewModelScope.launch {
            runCatching {
                val excluded = mutableSetOf<String>()
                var lastErr: Throwable? = null
                var downloaded: File? = null
                val cachedStream = lastResolvedStream?.takeIf { it.first == track.videoId }?.second
                for (attempt in 0 until 3) {
                    val resolved = if (attempt == 0 && cachedStream != null && cachedStream.source !in excluded) {
                        cachedStream
                    } else {
                        runCatching {
                            innerTube.resolveAudioStream(
                                videoId = track.videoId,
                                quality = effectiveStreamingQuality(),
                                excludeClients = excluded,
                            )
                        }.getOrElse { err ->
                            if (err is CancellationException) throw err
                            lastErr = err
                            break
                        }
                    }
                    val target = store.offlineFileFor(track.videoId, resolved.mimeType)
                    val res = engine.downloadToFile(
                        url = resolved.url,
                        userAgent = resolved.userAgent,
                        target = target,
                        headers = resolved.headers,
                        contentLengthHint = resolved.contentLengthBytes,
                        useQueryRange = resolved.useQueryRange,
                    )
                    if (res.isSuccess) {
                        downloaded = res.getOrNull()
                        break
                    }
                    lastErr = res.exceptionOrNull()
                    excluded.add(resolved.source)
                }
                downloaded ?: throw (lastErr ?: IllegalStateException(app.getString(R.string.music_offline_failed)))
            }.onSuccess { file ->
                updateLibrary { lib ->
                    val history = if (lib.history.none { it.videoId == track.videoId }) listOf(track) + lib.history else lib.history
                    lib.copy(offlinePaths = lib.offlinePaths + (track.videoId to file.absolutePath), history = history)
                }
                val bytes = withContext(Dispatchers.IO) { store.offlineTotalBytes() }
                _state.update {
                    it.copy(
                        downloadingIds = it.downloadingIds - track.videoId,
                        offlineStorageBytes = bytes,
                        snackMessage = app.getString(R.string.music_download_saved),
                    )
                }
            }.onFailure { err ->
                val cleanMsg = err.message
                    ?.substringBefore("\n\n")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                _state.update {
                    it.copy(
                        downloadingIds = it.downloadingIds - track.videoId,
                        snackMessage = cleanMsg ?: app.getString(R.string.music_offline_failed),
                    )
                }
            }
        }
    }

    fun setLocalAudioPermissionDenied(denied: Boolean) {
        _state.update { it.copy(localAudioPermissionDenied = denied) }
    }

    fun scanLocalDeviceAudio() {
        if (_state.value.isScanningLocalAudio) return
        viewModelScope.launch {
            _state.update { it.copy(isScanningLocalAudio = true, localAudioPermissionDenied = false) }
            val scanned = withContext(Dispatchers.IO) {
                runCatching {
                    val out = mutableListOf<MusicTrack>()
                    val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                    val projection = arrayOf(
                        MediaStore.Audio.Media._ID,
                        MediaStore.Audio.Media.TITLE,
                        MediaStore.Audio.Media.ARTIST,
                        MediaStore.Audio.Media.ALBUM,
                        MediaStore.Audio.Media.DURATION,
                    )
                    val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
                    val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
                    app.contentResolver.query(collection, projection, selection, null, sortOrder)?.use { cursor ->
                        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                        val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                        val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                        val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                        val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                        while (cursor.moveToNext() && out.size < 250) {
                            val id = cursor.getLong(idCol)
                            val uri = ContentUris.withAppendedId(collection, id)
                            val title = cursor.getString(titleCol).orEmpty().ifBlank { "Audio $id" }
                            val rawArtist = cursor.getString(artistCol).orEmpty()
                            val artist = if (rawArtist == "<unknown>") "" else rawArtist
                            val album = cursor.getString(albumCol)?.takeIf { it != "<unknown>" && it.isNotBlank() }
                            val durMs = cursor.getLong(durCol).coerceAtLeast(0L)
                            out.add(
                                MusicTrack(
                                    videoId = "local_$id",
                                    title = title,
                                    artist = artist,
                                    album = album,
                                    durationMs = durMs,
                                    localUri = uri.toString(),
                                ),
                            )
                        }
                    }
                    out
                }.getOrDefault(emptyList())
            }
            _state.update {
                it.copy(
                    isScanningLocalAudio = false,
                    localAudioScannedOnce = true,
                    localAudioTracks = scanned,
                )
            }
        }
    }

    fun consumeSnackMessage() {
        _state.update { it.copy(snackMessage = null) }
    }

    private fun recordHistoryAndPlayCount(track: MusicTrack) {
        updateLibrary { lib ->
            val nextHistory = (listOf(track) + lib.history.filterNot { it.videoId == track.videoId }).take(100)
            val nextCounts = lib.playCounts.toMutableMap()
            nextCounts[track.videoId] = (nextCounts[track.videoId] ?: 0) + 1
            lib.copy(history = nextHistory, playCounts = nextCounts)
        }
    }

    private fun updateLibrary(transform: (MusicLibrarySnapshot) -> MusicLibrarySnapshot) {
        var next: MusicLibrarySnapshot? = null
        _state.update { current ->
            val updated = transform(current.library)
            next = updated
            current.copy(library = updated)
        }
        val snapshot = checkNotNull(next)
        val revision = librarySaveRevision.incrementAndGet()
        persistLibrarySnapshot(snapshot, revision)
    }

    private fun persistLibrarySnapshot(snapshot: MusicLibrarySnapshot, revision: Long) {
        viewModelScope.launch {
            try {
                store.save(snapshot, revision)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("MusicViewModel", "Failed to persist music library revision $revision", error)
                if (librarySaveRevision.get() == revision && _state.value.library == snapshot) {
                    _state.update {
                        it.copy(snackMessage = app.getString(R.string.music_error_library_save))
                    }
                }
            }
        }
    }

    fun stopAndClearPlayback() {
        playJob?.cancel()
        lyricsJob?.cancel()
        sponsorJob?.cancel()
        radioJob?.cancel()
        preloadJob?.cancel()
        sleepJob?.cancel()
        failedClientsByTrack.clear()
        activeStreamSource = null
        lastResolvedStream = null
        preloadedStreamStats = null
        lastSkippedSegmentKey = null
        engine.stopAndClear()
        _state.update {
            it.copy(
                currentTrack = null,
                queue = emptyList(),
                queueIndex = -1,
                isPlaying = false,
                isBuffering = false,
                isNowPlayingOpen = false,
                isLoadingLyrics = false,
                isLoadingRadio = false,
                positionMs = 0L,
                durationMs = 0L,
                playbackError = null,
                isBotCheckError = false,
                lyrics = emptyList(),
                plainLyrics = null,
                lyricsSource = null,
                sponsorSegments = emptyList(),
                audioStreamInfo = null,
                streamStats = null,
                lastDiagnostics = null,
                trackLoudnessDb = null,
                sleepTimerRemainingMs = 0L,
                sleepAtEndOfTrack = false,
            )
        }
        pushMediaServiceSnapshot(force = true)
    }

    override fun onCleared() {
        if (networkCallbackRegistered) {
            runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
            networkCallbackRegistered = false
        }
        if (audioDeviceCallbackRegistered) {
            runCatching { audioManager?.unregisterAudioDeviceCallback(vmAudioDeviceCallback) }
            audioDeviceCallbackRegistered = false
        }
        if (MusicPlaybackBridge.delegate === transportDelegate) {
            MusicPlaybackBridge.delegate = null
        }
        MusicPlaybackBridge.syncState(app.applicationContext, null)
        positionJob?.cancel()
        sleepJob?.cancel()
        suggestionsJob?.cancel()
        playJob?.cancel()
        lyricsJob?.cancel()
        sponsorJob?.cancel()
        radioJob?.cancel()
        fxSaveJob?.cancel()
        preloadJob?.cancel()
        webViewBridge.release()
        engine.release()
        super.onCleared()
    }
}
