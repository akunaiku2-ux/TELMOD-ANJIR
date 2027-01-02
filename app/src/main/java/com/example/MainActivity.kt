/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example

/**
 * Shell utama FragmentActivity berbasis Compose edge-to-edge yang ngurusin BiometricPrompt, share intent, FLAG_SECURE, locale override EN/ID, file picker SAF, SnackbarHost root yang tetap nongol di atas NowPlayingSheet, sampai navigasi adaptif rail/docked bottom bar buat semua layar Vaultline.
 */

import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Rational
import android.view.WindowManager
import android.widget.Toast
import java.io.ByteArrayOutputStream
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import com.example.ui.theme.ExpressiveRadii
import com.example.ui.components.fluidTagShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.DisposableEffect
import androidx.media3.exoplayer.ExoPlayer
import com.example.music.DockedMusicMiniPlayer
import com.example.music.MusicScreen
import com.example.music.MusicViewModel
import com.example.music.NowPlayingSheet
import com.example.platform.MediaMimeHelper
import com.example.platform.MediaStoreSaver
import com.example.platform.StreamingService
import com.example.ui.ActiveViewer
import com.example.ui.AppDestination
import com.example.ui.BerkasMode
import com.example.ui.ChatFilter
import com.example.ui.UiEffect
import com.example.ui.VaultlineViewModel
import com.example.ui.components.DockedBottomNavBar
import com.example.ui.components.DockedNavItem
import com.example.ui.components.LocalDriveEngine
import com.example.ui.components.VaultFileIcons
import com.example.ui.components.VaultIcons
import com.example.ui.components.VaultlineLoadingIndicator
import com.example.ui.screens.MusicToolsScreen
import com.example.ui.theme.VaultlineExpressiveShapes
import com.example.ui.components.fluidControlShape
import com.example.ui.components.fluidDialogRadius
import com.example.ui.components.fluidExpressiveRadius
import com.example.ui.components.fluidBottomHairline
import com.example.ui.components.isAppleFluid
import com.example.ui.theme.LocalAppleFluidColors
import com.example.ui.viewers.InAppArchiveAndDocPreview
import com.example.ui.viewers.InAppImageViewer
import com.example.ui.viewers.InAppMediaPlayer
import com.example.ui.viewers.InAppPdfViewer
import com.example.ui.viewers.InAppTextViewer
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.ui.screens.AccountsManagerScreen
import com.example.ui.screens.AddDownloadDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BackupHubScreen
import com.example.ui.screens.BerkasScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.BotsScreen
import com.example.ui.screens.ChannelScannerSheet
import com.example.ui.screens.ChannelsScreen
import com.example.ui.screens.CleanerPermissionsScreen
import com.example.ui.screens.DiagnosticsAboutScreen
import com.example.ui.screens.EncryptionWizardScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ImporterScreen
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.screens.ProxiesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SharesScreen
import com.example.ui.screens.SyncInspectorScreen
import com.example.ui.screens.ToolsHubScreen
import com.example.ui.screens.TransfersScreen
import com.example.ui.screens.TrashAndPinsScreen
import com.example.ui.theme.VaultlineMotion
import com.example.ui.theme.VaultlineTheme
import com.example.ui.theme.DesignStyleStore
import vaultline.model.AccountSummary
import vaultline.model.ThemeMode
import vaultline.model.FileItem
import vaultline.model.JobState
import java.io.File
import java.util.Locale

private data class TopTabSpec(
    val dest: AppDestination,
    val labelRes: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
)

class MainActivity : FragmentActivity() {

    companion object {
        const val EXTRA_CHAT_PEER_KEY: String = "vaultline.chat.peer_key"
        const val EXTRA_CHAT_TOPIC_ID: String = "vaultline.chat.topic_id"
        const val EXTRA_CHAT_ACCOUNT_ID: String = "vaultline.chat.account_id"
    }
    private val pendingSharedUris = mutableStateOf<List<Uri>>(emptyList())
    private val pendingMagnet = mutableStateOf<String?>(null)
    // Stage 4: deep link notifikasi chat (account_id, peer_key, topic_id).
    private val pendingChatPeerKey = mutableStateOf<String?>(null)
    private val pendingChatTopicId = mutableStateOf<Int?>(null)
    private val pendingTorrentUri = mutableStateOf<Uri?>(null)
    private val isInPipModeState = mutableStateOf(false)
    @Volatile private var isVideoViewerActive: Boolean = false
    @Volatile private var activePlayerRef: ExoPlayer? = null
    @Volatile private var onForceCloseViewer: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Gaya desain dual (M3E vs Apple Fluid) dipersist di layer app, nol sentuhan modul core.
        DesignStyleStore.init(applicationContext)
        captureIncomingIntent(intent)
        val app = application as VaultlineApp
        app.accountManager.beforeSwitchHook = {
            withContext(Dispatchers.Main) {
                runCatching {
                    activePlayerRef?.stop()
                    activePlayerRef?.release()
                    activePlayerRef = null
                }
                isVideoViewerActive = false
                onForceCloseViewer?.invoke()
            }
        }

        setContent {
            val pendingChatPeer = pendingChatPeerKey.value
            val pendingChatTopic = pendingChatTopicId.value
            LaunchedEffect(pendingChatPeer, pendingChatTopic) {
                if (pendingChatPeer != null) {
                    // Ditangani VaultlineApp via parameter di bawah.
                }
            }
            val sharedUris = pendingSharedUris.value
            val incomingMagnet = pendingMagnet.value
            val incomingTorrentUri = pendingTorrentUri.value
            val isEngineReady by app.isEngineReady.collectAsStateWithLifecycle()
            val startupError by app.startupError.collectAsStateWithLifecycle()
            val activeEngine by app.engineFlow.collectAsStateWithLifecycle()
            val isLocked by app.isAppLockedFlow.collectAsStateWithLifecycle()
            val coroutineScope = rememberCoroutineScope()

            val currentEngine = if (isEngineReady) (activeEngine ?: app.engine) else null
            if (currentEngine == null) {
                VaultlineTheme(themeMode = ThemeMode.SYSTEM) {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
                            if (startupError != null) {
                                Text(
                                    text = startupError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                                Button(
                                    onClick = { app.retryStartup() },
                                    modifier = Modifier.testTag("startup_retry_button"),
                                ) {
                                    Text(stringResource(R.string.action_retry))
                                }
                            } else {
                                VaultlineLoadingIndicator()
                            }
                        }
                    }
                }
                return@setContent
            }

            val accounts by app.accounts.collectAsStateWithLifecycle()
            val activeAccount by app.activeAccount.collectAsStateWithLifecycle()

            key(currentEngine) {
                val vm: VaultlineViewModel = viewModel(
                    key = "vm_${activeAccount?.accountId ?: "default"}_${System.identityHashCode(currentEngine)}",
                    factory = VaultlineViewModel.Factory(currentEngine, File(this@MainActivity.filesDir, "vaultline-chat.db")),
                )
                val state by vm.state.collectAsStateWithLifecycle()

                LaunchedEffect(isEngineReady, currentEngine) {
                    if (isEngineReady) {
                        vm.refreshAll()
                        app.accountManager.refreshAccounts()
                    }
                }

                LaunchedEffect(state.authState.step, state.authState.userId) {
                    if (isEngineReady) {
                        app.accountManager.refreshAccounts()
                    }
                }

                LaunchedEffect(state.settings.flagSecureEnabled) {
                    if (state.settings.flagSecureEnabled) {
                        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }

                LaunchedEffect(incomingMagnet, incomingTorrentUri, isEngineReady) {
                    if (isEngineReady) {
                        if (!incomingMagnet.isNullOrBlank()) {
                            vm.stageIncomingMagnet(incomingMagnet)
                            pendingMagnet.value = null
                        } else if (incomingTorrentUri != null) {
                            val maxTorrentBytes = 16 * 1024 * 1024
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    val (name, _) = queryDisplayNameAndSize(this@MainActivity, incomingTorrentUri)
                                    val bytes = contentResolver.openInputStream(incomingTorrentUri)?.use { input ->
                                        readBoundedStream(input, maxTorrentBytes)
                                    }
                                    name to bytes
                                }
                            }
                            result.onSuccess { (name, bytes) ->
                                when {
                                    bytes == null -> vm.emitMessage(getString(R.string.msg_file_too_large, 16))
                                    bytes.isNotEmpty() -> vm.stageIncomingTorrent(name, bytes)
                                }
                            }.onFailure { err ->
                                vm.emitMessage("${getString(R.string.error_generic_prefix)} ${err.message.orEmpty()}")
                            }
                            pendingTorrentUri.value = null
                        }
                    }
                }

                LaunchedEffect(sharedUris, isEngineReady) {
                    if (isEngineReady && sharedUris.isNotEmpty()) {
                        for (uri in sharedUris) {
                            val (name, size) = queryDisplayNameAndSize(this@MainActivity, uri)
                            vm.enqueueUpload(uri.toString(), name, size)
                        }
                        vm.navigateTo(AppDestination.HOME, rootTab = true)
                        pendingSharedUris.value = emptyList()
                    }
                }

                val localizedConfig = remember(state.settings.languageTag, resources.configuration) {
                    val locale = if (state.settings.languageTag == "en") Locale.ENGLISH else Locale.forLanguageTag("id")
                    Configuration(resources.configuration).apply { setLocale(locale) }
                }
                val localizedContext = remember(localizedConfig) {
                    val resContext = createConfigurationContext(localizedConfig)
                    object : ContextWrapper(this@MainActivity) {
                        override fun getResources() = resContext.resources
                        override fun getAssets() = resContext.assets
                    }
                }

                CompositionLocalProvider(
                    LocalConfiguration provides localizedConfig,
                    LocalContext provides localizedContext,
                    LocalResources provides localizedContext.resources,
                    LocalActivityResultRegistryOwner provides this@MainActivity,
                    LocalOnBackPressedDispatcherOwner provides this@MainActivity,
                ) {
                    val designStyle by DesignStyleStore.style.collectAsStateWithLifecycle()
                    VaultlineTheme(
                        themeMode = state.settings.themeMode,
                        accentPalette = state.settings.accentPalette,
                        colorStyle = state.settings.colorStyle,
                        dynamicColor = state.settings.dynamicColor,
                        designStyle = designStyle,
                    ) {
                        if (isLocked && state.settings.biometricLockEnabled) {
                            LockedScreen(
                                onUnlock = {
                                    promptBiometric(
                                        activity = this@MainActivity,
                                        onSuccess = {
                                            app.isAppLocked = false
                                        },
                                        onUnavailable = {
                                            // Kredensial perangkat sudah tidak ada (dihapus setelah lock
                                            // diaktifkan): jangan kunci permanen, tapi matikan lock-nya
                                            // secara eksplisit agar tidak fail-open berulang.
                                            vm.updateSettings { it.copy(biometricLockEnabled = false) }
                                            app.isAppLocked = false
                                        },
                                    )
                                },
                            )
                        } else {
                            VaultlineRoot(
                                vm = vm,
                                activity = this@MainActivity,
                                accounts = accounts,
                                activeAccountId = activeAccount?.accountId,
                                isInPipMode = isInPipModeState.value,
                                onVideoActiveChanged = { isVideoViewerActive = it },
                                onPlayerHandleChanged = { activePlayerRef = it },
                                onRegisterForceClose = { onForceCloseViewer = it },
                                onRequestPip = { width, height -> tryEnterVideoPip(width, height) },
                                onAddAccount = { name ->
                                    coroutineScope.launch { app.addAccount(name) }
                                },
                                onSwitchAccount = { id ->
                                    coroutineScope.launch { app.switchAccount(id) }
                                },
                                onRemoveAccount = { id, deleteLocal ->
                                    coroutineScope.launch { app.removeAccount(id, deleteLocal) }
                                },
                                pendingChatPeerKey = pendingChatPeer,
                                pendingChatTopicId = pendingChatTopic,
                                onConsumeChatDeepLink = {
                                    pendingChatPeerKey.value = null
                                    pendingChatTopicId.value = null
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    // PiP is strictly manual — never auto-enter when leaving the app or opening media.
    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState.value = isInPictureInPictureMode
    }

    private fun tryEnterVideoPip(videoWidth: Int = 0, videoHeight: Int = 0) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isVideoViewerActive && !isInPictureInPictureMode) {
            runCatching {
                val safeRatio = if (videoWidth > 0 && videoHeight > 0) {
                    val raw = videoWidth.toFloat() / videoHeight.toFloat()
                    // Android PictureInPictureParams requires aspect ratio within [0.4184, 2.39]
                    val clamped = raw.coerceIn(0.42f, 2.38f)
                    val num = (clamped * 1000f).toInt().coerceAtLeast(1)
                    Rational(num, 1000)
                } else {
                    Rational(16, 9)
                }
                val builder = PictureInPictureParams.Builder()
                    .setAspectRatio(safeRatio)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    builder.setAutoEnterEnabled(false)
                }
                enterPictureInPictureMode(builder.build())
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureIncomingIntent(intent)
    }

    private fun captureIncomingIntent(intent: Intent?) {
        // Stage 4: deep link notifikasi chat.
        intent?.getStringExtra(EXTRA_CHAT_PEER_KEY)?.takeIf { it.isNotBlank() }?.let { peer ->
            pendingChatPeerKey.value = peer
            pendingChatTopicId.value = intent.getIntExtra(EXTRA_CHAT_TOPIC_ID, 0).takeIf { it > 0 }
        }
        val magnet = extractIncomingMagnet(intent)
        val torrent = extractIncomingTorrentUri(intent)
        val shared = extractSharedUris(intent)
        if (!magnet.isNullOrBlank()) pendingMagnet.value = magnet
        if (torrent != null) pendingTorrentUri.value = torrent
        if (shared.isNotEmpty()) pendingSharedUris.value = shared
    }

    private fun extractIncomingMagnet(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_VIEW) return null
        val uri = intent.data ?: return null
        return uri.toString().takeIf { it.startsWith("magnet:", ignoreCase = true) }
    }

    private fun extractIncomingTorrentUri(intent: Intent?): Uri? {
        if (intent?.action != Intent.ACTION_VIEW) return null
        val uri = intent.data ?: return null
        val mime = intent.type.orEmpty()
        val path = uri.path.orEmpty()
        return uri.takeIf {
            mime.equals("application/x-bittorrent", ignoreCase = true) ||
                path.endsWith(".torrent", ignoreCase = true)
        }
    }

    private fun extractSharedUris(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        val fromExtras = when (intent.action) {
            Intent.ACTION_SEND -> {
                val u = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                listOfNotNull(u)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
                }
            }
            else -> emptyList()
        }
        if (fromExtras.isNotEmpty()) return fromExtras
        val clip = intent.clipData ?: return emptyList()
        return buildList {
            for (i in 0 until clip.itemCount) {
                clip.getItemAt(i)?.uri?.let { add(it) }
            }
        }
    }
}

internal fun allowedBiometricAuthenticators(): Int =
    BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL

/** Keputusan murni: hanya BIOMETRIC_SUCCESS yang berarti ada autentikator yang bisa dipakai. */
internal fun biometricAvailable(canAuthenticateResult: Int): Boolean =
    canAuthenticateResult == BiometricManager.BIOMETRIC_SUCCESS

internal fun deviceBiometricAvailable(context: Context): Boolean =
    biometricAvailable(BiometricManager.from(context).canAuthenticate(allowedBiometricAuthenticators()))

/**
 * Fail-closed: bila tidak ada autentikator yang tersedia, onSuccess TIDAK dipanggil.
 * Pemanggil menangani onUnavailable secara eksplisit (mis. menonaktifkan lock) —
 * kunci aplikasi tidak boleh terbuka diam-diam hanya karena biometrik absen.
 */
private fun promptBiometric(activity: FragmentActivity, onSuccess: () -> Unit, onUnavailable: () -> Unit) {
    val bm = BiometricManager.from(activity)
    val allowed = allowedBiometricAuthenticators()
    if (!biometricAvailable(bm.canAuthenticate(allowed))) {
        Toast.makeText(activity, activity.getString(R.string.msg_biometric_unavailable), Toast.LENGTH_LONG).show()
        onUnavailable()
        return
    }
    val executor = ContextCompat.getMainExecutor(activity)
    val prompt = BiometricPrompt(
        activity,
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                    errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                ) {
                    Toast.makeText(activity, errString, Toast.LENGTH_SHORT).show()
                }
            }

            override fun onAuthenticationFailed() {
                Toast.makeText(activity, activity.getString(R.string.msg_biometric_failed), Toast.LENGTH_SHORT).show()
            }
        },
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(activity.getString(R.string.biometric_title))
        .setAllowedAuthenticators(allowed)
        .build()
    prompt.authenticate(info)
}

@Composable
private fun LockedScreen(onUnlock: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(VaultIcons.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
            Text(stringResource(R.string.biometric_title), style = MaterialTheme.typography.headlineSmall)
            Button(onClick = onUnlock, modifier = Modifier.testTag("biometric_unlock_button")) {
                Text(stringResource(R.string.biometric_unlock_button))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VaultlineRoot(
    vm: VaultlineViewModel,
    activity: FragmentActivity,
    accounts: List<AccountSummary>,
    activeAccountId: String?,
    isInPipMode: Boolean,
    onVideoActiveChanged: (Boolean) -> Unit,
    onPlayerHandleChanged: (ExoPlayer?) -> Unit,
    onRegisterForceClose: (() -> Unit) -> Unit,
    onRequestPip: (Int, Int) -> Unit,
    onAddAccount: (String) -> Unit,
    onSwitchAccount: (String) -> Unit,
    onRemoveAccount: (String, Boolean) -> Unit,
    pendingChatPeerKey: String? = null,
    pendingChatTopicId: Int? = null,
    onConsumeChatDeepLink: () -> Unit = {},
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val musicVm: MusicViewModel = viewModel(
        factory = ViewModelProvider.AndroidViewModelFactory.getInstance(activity.application),
    )
    val musicState by musicVm.state.collectAsStateWithLifecycle()
    // Stage 4: jembatan YTM <-> catatan suara + UnifiedPush + worker sync.
    val s4Context = LocalContext.current
    LaunchedEffect(musicVm) {
        com.example.chat.YtmVoiceFocus.attach(musicVm)
    }
    DisposableEffect(vm, s4Context) {
        vm.bindChatAppContext(s4Context)
        vm.bindChatDeepLinkNavigator { peer, topic ->
            vm.navigateTo(AppDestination.CHAT)
            vm.openChatPeerByKey(peer, topic)
        }
        com.example.chat.UnifiedPushBridgeHolder.handler = { endpoint, pub, auth ->
            vm.onChatPushEndpoint(endpoint, pub, auth)
        }
        com.example.chat.UnifiedPushBridgeHolder.failureHandler = { reason ->
            vm.onChatPushRegistrationFailed(reason)
        }
        com.example.chat.UnifiedPushBridgeHolder.unregisterHandler = {
            vm.onChatPushUnregistered()
        }
        com.example.chat.ChatSyncWorker.hook = {
            vm.runChatBackgroundSync()
        }
        // Stage 4: izin notifikasi (API 33+) + worker periodik adaptif.
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                s4Context,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) {
                (s4Context as? android.app.Activity)?.requestPermissions(
                    arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                    4801,
                )
            }
        }
        runCatching {
            val constraints = androidx.work.Constraints.Builder()
                .setRequiredNetworkType(androidx.work.NetworkType.CONNECTED)
                .build()
            val periodic = androidx.work.PeriodicWorkRequestBuilder<com.example.chat.ChatSyncWorkerImpl>(
                60,
                java.util.concurrent.TimeUnit.MINUTES,
            ).setConstraints(constraints).build()
            androidx.work.WorkManager.getInstance(s4Context).enqueueUniquePeriodicWork(
                "vaultline-chat-sync",
                androidx.work.ExistingPeriodicWorkPolicy.KEEP,
                periodic,
            )
        }
        onDispose {
            com.example.chat.UnifiedPushBridgeHolder.handler = null
            com.example.chat.UnifiedPushBridgeHolder.failureHandler = null
            com.example.chat.UnifiedPushBridgeHolder.unregisterHandler = null
            com.example.chat.ChatSyncWorker.hook = null
        }
    }
    LaunchedEffect(pendingChatPeerKey, pendingChatTopicId, state.authState.step) {
        val peer = pendingChatPeerKey
        if (peer != null && state.authState.step == vaultline.model.AuthStep.AUTHENTICATED) {
            vm.openChatDeepLink(peer, pendingChatTopicId ?: 0)
            onConsumeChatDeepLink()
        }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val thumbsDir = remember(vm.engine) { vm.thumbsDir() }

    LaunchedEffect(musicState.snackMessage) {
        val msg = musicState.snackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            musicVm.consumeSnackMessage()
        }
    }

    DisposableEffect(vm) {
        onRegisterForceClose { vm.closeActiveViewer() }
        onDispose {
            onVideoActiveChanged(false)
            onPlayerHandleChanged(null)
        }
    }

    var pendingDownloadItem by remember { mutableStateOf<FileItem?>(null) }
    var pickedBackupFolderUri by remember { mutableStateOf<String?>(null) }

    val dumpPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val target = withContext(Dispatchers.IO) { copyUriToTemp(activity, uri, "import_dump.sql") }
                if (target != null) vm.importDump(target)
                else vm.emitMessage(activity.getString(R.string.msg_backup_save_failed))
            }
        }
    }
    val uploadPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val (name, size) = queryDisplayNameAndSize(activity, uri)
            vm.enqueueUpload(uri.toString(), name, size)
        }
    }
    val downloadCreator = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val item = pendingDownloadItem
        pendingDownloadItem = null
        if (uri != null && item != null) {
            vm.enqueueDownload(item, uri.toString())
        }
    }
    val backupFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                activity.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            pickedBackupFolderUri = uri.toString()
        }
    }
    val errorPrefix = stringResource(R.string.error_generic_prefix)
    val noPlayerMsg = stringResource(R.string.msg_no_external_player)
    val exportLogsLabel = stringResource(R.string.action_export_logs)
    val copiedMsg = stringResource(R.string.msg_copied)
    val snapshotExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) {
            val temp = File(activity.cacheDir, "export_${System.currentTimeMillis()}.tdsnap")
            vm.exportSnapshotToFile(temp) { readyFile ->
                scope.launch {
                    val err = withContext(Dispatchers.IO) {
                        val res = runCatching {
                            val out = activity.contentResolver.openOutputStream(uri)
                                ?: error("Output stream unavailable")
                            out.use { dst -> readyFile.inputStream().use { it.copyTo(dst) } }
                        }
                        readyFile.delete()
                        res.exceptionOrNull()
                    }
                    if (err != null) {
                        vm.emitMessage("$errorPrefix ${err.message.orEmpty()}")
                    } else {
                        vm.emitMessageRes(R.string.msg_snapshot_exported)
                    }
                }
            }
        }
    }
    val snapshotImporter = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val temp = withContext(Dispatchers.IO) { copyUriToTemp(activity, uri, "import.tdsnap") }
                if (temp != null) vm.importSnapshot(temp)
                else vm.emitMessage(activity.getString(R.string.msg_backup_save_failed))
            }
        }
    }

    val previewLoadedMsg = stringResource(R.string.msg_preview_loaded)
    val previewUnavailableMsg = stringResource(R.string.msg_preview_unavailable)
    val savedToDeviceMsg = stringResource(R.string.msg_saved_to_device)
    val shareTitle = stringResource(R.string.action_share)
    val openExternalTitle = stringResource(R.string.player_open_with_other)

    val shareHashCopiedMsg = stringResource(R.string.shares_hash_copied_notice)
    val localizedContext = LocalContext.current
    val localizedResources = LocalResources.current

    LaunchedEffect(Unit) {
        vm.effects.collect { effect ->
            when (effect) {
                is UiEffect.Message -> snackbarHostState.showSnackbar(effect.text)
                is UiEffect.MessageRes -> {
                    val text = if (effect.args.isEmpty()) {
                        localizedResources.getString(effect.resId)
                    } else {
                        localizedResources.getString(effect.resId, *effect.args.toTypedArray())
                    }
                    snackbarHostState.showSnackbar(text)
                }
                is UiEffect.Error -> snackbarHostState.showSnackbar("$errorPrefix ${effect.text}")
                is UiEffect.ErrorRes -> {
                    val text = if (effect.args.isEmpty()) {
                        localizedResources.getString(effect.resId)
                    } else {
                        localizedResources.getString(effect.resId, *effect.args.toTypedArray())
                    }
                    snackbarHostState.showSnackbar("$errorPrefix $text")
                }
                is UiEffect.ImportVerdictFeedback -> {
                    val verdictRes = when (effect.verdict) {
                        vaultline.model.ImportVerdict.PASSED -> R.string.verdict_passed
                        vaultline.model.ImportVerdict.PASSED_WITH_WARNINGS -> R.string.verdict_warnings
                        vaultline.model.ImportVerdict.FAILED -> R.string.verdict_failed
                    }
                    val verdictText = localizedResources.getString(verdictRes)
                    snackbarHostState.showSnackbar(
                        localizedResources.getString(R.string.msg_import_verdict, verdictText, effect.filesImported),
                    )
                }
                is UiEffect.PreviewFeedback -> {
                    snackbarHostState.showSnackbar(if (effect.loaded) previewLoadedMsg else previewUnavailableMsg)
                }
                is UiEffect.OpenStream -> {
                    val streamName = Uri.parse(effect.url).lastPathSegment
                        ?.let { Uri.decode(it) }
                        ?.takeIf { it.isNotBlank() }
                        ?: "vaultline_stream"
                    StreamingService.start(activity, streamName)
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(Uri.parse(effect.url), effect.mimeType.ifBlank { "*/*" })
                    }
                    runCatching { activity.startActivity(Intent.createChooser(intent, openExternalTitle)) }
                        .onFailure { snackbarHostState.showSnackbar(noPlayerMsg) }
                }
                is UiEffect.ShareLogFile -> {
                    runCatching {
                        val contentUri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", effect.file)
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_STREAM, contentUri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        activity.startActivity(Intent.createChooser(shareIntent, exportLogsLabel))
                    }.onFailure { err ->
                        snackbarHostState.showSnackbar("$errorPrefix ${err.message.orEmpty()}")
                    }
                }
            }
        }
    }

    val activeTransfers = remember(state.transferJobs, state.downloadTasks, state.torrents) {
        state.transferJobs.count {
            it.state == JobState.RUNNING || it.state == JobState.QUEUED || it.state == JobState.PAUSED
        } + state.downloadTasks.count {
            it.state == vaultline.model.DownloadTaskState.DOWNLOADING ||
                it.state == vaultline.model.DownloadTaskState.PROBING ||
                it.state == vaultline.model.DownloadTaskState.QUEUED
        } + state.torrents.count {
            it.state == vaultline.model.DownloadTaskState.DOWNLOADING ||
                it.state == vaultline.model.DownloadTaskState.PROBING ||
                it.state == vaultline.model.DownloadTaskState.QUEUED
        }
    }
    val topLevelTabs = listOf(
        TopTabSpec(AppDestination.HOME, R.string.nav_home, VaultIcons.Home, VaultIcons.HomeActive),
        TopTabSpec(AppDestination.CHAT, R.string.nav_chat, VaultIcons.Chat, VaultIcons.ChatActive),
        TopTabSpec(AppDestination.FILES, R.string.nav_files, VaultIcons.Files, VaultIcons.FilesActive),
        TopTabSpec(AppDestination.MUSIC, R.string.nav_music, VaultIcons.Music, VaultIcons.MusicActive),
        TopTabSpec(AppDestination.TOOLS, R.string.nav_tools, VaultIcons.Tools, VaultIcons.ToolsActive),
    )
    val dockedNavItems = topLevelTabs.map { spec ->
        DockedNavItem(
            route = spec.dest,
            label = stringResource(spec.labelRes),
            icon = spec.icon,
            selectedIcon = spec.selectedIcon,
            testTag = "nav_${spec.dest.name.lowercase()}",
            badgeCount = if (spec.dest == AppDestination.HOME) activeTransfers else 0,
        )
    }
    val topOrder = remember { topLevelTabs.map { it.dest } }
    val isTopLevel = topOrder.contains(state.destination)
    // Stage 3 (S3-R17): dock 5-tab disembunyikan total di dalam ruang chat,
    // topik, dan thread komentar — diganti slim top YTM bar di bawah.
    val chatRoomOpen = state.destination == AppDestination.CHAT &&
        state.chatOpenPeerKey != null

    BackHandler(
        enabled = state.destination != AppDestination.HOME ||
            state.activeViewer != null ||
            state.selectedDetail != null ||
            state.pendingOpenChooser != null ||
            state.selectedIds.isNotEmpty() ||
            (state.destination == AppDestination.FILES && state.breadcrumbs.size > 1) ||
            (state.destination == AppDestination.CHAT && state.chatFilter != ChatFilter.ALL),
    ) {
        vm.navigateBack()
    }

    val topBarTitleRes = when (state.destination) {
        AppDestination.AUTH -> R.string.tool_auth
        AppDestination.IMPORTER -> R.string.tool_importer
        AppDestination.BOTS -> R.string.tool_bots
        AppDestination.CHANNELS -> R.string.tool_channels
        AppDestination.SHARES -> R.string.tool_shares
        AppDestination.SYNC -> R.string.tool_sync
        AppDestination.BACKUP -> R.string.tool_backup
        AppDestination.TRASH -> R.string.tool_trash
        AppDestination.CLEANER -> R.string.tool_cleaner
        AppDestination.PROXIES -> R.string.tool_proxies
        AppDestination.SETTINGS -> R.string.tool_settings
        AppDestination.DIAGNOSTICS -> R.string.tool_diagnostics
        AppDestination.NOTE_EDITOR -> R.string.note_editor_title
        AppDestination.ACCOUNTS -> R.string.nav_accounts
        AppDestination.ENCRYPTION -> R.string.nav_encryption
        AppDestination.MUSIC_TOOLS -> R.string.tool_music_hub
        AppDestination.CHAT -> R.string.nav_chat
        else -> null
    }

    val saveableStateHolder = rememberSaveableStateHolder()

    var railLayoutActive by remember { mutableStateOf(false) }

    CompositionLocalProvider(LocalDriveEngine provides vm.engine) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val useRail = maxWidth >= 600.dp || (maxWidth > maxHeight && maxHeight < 480.dp)
        LaunchedEffect(useRail) { railLayoutActive = useRail }

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useRail && isTopLevel && !chatRoomOpen) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (musicState.currentTrack != null && !musicState.isNowPlayingOpen) {
                            DockedMusicMiniPlayer(
                                state = musicState,
                                onExpand = { musicVm.setNowPlayingOpen(true) },
                                onTogglePlayPause = musicVm::togglePlayPause,
                                onSkipNext = musicVm::skipNext,
                                onSkipPrevious = musicVm::skipPrevious,
                                onClose = { musicVm.stopAndClearPlayback() },
                            )
                        }
                        DockedBottomNavBar(
                            items = dockedNavItems,
                            selected = state.destination,
                            onSelect = { vm.navigateTo(it, rootTab = true) },
                        )
                    }
                }
            },
            topBar = {
                if (chatRoomOpen && musicState.currentTrack != null && !musicState.isNowPlayingOpen) {
                    ChatRoomSlimMusicBar(
                        state = musicState,
                        onExpand = { musicVm.setNowPlayingOpen(true) },
                        onTogglePlayPause = musicVm::togglePlayPause,
                        onClose = { musicVm.stopAndClearPlayback() },
                    )
                } else if (!isTopLevel && topBarTitleRes != null) {
                    TopAppBar(
                        title = { Text(stringResource(topBarTitleRes)) },
                        // APPLE_FLUID: bar klasik groupedCard + hairline bawah;
                        // M3E tetap container background persis tanpa hairline.
                        modifier = if (isAppleFluid()) Modifier.fluidBottomHairline() else Modifier,
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = if (isAppleFluid()) {
                                LocalAppleFluidColors.current.groupedCard
                            } else {
                                MaterialTheme.colorScheme.background
                            },
                        ),
                        navigationIcon = {
                            IconButton(
                                onClick = { vm.navigateBack() },
                                modifier = Modifier.testTag("topbar_back_button"),
                            ) {
                                Icon(
                                    imageVector = VaultFileIcons.Back,
                                    contentDescription = stringResource(R.string.cd_back),
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        },
                    )
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding),
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    AnimatedVisibility(
                        visible = useRail && isTopLevel,
                        enter = slideInHorizontally(VaultlineMotion.intOffsetSpring) { -it } + fadeIn(),
                        exit = slideOutHorizontally { -it } + fadeOut(),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(84.dp)
                                .background(MaterialTheme.colorScheme.surfaceContainerLow),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .statusBarsPadding()
                                    .navigationBarsPadding()
                                    .padding(vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                topLevelTabs.forEach { spec ->
                                    val selected = state.destination == spec.dest
                                    val badgeCount = if (spec.dest == AppDestination.HOME) activeTransfers else 0
                                    val label = stringResource(spec.labelRes)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 64.dp, max = 88.dp)
                                            .semantics {
                                                this.role = Role.Tab
                                                this.selected = selected
                                                this.contentDescription = if (badgeCount > 0) "$label \u00b7 $badgeCount" else label
                                            }
                                            .clickable { vm.navigateTo(spec.dest, rootTab = true) }
                                            .testTag("rail_${spec.dest.name.lowercase()}"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(if (selected) 24.dp else 0.dp)
                                                    .height(2.dp)
                                                    .clip(fluidTagShape())
                                                    .background(MaterialTheme.colorScheme.primary),
                                            )
                                            Box(contentAlignment = Alignment.TopEnd) {
                                                Icon(
                                                    if (selected) spec.selectedIcon else spec.icon,
                                                    contentDescription = label,
                                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(22.dp),
                                                )
                                                if (badgeCount > 0) {
                                                    Box(
                                                        modifier = Modifier
                                                            .offset(x = 4.dp, y = (-2).dp)
                                                            .size(7.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.primary),
                                                    )
                                                }
                                            }
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.outlineVariant),
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        AnimatedContent(
                            targetState = state.destination,
                            transitionSpec = {
                                val fromIdx = topOrder.indexOf(initialState)
                                val toIdx = topOrder.indexOf(targetState)
                                when {
                                    fromIdx >= 0 && toIdx >= 0 -> {
                                        val dir = if (toIdx >= fromIdx) 1 else -1
                                        VaultlineMotion.tabTransition(dir)
                                    }
                                    fromIdx >= 0 && toIdx < 0 -> VaultlineMotion.detailPushTransition()
                                    fromIdx < 0 && toIdx >= 0 -> VaultlineMotion.detailPopTransition()
                                    else -> VaultlineMotion.tabTransition(1)
                                }
                            },
                            label = "screen_transition",
                        ) { destination ->
                            saveableStateHolder.SaveableStateProvider(key = destination.name) {
                                when (destination) {
                                AppDestination.HOME -> HomeScreen(
                                    state = state,
                                    isRefreshing = state.refreshingTab == AppDestination.HOME,
                                    onRefresh = vm::pullRefreshHome,
                                    onNavigate = { vm.navigateTo(it) },
                                    onOpenCategory = vm::navigateToFilesCategory,
                                    onPauseTransfer = vm::pauseJob,
                                    onResumeTransfer = vm::resumeJob,
                                    onCancelTransfer = vm::cancelJob,
                                    onRetryTransfer = vm::retryJob,
                                    onOpenAddDownload = { vm.setAddDownloadDialogVisible(true) },
                                    onPauseDownload = vm::pauseDownloadTask,
                                    onResumeDownload = vm::resumeDownloadTask,
                                    onCancelDownload = vm::cancelDownloadTask,
                                    onSetTorrentPriority = vm::setTorrentFilePriority,
                                    onPauseTorrent = vm::pauseTorrent,
                                    onResumeTorrent = vm::resumeTorrent,
                                    onCancelTorrent = vm::cancelTorrent,
                                    thumbsDir = thumbsDir,
                                    onOpenFile = { item ->
                                        vm.openFileSmart(item, state.recentFiles)
                                    },
                                )
                                AppDestination.CHAT -> ChatScreen(
                                    state = state,
                                    vm = vm,
                                    onChatFilterChanged = vm::setChatFilter,
                                    onUpdateSettings = vm::updateSettings,
                                    onNavigate = { vm.navigateTo(it) },
                                    onOpenBerkasFolder = {
                                        vm.setBerkasMode(BerkasMode.FOLDER)
                                        vm.navigateTo(AppDestination.FILES, rootTab = true)
                                    },
                                    accounts = accounts,
                                    activeAccountId = activeAccountId,
                                    onSwitchAccount = onSwitchAccount,
                                    onAddAccount = onAddAccount,
                                )
                                AppDestination.FILES,
                                AppDestination.GALLERY -> BerkasScreen(
                                    state = state,
                                    vm = vm,
                                    thumbsDir = thumbsDir,
                                    onPickUpload = { uploadPicker.launch(arrayOf("*/*")) },
                                    onDownload = { item ->
                                        pendingDownloadItem = item
                                        downloadCreator.launch(item.name)
                                    },
                                )
                                AppDestination.MUSIC -> MusicScreen(
                                    state = musicState,
                                    vm = musicVm,
                                )
                                AppDestination.TRANSFERS -> TransfersScreen(
                                    state = state,
                                    onPause = vm::pauseJob,
                                    onResume = vm::resumeJob,
                                    onCancel = vm::cancelJob,
                                    onRetry = vm::retryJob,
                                    onOpenAddDownload = { vm.setAddDownloadDialogVisible(true) },
                                    onPauseDownload = vm::pauseDownloadTask,
                                    onResumeDownload = vm::resumeDownloadTask,
                                    onCancelDownload = vm::cancelDownloadTask,
                                    onSetTorrentPriority = vm::setTorrentFilePriority,
                                    onPauseTorrent = vm::pauseTorrent,
                                    onResumeTorrent = vm::resumeTorrent,
                                    onCancelTorrent = vm::cancelTorrent,
                                    isRefreshing = state.refreshingTab == AppDestination.TRANSFERS,
                                    onRefresh = vm::pullRefreshTransfers,
                                )
                                AppDestination.TOOLS -> ToolsHubScreen(
                                    state = state,
                                    onNavigate = { vm.navigateTo(it) },
                                    musicCacheBytes = musicState.totalCacheBytes,
                                    musicSignedIn = musicState.account.isSignedIn,
                                )
                                AppDestination.AUTH -> AuthScreen(
                                    state = state,
                                    onSaveCredentials = vm::saveApiCredentials,
                                    onSendCode = vm::sendLoginCode,
                                    onResendCode = vm::resendLoginCode,
                                    onSubmitOtp = vm::submitOtp,
                                    onSubmit2fa = vm::submit2fa,
                                    onStartQr = vm::startQrLogin,
                                    onCancelQr = vm::cancelQrLogin,
                                    onFinishSetup = vm::finishAuthSetup,
                                    onLogout = vm::logout,
                                    onManageAccounts = { vm.navigateTo(AppDestination.ACCOUNTS) },
                                    onGoHome = { vm.navigateTo(AppDestination.HOME, rootTab = true) },
                                )
                                AppDestination.IMPORTER -> ImporterScreen(
                                    state = state,
                                    onConnectPostgres = vm::importFromPostgres,
                                    onPickDump = { dumpPicker.launch(arrayOf("*/*")) },
                                    onVerifySamples = vm::verifySamples,
                                    onBackfillSizes = vm::backfillPartSizes,
                                    onCopyNotice = { vm.emitMessage(copiedMsg) },
                                    onOpenChannels = { vm.navigateTo(AppDestination.CHANNELS) },
                                )
                                AppDestination.BOTS -> BotsScreen(
                                    state = state,
                                    onAddBot = vm::addBot,
                                    onRemoveBot = vm::removeBot,
                                    onApplyPreset = vm::applyBotPreset,
                                    onUpdateRate = vm::updateBotRate,
                                    onHealthCheck = vm::botHealthCheck,
                                )
                                AppDestination.CHANNELS -> ChannelsScreen(
                                    state = state,
                                    onCreateChannel = vm::createChannel,
                                    onSelectChannel = vm::selectChannel,
                                    onSetIndexChannel = vm::setIndexChannel,
                                    onToggleRollover = vm::toggleRollover,
                                    onOpenScanner = vm::openChannelScanner,
                                    onSyncChannels = vm::syncAccountChannels,
                                    onScanAllChannels = vm::scanAllChannels,
                                    onDismissAllReport = vm::dismissAllChannelsReport,
                                )
                                AppDestination.SHARES -> SharesScreen(
                                    state = state,
                                    onRevoke = vm::revokeShare,
                                    onCopyNotice = { vm.emitMessage(shareHashCopiedMsg) },
                                )
                                AppDestination.SYNC -> SyncInspectorScreen(
                                    state = state,
                                    onSyncNow = vm::syncNow,
                                    onExportSnapshot = { snapshotExporter.launch("vaultline.tdsnap") },
                                    onImportSnapshot = { snapshotImporter.launch(arrayOf("*/*")) },
                                )
                                AppDestination.BACKUP -> BackupHubScreen(
                                    state = state,
                                    pickedFolderUri = pickedBackupFolderUri,
                                    onConsumePickedFolder = { pickedBackupFolderUri = null },
                                    onPickFolder = { backupFolderPicker.launch(null) },
                                    onAddRule = vm::addBackupRule,
                                    onToggleRule = vm::toggleBackupRule,
                                    onDeleteRule = vm::deleteBackupRule,
                                    onRunNow = { vm.runBackupNow(activity.applicationContext) },
                                )
                                AppDestination.TRASH -> TrashAndPinsScreen(
                                    state = state,
                                    onRestore = vm::restoreItem,
                                    onPurge = vm::purgeItem,
                                    onCancelPurge = vm::cancelPurge,
                                    onUnpin = vm::toggleOfflinePin,
                                )
                                AppDestination.CLEANER -> CleanerPermissionsScreen(
                                    state = state,
                                    onClearCache = { cats -> vm.clearCache(cats, includePinned = false) },
                                    onClearAllCache = { vm.clearAllCache(includePinned = false) },
                                    onUpdateSettings = vm::updateSettings,
                                    onPushToggle = { enabled -> vm.setChatPushEnabled(activity, enabled) },
                                    onClearChatMediaCache = { vm.clearChatMediaCache() },
                                    onChatCacheStats = { vm.chatCacheStats() },
                                )
                                AppDestination.PROXIES -> ProxiesScreen(
                                    state = state,
                                    onUpsert = vm::upsertProxy,
                                    onDelete = vm::deleteProxy,
                                    onProbe = vm::probeProxy,
                                )
                                AppDestination.SETTINGS -> SettingsScreen(
                                    state = state,
                                    onUpdate = vm::updateSettings,
                                    onExportConfig = vm::exportEncryptedConfig,
                                    onImportConfig = vm::importEncryptedConfig,
                                )
                                AppDestination.DIAGNOSTICS -> DiagnosticsAboutScreen(
                                    state = state,
                                    onRunSelfCheck = vm::refreshDiagnostics,
                                    onExportLogs = { vm.exportRedactedLogs(File(activity.filesDir, "logs")) },
                                    onClearLogs = vm::clearLogs,
                                    onCopyNotice = { vm.emitMessage(copiedMsg) },
                                    onToggleTestDc = vm::setTestDcEnabled,
                                )
                                AppDestination.NOTE_EDITOR -> NoteEditorScreen(
                                    state = state,
                                    onDraftChange = vm::updateNoteDraft,
                                    onTogglePreview = vm::toggleNotePreview,
                                    onSave = vm::saveActiveNote,
                                    onConfirmDiscard = vm::confirmDiscardNoteAndBack,
                                    onDismissDiscard = vm::dismissNoteDiscardConfirm,
                                )
                                AppDestination.ACCOUNTS -> AccountsManagerScreen(
                                    accounts = accounts,
                                    activeAccountId = activeAccountId,
                                    onAddAccount = onAddAccount,
                                    onSwitchAccount = onSwitchAccount,
                                    onRemoveAccount = onRemoveAccount,
                                )
                                AppDestination.ENCRYPTION -> EncryptionWizardScreen(
                                    state = state,
                                    onCreateKey = vm::createEncryptionKey,
                                    onSetActiveKey = vm::setActiveEncryptionKey,
                                )
                                AppDestination.MUSIC_TOOLS -> MusicToolsScreen(
                                    musicState = musicState,
                                    musicVm = musicVm,
                                    onOpenMusicTab = { vm.navigateTo(AppDestination.MUSIC, rootTab = true) },
                                )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(36.dp)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Transparent,
                                            MaterialTheme.colorScheme.background.copy(alpha = 0.80f),
                                        ),
                                    ),
                                ),
                        )
                        if (useRail && !chatRoomOpen && musicState.currentTrack != null && !musicState.isNowPlayingOpen) {
                            DockedMusicMiniPlayer(
                                state = musicState,
                                onExpand = { musicVm.setNowPlayingOpen(true) },
                                onTogglePlayPause = musicVm::togglePlayPause,
                                onSkipNext = musicVm::skipNext,
                                onSkipPrevious = musicVm::skipPrevious,
                                onClose = { musicVm.stopAndClearPlayback() },
                                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (state.showAddDownloadDialog) {
        AddDownloadDialog(
            initialMagnet = state.pendingIncomingMagnet,
            initialTorrentName = state.pendingIncomingTorrentName,
            initialTorrentBytes = state.pendingIncomingTorrentBytes,
            onDismiss = { vm.setAddDownloadDialogVisible(false) },
            onStartHttp = vm::enqueueHttpDownload,
            onStartMagnet = vm::enqueueMagnet,
            onStartTorrentBytes = vm::enqueueTorrentBytes,
        )
    }

    state.scanChannelId?.let { chId ->
        ChannelScannerSheet(
            state = state,
            onDismiss = vm::closeChannelScanner,
            onScanNext = { vm.scanNextChannelPage(chId, scanFromNewest = false) },
            onScanNewest = { vm.scanNextChannelPage(chId, scanFromNewest = true) },
            onToggleCandidate = vm::toggleScanCandidate,
            onSetAllSelected = vm::setAllScanCandidatesSelected,
            onImportSelected = vm::importSelectedScannedGroups,
        )
    }

    state.pendingOpenChooser?.let { (item, contextImages) ->
        AlertDialog(
            onDismissRequest = vm::dismissOpenChooser,
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            shape = RoundedCornerShape(fluidDialogRadius()),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.open_chooser_title, item.name)) },
            confirmButton = {
                Button(
                    onClick = { vm.openFileInApp(item, contextImages) },
                    modifier = Modifier.testTag("chooser_open_in_app_button"),
                ) {
                    Text(stringResource(R.string.action_open_in_app))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        vm.dismissOpenChooser()
                        vm.openExternalStream(item)
                    },
                    modifier = Modifier.testTag("chooser_open_external_button"),
                ) {
                    Text(stringResource(R.string.player_open_with_other))
                }
            },
        )
    }

    val activeViewer = state.activeViewer
    LaunchedEffect(activeViewer) {
        if (activeViewer is ActiveViewer.Media) {
            musicVm.stopAndClearPlayback()
        }
        onVideoActiveChanged(activeViewer is ActiveViewer.Media && !activeViewer.isAudioOnly)
    }
    if (activeViewer != null) {
        AnimatedVisibility(
            visible = true,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            when (activeViewer) {
                is ActiveViewer.Media -> InAppMediaPlayer(
                    file = activeViewer.file,
                    streamUrl = activeViewer.streamUrl,
                    isAudioOnly = activeViewer.isAudioOnly,
                    isInPipMode = isInPipMode,
                    onBack = vm::closeActiveViewer,
                    onSavePosition = vm::saveViewPosition,
                    onOpenExternal = {
                        StreamingService.start(activity, activeViewer.file.name)
                        MediaStoreSaver.openExternalStreamUrl(
                            context = activity,
                            url = activeViewer.streamUrl,
                            mimeType = MediaMimeHelper.resolveMime(activeViewer.file.name, activeViewer.file.mimeType),
                            chooserTitle = openExternalTitle,
                        )
                    },
                    onRequestPip = onRequestPip,
                    engine = vm.engine,
                    onToggleBookmark = vm::toggleBookmark,
                    onToggleOfflinePin = vm::toggleOfflinePin,
                    onPlayerHandleCreated = onPlayerHandleChanged,
                    onPlayerDisposed = { onPlayerHandleChanged(null) },
                )
                is ActiveViewer.ImageGallery -> InAppImageViewer(
                    images = activeViewer.images,
                    initialIndex = activeViewer.initialIndex,
                    engine = vm.engine,
                    onBack = vm::closeActiveViewer,
                    onToggleBookmark = vm::toggleBookmark,
                    onToggleOfflinePin = vm::toggleOfflinePin,
                    onSaveToGallery = { item, localFile ->
                        scope.launch {
                            val mime = MediaMimeHelper.resolveMime(item.name, item.mimeType)
                            MediaStoreSaver.saveToGalleryOrDownloads(activity, localFile, item.name, mime)
                                .onSuccess { vm.emitMessage(savedToDeviceMsg) }
                                .onFailure { vm.emitMessage("$errorPrefix ${it.message.orEmpty()}") }
                        }
                    },
                    onShare = { item, localFile ->
                        MediaStoreSaver.shareFile(activity, localFile, MediaMimeHelper.resolveMime(item.name, item.mimeType), shareTitle)
                    },
                    onOpenExternal = { item, localFile ->
                        if (localFile != null && localFile.exists()) {
                            MediaStoreSaver.openExternalFile(activity, localFile, MediaMimeHelper.resolveMime(item.name, item.mimeType), openExternalTitle)
                        } else {
                            vm.openExternalStream(item)
                        }
                    },
                    onShowDetails = { /* Handled in-place inside InAppImageViewer */ },
                    onTrash = { item ->
                        vm.trashItem(item.id)
                        vm.closeActiveViewer()
                    },
                    onSetAsCover = vm::setCoverThumbnail,
                )
                is ActiveViewer.Pdf -> InAppPdfViewer(
                    file = activeViewer.file,
                    engine = vm.engine,
                    onBack = vm::closeActiveViewer,
                    onSaveToDownloads = { item, localFile ->
                        scope.launch {
                            MediaStoreSaver.saveToGalleryOrDownloads(activity, localFile, item.name, "application/pdf")
                                .onSuccess { vm.emitMessage(savedToDeviceMsg) }
                                .onFailure { vm.emitMessage("$errorPrefix ${it.message.orEmpty()}") }
                        }
                    },
                    onShare = { item, localFile ->
                        MediaStoreSaver.shareFile(activity, localFile, "application/pdf", shareTitle)
                    },
                    onOpenExternal = { item, localFile ->
                        if (localFile != null && localFile.exists()) {
                            MediaStoreSaver.openExternalFile(activity, localFile, "application/pdf", openExternalTitle)
                        } else {
                            vm.openExternalStream(item)
                        }
                    },
                    onShowDetails = { /* Handled in-place inside InAppPdfViewer */ },
                )
                is ActiveViewer.Text -> InAppTextViewer(
                    file = activeViewer.file,
                    engine = vm.engine,
                    onBack = vm::closeActiveViewer,
                    onSaveNote = vm::saveEditedTextDirect,
                    onSaveLocal = { name, content ->
                        scope.launch {
                            MediaStoreSaver.saveTextToDownloads(activity, name, content, MediaMimeHelper.resolveMime(name))
                                .onSuccess { vm.emitMessage(savedToDeviceMsg) }
                                .onFailure { vm.emitMessage("$errorPrefix ${it.message.orEmpty()}") }
                        }
                    },
                    onOpenExternal = { vm.openExternalStream(activeViewer.file) },
                    onNotify = vm::emitMessage,
                )
                is ActiveViewer.ArchiveDoc -> InAppArchiveAndDocPreview(
                    file = activeViewer.file,
                    engine = vm.engine,
                    onBack = vm::closeActiveViewer,
                    onDownload = { item ->
                        pendingDownloadItem = item
                        downloadCreator.launch(item.name)
                    },
                    onOpenExternal = { item, localFile ->
                        if (localFile != null && localFile.exists()) {
                            MediaStoreSaver.openExternalFile(activity, localFile, MediaMimeHelper.resolveMime(item.name, item.mimeType), openExternalTitle)
                        } else {
                            vm.openExternalStream(item)
                        }
                    },
                )
            }
        }
    }

    NowPlayingSheet(
        state = musicState,
        vm = musicVm,
    )

    val snackBottomPad = when {
        musicState.isNowPlayingOpen -> 16.dp
        !railLayoutActive && isTopLevel && musicState.currentTrack != null -> 152.dp
        !railLayoutActive && isTopLevel -> 92.dp
        else -> 16.dp
    }
    Box(modifier = Modifier.fillMaxSize()) {
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = snackBottomPad),
        ) { data ->
            Snackbar(
                snackbarData = data,
                // APPLE_FLUID: kotak satin 12.dp; M3E tetap 14.dp persis.
                shape = if (isAppleFluid()) fluidControlShape() else RoundedCornerShape(14.dp),
                containerColor = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            )
        }
    }
    }
}

private fun queryDisplayNameAndSize(context: Context, uri: Uri): Pair<String, Long> {
    var name = "upload.bin"
    var size = 0L
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
            if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
        }
    }
    return name to size
}

private fun copyUriToTemp(context: Context, uri: Uri, filename: String): File? = runCatching {
    val outFile = File(context.cacheDir, filename)
    val input = context.contentResolver.openInputStream(uri) ?: return null
    input.use { src ->
        outFile.outputStream().use { dst -> src.copyTo(dst) }
    }
    outFile
}.getOrNull()

private fun readBoundedStream(input: java.io.InputStream, maxBytes: Int): ByteArray? {
    val out = ByteArrayOutputStream()
    val buf = ByteArray(8192)
    var total = 0
    while (true) {
        val read = input.read(buf)
        if (read <= 0) break
        total += read
        if (total > maxBytes) return null
        out.write(buf, 0, read)
    }
    return out.toByteArray()
}

@Composable
private fun ChatRoomSlimMusicBar(
    state: com.example.music.MusicUiState,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onClose: () -> Unit,
) {
    val track = state.currentTrack ?: return
    val duration = track.durationMs.coerceAtLeast(1L)
    val fraction = (state.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().testTag("chat_room_slim_music_bar"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp, max = 72.dp)
                    .clickable(onClick = onExpand)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) {
                            Icons.Rounded.Pause
                        } else {
                            Icons.Rounded.PlayArrow
                        },
                        contentDescription = stringResource(
                            if (state.isPlaying) R.string.action_pause else R.string.action_resume,
                        ),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(2.dp)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}

