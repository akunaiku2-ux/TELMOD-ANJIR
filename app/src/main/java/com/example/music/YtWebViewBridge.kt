/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Bridge WebView bawaan Android (tanpa lib pihak ketiga dan nol audio di WebView): validasi ketat videoId serta host HTTPS `*.googlevideo.com/videoplayback`, sandbox JS tanpa akses jaringan/file buat cipher & `n`-param, plus panen `poToken` dengan WebSettings ketat dan pembatalan SSL error.
 */

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.net.http.SslError
import android.webkit.SslErrorHandler
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayInputStream
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

data class WebViewHarvestResult(
    val poToken: String? = null,
    val visitorData: String? = null,
    val signatureTimestamp: Int? = null,
    val webRemixVersion: String? = null,
    val webVersion: String? = null,
    val apiKey: String? = null,
    val playerJson: JSONObject? = null,
    val capturedAudioUrls: List<CapturedAudioStream> = emptyList(),
    val userAgent: String = "",
    val note: String = "",
)

data class CapturedAudioStream(
    val url: String,
    val mimeType: String,
    val bitrate: Int,
    val itag: Int?,
    val contentLength: Long,
)

class YtWebViewBridge(
    private val context: Context,
    private val webUserAgent: String =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36",
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val jsMutex = Mutex()
    private val harvestMutex = Mutex()

    @Volatile private var sandboxWebView: WebView? = null
    @Volatile private var cachedPoToken: String? = null
    @Volatile private var cachedPoTokenAtMs: Long = 0L
    @Volatile private var cachedPoTokenVisitorData: String? = null

    fun getFreshPoToken(maxAgeMs: Long = 35L * 60_000L): String? {
        val tok = cachedPoToken?.takeIf { it.isNotBlank() } ?: return null
        return if (System.currentTimeMillis() - cachedPoTokenAtMs < maxAgeMs) tok else null
    }

    fun getCachedPoTokenVisitorData(): String? = cachedPoTokenVisitorData?.takeIf { it.isNotBlank() }

    fun updateCachedPoToken(poToken: String?, visitorData: String? = null) {
        if (!poToken.isNullOrBlank() && poToken.length >= 20) {
            cachedPoToken = poToken.trim()
            cachedPoTokenAtMs = System.currentTimeMillis()
            if (!visitorData.isNullOrBlank() && visitorData != "null") {
                cachedPoTokenVisitorData = visitorData.trim()
            }
        }
    }

    fun clearSessionState() {
        cachedPoToken = null
        cachedPoTokenAtMs = 0L
        cachedPoTokenVisitorData = null
    }

    /**
     * Runs JavaScript inside an isolated `about:blank` WebView with all network loads blocked.
     * Used exclusively for executing YouTube's extracted signature / `n`-challenge cipher logic.
     */
    @SuppressLint("SetJavaScriptEnabled")
    suspend fun evaluateJs(script: String, timeoutMs: Long = 4_000L): String? = jsMutex.withLock {
        withTimeoutOrNull(timeoutMs) {
            withContext(Dispatchers.Main.immediate) {
                val wv = ensureSandboxWebView() ?: return@withContext null
                val deferred = CompletableDeferred<String?>()
                try {
                    wv.evaluateJavascript(script) { raw ->
                        if (raw == null || raw == "null" || raw == "undefined") {
                            deferred.complete(null)
                        } else {
                            val unwrapped = runCatching { JSONTokener(raw).nextValue() }.getOrNull()
                            deferred.complete(unwrapped?.toString())
                        }
                    }
                } catch (_: Throwable) {
                    deferred.complete(null)
                }
                deferred.await()
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun ensureSandboxWebView(): WebView? {
        sandboxWebView?.let { return it }
        return runCatching {
            WebView(context.applicationContext).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = false
                settings.databaseEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                @Suppress("DEPRECATION")
                settings.allowFileAccessFromFileURLs = false
                @Suppress("DEPRECATION")
                settings.allowUniversalAccessFromFileURLs = false
                @Suppress("DEPRECATION")
                settings.saveFormData = false
                settings.blockNetworkLoads = true
                settings.cacheMode = WebSettings.LOAD_NO_CACHE
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true

                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): WebResourceResponse = WebResourceResponse(
                        "text/plain",
                        "UTF-8",
                        403,
                        "Blocked",
                        emptyMap(),
                        ByteArrayInputStream(ByteArray(0)),
                    )

                    override fun onReceivedSslError(
                        view: WebView?,
                        handler: SslErrorHandler?,
                        error: SslError?,
                    ) {
                        handler?.cancel()
                    }

                    override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                        sandboxWebView = null
                        return true
                    }
                }
                loadDataWithBaseURL("about:blank", "<html><body></body></html>", "text/html", "UTF-8", null)
                sandboxWebView = this
            }
        }.getOrNull()
    }

    /**
     * Loads the watch page in a muted, off-screen WebView sharing the signed-in CookieManager to harvest:
     * - a genuine BotGuard `poToken` (`serviceIntegrityDimensions.poToken`)
     * - live `ytcfg` metadata (`visitorData`, `sts`, `clientVersion`, `apiKey`)
     * - direct non-SABR `googlevideo.com/videoplayback` audio stream URLs already signed by YouTube's own JS.
     *
     * Audio is NEVER played in the WebView; every `<audio>`/`<video>` element is muted/paused immediately
     * and the WebView is destroyed as soon as a token or stream URL is captured.
     */
    @SuppressLint("SetJavaScriptEnabled")
    suspend fun harvestTokenAndStream(
        videoId: String,
        timeoutMs: Long = 14_000L,
    ): WebViewHarvestResult = harvestMutex.withLock {
        if (!VALID_VIDEO_ID_REGEX.matches(videoId)) {
            return@withLock WebViewHarvestResult(note = "invalid videoId")
        }
        val deferred = CompletableDeferred<WebViewHarvestResult>()
        val capturedStreams = mutableListOf<CapturedAudioStream>()
        val capturedUrls = linkedSetOf<String>()
        val poTokenRef = AtomicReference<String?>(getFreshPoToken())
        val visitorDataRef = AtomicReference<String?>(null)
        val stsRef = AtomicReference<Int?>(null)
        val webRemixVerRef = AtomicReference<String?>(null)
        val webVerRef = AtomicReference<String?>(null)
        val apiKeyRef = AtomicReference<String?>(null)
        val playerJsonRef = AtomicReference<JSONObject?>(null)
        val sawSabrRef = AtomicBoolean(false)
        val activeWebViewRef = AtomicReference<WebView?>(null)
        val finishedRef = AtomicBoolean(false)
        val mobileUa =
            "Mozilla/5.0 (Linux; Android 15; Pixel 9 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Mobile Safari/537.36"

        fun finish(note: String, ua: String) {
            if (!finishedRef.compareAndSet(false, true)) return
            val poToken = poTokenRef.get()
            val visitorData = visitorDataRef.get()
            updateCachedPoToken(poToken, visitorData)
            val result = WebViewHarvestResult(
                poToken = poToken,
                visitorData = visitorData,
                signatureTimestamp = stsRef.get(),
                webRemixVersion = webRemixVerRef.get(),
                webVersion = webVerRef.get(),
                apiKey = apiKeyRef.get(),
                playerJson = playerJsonRef.get(),
                capturedAudioUrls = synchronized(capturedStreams) { capturedStreams.toList() },
                userAgent = ua,
                note = note,
            )
            mainHandler.post {
                runCatching {
                    activeWebViewRef.getAndSet(null)?.let { wv ->
                        wv.removeJavascriptInterface("VaultlineBridge")
                        wv.stopLoading()
                        wv.loadUrl("about:blank")
                        wv.destroy()
                    }
                }
            }
            deferred.complete(result)
        }

        val bridgeObj = object {
            @JavascriptInterface
            fun onPoToken(token: String?) {
                if (!token.isNullOrBlank() && token.length >= 20) {
                    val trimmed = token.trim()
                    poTokenRef.set(trimmed)
                    updateCachedPoToken(trimmed, visitorDataRef.get())
                    val hasStream = synchronized(capturedStreams) { capturedStreams.isNotEmpty() }
                    if (hasStream) {
                        finish("captured stream + poToken", mobileUa)
                    } else if (playerJsonRef.get() != null) {
                        mainHandler.postDelayed({ finish("captured poToken + playerJson", mobileUa) }, 1_200L)
                    }
                }
            }

            @JavascriptInterface
            fun onConfig(rawJson: String?) {
                val obj = rawJson?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return
                obj.optString("vd").takeIf { it.isNotBlank() && it != "null" }?.let { visitorDataRef.set(it) }
                obj.optInt("sts", 0).takeIf { it > 1000 }?.let { stsRef.set(it) }
                obj.optString("ver").takeIf { it.isNotBlank() && it != "null" }?.let { v ->
                    if (v.startsWith("1.")) webRemixVerRef.set(v) else webVerRef.set(v)
                }
                obj.optString("key").takeIf { it.isNotBlank() && it != "null" }?.let { apiKeyRef.set(it) }
            }

            @JavascriptInterface
            fun onPlayerJson(rawJson: String?) {
                val obj = rawJson?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return
                if (obj.optJSONObject("streamingData") != null) {
                    playerJsonRef.set(obj)
                    val sd = obj.optJSONObject("streamingData")
                    if (sd?.has("serverAbrStreamingUrl") == true) {
                        sawSabrRef.set(true)
                    }
                    // If we already have a poToken, give the player 1.2s to also emit a signed direct audio URL
                    if (!poTokenRef.get().isNullOrBlank()) {
                        mainHandler.postDelayed({
                            finish("captured poToken + playerJson", mobileUa)
                        }, 1_200L)
                    }
                }
            }

            @JavascriptInterface
            fun onAudioUrl(rawUrl: String?) {
                val url = rawUrl ?: return
                if (!isGoogleVideoPlaybackUrl(url)) return
                handleInterceptedUrl(url)
            }

            private fun handleInterceptedUrl(rawUrl: String) {
                if (rawUrl.contains("sabr=1", true) || rawUrl.contains("ump=1", true)) {
                    sawSabrRef.set(true)
                    extractParam(rawUrl, "pot")?.takeIf { it.length >= 20 }?.let { pot ->
                        poTokenRef.set(pot)
                        updateCachedPoToken(pot, visitorDataRef.get())
                    }
                    return
                }
                val isAudio = rawUrl.contains("mime=audio", true) ||
                    rawUrl.contains("mime%3Daudio", true) ||
                    isAudioItag(extractParam(rawUrl, "itag")?.toIntOrNull())
                if (!isAudio) return

                extractParam(rawUrl, "pot")?.takeIf { it.length >= 20 }?.let { pot ->
                    poTokenRef.set(pot)
                    updateCachedPoToken(pot, visitorDataRef.get())
                }
                val clean = stripEphemeralPlaybackRangeParams(rawUrl)
                val mime = extractParam(clean, "mime")?.let { Uri.decode(it) } ?: "audio/webm"
                val itag = extractParam(clean, "itag")?.toIntOrNull()
                val clen = extractParam(clean, "clen")?.toLongOrNull() ?: -1L
                val bitrate = estimateItagBitrate(itag)
                synchronized(capturedStreams) {
                    if (capturedUrls.add(clean)) {
                        capturedStreams.add(
                            CapturedAudioStream(
                                url = clean,
                                mimeType = mime,
                                bitrate = bitrate,
                                itag = itag,
                                contentLength = clen,
                            ),
                        )
                    }
                }
                // Tunggu cukup kandidat terkumpul (audio-only + muxed) sebelum selesai:
                // finish di URL pertama bikin probe hanya punya satu pilihan kualitas.
                if (!poTokenRef.get().isNullOrBlank() || synchronized(capturedStreams) { capturedStreams.size >= 2 }) {
                    mainHandler.postDelayed({ finish("captured direct audio URL", mobileUa) }, 900L)
                }
            }
        }

        mainHandler.post {
            runCatching {
                val cm = CookieManager.getInstance()
                cm.setAcceptCookie(true)
                val wv = WebView(context.applicationContext).apply {
                    val s = settings
                    s.javaScriptEnabled = true
                    s.domStorageEnabled = true
                    s.databaseEnabled = true
                    s.allowFileAccess = false
                    s.allowContentAccess = false
                    @Suppress("DEPRECATION")
                    s.allowFileAccessFromFileURLs = false
                    @Suppress("DEPRECATION")
                    s.allowUniversalAccessFromFileURLs = false
                    @Suppress("DEPRECATION")
                    s.saveFormData = false
                    s.javaScriptCanOpenWindowsAutomatically = false
                    s.setSupportMultipleWindows(false)
                    s.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    s.mediaPlaybackRequiresUserGesture = false
                    s.loadsImagesAutomatically = false
                    s.blockNetworkImage = true
                    s.userAgentString = mobileUa
                    cm.setAcceptThirdPartyCookies(this, true)
                    addJavascriptInterface(bridgeObj, "VaultlineBridge")
                    webChromeClient = object : WebChromeClient() {}
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean {
                            val u = request?.url ?: return true
                            if (!u.scheme.equals("https", ignoreCase = true)) return true
                            val host = u.host?.lowercase(Locale.US).orEmpty()
                            val allowed = host == "youtube.com" ||
                                host.endsWith(".youtube.com") ||
                                host == "google.com" ||
                                host.endsWith(".google.com") ||
                                host.endsWith(".googlevideo.com")
                            return !allowed
                        }

                        override fun onReceivedSslError(
                            view: WebView?,
                            handler: SslErrorHandler?,
                            error: SslError?,
                        ) {
                            handler?.cancel()
                            finish("ssl error", mobileUa)
                        }

                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): WebResourceResponse? {
                            val reqUrl = request?.url?.toString().orEmpty()
                            if (isGoogleVideoPlaybackUrl(reqUrl)) {
                                val pot = extractParam(reqUrl, "pot")
                                if (!pot.isNullOrBlank() && pot.length >= 20) {
                                    poTokenRef.set(pot)
                                    updateCachedPoToken(pot, visitorDataRef.get())
                                }
                                if (reqUrl.contains("sabr=1", true) || reqUrl.contains("ump=1", true)) {
                                    sawSabrRef.set(true)
                                } else {
                                    val isAudio = reqUrl.contains("mime=audio", true) ||
                                        reqUrl.contains("mime%3Daudio", true) ||
                                        isAudioItag(extractParam(reqUrl, "itag")?.toIntOrNull())
                                    if (isAudio) {
                                        val clean = stripEphemeralPlaybackRangeParams(reqUrl)
                                        val mime = extractParam(clean, "mime")?.let { Uri.decode(it) } ?: "audio/webm"
                                        val itag = extractParam(clean, "itag")?.toIntOrNull()
                                        val clen = extractParam(clean, "clen")?.toLongOrNull() ?: -1L
                                        synchronized(capturedStreams) {
                                            if (capturedUrls.add(clean)) {
                                                capturedStreams.add(
                                                    CapturedAudioStream(
                                                        url = clean,
                                                        mimeType = mime,
                                                        bitrate = estimateItagBitrate(itag),
                                                        itag = itag,
                                                        contentLength = clen,
                                                    ),
                                                )
                                            }
                                        }
                                        mainHandler.postDelayed({ finish("intercepted direct audio URL", mobileUa) }, 900L)
                                        // Abort WebView audio download immediately so ExoPlayer owns the stream
                                        return WebResourceResponse("application/octet-stream", "UTF-8", 204, "No Content", emptyMap(), ByteArrayInputStream(ByteArray(0)))
                                    }
                                }
                            }
                            val lower = reqUrl.lowercase(Locale.US)
                            if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") ||
                                lower.endsWith(".webp") || lower.endsWith(".woff2") || lower.endsWith(".woff") ||
                                lower.contains("ytimg.com/") || lower.contains("ggpht.com/") || lower.contains("doubleclick.net/")
                            ) {
                                return WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))
                            }
                            return super.shouldInterceptRequest(view, request)
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            super.onPageStarted(view, url, favicon)
                            view?.evaluateJavascript(INTERCEPTOR_JS, null)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            view?.evaluateJavascript(INTERCEPTOR_JS, null)
                            view?.evaluateJavascript(HARVEST_CFG_JS, null)
                            // Nudge playback so YouTube triggers BotGuard + /youtubei/v1/player while muted
                            view?.postDelayed({
                                if (!finishedRef.get()) {
                                    view.evaluateJavascript(AUTO_PLAY_MUTED_JS, null)
                                    view.evaluateJavascript(HARVEST_CFG_JS, null)
                                }
                            }, 900L)
                        }

                        override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                            finish("webview renderer crashed", mobileUa)
                            return true
                        }
                    }
                    layout(0, 0, 1, 1)
                    // Use m.youtube.com watch page: lighter than desktop and shares identical signed-in session
                    loadUrl("https://m.youtube.com/watch?v=$videoId&autoplay=1")
                }
                if (finishedRef.get()) {
                    wv.destroy()
                } else {
                    activeWebViewRef.set(wv)
                }
            }.onFailure { err ->
                finish("webview init error (${err.javaClass.simpleName})", mobileUa)
            }
        }

        val awaited = withTimeoutOrNull(timeoutMs) { deferred.await() }
        if (awaited != null) return@withLock awaited

        val finalNote = when {
            synchronized(capturedStreams) { capturedStreams.isNotEmpty() } -> "captured audio URL"
            !poTokenRef.get().isNullOrBlank() && playerJsonRef.get() != null -> "captured poToken + playerJson"
            !poTokenRef.get().isNullOrBlank() -> "captured poToken only"
            sawSabrRef.get() -> "timeout (sabr-only)"
            else -> "timeout (no token/url)"
        }
        finish(finalNote, mobileUa)
        deferred.await()
    }

    fun release() {
        mainHandler.post {
            runCatching {
                sandboxWebView?.stopLoading()
                sandboxWebView?.destroy()
            }
            sandboxWebView = null
        }
    }

    private fun extractParam(url: String, name: String): String? {
        val m = Regex("[?&]${Regex.escape(name)}=([^&#]+)").find(url) ?: return null
        return m.groupValues.getOrNull(1)
    }

    private fun isAudioItag(itag: Int?): Boolean = itag in setOf(139, 140, 141, 249, 250, 251, 599, 600, 774)

    private fun estimateItagBitrate(itag: Int?): Int = when (itag) {
        774, 141 -> 256_000
        251 -> 160_000
        140 -> 128_000
        250 -> 70_000
        249, 139 -> 50_000
        600 -> 36_000
        599 -> 32_000
        else -> 128_000
    }

    private fun stripEphemeralPlaybackRangeParams(rawUrl: String): String {
        val ephemeralKeys = setOf("range", "rn", "rbuf", "alr", "cpn")
        val qIdx = rawUrl.indexOf('?')
        if (qIdx < 0) return rawUrl
        val sparams = extractParam(rawUrl, "sparams")
            ?.let { runCatching { Uri.decode(it) }.getOrDefault(it) }
            ?.split(',')
            ?.map { it.trim().lowercase(Locale.US) }
            ?.toSet()
            .orEmpty()
        val base = rawUrl.substring(0, qIdx)
        val query = rawUrl.substring(qIdx + 1)
        val kept = query.split('&').filter { part ->
            val key = part.substringBefore('=').lowercase(Locale.US)
            key in sparams || key !in ephemeralKeys
        }
        return if (kept.isEmpty()) base else "$base?${kept.joinToString("&")}"
    }

    companion object {
        private val VALID_VIDEO_ID_REGEX = Regex("^[A-Za-z0-9_-]{6,20}$")

        private fun isGoogleVideoPlaybackUrl(rawUrl: String?): Boolean {
            if (rawUrl.isNullOrBlank()) return false
            val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return false
            if (!uri.scheme.equals("https", ignoreCase = true)) return false
            val host = uri.host?.lowercase(Locale.US) ?: return false
            return host.endsWith(".googlevideo.com") && uri.path == "/videoplayback"
        }

        private val INTERCEPTOR_JS = """
            (function() {
              if (window.__vlHooked) return;
              window.__vlHooked = true;
              function muteAll() {
                try {
                  document.querySelectorAll('audio,video').forEach(function(el) {
                    el.muted = true; el.volume = 0;
                    if (!el.paused) { try { el.pause(); } catch(e){} }
                  });
                } catch(e){}
              }
              setInterval(muteAll, 250);
              function inspectBody(body) {
                try {
                  if (typeof body !== 'string') return;
                  if (body.indexOf('poToken') === -1) return;
                  var obj = JSON.parse(body);
                  var pot = obj && obj.serviceIntegrityDimensions && obj.serviceIntegrityDimensions.poToken;
                  if (pot && window.VaultlineBridge) window.VaultlineBridge.onPoToken(String(pot));
                } catch(e){}
              }
              function inspectUrl(u) {
                try {
                  if (typeof u === 'string' && u.indexOf('googlevideo.com/videoplayback') !== -1 && window.VaultlineBridge) {
                    window.VaultlineBridge.onAudioUrl(u);
                  }
                } catch(e){}
              }
              if (window.fetch) {
                var origFetch = window.fetch;
                window.fetch = function(input, init) {
                  try {
                    var u = (typeof input === 'string') ? input : (input && input.url);
                    inspectUrl(u);
                    if (init && init.body) inspectBody(init.body);
                  } catch(e){}
                  return origFetch.apply(this, arguments).then(function(resp) {
                    try {
                      var ru = resp && resp.url || '';
                      if (ru.indexOf('/youtubei/v1/player') !== -1 && window.VaultlineBridge) {
                        resp.clone().text().then(function(t) { window.VaultlineBridge.onPlayerJson(t); }).catch(function(){});
                      }
                    } catch(e){}
                    return resp;
                  });
                };
              }
              if (window.XMLHttpRequest) {
                var origOpen = XMLHttpRequest.prototype.open;
                var origSend = XMLHttpRequest.prototype.send;
                XMLHttpRequest.prototype.open = function(m, u) {
                  this.__vlUrl = u;
                  inspectUrl(u);
                  return origOpen.apply(this, arguments);
                };
                XMLHttpRequest.prototype.send = function(body) {
                  inspectBody(body);
                  var self = this;
                  if (this.__vlUrl && String(this.__vlUrl).indexOf('/youtubei/v1/player') !== -1) {
                    this.addEventListener('load', function() {
                      try { if (window.VaultlineBridge) window.VaultlineBridge.onPlayerJson(self.responseText); } catch(e){}
                    });
                  }
                  return origSend.apply(this, arguments);
                };
              }
            })();
        """.trimIndent()

        private val HARVEST_CFG_JS = """
            (function() {
              try {
                var c = (window.ytcfg && window.ytcfg.data_) || {};
                if (window.VaultlineBridge) {
                  window.VaultlineBridge.onConfig(JSON.stringify({
                    vd: c.VISITOR_DATA || '',
                    sts: (c.PLAYER_CONFIG && c.PLAYER_CONFIG.sts) || c.STS || 0,
                    ver: c.INNERTUBE_CLIENT_VERSION || '',
                    key: c.INNERTUBE_API_KEY || ''
                  }));
                  var pr = window.ytInitialPlayerResponse || (window.ytplayer && window.ytplayer.config && window.ytplayer.config.args && window.ytplayer.config.args.raw_player_response);
                  if (pr && pr.streamingData) {
                    window.VaultlineBridge.onPlayerJson(JSON.stringify(pr));
                  }
                }
              } catch(e){}
            })();
        """.trimIndent()

        private val AUTO_PLAY_MUTED_JS = """
            (function() {
              try {
                var v = document.querySelector('video');
                if (v) { v.muted = true; v.volume = 0; v.play().catch(function(){}); }
                var btn = document.querySelector('.ytp-large-play-button, .player-control-play-pause-icon, button[aria-label*="Play" i]');
                if (btn) btn.click();
              } catch(e){}
            })();
        """.trimIndent()
    }
}
