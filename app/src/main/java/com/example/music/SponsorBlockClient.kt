/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Klien SponsorBlock Kotlin murni adaptasi Aeri buat ngambil segmen skip dari sponsor.ajay.app: privasi dijaga pakai endpoint hash-prefix SHA-256 4 digit hex persis kayak extension resminya, cuma actionType=skip yang diproses (segmen mute nggak bakal asal di-seek), tabrakan hash difilter balik pakai videoID asli, terus tiap segmen dicatet durasi cut-nya biar ntar bisa dicek cocok nggaknya sama lagu yang lagi diputar.
 */

import android.util.LruCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

object SponsorBlockClient {
    private val validVideoIdRegex = Regex("^[A-Za-z0-9_-]{6,20}$")
    private val cache = LruCache<String, List<SponsorBlockSegment>>(64)
    private const val MAX_RESPONSE_BYTES = 256 * 1024
    private const val API_BASE = "https://sponsor.ajay.app/api/skipSegments"

    val DEFAULT_CATEGORIES = listOf("sponsor", "intro", "outro", "music_offtopic")
    // Allowlist kategori skip yang dikenali pemutar (segmen lain dari server dibuang).
    private val KNOWN_SKIP_CATEGORIES = setOf("sponsor", "intro", "outro", "music_offtopic", "interaction", "selfpromo", "exclusive_access")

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

        // Privasi ala extension SponsorBlock resmi + Aeri: server cuma nerima 4 hex pertama
        // dari SHA-256(videoId), lalu kita filter balik videoID-nya di sisi klien.
        val hashHex = MessageDigest.getInstance("SHA-256")
            .digest(videoId.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val prefix = hashHex.take(4)
        val catsJson = JSONArray().apply { sortedCats.forEach { put(it) } }.toString()
        val url = "$API_BASE/$prefix" +
            "?categories=${URLEncoder.encode(catsJson, "UTF-8")}" +
            "&actionType=${URLEncoder.encode("skip", "UTF-8")}"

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
            val result = parseSkipSegments(raw, videoId)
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

    /**
     * Parse respons skipSegments endpoint hash-prefix: array of video objects yang berbagi
     * prefix hash sama. Cuma video dengan videoID yang diminta yang diproses (tabrakan prefix
     * bisa ngasih video lain), dan cuma segmen actionType=skip.
     */
    internal fun parseSkipSegments(raw: String, videoId: String): List<SponsorBlockSegment> {
        val root = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val parsed = mutableListOf<SponsorBlockSegment>()
        for (i in 0 until root.length()) {
            val video = root.optJSONObject(i) ?: continue
            if (video.optString("videoID") != videoId) continue
            val segments = video.optJSONArray("segments") ?: continue
            // videoDuration ada di level objek video pada respons API (bukan di tiap segmen);
            // dibaca dari segmen bikin fitsDuration selalu 0 = gerbang durasi tak pernah aktif.
            val videoDurationSec = video.optDouble("videoDuration", -1.0)
            for (j in 0 until segments.length()) {
                val obj = segments.optJSONObject(j) ?: continue
                val actionType = obj.optString("actionType").takeIf { it.isNotBlank() }
                // Respons tanpa actionType dianggap skip demi kompatibilitas server lama,
                // tapi mute/full/poi_highlight HARUS dibuang: itu bukan buat di-seek.
                if (actionType != null && !actionType.equals("skip", ignoreCase = true)) continue
                val category = obj.optString("category").takeIf { it.isNotBlank() } ?: continue
                if (category !in KNOWN_SKIP_CATEGORIES) continue
                val seg = obj.optJSONArray("segment") ?: continue
                if (seg.length() < 2) continue
                val startSec = seg.optDouble(0, -1.0)
                val endSec = seg.optDouble(1, -1.0)
                if (startSec < 0.0 || endSec <= startSec + 0.5) continue
                val durationSec = if (videoDurationSec > 0.0) videoDurationSec else obj.optDouble("videoDuration", -1.0)
                parsed.add(
                    SponsorBlockSegment(
                        startMs = (startSec * 1000.0).toLong(),
                        endMs = (endSec * 1000.0).toLong(),
                        category = category,
                        videoDurationMs = if (durationSec > 0.0) (durationSec * 1000.0).toLong() else 0L,
                    ),
                )
            }
        }
        return parsed.sortedBy { it.startMs }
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
