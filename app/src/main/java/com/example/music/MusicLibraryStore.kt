/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Penyimpanan atomik JSON lokal (filesDir/music_library.json) buat lagu disukai, playlist kustom, riwayat putar, statistik play count, peta file offline, dan memori FX/EQ per lagu biar settingan speed/bass tiap lagu nggak hilang.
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
                    trackFx[k] = TrackFxMemory(fxPreset = fx, eqPreset = eq)
                }
            }
            MusicLibrarySnapshot(
                likedTracks = liked,
                playlists = playlists,
                history = history,
                playCounts = playCounts,
                offlinePaths = offlinePaths,
                trackFx = trackFx,
            )
        }.getOrDefault(MusicLibrarySnapshot())
    }

    suspend fun save(snapshot: MusicLibrarySnapshot) = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject().apply {
                put("liked", snapshot.likedTracks.toJsonArray())
                put("history", snapshot.history.take(80).toJsonArray())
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
                                },
                            )
                        }
                    },
                )
            }
            val tmp = File(filesDir, "music_library.json.tmp")
            tmp.writeText(root.toString())
            if (libraryFile.exists()) libraryFile.delete()
            tmp.renameTo(libraryFile)
        }
    }

    fun offlineFileFor(videoId: String): File {
        val safe = videoId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        return File(offlineDir, "$safe.m4a")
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
                ),
            )
        }
    }
}
