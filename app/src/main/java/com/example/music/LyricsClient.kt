/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Klien lirik karaoke multi-sumber ala Aeri × BitChord: cache 2-level (LRU memori + GZIP disk maksimal 2 MiB), waterfall Better Lyrics TTML -> SimpMusic -> LRCLIB (ranking selisih durasi) -> YouTube Music polos, plus romanisasi Jepang ber-digraph & gemination っ/ッ yang aman buat teks Latin/EN/ID.
 */

import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.math.abs

data class LyricsResult(
    val synced: List<LyricLine> = emptyList(),
    val plain: String? = null,
    val source: String? = null,
) {
    val isWordSynced: Boolean get() = synced.any { it.words.isNotEmpty() }
    val hasContent: Boolean get() = synced.isNotEmpty() || !plain.isNullOrBlank()
}

class LyricsClient {
    private val memoryCache = LruCache<String, LyricsResult>(48)

    private val lrcRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?\]""")
    private val wordTagRegex = Regex("""<(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?>([^<\r\n]*)""")
    private val ttmlLineRegex = Regex("""<p\b([^>]*)>([\s\S]*?)</p>""", RegexOption.IGNORE_CASE)
    private val ttmlSpanRegex = Regex("""<span\b([^>]*)>([\s\S]*?)</span>""", RegexOption.IGNORE_CASE)
    private val ttmlAttrRegex = Regex("""\b(begin|end)\s*=\s*"([^"]+)"""", RegexOption.IGNORE_CASE)

    suspend fun fetchLyrics(
        track: MusicTrack,
        innerTubeClient: InnerTubeClient? = null,
        cacheDir: File? = null,
        forceRefresh: Boolean = false,
    ): LyricsResult = withContext(Dispatchers.IO) {
        val cacheKey = track.videoId.ifBlank { "${track.title}|${track.artist}" }
        if (!forceRefresh) {
            memoryCache.get(cacheKey)?.let { return@withContext it }
            if (cacheDir != null) {
                readDiskCache(cacheDir, cacheKey)?.let { cached ->
                    memoryCache.put(cacheKey, cached)
                    return@withContext cached
                }
            }
        }

        val cleanTitle = cleanQuery(track.title)
        val cleanArtist = track.artist
            .substringBefore(" • ")
            .substringBefore(" · ")
            .substringBefore(",")
            .trim()
        val durationSec = (track.durationMs / 1000L).toInt().takeIf { it > 0 }

        var bestPlainFallback: LyricsResult? = null

        // 1. Better Lyrics API (Apple-Music-style word-synced TTML)
        val betterLyrics = runCatching { queryBetterLyrics(cleanTitle, cleanArtist) }.getOrNull()
        if (betterLyrics != null && betterLyrics.synced.isNotEmpty()) {
            cacheResult(cacheDir, cacheKey, betterLyrics)
            return@withContext betterLyrics
        } else if (betterLyrics != null && betterLyrics.hasContent && bestPlainFallback == null) {
            bestPlainFallback = betterLyrics
        }

        // 2. SimpMusic crowd-sourced lyrics indexed by YouTube videoId
        if (track.videoId.isNotBlank() && !track.videoId.startsWith("local_")) {
            val simp = runCatching { querySimpMusic(track.videoId) }.getOrNull()
            if (simp != null && simp.synced.isNotEmpty()) {
                cacheResult(cacheDir, cacheKey, simp)
                return@withContext simp
            } else if (simp != null && simp.hasContent && bestPlainFallback == null) {
                bestPlainFallback = simp
            }
        }

        // 3. LRCLIB exact match
        val exact = runCatching { queryLrcLibGet(cleanTitle, cleanArtist, durationSec) }.getOrNull()
        if (exact != null && exact.synced.isNotEmpty()) {
            cacheResult(cacheDir, cacheKey, exact)
            return@withContext exact
        } else if (exact != null && exact.hasContent && bestPlainFallback == null) {
            bestPlainFallback = exact
        }

        // 4. LRCLIB search ranked by duration delta
        val searched = runCatching { queryLrcLibSearch("$cleanTitle $cleanArtist", durationSec) }.getOrNull()
        if (searched != null && searched.synced.isNotEmpty()) {
            cacheResult(cacheDir, cacheKey, searched)
            return@withContext searched
        } else if (searched != null && searched.hasContent && bestPlainFallback == null) {
            bestPlainFallback = searched
        }

        // 5. Any plain result we already retrieved before hitting InnerTube
        if (bestPlainFallback != null) {
            cacheResult(cacheDir, cacheKey, bestPlainFallback)
            return@withContext bestPlainFallback
        }

        // 6. YouTube Music InnerTube plain lyrics fallback
        val ytPlain = innerTubeClient?.let {
            runCatching { it.fetchLyricsPlain(track.videoId) }.getOrNull()
        }
        if (!ytPlain.isNullOrBlank()) {
            val res = LyricsResult(plain = ytPlain, source = SOURCE_YTM)
            cacheResult(cacheDir, cacheKey, res)
            return@withContext res
        }

        LyricsResult()
    }

    private fun cacheResult(cacheDir: File?, key: String, result: LyricsResult) {
        if (!result.hasContent) return
        memoryCache.put(key, result)
        if (cacheDir != null) {
            runCatching { writeDiskCache(cacheDir, key, result) }
        }
    }

    private fun cacheDirFor(rootCacheDir: File): File =
        File(rootCacheDir, LYRICS_CACHE_SUBDIR).apply { if (!exists()) mkdirs() }

    private fun cacheFileFor(rootCacheDir: File, key: String): File {
        val hash = MessageDigest.getInstance("SHA-1")
            .digest(key.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return File(cacheDirFor(rootCacheDir), "$hash.gz")
    }

    private fun readDiskCache(rootCacheDir: File, key: String): LyricsResult? {
        val file = cacheFileFor(rootCacheDir, key)
        if (!file.exists() || file.length() <= 0L) return null
        return runCatching {
            file.setLastModified(System.currentTimeMillis())
            val raw = GZIPInputStream(FileInputStream(file)).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(raw)
            val source = json.optString("source").takeIf { it.isNotBlank() && it != "null" }
            val plain = json.optString("plain").takeIf { it.isNotBlank() && it != "null" }
            val syncedArr = json.optJSONArray("synced")
            val synced = mutableListOf<LyricLine>()
            if (syncedArr != null) {
                for (i in 0 until syncedArr.length()) {
                    val o = syncedArr.optJSONObject(i) ?: continue
                    val wArr = o.optJSONArray("words")
                    val words = mutableListOf<LyricWord>()
                    if (wArr != null) {
                        for (j in 0 until wArr.length()) {
                            val wo = wArr.optJSONObject(j) ?: continue
                            words.add(
                                LyricWord(
                                    startMs = wo.optLong("s"),
                                    endMs = wo.optLong("e"),
                                    text = wo.optString("t"),
                                ),
                            )
                        }
                    }
                    synced.add(
                        LyricLine(
                            timeMs = o.optLong("timeMs"),
                            text = o.optString("text"),
                            endMs = o.optLong("endMs"),
                            words = words,
                        ),
                    )
                }
            }
            LyricsResult(synced = synced, plain = plain, source = source).takeIf { it.hasContent }
        }.getOrNull()
    }

    private fun writeDiskCache(rootCacheDir: File, key: String, result: LyricsResult) {
        val file = cacheFileFor(rootCacheDir, key)
        val obj = JSONObject().apply {
            put("source", result.source ?: JSONObject.NULL)
            put("plain", result.plain ?: JSONObject.NULL)
            put(
                "synced",
                JSONArray().apply {
                    result.synced.forEach { line ->
                        put(
                            JSONObject().apply {
                                put("timeMs", line.timeMs)
                                put("endMs", line.endMs)
                                put("text", line.text)
                                if (line.words.isNotEmpty()) {
                                    put(
                                        "words",
                                        JSONArray().apply {
                                            line.words.forEach { w ->
                                                put(
                                                    JSONObject().apply {
                                                        put("s", w.startMs)
                                                        put("e", w.endMs)
                                                        put("t", w.text)
                                                    },
                                                )
                                            }
                                        },
                                    )
                                }
                            },
                        )
                    }
                },
            )
        }
        GZIPOutputStream(FileOutputStream(file)).bufferedWriter(Charsets.UTF_8).use {
            it.write(obj.toString())
        }
        trimDiskCacheIfNeeded(cacheDirFor(rootCacheDir))
    }

    private fun trimDiskCacheIfNeeded(dir: File) {
        val files = dir.listFiles()?.filter { it.isFile } ?: return
        var total = files.sumOf { it.length() }
        if (total <= MAX_DISK_CACHE_BYTES) return
        val oldestFirst = files.sortedBy { it.lastModified() }
        for (f in oldestFirst) {
            if (total <= MAX_DISK_CACHE_BYTES * 3 / 4) break
            val len = f.length()
            if (f.delete()) total -= len
        }
    }

    private fun cleanQuery(raw: String): String =
        raw.replace(Regex("""\((?:official|music|lyric|audio|mv|hd|4k|video)[^)]*\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\[(?:official|music|lyric|audio|mv|hd|4k|video)[^\]]*\]""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\bfeat\.?.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\bft\.?.*$""", RegexOption.IGNORE_CASE), "")
            .trim()

    private fun queryBetterLyrics(title: String, artist: String): LyricsResult? {
        if (title.isBlank() || artist.isBlank()) return null
        val tEnc = URLEncoder.encode(title, "UTF-8")
        val aEnc = URLEncoder.encode(artist, "UTF-8")
        val body = httpGet("https://lyrics-api.boidu.dev/getLyrics?s=$tEnc&a=$aEnc") ?: return null
        val json = JSONObject(body)
        val ttml = json.optString("ttml").takeIf { it.isNotBlank() && it != "null" } ?: return null
        val lines = parseTtml(ttml)
        return if (lines.isNotEmpty()) LyricsResult(synced = lines, source = SOURCE_BETTER_LYRICS) else null
    }

    private fun querySimpMusic(videoId: String): LyricsResult? {
        val vEnc = URLEncoder.encode(videoId, "UTF-8")
        val body = httpGet("https://api.simpmusic.org/v1/$vEnc") ?: return null
        val root = JSONObject(body)
        val data = root.optJSONArray("data") ?: return null
        if (data.length() == 0) return null
        var fallbackPlain: String? = null
        var fallbackSynced: List<LyricLine>? = null
        for (i in 0 until data.length()) {
            val item = data.optJSONObject(i) ?: continue
            val rich = item.optString("richSyncLyrics").takeIf { it.isNotBlank() && it != "null" }
            if (rich != null) {
                val parsed = parseLrc(rich)
                if (parsed.isNotEmpty()) {
                    return LyricsResult(synced = parsed, plain = item.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }, source = SOURCE_SIMPMUSIC)
                }
            }
            val synced = item.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }
            if (synced != null && fallbackSynced == null) {
                val parsed = parseLrc(synced)
                if (parsed.isNotEmpty()) fallbackSynced = parsed
            }
            val plain = item.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }
            if (plain != null && fallbackPlain == null) fallbackPlain = plain
        }
        return when {
            !fallbackSynced.isNullOrEmpty() -> LyricsResult(synced = fallbackSynced, plain = fallbackPlain, source = SOURCE_SIMPMUSIC)
            !fallbackPlain.isNullOrBlank() -> LyricsResult(plain = fallbackPlain, source = SOURCE_SIMPMUSIC)
            else -> null
        }
    }

    private fun queryLrcLibGet(title: String, artist: String, durationSec: Int?): LyricsResult? {
        if (title.isBlank() || artist.isBlank()) return null
        val tEnc = URLEncoder.encode(title, "UTF-8")
        val aEnc = URLEncoder.encode(artist, "UTF-8")
        val durParam = if (durationSec != null) "&duration=$durationSec" else ""
        val url = "https://lrclib.net/api/get?track_name=$tEnc&artist_name=$aEnc$durParam"
        val body = httpGet(url) ?: return null
        val json = JSONObject(body)
        return parseLrcObject(json, SOURCE_LRCLIB)
    }

    private fun queryLrcLibSearch(query: String, durationSec: Int?): LyricsResult? {
        if (query.isBlank()) return null
        val qEnc = URLEncoder.encode(query.trim(), "UTF-8")
        val body = httpGet("https://lrclib.net/api/search?q=$qEnc") ?: return null
        val arr = JSONArray(body)
        if (arr.length() == 0) return null

        val syncedCandidates = mutableListOf<Pair<Int, JSONObject>>()
        var firstPlain: JSONObject? = null
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val synced = obj.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }
            if (synced != null) {
                val candDur = obj.optDouble("duration", Double.NaN).takeIf { !it.isNaN() }?.toInt()
                val delta = if (durationSec != null && candDur != null) abs(candDur - durationSec) else 999
                syncedCandidates.add(delta to obj)
            } else if (firstPlain == null) {
                val plain = obj.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }
                if (plain != null) firstPlain = obj
            }
        }
        val bestSynced = syncedCandidates.minByOrNull { it.first }?.second
        return when {
            bestSynced != null -> parseLrcObject(bestSynced, SOURCE_LRCLIB)
            firstPlain != null -> parseLrcObject(firstPlain, SOURCE_LRCLIB)
            else -> null
        }
    }

    private fun parseLrcObject(obj: JSONObject, source: String): LyricsResult {
        val syncedRaw = obj.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }
        val plainRaw = obj.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }
        val ttmlRaw = obj.optString("ttml").takeIf { it.isNotBlank() && it != "null" }
        val lines = when {
            !ttmlRaw.isNullOrBlank() -> parseTtml(ttmlRaw).ifEmpty { syncedRaw?.let(::parseLrc).orEmpty() }
            !syncedRaw.isNullOrBlank() -> if (syncedRaw.contains("<tt", true)) parseTtml(syncedRaw) else parseLrc(syncedRaw)
            else -> emptyList()
        }
        return LyricsResult(synced = lines, plain = plainRaw, source = source)
    }

    fun parseLrc(raw: String): List<LyricLine> {
        if (raw.contains("<p ", ignoreCase = true) && raw.contains("begin=", ignoreCase = true)) {
            val ttml = parseTtml(raw)
            if (ttml.isNotEmpty()) return ttml
        }
        val result = mutableListOf<LyricLine>()
        for (line in raw.lineSequence()) {
            val matches = lrcRegex.findAll(line).toList()
            if (matches.isEmpty()) continue
            val body = line.replace(lrcRegex, "").trim()
            if (body.isEmpty()) continue
            val wordMatches = wordTagRegex.findAll(body).toList()
            val parsedWords = if (wordMatches.isNotEmpty()) {
                val rawWords = mutableListOf<Pair<Long, String>>()
                val prefix = body.substring(0, wordMatches.first().range.first)
                if (prefix.isNotBlank()) {
                    val baseMs = timestampToMs(matches.first().groupValues[1], matches.first().groupValues[2], matches.first().groupValues[3])
                    rawWords.add(baseMs to prefix)
                }
                for (wm in wordMatches) {
                    val wMs = timestampToMs(wm.groupValues[1], wm.groupValues[2], wm.groupValues[3])
                    val wText = wm.groupValues[4]
                    if (wText.isNotEmpty()) rawWords.add(wMs to wText)
                }
                rawWords.mapIndexed { idx, (start, txt) ->
                    val nextStart = rawWords.getOrNull(idx + 1)?.first ?: (start + 450L)
                    LyricWord(startMs = start, endMs = nextStart.coerceAtLeast(start + 80L), text = txt)
                }
            } else {
                emptyList()
            }
            val cleanText = if (wordMatches.isNotEmpty()) {
                body.replace(Regex("""<\d{1,2}:\d{2}(?:[.:]\d{1,3})?>"""), "").trim()
            } else {
                body
            }
            if (cleanText.isEmpty()) continue
            for (m in matches) {
                val lineMs = timestampToMs(m.groupValues[1], m.groupValues[2], m.groupValues[3])
                result.add(
                    LyricLine(
                        timeMs = lineMs,
                        text = cleanText,
                        endMs = parsedWords.lastOrNull()?.endMs ?: 0L,
                        words = parsedWords,
                    ),
                )
            }
        }
        val sorted = result.sortedBy { it.timeMs }
        return sorted.mapIndexed { i, line ->
            val fallbackEnd = sorted.getOrNull(i + 1)?.timeMs ?: (line.timeMs + 4000L)
            if (line.endMs > line.timeMs) line else line.copy(endMs = fallbackEnd.coerceAtLeast(line.timeMs + 500L))
        }
    }

    fun parseTtml(raw: String): List<LyricLine> {
        val result = mutableListOf<LyricLine>()
        for (m in ttmlLineRegex.findAll(raw)) {
            val attrs = parseAttrs(m.groupValues[1])
            val inner = m.groupValues[2]
            val pBegin = parseTtmlTimeMs(attrs["begin"]) ?: continue
            val pEnd = parseTtmlTimeMs(attrs["end"]) ?: (pBegin + 3500L)
            val spans = ttmlSpanRegex.findAll(inner).toList()
            val words = mutableListOf<LyricWord>()
            if (spans.isNotEmpty()) {
                for (sm in spans) {
                    val sAttrs = parseAttrs(sm.groupValues[1])
                    val wStart = parseTtmlTimeMs(sAttrs["begin"]) ?: pBegin
                    val wEnd = parseTtmlTimeMs(sAttrs["end"]) ?: pEnd
                    val wText = unescapeXml(sm.groupValues[2].replace(Regex("<[^>]+>"), ""))
                    if (wText.isNotEmpty()) {
                        words.add(LyricWord(startMs = wStart, endMs = wEnd.coerceAtLeast(wStart + 60L), text = wText))
                    }
                }
            }
            val text = if (words.isNotEmpty()) {
                words.joinToString("") { it.text }.replace(Regex("\\s+"), " ").trim()
            } else {
                unescapeXml(inner.replace(Regex("<[^>]+>"), " ")).replace(Regex("\\s+"), " ").trim()
            }
            if (text.isNotEmpty()) {
                result.add(LyricLine(timeMs = pBegin, endMs = pEnd, text = text, words = words))
            }
        }
        return result.sortedBy { it.timeMs }
    }

    private fun parseAttrs(raw: String): Map<String, String> =
        ttmlAttrRegex.findAll(raw).associate { it.groupValues[1].lowercase() to it.groupValues[2] }

    private fun parseTtmlTimeMs(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val t = raw.trim()
        if (t.endsWith("ms", true)) return t.dropLast(2).toDoubleOrNull()?.toLong()
        if (t.endsWith("s", true)) return t.dropLast(1).toDoubleOrNull()?.times(1000.0)?.toLong()
        val parts = t.split(":")
        return when (parts.size) {
            2 -> {
                val min = parts[0].toLongOrNull() ?: return null
                val sec = parts[1].toDoubleOrNull() ?: return null
                (min * 60_000L) + (sec * 1000.0).toLong()
            }
            3 -> {
                val hr = parts[0].toLongOrNull() ?: return null
                val min = parts[1].toLongOrNull() ?: return null
                val sec = parts[2].toDoubleOrNull() ?: return null
                (hr * 3_600_000L) + (min * 60_000L) + (sec * 1000.0).toLong()
            }
            else -> t.toDoubleOrNull()?.times(1000.0)?.toLong()
        }
    }

    private fun timestampToMs(minStr: String, secStr: String, fracStr: String): Long {
        val min = minStr.toLongOrNull() ?: 0L
        val sec = secStr.toLongOrNull() ?: 0L
        val ms = when (fracStr.length) {
            1 -> fracStr.toLongOrNull()?.times(100) ?: 0L
            2 -> fracStr.toLongOrNull()?.times(10) ?: 0L
            3 -> fracStr.toLongOrNull() ?: 0L
            else -> 0L
        }
        return min * 60_000L + sec * 1000L + ms
    }

    private fun unescapeXml(raw: String): String =
        raw.replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")

    private fun httpGet(url: String): String? {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6_500
            readTimeout = 8_500
            requestMethod = "GET"
            setRequestProperty("User-Agent", "VaultlineMusic/1.0 (Android)")
            setRequestProperty("Accept", "application/json")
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

    companion object {
        const val SOURCE_BETTER_LYRICS = "BetterLyrics"
        const val SOURCE_SIMPMUSIC = "SimpMusic"
        const val SOURCE_LRCLIB = "LRCLIB"
        const val SOURCE_YTM = "YouTube Music"

        private const val LYRICS_CACHE_SUBDIR = "music_lyrics"
        private const val MAX_DISK_CACHE_BYTES = 2L * 1024L * 1024L // 2 MiB LRU cap

        private val hangulInitials = arrayOf(
            "g", "kk", "n", "d", "tt", "r", "m", "b", "pp", "s", "ss", "", "j", "jj", "ch", "k", "t", "p", "h",
        )
        private val hangulVowels = arrayOf(
            "a", "ae", "ya", "yae", "eo", "e", "yeo", "ye", "o", "wa", "wae", "oe", "yo", "u", "wo", "we", "wi", "yu", "eu", "ui", "i",
        )
        private val hangulFinals = arrayOf(
            "", "k", "k", "ks", "n", "nj", "nh", "t", "l", "lk", "lm", "lb", "ls", "lt", "lp", "lh", "m", "p", "ps", "t", "t", "ng", "t", "t", "k", "t", "p", "t",
        )
        private val kanaDigraphs = mapOf(
            "きゃ" to "kya", "きゅ" to "kyu", "きょ" to "kyo",
            "しゃ" to "sha", "しゅ" to "shu", "しょ" to "sho",
            "ちゃ" to "cha", "ちゅ" to "chu", "ちょ" to "cho",
            "にゃ" to "nya", "にゅ" to "nyu", "にょ" to "nyo",
            "ひゃ" to "hya", "ひゅ" to "hyu", "ひょ" to "hyo",
            "みゃ" to "mya", "みゅ" to "myu", "みょ" to "myo",
            "りゃ" to "rya", "りゅ" to "ryu", "りょ" to "ryo",
            "ぎゃ" to "gya", "ぎゅ" to "gyu", "ぎょ" to "gyo",
            "じゃ" to "ja", "じゅ" to "ju", "じょ" to "jo",
            "びゃ" to "bya", "びゅ" to "byu", "びょ" to "byo",
            "ぴゃ" to "pya", "ぴゅ" to "pyu", "ぴょ" to "pyo",
        )
        private val kanaMap = mapOf(
            'あ' to "a", 'い' to "i", 'う' to "u", 'え' to "e", 'お' to "o",
            'か' to "ka", 'き' to "ki", 'く' to "ku", 'け' to "ke", 'こ' to "ko",
            'が' to "ga", 'ぎ' to "gi", 'ぐ' to "gu", 'げ' to "ge", 'ご' to "go",
            'さ' to "sa", 'し' to "shi", 'す' to "su", 'せ' to "se", 'そ' to "so",
            'ざ' to "za", 'じ' to "ji", 'ず' to "zu", 'ぜ' to "ze", 'ぞ' to "zo",
            'た' to "ta", 'ち' to "chi", 'つ' to "tsu", 'て' to "te", 'と' to "to",
            'だ' to "da", 'ぢ' to "ji", 'づ' to "zu", 'で' to "de", 'ど' to "do",
            'な' to "na", 'に' to "ni", 'ぬ' to "nu", 'ね' to "ne", 'の' to "no",
            'は' to "ha", 'ひ' to "hi", 'ふ' to "fu", 'へ' to "he", 'ほ' to "ho",
            'ば' to "ba", 'び' to "bi", 'ぶ' to "bu", 'べ' to "be", 'ぼ' to "bo",
            'ぱ' to "pa", 'ぴ' to "pi", 'ぷ' to "pu", 'ぺ' to "pe", 'ぽ' to "po",
            'ま' to "ma", 'み' to "mi", 'む' to "mu", 'め' to "me", 'も' to "mo",
            'や' to "ya", 'ゆ' to "yu", 'よ' to "yo",
            'ら' to "ra", 'り' to "ri", 'る' to "ru", 'れ' to "re", 'ろ' to "ro",
            'わ' to "wa", 'を' to "wo", 'ん' to "n",
            'ぁ' to "a", 'ぃ' to "i", 'ぅ' to "u", 'ぇ' to "e", 'ぉ' to "o",
            'ゃ' to "ya", 'ゅ' to "yu", 'ょ' to "yo", 'っ' to "",
            'ー' to "-",
        )
        private val cyrillicMap = mapOf(
            'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'е' to "e", 'ё' to "yo",
            'ж' to "zh", 'з' to "z", 'и' to "i", 'й' to "y", 'к' to "k", 'л' to "l", 'м' to "m",
            'н' to "n", 'о' to "o", 'п' to "p", 'р' to "r", 'с' to "s", 'т' to "t", 'у' to "u",
            'ф' to "f", 'х' to "kh", 'ц' to "ts", 'ч' to "ch", 'ш' to "sh", 'щ' to "shch",
            'ъ' to "", 'ы' to "y", 'ь' to "", 'э' to "e", 'ю' to "yu", 'я' to "ya",
        )

        private fun toHiragana(ch: Char): Char =
            if (ch.code in 0x30A1..0x30F6) (ch.code - 0x60).toChar() else ch

        /**
         * Returns a lightweight romanized string ONLY when the line contains Hangul, Kana, or Cyrillic.
         * Leaves Latin, Indonesian, and English lines untouched (returns null).
         * Handles Japanese Kana digraphs (きゃ -> kya, しょ -> sho) and gemination (っ -> double consonant).
         */
        fun romanizeIfNonLatin(input: String): String? {
            var changed = false
            val out = StringBuilder(input.length * 2)
            var i = 0
            var doubleNextConsonant = false

            fun appendRoman(roman: String) {
                if (doubleNextConsonant && roman.isNotEmpty()) {
                    val first = roman[0].lowercaseChar()
                    if (first in setOf('k', 's', 't', 'p', 'c', 'g', 'z', 'd', 'b')) {
                        out.append(if (first == 'c') 't' else first)
                    }
                    doubleNextConsonant = false
                }
                out.append(roman)
            }

            while (i < input.length) {
                val ch = input[i]
                val code = ch.code
                val hira = toHiragana(ch)
                if (hira == 'っ') {
                    doubleNextConsonant = true
                    changed = true
                    i++
                    continue
                }
                if (i + 1 < input.length) {
                    val pair = "${hira}${toHiragana(input[i + 1])}"
                    val digraph = kanaDigraphs[pair]
                    if (digraph != null) {
                        appendRoman(digraph)
                        changed = true
                        i += 2
                        continue
                    }
                }
                when {
                    code in 0xAC00..0xD7A3 -> {
                        val sIdx = code - 0xAC00
                        val l = sIdx / 588
                        val v = (sIdx % 588) / 28
                        val t = sIdx % 28
                        out.append(hangulInitials[l]).append(hangulVowels[v]).append(hangulFinals[t])
                        doubleNextConsonant = false
                        changed = true
                    }
                    kanaMap.containsKey(hira) -> {
                        appendRoman(kanaMap[hira].orEmpty())
                        changed = true
                    }
                    cyrillicMap.containsKey(ch.lowercaseChar()) -> {
                        out.append(cyrillicMap[ch.lowercaseChar()])
                        doubleNextConsonant = false
                        changed = true
                    }
                    else -> {
                        doubleNextConsonant = false
                        out.append(ch)
                    }
                }
                i++
            }
            return if (changed) out.toString().replace(Regex("\\s+"), " ").trim() else null
        }
    }
}
