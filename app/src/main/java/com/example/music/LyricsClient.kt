/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Klien lirik karaoke sinkron berbasis LRCLIB (get lalu fallback search) plus parser timestamp LRC [mm:ss.xx] biar lirik bisa auto-scroll dan diketuk langsung loncat ke detik lagu kayak di Aeri.
 */

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class LyricsResult(
    val synced: List<LyricLine> = emptyList(),
    val plain: String? = null,
)

class LyricsClient {
    private val lrcRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?\]""")

    suspend fun fetchLyrics(track: MusicTrack, innerTubeClient: InnerTubeClient? = null): LyricsResult =
        withContext(Dispatchers.IO) {
            val cleanTitle = cleanQuery(track.title)
            val cleanArtist = track.artist
                .substringBefore(" • ")
                .substringBefore(" · ")
                .substringBefore(",")
                .trim()
            val durationSec = (track.durationMs / 1000L).toInt().takeIf { it > 0 }

            // 1. Try exact LRCLIB /api/get
            val exact = runCatching { queryLrcLibGet(cleanTitle, cleanArtist, durationSec) }.getOrNull()
            if (exact != null && (exact.synced.isNotEmpty() || !exact.plain.isNullOrBlank())) {
                return@withContext exact
            }

            // 2. Fallback to LRCLIB /api/search
            val searched = runCatching { queryLrcLibSearch("$cleanTitle $cleanArtist") }.getOrNull()
            if (searched != null && (searched.synced.isNotEmpty() || !searched.plain.isNullOrBlank())) {
                return@withContext searched
            }

            // 3. Fallback to InnerTube lyrics tab
            val ytPlain = innerTubeClient?.let {
                runCatching { it.fetchLyricsPlain(track.videoId) }.getOrNull()
            }
            if (!ytPlain.isNullOrBlank()) {
                return@withContext LyricsResult(plain = ytPlain)
            }

            LyricsResult()
        }

    private fun cleanQuery(raw: String): String =
        raw.replace(Regex("""\((?:official|music|lyric|audio|mv|hd|4k|video)[^)]*\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\[(?:official|music|lyric|audio|mv|hd|4k|video)[^\]]*\]""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\bfeat\.?.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\bft\.?.*$""", RegexOption.IGNORE_CASE), "")
            .trim()

    private fun queryLrcLibGet(title: String, artist: String, durationSec: Int?): LyricsResult? {
        if (title.isBlank() || artist.isBlank()) return null
        val tEnc = URLEncoder.encode(title, "UTF-8")
        val aEnc = URLEncoder.encode(artist, "UTF-8")
        val durParam = if (durationSec != null) "&duration=$durationSec" else ""
        val url = "https://lrclib.net/api/get?track_name=$tEnc&artist_name=$aEnc$durParam"
        val body = httpGet(url) ?: return null
        val json = JSONObject(body)
        return parseLrcObject(json)
    }

    private fun queryLrcLibSearch(query: String): LyricsResult? {
        if (query.isBlank()) return null
        val qEnc = URLEncoder.encode(query.trim(), "UTF-8")
        val body = httpGet("https://lrclib.net/api/search?q=$qEnc") ?: return null
        val arr = JSONArray(body)
        if (arr.length() == 0) return null
        // Prefer first entry with synced lyrics
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val synced = obj.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }
            if (synced != null) return parseLrcObject(obj)
        }
        val first = arr.optJSONObject(0) ?: return null
        return parseLrcObject(first)
    }

    private fun parseLrcObject(obj: JSONObject): LyricsResult {
        val syncedRaw = obj.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }
        val plainRaw = obj.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }
        val lines = syncedRaw?.let { parseLrc(it) }.orEmpty()
        return LyricsResult(synced = lines, plain = plainRaw)
    }

    fun parseLrc(raw: String): List<LyricLine> {
        val result = mutableListOf<LyricLine>()
        for (line in raw.lineSequence()) {
            val matches = lrcRegex.findAll(line).toList()
            if (matches.isEmpty()) continue
            val text = line.replace(lrcRegex, "").trim()
            if (text.isEmpty()) continue
            for (m in matches) {
                val min = m.groupValues[1].toLongOrNull() ?: continue
                val sec = m.groupValues[2].toLongOrNull() ?: continue
                val fracStr = m.groupValues[3]
                val ms = when (fracStr.length) {
                    1 -> fracStr.toLongOrNull()?.times(100) ?: 0L
                    2 -> fracStr.toLongOrNull()?.times(10) ?: 0L
                    3 -> fracStr.toLongOrNull() ?: 0L
                    else -> 0L
                }
                result.add(LyricLine(timeMs = min * 60_000L + sec * 1000L + ms, text = text))
            }
        }
        return result.sortedBy { it.timeMs }
    }

    private fun httpGet(url: String): String? {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 10000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "VaultlineMusic/1.0 (Android)")
        }
        return try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }
}
