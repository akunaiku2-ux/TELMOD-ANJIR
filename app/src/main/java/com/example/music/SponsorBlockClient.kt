/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Klien SponsorBlock Kotlin murni adaptasi gaya BitChord buat ngambil segmen sponsor, intro, outro, dan non-musik langsung dari sponsor.ajay.app dengan cache LRU terbatas 64 lagu biar pemutaran bebas basa-basi.
 */

import android.util.LruCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object SponsorBlockClient {
    private val validVideoIdRegex = Regex("^[A-Za-z0-9_-]{6,20}$")
    private val cache = LruCache<String, List<SponsorBlockSegment>>(64)
    private const val MAX_RESPONSE_BYTES = 256 * 1024

    val DEFAULT_CATEGORIES = listOf("sponsor", "intro", "outro", "music_offtopic")

    suspend fun fetchSegments(
        videoId: String,
        categories: Set<String>,
    ): List<SponsorBlockSegment> = withContext(Dispatchers.IO) {
        if (!validVideoIdRegex.matches(videoId) || categories.isEmpty()) {
            return@withContext emptyList()
        }
        val sortedCats = categories.sorted()
        val cacheKey = "$videoId|${sortedCats.joinToString(",")}"
        cache.get(cacheKey)?.let { return@withContext it }

        val catsJson = JSONArray().apply { sortedCats.forEach { put(it) } }.toString()
        val url = "https://sponsor.ajay.app/api/skipSegments" +
            "?videoID=${URLEncoder.encode(videoId, "UTF-8")}" +
            "&categories=${URLEncoder.encode(catsJson, "UTF-8")}"

        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5_000
            readTimeout = 5_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "VaultlineMusic/1.0")
        }
        try {
            val code = conn.responseCode
            if (code == 404) {
                cache.put(cacheKey, emptyList())
                return@withContext emptyList()
            }
            if (code !in 200..299) {
                return@withContext emptyList()
            }
            val raw = readBoundedText(conn, MAX_RESPONSE_BYTES) ?: return@withContext emptyList()
            val arr = JSONArray(raw)
            val parsed = mutableListOf<SponsorBlockSegment>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val category = obj.optString("category").takeIf { it.isNotBlank() } ?: continue
                val seg = obj.optJSONArray("segment") ?: continue
                if (seg.length() < 2) continue
                val startSec = seg.optDouble(0, -1.0)
                val endSec = seg.optDouble(1, -1.0)
                if (startSec < 0.0 || endSec <= startSec + 0.5) continue
                parsed.add(
                    SponsorBlockSegment(
                        startMs = (startSec * 1000.0).toLong(),
                        endMs = (endSec * 1000.0).toLong(),
                        category = category,
                    ),
                )
            }
            val result = parsed.sortedBy { it.startMs }
            cache.put(cacheKey, result)
            result
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            emptyList()
        } finally {
            conn.disconnect()
        }
    }

    fun clearCache() {
        cache.evictAll()
    }

    private fun readBoundedText(conn: HttpURLConnection, maxBytes: Int): String? {
        val stream = conn.inputStream ?: return null
        val buf = ByteArray(4096)
        val out = java.io.ByteArrayOutputStream()
        var total = 0
        stream.use { input ->
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                total += n
                if (total > maxBytes) return null
                out.write(buf, 0, n)
            }
        }
        return out.toString("UTF-8")
    }
}
