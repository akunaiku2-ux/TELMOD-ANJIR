/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Klien InnerTube YouTube Music Kotlin murni lengkap dengan autentikasi Cookie + SAPISIDHASH, sinkronisasi profil & like akun, resolver audio multi-client (ANDROID_VR, TVHTML5_SIMPLY_EMBEDDED_PLAYER, IOS, ANDROID_MUSIC, ANDROID, WEB_REMIX), plus fallback Piped & Invidious API biar lagu tetap bisa diputar walau kena cek bot.
 */

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class HomeFeedResult(
    val moods: List<MusicMoodChip>,
    val shelves: List<MusicShelf>,
)

data class ResolvedStream(
    val url: String,
    val mimeType: String,
    val bitrate: Int,
    val durationMs: Long,
    val userAgent: String,
    val source: String = "innertube",
    val headers: Map<String, String> = emptyMap(),
)

class BotCheckException(message: String) : Exception(message)

class InnerTubeClient {
    private val baseUrl = "https://music.youtube.com/youtubei/v1"
    private val webUserAgent =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    @Volatile private var visitorData: String? = null
    @Volatile var authSession: MusicAuthSession? = null

    suspend fun fetchAccountInfo(): MusicAccountState? = withContext(Dispatchers.IO) {
        val sess = authSession ?: return@withContext null
        val body = webRemixContextBody()
        val json = postJson("$baseUrl/account/account_menu", body, webUserAgent, sess.toAuthHeaders())
            ?: return@withContext MusicAccountState(isSignedIn = true)
        val header = findFirstObjectByKey(json, "activeAccountHeaderRenderer")
            ?: return@withContext MusicAccountState(isSignedIn = true)
        val name = header.optJSONObject("accountName")?.runsText()
        val handle = header.optJSONObject("channelHandle")?.runsText()
            ?: header.optJSONObject("email")?.runsText()
        val avatar = header.optJSONObject("accountPhoto")?.bestThumbUrl()
        MusicAccountState(
            isSignedIn = true,
            displayName = name?.takeIf { it.isNotBlank() },
            handle = handle?.takeIf { it.isNotBlank() },
            avatarUrl = avatar,
        )
    }

    suspend fun setLikeStatus(videoId: String, liked: Boolean) = withContext(Dispatchers.IO) {
        val sess = authSession ?: return@withContext
        val endpoint = if (liked) "$baseUrl/like/like" else "$baseUrl/like/removelike"
        val body = webRemixContextBody().apply {
            put("target", JSONObject().apply { put("videoId", videoId) })
        }
        runCatching { postJson(endpoint, body, webUserAgent, sess.toAuthHeaders()) }
    }

    suspend fun fetchHome(params: String? = null): HomeFeedResult = withContext(Dispatchers.IO) {
        val body = webRemixContextBody().apply {
            put("browseId", "FEmusic_home")
            if (!params.isNullOrBlank()) put("params", params)
        }
        val json = postJson("$baseUrl/browse", body, webUserAgent, authSession?.toAuthHeaders().orEmpty())
            ?: error("Unable to load YouTube Music home")
        extractVisitorData(json)
        val moods = parseMoodChips(json)
        val shelves = parseShelves(json)
        HomeFeedResult(moods = moods, shelves = shelves)
    }

    suspend fun fetchExplore(): List<MusicShelf> = withContext(Dispatchers.IO) {
        val body = webRemixContextBody().apply {
            put("browseId", "FEmusic_explore")
        }
        val json = postJson("$baseUrl/browse", body, webUserAgent, authSession?.toAuthHeaders().orEmpty())
            ?: error("Unable to load YouTube Music explore")
        extractVisitorData(json)
        parseShelves(json)
    }

    suspend fun fetchSearchSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val body = webRemixContextBody().apply {
            put("input", query.trim())
        }
        val json = postJson("$baseUrl/music/get_search_suggestions", body, webUserAgent, authSession?.toAuthHeaders().orEmpty())
            ?: return@withContext emptyList()
        val out = linkedSetOf<String>()
        val contents = json.optJSONArray("contents") ?: return@withContext emptyList()
        for (i in 0 until contents.length()) {
            val section = contents.optJSONObject(i)
                ?.optJSONObject("searchSuggestionsSectionRenderer")
                ?.optJSONArray("contents") ?: continue
            for (j in 0 until section.length()) {
                val sug = section.optJSONObject(j)
                    ?.optJSONObject("searchSuggestionRenderer")
                    ?.optJSONObject("navigationEndpoint")
                    ?.optJSONObject("searchEndpoint")
                    ?.optString("query")
                if (!sug.isNullOrBlank()) out.add(sug)
            }
        }
        out.take(8)
    }

    suspend fun search(query: String, filter: MusicSearchFilter): List<MusicBrowseItem> = withContext(Dispatchers.IO) {
        val body = webRemixContextBody().apply {
            put("query", query.trim())
            filter.params?.let { put("params", it) }
        }
        val json = postJson("$baseUrl/search", body, webUserAgent, authSession?.toAuthHeaders().orEmpty())
            ?: error("Search request failed")
        extractVisitorData(json)
        val results = mutableListOf<MusicBrowseItem>()
        collectSearchItems(json, results)
        results.distinctBy { "${it.kind}_${it.id}_${it.title}" }
    }

    suspend fun fetchBrowseDetail(browseId: String, kind: MusicItemKind): MusicBrowseDetail = withContext(Dispatchers.IO) {
        val body = webRemixContextBody().apply {
            put("browseId", browseId)
        }
        val json = postJson("$baseUrl/browse", body, webUserAgent, authSession?.toAuthHeaders().orEmpty())
            ?: error("Unable to open item")
        val headerObj = json.optJSONObject("header")
            ?.let { h ->
                h.optJSONObject("musicResponsiveHeaderRenderer")
                    ?: h.optJSONObject("musicDetailHeaderRenderer")
                    ?: h.optJSONObject("musicImmersiveHeaderRenderer")
                    ?: h.optJSONObject("musicVisualHeaderRenderer")
            }
        val title = headerObj?.optJSONObject("title")?.runsText().orEmpty().ifBlank { "Collection" }
        val subtitle = headerObj?.optJSONObject("subtitle")?.runsText().orEmpty()
        val description = headerObj?.optJSONObject("description")
            ?.optJSONObject("musicDescriptionShelfRenderer")
            ?.optJSONObject("description")
            ?.runsText()
            ?: headerObj?.optJSONObject("description")?.runsText()
        val thumb = headerObj?.optJSONObject("thumbnail")?.bestThumbUrl()
            ?: headerObj?.optJSONObject("foregroundThumbnail")?.bestThumbUrl()
        val tracks = mutableListOf<MusicTrack>()
        collectTracksFromResponsiveItems(json, tracks)
        val deduped = tracks.distinctBy { it.videoId }.map { t ->
            if (t.thumbnailUrl.isNullOrBlank() && !thumb.isNullOrBlank()) t.copy(thumbnailUrl = thumb) else t
        }
        MusicBrowseDetail(
            browseId = browseId,
            title = title,
            subtitle = subtitle,
            description = description,
            thumbnailUrl = thumb,
            kind = kind,
            tracks = deduped,
        )
    }

    suspend fun fetchRadioQueue(videoId: String, radioMode: RadioMode = RadioMode.NORMAL): List<MusicTrack> =
        withContext(Dispatchers.IO) {
            val body = webRemixContextBody().apply {
                put("videoId", videoId)
                put("playlistId", "RDAMVM$videoId")
                put("isAudioOnly", true)
                put("enablePersistentPlaylistPanel", true)
                put("tunerSettingValue", "AUTOMIX_SETTING_NORMAL")
                put("params", radioMode.suffixParams)
            }
            val json = postJson("$baseUrl/next", body, webUserAgent, authSession?.toAuthHeaders().orEmpty())
                ?: return@withContext emptyList()
            val out = mutableListOf<MusicTrack>()
            collectPlaylistPanelTracks(json, out)
            out.distinctBy { it.videoId }
        }

    suspend fun fetchLyricsPlain(videoId: String): String? = withContext(Dispatchers.IO) {
        val headers = authSession?.toAuthHeaders().orEmpty()
        val nextBody = webRemixContextBody().apply {
            put("videoId", videoId)
            put("isAudioOnly", true)
        }
        val nextJson = postJson("$baseUrl/next", nextBody, webUserAgent, headers) ?: return@withContext null
        val lyricsBrowseId = findLyricsBrowseId(nextJson) ?: return@withContext null
        val browseBody = webRemixContextBody().apply {
            put("browseId", lyricsBrowseId)
        }
        val browseJson = postJson("$baseUrl/browse", browseBody, webUserAgent, headers) ?: return@withContext null
        findDescriptionShelfText(browseJson)
    }

    suspend fun resolveAudioStream(videoId: String): ResolvedStream = withContext(Dispatchers.IO) {
        val sess = authSession
        val clients = buildList {
            // 1. Native clients that return direct unsigned streams (no web cookies sent!)
            add(
                PlayerClientSpec(
                    endpoint = "https://www.youtube.com/youtubei/v1/player",
                    clientName = "VISIONOS",
                    clientVersion = "0.1",
                    androidSdkVersion = null,
                    userAgent = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Safari/605.1.15",
                    clientIdHeader = "101",
                    sendOrigin = false,
                ),
            )
            add(
                PlayerClientSpec(
                    endpoint = "https://www.youtube.com/youtubei/v1/player",
                    clientName = "ANDROID_VR",
                    clientVersion = "1.61.48",
                    androidSdkVersion = 32,
                    userAgent = "com.google.android.apps.youtube.vr.oculus/1.61.48 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
                    clientIdHeader = "28",
                    sendOrigin = false,
                ),
            )
            add(
                PlayerClientSpec(
                    endpoint = "https://www.youtube.com/youtubei/v1/player",
                    clientName = "IOS",
                    clientVersion = "20.10.4",
                    androidSdkVersion = null,
                    userAgent = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
                    clientIdHeader = "5",
                    sendOrigin = false,
                ),
            )
            // 2. Web/Embedded clients that DO accept browser SAPISIDHASH cookies properly
            add(
                PlayerClientSpec(
                    endpoint = "https://www.youtube.com/youtubei/v1/player",
                    clientName = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
                    clientVersion = "2.0",
                    androidSdkVersion = null,
                    userAgent = "Mozilla/5.0 (Cobalt/23.lts.2.309559-gold) TVHTML5",
                    clientIdHeader = "85",
                    isEmbedded = true,
                    sendAuth = sess != null,
                    sendOrigin = true,
                    originOverride = "https://www.youtube.com",
                ),
            )
            if (sess != null) {
                add(
                    PlayerClientSpec(
                        endpoint = "https://www.youtube.com/youtubei/v1/player",
                        clientName = "WEB_EMBEDDED_PLAYER",
                        clientVersion = "1.20250120.01.00",
                        androidSdkVersion = null,
                        userAgent = webUserAgent,
                        clientIdHeader = "56",
                        isEmbedded = true,
                        sendAuth = true,
                        sendOrigin = true,
                        originOverride = "https://www.youtube.com",
                    ),
                )
                add(
                    PlayerClientSpec(
                        endpoint = "https://m.youtube.com/youtubei/v1/player",
                        clientName = "MWEB",
                        clientVersion = "2.20250120.01.00",
                        androidSdkVersion = null,
                        userAgent = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
                        clientIdHeader = "2",
                        sendAuth = true,
                        sendOrigin = true,
                        originOverride = "https://m.youtube.com",
                    ),
                )
                add(
                    PlayerClientSpec(
                        endpoint = "$baseUrl/player",
                        clientName = "WEB_REMIX",
                        clientVersion = "1.20250120.01.00",
                        androidSdkVersion = null,
                        userAgent = webUserAgent,
                        clientIdHeader = "67",
                        sendAuth = true,
                        sendOrigin = true,
                        originOverride = "https://music.youtube.com",
                    ),
                )
            }
            add(
                PlayerClientSpec(
                    endpoint = "https://www.youtube.com/youtubei/v1/player",
                    clientName = "ANDROID_TESTSUITE",
                    clientVersion = "1.9",
                    androidSdkVersion = 30,
                    userAgent = "com.google.android.youtube/1.9 (Linux; U; Android 11; en_US) gzip",
                    clientIdHeader = "30",
                    sendOrigin = false,
                ),
            )
            add(
                PlayerClientSpec(
                    endpoint = "https://www.youtube.com/youtubei/v1/player",
                    clientName = "ANDROID",
                    clientVersion = "20.10.38",
                    androidSdkVersion = 34,
                    userAgent = "com.google.android.youtube/20.10.38 (Linux; U; Android 14; en_US) gzip",
                    clientIdHeader = "3",
                    sendOrigin = false,
                ),
            )
        }

        var lastError = "No playable audio stream found"
        var sawBotCheck = false

        for (spec in clients) {
            val payload = JSONObject().apply {
                put(
                    "context",
                    JSONObject().apply {
                        put(
                            "client",
                            JSONObject().apply {
                                put("clientName", spec.clientName)
                                put("clientVersion", spec.clientVersion)
                                put("hl", "en")
                                put("gl", "US")
                                if (spec.androidSdkVersion != null) put("androidSdkVersion", spec.androidSdkVersion)
                                when (spec.clientName) {
                                    "IOS" -> {
                                        put("deviceMake", "Apple")
                                        put("deviceModel", "iPhone16,2")
                                        put("osName", "iPhone")
                                        put("osVersion", "18.3.2.22D82")
                                    }
                                    "VISIONOS" -> {
                                        put("deviceMake", "Apple")
                                        put("deviceModel", "RealityDevice14,1")
                                        put("osName", "visionOS")
                                        put("osVersion", "2.0.22N320")
                                    }
                                }
                                visitorData?.let { put("visitorData", it) }
                            },
                        )
                        if (spec.isEmbedded) {
                            put(
                                "thirdParty",
                                JSONObject().apply { put("embedUrl", "https://www.youtube.com/") },
                            )
                        }
                    },
                )
                put("videoId", videoId)
                put("contentCheckOk", true)
                put("racyCheckOk", true)
            }

            val headers = buildMap {
                put("X-YouTube-Client-Name", spec.clientIdHeader)
                put("X-YouTube-Client-Version", spec.clientVersion)
                if (spec.sendAuth && sess != null) {
                    val origin = spec.originOverride ?: "https://music.youtube.com"
                    putAll(sess.toAuthHeaders(origin))
                }
            }

            val resp = runCatching {
                postJson(
                    url = spec.endpoint,
                    body = payload,
                    userAgent = spec.userAgent,
                    extraHeaders = headers,
                    sendOrigin = spec.sendOrigin,
                    originOverride = spec.originOverride,
                )
            }.getOrNull() ?: continue

            val status = resp.optJSONObject("playabilityStatus")?.optString("status").orEmpty()
            if (status.isNotBlank() && status != "OK") {
                val reason = resp.optJSONObject("playabilityStatus")?.optString("reason").orEmpty()
                if (reason.contains("bot", ignoreCase = true) || status == "LOGIN_REQUIRED") {
                    sawBotCheck = true
                }
                if (reason.isNotBlank()) lastError = reason
                continue
            }

            val streamingData = resp.optJSONObject("streamingData") ?: continue
            val adaptive = streamingData.optJSONArray("adaptiveFormats")
            val combined = streamingData.optJSONArray("formats")
            val candidates = mutableListOf<ResolvedStream>()
            val playbackHeaders = buildMap {
                if (spec.sendOrigin) {
                    val origin = spec.originOverride ?: "https://music.youtube.com"
                    put("Origin", origin)
                    put("Referer", "$origin/")
                }
                if (spec.sendAuth && sess != null) {
                    put("Cookie", sess.cookie)
                }
            }

            fun inspectFormats(arr: JSONArray?, audioOnlyPreferred: Boolean) {
                if (arr == null) return
                for (i in 0 until arr.length()) {
                    val f = arr.optJSONObject(i) ?: continue
                    if (f.has("signatureCipher") || f.has("cipher")) continue
                    val streamUrl = f.optString("url")
                    if (!streamUrl.startsWith("http")) continue
                    val mime = f.optString("mimeType")
                    val isAudio = mime.startsWith("audio/", ignoreCase = true)
                    if (audioOnlyPreferred && !isAudio) continue
                    val bitrate = f.optInt("bitrate", 0)
                    val durationMs = f.optString("approxDurationMs").toLongOrNull() ?: 0L
                    val scoreBonus = if (mime.contains("mp4", ignoreCase = true)) 15_000 else 0
                    candidates.add(
                        ResolvedStream(
                            url = streamUrl,
                            mimeType = mime,
                            bitrate = bitrate + scoreBonus,
                            durationMs = durationMs,
                            userAgent = spec.userAgent,
                            source = spec.clientName,
                            headers = playbackHeaders,
                        ),
                    )
                }
            }

            inspectFormats(adaptive, audioOnlyPreferred = true)
            if (candidates.isEmpty()) inspectFormats(combined, audioOnlyPreferred = false)

            val best = candidates.maxByOrNull { it.bitrate }
            if (best != null) return@withContext best
        }

        // Layer 3 fallback: public Piped & Invidious audio stream proxies
        resolveViaPiped(videoId)?.let { return@withContext it }
        resolveViaInvidious(videoId)?.let { return@withContext it }

        if (sawBotCheck) throw BotCheckException(lastError)
        error(lastError)
    }

    private fun resolveViaPiped(videoId: String): ResolvedStream? {
        val instances = listOf(
            "https://pipedapi.kavin.rocks",
            "https://pipedapi.adminforge.de",
            "https://api.piped.private.coffee",
            "https://pipedapi.moomoo.me",
        )
        for (base in instances) {
            val body = runCatching { getString("$base/streams/$videoId") }.getOrNull() ?: continue
            val json = runCatching { JSONObject(body) }.getOrNull() ?: continue
            val streams = json.optJSONArray("audioStreams") ?: continue
            val durationSec = json.optLong("duration", 0L)
            var best: ResolvedStream? = null
            for (i in 0 until streams.length()) {
                val s = streams.optJSONObject(i) ?: continue
                val u = s.optString("url")
                if (!u.startsWith("http")) continue
                val mime = s.optString("mimeType", "audio/mp4")
                val bitrate = s.optInt("bitrate", 0) + if (mime.contains("mp4", true)) 12_000 else 0
                if (best == null || bitrate > best.bitrate) {
                    best = ResolvedStream(
                        url = u,
                        mimeType = mime,
                        bitrate = bitrate,
                        durationMs = durationSec * 1000L,
                        userAgent = webUserAgent,
                        source = "piped",
                    )
                }
            }
            if (best != null) return best
        }
        return null
    }

    private fun resolveViaInvidious(videoId: String): ResolvedStream? {
        val instances = listOf(
            "https://inv.nadeko.net",
            "https://invidious.nerdvpn.de",
            "https://yewtu.be",
        )
        for (base in instances) {
            val body = runCatching { getString("$base/api/v1/videos/$videoId") }.getOrNull() ?: continue
            val json = runCatching { JSONObject(body) }.getOrNull() ?: continue
            val adaptive = json.optJSONArray("adaptiveFormats") ?: continue
            val lengthSec = json.optLong("lengthSeconds", 0L)
            var best: ResolvedStream? = null
            for (i in 0 until adaptive.length()) {
                val f = adaptive.optJSONObject(i) ?: continue
                val type = f.optString("type")
                if (!type.startsWith("audio/", true)) continue
                val u = f.optString("url")
                if (!u.startsWith("http")) continue
                val bitrate = f.optString("bitrate").toIntOrNull() ?: f.optInt("bitrate", 0)
                val bonus = if (type.contains("mp4", true)) 12_000 else 0
                if (best == null || bitrate + bonus > best.bitrate) {
                    best = ResolvedStream(
                        url = u,
                        mimeType = type,
                        bitrate = bitrate + bonus,
                        durationMs = lengthSec * 1000L,
                        userAgent = webUserAgent,
                        source = "invidious",
                    )
                }
            }
            if (best != null) return best
        }
        return null
    }

    private data class PlayerClientSpec(
        val endpoint: String,
        val clientName: String,
        val clientVersion: String,
        val androidSdkVersion: Int?,
        val userAgent: String,
        val clientIdHeader: String,
        val isEmbedded: Boolean = false,
        val sendAuth: Boolean = false,
        val sendOrigin: Boolean = true,
        val originOverride: String? = null,
    )

    private fun webRemixContextBody(): JSONObject = JSONObject().apply {
        put(
            "context",
            JSONObject().apply {
                put(
                    "client",
                    JSONObject().apply {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", "1.20250115.01.00")
                        put("hl", "en")
                        put("gl", "US")
                        visitorData?.let { put("visitorData", it) }
                    },
                )
            },
        )
    }

    private fun extractVisitorData(json: JSONObject) {
        val vd = json.optJSONObject("responseContext")?.optString("visitorData")
        if (!vd.isNullOrBlank()) visitorData = vd
    }

    private fun getString(url: String): String? {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 7_000
            readTimeout = 8_000
            setRequestProperty("User-Agent", webUserAgent)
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

    private fun postJson(
        url: String,
        body: JSONObject,
        userAgent: String,
        extraHeaders: Map<String, String> = emptyMap(),
        sendOrigin: Boolean = true,
        originOverride: String? = null,
    ): JSONObject? {
        val derivedOrigin = originOverride ?: when {
            url.contains("music.youtube.com") -> "https://music.youtube.com"
            url.contains("m.youtube.com") -> "https://m.youtube.com"
            else -> "https://www.youtube.com"
        }
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 12_000
            readTimeout = 15_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("User-Agent", userAgent)
            if (sendOrigin) {
                setRequestProperty("Origin", derivedOrigin)
                setRequestProperty("Referer", "$derivedOrigin/")
            }
            setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            visitorData?.let { setRequestProperty("X-Goog-Visitor-Id", it) }
            extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code in 200..299 && text.isNotBlank()) JSONObject(text) else null
        } finally {
            conn.disconnect()
        }
    }

    private fun findFirstObjectByKey(node: Any?, key: String): JSONObject? {
        when (node) {
            is JSONObject -> {
                node.optJSONObject(key)?.let { return it }
                val keys = node.keys()
                while (keys.hasNext()) {
                    findFirstObjectByKey(node.opt(keys.next()), key)?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findFirstObjectByKey(node.opt(i), key)?.let { return it }
                }
            }
        }
        return null
    }

    private fun parseMoodChips(root: JSONObject): List<MusicMoodChip> {
        val out = mutableListOf<MusicMoodChip>()
        val header = root.optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
            ?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONObject("header")
            ?.optJSONObject("chipCloudRenderer")
            ?.optJSONArray("chips")
            ?: return out
        for (i in 0 until header.length()) {
            val chip = header.optJSONObject(i)?.optJSONObject("chipCloudChipRenderer") ?: continue
            val text = chip.optJSONObject("text")?.runsText().orEmpty()
            val params = chip.optJSONObject("navigationEndpoint")
                ?.optJSONObject("browseEndpoint")
                ?.optString("params")
                .orEmpty()
            if (text.isNotBlank() && params.isNotBlank()) {
                out.add(MusicMoodChip(title = text, params = params))
            }
        }
        return out
    }

    private fun parseShelves(root: JSONObject): List<MusicShelf> {
        val shelves = mutableListOf<MusicShelf>()
        collectShelves(root, shelves)
        return shelves.filter { it.items.isNotEmpty() }
    }

    private fun collectShelves(node: Any?, out: MutableList<MusicShelf>) {
        when (node) {
            is JSONObject -> {
                node.optJSONObject("musicCarouselShelfRenderer")?.let { shelf ->
                    val title = shelf.optJSONObject("header")
                        ?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")
                        ?.optJSONObject("title")
                        ?.runsText()
                        .orEmpty()
                    val contents = shelf.optJSONArray("contents")
                    val items = mutableListOf<MusicBrowseItem>()
                    if (contents != null) {
                        for (i in 0 until contents.length()) {
                            val itemObj = contents.optJSONObject(i) ?: continue
                            itemObj.optJSONObject("musicTwoRowItemRenderer")?.let { parseTwoRowItem(it) }?.let { items.add(it) }
                            itemObj.optJSONObject("musicResponsiveListItemRenderer")?.let { parseResponsiveItem(it) }?.let { items.add(it) }
                        }
                    }
                    if (items.isNotEmpty()) {
                        val isVertical = items.all { it.kind == MusicItemKind.SONG } && items.size >= 4 && title.contains("Quick picks", ignoreCase = true)
                        out.add(MusicShelf(title = title, items = items, isHorizontal = !isVertical))
                    }
                    return
                }
                node.optJSONObject("musicShelfRenderer")?.let { shelf ->
                    val title = shelf.optJSONObject("title")?.runsText().orEmpty()
                    val contents = shelf.optJSONArray("contents")
                    val items = mutableListOf<MusicBrowseItem>()
                    if (contents != null) {
                        for (i in 0 until contents.length()) {
                            val itemObj = contents.optJSONObject(i) ?: continue
                            itemObj.optJSONObject("musicResponsiveListItemRenderer")?.let { parseResponsiveItem(it) }?.let { items.add(it) }
                        }
                    }
                    if (items.isNotEmpty()) out.add(MusicShelf(title = title, items = items, isHorizontal = false))
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    collectShelves(node.opt(keys.next()), out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) collectShelves(node.opt(i), out)
            }
        }
    }

    private fun collectSearchItems(node: Any?, out: MutableList<MusicBrowseItem>) {
        when (node) {
            is JSONObject -> {
                node.optJSONObject("musicResponsiveListItemRenderer")?.let { r ->
                    parseResponsiveItem(r)?.let { out.add(it) }
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) collectSearchItems(node.opt(keys.next()), out)
            }
            is JSONArray -> {
                for (i in 0 until node.length()) collectSearchItems(node.opt(i), out)
            }
        }
    }

    private fun collectTracksFromResponsiveItems(node: Any?, out: MutableList<MusicTrack>) {
        when (node) {
            is JSONObject -> {
                node.optJSONObject("musicResponsiveListItemRenderer")?.let { r ->
                    parseResponsiveItem(r)?.track?.let { out.add(it) }
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) collectTracksFromResponsiveItems(node.opt(keys.next()), out)
            }
            is JSONArray -> {
                for (i in 0 until node.length()) collectTracksFromResponsiveItems(node.opt(i), out)
            }
        }
    }

    private fun collectPlaylistPanelTracks(node: Any?, out: MutableList<MusicTrack>) {
        when (node) {
            is JSONObject -> {
                node.optJSONObject("playlistPanelVideoRenderer")?.let { r ->
                    val videoId = r.optString("videoId")
                    if (videoId.isBlank()) return
                    val title = r.optJSONObject("title")?.runsText().orEmpty()
                    val byline = r.optJSONObject("shortBylineText")?.runsText()
                        ?: r.optJSONObject("longBylineText")?.runsText().orEmpty()
                    val artist = byline.substringBefore(" • ").trim()
                    val lengthText = r.optJSONObject("lengthText")?.runsText()
                    val thumb = r.optJSONObject("thumbnail")?.bestThumbUrl()
                    out.add(
                        MusicTrack(
                            videoId = videoId,
                            title = title.ifBlank { "Unknown" },
                            artist = artist,
                            durationText = lengthText,
                            durationMs = parseDurationMs(lengthText),
                            thumbnailUrl = thumb,
                        ),
                    )
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) collectPlaylistPanelTracks(node.opt(keys.next()), out)
            }
            is JSONArray -> {
                for (i in 0 until node.length()) collectPlaylistPanelTracks(node.opt(i), out)
            }
        }
    }

    private fun parseTwoRowItem(r: JSONObject): MusicBrowseItem? {
        val title = r.optJSONObject("title")?.runsText().orEmpty()
        if (title.isBlank()) return null
        val subtitle = r.optJSONObject("subtitle")?.runsText().orEmpty()
        val thumb = r.optJSONObject("thumbnailRenderer")?.bestThumbUrl()
        val nav = r.optJSONObject("navigationEndpoint")
        val watchVideoId = nav?.optJSONObject("watchEndpoint")?.optString("videoId")?.takeIf { it.isNotBlank() }
        val browseId = nav?.optJSONObject("browseEndpoint")?.optString("browseId")?.takeIf { it.isNotBlank() }
        val pageType = nav?.optJSONObject("browseEndpoint")
            ?.optJSONObject("browseEndpointContextSupportedConfigs")
            ?.optJSONObject("browseEndpointContextMusicConfig")
            ?.optString("pageType")
            .orEmpty()

        return when {
            watchVideoId != null -> {
                val artist = subtitle.substringBefore(" • ").trim()
                val track = MusicTrack(
                    videoId = watchVideoId,
                    title = title,
                    artist = artist,
                    durationText = null,
                    thumbnailUrl = thumb,
                    isVideo = pageType.contains("VIDEO", ignoreCase = true),
                )
                MusicBrowseItem(
                    id = watchVideoId,
                    title = title,
                    subtitle = subtitle,
                    thumbnailUrl = thumb,
                    kind = MusicItemKind.SONG,
                    track = track,
                )
            }
            browseId != null -> {
                val kind = when {
                    pageType.contains("ARTIST", ignoreCase = true) || browseId.startsWith("UC") -> MusicItemKind.ARTIST
                    pageType.contains("ALBUM", ignoreCase = true) || browseId.startsWith("MPRE") -> MusicItemKind.ALBUM
                    else -> MusicItemKind.PLAYLIST
                }
                MusicBrowseItem(
                    id = browseId,
                    title = title,
                    subtitle = subtitle,
                    thumbnailUrl = thumb,
                    kind = kind,
                )
            }
            else -> null
        }
    }

    private fun parseResponsiveItem(r: JSONObject): MusicBrowseItem? {
        val flex = r.optJSONArray("flexColumns") ?: return null
        val titleCol = flex.optJSONObject(0)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
        val title = titleCol?.runsText().orEmpty()
        if (title.isBlank()) return null

        val subRuns = flex.optJSONObject(1)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.optJSONArray("runs")
        val subtitle = flex.optJSONObject(1)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.runsText()
            .orEmpty()

        val thumb = r.optJSONObject("thumbnail")?.bestThumbUrl()
        val overlayVideoId = r.optJSONObject("overlay")
            ?.optJSONObject("musicItemThumbnailOverlayRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("musicPlayButtonRenderer")
            ?.optJSONObject("playNavigationEndpoint")
            ?.optJSONObject("watchEndpoint")
            ?.optString("videoId")
            ?.takeIf { it.isNotBlank() }
        val playlistItemVideoId = r.optJSONObject("playlistItemData")
            ?.optString("videoId")
            ?.takeIf { it.isNotBlank() }
        val titleWatchVideoId = titleCol?.optJSONArray("runs")
            ?.optJSONObject(0)
            ?.optJSONObject("navigationEndpoint")
            ?.optJSONObject("watchEndpoint")
            ?.optString("videoId")
            ?.takeIf { it.isNotBlank() }
        val navBrowse = r.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")
        val browseId = navBrowse?.optString("browseId")?.takeIf { it.isNotBlank() }
        val pageType = navBrowse?.optJSONObject("browseEndpointContextSupportedConfigs")
            ?.optJSONObject("browseEndpointContextMusicConfig")
            ?.optString("pageType")
            .orEmpty()

        val videoId = overlayVideoId ?: playlistItemVideoId ?: titleWatchVideoId
        if (videoId != null) {
            var artistId: String? = null
            var albumId: String? = null
            var albumName: String? = null
            var durationText: String? = null
            val artistParts = mutableListOf<String>()
            if (subRuns != null) {
                for (i in 0 until subRuns.length()) {
                    val run = subRuns.optJSONObject(i) ?: continue
                    val txt = run.optString("text").trim()
                    if (txt.isEmpty() || txt == "•" || txt == "·" || txt == ",") continue
                    val runBrowse = run.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")
                    val rId = runBrowse?.optString("browseId").orEmpty()
                    val rType = runBrowse?.optJSONObject("browseEndpointContextSupportedConfigs")
                        ?.optJSONObject("browseEndpointContextMusicConfig")
                        ?.optString("pageType").orEmpty()
                    when {
                        Regex("^\\d{1,2}:\\d{2}(?::\\d{2})?$").matches(txt) -> durationText = txt
                        rType.contains("ARTIST", ignoreCase = true) || rId.startsWith("UC") -> {
                            if (artistId == null) artistId = rId
                            artistParts.add(txt)
                        }
                        rType.contains("ALBUM", ignoreCase = true) || rId.startsWith("MPRE") -> {
                            albumId = rId
                            albumName = txt
                        }
                    }
                }
            }
            if (durationText == null) {
                val fixed = r.optJSONArray("fixedColumns")
                durationText = fixed?.optJSONObject(0)
                    ?.optJSONObject("musicResponsiveListItemFixedColumnRenderer")
                    ?.optJSONObject("text")
                    ?.runsText()
            }
            val artist = if (artistParts.isNotEmpty()) {
                artistParts.joinToString(", ")
            } else {
                subtitle.split(" • ").firstOrNull { !it.equals("Song", true) && !it.equals("Video", true) }
                    ?.trim()
                    .orEmpty()
            }
            val track = MusicTrack(
                videoId = videoId,
                title = title,
                artist = artist,
                album = albumName,
                artistId = artistId,
                albumId = albumId,
                durationText = durationText,
                durationMs = parseDurationMs(durationText),
                thumbnailUrl = thumb,
                isVideo = subtitle.startsWith("Video", ignoreCase = true),
            )
            return MusicBrowseItem(
                id = videoId,
                title = title,
                subtitle = subtitle,
                thumbnailUrl = thumb,
                kind = if (track.isVideo) MusicItemKind.VIDEO else MusicItemKind.SONG,
                track = track,
            )
        }

        if (browseId != null) {
            val kind = when {
                pageType.contains("ARTIST", ignoreCase = true) || browseId.startsWith("UC") -> MusicItemKind.ARTIST
                pageType.contains("ALBUM", ignoreCase = true) || browseId.startsWith("MPRE") -> MusicItemKind.ALBUM
                else -> MusicItemKind.PLAYLIST
            }
            return MusicBrowseItem(
                id = browseId,
                title = title,
                subtitle = subtitle,
                thumbnailUrl = thumb,
                kind = kind,
            )
        }
        return null
    }

    private fun findLyricsBrowseId(node: Any?): String? {
        when (node) {
            is JSONObject -> {
                val tab = node.optJSONObject("tabRenderer")
                if (tab != null && tab.optString("title").equals("Lyrics", ignoreCase = true)) {
                    return tab.optJSONObject("endpoint")?.optJSONObject("browseEndpoint")?.optString("browseId")
                        ?.takeIf { it.isNotBlank() }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    findLyricsBrowseId(node.opt(keys.next()))?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findLyricsBrowseId(node.opt(i))?.let { return it }
                }
            }
        }
        return null
    }

    private fun findDescriptionShelfText(node: Any?): String? {
        when (node) {
            is JSONObject -> {
                node.optJSONObject("musicDescriptionShelfRenderer")?.let { s ->
                    return s.optJSONObject("description")?.runsText()?.takeIf { it.isNotBlank() }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    findDescriptionShelfText(node.opt(keys.next()))?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findDescriptionShelfText(node.opt(i))?.let { return it }
                }
            }
        }
        return null
    }

    private fun JSONObject.runsText(): String {
        val runs = optJSONArray("runs")
        if (runs != null) {
            return buildString {
                for (i in 0 until runs.length()) {
                    append(runs.optJSONObject(i)?.optString("text").orEmpty())
                }
            }
        }
        return optString("simpleText")
    }

    private fun JSONObject.bestThumbUrl(): String? {
        val arr = optJSONObject("musicThumbnailRenderer")?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
            ?: optJSONObject("croppedSquareThumbnailRenderer")?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
            ?: optJSONObject("thumbnail")?.optJSONArray("thumbnails")
            ?: optJSONArray("thumbnails")
            ?: return null
        var best: String? = null
        var bestW = -1
        for (i in 0 until arr.length()) {
            val t = arr.optJSONObject(i) ?: continue
            val u = t.optString("url")
            val w = t.optInt("width", 0)
            if (u.startsWith("http") && w >= bestW) {
                bestW = w
                best = u
            }
        }
        return best
    }

    private fun parseDurationMs(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val parts = raw.trim().split(":").mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            2 -> (parts[0] * 60 + parts[1]) * 1000L
            3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000L
            else -> 0L
        }
    }
}
