/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Klien pemutaran & katalog YouTube Music Kotlin murni adaptasi Aeri × BitChord: rotasi klien native dulu baru web dengan lazy playerCfg, cache stream singkat + preferredClientKey biar play ngebut, validasi skema HTTPS ketat, deteksi sesi kedaluwarsa lewat AccountMenuResult, sinkronisasi penuh multi-halaman untuk liked songs & playlist akun, plus mutasi dua arah (like/dislike, buat/ganti nama/hapus playlist, tambah/hapus lagu dengan setVideoId).
 */

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.InterruptedIOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.TimeZone

data class HomeFeedResult(
    val moods: List<MusicMoodChip>,
    val shelves: List<MusicShelf>,
    val continuation: String? = null,
)

data class ShelvesPageResult(
    val shelves: List<MusicShelf>,
    val continuation: String? = null,
)

data class SearchPageResult(
    val items: List<MusicBrowseItem>,
    val continuation: String? = null,
)

data class AccountLibrarySyncResult(
    val likedTracks: List<MusicTrack> = emptyList(),
    val playlists: List<MusicBrowseItem> = emptyList(),
    val albums: List<MusicBrowseItem> = emptyList(),
    val artists: List<MusicBrowseItem> = emptyList(),
    val history: List<MusicTrack> = emptyList(),
)

data class ResolvedStream(
    val url: String,
    val mimeType: String,
    val bitrate: Int,
    val durationMs: Long,
    val userAgent: String,
    val source: String = "VISIONOS",
    val headers: Map<String, String> = emptyMap(),
    val loudnessDb: Float? = null,
    val audioCodec: String? = null,
    val contentLengthBytes: Long = -1L,
    val itag: Int? = null,
    val sampleRateHz: Int = 0,
    val channels: Int = 0,
    val useQueryRange: Boolean = false,
    val diagnostics: String? = null,
)

class BotCheckException(message: String) : Exception(message)

sealed interface AccountMenuResult {
    data class Valid(val account: MusicAccountState) : AccountMenuResult
    data object SessionExpired : AccountMenuResult
    data class NetworkUnavailable(val code: Int? = null) : AccountMenuResult
}

/** Profil VISIONOS 0.1 (clientID 101) persis seperti inventory yt-dlp/InnerTubeX: satu-satunya client native yang masih mengembalikan URL audio langsung (non-SABR, unciphered) secara andal di benchmark Desember 2026 — dengan syarat visitorData dikirim (watch-config) dan endpoint player Music yang dipakai. UA/OS lama di kode kita (Mac OS X 10_15_7 + osName "visionOS" 2.0) tidak pernah cocok dengan profil aslinya sehingga selalu LOGIN_REQUIRED. */
internal const val VISIONOS_01_USER_AGENT =
    "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_6) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.5 Safari/605.1.15"
internal const val VISIONOS_01_OS_NAME = "VISION_OS"
internal const val VISIONOS_01_OS_VERSION = "1.3"

/** IOS_PRODUCER (clientID 92): tokenless, unciphered, hanya mengembalikan muxed itag 18 — fallback progresif terakhir yang andal untuk semua jenis konten normal. */
internal const val IOS_PRODUCER_USER_AGENT =
    "com.google.ios.youtubeproducer/0.10 (iPhone16,2; U; CPU iOS 18_6_2 like Mac OS X;)"

/**
 * Sumber yang TIDAK boleh dipromosikan jadi client pilihan berikutnya:
 * - IOS_PRODUCER kualitasnya rendah itag 18; mempromosikannya mengunci semua lagu berikutnya di kualitas itu.
 * - ANDROID_VR lolos probe 1 KiB tapi otorisasi range berikutnya ditolak CDN di tengah lagu (benchmark InnerTubeX) — promosi = kegagalan berulang.
 */
internal fun isPromotableStreamSource(source: String): Boolean =
    source != "IOS_PRODUCER" && source != "ANDROID_VR" && source != "ANDROID_VR_143"

class InnerTubeClient {
    private val baseUrl = "https://music.youtube.com/youtubei/v1"
    private val webUserAgent =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36"
    private val playerCipher = YtPlayerCipher(webUserAgent)
    @Volatile private var webViewBridge: YtWebViewBridge? = null

    fun attachWebViewBridge(bridge: YtWebViewBridge) {
        webViewBridge = bridge
        playerCipher.jsEvaluator = { script -> bridge.evaluateJs(script) }
    }

    @Volatile var visitorData: String? = null
    @Volatile var authSession: MusicAuthSession? = null
    // Versi fallback mengikuti PlayerClient BitChord terkini; versi live tetap diambil
    // dari config player asli (YtPlayerCipher/WebView harvest) tiap sesi jalan.
    @Volatile private var liveWebRemixVersion: String = "1.20260707.12.00"
    @Volatile private var liveWebVersion: String = "2.20260708.00.00"
    @Volatile private var preferredClientKey: String? = null
    // Jok processor khusus resolve: timeout harvest WebView dibungkus di sini supaya
    // coroutine yang dibatalkan pemanggil tidak meninggalkan lock WebView nyangkut.
    private val processorScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val streamCacheLock = Any()
    private val streamCache = object : LinkedHashMap<String, Pair<Long, ResolvedStream>>(24, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pair<Long, ResolvedStream>>?): Boolean =
            size > 24
    }
    @Volatile var adBlockEnabled: Boolean = true
    @Volatile var stripTrackingEnabled: Boolean = true
    @Volatile var preferAudioOnly: Boolean = true
    @Volatile var directSourceStream: Boolean = true
    @Volatile var regionOverride: String? = null
    @Volatile var languageOverride: String? = null

    private fun deviceLang(): String =
        languageOverride?.trim()?.takeIf { it.isNotBlank() } ?: Locale.getDefault().language.ifBlank { "en" }

    private fun deviceCountry(): String =
        regionOverride?.trim()?.uppercase(Locale.US)?.takeIf { it.length == 2 } ?: Locale.getDefault().country.ifBlank { "US" }

    private fun acceptLanguageHeader(): String {
        val lang = deviceLang()
        val country = deviceCountry()
        return if (lang.equals("en", ignoreCase = true)) {
            "en-$country,en;q=0.9"
        } else {
            "$lang-$country,$lang;q=0.9,en;q=0.7"
        }
    }

    private fun isAdOrPromoKey(key: String): Boolean {
        return key == "adSlotRenderer" ||
            key == "musicPromotedShelfRenderer" ||
            key == "promotedSparklesWebRenderer" ||
            key == "promotedSparklesTextSearchRenderer" ||
            key == "promotedVideoRenderer" ||
            key == "bannerPromoRenderer" ||
            key == "statementBannerRenderer" ||
            key == "paidContentOverlayRenderer" ||
            key == "compactPromotedItemRenderer" ||
            key == "searchPyvRenderer" ||
            key == "displayAdRenderer" ||
            key == "mealbarPromoRenderer" ||
            key == "inFeedAdLayoutRenderer"
    }

    private fun hasAdMarker(obj: JSONObject): Boolean {
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (isAdOrPromoKey(k)) return true
        }
        return false
    }

    private fun sanitizePlayerJson(json: JSONObject): JSONObject {
        if (adBlockEnabled) {
            json.remove("adPlacements")
            json.remove("playerAds")
            json.remove("adSlots")
            json.remove("adBreakHeartbeatParams")
            json.remove("auxiliaryUi")
            json.remove("messages")
        }
        if (stripTrackingEnabled) {
            json.remove("playbackTracking")
            json.remove("attestation")
            json.remove("trackingParams")
            json.optJSONObject("responseContext")?.let { rc ->
                rc.remove("serviceTrackingParams")
                rc.remove("webResponseContextExtensionData")
            }
        }
        return json
    }

    private fun sanitizeStreamUrl(rawUrl: String): String {
        if (!stripTrackingEnabled) return rawUrl
        // NEVER alter query parameters on signed *.googlevideo.com media URLs!
        // Stripping parameters such as `ei` invalidates `sparams` signatures and triggers HTTP 403.
        if (rawUrl.contains("googlevideo.com", ignoreCase = true)) return rawUrl
        val marketingKeys = setOf("gclid", "fbclid", "dclid", "utm_source", "utm_medium", "utm_campaign")
        val qIdx = rawUrl.indexOf('?')
        if (qIdx < 0) return rawUrl
        val base = rawUrl.substring(0, qIdx)
        val query = rawUrl.substring(qIdx + 1)
        val kept = query.split('&').filter { part ->
            val key = part.substringBefore('=').lowercase(Locale.US)
            key !in marketingKeys
        }
        return if (kept.isEmpty()) base else "$base?${kept.joinToString("&")}"
    }

    private fun appendPoTokenIfNeeded(url: String, poToken: String?): String {
        if (poToken.isNullOrBlank()) return url
        if (!url.contains("googlevideo.com", ignoreCase = true)) return url
        if (Regex("[?&]pot=").containsMatchIn(url)) return url
        val sep = if (url.contains('?')) "&" else "?"
        return "$url${sep}pot=${URLEncoder.encode(poToken, "UTF-8")}"
    }

    fun syncVisitorData(value: String?) {
        if (!value.isNullOrBlank() && value != "null") {
            visitorData = value
        }
    }

    /**
     * Cold-start browseVisitorData bootstrapper for music.youtube.com (WEB_REMIX) browse calls only.
     * NEVER leaked into unauthenticated native player clients (VISIONOS, ANDROID_VR, ANDROID_MUSIC, IOS, ANDROID).
     */
    suspend fun ensureVisitorData(): String? = withContext(Dispatchers.IO) {
        visitorData?.takeIf { it.isNotBlank() }?.let { return@withContext it }
        val swBody = runCatching { getString("https://music.youtube.com/sw.js_data") }.getOrNull()
        if (!swBody.isNullOrBlank()) {
            val extracted = Regex(""""VISITOR_DATA"\s*:\s*"([^"]+)"""").find(swBody)?.groupValues?.getOrNull(1)
                ?: Regex("""Cg[tT][A-Za-z0-9%_\-]{16,}""").find(swBody)?.value
            if (!extracted.isNullOrBlank()) {
                visitorData = extracted
                return@withContext extracted
            }
        }
        val htmlBody = runCatching { getString("https://music.youtube.com/") }.getOrNull()
        if (!htmlBody.isNullOrBlank()) {
            val extracted = Regex(""""VISITOR_DATA"\s*:\s*"([^"]+)"""").find(htmlBody)?.groupValues?.getOrNull(1)
            if (!extracted.isNullOrBlank()) {
                visitorData = extracted
                return@withContext extracted
            }
        }
        null
    }

    suspend fun fetchAccountInfo(): MusicAccountState? = when (val res = fetchAccountInfoResult()) {
        is AccountMenuResult.Valid -> res.account
        AccountMenuResult.SessionExpired -> null
        is AccountMenuResult.NetworkUnavailable -> MusicAccountState(isSignedIn = true)
    }

    suspend fun fetchAccountInfoResult(): AccountMenuResult = withContext(Dispatchers.IO) {
        val sess = authSession ?: return@withContext AccountMenuResult.SessionExpired
        val body = webRemixContextBody()
        val httpRes = runCatching {
            postJsonWithStatus("$baseUrl/account/account_menu", body, webUserAgent, sess.toAuthHeaders())
        }.getOrElse {
            return@withContext AccountMenuResult.NetworkUnavailable()
        }
        if (httpRes.code == 401 || httpRes.code == 403) {
            return@withContext AccountMenuResult.SessionExpired
        }
        val json = httpRes.json
            ?: return@withContext AccountMenuResult.NetworkUnavailable(httpRes.code)
        extractVisitorData(json)
        val dataSyncId = findDataSyncId(json)
        if (!dataSyncId.isNullOrBlank() && dataSyncId != sess.dataSyncId) {
            authSession = sess.copy(dataSyncId = dataSyncId, visitorData = visitorData ?: sess.visitorData)
        } else if (!visitorData.isNullOrBlank() && visitorData != sess.visitorData) {
            authSession = sess.copy(visitorData = visitorData)
        }
        // Header akun absen / nama kosong = tidak ada akun yang bisa dibaca server
        // (paritas BitChord parseAccount yang null pada kondisi ini): sesi sudah
        // tidak berlaku walau HTTP-nya 200, jadi laporkan kedaluwarsa, bukan
        // "signed-in" generik yang menutupi kegagalan mutasi berikutnya.
        val header = findFirstObjectByKey(json, "activeAccountHeaderRenderer")
            ?: return@withContext AccountMenuResult.SessionExpired
        val name = header.optJSONObject("accountName")?.runsText()
        if (name.isNullOrBlank()) {
            return@withContext AccountMenuResult.SessionExpired
        }
        val handle = header.optJSONObject("channelHandle")?.runsText()
            ?: header.optJSONObject("email")?.runsText()
        val avatar = header.optJSONObject("accountPhoto")?.bestThumbUrl()
        AccountMenuResult.Valid(
            MusicAccountState(
                isSignedIn = true,
                displayName = name?.takeIf { it.isNotBlank() },
                handle = handle?.takeIf { it.isNotBlank() },
                avatarUrl = avatar,
            ),
        )
    }

    private fun isOkApiResponse(res: HttpJsonResult): Boolean {
        if (res.code !in 200..299 || res.json == null) return false
        if (res.json.has("error")) return false
        val status = res.json.optString("status")
        return !status.equals("ERROR", ignoreCase = true) && !status.equals("FAILED", ignoreCase = true)
    }

    fun normalizePlaylistId(rawId: String): String = rawId.trim().removePrefix("VL")

    fun ensureBrowsePlaylistId(rawId: String): String {
        val clean = rawId.trim()
        return when {
            clean.isEmpty() -> clean
            clean.startsWith("VL") || clean.startsWith("FE") || clean.startsWith("MPRE") || clean.startsWith("UC") -> clean
            else -> "VL$clean"
        }
    }

    private fun isPseudoLibraryPlaylistId(rawId: String): Boolean {
        val norm = normalizePlaylistId(rawId)
        return norm == "LM" || norm == "SE" || norm == "SS" || norm == "WL" || norm.startsWith("FEmusic_")
    }

    suspend fun setLikeStatus(videoId: String, liked: Boolean): Boolean = withContext(Dispatchers.IO) {
        val sess = authSession ?: return@withContext false
        val endpoint = if (liked) "$baseUrl/like/like" else "$baseUrl/like/removelike"
        val body = webRemixContextBody().apply {
            put("target", JSONObject().apply { put("videoId", videoId) })
        }
        runCatching {
            val res = postJsonWithStatus(endpoint, body, webUserAgent, sess.toAuthHeaders())
            isOkApiResponse(res)
        }.getOrDefault(false)
    }

    suspend fun setDislikeStatus(videoId: String, disliked: Boolean): Boolean = withContext(Dispatchers.IO) {
        val sess = authSession ?: return@withContext false
        val endpoint = if (disliked) "$baseUrl/like/dislike" else "$baseUrl/like/removelike"
        val body = webRemixContextBody().apply {
            put("target", JSONObject().apply { put("videoId", videoId) })
        }
        runCatching {
            val res = postJsonWithStatus(endpoint, body, webUserAgent, sess.toAuthHeaders())
            isOkApiResponse(res)
        }.getOrDefault(false)
    }

    suspend fun createAccountPlaylist(
        title: String,
        description: String = "",
        privacyStatus: String = "PRIVATE",
        videoIds: List<String> = emptyList(),
    ): Result<String> = withContext(Dispatchers.IO) {
        val sess = authSession ?: return@withContext Result.failure(IllegalStateException("Not signed in"))
        val body = webRemixContextBody().apply {
            put("title", title.trim())
            put("description", description)
            put("privacyStatus", privacyStatus)
            if (videoIds.isNotEmpty()) {
                val arr = JSONArray()
                // Urutan & duplikat dipertahankan: impor playlist sah berisi video yang sama
                // lebih dari sekali; distinct di sini bakal membuang entri itu diam-diam.
                videoIds.forEach { vid -> arr.put(vid) }
                put("videoIds", arr)
            }
        }
        runCatching {
            val res = postJsonWithStatus("$baseUrl/playlist/create", body, webUserAgent, sess.toAuthHeaders())
            if (!isOkApiResponse(res)) {
                error("Failed to create playlist (HTTP ${res.code})")
            }
            val pid = res.json?.optString("playlistId")?.takeIf { it.isNotBlank() }
                ?: error("Missing playlistId in response")
            normalizePlaylistId(pid)
        }
    }

    suspend fun renameAccountPlaylist(playlistId: String, newTitle: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val sess = authSession ?: return@withContext Result.failure(IllegalStateException("Not signed in"))
            val body = webRemixContextBody().apply {
                put("playlistId", normalizePlaylistId(playlistId))
                put(
                    "actions",
                    JSONArray().put(
                        JSONObject().apply {
                            put("action", "ACTION_SET_PLAYLIST_NAME")
                            put("playlistName", newTitle.trim())
                        },
                    ),
                )
            }
            runCatching {
                val res = postJsonWithStatus("$baseUrl/browse/edit_playlist", body, webUserAgent, sess.toAuthHeaders())
                if (!isOkApiResponse(res)) error("Failed to rename playlist (HTTP ${res.code})")
            }
        }

    suspend fun deleteAccountPlaylist(playlistId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val sess = authSession ?: return@withContext Result.failure(IllegalStateException("Not signed in"))
        val body = webRemixContextBody().apply {
            put("playlistId", normalizePlaylistId(playlistId))
        }
        runCatching {
            val res = postJsonWithStatus("$baseUrl/playlist/delete", body, webUserAgent, sess.toAuthHeaders())
            if (!isOkApiResponse(res)) error("Failed to delete playlist (HTTP ${res.code})")
        }
    }

    suspend fun addTracksToAccountPlaylist(playlistId: String, videoIds: List<String>): Result<Unit> =
        withContext(Dispatchers.IO) {
            val sess = authSession ?: return@withContext Result.failure(IllegalStateException("Not signed in"))
            val cleanIds = videoIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (cleanIds.isEmpty()) return@withContext Result.success(Unit)
            val normPid = normalizePlaylistId(playlistId)
            runCatching {
                cleanIds.chunked(25).forEach { chunk ->
                    val actions = JSONArray()
                    chunk.forEach { vid ->
                        actions.put(
                            JSONObject().apply {
                                put("action", "ACTION_ADD_VIDEO")
                                put("addedVideoId", vid)
                                put("dedupeOption", "DEDUPE_OPTION_CHECK")
                            },
                        )
                    }
                    val body = webRemixContextBody().apply {
                        put("playlistId", normPid)
                        put("actions", actions)
                    }
                    val res = postJsonWithStatus("$baseUrl/browse/edit_playlist", body, webUserAgent, sess.toAuthHeaders())
                    if (!isOkApiResponse(res)) error("Failed to add tracks to playlist (HTTP ${res.code})")
                }
            }
        }

    suspend fun removeTrackFromAccountPlaylist(
        playlistId: String,
        videoId: String,
        setVideoId: String? = null,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val sess = authSession ?: return@withContext Result.failure(IllegalStateException("Not signed in"))
        val normPid = normalizePlaylistId(playlistId)
        val resolvedSetVideoId = setVideoId?.takeIf { it.isNotBlank() } ?: runCatching {
            fetchBrowseDetail(ensureBrowsePlaylistId(normPid), MusicItemKind.PLAYLIST)
                .tracks
                .firstOrNull { it.videoId == videoId }
                ?.setVideoId
        }.getOrNull()
        val actionObj = JSONObject().apply {
            put("action", "ACTION_REMOVE_VIDEO")
            put("removedVideoId", videoId)
            if (!resolvedSetVideoId.isNullOrBlank()) {
                put("setVideoId", resolvedSetVideoId)
            }
        }
        val body = webRemixContextBody().apply {
            put("playlistId", normPid)
            put("actions", JSONArray().put(actionObj))
        }
        runCatching {
            val res = postJsonWithStatus("$baseUrl/browse/edit_playlist", body, webUserAgent, sess.toAuthHeaders())
            if (!isOkApiResponse(res)) error("Failed to remove track from playlist (HTTP ${res.code})")
        }
    }

    /**
     * Geser satu entri playlist akun tepat sebelum [beforeSetVideoId] (null = paling akhir),
     * persis aksi ACTION_MOVE_VIDEO_BEFORE BitChord. Tanpa ini reorder di UI cuma mengubah
     * tampilan lokal dan urutan di server tidak pernah ikut berubah.
     */
    suspend fun moveTrackInAccountPlaylist(
        playlistId: String,
        setVideoId: String,
        beforeSetVideoId: String?,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val sess = authSession ?: return@withContext Result.failure(IllegalStateException("Not signed in"))
        if (setVideoId.isBlank()) return@withContext Result.failure(IllegalArgumentException("Missing setVideoId"))
        val actionObj = JSONObject().apply {
            put("action", "ACTION_MOVE_VIDEO_BEFORE")
            put("setVideoId", setVideoId)
            if (!beforeSetVideoId.isNullOrBlank()) put("movedSetVideoIdSuccessor", beforeSetVideoId)
        }
        val body = webRemixContextBody().apply {
            put("playlistId", normalizePlaylistId(playlistId))
            put("actions", JSONArray().put(actionObj))
        }
        runCatching {
            val res = postJsonWithStatus("$baseUrl/browse/edit_playlist", body, webUserAgent, sess.toAuthHeaders())
            if (!isOkApiResponse(res)) error("Failed to move track in playlist (HTTP ${res.code})")
        }
    }

    suspend fun fetchAccountLibrary(): AccountLibrarySyncResult = withContext(Dispatchers.IO) {
        authSession ?: return@withContext AccountLibrarySyncResult()
        val likedPrimary = runCatching { fetchBrowseTracks("FEmusic_liked_videos", maxPages = 8) }.getOrDefault(emptyList())
        val liked = if (likedPrimary.isNotEmpty()) {
            likedPrimary
        } else {
            runCatching { fetchBrowseTracks("VLLM", maxPages = 8) }.getOrDefault(emptyList())
        }
        val playlistsMain = runCatching { fetchBrowseCollectionItems("FEmusic_liked_playlists", maxPages = 6) }.getOrDefault(emptyList())
        val playlistsPrivate = runCatching { fetchBrowseCollectionItems("FEmusic_library_privately_owned_releases", maxPages = 3) }.getOrDefault(emptyList())
        val playlists = (playlistsMain + playlistsPrivate)
            .filter { it.kind == MusicItemKind.PLAYLIST && !isPseudoLibraryPlaylistId(it.id) }
            .distinctBy { normalizePlaylistId(it.id) }
            .map { it.copy(id = ensureBrowsePlaylistId(it.id)) }
        val albums = runCatching { fetchBrowseCollectionItems("FEmusic_liked_albums", maxPages = 4) }.getOrDefault(emptyList())
        val artists = runCatching { fetchBrowseCollectionItems("FEmusic_library_corpus_track_artists", maxPages = 4) }.getOrDefault(emptyList())
        val history = runCatching { fetchBrowseTracks("FEmusic_history", maxPages = 4) }.getOrDefault(emptyList())
        AccountLibrarySyncResult(
            likedTracks = liked,
            playlists = playlists,
            albums = albums,
            artists = artists,
            history = history,
        )
    }

    private fun fetchBrowseTracks(browseId: String, maxPages: Int = 6): List<MusicTrack> {
        val sess = authSession ?: return emptyList()
        val headers = sess.toAuthHeaders()
        val out = mutableListOf<MusicTrack>()
        val seenTokens = mutableSetOf<String>()
        var continuation: String? = null
        var page = 0
        while (page < maxPages) {
            val url = if (!continuation.isNullOrBlank()) {
                val enc = URLEncoder.encode(continuation, "UTF-8")
                "$baseUrl/browse?ctoken=$enc&continuation=$enc&type=next"
            } else {
                "$baseUrl/browse"
            }
            val body = webRemixContextBody().apply {
                if (continuation.isNullOrBlank()) {
                    put("browseId", browseId)
                } else {
                    put("continuation", continuation)
                }
            }
            val json = postJson(url, body, webUserAgent, headers) ?: break
            extractVisitorData(json)
            collectTracksFromResponsiveItems(json, out)
            val next = findContinuationToken(json)
            if (next.isNullOrBlank() || !seenTokens.add(next)) break
            continuation = next
            page++
        }
        // Liked songs bisa berisi video yang sama berkali-kali (sah di server);
        // collapse di sini bikin lagu kembar hilang dari liked setelah sync.
        return out
    }

    private fun fetchBrowseCollectionItems(browseId: String, maxPages: Int = 5): List<MusicBrowseItem> {
        val sess = authSession ?: return emptyList()
        val headers = sess.toAuthHeaders()
        val out = mutableListOf<MusicBrowseItem>()
        val seenTokens = mutableSetOf<String>()
        var continuation: String? = null
        var page = 0
        while (page < maxPages) {
            val url = if (!continuation.isNullOrBlank()) {
                val enc = URLEncoder.encode(continuation, "UTF-8")
                "$baseUrl/browse?ctoken=$enc&continuation=$enc&type=next"
            } else {
                "$baseUrl/browse"
            }
            val body = webRemixContextBody().apply {
                if (continuation.isNullOrBlank()) {
                    put("browseId", browseId)
                } else {
                    put("continuation", continuation)
                }
            }
            val json = postJson(url, body, webUserAgent, headers) ?: break
            extractVisitorData(json)
            collectCollectionItems(json, out)
            val next = findContinuationToken(json)
            if (next.isNullOrBlank() || !seenTokens.add(next)) break
            continuation = next
            page++
        }
        return out.filter { it.kind != MusicItemKind.SONG && it.kind != MusicItemKind.VIDEO }
            .distinctBy { "${it.kind}_${it.id}" }
    }

    suspend fun fetchHome(params: String? = null, continuation: String? = null): HomeFeedResult = withContext(Dispatchers.IO) {
        val url = if (!continuation.isNullOrBlank()) {
            "$baseUrl/browse?ctoken=${URLEncoder.encode(continuation, "UTF-8")}&continuation=${URLEncoder.encode(continuation, "UTF-8")}&type=next"
        } else {
            "$baseUrl/browse"
        }
        val body = webRemixContextBody().apply {
            if (continuation.isNullOrBlank()) {
                put("browseId", "FEmusic_home")
                if (!params.isNullOrBlank()) put("params", params)
            } else {
                put("continuation", continuation)
            }
        }
        val json = postJson(url, body, webUserAgent, authSession?.toAuthHeaders().orEmpty())
            ?: error("Unable to load YouTube Music home")
        extractVisitorData(json)
        val moods = if (continuation.isNullOrBlank()) parseMoodChips(json) else emptyList()
        val shelves = parseShelves(json)
        val nextToken = findContinuationToken(json)
        HomeFeedResult(moods = moods, shelves = shelves, continuation = nextToken)
    }

    suspend fun fetchExplore(continuation: String? = null): ShelvesPageResult = withContext(Dispatchers.IO) {
        val url = if (!continuation.isNullOrBlank()) {
            "$baseUrl/browse?ctoken=${URLEncoder.encode(continuation, "UTF-8")}&continuation=${URLEncoder.encode(continuation, "UTF-8")}&type=next"
        } else {
            "$baseUrl/browse"
        }
        val body = webRemixContextBody().apply {
            if (continuation.isNullOrBlank()) {
                put("browseId", "FEmusic_explore")
            } else {
                put("continuation", continuation)
            }
        }
        val json = postJson(url, body, webUserAgent, authSession?.toAuthHeaders().orEmpty())
            ?: error("Unable to load YouTube Music explore")
        extractVisitorData(json)
        ShelvesPageResult(shelves = parseShelves(json), continuation = findContinuationToken(json))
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

    suspend fun search(query: String, filter: MusicSearchFilter, continuation: String? = null): SearchPageResult =
        withContext(Dispatchers.IO) {
            val url = if (!continuation.isNullOrBlank()) {
                "$baseUrl/search?ctoken=${URLEncoder.encode(continuation, "UTF-8")}&continuation=${URLEncoder.encode(continuation, "UTF-8")}&type=next"
            } else {
                "$baseUrl/search"
            }
            val body = webRemixContextBody().apply {
                if (continuation.isNullOrBlank()) {
                    put("query", query.trim())
                    filter.params?.let { put("params", it) }
                } else {
                    put("continuation", continuation)
                }
            }
            val json = postJson(url, body, webUserAgent, authSession?.toAuthHeaders().orEmpty())
                ?: error("Search request failed")
            extractVisitorData(json)
            val results = mutableListOf<MusicBrowseItem>()
            collectSearchItems(json, results)
            val filtered = if (preferAudioOnly && filter == MusicSearchFilter.ALL) {
                results.sortedBy { if (it.kind == MusicItemKind.VIDEO) 1 else 0 }
            } else {
                results
            }
            SearchPageResult(
                items = filtered.distinctBy { "${it.kind}_${it.id}_${it.title}" },
                continuation = findContinuationToken(json),
            )
        }

    suspend fun fetchBrowseDetail(browseId: String, kind: MusicItemKind, continuation: String? = null): MusicBrowseDetail =
        withContext(Dispatchers.IO) {
            val normalizedBrowseId = if (kind == MusicItemKind.PLAYLIST) ensureBrowsePlaylistId(browseId) else browseId
            val url = if (!continuation.isNullOrBlank()) {
                "$baseUrl/browse?ctoken=${URLEncoder.encode(continuation, "UTF-8")}&continuation=${URLEncoder.encode(continuation, "UTF-8")}&type=next"
            } else {
                "$baseUrl/browse"
            }
            val body = webRemixContextBody().apply {
                if (continuation.isNullOrBlank()) {
                    put("browseId", normalizedBrowseId)
                } else {
                    put("continuation", continuation)
                }
            }
            val json = postJson(url, body, webUserAgent, authSession?.toAuthHeaders().orEmpty())
                ?: error("Unable to open item")
            extractVisitorData(json)
            val rawHeader = json.optJSONObject("header")
            val editableWrapper = rawHeader?.optJSONObject("musicEditablePlaylistDetailHeaderRenderer")
            val headerObj = editableWrapper?.optJSONObject("header")?.let { h ->
                h.optJSONObject("musicResponsiveHeaderRenderer")
                    ?: h.optJSONObject("musicDetailHeaderRenderer")
            } ?: rawHeader?.let { h ->
                h.optJSONObject("musicResponsiveHeaderRenderer")
                    ?: h.optJSONObject("musicDetailHeaderRenderer")
                    ?: h.optJSONObject("musicImmersiveHeaderRenderer")
                    ?: h.optJSONObject("musicVisualHeaderRenderer")
            }
            val isOwnedEditable = editableWrapper != null && !isPseudoLibraryPlaylistId(normalizedBrowseId)
            val title = headerObj?.optJSONObject("title")?.runsText().orEmpty().ifBlank { "Collection" }
            val subtitle = headerObj?.optJSONObject("subtitle")?.runsText().orEmpty()
            val description = headerObj?.optJSONObject("description")
                ?.optJSONObject("musicDescriptionShelfRenderer")
                ?.optJSONObject("description")
                ?.runsText()
                ?: headerObj?.optJSONObject("description")?.runsText()
                ?: findDescriptionShelfText(json)
            val thumb = headerObj?.optJSONObject("thumbnail")?.bestThumbUrl()
                ?: headerObj?.optJSONObject("foregroundThumbnail")?.bestThumbUrl()
            val tracks = mutableListOf<MusicTrack>()
            collectTracksFromResponsiveItems(json, tracks)
            // Playlist USER bisa berisi video yang sama berkali-kali (mis. mix ulang);
            // entri duplikat itu sah dan harus dipertahankan urutannya — jangan distinctBy videoId.
            val deduped = tracks.map { t ->
                if (t.thumbnailUrl.isNullOrBlank() && !thumb.isNullOrBlank()) t.copy(thumbnailUrl = thumb) else t
            }
            val parsedShelves = parseShelves(json).let { all ->
                if (kind == MusicItemKind.ARTIST) {
                    all.filter { it.items.isNotEmpty() }
                } else {
                    all.filter { shelf ->
                        shelf.isHorizontal && shelf.items.any { it.kind != MusicItemKind.SONG }
                    }
                }
            }
            MusicBrowseDetail(
                browseId = normalizedBrowseId,
                title = title,
                subtitle = subtitle,
                description = description,
                thumbnailUrl = thumb,
                kind = kind,
                tracks = deduped,
                shelves = parsedShelves,
                continuation = findContinuationToken(json),
                isOwnedAccountPlaylist = isOwnedEditable,
            )
        }

    suspend fun fetchRadioQueue(videoId: String, radioMode: RadioMode = RadioMode.NORMAL): List<MusicTrack> =
        withContext(Dispatchers.IO) {
            // Body radio persis BitChord Innertube.next(): videoId + playlistId RDAMVM +
            // isAudioOnly + tunerSettingValue per mode. enablePersistentPlaylistPanel/params
            // tambahan versi lama diabaikan server dan cuma nambah ukuran request.
            val body = webRemixContextBody().apply {
                put("videoId", videoId)
                put("playlistId", "RDAMVM$videoId")
                put("isAudioOnly", true)
                put("tunerSettingValue", radioMode.tunerSettingValue)
            }
            val json = postJson("$baseUrl/next", body, webUserAgent, authSession?.toAuthHeaders().orEmpty())
                ?: return@withContext emptyList()
            extractVisitorData(json)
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
        extractVisitorData(nextJson)
        val lyricsBrowseId = findLyricsBrowseId(nextJson) ?: return@withContext null
        val browseBody = webRemixContextBody().apply {
            put("browseId", lyricsBrowseId)
        }
        val browseJson = postJson("$baseUrl/browse", browseBody, webUserAgent, headers) ?: return@withContext null
        findDescriptionShelfText(browseJson)
    }

    /**
     * Lirik *bertimed* dari tab Lyrics YouTube Music buat video yang sedang diputar.
     * Client web hanya pernah dapat musicDescriptionShelfRenderer polos, sedangkan
     * client mobile Android Music dapat timedLyricsModel (BitChord `browseMobile`,
     * Aeri `timed_lyrics`) — makanya browse kedua dilakukan anonim sebagai
     * ANDROID_MUSIC tanpa cookie/visitor web. Versi pertama pakai punya Aeri
     * (9.50.51); bila server menolaknya (400 -> json null), coba versi BitChord
     * (7.21.50). Bila server menjawab tapi tanpa timedLyricsData, fungsi ini
     * langsung selesai null supaya pemanggil fallback ke shelf plain.
     */
    suspend fun fetchLyricsTimed(videoId: String): List<LyricLine>? = withContext(Dispatchers.IO) {
        if (!YT_TIMED_VIDEO_ID.matches(videoId)) return@withContext null
        val headers = authSession?.toAuthHeaders().orEmpty()
        val nextBody = webRemixContextBody().apply {
            put("videoId", videoId)
            put("isAudioOnly", true)
        }
        val nextJson = postJson("$baseUrl/next", nextBody, webUserAgent, headers) ?: return@withContext null
        extractVisitorData(nextJson)
        val (lyricsBrowseId, lyricsParams) = findLyricsEndpoint(nextJson) ?: return@withContext null
        for (version in listOf("9.50.51", "7.21.50")) {
            val mobileBody = JSONObject().apply {
                put(
                    "context",
                    JSONObject().apply {
                        put(
                            "client",
                            JSONObject().apply {
                                put("clientName", "ANDROID_MUSIC")
                                put("clientVersion", version)
                                put("hl", deviceLang())
                                put("gl", deviceCountry())
                            },
                        )
                    },
                )
                put("browseId", lyricsBrowseId)
                lyricsParams?.let { put("params", it) }
            }
            val mobileHeaders = mapOf(
                "X-YouTube-Client-Name" to "21",
                "X-YouTube-Client-Version" to version,
            )
            val mobileUserAgent =
                "com.google.android.apps.youtube.music/$version (Linux; U; Android 15; en_US; Pixel 9 Pro; Build/AP4A.250205.002) gzip"
            val mobileJson = postJsonWithStatus(
                url = "$baseUrl/browse?prettyPrint=false",
                body = mobileBody,
                userAgent = mobileUserAgent,
                extraHeaders = mobileHeaders,
                sendOrigin = true,
                includeVisitorHeader = false,
            ).json ?: continue
            return@withContext parseYtTimedLyrics(mobileJson)
        }
        null
    }

    suspend fun resolveAudioStream(
        videoId: String,
        quality: StreamingQuality = StreamingQuality.MEDIUM,
        excludeClients: Set<String> = emptySet(),
    ): ResolvedStream = withContext(Dispatchers.IO) {
        val cacheKey = "$videoId:${quality.name}"
        if (excludeClients.isEmpty()) {
            val cached = synchronized(streamCacheLock) {
                streamCache[cacheKey]?.takeIf { System.currentTimeMillis() - it.first < 15L * 60L * 1000L }?.second
            }
            if (cached != null) return@withContext cached
        } else {
            synchronized(streamCacheLock) { streamCache.remove(cacheKey) }
        }

        val sess = authSession
        var playerCfg: YtPlayerConfig? = null
        suspend fun ensureCfgLoaded(): YtPlayerConfig {
            playerCfg?.let { return it }
            val loaded = runCatching { playerCipher.ensurePlayerConfig() }.getOrDefault(YtPlayerConfig())
            if (visitorData.isNullOrBlank()) {
                syncVisitorData(loaded.browseVisitorData)
            }
            loaded.webRemixVersion?.takeIf { it.isNotBlank() }?.let { liveWebRemixVersion = it }
            playerCfg = loaded
            return loaded
        }
        fun currentApiKeyQuery(): String =
            playerCfg?.apiKey?.takeIf { it.isNotBlank() }?.let { "&key=${URLEncoder.encode(it, "UTF-8")}" }.orEmpty()
        val initialPoToken = webViewBridge?.getFreshPoToken()
        val tz = TimeZone.getDefault()
        val tzId = tz.id.ifBlank { "UTC" }
        val utcOffsetMin = tz.getOffset(System.currentTimeMillis()) / 60_000

        val visionOsUa =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15"
                val visionOsLegacyUa = VISIONOS_01_USER_AGENT
        val androidVrUa =
            "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
        val androidVrLegacyUa =
            "com.google.android.apps.youtube.vr.oculus/1.43.32 (Linux; U; Android 12; en_US; Quest 3; Build/SQ3A.220605.009.A1; Cronet/107.0.5284.2) gzip"
        val tvCobaltUa =
            "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/25.lts.30.1034943-gold (unlike Gecko), Unknown_TV_Unknown_0/Unknown (Unknown, Unknown)"
        val mwebUa =
            "Mozilla/5.0 (Linux; Android 15; Pixel 9 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Mobile Safari/537.36"

        fun webRemixSpec(auth: Boolean) = PlayerClientSpec(
            endpoint = "$baseUrl/player?prettyPrint=false${currentApiKeyQuery()}",
            clientName = "WEB_REMIX",
            clientVersion = liveWebRemixVersion,
            androidSdkVersion = null,
            userAgent = webUserAgent,
            clientIdHeader = "67",
            sendAuth = auth,
            sendOrigin = true,
            originOverride = "https://music.youtube.com",
            sendVisitorData = true,
            sendSts = true,
            isWebClient = true,
        )

        // WEB_CREATOR (clientID 62, login-required): client web Studio untuk akun signed-in;
        // jalur cipher+PoToken yang sama dengan WEB_REMIX tapi endpoint/origin Studio.
        fun webCreatorSpec(auth: Boolean) = PlayerClientSpec(
            endpoint = "https://studio.youtube.com/youtubei/v1/player?prettyPrint=false${currentApiKeyQuery()}",
            clientName = "WEB_CREATOR",
            clientVersion = "1.20260708.06.00",
            androidSdkVersion = null,
            userAgent = webUserAgent,
            clientIdHeader = "62",
            sendAuth = auth,
            sendOrigin = true,
            originOverride = "https://studio.youtube.com",
            sendVisitorData = true,
            sendSts = true,
            isWebClient = true,
        )

        fun mwebSpec(auth: Boolean) = PlayerClientSpec(
            endpoint = "https://m.youtube.com/youtubei/v1/player?prettyPrint=false${currentApiKeyQuery()}",
            clientName = "MWEB",
            clientVersion = "2.20260708.00.00",
            androidSdkVersion = null,
            userAgent = mwebUa,
            clientIdHeader = "2",
            sendAuth = auth,
            sendOrigin = true,
            originOverride = "https://m.youtube.com",
            sendVisitorData = auth,
            sendSts = true,
            isWebClient = true,
        )

        fun webSpec(auth: Boolean) = PlayerClientSpec(
            endpoint = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false${currentApiKeyQuery()}",
            clientName = "WEB",
            clientVersion = liveWebVersion,
            androidSdkVersion = null,
            userAgent = webUserAgent,
            clientIdHeader = "1",
            sendAuth = auth,
            sendOrigin = true,
            originOverride = "https://www.youtube.com",
            sendVisitorData = true,
            sendSts = true,
            isWebClient = true,
        )

        fun tvSpec() = PlayerClientSpec(
            endpoint = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false${currentApiKeyQuery()}",
            clientName = "TVHTML5",
            clientVersion = "7.20260707.07.00",
            androidSdkVersion = null,
            userAgent = tvCobaltUa,
            clientIdHeader = "7",
            sendAuth = sess != null,
            sendOrigin = true,
            originOverride = "https://www.youtube.com",
            refererOverride = "https://www.youtube.com/tv",
            sendVisitorData = sess != null,
            sendSts = true,
            clientScreen = "WATCH",
            sendApiFormatVersion = false,
            isWebClient = true,
        )

        fun tvEmbeddedSpec() = PlayerClientSpec(
            endpoint = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false${currentApiKeyQuery()}",
            clientName = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
            clientVersion = "2.0",
            androidSdkVersion = null,
            userAgent = tvCobaltUa,
            clientIdHeader = "85",
            isEmbedded = true,
            sendAuth = sess != null,
            sendOrigin = true,
            originOverride = "https://www.youtube.com",
            refererOverride = "https://www.youtube.com/tv",
            sendVisitorData = sess != null,
            sendSts = true,
            sendApiFormatVersion = false,
            isWebClient = true,
        )

        fun webEmbeddedSpec() = PlayerClientSpec(
            endpoint = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false${currentApiKeyQuery()}",
            clientName = "WEB_EMBEDDED_PLAYER",
            clientVersion = "1.20260707.12.00",
            androidSdkVersion = null,
            userAgent = webUserAgent,
            clientIdHeader = "56",
            isEmbedded = true,
            sendAuth = sess != null,
            sendOrigin = true,
            originOverride = "https://www.youtube.com",
            sendVisitorData = sess != null,
            sendSts = true,
            isWebClient = true,
        )

        val iosSpec = PlayerClientSpec(
            endpoint = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false",
            clientName = "IOS",
            clientVersion = "21.29.1",
            androidSdkVersion = null,
            userAgent = "com.google.ios.youtube/21.29.1 (iPhone16,2; U; CPU iOS 18_5 like Mac OS X;)",
            clientIdHeader = "5",
            deviceMake = "Apple",
            deviceModel = "iPhone16,2",
            osName = "iPhone",
            osVersion = "18.3.2.22D82",
            sendAuth = false,
            sendOrigin = false,
            sendVisitorData = false,
            sendSts = false,
            includeClientUaInBody = false,
        )

        val iosLegacySpec = iosSpec.copy(
            clientVersion = "21.26.4",
            userAgent = "com.google.ios.youtube/21.26.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
            excludeKey = "IOS_LEGACY",
        )

        val androidSpec = PlayerClientSpec(
            endpoint = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false",
            clientName = "ANDROID",
            clientVersion = "21.26.364",
            androidSdkVersion = 35,
            userAgent = "com.google.android.youtube/21.26.364 (Linux; U; Android 15; en_US; Pixel 9 Pro; Build/AP4A.250205.002; Cronet/132.0.6834.79) gzip",
            clientIdHeader = "3",
            osName = "Android",
            osVersion = "15",
            sendAuth = false,
            sendOrigin = false,
            sendVisitorData = false,
            sendSts = false,
            includeClientUaInBody = false,
        )

        val visionOsSpec = PlayerClientSpec(
            endpoint = "$baseUrl/player?prettyPrint=false",
            clientName = "VISIONOS",
            clientVersion = "1.02",
            androidSdkVersion = null,
            userAgent = visionOsUa,
            clientIdHeader = "101",
            deviceMake = "Apple",
            deviceModel = "RealityDevice17,1",
            osName = "visionOS",
            osVersion = "26.5.23O471",
            sendAuth = false,
            sendOrigin = false,
            requestOriginOverride = "https://music.youtube.com",
            sendVisitorData = true,
            sendSts = false,
            includeClientUaInBody = false,
        )

        val androidVrSpec = PlayerClientSpec(
            endpoint = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false",
            clientName = "ANDROID_VR",
            clientVersion = "1.65.10",
            androidSdkVersion = 32,
            userAgent = androidVrUa,
            clientIdHeader = "28",
            deviceMake = "Oculus",
            deviceModel = "Quest 3",
            osName = "Android",
            osVersion = "12L",
            sendAuth = false,
            sendOrigin = false,
            sendVisitorData = false,
            sendSts = false,
            includeClientUaInBody = false,
        )

        val androidVrLegacySpec = PlayerClientSpec(
            endpoint = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false",
            clientName = "ANDROID_VR",
            excludeKey = "ANDROID_VR_143",
            clientVersion = "1.43.32",
            androidSdkVersion = 32,
            userAgent = androidVrLegacyUa,
            clientIdHeader = "28",
            deviceMake = "Oculus",
            deviceModel = "Quest 3",
            osName = "Android",
            osVersion = "12L",
            sendAuth = false,
            sendOrigin = false,
            sendVisitorData = false,
            sendSts = false,
            includeClientUaInBody = false,
        )

        val androidMusicSpec = PlayerClientSpec(
            endpoint = "$baseUrl/player?prettyPrint=false",
            clientName = "ANDROID_MUSIC",
            clientVersion = "8.39.42",
            androidSdkVersion = 35,
            userAgent = "com.google.android.apps.youtube.music/8.39.42 (Linux; U; Android 15; en_US; Pixel 9 Pro; Build/AP4A.250205.002) gzip",
            clientIdHeader = "21",
            osName = "Android",
            osVersion = "15",
            sendAuth = false,
            sendOrigin = false,
            sendVisitorData = false,
            sendSts = false,
            includeClientUaInBody = false,
        )

        // VISIONOS 0.1 adalah client direct tercepat & terandal di benchmark katalog
        // (normal+explicit, signed-in maupun guest, seek dua arah) — asal visitorData
        // dikirim; tanpa itu server membalas LOGIN_REQUIRED. Responsnya juga tidak
        // selalu berstatus OK meski format lengkap, jadi validasi playability dilewati
        // khusus profil ini (format tetap wajib ada di tahap pick).
        val visionOsLegacySpec = PlayerClientSpec(
            endpoint = "$baseUrl/player?prettyPrint=false",
            clientName = "VISIONOS",
            excludeKey = "VISIONOS_LEGACY",
            clientVersion = "0.1",
            androidSdkVersion = null,
            userAgent = visionOsLegacyUa,
            clientIdHeader = "101",
            deviceMake = "Apple",
            deviceModel = "RealityDevice14,1",
            osName = VISIONOS_01_OS_NAME,
            osVersion = VISIONOS_01_OS_VERSION,
            platform = "MOBILE",
            sendAuth = false,
            sendOrigin = false,
            requestOriginOverride = "https://music.youtube.com",
            sendVisitorData = true,
            sendSts = false,
            includeClientUaInBody = false,
            skipPlayabilityValidation = true,
        )

        // IOS_PRODUCER: fallback progresif terakhir. Tokenless & unciphered, hanya itag 18
        // (360p muxed AAC) untuk konten normal/explicit/kids; file lengkap tanpa throttling.
        // Kualitas rendah, jadi ditaruh paling akhir & tidak pernah dipromosikan (lihat
        // isPromotableStreamSource) — tujuannya lagu selalu bisa diputar, bukan kualitas.
        val iosProducerSpec = PlayerClientSpec(
            endpoint = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false",
            clientName = "IOS_PRODUCER",
            clientVersion = "0.10",
            androidSdkVersion = null,
            userAgent = IOS_PRODUCER_USER_AGENT,
            clientIdHeader = "92",
            excludeKey = "IOS_PRODUCER",
            deviceMake = "Apple",
            deviceModel = "iPhone16,2",
            osName = "iPhone",
            osVersion = "18.6.2.22G100",
            sendAuth = false,
            sendOrigin = false,
            sendVisitorData = true,
            sendSts = false,
            includeClientUaInBody = false,
        )

        // Try fast native progressive clients first (no player.js/HTML fetch needed!) so playback starts
        // in ~1s instead of stalling ~30s on SABR/cipher web clients. Promote last working client to front.
        // Urutan mengikuti bukti benchmark katalog client (Des 2026): VISIONOS 0.1
        // visitor-backed adalah satu-satunya client native yang masih konsisten
        // memberi URL langsung non-SABR untuk lagu normal, jadi ia yang pertama;
        // client web signed-in berikutnya; IOS/ANDROID kini SABR-only di server
        // (balasan cepat tanpa probe); ANDROID_VR diturunkan ke paling akhir karena
        // lolos probe kecil tapi ditolak di range berikutnya; IOS_PRODUCER itag 18
        // sebagai jaring pengaman progresif terakhir sebelum VR.
        val baseClients = if (sess != null) {
            buildList {
                add(visionOsLegacySpec)
                if (!initialPoToken.isNullOrBlank()) {
                    add(webRemixSpec(auth = true))
                }
                add(webCreatorSpec(auth = true))
                if (initialPoToken.isNullOrBlank()) {
                    add(webRemixSpec(auth = true))
                }
                add(iosLegacySpec)
                add(iosSpec)
                add(visionOsSpec)
                add(androidSpec)
                add(mwebSpec(auth = true))
                add(webSpec(auth = true))
                add(tvSpec())
                add(tvEmbeddedSpec())
                add(webEmbeddedSpec())
                add(iosProducerSpec)
                add(androidVrLegacySpec)
                add(androidMusicSpec)
                add(androidVrSpec)
            }
        } else {
            listOf(
                visionOsLegacySpec,
                iosLegacySpec,
                iosSpec,
                visionOsSpec,
                androidSpec,
                tvEmbeddedSpec(),
                tvSpec(),
                mwebSpec(auth = false),
                webSpec(auth = false),
                webEmbeddedSpec(),
                webRemixSpec(auth = false),
                iosProducerSpec,
                androidVrLegacySpec,
                androidMusicSpec,
                androidVrSpec,
            )
        }
        val prefKey = preferredClientKey
        val clients = if (!prefKey.isNullOrBlank() && prefKey !in excludeClients) {
            val preferred = baseClients.filter { it.excludeKey == prefKey }
            if (preferred.isNotEmpty()) preferred + baseClients.filter { it.excludeKey != prefKey } else baseClients
        } else {
            baseClients
        }

        val authFlag = if (sess != null) "signed-in (cookie=${sess.cookie.length}B, vd=${if (!sess.visitorData.isNullOrBlank()) "yes" else "no"})" else "guest"
        val attemptLog = mutableListOf("Auth: $authFlag | pref=${prefKey ?: "none"} | pot=${if (!initialPoToken.isNullOrBlank()) "yes" else "no"}")
        var lastError = "No playable audio stream found"
        var sawBotCheck = false
        var timeoutFallback: ResolvedStream? = null

        fun recordSuccess(stream: ResolvedStream): ResolvedStream {
            if (isPromotableStreamSource(stream.source)) preferredClientKey = stream.source
            synchronized(streamCacheLock) {
                streamCache[cacheKey] = System.currentTimeMillis() to stream
            }
            return stream
        }

        suspend fun attemptClient(rawSpec: PlayerClientSpec, poToken: String?): ResolvedStream? {
            val cfg = if (rawSpec.isWebClient) ensureCfgLoaded() else playerCfg
            val spec = if (rawSpec.isWebClient) {
                val liveKey = currentApiKeyQuery()
                val updatedEndpoint = if (liveKey.isNotEmpty() && !rawSpec.endpoint.contains("&key=")) {
                    rawSpec.endpoint + liveKey
                } else {
                    rawSpec.endpoint
                }
                val updatedVer = if (rawSpec.clientName == "WEB_REMIX") liveWebRemixVersion else rawSpec.clientVersion
                rawSpec.copy(endpoint = updatedEndpoint, clientVersion = updatedVer)
            } else {
                rawSpec
            }
            val resolvedVisitorData = if (spec.sendVisitorData) {
                webViewBridge?.getCachedPoTokenVisitorData()
                    ?: sess?.visitorData?.takeIf { it.isNotBlank() }
                    ?: visitorData?.takeIf { it.isNotBlank() }
            } else {
                null
            }
            val payload = JSONObject().apply {
                put(
                    "context",
                    JSONObject().apply {
                        put(
                            "client",
                            JSONObject().apply {
                                put("clientName", spec.clientName)
                                put("clientVersion", spec.clientVersion)
                                if (spec.includeClientUaInBody) {
                                    put("userAgent", spec.userAgent)
                                }
                                put("hl", deviceLang())
                                put("gl", deviceCountry())
                                put("timeZone", tzId)
                                put("utcOffsetMinutes", utcOffsetMin)
                                spec.clientScreen?.let { put("clientScreen", it) }
                                spec.androidSdkVersion?.let { put("androidSdkVersion", it) }
                                spec.deviceMake?.let { put("deviceMake", it) }
                                spec.deviceModel?.let { put("deviceModel", it) }
                                spec.osName?.let { put("osName", it) }
                                spec.osVersion?.let { put("osVersion", it) }
                                spec.platform?.let { put("platform", it) }
                                resolvedVisitorData?.let { put("visitorData", it) }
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
                if (spec.sendSts && cfg?.signatureTimestamp != null) {
                    put(
                        "playbackContext",
                        JSONObject().apply {
                            put(
                                "contentPlaybackContext",
                                JSONObject().apply {
                                    put("html5Preference", "HTML5_PREF_WANTS")
                                    put("signatureTimestamp", cfg.signatureTimestamp)
                                },
                            )
                        },
                    )
                }
                if (spec.isWebClient && !poToken.isNullOrBlank()) {
                    put(
                        "serviceIntegrityDimensions",
                        JSONObject().apply { put("poToken", poToken) },
                    )
                }
            }

            val headers = buildMap {
                put("X-YouTube-Client-Name", spec.clientIdHeader)
                put("X-YouTube-Client-Version", spec.clientVersion)
                if (spec.sendAuth && sess != null) {
                    val origin = spec.originOverride ?: "https://music.youtube.com"
                    val authHeaders = sess.toAuthHeaders(origin)
                    authHeaders.forEach { (k, v) ->
                        if (spec.sendApiFormatVersion || !k.equals("X-Goog-Api-Format-Version", ignoreCase = true)) {
                            put(k, v)
                        }
                    }
                }
                resolvedVisitorData?.let { put("X-Goog-Visitor-Id", it) }
            }

            val authModeTag = if (spec.sendAuth && sess != null) "[auth]" else "[guest]"
            val potTag = if (spec.isWebClient && !poToken.isNullOrBlank()) "+pot" else ""
            val httpResult = runCatching {
                postJsonWithStatus(
                    url = spec.endpoint,
                    body = payload,
                    userAgent = spec.userAgent,
                    extraHeaders = headers,
                    sendOrigin = spec.sendOrigin || !spec.requestOriginOverride.isNullOrBlank(),
                    originOverride = spec.requestOriginOverride ?: spec.originOverride,
                    refererOverride = spec.refererOverride,
                    includeVisitorHeader = spec.sendVisitorData,
                )
            }.getOrElse { err ->
                val msg = "${spec.excludeKey}$authModeTag$potTag: net (${err.javaClass.simpleName}: ${err.message.orEmpty().take(60)})"
                attemptLog.add(msg)
                lastError = msg
                return null
            }

            val resp = httpResult.json
            if (resp == null) {
                val msg = "${spec.excludeKey}$authModeTag$potTag: HTTP ${httpResult.code}${httpResult.errorMessage?.let { " ($it)" }.orEmpty()}"
                attemptLog.add(msg)
                lastError = msg
                return null
            }

            if (spec.sendVisitorData) {
                extractVisitorData(resp)
            }
            sanitizePlayerJson(resp)
            val statusObj = resp.optJSONObject("playabilityStatus")
            val status = statusObj?.optString("status").orEmpty()
            if (status.isNotBlank() && status != "OK" && !spec.skipPlayabilityValidation) {
                val reason = statusObj?.optString("reason").orEmpty()
                if (reason.contains("bot", ignoreCase = true) ||
                    reason.contains("sign in", ignoreCase = true) ||
                    status == "LOGIN_REQUIRED" ||
                    status == "AGE_VERIFICATION_REQUIRED"
                ) {
                    sawBotCheck = true
                }
                val msg = if (reason.isNotBlank()) "${spec.excludeKey}$authModeTag$potTag: $status · $reason" else "${spec.excludeKey}$authModeTag$potTag: $status"
                attemptLog.add(msg)
                lastError = msg
                return null
            }

            // Never leak youtube.com auth cookies onto *.googlevideo.com CDN requests.
            val playbackHeaders = buildMap {
                put("Accept", "*/*")
                put("Accept-Encoding", "identity")
                if (spec.sendOrigin) {
                    val origin = spec.originOverride ?: "https://music.youtube.com"
                    put("Origin", origin)
                    put("Referer", spec.refererOverride ?: "$origin/")
                }
            }

            val picked = pickVerifiedStreamFromPlayerJson(
                playerJson = resp,
                sourceName = spec.excludeKey,
                userAgent = spec.userAgent,
                playbackHeaders = playbackHeaders,
                quality = quality,
                poTokenForUrl = if (spec.isWebClient) poToken else null,
            )
            if (picked.verified != null) {
                val modeTag = if (picked.verified.useQueryRange) "qrange" else "hrange"
                attemptLog.add("${spec.excludeKey}$authModeTag$potTag: OK (${picked.verified.audioCodec ?: "audio"} ${picked.verified.bitrate / 1000}kbps $modeTag)")
                return recordSuccess(picked.verified.copy(diagnostics = attemptLog.joinToString("\n")))
            }
            if (timeoutFallback == null && picked.timeoutFallback != null) {
                timeoutFallback = picked.timeoutFallback
            }
            val reasonMsg = "${spec.excludeKey}$authModeTag$potTag: ${picked.note}"
            attemptLog.add(reasonMsg)
            lastError = reasonMsg
            return null
        }

        for (spec in clients) {
            if (spec.excludeKey in excludeClients) continue
            attemptClient(spec, initialPoToken)?.let { return@withContext it }
        }

        // Native Android WebView BotGuard PoToken + direct non-SABR audio URL harvest fallback
        val bridge = webViewBridge
        if (bridge != null && "WEBVIEW_POT" !in excludeClients) {
            val harvest = try {
                kotlinx.coroutines.withTimeoutOrNull(20_000L) {
                    processorScope.async { bridge.harvestTokenAndStream(videoId) }.await()
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                // Parent yang benar-benar membatalkan: teruskan cancellation-nya, jangan pura-pura sukses.
                if (!currentCoroutineContext().isActive) throw ce
                attemptLog.add("WEBVIEW_POT: timeout (${ce.message ?: "timeout"})")
                null
            }
            if (harvest == null) {
                attemptLog.add("WEBVIEW_POT: harvest timeout 20s")
            } else {
            syncVisitorData(harvest.visitorData)
            harvest.webRemixVersion?.takeIf { it.isNotBlank() }?.let { liveWebRemixVersion = it }
            harvest.webVersion?.takeIf { it.isNotBlank() }?.let { liveWebVersion = it }
            playerCipher.updateLiveConfig(
                signatureTimestamp = harvest.signatureTimestamp,
                webRemixVersion = harvest.webRemixVersion,
                apiKey = harvest.apiKey,
                visitorData = harvest.visitorData,
            )
            val freshPoToken = harvest.poToken ?: bridge.getFreshPoToken()
            val webPlaybackHeaders = mapOf(
                "Accept" to "*/*",
                "Accept-Encoding" to "identity",
                "Origin" to "https://m.youtube.com",
                "Referer" to "https://m.youtube.com/",
            )

            // 1. Direct non-SABR audio URLs already signed by YouTube's own JS engine
            if (harvest.capturedAudioUrls.isNotEmpty()) {
                val mapped = harvest.capturedAudioUrls.map { cap ->
                    ResolvedStream(
                        url = appendPoTokenIfNeeded(cap.url, freshPoToken),
                        mimeType = cap.mimeType,
                        bitrate = cap.bitrate,
                        durationMs = 0L,
                        userAgent = harvest.userAgent.ifBlank { mwebUa },
                        source = "WEBVIEW_POT",
                        headers = webPlaybackHeaders,
                        audioCodec = Regex("""codecs="([^"]+)"""").find(cap.mimeType)?.groupValues?.getOrNull(1)
                            ?.substringBefore('.')?.uppercase(Locale.US)
                            ?: if (cap.mimeType.contains("mp4", true)) "MP4A" else "OPUS",
                        contentLengthBytes = cap.contentLength,
                        itag = cap.itag,
                    )
                }
                // Probe dua kandidat teratas secara paralel (BitChord StreamResolver memakai
                // pola yang sama): probe sekuensial 3.5 dtk x2 bikin start lagu terasa lambat.
                val probeResults = coroutineScope {
                    orderByQuality(mapped, quality).take(2).map { candidate ->
                        async(Dispatchers.IO) {
                            candidate to probeStreamReadable(candidate.url, candidate.userAgent, candidate.headers)
                        }
                    }.awaitAll()
                }
                for ((candidate, probe) in probeResults) {
                    if (probe.status == ProbeStatus.OK) {
                        val modeTag = if (probe.usedQueryRange) "qrange" else "hrange"
                        attemptLog.add("WEBVIEW_POT: OK (${candidate.audioCodec ?: "audio"} ${candidate.bitrate / 1000}kbps $modeTag)")
                        return@withContext recordSuccess(
                            candidate.copy(
                                useQueryRange = probe.usedQueryRange,
                                headers = probe.effectiveHeaders ?: candidate.headers,
                                diagnostics = attemptLog.joinToString("\n"),
                            ),
                        )
                    }
                    if (timeoutFallback == null && probe.status == ProbeStatus.NETWORK_TIMEOUT) {
                        timeoutFallback = candidate
                    }
                }
            }

            // 2. Harvested playerJson from the live WebView
            harvest.playerJson?.let { pj ->
                val picked = pickVerifiedStreamFromPlayerJson(
                    playerJson = sanitizePlayerJson(pj),
                    sourceName = "WEBVIEW_POT",
                    userAgent = harvest.userAgent.ifBlank { mwebUa },
                    playbackHeaders = webPlaybackHeaders,
                    quality = quality,
                    poTokenForUrl = freshPoToken,
                )
                if (picked.verified != null) {
                    val modeTag = if (picked.verified.useQueryRange) "qrange" else "hrange"
                    attemptLog.add("WEBVIEW_POT[json]: OK (${picked.verified.audioCodec ?: "audio"} ${picked.verified.bitrate / 1000}kbps $modeTag)")
                    return@withContext recordSuccess(picked.verified.copy(diagnostics = attemptLog.joinToString("\n")))
                }
                if (timeoutFallback == null && picked.timeoutFallback != null) {
                    timeoutFallback = picked.timeoutFallback
                }
            }

            attemptLog.add("WEBVIEW_POT: ${harvest.note}${if (!freshPoToken.isNullOrBlank()) " (pot=yes)" else " (pot=no)"}")

            // 3. If a brand-new BotGuard PoToken was captured, immediately retry authenticated web clients!
            if (!freshPoToken.isNullOrBlank() && freshPoToken != initialPoToken) {
                val retrySpecs = listOf(
                    webRemixSpec(auth = sess != null),
                    mwebSpec(auth = sess != null),
                    webSpec(auth = sess != null),
                )
                for (spec in retrySpecs) {
                    if (spec.excludeKey in excludeClients) continue
                    attemptClient(spec, freshPoToken)?.let { return@withContext it }
                }
            }
            } // if (harvest != null)
        }

        if (!directSourceStream && "watch_page" !in excludeClients) {
            val watchPicked = resolveViaWatchPage(videoId, quality)
            if (watchPicked.verified != null) {
                attemptLog.add("watch_page: OK (${watchPicked.verified.audioCodec ?: "audio"} ${watchPicked.verified.bitrate / 1000}kbps)")
                return@withContext watchPicked.verified.copy(diagnostics = attemptLog.joinToString("\n"))
            }
            if (timeoutFallback == null && watchPicked.timeoutFallback != null) {
                timeoutFallback = watchPicked.timeoutFallback
            }
            attemptLog.add("watch_page: ${watchPicked.note}")
        }

        timeoutFallback?.let { fb ->
            attemptLog.add("${fb.source}: using stream after probe timeout")
            return@withContext fb.copy(diagnostics = attemptLog.joinToString("\n"))
        }

        val fullDiag = attemptLog.joinToString("\n").ifBlank { lastError }
        val userSummary = when {
            sess != null && attemptLog.any { it.contains("sabr-only", ignoreCase = true) } ->
                "YouTube hanya mengirim stream SABR yang belum didukung pemutar progresif Media3."
            sess != null && attemptLog.any { it.contains("cipher unresolved", ignoreCase = true) } ->
                "Format audio dari YouTube tidak tersedia sebagai URL progresif langsung."
            sawBotCheck ->
                "YouTube meminta verifikasi jaringan atau akun (sering terjadi pada IP emulator/cloud)."
            else -> lastError
        }
        val summary = "$userSummary\n\n$fullDiag"
        if (sawBotCheck) throw BotCheckException(summary)
        error(summary)
    }

    private enum class ProbeStatus {
        OK,
        HTTP_REJECTED,
        INVALID_CONTENT_TYPE,
        NETWORK_TIMEOUT,
        NETWORK_ERROR,
    }

    private data class ProbeResult(
        val status: ProbeStatus,
        val httpCode: Int = 0,
        val detail: String = "",
        val usedQueryRange: Boolean = false,
        val effectiveHeaders: Map<String, String>? = null,
    )

    private data class PickResult(
        val verified: ResolvedStream? = null,
        val timeoutFallback: ResolvedStream? = null,
        val note: String = "no audio format",
    )

    private suspend fun pickVerifiedStreamFromPlayerJson(
        playerJson: JSONObject,
        sourceName: String,
        userAgent: String,
        playbackHeaders: Map<String, String>,
        quality: StreamingQuality,
        poTokenForUrl: String? = null,
    ): PickResult {
        val streamingData = playerJson.optJSONObject("streamingData")
            ?: return PickResult(note = "no streamingData")
        val adaptive = streamingData.optJSONArray("adaptiveFormats")
        val combined = streamingData.optJSONArray("formats")
        val audioOnly = mutableListOf<ResolvedStream>()
        val muxedFallback = mutableListOf<ResolvedStream>()
        val hasHlsOnly = streamingData.optString("hlsManifestUrl").startsWith("https://", ignoreCase = true) &&
            (adaptive == null || adaptive.length() == 0)
        var cipherCount = 0
        var sabrCount = 0
        val hasServerAbr = streamingData.has("serverAbrStreamingUrl")

        // Loudness Db: jalur utama audioConfig.loudnessDb, fallback ke LKFS dari
        // trackAbsoluteLoudnessLkfs/perceptualLoudnessDb dikurangi loudnessTargetLkfs
        // (persis cara Aeri loudness() bekerja) supaya normalisasi tetap jalan
        // walau playerConfig tidak membawa loudnessDb.
        val loudnessDb = computeLoudnessDb(playerJson)

        fun extractCodec(mime: String): String? =
            Regex("""codecs="([^"]+)"""").find(mime)?.groupValues?.getOrNull(1)
                ?.substringBefore(".")
                ?.uppercase(Locale.US)

        suspend fun collect(arr: JSONArray?, audioOnlyOnly: Boolean, target: MutableList<ResolvedStream>) {
            if (arr == null) return
            for (i in 0 until arr.length()) {
                val f = arr.optJSONObject(i) ?: continue
                val mime = f.optString("mimeType")
                val isAudio = mime.startsWith("audio/", ignoreCase = true)
                if (audioOnlyOnly && !isAudio) continue
                val directUrl = f.optString("url").takeIf { it.startsWith("https://", ignoreCase = true) }
                val cipher = f.optString("signatureCipher").takeIf { it.isNotBlank() }
                    ?: f.optString("cipher").takeIf { it.isNotBlank() }
                if (directUrl == null && cipher != null) cipherCount++
                val resolvedStreamUrl = runCatching { playerCipher.resolveFormatUrl(directUrl, cipher) }.getOrNull()
                    ?: continue
                val streamUrl = appendPoTokenIfNeeded(sanitizeStreamUrl(resolvedStreamUrl), poTokenForUrl)
                // Skip SABR/UMP server-abr URLs which ExoPlayer ProgressiveMediaSource cannot decode
                if (streamUrl.contains("sabr=1", ignoreCase = true) || streamUrl.contains("ump=1", ignoreCase = true)) {
                    sabrCount++
                    continue
                }
                val bitrate = f.optInt("averageBitrate", 0).takeIf { it > 0 } ?: f.optInt("bitrate", 0)
                val durationMs = f.optString("approxDurationMs").toLongOrNull() ?: 0L
                val contentLen = f.optString("contentLength").toLongOrNull()
                    ?: extractQueryParam(streamUrl, "clen")?.toLongOrNull()
                    ?: -1L
                val itag = f.optInt("itag", -1).takeIf { it > 0 }
                val sampleRate = f.optString("audioSampleRate").toIntOrNull() ?: f.optInt("audioSampleRate", 0)
                val channels = f.optInt("audioChannels", 0)
                target.add(
                    ResolvedStream(
                        url = streamUrl,
                        mimeType = mime,
                        bitrate = bitrate,
                        durationMs = durationMs,
                        userAgent = userAgent,
                        source = sourceName,
                        headers = playbackHeaders,
                        loudnessDb = loudnessDb,
                        audioCodec = extractCodec(mime),
                        contentLengthBytes = contentLen,
                        itag = itag,
                        sampleRateHz = sampleRate,
                        channels = channels,
                    ),
                )
            }
        }

        collect(adaptive, audioOnlyOnly = true, target = audioOnly)
        var lastNote = when {
            hasHlsOnly -> "hls-only"
            audioOnly.isEmpty() && sabrCount > 0 -> "sabr-only ($sabrCount)"
            audioOnly.isEmpty() && hasServerAbr && cipherCount == 0 -> "sabr-only (adaptive)"
            cipherCount > 0 && audioOnly.isEmpty() -> "cipher unresolved ($cipherCount)"
            else -> "no audio format"
        }
        var timeoutCandidate: ResolvedStream? = null

        val orderedAudio = orderByQuality(audioOnly, quality)
        for (candidate in orderedAudio.take(2)) {
            val probe = probeStreamReadable(candidate.url, candidate.userAgent, candidate.headers)
            when (probe.status) {
                ProbeStatus.OK -> return PickResult(
                    verified = candidate.copy(
                        useQueryRange = probe.usedQueryRange,
                        headers = probe.effectiveHeaders ?: candidate.headers,
                    ),
                    note = "OK",
                )
                ProbeStatus.NETWORK_TIMEOUT -> {
                    if (timeoutCandidate == null) timeoutCandidate = candidate
                    lastNote = "probe timeout (${probe.detail})"
                }
                ProbeStatus.HTTP_REJECTED -> {
                    lastNote = "stream HTTP ${probe.httpCode}"
                    if (probe.httpCode == 403 && orderedAudio.size > 1) break
                }
                ProbeStatus.INVALID_CONTENT_TYPE -> lastNote = "invalid content-type (${probe.detail})"
                ProbeStatus.NETWORK_ERROR -> lastNote = "network error (${probe.detail})"
            }
        }

        collect(combined, audioOnlyOnly = false, target = muxedFallback)
        // Prioritize muxed itag=18 (360p MP4 AAC), the most widely unthrottled progressive fallback.
        val orderedCombined = muxedFallback.sortedWith(
            compareByDescending<ResolvedStream> { it.itag == 18 }
                .thenByDescending { it.bitrate },
        )
        for (candidate in orderedCombined.take(1)) {
            val probe = probeStreamReadable(candidate.url, candidate.userAgent, candidate.headers)
            when (probe.status) {
                ProbeStatus.OK -> return PickResult(
                    verified = candidate.copy(
                        useQueryRange = probe.usedQueryRange,
                        headers = probe.effectiveHeaders ?: candidate.headers,
                    ),
                    note = "OK",
                )
                ProbeStatus.NETWORK_TIMEOUT -> {
                    if (timeoutCandidate == null) timeoutCandidate = candidate
                    lastNote = "muxed probe timeout (${probe.detail})"
                }
                ProbeStatus.HTTP_REJECTED -> lastNote = "muxed HTTP ${probe.httpCode}"
                ProbeStatus.INVALID_CONTENT_TYPE -> lastNote = "muxed invalid type (${probe.detail})"
                ProbeStatus.NETWORK_ERROR -> lastNote = "muxed network error (${probe.detail})"
            }
        }
        return PickResult(timeoutFallback = timeoutCandidate, note = lastNote)
    }

    private suspend fun resolveViaWatchPage(
        videoId: String,
        quality: StreamingQuality,
    ): PickResult {
        val sess = authSession
        val encodedId = URLEncoder.encode(videoId, "UTF-8")
        val pages = listOf(
            "https://www.youtube.com/watch?v=$encodedId" to "https://www.youtube.com",
            "https://music.youtube.com/watch?v=$encodedId" to "https://music.youtube.com",
        )
        var lastNote = "page unreachable"
        var fallback: ResolvedStream? = null
        for ((pageUrl, origin) in pages) {
            val reqHeaders = buildMap {
                put("User-Agent", webUserAgent)
                put("Accept", "text/html,application/xhtml+xml,*/*;q=0.8")
                put("Accept-Encoding", "identity")
                put("Accept-Language", acceptLanguageHeader())
                if (sess != null) {
                    put("Cookie", sess.cookie)
                }
            }
            val html = runCatching { getString(pageUrl, reqHeaders, readTimeoutMs = 10_000) }.getOrNull() ?: continue
            val jsonStr = extractJsonObjectAfterMarker(html, "ytInitialPlayerResponse = ")
                ?: extractJsonObjectAfterMarker(html, "var ytInitialPlayerResponse = ")
                ?: continue
            val playerJson = runCatching { JSONObject(jsonStr) }.getOrNull()?.let(::sanitizePlayerJson) ?: continue
            val statusObj = playerJson.optJSONObject("playabilityStatus")
            val status = statusObj?.optString("status").orEmpty()
            if (status.isNotBlank() && status != "OK") {
                lastNote = "$status ${statusObj?.optString("reason").orEmpty()}".trim()
                continue
            }
            val playbackHeaders = buildMap {
                put("Accept", "*/*")
                put("Accept-Encoding", "identity")
                put("Origin", origin)
                put("Referer", "$origin/")
            }
            val picked = pickVerifiedStreamFromPlayerJson(
                playerJson = playerJson,
                sourceName = "watch_page",
                userAgent = webUserAgent,
                playbackHeaders = playbackHeaders,
                quality = quality,
            )
            if (picked.verified != null) return picked
            if (fallback == null && picked.timeoutFallback != null) fallback = picked.timeoutFallback
            lastNote = picked.note
        }
        return PickResult(timeoutFallback = fallback, note = lastNote)
    }

    private fun extractJsonObjectAfterMarker(source: String, marker: String): String? {
        val idx = source.indexOf(marker)
        if (idx < 0) return null
        val start = source.indexOf('{', idx + marker.length)
        if (start < 0) return null
        var depth = 0
        var inString = false
        var escaped = false
        for (i in start until source.length) {
            val c = source[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == '"') {
                    inString = false
                }
            } else {
                when (c) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) return source.substring(start, i + 1)
                    }
                }
            }
        }
        return null
    }

    private fun probeStreamReadable(
        url: String,
        userAgent: String,
        headers: Map<String, String>,
    ): ProbeResult {
        val first = probeSingleAttempt(url, userAgent, headers, useQueryRange = false)
        if (first.status == ProbeStatus.OK || first.status == ProbeStatus.INVALID_CONTENT_TYPE) {
            return first.copy(effectiveHeaders = headers)
        }
        // On HTTP 403/416 (header Range rejected by CDN), retry with &range=0-1023 query parameter
        if (first.status == ProbeStatus.HTTP_REJECTED && first.httpCode in listOf(403, 416) && !url.contains("range=")) {
            val second = probeSingleAttempt(url, userAgent, headers, useQueryRange = true)
            if (second.status == ProbeStatus.OK) return second.copy(effectiveHeaders = headers)
        }
        // Some CDN edges reject mismatched Origin/Referer headers with 403; retry once stripped.
        val hasOriginOrRef = headers.keys.any { it.equals("Origin", true) || it.equals("Referer", true) }
        if (first.status == ProbeStatus.HTTP_REJECTED && first.httpCode == 403 && hasOriginOrRef) {
            val stripped = headers.filterKeys { !it.equals("Origin", true) && !it.equals("Referer", true) }
            val third = probeSingleAttempt(url, userAgent, stripped, useQueryRange = false)
            if (third.status == ProbeStatus.OK) return third.copy(effectiveHeaders = stripped)
            if (third.status == ProbeStatus.HTTP_REJECTED && third.httpCode in listOf(403, 416) && !url.contains("range=")) {
                val fourth = probeSingleAttempt(url, userAgent, stripped, useQueryRange = true)
                if (fourth.status == ProbeStatus.OK) return fourth.copy(effectiveHeaders = stripped)
            }
        }
        return first
    }

    private fun probeSingleAttempt(
        url: String,
        userAgent: String,
        headers: Map<String, String>,
        useQueryRange: Boolean,
    ): ProbeResult {
        var conn: HttpURLConnection? = null
        return try {
            val finalUrl = if (useQueryRange) {
                val sep = if (url.contains('?')) "&" else "?"
                "$url${sep}range=0-1023"
            } else {
                url
            }
            if (!finalUrl.startsWith("https://", ignoreCase = true)) {
                return ProbeResult(ProbeStatus.NETWORK_ERROR, detail = "non-HTTPS blocked")
            }
            conn = (URL(finalUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3_500
                readTimeout = 3_500
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Accept", "*/*")
                setRequestProperty("Accept-Encoding", "identity")
                headers.forEach { (k, v) ->
                    if (!k.equals("Range", ignoreCase = true)) {
                        setRequestProperty(k, v)
                    }
                }
                if (!useQueryRange) {
                    setRequestProperty("Range", "bytes=0-1023")
                }
            }
            val code = conn.responseCode
            if (code !in listOf(200, 206)) {
                return ProbeResult(ProbeStatus.HTTP_REJECTED, httpCode = code)
            }
            val ct = conn.contentType.orEmpty().lowercase(Locale.US)
            if (ct.contains("text/html") || ct.contains("application/json")) {
                return ProbeResult(ProbeStatus.INVALID_CONTENT_TYPE, httpCode = code, detail = ct)
            }
            val buf = ByteArray(16)
            val read = conn.inputStream.use { it.read(buf) }
            if (read > 0) ProbeResult(ProbeStatus.OK, httpCode = code, usedQueryRange = useQueryRange)
            else ProbeResult(ProbeStatus.HTTP_REJECTED, httpCode = code, detail = "empty body")
        } catch (t: SocketTimeoutException) {
            ProbeResult(ProbeStatus.NETWORK_TIMEOUT, detail = t.javaClass.simpleName)
        } catch (t: InterruptedIOException) {
            ProbeResult(ProbeStatus.NETWORK_TIMEOUT, detail = t.javaClass.simpleName)
        } catch (t: Throwable) {
            ProbeResult(ProbeStatus.NETWORK_ERROR, detail = t.javaClass.simpleName)
        } finally {
            conn?.disconnect()
        }
    }

    private fun extractQueryParam(url: String, key: String): String? {
        val match = Regex("[?&]${Regex.escape(key)}=([^&]+)").find(url) ?: return null
        return match.groupValues.getOrNull(1)
    }

    /**
     * Loudness relatif dalam dB dari player response: audioConfig.loudnessDb menang; kalau kosong
     * pakai nilai absolut LKFS (trackAbsoluteLoudnessLkfs atau perceptualLoudnessDb) dikurangi
     * loudnessTargetLkfs (default -14). Sama dengan Aeri `innertube::loudness()`.
     */
    internal fun computeLoudnessDb(playerJson: JSONObject): Float? {
        val audioConfig = playerJson.optJSONObject("playerConfig")?.optJSONObject("audioConfig")
        audioConfig?.optDouble("loudnessDb", Double.NaN)
            ?.takeIf { !it.isNaN() && it.isFinite() }
            ?.let { return it.toFloat() }
        val absolute = audioConfig?.optDouble("trackAbsoluteLoudnessLkfs", Double.NaN)
            ?.takeIf { !it.isNaN() && it.isFinite() }
            ?: audioConfig?.optDouble("perceptualLoudnessDb", Double.NaN)
                ?.takeIf { !it.isNaN() && it.isFinite() }
            ?: return null
        val target = audioConfig?.optDouble("loudnessTargetLkfs", -14.0)
            ?.takeIf { !it.isNaN() && it.isFinite() } ?: -14.0
        return (absolute - target).toFloat()
    }

    private fun orderByQuality(candidates: List<ResolvedStream>, quality: StreamingQuality): List<ResolvedStream> {
        if (candidates.isEmpty()) return emptyList()
        return when (quality) {
            // Low: target ~48-70 kbps data-saving audio (Opus itag 249/250 or HE-AAC itag 139)
            StreamingQuality.LOW -> candidates.sortedWith(
                compareBy<ResolvedStream> {
                    val b = it.bitrate.takeIf { v -> v > 0 } ?: 128_000
                    when {
                        b in 40_000..85_000 -> 0
                        b < 40_000 -> 1
                        else -> 2
                    }
                }.thenBy { it.bitrate.takeIf { v -> v > 0 } ?: Int.MAX_VALUE },
            )
            // Medium: balanced ~128-160 kbps (Opus itag 251 / AAC itag 140)
            StreamingQuality.MEDIUM -> candidates.sortedWith(
                compareBy<ResolvedStream> {
                    val b = it.bitrate.takeIf { v -> v > 0 } ?: 0
                    kotlin.math.abs(b - 132_000)
                }.thenByDescending { it.mimeType.contains("mp4", true) },
            )
            // High: highest bitrate available, favoring Premium 256 kbps Opus (774) / AAC (141)
            StreamingQuality.HIGH -> candidates.sortedWith(
                compareByDescending<ResolvedStream> {
                    it.bitrate + when {
                        it.itag == 774 || it.itag == 141 -> 24_000
                        it.mimeType.contains("webm", true) || it.mimeType.contains("opus", true) -> 16_000
                        else -> 8_000
                    }
                }.thenByDescending { it.mimeType.contains("mp4", true) },
            )
        }
    }

    private data class PlayerClientSpec(
        val endpoint: String,
        val clientName: String,
        val clientVersion: String,
        val androidSdkVersion: Int?,
        val userAgent: String,
        val clientIdHeader: String,
        val excludeKey: String = clientName,
        val deviceMake: String? = null,
        val deviceModel: String? = null,
        val osName: String? = null,
        val osVersion: String? = null,
        val isEmbedded: Boolean = false,
        val sendAuth: Boolean = false,
        val sendOrigin: Boolean = true,
        val originOverride: String? = null,
        val refererOverride: String? = null,
        val sendVisitorData: Boolean = false,
        val sendSts: Boolean = false,
        val includeClientUaInBody: Boolean = true,
        val clientScreen: String? = null,
        val sendApiFormatVersion: Boolean = true,
        val isWebClient: Boolean = false,
        val platform: String? = null,
        val skipPlayabilityValidation: Boolean = false,
        /** Origin/Referer khusus request player (endpoint Music); header media tidak terpengaruh. */
        val requestOriginOverride: String? = null,
    )

    private data class HttpJsonResult(
        val code: Int,
        val json: JSONObject?,
        val errorMessage: String? = null,
    )

    private fun webRemixContextBody(): JSONObject = JSONObject().apply {
        put(
            "context",
            JSONObject().apply {
                put(
                    "client",
                    JSONObject().apply {
                        put("clientName", "WEB_REMIX")
                        put("clientVersion", liveWebRemixVersion)
                        put("hl", deviceLang())
                        put("gl", deviceCountry())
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

    private fun findDataSyncId(node: Any?, depth: Int = 0): String? {
        if (depth > 64) return null
        when (node) {
            is JSONObject -> {
                val direct = node.optString("delegatedSessionId")
                    .takeIf { it.isNotBlank() && it != "null" }
                    ?: node.optString("datasyncIdToken").takeIf { it.isNotBlank() && it != "null" }
                if (direct != null) return direct
                val keys = node.keys()
                while (keys.hasNext()) {
                    findDataSyncId(node.opt(keys.next()), depth + 1)?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findDataSyncId(node.opt(i), depth + 1)?.let { return it }
                }
            }
        }
        return null
    }

    private fun findContinuationToken(node: Any?, depth: Int = 0): String? {
        if (depth > 64) return null
        when (node) {
            is JSONObject -> {
                node.optJSONObject("nextContinuationData")?.optString("continuation")
                    ?.takeIf { it.isNotBlank() }?.let { return it }
                node.optJSONObject("continuationItemRenderer")
                    ?.optJSONObject("continuationEndpoint")
                    ?.optJSONObject("continuationCommand")
                    ?.optString("token")
                    ?.takeIf { it.isNotBlank() }
                    ?.let { return it }
                node.optJSONArray("continuations")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)
                            ?.optJSONObject("nextContinuationData")
                            ?.optString("continuation")
                            ?.takeIf { it.isNotBlank() }
                            ?.let { return it }
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    findContinuationToken(node.opt(keys.next()), depth + 1)?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findContinuationToken(node.opt(i), depth + 1)?.let { return it }
                }
            }
        }
        return null
    }

    private fun getString(
        url: String,
        headers: Map<String, String> = emptyMap(),
        readTimeoutMs: Int = 8_000,
    ): String? {
        if (!url.startsWith("https://", ignoreCase = true)) return null
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 7_000
            readTimeout = readTimeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", webUserAgent)
            setRequestProperty("Accept", "application/json")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            if (conn.responseCode in 200..299) {
                readBoundedText(conn.inputStream, MAX_HTTP_RESPONSE_BYTES)
            } else {
                null
            }
        } catch (e: java.io.IOException) {
            null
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
        refererOverride: String? = null,
        includeVisitorHeader: Boolean = true,
    ): JSONObject? = postJsonWithStatus(
        url = url,
        body = body,
        userAgent = userAgent,
        extraHeaders = extraHeaders,
        sendOrigin = sendOrigin,
        originOverride = originOverride,
        refererOverride = refererOverride,
        includeVisitorHeader = includeVisitorHeader,
    ).json

    private fun postJsonWithStatus(
        url: String,
        body: JSONObject,
        userAgent: String,
        extraHeaders: Map<String, String> = emptyMap(),
        sendOrigin: Boolean = true,
        originOverride: String? = null,
        refererOverride: String? = null,
        includeVisitorHeader: Boolean = false,
    ): HttpJsonResult {
        if (!url.startsWith("https://", ignoreCase = true)) {
            return HttpJsonResult(code = 0, json = null, errorMessage = "Non-HTTPS URL blocked")
        }
        val derivedOrigin = originOverride ?: when (runCatching { URL(url).host.lowercase(Locale.US) }.getOrNull()) {
            "music.youtube.com" -> "https://music.youtube.com"
            "m.youtube.com" -> "https://m.youtube.com"
            else -> "https://www.youtube.com"
        }
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 8_000
            readTimeout = 10_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("User-Agent", userAgent)
            if (sendOrigin) {
                setRequestProperty("Origin", derivedOrigin)
                setRequestProperty("Referer", refererOverride ?: "$derivedOrigin/")
            }
            setRequestProperty("Accept-Language", acceptLanguageHeader())
            val hasVisitorHeader = extraHeaders.keys.any { it.equals("X-Goog-Visitor-Id", ignoreCase = true) }
            if (includeVisitorHeader && !hasVisitorHeader) {
                visitorData?.takeIf { it.isNotBlank() }?.let { setRequestProperty("X-Goog-Visitor-Id", it) }
            }
            extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            // Batasi ukuran respons: readText() mentah bisa menghabiskan heap kalau
            // portal captive/MITM/server mengembalikan body raksasa. Respon InnerTube
            // yang sah jauh di bawah batas ini; lewat -> gagal bersih, bukan OOM.
            val text = if (stream == null) {
                ""
            } else {
                readBoundedText(stream, MAX_HTTP_RESPONSE_BYTES)
                    ?: return HttpJsonResult(code = code, json = null, errorMessage = "response too large")
            }
            val ct = conn.contentType.orEmpty().lowercase(Locale.US)
            if (code in 200..299 && text.isNotBlank()) {
                val parsed = runCatching { JSONObject(text) }.getOrNull()
                if (parsed != null) {
                    HttpJsonResult(code = code, json = parsed)
                } else {
                    val hint = if (ct.contains("text/html")) "unexpected HTML response (check network/portal)" else "invalid JSON"
                    HttpJsonResult(code = code, json = null, errorMessage = hint)
                }
            } else {
                val errMsg = runCatching {
                    JSONObject(text).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: if (ct.contains("text/html")) "HTML error page (check network/proxy)" else null
                HttpJsonResult(code = code, json = null, errorMessage = errMsg)
            }
        } catch (e: java.io.IOException) {
            // Jaringan putus/timeout di tengah request: kembalikan hasil gagal yang bersih.
            // Dulu IOException lolos mentah dan bikin crash pemanggil yang tidak membungkus
            // runCatching (mis. setLikeStatus dari ViewModel).
            HttpJsonResult(code = 0, json = null, errorMessage = e.message ?: "network error")
        } finally {
            conn.disconnect()
        }
    }

    private fun findFirstObjectByKey(node: Any?, key: String, depth: Int = 0): JSONObject? {
        if (depth > 64) return null
        when (node) {
            is JSONObject -> {
                node.optJSONObject(key)?.let { return it }
                val keys = node.keys()
                while (keys.hasNext()) {
                    findFirstObjectByKey(node.opt(keys.next()), key, depth + 1)?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findFirstObjectByKey(node.opt(i), key, depth + 1)?.let { return it }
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

    private fun collectShelves(node: Any?, out: MutableList<MusicShelf>, depth: Int = 0) {
        if (depth > 64) return
        when (node) {
            is JSONObject -> {
                if (adBlockEnabled && hasAdMarker(node)) return
                node.optJSONObject("musicCarouselShelfRenderer")?.let { shelf ->
                    val title = shelf.optJSONObject("header")
                        ?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")
                        ?.optJSONObject("title")
                        ?.runsText()
                        .orEmpty()
                    if (adBlockEnabled && isPromotedTitle(title)) return
                    val contents = shelf.optJSONArray("contents")
                    val items = mutableListOf<MusicBrowseItem>()
                    if (contents != null) {
                        for (i in 0 until contents.length()) {
                            val itemObj = contents.optJSONObject(i) ?: continue
                            if (adBlockEnabled && hasAdMarker(itemObj)) continue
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
                    if (adBlockEnabled && isPromotedTitle(title)) return
                    val contents = shelf.optJSONArray("contents")
                    val items = mutableListOf<MusicBrowseItem>()
                    if (contents != null) {
                        for (i in 0 until contents.length()) {
                            val itemObj = contents.optJSONObject(i) ?: continue
                            if (adBlockEnabled && hasAdMarker(itemObj)) continue
                            itemObj.optJSONObject("musicResponsiveListItemRenderer")?.let { parseResponsiveItem(it) }?.let { items.add(it) }
                        }
                    }
                    if (items.isNotEmpty()) out.add(MusicShelf(title = title, items = items, isHorizontal = false))
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (adBlockEnabled && isAdOrPromoKey(k)) continue
                    collectShelves(node.opt(k), out, depth + 1)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) collectShelves(node.opt(i), out, depth + 1)
            }
        }
    }

    private fun isPromotedTitle(title: String): Boolean {
        val t = title.lowercase(Locale.US)
        return t == "promoted" || t == "sponsored" || t == "disponsori" || t == "iklan"
    }

    private fun collectCollectionItems(node: Any?, out: MutableList<MusicBrowseItem>, depth: Int = 0) {
        if (depth > 64) return
        when (node) {
            is JSONObject -> {
                if (adBlockEnabled && hasAdMarker(node)) return
                node.optJSONObject("musicTwoRowItemRenderer")?.let { r ->
                    parseTwoRowItem(r)?.let { out.add(it) }
                    return
                }
                node.optJSONObject("musicResponsiveListItemRenderer")?.let { r ->
                    parseResponsiveItem(r)?.let { out.add(it) }
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (adBlockEnabled && isAdOrPromoKey(k)) continue
                    collectCollectionItems(node.opt(k), out, depth + 1)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) collectCollectionItems(node.opt(i), out, depth + 1)
            }
        }
    }

    private fun collectSearchItems(node: Any?, out: MutableList<MusicBrowseItem>, depth: Int = 0) {
        if (depth > 64) return
        when (node) {
            is JSONObject -> {
                if (adBlockEnabled && hasAdMarker(node)) return
                node.optJSONObject("musicResponsiveListItemRenderer")?.let { r ->
                    parseResponsiveItem(r)?.let { out.add(it) }
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (adBlockEnabled && isAdOrPromoKey(k)) continue
                    collectSearchItems(node.opt(k), out, depth + 1)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) collectSearchItems(node.opt(i), out, depth + 1)
            }
        }
    }

    private fun collectTracksFromResponsiveItems(node: Any?, out: MutableList<MusicTrack>, depth: Int = 0) {
        if (depth > 64) return
        when (node) {
            is JSONObject -> {
                node.optJSONObject("musicResponsiveListItemRenderer")?.let { r ->
                    parseResponsiveItem(r)?.track?.let { out.add(it) }
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) collectTracksFromResponsiveItems(node.opt(keys.next()), out, depth + 1)
            }
            is JSONArray -> {
                for (i in 0 until node.length()) collectTracksFromResponsiveItems(node.opt(i), out, depth + 1)
            }
        }
    }

    private fun collectPlaylistPanelTracks(node: Any?, out: MutableList<MusicTrack>, depth: Int = 0) {
        if (depth > 64) return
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
                while (keys.hasNext()) collectPlaylistPanelTracks(node.opt(keys.next()), out, depth + 1)
            }
            is JSONArray -> {
                for (i in 0 until node.length()) collectPlaylistPanelTracks(node.opt(i), out, depth + 1)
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
                    kind = if (track.isVideo) MusicItemKind.VIDEO else MusicItemKind.SONG,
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
            val setVideoId = r.optJSONObject("playlistItemData")
                ?.optString("setVideoId")
                ?.takeIf { it.isNotBlank() }
                ?: run {
                    val menuItems = r.optJSONObject("menu")
                        ?.optJSONObject("menuRenderer")
                        ?.optJSONArray("items")
                    var found: String? = null
                    if (menuItems != null) {
                        for (i in 0 until menuItems.length()) {
                            val actions = menuItems.optJSONObject(i)
                                ?.optJSONObject("menuServiceItemRenderer")
                                ?.optJSONObject("serviceEndpoint")
                                ?.optJSONObject("playlistEditEndpoint")
                                ?.optJSONArray("actions") ?: continue
                            for (j in 0 until actions.length()) {
                                val sv = actions.optJSONObject(j)?.optString("setVideoId")
                                if (!sv.isNullOrBlank()) {
                                    found = sv
                                    break
                                }
                            }
                            if (found != null) break
                        }
                    }
                    found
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
                setVideoId = setVideoId,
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

    private fun findLyricsBrowseId(node: Any?, depth: Int = 0): String? =
        findLyricsEndpoint(node, depth)?.first

    private fun findLyricsEndpoint(node: Any?, depth: Int = 0): Pair<String, String?>? {
        if (depth > 64) return null
        when (node) {
            is JSONObject -> {
                val tab = node.optJSONObject("tabRenderer")
                if (tab != null) {
                    val browseEndpoint = tab.optJSONObject("endpoint")?.optJSONObject("browseEndpoint")
                    val browseId = browseEndpoint?.optString("browseId")?.takeIf { it.isNotBlank() }
                    val params = browseEndpoint?.optString("params")?.takeIf { it.isNotBlank() }
                    val pageType = browseEndpoint
                        ?.optJSONObject("browseEndpointContextSupportedConfigs")
                        ?.optJSONObject("browseEndpointContextMusicConfig")
                        ?.optString("pageType")
                        .orEmpty()
                    val title = tab.optString("title")
                    val isLyricsTab = (browseId != null && browseId.startsWith("MPLYt")) ||
                        pageType == "MUSIC_PAGE_TYPE_TRACK_LYRICS" ||
                        title.equals("Lyrics", ignoreCase = true) ||
                        title.equals("Lirik", ignoreCase = true)
                    if (isLyricsTab && browseId != null) {
                        return browseId to params
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    findLyricsEndpoint(node.opt(keys.next()), depth + 1)?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findLyricsEndpoint(node.opt(i), depth + 1)?.let { return it }
                }
            }
        }
        return null
    }

    private fun findDescriptionShelfText(node: Any?, depth: Int = 0): String? {
        if (depth > 64) return null
        when (node) {
            is JSONObject -> {
                node.optJSONObject("musicDescriptionShelfRenderer")?.let { s ->
                    return s.optJSONObject("description")?.runsText()?.takeIf { it.isNotBlank() }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    findDescriptionShelfText(node.opt(keys.next()), depth + 1)?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findDescriptionShelfText(node.opt(i), depth + 1)?.let { return it }
                }
            }
        }
        return null
    }

    private fun JSONObject.runsText(): String {
        val runs = optJSONArray("runs")
        if (runs != null) {
            val sb = StringBuilder()
            for (i in 0 until runs.length()) {
                sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
            }
            return sb.toString()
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
            if (u.startsWith("https://", ignoreCase = true) && w >= bestW) {
                bestW = w
                best = u
            }
        }
        return best?.let { MusicArtworkLoader.upgradeArtworkUrl(it) }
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

private const val MAX_HTTP_RESPONSE_BYTES = 16 * 1024 * 1024
private val YT_TIMED_VIDEO_ID = Regex("""[A-Za-z0-9_-]{11}""")

/**
 * Baca stream teks dengan plafon ukuran. Mengembalikan null bila stream kosong
 * (null) atau isinya melebihi [maxBytes] — pemanggil memperlakukannya sebagai
 * respons gagal yang bersih. Sengaja berhenti membaca begitu batas lewat supaya
 * body raksasa tidak pernah tertampung utuh di heap.
 */
fun readBoundedText(input: InputStream?, maxBytes: Int): String? {
    if (input == null) return null
    val out = ByteArrayOutputStream()
    val buf = ByteArray(16 * 1024)
    var total = 0
    while (true) {
        val n = input.read(buf)
        if (n <= 0) break
        total += n
        if (total > maxBytes) return null
        out.write(buf, 0, n)
    }
    return out.toString("UTF-8")
}

/**
 * Parse `timedLyricsData` (model yang hanya dikirim YouTube ke client mobile)
 * jadi [LyricLine]s terurut waktu. Baris kosong dibuang; baris yang isinya cuma
 * tanda musik ("♪") diubah jadi baris break kosong; break ganda berurutan
 * dibuang. Mengembalikan null bila tidak ada satu pun baris bernyanyi, supaya
 * pemanggil bisa fallback ke lirik plain.
 */
fun parseYtTimedLyrics(root: JSONObject): List<LyricLine>? {
    val data = findTimedLyricsArray(root, 0) ?: return null
    val parsed = mutableListOf<LyricLine>()
    for (i in 0 until data.length()) {
        val line = data.optJSONObject(i) ?: continue
        val rawText = line.optString("lyricLine").trim()
        if (rawText.isEmpty()) continue
        val cue = line.optJSONObject("cueRange") ?: continue
        val start = optYtLong(cue, "startTimeMilliseconds") ?: continue
        val end = optYtLong(cue, "endTimeMilliseconds") ?: 0L
        parsed.add(
            LyricLine(
                timeMs = start,
                text = if (isYtInstrumentalMark(rawText)) "" else rawText,
                endMs = end,
            ),
        )
    }
    val sorted = parsed.sortedBy { it.timeMs }
    val deduped = sorted.filterIndexed { index, line ->
        line.text.isNotEmpty() || sorted.getOrNull(index - 1)?.text?.isEmpty() != true
    }
    val lines = deduped.mapIndexed { index, line ->
        if (line.endMs > line.timeMs) {
            line
        } else {
            val fallbackEnd = deduped.getOrNull(index + 1)?.timeMs ?: (line.timeMs + 4_000L)
            line.copy(endMs = fallbackEnd.coerceAtLeast(line.timeMs + 500L))
        }
    }
    return lines.takeIf { ls -> ls.any { it.text.isNotEmpty() } }
}

private fun findTimedLyricsArray(node: Any?, depth: Int): JSONArray? {
    if (depth > 64) return null
    when (node) {
        is JSONObject -> {
            node.optJSONArray("timedLyricsData")?.let { return it }
            val keys = node.keys()
            while (keys.hasNext()) {
                findTimedLyricsArray(node.opt(keys.next()), depth + 1)?.let { return it }
            }
        }
        is JSONArray -> {
            for (i in 0 until node.length()) {
                findTimedLyricsArray(node.opt(i), depth + 1)?.let { return it }
            }
        }
    }
    return null
}

private fun optYtLong(obj: JSONObject, name: String): Long? =
    when (val v = obj.opt(name)) {
        is Number -> v.toLong()
        is String -> v.trim().toLongOrNull()
        else -> null
    }

private val INSTRUMENTAL_MARK_CODEPOINTS = setOf(0x266A, 0x266B, 0x266C, 0x2669, 0x1F3B5, 0x1F3B6)

/** True bila teks hanya berisi tanda musik ("♪", "♫", "🎶", ...) — penanda break instrumental YTM. */
private fun isYtInstrumentalMark(text: String): Boolean {
    var any = false
    var i = 0
    while (i < text.length) {
        val cp = text.codePointAt(i)
        when {
            cp in INSTRUMENTAL_MARK_CODEPOINTS -> any = true
            !Character.isWhitespace(cp) && cp != 0xFE0F && cp != 0xFE0E -> return false
        }
        i += Character.charCount(cp)
    }
    return any
}
