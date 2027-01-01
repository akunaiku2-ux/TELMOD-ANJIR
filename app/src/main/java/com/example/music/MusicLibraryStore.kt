/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Penyimpanan atomik JSON lokal (filesDir/music_library.json) buat lagu disukai/dislike, playlist kustom, ekspor/impor JSON & M3U, riwayat pencarian, offset lirik, kualitas streaming, crossfade, preferensi layout pemutar, koleksi akun tersinkron, memori FX/EQ per lagu, verifikasi batas folder kanonik buat file audio offline, dan snapshot antrean
 * (music_queue.json) buat restore antrean lintas process-death.
 */

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class MusicLibraryStore(private val filesDir: File) {
    private val libraryFile = File(filesDir, "music_library.json")
    private val backupFile = File(filesDir, "music_library.json.bak")
    private val queueFile = File(filesDir, "music_queue.json")
    private val queueBackupFile = File(filesDir, "music_queue.json.bak")
    // Semua save diserialisasi lewat mutex ini: ViewModel menembakkan save tanpa antrian,
    // dan dua write bersamaan ke tmp yang sama bikin JSON korup / rename nyangkut setengah.
    private val saveMutex = Mutex()
    val offlineDir = File(filesDir, "music_offline").apply { mkdirs() }

    suspend fun load(): MusicLibrarySnapshot = withContext(Dispatchers.IO) {
        if (!libraryFile.exists()) {
            // File utama hilang (crash di celah save): .bak masih bisa menyelamatkan library.
            val fromBak = runCatching {
                if (backupFile.exists()) parseSnapshotJson(JSONObject(backupFile.readText()), validateOfflineFiles = true) else null
            }.getOrNull()
            return@withContext fromBak ?: MusicLibrarySnapshot()
        }
        val parsed = runCatching {
            parseSnapshotJson(JSONObject(libraryFile.readText()), validateOfflineFiles = true)
        }.getOrNull()
        if (parsed != null) return@withContext parsed
        // File utama korup: coba salinan .bak dari save terakhir yang sukses, JANGAN langsung
        // kosongkan semuanya — save berikutnya bakal menimpa file korup dengan default dan
        // liked/playlist hilang permanen (bug lama: getOrDefault(empty)).
        val fromBackup = runCatching {
            if (backupFile.exists()) {
                parseSnapshotJson(JSONObject(backupFile.readText()), validateOfflineFiles = true)
            } else null
        }.getOrNull()
        if (fromBackup != null) {
            runCatching { backupFile.copyTo(libraryFile, overwrite = true) }
            return@withContext fromBackup
        }
        // Kedua file tidak terbaca: arsipkan file korup sebagai bukti, jangan dibuang diam-diam.
        runCatching {
            libraryFile.copyTo(File(filesDir, "music_library.json.corrupt-${System.currentTimeMillis()}"), overwrite = false)
        }
        MusicLibrarySnapshot()
    }

    private fun parseSnapshotJson(root: JSONObject, validateOfflineFiles: Boolean): MusicLibrarySnapshot {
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
        if (validateOfflineFiles) {
            root.optJSONObject("offlinePaths")?.let { obj ->
                obj.keys().forEach { k ->
                    val path = obj.optString(k)
                    if (path.isNotBlank() && isInsideOfflineDir(path) && File(path).exists()) {
                        offlinePaths[k] = path
                    }
                }
            }
        }
        // Metadata offline hanya dipertahankan buat videoId yang path-nya valid saat ini.
        val offlineTrackMetas = root.optJSONArray("offlineTrackMetas")?.toTrackList()
            ?.filter { it.videoId in offlinePaths }
            ?.associateBy { it.videoId }
            .orEmpty()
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
        val qualityWifi = if (root.has("streamingQualityWifi")) {
            runCatching { StreamingQuality.valueOf(root.optString("streamingQualityWifi")) }.getOrDefault(quality)
        } else {
            if (root.has("streamingQuality")) quality else StreamingQuality.HIGH
        }
        val qualityCellular = if (root.has("streamingQualityCellular")) {
            runCatching { StreamingQuality.valueOf(root.optString("streamingQualityCellular")) }.getOrDefault(quality)
        } else {
            quality
        }
        val directSourceStream = root.optBoolean("directSourceStream", true)
        val streamWifiOnly = root.optBoolean("streamWifiOnly", rawQuality == "WIFI_ONLY")
        val crossfade = root.optInt("crossfadeSec", 0).coerceIn(0, 12)
        val gapless = root.optBoolean("gaplessEnabled", true)
        val romanize = root.optBoolean("romanizeLyrics", false)
        val blur = root.optBoolean("blurInactiveLyrics", true)
        val karaokeLyrics = root.optBoolean("karaokeLyricsEnabled", true)
        val lyricsFontScale = root.optDouble("lyricsFontScale", 1.0).toFloat().coerceIn(0.85f, 1.35f)
        val lyricsCenterAlign = root.optBoolean("lyricsCenterAlign", false)
        val lyricsProviderPref = runCatching {
            LyricsProviderPref.valueOf(root.optString("lyricsProviderPref", LyricsProviderPref.AUTO.name))
        }.getOrDefault(LyricsProviderPref.AUTO)
        val lyricsFontStyle = runCatching {
            LyricsFontStyle.valueOf(root.optString("lyricsFontStyle", LyricsFontStyle.DEFAULT.name))
        }.getOrDefault(LyricsFontStyle.DEFAULT)
        val hideLyricsPreview = root.optBoolean("hideLyricsPreview", false)
        val reduceAnimation = root.optBoolean("reduceAnimation", false)
        val reduceDynamicBlur = root.optBoolean("reduceDynamicBlur", false)
        val disableBlendEffects = root.optBoolean("disableBlendEffects", false)
        val fullscreenCoverArt = root.optBoolean("fullscreenCoverArt", true)
        val coverArt4By3 = root.optBoolean("coverArt4By3", false)
        val fullscreenAlbumCover = root.optBoolean("fullscreenAlbumCover", false)
        val showTotalDuration = root.optBoolean("showTotalDuration", false)
        val playerThemeMode = runCatching {
            PlayerThemeMode.valueOf(root.optString("playerThemeMode", PlayerThemeMode.DEFAULT.name))
        }.getOrDefault(PlayerThemeMode.DEFAULT)
        val showNotifFavorite = root.optBoolean("showNotifFavorite", true)
        val showNotifShuffle = root.optBoolean("showNotifShuffle", true)
        val showLockScreenArt = root.optBoolean("showLockScreenArt", true)
        val notifSeekEnabled = root.optBoolean("notifSeekEnabled", true)
        val autoLoadLocalAudio = root.optBoolean("autoLoadLocalAudio", false)
        val normalizeVol = root.optBoolean("normalizeVolumeEnabled", true)
        val disableLoudnessOnSpeaker = root.optBoolean("disableLoudnessOnSpeaker", true)
        val skipSilence = root.optBoolean("skipSilenceEnabled", false)
        val outputPrecisionFloat = root.optBoolean("outputPrecisionFloat", false)
        val preferUsbDac = root.optBoolean("preferUsbDac", false)
        val smartTrackBuffering = root.optBoolean("smartTrackBuffering", false)
        val hapticFeedbackEnabled = root.optBoolean("hapticFeedbackEnabled", true)
        val fadeOutBeforePause = root.optBoolean("fadeOutBeforePause", false)
        val autoPlayOnBluetooth = root.optBoolean("autoPlayOnBluetooth", false)
        val spatialAudioEnabled = root.optBoolean("spatialAudioEnabled", false)
        val stereoBalance = root.optDouble("stereoBalance", 0.0).toFloat().coerceIn(-1f, 1f)
        val eqEnabled = root.optBoolean("eqEnabled", false)
        val eqPreset = runCatching {
            EqPreset.valueOf(root.optString("eqPreset", EqPreset.FLAT.name))
        }.getOrDefault(EqPreset.FLAT)
        val eqBandLevels = root.optJSONArray("eqBandLevels")?.let { arr ->
            List(arr.length()) { idx -> arr.optInt(idx, 0).coerceIn(-12, 12) }
        }?.takeIf { it.isNotEmpty() } ?: listOf(0, 0, 0, 0, 0)
        val bassBoostStrength = root.optInt("bassBoostStrength", 0).coerceIn(0, 1000)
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

        return MusicLibrarySnapshot(
            likedTracks = liked,
            dislikedIds = dislikedIds,
            playlists = playlists,
            history = history,
            playCounts = playCounts,
            offlinePaths = offlinePaths,
            offlineTrackMetas = offlineTrackMetas,
            trackFx = trackFx,
            searchHistory = searchHistory,
            lyricOffsets = lyricOffsets,
            streamingQuality = quality,
            streamingQualityWifi = qualityWifi,
            streamingQualityCellular = qualityCellular,
            directSourceStream = directSourceStream,
            streamWifiOnly = streamWifiOnly,
            crossfadeSec = crossfade,
            gaplessEnabled = gapless,
            romanizeLyrics = romanize,
            blurInactiveLyrics = blur,
            karaokeLyricsEnabled = karaokeLyrics,
            lyricsFontScale = lyricsFontScale,
            lyricsCenterAlign = lyricsCenterAlign,
            lyricsProviderPref = lyricsProviderPref,
            lyricsFontStyle = lyricsFontStyle,
            hideLyricsPreview = hideLyricsPreview,
            reduceAnimation = reduceAnimation,
            reduceDynamicBlur = reduceDynamicBlur,
            disableBlendEffects = disableBlendEffects,
            fullscreenCoverArt = fullscreenCoverArt,
            coverArt4By3 = coverArt4By3,
            fullscreenAlbumCover = fullscreenAlbumCover,
            showTotalDuration = showTotalDuration,
            playerThemeMode = playerThemeMode,
            showNotifFavorite = showNotifFavorite,
            showNotifShuffle = showNotifShuffle,
            showLockScreenArt = showLockScreenArt,
            notifSeekEnabled = notifSeekEnabled,
            autoLoadLocalAudio = autoLoadLocalAudio,
            normalizeVolumeEnabled = normalizeVol,
            disableLoudnessOnSpeaker = disableLoudnessOnSpeaker,
            skipSilenceEnabled = skipSilence,
            outputPrecisionFloat = outputPrecisionFloat,
            preferUsbDac = preferUsbDac,
            smartTrackBuffering = smartTrackBuffering,
            hapticFeedbackEnabled = hapticFeedbackEnabled,
            fadeOutBeforePause = fadeOutBeforePause,
            autoPlayOnBluetooth = autoPlayOnBluetooth,
            spatialAudioEnabled = spatialAudioEnabled,
            stereoBalance = stereoBalance,
            eqEnabled = eqEnabled,
            eqPreset = eqPreset,
            eqBandLevels = eqBandLevels,
            bassBoostStrength = bassBoostStrength,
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
    }

    private fun serializeSnapshotJson(snapshot: MusicLibrarySnapshot, includeOfflinePaths: Boolean): JSONObject =
        JSONObject().apply {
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
            if (includeOfflinePaths) {
                put(
                    "offlinePaths",
                    JSONObject().apply {
                        snapshot.offlinePaths.forEach { (k, v) -> put(k, v) }
                    },
                )
                put("offlineTrackMetas", snapshot.offlineTrackMetas.values.toList().toJsonArray())
            }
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
            put("streamingQualityWifi", snapshot.streamingQualityWifi.name)
            put("streamingQualityCellular", snapshot.streamingQualityCellular.name)
            put("directSourceStream", snapshot.directSourceStream)
            put("streamWifiOnly", snapshot.streamWifiOnly)
            put("crossfadeSec", snapshot.crossfadeSec.coerceIn(0, 12))
            put("gaplessEnabled", snapshot.gaplessEnabled)
            put("romanizeLyrics", snapshot.romanizeLyrics)
            put("blurInactiveLyrics", snapshot.blurInactiveLyrics)
            put("karaokeLyricsEnabled", snapshot.karaokeLyricsEnabled)
            put("lyricsFontScale", snapshot.lyricsFontScale.toDouble())
            put("lyricsCenterAlign", snapshot.lyricsCenterAlign)
            put("lyricsProviderPref", snapshot.lyricsProviderPref.name)
            put("lyricsFontStyle", snapshot.lyricsFontStyle.name)
            put("hideLyricsPreview", snapshot.hideLyricsPreview)
            put("reduceAnimation", snapshot.reduceAnimation)
            put("reduceDynamicBlur", snapshot.reduceDynamicBlur)
            put("disableBlendEffects", snapshot.disableBlendEffects)
            put("fullscreenCoverArt", snapshot.fullscreenCoverArt)
            put("coverArt4By3", snapshot.coverArt4By3)
            put("fullscreenAlbumCover", snapshot.fullscreenAlbumCover)
            put("showTotalDuration", snapshot.showTotalDuration)
            put("playerThemeMode", snapshot.playerThemeMode.name)
            put("showNotifFavorite", snapshot.showNotifFavorite)
            put("showNotifShuffle", snapshot.showNotifShuffle)
            put("showLockScreenArt", snapshot.showLockScreenArt)
            put("notifSeekEnabled", snapshot.notifSeekEnabled)
            put("autoLoadLocalAudio", snapshot.autoLoadLocalAudio)
            put("normalizeVolumeEnabled", snapshot.normalizeVolumeEnabled)
            put("disableLoudnessOnSpeaker", snapshot.disableLoudnessOnSpeaker)
            put("skipSilenceEnabled", snapshot.skipSilenceEnabled)
            put("outputPrecisionFloat", snapshot.outputPrecisionFloat)
            put("preferUsbDac", snapshot.preferUsbDac)
            put("smartTrackBuffering", snapshot.smartTrackBuffering)
            put("hapticFeedbackEnabled", snapshot.hapticFeedbackEnabled)
            put("fadeOutBeforePause", snapshot.fadeOutBeforePause)
            put("autoPlayOnBluetooth", snapshot.autoPlayOnBluetooth)
            put("spatialAudioEnabled", snapshot.spatialAudioEnabled)
            put("stereoBalance", snapshot.stereoBalance.coerceIn(-1f, 1f).toDouble())
            put("eqEnabled", snapshot.eqEnabled)
            put("eqPreset", snapshot.eqPreset.name)
            put("eqBandLevels", JSONArray().apply { snapshot.eqBandLevels.forEach(::put) })
            put("bassBoostStrength", snapshot.bassBoostStrength.coerceIn(0, 1000))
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

    fun exportFullBackupJson(snapshot: MusicLibrarySnapshot): String =
        serializeSnapshotJson(snapshot, includeOfflinePaths = false).apply {
            put("format", "vaultline_music_backup_v1")
            put("exportedAtMs", System.currentTimeMillis())
        }.toString(2)

    fun importFullBackupJson(raw: String, current: MusicLibrarySnapshot): MusicLibrarySnapshot? =
        runCatching {
            val trimmed = raw.trim()
            if (!trimmed.startsWith("{")) return@runCatching null
            val root = JSONObject(trimmed)
            val format = root.optString("format")
            val looksLikeBackup = format == "vaultline_music_backup_v1" ||
                root.has("liked") || root.has("playlists") || root.has("streamingQualityWifi")
            if (!looksLikeBackup) return@runCatching null
            val parsed = parseSnapshotJson(root, validateOfflineFiles = false)
            // Keep existing verified local offline downloads intact on restore.
            parsed.copy(offlinePaths = current.offlinePaths, offlineTrackMetas = current.offlineTrackMetas)
        }.getOrNull()

    suspend fun save(snapshot: MusicLibrarySnapshot) = withContext(Dispatchers.IO) {
        // Serialized + atomik beneran: tulis ke tmp unik, fsync, rotasi file lama ke .bak,
        // baru rename menimpa. Versi lama menghapus libraryFile DULU sebelum rename — crash
        // di celah itu (atau save bersamaan) bikin seluruh library, liked, playlist, dan
        // preferensi hilang tanpa jejak.
        saveMutex.withLock {
            runCatching {
                val root = serializeSnapshotJson(snapshot, includeOfflinePaths = true)
                val tmp = File(filesDir, "music_library.json.${System.nanoTime()}.tmp")
                try {
                    FileOutputStream(tmp).use { out ->
                        out.write(root.toString().toByteArray(Charsets.UTF_8))
                        out.flush()
                        runCatching { out.fd.sync() }
                    }
                    if (libraryFile.exists()) {
                        runCatching { libraryFile.copyTo(backupFile, overwrite = true) }
                    }
                    if (!tmp.renameTo(libraryFile)) {
                        tmp.copyTo(libraryFile, overwrite = true)
                        tmp.delete()
                    }
                } finally {
                    runCatching { if (tmp.exists()) tmp.delete() }
                }
            }
        }
    }

    /**
     * Persist snapshot antrean secara atomik (pola sama seperti save() library:
     * tmp unik + fsync + rotasi .bak + rename, terserialisasi di saveMutex). Antrean
     * dibatasi 500 lagu pertama agar file tidak pernah tumbuh tak terbatas; indeks
     * dijepit ke rentang valid supaya snapshot basi tak bisa memulihkan indeks liar.
     */
    suspend fun saveQueueSnapshot(snapshot: MusicQueueSnapshot) = withContext(Dispatchers.IO) {
        saveMutex.withLock {
            runCatching {
                val cappedQueue = snapshot.queue.take(500)
                val root = JSONObject().apply {
                    put("v", 1)
                    put("queue", cappedQueue.toJsonArray())
                    put("index", snapshot.index.coerceIn(-1, cappedQueue.lastIndex))
                    put("shuffleEnabled", snapshot.shuffleEnabled)
                    put("repeatMode", snapshot.repeatMode.name)
                    put("positionMs", snapshot.positionMs.coerceAtLeast(0L))
                }
                val tmp = File(filesDir, "music_queue.json.${System.nanoTime()}.tmp")
                try {
                    FileOutputStream(tmp).use { out ->
                        out.write(root.toString().toByteArray(Charsets.UTF_8))
                        out.flush()
                        runCatching { out.fd.sync() }
                    }
                    if (queueFile.exists()) {
                        runCatching { queueFile.copyTo(queueBackupFile, overwrite = true) }
                    }
                    if (!tmp.renameTo(queueFile)) {
                        tmp.copyTo(queueFile, overwrite = true)
                        tmp.delete()
                    }
                } finally {
                    runCatching { if (tmp.exists()) tmp.delete() }
                }
            }
        }
    }

    /** Muat snapshot antrean; file utama korup/hilang jatuh ke .bak. Null bila tak ada antrean valid. */
    suspend fun loadQueueSnapshot(): MusicQueueSnapshot? = withContext(Dispatchers.IO) {
        parseQueueSnapshotFile(queueFile) ?: parseQueueSnapshotFile(queueBackupFile)
    }

    private fun parseQueueSnapshotFile(file: File): MusicQueueSnapshot? = runCatching {
        if (!file.exists()) return@runCatching null
        val root = JSONObject(file.readText())
        val queue = root.optJSONArray("queue")?.toTrackList().orEmpty()
        if (queue.isEmpty()) return@runCatching null
        val repeatMode = runCatching { RepeatMode.valueOf(root.optString("repeatMode", RepeatMode.OFF.name)) }
            .getOrDefault(RepeatMode.OFF)
        MusicQueueSnapshot(
            queue = queue,
            index = root.optInt("index", -1).coerceIn(-1, queue.lastIndex),
            shuffleEnabled = root.optBoolean("shuffleEnabled", false),
            repeatMode = repeatMode,
            positionMs = root.optLong("positionMs", 0L).coerceAtLeast(0L),
        )
    }.getOrNull()

    suspend fun cleanupOrphanedParts(): Long = withContext(Dispatchers.IO) {
        offlineDir.listFiles()?.forEach { f ->
            // Hanya file .part (unduhan gagal setengah jalan) yang dibuang: file utuh
            // berukuran kecil (klip pendek) sah dan jangan ikut terhapus.
            if (f.name.endsWith(".part")) {
                runCatching { f.delete() }
            }
        }
        offlineTotalBytes()
    }

    fun tempPartsBytes(): Long =
        offlineDir.listFiles()?.filter { it.name.endsWith(".part") }?.sumOf { it.length() } ?: 0L

    fun offlineTotalBytes(): Long =
        offlineDir.listFiles()?.filter { !it.name.endsWith(".part") }?.sumOf { it.length() } ?: 0L

    suspend fun deleteAllOfflineFiles() = withContext(Dispatchers.IO) {
        offlineDir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    fun isInsideOfflineDir(path: String): Boolean = runCatching {
        val base = offlineDir.canonicalPath + File.separator
        File(path).canonicalPath.startsWith(base)
    }.getOrDefault(false)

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
                    put("setVideoId", t.setVideoId ?: JSONObject.NULL)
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
                    setVideoId = o.optString("setVideoId").takeIf { it.isNotBlank() && it != "null" },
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
