/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Sheet login WebView YouTube Music bawaan Android, sheet profil akun terenkripsi Android Keystore, serta WebViewAudioBridge tersembunyi pakai layer software yang muat music.youtube.com langsung biar aman dari cek bot tanpa boros GPU/rendernode.
 */

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.View
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R

private const val YTM_LOGIN_URL =
    "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fmusic.youtube.com%2F"

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicLoginWebViewSheet(
    onDismiss: () -> Unit,
    onCapturedSession: (MusicAuthSession) -> Unit,
    authManager: MusicAuthManager,
) {
    var progress by remember { mutableIntStateOf(0) }
    var captured by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetMaxWidth = Dp.Unspecified,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.music_sign_in_ytm),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            Icons.Outlined.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.music_account_encrypted_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = { webViewRef?.reload() }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.action_refresh))
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close))
                }
            }

            if (progress in 1..99) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                )
            }

            AndroidView(
                modifier = Modifier.fillMaxWidth().weight(1f),
                factory = { ctx ->
                    WebView(ctx).apply {
                        val cm = CookieManager.getInstance()
                        cm.setAcceptCookie(true)
                        cm.setAcceptThirdPartyCookies(this, true)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.userAgentString =
                            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                progress = newProgress
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                super.onPageStarted(view, url, favicon)
                                if (!captured && url != null && url.contains("music.youtube.com")) {
                                    CookieManager.getInstance().flush()
                                    val sess = authManager.extractSessionFromWebView(url)
                                    if (sess != null) {
                                        captured = true
                                        onCapturedSession(sess)
                                    }
                                }
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                if (!captured && url != null && (url.contains("music.youtube.com") || url.contains("myaccount.google.com"))) {
                                    CookieManager.getInstance().flush()
                                    val sess = authManager.extractSessionFromWebView(url)
                                    if (sess != null) {
                                        captured = true
                                        onCapturedSession(sess)
                                    }
                                }
                            }
                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?,
                            ): Boolean = true
                        }
                        loadUrl(YTM_LOGIN_URL)
                        webViewRef = this
                    }
                },
                onRelease = { wv ->
                    wv.stopLoading()
                    wv.destroy()
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicAccountSheet(
    account: MusicAccountState,
    onDismiss: () -> Unit,
    onOpenLogin: () -> Unit,
    onSignOut: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetMaxWidth = Dp.Unspecified,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.music_account_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (!account.avatarUrl.isNullOrBlank()) {
                        MusicArtwork(
                            url = account.avatarUrl,
                            contentDescription = account.displayName,
                            modifier = Modifier.size(48.dp).clip(CircleShape),
                            iconSize = 24.dp,
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Outlined.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (account.isSignedIn) {
                                    account.displayName ?: "YouTube Music"
                                } else {
                                    stringResource(R.string.music_account_guest)
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (account.isSignedIn) {
                                Icon(
                                    Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        Text(
                            text = if (account.isSignedIn) {
                                account.handle ?: stringResource(R.string.music_account_encrypted_note)
                            } else {
                                stringResource(R.string.music_sign_in_hint)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (account.isSignedIn) {
                FilledTonalButton(
                    onClick = {
                        onDismiss()
                        onOpenLogin()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("music_switch_account"),
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.music_refresh_session))
                }
                OutlinedButton(
                    onClick = {
                        onSignOut()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("music_sign_out_button"),
                ) {
                    Icon(Icons.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.music_sign_out))
                }
            } else {
                Button(
                    onClick = {
                        onDismiss()
                        onOpenLogin()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("music_sign_in_button"),
                ) {
                    Text(stringResource(R.string.music_sign_in_ytm))
                }
            }
        }
    }
}

/**
 * Authenticated hidden YouTube Music WebView audio engine.
 * Loads https://music.youtube.com/watch?v=<id> directly inside Chromium so Google's
 * own JS solves BotGuard/poToken/signatureCipher/n-challenge natively using the user's
 * signed-in cookies, avoiding Error 150 embed blocks on VEVO/label tracks like Sunflower.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewAudioBridge(
    videoId: String?,
    isPlaying: Boolean,
    playbackRate: Float = 1.0f,
    commandSeq: Int,
    seekTargetMs: Long,
    onProgress: (positionMs: Long, durationMs: Long, playing: Boolean, buffering: Boolean) -> Unit,
    onEnded: () -> Unit,
    onError: (String) -> Unit,
    onStreamIntercepted: (url: String, userAgent: String, headers: Map<String, String>) -> Unit = { _, _, _ -> },
) {
    val activeVideo = videoId?.replace(Regex("[^A-Za-z0-9_-]"), "")?.takeIf { it.isNotBlank() } ?: return
    val watchUrl = remember(activeVideo) { "https://music.youtube.com/watch?v=$activeVideo" }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var lastInterceptedFor by remember { mutableStateOf<String?>(null) }

    val injectorJs = remember(activeVideo, playbackRate) {
        """
        (function() {
          if (window.__vmTimer) clearInterval(window.__vmTimer);
          window.__vmDesiredPlay = ${if (isPlaying) "true" else "false"};
          window.__vmRate = $playbackRate;
          window.__vmEndedSent = false;
          function attach() {
            var v = document.querySelector('video');
            if (!v) return false;
            try {
              if (!window.__vmHooked || window.__vmVideoEl !== v) {
                window.__vmHooked = true;
                window.__vmVideoEl = v;
                v.addEventListener('ended', function() {
                  if (!window.__vmEndedSent) {
                    window.__vmEndedSent = true;
                    if (window.VaultMusic) window.VaultMusic.onEnded();
                  }
                });
                v.addEventListener('error', function() {
                  if (window.VaultMusic && v.error) {
                    window.VaultMusic.onError('WebView media error ' + v.error.code);
                  }
                });
              }
              v.muted = false;
              v.volume = 1.0;
              if (Math.abs((v.playbackRate || 1) - window.__vmRate) > 0.01) {
                v.playbackRate = window.__vmRate;
              }
              if (window.__vmDesiredPlay && v.paused && !v.ended) {
                var p = v.play();
                if (p && p.catch) p.catch(function(){});
              }
              var dur = isFinite(v.duration) && v.duration > 0 ? Math.floor(v.duration * 1000) : 0;
              var pos = isFinite(v.currentTime) && v.currentTime >= 0 ? Math.floor(v.currentTime * 1000) : 0;
              var buffering = v.readyState < 3 && !v.paused;
              var playing = !v.paused && !v.ended && v.readyState >= 2;
              if (window.VaultMusic) window.VaultMusic.onTick(pos, dur, playing, buffering);
              return true;
            } catch (e) {
              return false;
            }
          }
          // Try clicking play button fallback if SPA blocks initial autoplay
          function nudgePlayButton() {
            var btn = document.querySelector('ytmusic-player-bar #play-pause-button, .play-pause-button');
            if (btn && window.__vmDesiredPlay) {
              var v = document.querySelector('video');
              if (v && v.paused && v.readyState >= 1) {
                try { btn.click(); } catch (e) {}
              }
            }
          }
          attach();
          var ticks = 0;
          window.__vmTimer = setInterval(function() {
            ticks++;
            attach();
            if (ticks === 4 || ticks === 10) nudgePlayButton();
          }, 400);
        })();
        """.trimIndent()
    }

    LaunchedEffect(isPlaying, commandSeq) {
        val wv = webView ?: return@LaunchedEffect
        val js = if (isPlaying) {
            "window.__vmDesiredPlay=true;(function(){var v=document.querySelector('video');if(v){v.muted=false;var p=v.play();if(p&&p.catch)p.catch(function(){});}})();"
        } else {
            "window.__vmDesiredPlay=false;(function(){var v=document.querySelector('video');if(v)v.pause();})();"
        }
        wv.evaluateJavascript(js, null)
    }

    LaunchedEffect(playbackRate) {
        val wv = webView ?: return@LaunchedEffect
        wv.evaluateJavascript(
            "window.__vmRate=$playbackRate;(function(){var v=document.querySelector('video');if(v)v.playbackRate=$playbackRate;})();",
            null,
        )
    }

    LaunchedEffect(seekTargetMs, commandSeq) {
        if (seekTargetMs >= 0L) {
            webView?.evaluateJavascript(
                "(function(){var v=document.querySelector('video');if(v)v.currentTime=${seekTargetMs / 1000.0};})();",
                null,
            )
        }
    }

    AndroidView(
        modifier = Modifier.size(16.dp).alpha(0.01f),
        factory = { ctx ->
            val mobileUa =
                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
            WebView(ctx).apply {
                setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                val cm = CookieManager.getInstance()
                cm.setAcceptCookie(true)
                cm.setAcceptThirdPartyCookies(this, true)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.userAgentString = mobileUa
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onTick(posMs: Long, durMs: Long, playing: Boolean, buffering: Boolean) {
                            post { onProgress(posMs, durMs, playing, buffering) }
                        }

                        @JavascriptInterface
                        fun onEnded() {
                            post { onEnded() }
                        }

                        @JavascriptInterface
                        fun onError(msg: String) {
                            post { onError(msg) }
                        }
                    },
                    "VaultMusic",
                )
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): android.webkit.WebResourceResponse? {
                        val reqUrl = request?.url?.toString().orEmpty()
                        val curVid = view?.tag as? String
                        if (
                            curVid != null &&
                            lastInterceptedFor != curVid &&
                            reqUrl.contains("googlevideo.com/videoplayback") &&
                            reqUrl.contains("mime=audio")
                        ) {
                            lastInterceptedFor = curVid
                            val hdrs = buildMap {
                                request?.requestHeaders?.forEach { (k, v) ->
                                    if (k.equals("Referer", true) || k.equals("Origin", true) || k.equals("Cookie", true)) {
                                        put(k, v)
                                    }
                                }
                                if (!containsKey("Origin")) put("Origin", "https://music.youtube.com")
                                if (!containsKey("Referer")) put("Referer", "https://music.youtube.com/")
                                CookieManager.getInstance().getCookie("https://music.youtube.com")
                                    ?.takeIf { it.isNotBlank() }
                                    ?.let { put("Cookie", it) }
                            }
                            post { onStreamIntercepted(reqUrl, mobileUa, hdrs) }
                        }
                        return super.shouldInterceptRequest(view, request)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        if (url?.contains("music.youtube.com") == true) {
                            view?.evaluateJavascript(injectorJs, null)
                        }
                    }

                    override fun onRenderProcessGone(
                        view: WebView?,
                        detail: RenderProcessGoneDetail?,
                    ): Boolean {
                        post { onError("WebView renderer restarted") }
                        return true
                    }
                }
                tag = activeVideo
                loadUrl(watchUrl)
                webView = this
            }
        },
        update = { wv ->
            if (wv.tag != activeVideo) {
                wv.tag = activeVideo
                lastInterceptedFor = null
                wv.evaluateJavascript("if (window.__vmTimer) clearInterval(window.__vmTimer);", null)
                wv.loadUrl(watchUrl)
            }
        },
        onRelease = { wv ->
            runCatching {
                wv.evaluateJavascript(
                    "if (window.__vmTimer) clearInterval(window.__vmTimer); var v=document.querySelector('video'); if(v) v.pause();",
                    null,
                )
                wv.stopLoading()
                wv.removeJavascriptInterface("VaultMusic")
                wv.destroy()
            }
            if (webView === wv) webView = null
        },
    )
}
