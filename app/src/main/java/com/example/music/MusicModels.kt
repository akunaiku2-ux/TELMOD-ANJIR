/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Kumpulan model data inti klien musik ala Aeri × BitChord buat tab Musik Vaultline: lagu, shelf beranda/jelajah, detail album/artis/playlist, mode radio, preset speed/pitch/EQ, lirik karaoke LRC, status akun WebView terenkripsi, plus state penuh MusicUiState.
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
)

@Immutable
data class MusicPlaylist(
    val id: String,
    val name: String,
    val tracks: List<MusicTrack> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Immutable
data class LyricLine(
    val timeMs: Long,
    val text: String,
)

@Immutable
data class MusicAccountState(
    val isSignedIn: Boolean = false,
    val displayName: String? = null,
    val handle: String? = null,
    val avatarUrl: String? = null,
)

enum class MusicSubTab {
    HOME,
    EXPLORE,
    SEARCH,
    LIBRARY,
}

enum class MusicSearchFilter(val params: String?) {
    ALL(null),
    SONGS("EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D"),
    VIDEOS("EgWKAQIQAWoKEAkQChAFEAMQBA%3D%3D"),
    ALBUMS("EgWKAQIYAWoKEAkQChAFEAMQBA%3D%3D"),
    ARTISTS("EgWKAQIgAWoKEAkQChAFEAMQBA%3D%3D"),
    PLAYLISTS("EgWKAQIoAWoKEAkQChAFEAMQBA%3D%3D"),
}

enum class RadioMode(val suffixParams: String) {
    NORMAL("wAEB"),
    FAMILIAR("wAEB8gECKAE%3D"),
    DISCOVER("wAEB8gECGAE%3D"),
    DEEP_CUTS("wAEB8gECRAE%3D"),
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

enum class NowPlayingTab {
    SONG,
    LYRICS,
    QUEUE,
}

@Immutable
data class TrackFxMemory(
    val fxPreset: AudioFxPreset = AudioFxPreset.NORMAL,
    val eqPreset: EqPreset = EqPreset.FLAT,
)

@Immutable
data class MusicLibrarySnapshot(
    val likedTracks: List<MusicTrack> = emptyList(),
    val playlists: List<MusicPlaylist> = emptyList(),
    val history: List<MusicTrack> = emptyList(),
    val playCounts: Map<String, Int> = emptyMap(),
    val offlinePaths: Map<String, String> = emptyMap(),
    val trackFx: Map<String, TrackFxMemory> = emptyMap(),
)

@Immutable
data class MusicUiState(
    val activeSubTab: MusicSubTab = MusicSubTab.HOME,
    val account: MusicAccountState = MusicAccountState(),
    val showLoginSheet: Boolean = false,
    val showAccountSheet: Boolean = false,
    val homeMoods: List<MusicMoodChip> = emptyList(),
    val selectedMoodParams: String? = null,
    val homeShelves: List<MusicShelf> = emptyList(),
    val isLoadingHome: Boolean = false,
    val homeError: String? = null,
    val exploreShelves: List<MusicShelf> = emptyList(),
    val isLoadingExplore: Boolean = false,
    val exploreError: String? = null,
    val searchQuery: String = "",
    val searchFilter: MusicSearchFilter = MusicSearchFilter.ALL,
    val searchSuggestions: List<String> = emptyList(),
    val searchResults: List<MusicBrowseItem> = emptyList(),
    val isSearching: Boolean = false,
    val searchError: String? = null,
    val activeDetail: MusicBrowseDetail? = null,
    val isLoadingDetail: Boolean = false,
    val detailError: String? = null,
    val library: MusicLibrarySnapshot = MusicLibrarySnapshot(),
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
    val useWebViewFallback: Boolean = false,
    val webViewCommandSeq: Int = 0,
    val webViewSeekTargetMs: Long = -1L,
    // Player UI state
    val isNowPlayingOpen: Boolean = false,
    val nowPlayingTab: NowPlayingTab = NowPlayingTab.SONG,
    // Lyrics
    val lyrics: List<LyricLine> = emptyList(),
    val plainLyrics: String? = null,
    val isLoadingLyrics: Boolean = false,
    // FX & Equalizer
    val fxPreset: AudioFxPreset = AudioFxPreset.NORMAL,
    val eqEnabled: Boolean = false,
    val eqPreset: EqPreset = EqPreset.FLAT,
    val eqBandLevels: List<Int> = listOf(0, 0, 0, 0, 0),
    val eqBandFreqsHz: List<Int> = listOf(60, 230, 910, 3600, 14000),
    val bassBoostStrength: Int = 0,
    // Sleep timer
    val sleepTimerRemainingMs: Long = 0L,
    val sleepAtEndOfTrack: Boolean = false,
    // Offline downloads
    val downloadingIds: Set<String> = emptySet(),
    val snackMessage: String? = null,
)
