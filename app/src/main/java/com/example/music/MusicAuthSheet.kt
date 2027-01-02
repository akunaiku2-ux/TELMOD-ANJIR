/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Sheet login WebView & pengelola multi-akun Google YouTube Music: bersihin token "; wv" & "Version/x.x" biar 2FA lancar, batasi navigasi cuma ke host resmi Google/YouTube HTTPS, dukung mode Tambah Akun baru (bersihin cookie WebView sementara tanpa ngehapus akun tersimpan!), daftar ganti akun satu ketukan, hapus akun per item, maupun keluar semua akun.
 */

import com.example.ui.theme.ExpressiveRadii
import com.example.ui.components.fluidCardShape
import com.example.ui.components.fluidControlShape
import com.example.ui.components.fluidGroupedShape
import com.example.ui.components.fluidSheetShape
import com.example.ui.components.fluidSheetTopRadius
import com.example.ui.components.fluidTagShape
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.PersonAddAlt
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.TextButton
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

private const val YTM_SWITCH_ACCOUNT_URL =
    "https://accounts.google.com/AccountChooser?service=youtube&continue=https%3A%2F%2Fmusic.youtube.com%2F"

private const val YTM_ADD_ACCOUNT_URL =
    "https://accounts.google.com/ServiceLogin?service=youtube&passive=false&prompt=select_account&continue=https%3A%2F%2Fmusic.youtube.com%2F"

private const val EXTRACT_YTCFG_JS =
    """(function(){try{var c=(window.ytcfg&&window.ytcfg.data_)||{};return JSON.stringify({ds:c.DATASYNC_ID||c.DELEGATED_SESSION_ID||'',vd:c.VISITOR_DATA||''});}catch(e){return '{}';}})();"""

private val WEBVIEW_VERSION_TOKEN = Regex("""\s+Version/\d+\.\d+""")

private fun isYtmHost(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val host = runCatching { Uri.parse(url).host?.lowercase() }.getOrNull() ?: return false
    return host == "music.youtube.com" || host == "www.music.youtube.com"
}

private fun isGoogleAccountHost(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val host = runCatching { Uri.parse(url).host?.lowercase() }.getOrNull() ?: return false
    return host == "accounts.google.com"
}

private val GOOGLE_CCTLD_REGEX =
    Regex("""^(?:[a-z0-9-]+\.)*google\.(?:[a-z]{2,3}|co\.[a-z]{2}|com\.[a-z]{2})$""")

private fun isAllowedAuthHost(rawHost: String?): Boolean {
    val host = rawHost?.lowercase()?.trimEnd('.') ?: return false
    return host == "youtube.com" ||
        host.endsWith(".youtube.com") ||
        host == "google.com" ||
        host.endsWith(".google.com") ||
        host == "gstatic.com" ||
        host.endsWith(".gstatic.com") ||
        host == "googleapis.com" ||
        host.endsWith(".googleapis.com") ||
        host == "googleusercontent.com" ||
        host.endsWith(".googleusercontent.com") ||
        GOOGLE_CCTLD_REGEX.matches(host)
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicLoginWebViewSheet(
    onDismiss: () -> Unit,
    onCapturedSession: (MusicAuthSession) -> Unit,
    authManager: MusicAuthManager,
    isAccountSwitch: Boolean = false,
    isAddAccount: Boolean = false,
) {
    // State sesi login di-key per mode: sheet yang sama bisa dibuka ulang buat switch/add
    // tanpa keluar komposisi, dan captured=true basi bakal ngeblokir capture berikutnya.
    var progress by remember(isAccountSwitch, isAddAccount) { mutableIntStateOf(0) }
    var captured by remember(isAccountSwitch, isAddAccount) { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var disposed by remember(isAccountSwitch, isAddAccount) { mutableStateOf(false) }
    var chooserDisplayed by remember(isAccountSwitch, isAddAccount) { mutableStateOf(!isAccountSwitch && !isAddAccount) }
    var cookiesReady by remember(isAddAccount) { mutableStateOf(!isAddAccount) }
    var manualError by remember(isAccountSwitch, isAddAccount) { mutableStateOf<String?>(null) }
    val missingMsg = stringResource(R.string.music_auth_manual_missing)
    val sslErrorMsg = stringResource(R.string.music_auth_ssl_error)
    val loadErrorMsg = stringResource(R.string.music_auth_load_error)

    LaunchedEffect(isAddAccount) {
        if (isAddAccount) {
            // Wipe only Chromium cookies so Google prompts for a brand-new account
            // while keeping all previously saved encrypted accounts intact.
            authManager.clearWebViewCookiesOnly()
            cookiesReady = true
        }
    }

    fun tryCaptureFromWebView(
        wv: WebView?,
        url: String?,
        showMissingIfAbsent: Boolean,
        allowRetry: Boolean = false,
    ) {
        if (captured || disposed) return
        val targetUrl = url ?: wv?.url ?: "https://music.youtube.com"
        CookieManager.getInstance().flush()
        if (wv != null && !disposed && isYtmHost(targetUrl)) {
            runCatching {
                wv.evaluateJavascript(EXTRACT_YTCFG_JS) { raw ->
                    if (captured || disposed) return@evaluateJavascript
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
                    if (sess != null && allowRetry && ds.isNullOrBlank() && vd.isNullOrBlank() && isYtmHost(targetUrl)) {
                        // Wait briefly once so window.ytcfg.data_ finishes hydrating on initial redirect.
                        wv.postDelayed({
                            if (!disposed && !captured) {
                                tryCaptureFromWebView(wv, wv.url ?: targetUrl, showMissingIfAbsent = false, allowRetry = false)
                            }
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
            }.onFailure {
                if (showMissingIfAbsent) manualError = missingMsg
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
        shape = RoundedCornerShape(topStart = fluidSheetTopRadius(), topEnd = fluidSheetTopRadius()),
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
                        text = stringResource(
                            if (isAddAccount) R.string.music_add_account_title else R.string.music_sign_in_ytm,
                        ),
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
                IconButton(
                    onClick = {
                        manualError = null
                        webViewRef?.reload()
                    },
                    modifier = Modifier.testTag("music_login_refresh_button"),
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.action_refresh))
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("music_login_close_button"),
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close))
                }
            }
            if (progress in 1..99 || !cookiesReady) {
                LinearProgressIndicator(
                    progress = { if (!cookiesReady) 0.1f else progress / 100f },
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                )
            }
            if (manualError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        text = manualError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            if (!cookiesReady) {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            } else {
                val startUrl = when {
                    isAddAccount -> YTM_ADD_ACCOUNT_URL
                    isAccountSwitch -> YTM_SWITCH_ACCOUNT_URL
                    else -> YTM_LOGIN_URL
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
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            @Suppress("DEPRECATION")
                            settings.allowFileAccessFromFileURLs = false
                            @Suppress("DEPRECATION")
                            settings.allowUniversalAccessFromFileURLs = false
                            @Suppress("DEPRECATION")
                            settings.saveFormData = false
                            settings.javaScriptCanOpenWindowsAutomatically = false
                            settings.setSupportMultipleWindows(false)
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            // Keep the device's real Chromium version while stripping WebView tokens so Google login/2FA behaves like mobile Chrome
                            settings.userAgentString = settings.userAgentString
                                .replace("; wv", "")
                                .replace(WEBVIEW_VERSION_TOKEN, "")
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    val u = request?.url ?: return true
                                    if (!u.scheme.equals("https", ignoreCase = true)) return true
                                    return !isAllowedAuthHost(u.host)
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    super.onPageStarted(view, url, favicon)
                                    if (!captured && !disposed && isYtmHost(url)) {
                                        CookieManager.getInstance().flush()
                                        if (chooserDisplayed && url != null && authManager.extractSessionFromWebView(url) != null) {
                                            manualError = null
                                        }
                                    }
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    if (captured || disposed || url == null) return
                                    if (!chooserDisplayed && isGoogleAccountHost(url)) {
                                        chooserDisplayed = true
                                        return
                                    }
                                    if (chooserDisplayed && isYtmHost(url)) {
                                        tryCaptureFromWebView(view, url, showMissingIfAbsent = false, allowRetry = true)
                                    }
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?,
                                ) {
                                    super.onReceivedError(view, request, error)
                                    // Error main-frame di halaman auth (accounts.google.com) wajar
                                    // muncul sekilas saat redirect; jangan tutupi dengan error permanen.
                                    if (request?.isForMainFrame == true && !disposed && !isGoogleAccountHost(request.url?.toString())) {
                                        manualError = loadErrorMsg
                                    }
                                }

                                override fun onReceivedSslError(
                                    view: WebView?,
                                    handler: SslErrorHandler?,
                                    error: SslError?,
                                ) {
                                    // Batalkan HANYA host auth resmi Google/YouTube; host asing
                                    // ditolak diam-diam tanpa pesan error menyesatkan.
                                    handler?.cancel()
                                    if (!disposed && isAllowedAuthHost(error?.url?.let { runCatching { Uri.parse(it).host }.getOrNull() })) {
                                        manualError = sslErrorMsg
                                    }
                                }

                                override fun onRenderProcessGone(
                                    view: WebView?,
                                    detail: RenderProcessGoneDetail?,
                                ): Boolean {
                                    webViewRef = null
                                    if (!disposed) {
                                        manualError = loadErrorMsg
                                    }
                                    return true
                                }
                            }
                            loadUrl(startUrl)
                            webViewRef = this
                        }
                    },
                    onRelease = { wv ->
                        disposed = true
                        webViewRef = null
                        runCatching { CookieManager.getInstance().flush() }
                        runCatching {
                            wv.stopLoading()
                            wv.destroy()
                        }
                    },
                )
            }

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
                        enabled = cookiesReady,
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

@Composable
private fun AccountAvatarBadge(
    avatarUrl: String?,
    displayName: String?,
    isSignedIn: Boolean,
    sizeDp: Dp = 44.dp,
    highlightBorder: Boolean = false,
) {
    val borderMod = if (highlightBorder) {
        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
    } else {
        Modifier
    }
    if (isSignedIn && !avatarUrl.isNullOrBlank()) {
        MusicArtwork(
            url = avatarUrl,
            contentDescription = displayName ?: stringResource(R.string.music_account_avatar_cd),
            modifier = Modifier
                .size(sizeDp)
                .clip(CircleShape)
                .then(borderMod),
            iconSize = sizeDp * 0.5f,
        )
    } else if (isSignedIn) {
        val initial = displayName?.trim()?.firstOrNull()?.uppercaseChar()?.toString()
        Box(
            modifier = Modifier
                .size(sizeDp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .then(borderMod),
            contentAlignment = Alignment.Center,
        ) {
            if (!initial.isNullOrBlank()) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            } else {
                Icon(
                    Icons.Outlined.AccountCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(sizeDp * 0.6f),
                )
            }
        }
    } else {
        Box(
            modifier = Modifier
                .size(sizeDp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.AccountCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(sizeDp * 0.62f),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicAccountSheet(
    account: MusicAccountState,
    savedAccounts: List<MusicSavedAccount> = emptyList(),
    onDismiss: () -> Unit,
    onOpenLogin: () -> Unit,
    onAddAccount: () -> Unit = onOpenLogin,
    onSwitchAccount: (String) -> Unit = {},
    onRemoveAccount: (String) -> Unit = {},
    onSignOut: () -> Unit,
    onSignOutAll: () -> Unit = onSignOut,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = fluidSheetTopRadius(), topEnd = fluidSheetTopRadius()),
        sheetMaxWidth = Dp.Unspecified,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.music_account_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            // Active Account Hero Card
            Surface(
                shape = fluidCardShape(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AccountAvatarBadge(
                        avatarUrl = account.avatarUrl,
                        displayName = account.displayName ?: account.handle,
                        isSignedIn = account.isSignedIn,
                        sizeDp = 50.dp,
                        highlightBorder = account.isSignedIn,
                    )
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
                                    contentDescription = stringResource(R.string.music_active_account),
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
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Multi-account saved list
            if (savedAccounts.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.music_saved_accounts),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, start = 2.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    savedAccounts.forEach { saved ->
                        Surface(
                            shape = fluidCardShape(),
                            color = if (saved.isActive) {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(fluidCardShape())
                                .clickable {
                                    if (!saved.isActive) {
                                        onSwitchAccount(saved.id)
                                        onDismiss()
                                    }
                                }
                                .testTag("music_saved_account_${saved.id}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AccountAvatarBadge(
                                    avatarUrl = saved.avatarUrl,
                                    displayName = saved.displayName,
                                    isSignedIn = true,
                                    sizeDp = 38.dp,
                                    highlightBorder = saved.isActive,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = saved.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (saved.isActive) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = saved.handle ?: if (saved.isActive) {
                                            stringResource(R.string.music_active_account)
                                        } else {
                                            stringResource(R.string.music_account_title)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (saved.isActive) {
                                    Icon(
                                        Icons.Outlined.CheckCircle,
                                        contentDescription = stringResource(R.string.music_active_account),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveAccount(saved.id) },
                                    modifier = Modifier.testTag("music_remove_account_${saved.id}"),
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = stringResource(R.string.music_remove_account),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (account.isSignedIn) {
                FilledTonalButton(
                    onClick = {
                        onDismiss()
                        onAddAccount()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("music_add_account_button"),
                ) {
                    Icon(Icons.Outlined.PersonAddAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.music_add_account))
                }
                OutlinedButton(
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
                if (savedAccounts.size > 1) {
                    TextButton(
                        onClick = {
                            onSignOutAll()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("music_sign_out_all_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.music_sign_out_all),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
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
