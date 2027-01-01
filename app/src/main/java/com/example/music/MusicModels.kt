/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Kumpulan model data klien musik bergaya BitChord × Aeri di tab Musik Vaultline: lagu (termasuk setVideoId buat hapus trek dari playlist akun), shelf beranda/jelajah, detail album/artis/playlist (beserta penanda playlist milik akun), lirik karaoke per kata tanpa terjemahan, gaya layout pemutar Classic/Centered, telemetry Stats for Nerds, memori FX/EQ kustom per lagu, kualitas streaming, daftar multi-akun tersimpan, dan state lengkap MusicUiState.
 */

import androidx.compose.runtime.Immutable

@Immutable
data class MusicTrack(
    val videoId: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val artistId: String? = null,
    val albumId: String? = null,
    val durationText: String? = null,
    val durationMs: Long = 0L,
    val thumbnailUrl: String? = null,
    val isVideo: Boolean = false,
    val localUri: String? = null,
    val setVideoId: String? = null,
)

@Immutable
data class MusicBrowseItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String? = null,
    val kind: MusicItemKind = MusicItemKind.SONG,
    val track: MusicTrack? = null,
    val params: String? = null,
)

enum class MusicItemKind {
    SONG,
    VIDEO,
    ALBUM,
    ARTIST,
    PLAYLIST,
}

@Immutable
data class MusicShelf(
    val title: String,
    val items: List<MusicBrowseItem>,
    val isHorizontal: Boolean = true,
)

@Immutable
data class MusicMoodChip(
    val title: String,
    val params: String,
)

@Immutable
data class MusicBrowseDetail(
    val browseId: String,
    val title: String,
    val subtitle: String,
    val description: String? = null,
    val thumbnailUrl: String? = null,
    val kind: MusicItemKind = MusicItemKind.PLAYLIST,
    val tracks: List<MusicTrack> = emptyList(),
    val shelves: List<MusicShelf> = emptyList(),
    val continuation: String? = null,
    val isLocalPlaylist: Boolean = false,
    val localPlaylistId: String? = null,
    val isOwnedAccountPlaylist: Boolean = false,
)

@Immutable
data class MusicPlaylist(
    val id: String,
    val name: String,
    val tracks: List<MusicTrack> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Immutable
data class LyricWord(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

@Immutable
data class LyricLine(
    val timeMs: Long,
    val text: String,
    val endMs: Long = 0L,
    val words: List<LyricWord> = emptyList(),
)

@Immutable
data class SponsorBlockSegment(
    val startMs: Long,
    val endMs: Long,
    val category: String,
    // Durasi cut video saat segmen ini ditandai komunitas; 0 = tidak diketahui.
    // Segmen hanya boleh di-skip kalau durasi lagu yang diputar cocok (selisih < 3 dtk),
    // sama persis kayak Aeri Segment.fits() biar segmen dari upload lain nggak salah posisi.
    val videoDurationMs: Long = 0L,
) {
    fun fitsDuration(durationMs: Long): Boolean =
        videoDurationMs <= 0L || durationMs <= 0L ||
            kotlin.math.abs(videoDurationMs - durationMs) < 3_000L
}

enum class LyricsProviderPref(val displayName: String) {
    AUTO("Auto"),
    UNISON("Unison"),
    BETTER_LYRICS("Better Lyrics"),
    SIMP_MUSIC("SimpMusic"),
    LRCLIB("LRCLIB"),
    NETEASE("NetEase"),
    KUGOU("KuGou"),
    YTM("YouTube Music"),
}

@Immutable
data class MusicAccountState(
    val isSignedIn: Boolean = false,
    val displayName: String? = null,
    val handle: String? = null,
    val avatarUrl: String? = null,
)

@Immutable
data class MusicSavedAccount(
    val id: String,
    val displayName: String,
    val handle: String? = null,
    val avatarUrl: String? = null,
    val isActive: Boolean = false,
)

enum class MusicSubTab {
    HOME,
    EXPLORE,
    SEARCH,
    LIBRARY,
}

enum class MusicSearchFilter(val params: String?) {
    ALL(null),
    SONGS("EgWKAQIIAWoKEAkQChAFEAMQBA=="),
    VIDEOS("EgWKAQIQAWoKEAkQChAFEAMQBA=="),
    ALBUMS("EgWKAQIYAWoKEAkQChAFEAMQBA=="),
    ARTISTS("EgWKAQIgAWoKEAkQChAFEAMQBA=="),
    PLAYLISTS("EgWKAQIoAWoKEAkQChAFEAMQBA=="),
}

enum class RadioMode(val tunerSettingValue: String) {
    // Nilai tunerSettingValue standar endpoint next YouTube Music (bukan params acak):
    // body radio BitChord murni videoId+playlistId+isAudioOnly+tunerSettingValue ini.
    NORMAL("AUTOMIX_SETTING_NORMAL"),
    FAMILIAR("AUTOMIX_SETTING_FAMILIAR"),
    DISCOVER("AUTOMIX_SETTING_DISCOVER"),
    DEEP_CUTS("AUTOMIX_SETTING_DEEP_CUTS"),
}

enum class StreamingQuality {
    LOW,
    MEDIUM,
    HIGH,
}

enum class AudioFxPreset(val speed: Float, val pitch: Float) {
    NORMAL(1.0f, 1.0f),
    SLOWED(0.85f, 0.85f),
    SPED_UP(1.22f, 1.18f),
    NIGHTCORE(1.28f, 1.28f),
    DAYCORE(0.78f, 0.78f),
}

enum class EqPreset(val gainsDb: List<Int>, val bassStrength: Int) {
    FLAT(listOf(0, 0, 0, 0, 0), 0),
    BASS_BOOST(listOf(6, 4, 0, 1, 2), 750),
    VOCAL(listOf(-2, 0, 4, 3, 1), 150),
    POP(listOf(2, 4, 1, 2, 4), 300),
    ROCK(listOf(5, 3, -1, 3, 5), 450),
    ELECTRONIC(listOf(6, 3, 0, 2, 5), 650),
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE,
}

/**
 * Snapshot antrean buat restore lintas process-death (music_queue.json): daftar lagu,
 * indeks aktif, mode shuffle/repeat, dan posisi terakhir. Restore TIDAK autoplay —
 * pemutar dimuat ulang hanya saat user menekan play.
 */
data class MusicQueueSnapshot(
    val queue: List<MusicTrack> = emptyList(),
    val index: Int = -1,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val positionMs: Long = 0L,
)

enum class PlayerLayoutStyle {
    CLASSIC,
    CENTERED,
}

enum class PlayerThemeMode {
    DEFAULT,
    LEGACY,
    SIMPLE,
}

enum class LyricsFontStyle {
    DEFAULT,
    SERIF,
    MONO,
}

enum class NowPlayingTab {
    SONG,
    LYRICS,
    QUEUE,
}

@Immutable
data class StreamStats(
    val sourceClient: String = "",
    val audioCodec: String? = null,
    val container: String? = null,
    val itag: Int? = null,
    val bitrateKbps: Int = 0,
    val sampleRateHz: Int = 0,
    val channels: Int = 0,
    val loudnessDb: Float? = null,
    val contentLengthBytes: Long = -1L,
    val streamMode: String = "Range 1 MiB",
    val diagnostics: String? = null,
)

@Immutable
data class TrackFxMemory(
    val fxPreset: AudioFxPreset = AudioFxPreset.NORMAL,
    val eqPreset: EqPreset = EqPreset.FLAT,
    val customBandLevels: List<Int>? = null,
    val bassBoostStrength: Int? = null,
)

@Immutable
data class MusicLibrarySnapshot(
    val likedTracks: List<MusicTrack> = emptyList(),
    val dislikedIds: Set<String> = emptySet(),
    val playlists: List<MusicPlaylist> = emptyList(),
    val history: List<MusicTrack> = emptyList(),
    val playCounts: Map<String, Int> = emptyMap(),
    val offlinePaths: Map<String, String> = emptyMap(),
    // Metadata tampilan buat lagu offline: tanpa ini lagu yang terlempar dari history
    // (cap 100) hilang dari kartu Offline padahal file + path-nya masih ada.
    val offlineTrackMetas: Map<String, MusicTrack> = emptyMap(),
    val trackFx: Map<String, TrackFxMemory> = emptyMap(),
    val searchHistory: List<String> = emptyList(),
    val lyricOffsets: Map<String, Long> = emptyMap(),
    // Quality & source
    val streamingQuality: StreamingQuality = StreamingQuality.MEDIUM,
    val streamingQualityWifi: StreamingQuality = StreamingQuality.HIGH,
    val streamingQualityCellular: StreamingQuality = StreamingQuality.MEDIUM,
    val directSourceStream: Boolean = true,
    val streamWifiOnly: Boolean = false,
    // Playback & DSP
    val crossfadeSec: Int = 0,
    val gaplessEnabled: Boolean = true,
    val normalizeVolumeEnabled: Boolean = true,
    val disableLoudnessOnSpeaker: Boolean = true,
    val skipSilenceEnabled: Boolean = false,
    val outputPrecisionFloat: Boolean = false,
    val preferUsbDac: Boolean = false,
    val smartTrackBuffering: Boolean = false,
    val hapticFeedbackEnabled: Boolean = true,
    val fadeOutBeforePause: Boolean = false,
    val autoPlayOnBluetooth: Boolean = false,
    val spatialAudioEnabled: Boolean = false,
    val stereoBalance: Float = 0f,
    val eqEnabled: Boolean = false,
    val eqPreset: EqPreset = EqPreset.FLAT,
    val eqBandLevels: List<Int> = listOf(0, 0, 0, 0, 0),
    val bassBoostStrength: Int = 0,
    val autoplayEnabled: Boolean = true,
    // Lyrics & Appearance
    val romanizeLyrics: Boolean = false,
    val blurInactiveLyrics: Boolean = true,
    val karaokeLyricsEnabled: Boolean = true,
    val lyricsFontScale: Float = 1.0f,
    val lyricsCenterAlign: Boolean = false,
    val lyricsProviderPref: LyricsProviderPref = LyricsProviderPref.AUTO,
    val lyricsFontStyle: LyricsFontStyle = LyricsFontStyle.DEFAULT,
    val hideLyricsPreview: Boolean = false,
    val reduceAnimation: Boolean = false,
    val reduceDynamicBlur: Boolean = false,
    val disableBlendEffects: Boolean = false,
    val fullscreenCoverArt: Boolean = true,
    val coverArt4By3: Boolean = false,
    val fullscreenAlbumCover: Boolean = false,
    val showTotalDuration: Boolean = false,
    val playerThemeMode: PlayerThemeMode = PlayerThemeMode.DEFAULT,
    // Lock Screen & Notification
    val showNotifFavorite: Boolean = true,
    val showNotifShuffle: Boolean = true,
    val showLockScreenArt: Boolean = true,
    val notifSeekEnabled: Boolean = true,
    // Local music & content
    val autoLoadLocalAudio: Boolean = false,
    val preferAudioOnly: Boolean = true,
    val adBlockEnabled: Boolean = true,
    val stripTrackingEnabled: Boolean = true,
    val sponsorBlockEnabled: Boolean = true,
    val sponsorBlockCategories: Set<String> = setOf("sponsor", "intro", "outro", "music_offtopic"),
    val artworkCacheMaxMb: Int = 40,
    val lyricsCacheMaxMb: Int = 4,
    val regionOverride: String? = null,
    val languageOverride: String? = null,
    val playerLayout: PlayerLayoutStyle = PlayerLayoutStyle.CLASSIC,
    val syncedAccountPlaylists: List<MusicBrowseItem> = emptyList(),
    val syncedAlbums: List<MusicBrowseItem> = emptyList(),
    val syncedArtists: List<MusicBrowseItem> = emptyList(),
    val syncedHistory: List<MusicTrack> = emptyList(),
)

@Immutable
data class MusicUiState(
    val activeSubTab: MusicSubTab = MusicSubTab.HOME,
    val account: MusicAccountState = MusicAccountState(),
    val savedAccounts: List<MusicSavedAccount> = emptyList(),
    val activeAccountId: String? = null,
    val showLoginSheet: Boolean = false,
    val loginForAccountSwitch: Boolean = false,
    val loginForAddAccount: Boolean = false,
    val showAccountSheet: Boolean = false,
    val showMusicSettingsSheet: Boolean = false,
    val showStatsSheet: Boolean = false,
    val showStreamStatsSheet: Boolean = false,
    val isSyncingAccount: Boolean = false,
    val homeMoods: List<MusicMoodChip> = emptyList(),
    val selectedMoodParams: String? = null,
    val homeShelves: List<MusicShelf> = emptyList(),
    val homeContinuation: String? = null,
    val isLoadingMoreHome: Boolean = false,
    val isLoadingHome: Boolean = false,
    val homeError: String? = null,
    val exploreShelves: List<MusicShelf> = emptyList(),
    val exploreContinuation: String? = null,
    val isLoadingMoreExplore: Boolean = false,
    val isLoadingExplore: Boolean = false,
    val exploreError: String? = null,
    val searchQuery: String = "",
    val searchFilter: MusicSearchFilter = MusicSearchFilter.ALL,
    val searchSuggestions: List<String> = emptyList(),
    val searchResults: List<MusicBrowseItem> = emptyList(),
    val searchContinuation: String? = null,
    val isLoadingMoreSearch: Boolean = false,
    val isSearching: Boolean = false,
    val searchError: String? = null,
    val activeDetail: MusicBrowseDetail? = null,
    val isLoadingDetail: Boolean = false,
    val isLoadingMoreDetail: Boolean = false,
    val detailError: String? = null,
    val library: MusicLibrarySnapshot = MusicLibrarySnapshot(),
    // Local device audio
    val localAudioTracks: List<MusicTrack> = emptyList(),
    val isScanningLocalAudio: Boolean = false,
    val localAudioPermissionDenied: Boolean = false,
    val localAudioScannedOnce: Boolean = false,
    // Playback state
    val currentTrack: MusicTrack? = null,
    val queue: List<MusicTrack> = emptyList(),
    val queueIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val radioMode: RadioMode = RadioMode.NORMAL,
    val isLoadingRadio: Boolean = false,
    val playbackError: String? = null,
    val isBotCheckError: Boolean = false,
    // Player UI state
    val isNowPlayingOpen: Boolean = false,
    val nowPlayingTab: NowPlayingTab = NowPlayingTab.SONG,
    // Lyrics & SponsorBlock
    val lyrics: List<LyricLine> = emptyList(),
    val plainLyrics: String? = null,
    val lyricsSource: String? = null,
    val isLoadingLyrics: Boolean = false,
    val sponsorSegments: List<SponsorBlockSegment> = emptyList(),
    // Stream info & FX
    val audioStreamInfo: String? = null,
    val streamStats: StreamStats? = null,
    val lastDiagnostics: String? = null,
    val trackLoudnessDb: Float? = null,
    val offlineStorageBytes: Long = 0L,
    val artworkCacheBytes: Long = 0L,
    val lyricsCacheBytes: Long = 0L,
    val tempCacheBytes: Long = 0L,
    val fxPreset: AudioFxPreset = AudioFxPreset.NORMAL,
    val eqEnabled: Boolean = false,
    val eqPreset: EqPreset = EqPreset.FLAT,
    val eqBandLevels: List<Int> = listOf(0, 0, 0, 0, 0),
    val eqBandFreqsHz: List<Int> = listOf(60, 230, 910, 3600, 14000),
    val bassBoostStrength: Int = 0,
    val stereoBalance: Float = 0f,
    val spatialAudioEnabled: Boolean = false,
    val audioOutputInfo: String = "",
    val isUsbDacConnected: Boolean = false,
    val isOnWifi: Boolean = true,
    // Sleep timer
    val sleepTimerRemainingMs: Long = 0L,
    val sleepTimerPresetMinutes: Int = 0,
    val sleepAtEndOfTrack: Boolean = false,
    // Offline downloads
    val downloadingIds: Set<String> = emptySet(),
    val snackMessage: String? = null,
) {
    val totalCacheBytes: Long get() = artworkCacheBytes + lyricsCacheBytes + tempCacheBytes
    val hasWordSyncedLyrics: Boolean get() = lyrics.any { it.words.isNotEmpty() }
}

