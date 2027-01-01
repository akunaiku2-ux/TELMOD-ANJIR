/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Klien lirik karaoke multi-sumber ala Aeri × BitChord: fokus murni ke lirik bahasa utama (tanpa terjemahan), validasi durasi + kemiripan judul/artis biar nggak nyasar ke versi live/cover lain, cache 2-level (LRU memori + GZIP disk), wajib HTTPS dengan batas ukuran respons, waterfall Unison -> Better Lyrics TTML -> SimpMusic -> LRCLIB -> NetEase -> KuGou -> YouTube Music polos, plus romanisasi Jepang ber-digraph & gemination っ/ッ yang aman buat teks Latin/EN/ID.
 */

import android.util.Base64
import android.util.LruCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.InflaterInputStream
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

    private val lrcRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,4}))?\]""")
    private val wordTagRegex = Regex("""<(\d{1,2}):(\d{2})(?:[.:](\d{1,4}))?>([^<\r\n]*)""")
    private val ttmlLineRegex = Regex("""<p\b([^>]*)>([\s\S]*?)</p>""", RegexOption.IGNORE_CASE)
    private val ttmlSpanRegex = Regex("""<span\b([^>]*)>([\s\S]*?)</span>""", RegexOption.IGNORE_CASE)
    private val ttmlAttrRegex = Regex("""\b(begin|end)\s*=\s*"([^"]+)"""", RegexOption.IGNORE_CASE)

    @Volatile private var maxDiskCacheBytes: Long = 4L * 1024L * 1024L

    fun setMaxDiskCacheMb(mb: Int) {
        maxDiskCacheBytes = mb.coerceIn(2, 24).toLong() * 1024L * 1024L
    }

    fun enforceDiskCacheLimit(rootCacheDir: File) {
        val dir = File(rootCacheDir, LYRICS_CACHE_SUBDIR)
        if (dir.exists()) trimDiskCacheIfNeeded(dir)
    }

    fun getCacheBytes(rootCacheDir: File): Long {
        val dir = File(rootCacheDir, LYRICS_CACHE_SUBDIR)
        if (!dir.exists()) return 0L
        return dir.listFiles()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
    }

    fun clearCache(rootCacheDir: File) {
        memoryCache.evictAll()
        val dir = File(rootCacheDir, LYRICS_CACHE_SUBDIR)
        if (dir.exists()) {
            dir.listFiles()?.forEach { runCatching { it.delete() } }
        }
    }

    suspend fun fetchLyrics(
        track: MusicTrack,
        innerTubeClient: InnerTubeClient? = null,
        cacheDir: File? = null,
        forceRefresh: Boolean = false,
        preferredProvider: LyricsProviderPref = LyricsProviderPref.AUTO,
    ): LyricsResult = withContext(Dispatchers.IO) {
        val baseKey = track.videoId.ifBlank { "${track.title}|${track.artist}" }
        // Kunci cache memuat bucket durasi lagu (±5dtk) + versi skema: lagu live/radio-edit
        // dengan videoId sama tak lagi memakai lirik versi studio dari cache lama.
        val cacheKey = "${preferredProvider.name}:$baseKey:${track.durationMs / 5000L}:v2"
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
        val hasVideoId = track.videoId.isNotBlank() && !track.videoId.startsWith("local_")

        val defaultOrder = listOf(
            LyricsProviderPref.UNISON,
            LyricsProviderPref.BETTER_LYRICS,
            LyricsProviderPref.SIMP_MUSIC,
            LyricsProviderPref.LRCLIB,
            LyricsProviderPref.NETEASE,
            LyricsProviderPref.KUGOU,
            LyricsProviderPref.YTM,
        )
        val order = if (preferredProvider == LyricsProviderPref.AUTO) {
            defaultOrder
        } else {
            listOf(preferredProvider) + defaultOrder.filter { it != preferredProvider }
        }

        var bestPlainFallback: LyricsResult? = null
        var bestLineSyncedFallback: LyricsResult? = null

        for (provider in order) {
            val result = try {
                when (provider) {
                    LyricsProviderPref.UNISON -> if (hasVideoId) queryUnison(track.videoId, durationSec) else null
                    LyricsProviderPref.BETTER_LYRICS -> queryBetterLyrics(cleanTitle, cleanArtist, durationSec, track.album)
                    LyricsProviderPref.SIMP_MUSIC -> if (hasVideoId) querySimpMusic(track.videoId) else null
                    LyricsProviderPref.LRCLIB -> {
                        val exact = runCatching { queryLrcLibGet(cleanTitle, cleanArtist, durationSec) }.getOrNull()
                        if (exact != null && exact.synced.isNotEmpty()) exact
                        else runCatching { queryLrcLibSearch(cleanTitle, cleanArtist, durationSec) }.getOrNull() ?: exact
                    }
                    LyricsProviderPref.NETEASE -> queryNetEase(cleanTitle, cleanArtist, durationSec)
                    LyricsProviderPref.KUGOU -> queryKuGou(cleanTitle, cleanArtist, durationSec)
                    LyricsProviderPref.YTM -> {
                        if (hasVideoId) {
                            // Tab Lyrics YTM aslinya punya lirik bertimed bila ditanya sebagai
                            // client mobile (BitChord browseMobile / Aeri timed_lyrics) —
                            // coba itu dulu, baru fallback ke shelf plain yang selama ini dipakai.
                            val ytTimed = innerTubeClient?.fetchLyricsTimed(track.videoId)
                            if (!ytTimed.isNullOrEmpty()) {
                                LyricsResult(synced = ytTimed, source = SOURCE_YTM)
                            } else {
                                val ytPlain = innerTubeClient?.fetchLyricsPlain(track.videoId)
                                if (!ytPlain.isNullOrBlank()) LyricsResult(plain = ytPlain, source = SOURCE_YTM) else null
                            }
                        } else null
                    }
                    LyricsProviderPref.AUTO -> null
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                null
            }

            if (result == null || !result.hasContent) continue

            // Honor explicit user provider selection immediately (including plain-only YouTube Music)
            if (provider == preferredProvider && (result.synced.isNotEmpty() || preferredProvider == LyricsProviderPref.YTM)) {
                cacheResult(cacheDir, cacheKey, result)
                return@withContext result
            }
            // Prefer rich word-synced lyrics immediately!
            if (result.isWordSynced) {
                cacheResult(cacheDir, cacheKey, result)
                return@withContext result
            }
            // Save best line-synced fallback (no translation preference — focus purely on main lyrics)
            if (result.synced.isNotEmpty()) {
                if (bestLineSyncedFallback == null) {
                    bestLineSyncedFallback = result
                }
                if (preferredProvider == LyricsProviderPref.AUTO &&
                    (provider == LyricsProviderPref.SIMP_MUSIC || provider == LyricsProviderPref.LRCLIB)
                ) {
                    // Continue briefly to see if NetEase/KuGou provides word-synced lyrics, otherwise return bestLineSyncedFallback
                }
            } else if (bestPlainFallback == null) {
                bestPlainFallback = result
            }
        }

        val winner = bestLineSyncedFallback ?: bestPlainFallback
        if (winner != null) {
            cacheResult(cacheDir, cacheKey, winner)
            return@withContext winner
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
        val limit = maxDiskCacheBytes
        val files = dir.listFiles()?.filter { it.isFile } ?: return
        var total = files.sumOf { it.length() }
        if (total <= limit) return
        val oldestFirst = files.sortedBy { it.lastModified() }
        for (f in oldestFirst) {
            if (total <= limit * 3 / 4) break
            val len = f.length()
            if (f.delete()) total -= len
        }
    }

    private fun cleanQuery(raw: String): String =
        raw.replace(Regex("""\((?:official|music|lyric|lyrics|audio|mv|hd|4k|video|visualizer|remaster(?:ed)?|live)[^)]*\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\[(?:official|music|lyric|lyrics|audio|mv|hd|4k|video|visualizer|remaster(?:ed)?|live)[^\]]*\]""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*-\s*Topic$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\bfeat\.?.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\bft\.?.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+"""), " ")
            .trim()

    private fun normalizeForMatch(raw: String): String =
        cleanQuery(raw)
            .lowercase()
            .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

    private fun titleSimilarity(expected: String, candidate: String): Double {
        val expTokens = normalizeForMatch(expected).split(" ").filter { it.length >= 2 }.toSet()
        val candTokens = normalizeForMatch(candidate).split(" ").filter { it.length >= 2 }.toSet()
        if (expTokens.isEmpty() || candTokens.isEmpty()) return 0.5
        val overlap = expTokens.intersect(candTokens).size.toDouble()
        return overlap / expTokens.size.toDouble()
    }

    private fun artistMatches(expectedArtist: String, candidateArtist: String): Boolean {
        if (expectedArtist.isBlank()) return true
        val normExp = normalizeForMatch(expectedArtist)
        val normCand = normalizeForMatch(candidateArtist)
        if (normExp.isBlank() || normCand.isBlank()) return true
        if (normCand.contains(normExp) || normExp.contains(normCand)) return true
        val expTokens = normExp.split(" ").filter { it.length >= 2 }.toSet()
        val candTokens = normCand.split(" ").filter { it.length >= 2 }.toSet()
        return expTokens.isNotEmpty() && expTokens.intersect(candTokens).isNotEmpty()
    }

    private fun isDurationAcceptable(expectedSec: Int?, candidateSec: Int?): Boolean =
        durationAcceptable(expectedSec, candidateSec)

    private fun queryUnison(videoId: String, durationSec: Int? = null): LyricsResult? {
        val vEnc = URLEncoder.encode(videoId, "UTF-8")
        // Aeri mengirim duration juga supaya server bisa menolak lirik buat versi lagu yang beda durasi.
        val durParam = durationSec?.takeIf { it > 0 }?.let { "&duration=$it" }.orEmpty()
        val body = httpGet("https://unison.betterlyrics.org/lyrics?v=$vEnc$durParam") ?: return null
        val root = JSONObject(body)
        if (!root.optBoolean("success", false)) return null
        val data = root.optJSONObject("data") ?: return null
        val raw = data.optString("lyrics").takeIf { it.isNotBlank() && it != "null" } ?: return null
        val format = data.optString("format").lowercase()
        val submitter = data.optJSONObject("submitter")?.optString("displayName")?.takeIf { it.isNotBlank() }
        val sourceLabel = if (submitter != null) "$SOURCE_UNISON · $submitter" else SOURCE_UNISON
        return when {
            format == "ttml" || raw.contains("<tt", ignoreCase = true) -> {
                val lines = parseTtml(raw)
                if (lines.isNotEmpty()) LyricsResult(synced = lines, source = sourceLabel) else null
            }
            format == "lrc" || raw.contains(lrcRegex) -> {
                val lines = parseLrc(raw)
                if (lines.isNotEmpty()) LyricsResult(synced = lines, source = sourceLabel) else null
            }
            else -> LyricsResult(plain = raw, source = sourceLabel)
        }
    }

    private fun queryBetterLyrics(title: String, artist: String, durationSec: Int? = null, album: String? = null): LyricsResult? {
        if (title.isBlank() || artist.isBlank()) return null
        val tEnc = URLEncoder.encode(title, "UTF-8")
        val aEnc = URLEncoder.encode(artist, "UTF-8")
        // Host asli extension (BitChord sama): api.betterlyrics.org baru dibalik Turnstile
        // yang tidak bisa dijawab native client, jadi boidu.dev didahulukan.
        // d=durasi detik + al=album bikin server tidak salah ngasih lirik versi live/radio-edit.
        val extra = buildString {
            durationSec?.takeIf { it > 0 }?.let { append("&d=$it") }
            album?.takeIf { it.isNotBlank() }?.let { append("&al=${URLEncoder.encode(it, "UTF-8")}") }
        }
        val endpoints = listOf(
            "https://lyrics-api.boidu.dev/getLyrics?s=$tEnc&a=$aEnc$extra",
            "https://api.betterlyrics.org/getLyrics?a=$aEnc&s=$tEnc$extra",
        )
        for (url in endpoints) {
            val body = httpGet(url) ?: continue
            val json = runCatching { JSONObject(body) }.getOrNull() ?: continue
            val ttml = json.optString("ttml").takeIf { it.isNotBlank() && it != "null" } ?: continue
            val lines = parseTtml(ttml)
            if (lines.isNotEmpty()) {
                return LyricsResult(synced = lines, source = SOURCE_BETTER_LYRICS)
            }
        }
        return null
    }

    private fun queryNetEase(title: String, artist: String, durationSec: Int?): LyricsResult? {
        if (title.isBlank()) return null
        val query = "$title $artist".trim()
        val qEnc = URLEncoder.encode(query, "UTF-8")
        val searchHeaders = mapOf("Referer" to "https://music.163.com/")
        val searchBody = httpGet(
            url = "https://music.163.com/api/cloudsearch/pc?s=$qEnc&type=1&limit=6",
            extraHeaders = searchHeaders,
        ) ?: return null
        val songs = JSONObject(searchBody).optJSONObject("result")?.optJSONArray("songs") ?: return null
        if (songs.length() == 0) return null

        var bestId: Long? = null
        var bestScore = Double.NEGATIVE_INFINITY
        for (i in 0 until songs.length()) {
            val s = songs.optJSONObject(i) ?: continue
            val id = s.optLong("id", -1L).takeIf { it > 0L } ?: continue
            val candTitle = s.optString("name", "")
            val candArtists = buildString {
                val arr = s.optJSONArray("ar")
                if (arr != null) {
                    for (j in 0 until arr.length()) {
                        append(arr.optJSONObject(j)?.optString("name").orEmpty()).append(' ')
                    }
                }
            }.trim()
            val durSec = (s.optLong("dt", 0L) / 1000L).toInt().takeIf { it > 0 }
            if (!isDurationAcceptable(durationSec, durSec)) continue
            val titleSim = titleSimilarity(title, candTitle)
            if (titleSim < 0.5) continue
            if (!artistMatches(artist, candArtists)) continue
            val score = candidateScore(titleSim, if (durationSec != null && durSec != null) abs(durSec - durationSec) else null, i * 0.05)
            if (score > bestScore) {
                bestScore = score
                bestId = id
            }
        }
        val songId = bestId ?: return null
        val lyricBody = httpGet(
            url = "https://music.163.com/api/song/lyric?id=$songId&lv=-1&tv=0&kv=-1",
            extraHeaders = searchHeaders,
        ) ?: return null
        val json = JSONObject(lyricBody)
        val rawLrc = json.optJSONObject("lrc")?.optString("lyric")?.takeIf { it.isNotBlank() && it != "null" }
            ?: return null
        val lines = parseLrc(rawLrc)
        if (lines.isEmpty()) {
            val cleanPlain = rawLrc.replace(lrcRegex, "").trim()
            return if (cleanPlain.isNotBlank()) LyricsResult(plain = cleanPlain, source = SOURCE_NETEASE) else null
        }
        return LyricsResult(synced = lines, source = SOURCE_NETEASE)
    }

    private fun queryKuGou(title: String, artist: String, durationSec: Int?): LyricsResult? {
        if (title.isBlank()) return null
        val keyword = "$artist - $title".trim(' ', '-')
        val kEnc = URLEncoder.encode(keyword, "UTF-8")
        val durMs = (durationSec ?: 0) * 1000
        val searchBody = httpGet("https://msearchcdn.kugou.com/api/v3/search/song?keyword=$kEnc&page=1&pagesize=6")
            ?: return null
        val infoArr = JSONObject(searchBody).optJSONObject("data")?.optJSONArray("info") ?: return null
        var bestHash: String? = null
        var bestDurMs = durMs
        var bestScore = Double.NEGATIVE_INFINITY
        for (i in 0 until infoArr.length()) {
            val item = infoArr.optJSONObject(i) ?: continue
            val hash = item.optString("hash").takeIf { it.isNotBlank() } ?: continue
            val candTitle = item.optString("songname", "")
            val candArtist = item.optString("singername", "")
            val d = item.optInt("duration", 0).takeIf { it > 0 }
            if (!isDurationAcceptable(durationSec, d)) continue
            val titleSim = titleSimilarity(title, candTitle)
            if (titleSim < 0.5) continue
            if (!artistMatches(artist, candArtist)) continue
            val score = candidateScore(titleSim, if (durationSec != null && d != null) abs(d - durationSec) else null, i * 0.05)
            if (score > bestScore) {
                bestScore = score
                bestHash = hash
                if (d != null) bestDurMs = d * 1000
            }
        }
        if (bestHash == null) return null
        val candUrl = buildString {
            append("https://lyrics.kugou.com/search?ver=1&man=yes&client=pc&keyword=").append(kEnc)
            if (bestDurMs > 0) append("&duration=").append(bestDurMs)
            append("&hash=").append(URLEncoder.encode(bestHash, "UTF-8"))
        }
        val candBody = httpGet(candUrl) ?: return null
        val candidates = JSONObject(candBody).optJSONArray("candidates") ?: return null
        if (candidates.length() == 0) return null
        // Pilih kandidat berduraasi cocok terbaik, bukan selalu [0]: [0] bisa versi lagu lain.
        var top: JSONObject? = null
        var topDurPenalty = Int.MAX_VALUE
        for (i in 0 until candidates.length()) {
            val cand = candidates.optJSONObject(i) ?: continue
            val durSec = (cand.optLong("duration", 0L) / 1000L).toInt().takeIf { it > 0 }
            if (!isDurationAcceptable(durationSec, durSec)) continue
            val penalty = if (durationSec != null && durSec != null) kotlin.math.abs(durSec - durationSec) else i
            if (penalty < topDurPenalty) {
                topDurPenalty = penalty
                top = cand
                if (penalty == 0) break
            }
        }
        top ?: return null
        val id = top.optString("id").takeIf { it.isNotBlank() } ?: return null
        val accesskey = top.optString("accesskey").takeIf { it.isNotBlank() } ?: return null

        // Try word-level KRC first
        val krcBody = httpGet(
            "https://lyrics.kugou.com/download?ver=1&client=pc&id=$id&accesskey=$accesskey&fmt=krc&charset=utf8",
        )
        if (!krcBody.isNullOrBlank()) {
            val contentB64 = runCatching { JSONObject(krcBody).optString("content") }.getOrNull().orEmpty()
            if (contentB64.isNotBlank()) {
                val decoded = runCatching { decodeKrc(Base64.decode(contentB64, Base64.DEFAULT)) }.getOrNull()
                if (!decoded.isNullOrBlank()) {
                    val krcLines = parseKrc(decoded)
                    if (krcLines.isNotEmpty()) {
                        return LyricsResult(synced = krcLines, source = SOURCE_KUGOU)
                    }
                }
            }
        }

        // Fallback to standard LRC from KuGou
        val lrcBody = httpGet(
            "https://lyrics.kugou.com/download?ver=1&client=pc&id=$id&accesskey=$accesskey&fmt=lrc&charset=utf8",
        ) ?: return null
        val lrcB64 = runCatching { JSONObject(lrcBody).optString("content") }.getOrNull().orEmpty()
        if (lrcB64.isBlank()) return null
        val lrcText = runCatching { String(Base64.decode(lrcB64, Base64.DEFAULT), Charsets.UTF_8) }.getOrNull()
            ?: return null
        val lines = parseLrc(lrcText)
        return if (lines.isNotEmpty()) LyricsResult(synced = lines, source = SOURCE_KUGOU) else null
    }

    private fun decodeKrc(bytes: ByteArray): String? {
        if (bytes.size <= 4) return null
        if (bytes[0] != 'k'.code.toByte() || bytes[1] != 'r'.code.toByte() ||
            bytes[2] != 'c'.code.toByte() || bytes[3] != '1'.code.toByte()
        ) {
            return null
        }
        val xored = ByteArray(bytes.size - 4)
        for (i in xored.indices) {
            xored[i] = (bytes[i + 4].toInt() xor KRC_KEY[i % KRC_KEY.size]).toByte()
        }
        val out = ByteArrayOutputStream()
        InflaterInputStream(ByteArrayInputStream(xored)).use { input ->
            val buf = ByteArray(4096)
            var total = 0
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                total += n
                if (total > MAX_RESPONSE_BYTES) return null
                out.write(buf, 0, n)
            }
        }
        return out.toString("UTF-8")
    }

    private fun parseKrc(raw: String): List<LyricLine> {
        val lineRegex = Regex("""^\[(\d+),(\d+)\](.*)$""")
        val wordRegex = Regex("""<(\d+),(\d+),\d+>([^<]*)""")
        val lines = mutableListOf<LyricLine>()
        raw.lineSequence().forEach { line ->
            val m = lineRegex.matchEntire(line.trim()) ?: return@forEach
            val lineStart = m.groupValues[1].toLongOrNull() ?: return@forEach
            val lineDur = m.groupValues[2].toLongOrNull() ?: 0L
            val content = m.groupValues[3]
            val words = mutableListOf<LyricWord>()
            val textBuilder = StringBuilder()
            for (wm in wordRegex.findAll(content)) {
                val offset = wm.groupValues[1].toLongOrNull() ?: 0L
                val dur = wm.groupValues[2].toLongOrNull() ?: 0L
                val wText = wm.groupValues[3]
                if (wText.isNotEmpty()) {
                    words.add(
                        LyricWord(
                            startMs = lineStart + offset,
                            endMs = lineStart + offset + dur.coerceAtLeast(60L),
                            text = wText,
                        ),
                    )
                    textBuilder.append(wText)
                }
            }
            val fullText = textBuilder.toString().trim()
            if (fullText.isNotEmpty()) {
                lines.add(
                    LyricLine(
                        timeMs = lineStart,
                        text = fullText,
                        endMs = lineStart + lineDur,
                        words = words,
                    ),
                )
            }
        }
        return lines.sortedBy { it.timeMs }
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
        val candDur = json.optDouble("duration", Double.NaN).takeIf { !it.isNaN() }?.toInt()
        if (!isDurationAcceptable(durationSec, candDur)) return null
        return parseLrcObject(json, SOURCE_LRCLIB)
    }

    private fun queryLrcLibSearch(title: String, artist: String, durationSec: Int?): LyricsResult? {
        val query = "$title $artist".trim()
        if (query.isBlank()) return null
        val qEnc = URLEncoder.encode(query, "UTF-8")
        val body = httpGet("https://lrclib.net/api/search?q=$qEnc") ?: return null
        val arr = JSONArray(body)
        if (arr.length() == 0) return null

        val syncedCandidates = mutableListOf<Pair<Double, JSONObject>>()
        var bestPlain: Pair<Double, JSONObject>? = null
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val candTitle = obj.optString("trackName", obj.optString("name", ""))
            val candArtist = obj.optString("artistName", "")
            val candDur = obj.optDouble("duration", Double.NaN).takeIf { !it.isNaN() }?.toInt()
            if (!isDurationAcceptable(durationSec, candDur)) continue
            val titleSim = titleSimilarity(title, candTitle)
            if (titleSim < 0.5) continue
            if (!artistMatches(artist, candArtist)) continue
            val score = candidateScore(titleSim, if (durationSec != null && candDur != null) abs(candDur - durationSec) else null, 0.0)
            val synced = obj.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }
            if (synced != null) {
                syncedCandidates.add(score to obj)
            } else {
                val plain = obj.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }
                if (plain != null && (bestPlain == null || score > bestPlain.first)) {
                    bestPlain = score to obj
                }
            }
        }
        val bestSynced = syncedCandidates.maxByOrNull { it.first }?.second
        return when {
            bestSynced != null -> parseLrcObject(bestSynced, SOURCE_LRCLIB)
            bestPlain != null -> parseLrcObject(bestPlain.second, SOURCE_LRCLIB)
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
                body.replace(Regex("""<\d{1,2}:\d{2}(?:[.:]\d{1,4})?>"""), "").trim()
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
        // Dedup (time,text) persis: file sumber tak rapi sering mengulang baris yang sama;
        // duplikat membuat highlight berkedip di satu baris.
        val sorted = result.sortedBy { it.timeMs }.distinctBy { it.timeMs to it.text }
        val mapped = sorted.mapIndexed { i, line ->
            val fallbackEnd = sorted.getOrNull(i + 1)?.timeMs ?: (line.timeMs + 4000L)
            if (line.endMs > line.timeMs) line else line.copy(endMs = fallbackEnd.coerceAtLeast(line.timeMs + 500L))
        }
        // Header [offset:] gaya Aeri: positif memajukan kata. Angka utuh = milidetik
        // (unit asli tag LRC), desimal = detik; nilai absurd disaturasi, tak pernah overflow.
        val headerOffsetMs = parseLrcOffsetHeader(raw)
        if (headerOffsetMs == 0L) return mapped
        return mapped.map { line ->
            val newTime = (line.timeMs - headerOffsetMs).coerceAtLeast(0L)
            line.copy(
                timeMs = newTime,
                endMs = (line.endMs - headerOffsetMs).coerceAtLeast(newTime),
                words = line.words.map { w ->
                    val ws = (w.startMs - headerOffsetMs).coerceAtLeast(0L)
                    w.copy(startMs = ws, endMs = (w.endMs - headerOffsetMs).coerceAtLeast(ws + 1L))
                },
            )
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
                    // Clamp kata ke jendela barisnya: span nakal ber-end melewati baris
                    // berikutnya tak boleh mencuri highlight baris lain.
                    val wStartClamped = wStart.coerceAtLeast(pBegin)
                    val wEndClamped = maxOf(wStartClamped + 60L, minOf(wEnd, pEnd))
                    val wText = unescapeXml(sm.groupValues[2].replace(Regex("<[^>]+>"), ""))
                    if (wText.isNotEmpty()) {
                        words.add(LyricWord(startMs = wStartClamped, endMs = wEndClamped, text = wText))
                    }
                }
            }
            val text = if (words.isNotEmpty()) {
                // Gabung teks antar-span juga (spasi di luar <span>): kata utuh tanpa spasi
                // antar-span bikin baris TTML terbaca "Helloworld".
                val builder = StringBuilder()
                var cursor = 0
                for (sm in spans) {
                    if (sm.range.first > cursor) {
                        builder.append(unescapeXml(inner.substring(cursor, sm.range.first).replace(Regex("<[^>]+>"), " ")))
                    }
                    builder.append(unescapeXml(sm.groupValues[2].replace(Regex("<[^>]+>"), "")))
                    cursor = sm.range.last + 1
                }
                if (cursor < inner.length) {
                    builder.append(unescapeXml(inner.substring(cursor).replace(Regex("<[^>]+>"), " ")))
                }
                builder.toString().replace(Regex("\\s+"), " ").trim()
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
        val parts = t.replace(',', '.').split(":")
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

    /** Baca tag [offset:] pertama di file LRC; 0 bila tak ada. Lihat konvensi Aeri di parseLrc. */
    private fun parseLrcOffsetHeader(raw: String): Long {
        val m = Regex("""(?im)^\s*\[offset:\s*([+-]?\d+(?:\.\d+)?)\s*]""").find(raw) ?: return 0L
        val v = m.groupValues[1]
        val ms = if (v.contains('.')) {
            (v.toDoubleOrNull()?.times(1000.0) ?: 0.0).toLong()
        } else {
            v.toLongOrNull() ?: 0L
        }
        return ms.coerceIn(-LRC_OFFSET_CLAMP_MS, LRC_OFFSET_CLAMP_MS)
    }

    private fun timestampToMs(minStr: String, secStr: String, fracStr: String): Long {
        val min = minStr.toLongOrNull() ?: 0L
        val sec = secStr.toLongOrNull() ?: 0L
        val ms = when (fracStr.length) {
            1 -> fracStr.toLongOrNull()?.times(100) ?: 0L
            2 -> fracStr.toLongOrNull()?.times(10) ?: 0L
            3 -> fracStr.toLongOrNull() ?: 0L
            // Fraksi >3 digit (mis. [01:02.3456]) dipotong ke milidetik — bukan dibuang ke 0.
            else -> fracStr.take(3).toLongOrNull() ?: 0L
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

    private fun httpGet(url: String, extraHeaders: Map<String, String> = emptyMap()): String? {
        if (!url.startsWith("https://", ignoreCase = true)) return null
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6_500
            readTimeout = 8_500
            requestMethod = "GET"
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) VaultlineMusic/1.0")
            setRequestProperty("Accept", "application/json, text/plain, */*")
            extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            if (conn.responseCode in 200..299) {
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var total = 0
                conn.inputStream.use { input ->
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > MAX_RESPONSE_BYTES) return null
                        out.write(buf, 0, n)
                    }
                }
                out.toString("UTF-8")
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        const val SOURCE_UNISON = "Unison"
        const val SOURCE_BETTER_LYRICS = "BetterLyrics"
        const val SOURCE_SIMPMUSIC = "SimpMusic"
        const val SOURCE_LRCLIB = "LRCLIB"
        const val SOURCE_NETEASE = "NetEase"
        const val SOURCE_KUGOU = "KuGou"
        const val SOURCE_YTM = "YouTube Music"

        private const val LYRICS_CACHE_SUBDIR = "music_lyrics"
        private const val MAX_RESPONSE_BYTES = 2 * 1024 * 1024
        /** Tolak keras kandidat meleset >5 detik dari durasi lagu (pola Aeri: gerbang ±3–4dtk). */
        private const val MAX_DURATION_DELTA_SEC = 5
        /** Batas aman header [offset:] LRC (ms) — nilai absurd disaturasi, tak pernah overflow. */
        internal const val LRC_OFFSET_CLAMP_MS = 30_000L

        /** Gerbang durasi murni: tanpa data durasi di salah satu sisi, kandidat lolos (tak dihukum). */
        internal fun durationAcceptable(expectedSec: Int?, candidateSec: Int?): Boolean {
            if (expectedSec == null || expectedSec <= 0 || candidateSec == null || candidateSec <= 0) return true
            return abs(candidateSec - expectedSec) <= MAX_DURATION_DELTA_SEC
        }

        /** Skor kandidat murni: kemiripan judul dominan, selisih durasi dihukum 0.15/dtk. */
        internal fun candidateScore(titleSim: Double, durationDeltaSec: Int?, fallbackPenalty: Double): Double {
            val penalty = if (durationDeltaSec != null) durationDeltaSec * 0.15 else fallbackPenalty
            return titleSim * 2.0 - penalty
        }
        private val KRC_KEY = intArrayOf(
            0x40, 0x47, 0x61, 0x77, 0x5E, 0x32, 0x74, 0x47,
            0x51, 0x36, 0x31, 0x2D, 0xCE, 0xD2, 0x6E, 0x69,
        )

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
            'ー' to "",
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
