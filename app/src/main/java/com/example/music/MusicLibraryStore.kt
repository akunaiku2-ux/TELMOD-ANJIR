/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Penyimpanan atomik JSON lokal (filesDir/music_library.json) buat lagu disukai/dislike, playlist kustom, ekspor/impor JSON & M3U, riwayat pencarian, offset lirik, kualitas streaming, crossfade, preferensi layout pemutar Classic/Centered, koleksi akun tersinkron, serta memori FX/EQ 5-band kustom per lagu dengan ekstensi file offline sesuai MIME.
 */

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class MusicLibraryStore(private val filesDir: File) {
    private val libraryFile = File(filesDir, "music_library.json")
    val offlineDir = File(filesDir, "music_offline").apply { mkdirs() }

    suspend fun load(): MusicLibrarySnapshot = withContext(Dispatchers.IO) {
        if (!libraryFile.exists()) return@withContext MusicLibrarySnapshot()
        runCatching {
            val root = JSONObject(libraryFile.readText())
            val liked = root.optJSONArray("liked")?.toTrackList().orEmpty()
            val dislikedIds = buildSet {
                val arr = root.optJSONArray("dislikedIds")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        arr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
            }
            val history = root.optJSONArray("history")?.toTrackList().orEmpty()
            val playlists = root.optJSONArray("playlists")?.let { arr ->
                buildList {
                    for (i in 0 until arr.length()) {
                        val p = arr.optJSONObject(i) ?: continue
                        add(
                            MusicPlaylist(
                                id = p.optString("id", UUID.randomUUID().toString()),
                                name = p.optString("name", "Playlist"),
                                tracks = p.optJSONArray("tracks")?.toTrackList().orEmpty(),
                                createdAtMs = p.optLong("createdAtMs", 0L),
                            ),
                        )
                    }
                }
            }.orEmpty()
            val playCounts = mutableMapOf<String, Int>()
            root.optJSONObject("playCounts")?.let { obj ->
                obj.keys().forEach { k -> playCounts[k] = obj.optInt(k, 0) }
            }
            val offlinePaths = mutableMapOf<String, String>()
            root.optJSONObject("offlinePaths")?.let { obj ->
                obj.keys().forEach { k ->
                    val path = obj.optString(k)
                    if (path.isNotBlank() && File(path).exists()) offlinePaths[k] = path
                }
            }
            val trackFx = mutableMapOf<String, TrackFxMemory>()
            root.optJSONObject("trackFx")?.let { obj ->
                obj.keys().forEach { k ->
                    val fxObj = obj.optJSONObject(k) ?: return@forEach
                    val fx = runCatching { AudioFxPreset.valueOf(fxObj.optString("fx")) }.getOrDefault(AudioFxPreset.NORMAL)
                    val eq = runCatching { EqPreset.valueOf(fxObj.optString("eq")) }.getOrDefault(EqPreset.FLAT)
                    val customBands = fxObj.optJSONArray("bands")?.let { arr ->
                        List(arr.length()) { idx -> arr.optInt(idx, 0).coerceIn(-12, 12) }
                    }?.takeIf { it.isNotEmpty() }
                    val bass = if (fxObj.has("bass") && !fxObj.isNull("bass")) {
                        fxObj.optInt("bass", 0).coerceIn(0, 1000)
                    } else {
                        null
                    }
                    trackFx[k] = TrackFxMemory(
                        fxPreset = fx,
                        eqPreset = eq,
                        customBandLevels = customBands,
                        bassBoostStrength = bass,
                    )
                }
            }
            val searchHistory = buildList {
                val arr = root.optJSONArray("searchHistory")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        arr.optString(i).trim().takeIf { it.isNotEmpty() }?.let(::add)
                    }
                }
            }
            val lyricOffsets = mutableMapOf<String, Long>()
            root.optJSONObject("lyricOffsets")?.let { obj ->
                obj.keys().forEach { k -> lyricOffsets[k] = obj.optLong(k, 0L) }
            }
            val rawQuality = root.optString("streamingQuality", StreamingQuality.MEDIUM.name)
            val quality = when (rawQuality) {
                "SAVER", "LOW" -> StreamingQuality.LOW
                "HIGH" -> StreamingQuality.HIGH
                else -> StreamingQuality.MEDIUM
            }
            val streamWifiOnly = root.optBoolean("streamWifiOnly", rawQuality == "WIFI_ONLY")
            val crossfade = root.optInt("crossfadeSec", 0).coerceIn(0, 12)
            val gapless = root.optBoolean("gaplessEnabled", true)
            val romanize = root.optBoolean("romanizeLyrics", false)
            val blur = root.optBoolean("blurInactiveLyrics", true)
            val showTranslation = root.optBoolean("showLyricsTranslation", true)
            val lyricsFontScale = root.optDouble("lyricsFontScale", 1.0).toFloat().coerceIn(0.85f, 1.35f)
            val lyricsCenterAlign = root.optBoolean("lyricsCenterAlign", false)
            val lyricsProviderPref = runCatching {
                LyricsProviderPref.valueOf(root.optString("lyricsProviderPref", LyricsProviderPref.AUTO.name))
            }.getOrDefault(LyricsProviderPref.AUTO)
            val normalizeVol = root.optBoolean("normalizeVolumeEnabled", true)
            val skipSilence = root.optBoolean("skipSilenceEnabled", false)
            val autoplayEnabled = root.optBoolean("autoplayEnabled", true)
            val preferAudioOnly = root.optBoolean("preferAudioOnly", true)
            val adBlockEnabled = root.optBoolean("adBlockEnabled", true)
            val stripTrackingEnabled = root.optBoolean("stripTrackingEnabled", true)
            val sponsorBlockEnabled = root.optBoolean("sponsorBlockEnabled", true)
            val sponsorCategories = root.optJSONArray("sponsorBlockCategories")?.let { arr ->
                buildSet {
                    for (i in 0 until arr.length()) {
                        arr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
            } ?: setOf("sponsor", "intro", "outro", "music_offtopic")
            val artworkCacheMaxMb = root.optInt("artworkCacheMaxMb", 40).coerceIn(10, 250)
            val lyricsCacheMaxMb = root.optInt("lyricsCacheMaxMb", 4).coerceIn(2, 24)
            val regionOverride = root.optString("regionOverride").takeIf { it.isNotBlank() && it != "null" }
            val languageOverride = root.optString("languageOverride").takeIf { it.isNotBlank() && it != "null" }
            val playerLayout = runCatching {
                PlayerLayoutStyle.valueOf(root.optString("playerLayout", PlayerLayoutStyle.CLASSIC.name))
            }.getOrDefault(PlayerLayoutStyle.CLASSIC)

            val syncedPlaylists = root.optJSONArray("syncedAccountPlaylists")?.toBrowseItemList().orEmpty()
            val syncedAlbums = root.optJSONArray("syncedAlbums")?.toBrowseItemList().orEmpty()
            val syncedArtists = root.optJSONArray("syncedArtists")?.toBrowseItemList().orEmpty()
            val syncedHistory = root.optJSONArray("syncedHistory")?.toTrackList().orEmpty()

            MusicLibrarySnapshot(
                likedTracks = liked,
                dislikedIds = dislikedIds,
                playlists = playlists,
                history = history,
                playCounts = playCounts,
                offlinePaths = offlinePaths,
                trackFx = trackFx,
                searchHistory = searchHistory,
                lyricOffsets = lyricOffsets,
                streamingQuality = quality,
                streamWifiOnly = streamWifiOnly,
                crossfadeSec = crossfade,
                gaplessEnabled = gapless,
                romanizeLyrics = romanize,
                blurInactiveLyrics = blur,
                showLyricsTranslation = showTranslation,
                lyricsFontScale = lyricsFontScale,
                lyricsCenterAlign = lyricsCenterAlign,
                lyricsProviderPref = lyricsProviderPref,
                normalizeVolumeEnabled = normalizeVol,
                skipSilenceEnabled = skipSilence,
                autoplayEnabled = autoplayEnabled,
                preferAudioOnly = preferAudioOnly,
                adBlockEnabled = adBlockEnabled,
                stripTrackingEnabled = stripTrackingEnabled,
                sponsorBlockEnabled = sponsorBlockEnabled,
                sponsorBlockCategories = sponsorCategories,
                artworkCacheMaxMb = artworkCacheMaxMb,
                lyricsCacheMaxMb = lyricsCacheMaxMb,
                regionOverride = regionOverride,
                languageOverride = languageOverride,
                playerLayout = playerLayout,
                syncedAccountPlaylists = syncedPlaylists,
                syncedAlbums = syncedAlbums,
                syncedArtists = syncedArtists,
                syncedHistory = syncedHistory,
            )
        }.getOrDefault(MusicLibrarySnapshot())
    }

    suspend fun save(snapshot: MusicLibrarySnapshot) = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject().apply {
                put("liked", snapshot.likedTracks.toJsonArray())
                put("dislikedIds", JSONArray().apply { snapshot.dislikedIds.forEach(::put) })
                put("history", snapshot.history.take(100).toJsonArray())
                put(
                    "playlists",
                    JSONArray().apply {
                        snapshot.playlists.forEach { p ->
                            put(
                                JSONObject().apply {
                                    put("id", p.id)
                                    put("name", p.name)
                                    put("createdAtMs", p.createdAtMs)
                                    put("tracks", p.tracks.toJsonArray())
                                },
                            )
                        }
                    },
                )
                put(
                    "playCounts",
                    JSONObject().apply {
                        snapshot.playCounts.forEach { (k, v) -> put(k, v) }
                    },
                )
                put(
                    "offlinePaths",
                    JSONObject().apply {
                        snapshot.offlinePaths.forEach { (k, v) -> put(k, v) }
                    },
                )
                put(
                    "trackFx",
                    JSONObject().apply {
                        snapshot.trackFx.forEach { (k, mem) ->
                            put(
                                k,
                                JSONObject().apply {
                                    put("fx", mem.fxPreset.name)
                                    put("eq", mem.eqPreset.name)
                                    if (mem.customBandLevels != null) {
                                        put("bands", JSONArray().apply { mem.customBandLevels.forEach(::put) })
                                    }
                                    if (mem.bassBoostStrength != null) {
                                        put("bass", mem.bassBoostStrength)
                                    }
                                },
                            )
                        }
                    },
                )
                put("searchHistory", JSONArray().apply { snapshot.searchHistory.take(20).forEach(::put) })
                put(
                    "lyricOffsets",
                    JSONObject().apply {
                        snapshot.lyricOffsets.forEach { (k, v) -> put(k, v) }
                    },
                )
                put("streamingQuality", snapshot.streamingQuality.name)
                put("streamWifiOnly", snapshot.streamWifiOnly)
                put("crossfadeSec", snapshot.crossfadeSec.coerceIn(0, 12))
                put("gaplessEnabled", snapshot.gaplessEnabled)
                put("romanizeLyrics", snapshot.romanizeLyrics)
                put("blurInactiveLyrics", snapshot.blurInactiveLyrics)
                put("showLyricsTranslation", snapshot.showLyricsTranslation)
                put("lyricsFontScale", snapshot.lyricsFontScale.toDouble())
                put("lyricsCenterAlign", snapshot.lyricsCenterAlign)
                put("lyricsProviderPref", snapshot.lyricsProviderPref.name)
                put("normalizeVolumeEnabled", snapshot.normalizeVolumeEnabled)
                put("skipSilenceEnabled", snapshot.skipSilenceEnabled)
                put("autoplayEnabled", snapshot.autoplayEnabled)
                put("preferAudioOnly", snapshot.preferAudioOnly)
                put("adBlockEnabled", snapshot.adBlockEnabled)
                put("stripTrackingEnabled", snapshot.stripTrackingEnabled)
                put("sponsorBlockEnabled", snapshot.sponsorBlockEnabled)
                put("sponsorBlockCategories", JSONArray().apply { snapshot.sponsorBlockCategories.forEach(::put) })
                put("artworkCacheMaxMb", snapshot.artworkCacheMaxMb.coerceIn(10, 250))
                put("lyricsCacheMaxMb", snapshot.lyricsCacheMaxMb.coerceIn(2, 24))
                put("regionOverride", snapshot.regionOverride ?: JSONObject.NULL)
                put("languageOverride", snapshot.languageOverride ?: JSONObject.NULL)
                put("playerLayout", snapshot.playerLayout.name)
                put("syncedAccountPlaylists", snapshot.syncedAccountPlaylists.toBrowseJsonArray())
                put("syncedAlbums", snapshot.syncedAlbums.toBrowseJsonArray())
                put("syncedArtists", snapshot.syncedArtists.toBrowseJsonArray())
                put("syncedHistory", snapshot.syncedHistory.take(100).toJsonArray())
            }
            val tmp = File(filesDir, "music_library.json.tmp")
            tmp.writeText(root.toString())
            if (libraryFile.exists()) libraryFile.delete()
            if (!tmp.renameTo(libraryFile)) {
                tmp.copyTo(libraryFile, overwrite = true)
                tmp.delete()
            }
        }
    }

    suspend fun cleanupOrphanedParts(): Long = withContext(Dispatchers.IO) {
        offlineDir.listFiles()?.forEach { f ->
            if (f.name.endsWith(".part") || f.length() < 1024L) {
                runCatching { f.delete() }
            }
        }
        offlineTotalBytes()
    }

    fun tempPartsBytes(): Long =
        offlineDir.listFiles()?.filter { it.name.endsWith(".part") || it.length() < 1024L }?.sumOf { it.length() } ?: 0L

    fun offlineTotalBytes(): Long =
        offlineDir.listFiles()?.filter { !it.name.endsWith(".part") && it.length() >= 1024L }?.sumOf { it.length() } ?: 0L

    suspend fun deleteAllOfflineFiles() = withContext(Dispatchers.IO) {
        offlineDir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    fun offlineFileFor(videoId: String, mimeType: String = "audio/mp4"): File {
        val safe = videoId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val ext = extensionForMime(mimeType)
        return File(offlineDir, "$safe.$ext")
    }

    fun extensionForMime(mimeType: String): String {
        val m = mimeType.lowercase()
        return when {
            m.contains("webm") || m.contains("opus") -> "webm"
            m.contains("ogg") || m.contains("vorbis") -> "ogg"
            m.contains("mpeg") || m.contains("mp3") -> "mp3"
            m.contains("flac") -> "flac"
            m.contains("mp4") || m.contains("m4a") || m.contains("aac") -> "m4a"
            else -> "m4a"
        }
    }

    fun exportPlaylistJson(playlist: MusicPlaylist): String =
        JSONObject().apply {
            put("format", "vaultline_playlist_v1")
            put("id", playlist.id)
            put("name", playlist.name)
            put("createdAtMs", playlist.createdAtMs)
            put("tracks", playlist.tracks.toJsonArray())
        }.toString(2)

    fun exportPlaylistM3u(playlist: MusicPlaylist): String = buildString {
        appendLine("#EXTM3U")
        appendLine("#PLAYLIST:${playlist.name}")
        for (t in playlist.tracks) {
            val sec = (t.durationMs / 1000L).coerceAtLeast(-1L)
            val label = if (t.artist.isNotBlank()) "${t.artist} - ${t.title}" else t.title
            appendLine("#EXTINF:$sec,$label")
            appendLine(t.localUri ?: "https://music.youtube.com/watch?v=${t.videoId}")
        }
    }

    fun importPlaylistContent(raw: String, fallbackName: String = "Imported Playlist"): MusicPlaylist? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("{")) {
            return runCatching {
                val obj = JSONObject(trimmed)
                val name = obj.optString("name", fallbackName).ifBlank { fallbackName }
                val tracks = obj.optJSONArray("tracks")?.toTrackList().orEmpty()
                if (tracks.isEmpty()) null
                else MusicPlaylist(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    tracks = tracks,
                )
            }.getOrNull()
        }
        // Parse M3U / M3U8
        var playlistName = fallbackName
        var pendingTitle: String? = null
        var pendingArtist = ""
        var pendingDurationMs = 0L
        val tracks = mutableListOf<MusicTrack>()
        for (line in trimmed.lineSequence()) {
            val l = line.trim()
            if (l.isEmpty()) continue
            when {
                l.startsWith("#PLAYLIST:", ignoreCase = true) -> {
                    playlistName = l.substringAfter(":").trim().ifBlank { fallbackName }
                }
                l.startsWith("#EXTINF:", ignoreCase = true) -> {
                    val afterColon = l.substringAfter(":")
                    val durSec = afterColon.substringBefore(",").trim().toLongOrNull() ?: 0L
                    pendingDurationMs = durSec.coerceAtLeast(0L) * 1000L
                    val meta = afterColon.substringAfter(",", "").trim()
                    if (meta.contains(" - ")) {
                        pendingArtist = meta.substringBefore(" - ").trim()
                        pendingTitle = meta.substringAfter(" - ").trim()
                    } else {
                        pendingTitle = meta.ifBlank { null }
                        pendingArtist = ""
                    }
                }
                !l.startsWith("#") -> {
                    val vid = Regex("[?&]v=([A-Za-z0-9_-]{6,})").find(l)?.groupValues?.getOrNull(1)
                        ?: Regex("youtu\\.be/([A-Za-z0-9_-]{6,})").find(l)?.groupValues?.getOrNull(1)
                        ?: if (l.startsWith("content://") || l.startsWith("file://")) "local_${l.hashCode()}" else null
                    if (vid != null) {
                        tracks.add(
                            MusicTrack(
                                videoId = vid,
                                title = pendingTitle ?: vid,
                                artist = pendingArtist,
                                durationMs = pendingDurationMs,
                                localUri = if (l.startsWith("content://") || l.startsWith("file://")) l else null,
                            ),
                        )
                    }
                    pendingTitle = null
                    pendingArtist = ""
                    pendingDurationMs = 0L
                }
            }
        }
        return if (tracks.isEmpty()) null else MusicPlaylist(
            id = UUID.randomUUID().toString(),
            name = playlistName,
            tracks = tracks,
        )
    }

    private fun List<MusicTrack>.toJsonArray(): JSONArray = JSONArray().apply {
        forEach { t ->
            put(
                JSONObject().apply {
                    put("videoId", t.videoId)
                    put("title", t.title)
                    put("artist", t.artist)
                    put("album", t.album ?: JSONObject.NULL)
                    put("artistId", t.artistId ?: JSONObject.NULL)
                    put("albumId", t.albumId ?: JSONObject.NULL)
                    put("durationText", t.durationText ?: JSONObject.NULL)
                    put("durationMs", t.durationMs)
                    put("thumbnailUrl", t.thumbnailUrl ?: JSONObject.NULL)
                    put("isVideo", t.isVideo)
                    put("localUri", t.localUri ?: JSONObject.NULL)
                },
            )
        }
    }

    private fun JSONArray.toTrackList(): List<MusicTrack> = buildList {
        for (i in 0 until length()) {
            val o = optJSONObject(i) ?: continue
            val vid = o.optString("videoId")
            if (vid.isBlank()) continue
            add(
                MusicTrack(
                    videoId = vid,
                    title = o.optString("title", "Unknown"),
                    artist = o.optString("artist", ""),
                    album = o.optString("album").takeIf { it.isNotBlank() && it != "null" },
                    artistId = o.optString("artistId").takeIf { it.isNotBlank() && it != "null" },
                    albumId = o.optString("albumId").takeIf { it.isNotBlank() && it != "null" },
                    durationText = o.optString("durationText").takeIf { it.isNotBlank() && it != "null" },
                    durationMs = o.optLong("durationMs", 0L),
                    thumbnailUrl = o.optString("thumbnailUrl").takeIf { it.isNotBlank() && it != "null" },
                    isVideo = o.optBoolean("isVideo", false),
                    localUri = o.optString("localUri").takeIf { it.isNotBlank() && it != "null" },
                ),
            )
        }
    }

    private fun List<MusicBrowseItem>.toBrowseJsonArray(): JSONArray = JSONArray().apply {
        forEach { b ->
            put(
                JSONObject().apply {
                    put("id", b.id)
                    put("title", b.title)
                    put("subtitle", b.subtitle)
                    put("thumbnailUrl", b.thumbnailUrl ?: JSONObject.NULL)
                    put("kind", b.kind.name)
                },
            )
        }
    }

    private fun JSONArray.toBrowseItemList(): List<MusicBrowseItem> = buildList {
        for (i in 0 until length()) {
            val o = optJSONObject(i) ?: continue
            val id = o.optString("id")
            if (id.isBlank()) continue
            val kind = runCatching { MusicItemKind.valueOf(o.optString("kind")) }.getOrDefault(MusicItemKind.PLAYLIST)
            add(
                MusicBrowseItem(
                    id = id,
                    title = o.optString("title", ""),
                    subtitle = o.optString("subtitle", ""),
                    thumbnailUrl = o.optString("thumbnailUrl").takeIf { it.isNotBlank() && it != "null" },
                    kind = kind,
                ),
            )
        }
    }
}
