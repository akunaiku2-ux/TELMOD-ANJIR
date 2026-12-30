/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Sheet login WebView bawaan Android KHUSUS untuk sesi akun Google YouTube Music (dilengkapi tombol manual "Selesai / Gunakan Sesi" plus ekstraksi dataSyncId & visitorData dari ytcfg) dan sheet profil akun terenkripsi Android Keystore; nol WebView buat pemutaran audio.
 */

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import org.json.JSONObject
import org.json.JSONTokener

private const val YTM_LOGIN_URL =
    "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fmusic.youtube.com%2F"

private const val EXTRACT_YTCFG_JS =
    """(function(){try{var c=(window.ytcfg&&window.ytcfg.data_)||{};return JSON.stringify({ds:c.DATASYNC_ID||c.DELEGATED_SESSION_ID||'',vd:c.VISITOR_DATA||''});}catch(e){return '{}';}})();"""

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
    var manualError by remember { mutableStateOf<String?>(null) }
    val missingMsg = stringResource(R.string.music_auth_manual_missing)

    fun tryCaptureFromWebView(
        wv: WebView?,
        url: String?,
        showMissingIfAbsent: Boolean,
        allowRetry: Boolean = false,
    ) {
        if (captured) return
        val targetUrl = url ?: wv?.url ?: "https://music.youtube.com"
        CookieManager.getInstance().flush()
        if (wv != null) {
            wv.evaluateJavascript(EXTRACT_YTCFG_JS) { raw ->
                val unwrapped = raw?.let {
                    runCatching { JSONTokener(it).nextValue() }.getOrNull()
                }
                val json = when (unwrapped) {
                    is JSONObject -> unwrapped
                    is String -> runCatching { JSONObject(unwrapped) }.getOrNull()
                    else -> null
                }
                val ds = json?.optString("ds")?.takeIf { it.isNotBlank() && it != "null" }
                val vd = json?.optString("vd")?.takeIf { it.isNotBlank() && it != "null" }
                val sess = authManager.extractSessionFromWebView(targetUrl, dataSyncId = ds, visitorData = vd)
                if (sess != null && allowRetry && ds.isNullOrBlank() && vd.isNullOrBlank() && targetUrl.contains("music.youtube.com")) {
                    // Wait briefly once so window.ytcfg.data_ finishes hydrating on initial redirect.
                    wv.postDelayed({
                        tryCaptureFromWebView(wv, wv.url ?: targetUrl, showMissingIfAbsent = false, allowRetry = false)
                    }, 700L)
                    return@evaluateJavascript
                }
                if (sess != null && !captured) {
                    captured = true
                    manualError = null
                    onCapturedSession(sess)
                } else if (showMissingIfAbsent) {
                    manualError = missingMsg
                }
            }
        } else {
            val sess = authManager.extractSessionFromWebView(targetUrl)
            if (sess != null && !captured) {
                captured = true
                manualError = null
                onCapturedSession(sess)
            } else if (showMissingIfAbsent) {
                manualError = missingMsg
            }
        }
    }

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

            manualError?.let { msg ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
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
                            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"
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
                                    if (authManager.extractSessionFromWebView(url) != null) {
                                        manualError = null
                                    }
                                }
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                if (!captured && url != null && url.contains("music.youtube.com")) {
                                    tryCaptureFromWebView(view, url, showMissingIfAbsent = false, allowRetry = true)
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

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("music_login_cancel_button"),
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Button(
                        onClick = { tryCaptureFromWebView(webViewRef, webViewRef?.url, showMissingIfAbsent = true) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("music_login_done_manual_button"),
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.music_auth_done_manual), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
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
                                    account.displayName ?: stringResource(R.string.nav_music)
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
