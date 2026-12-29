/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.viewers

/**
 * Pemutar video & audio internal ala TeleDrive berbasis Media3 ExoPlayer + MediaSession + PiP: selalu mulai di portrait dulu (auto-fill buat video vertikal, tombol rotasi fullscreen buat video horizontal), gestur double-tap -10/+10 dtk ber-ripple, geser brightness/volume ber-HUD pill, scrub horizontal lepas-baru-seek, long-press 2x speed, lock layar, pilih speed/audio/subtitle (+ SAF lokal), auto-save resume posisi tiap 5 dtk, dan opsi aplikasi eksternal cuma lewat menu ⋮ atau layar error codec.
 */

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.provider.OpenableColumns
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.BrightnessHigh
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.session.MediaSession
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.platform.MediaMimeHelper
import com.example.ui.Formatters
import com.example.ui.theme.MonoNumericStyle
import kotlinx.coroutines.delay
import vaultline.model.FileItem
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@Composable
fun InAppMediaPlayer(
    file: FileItem,
    streamUrl: String,
    isAudioOnly: Boolean,
    isInPipMode: Boolean,
    onBack: () -> Unit,
    onSavePosition: (fileId: String, positionMs: Long, durationMs: Long) -> Unit,
    onOpenExternal: () -> Unit,
    onRequestPip: () -> Unit,
    onShowDetails: () -> Unit,
    onPlayerHandleCreated: (ExoPlayer) -> Unit = {},
    onPlayerDisposed: () -> Unit = {},
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val baseContext = remember(context, activity) { activity ?: context }
    val view = LocalView.current
    val audioManager = remember(baseContext) { baseContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val maxVolume = remember(audioManager) { (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1) }

    val mimeType = remember(file.name, file.mimeType) { MediaMimeHelper.resolveMime(file.name, file.mimeType) }

    var rules by remember(file.id) { mutableStateOf(MediaPlayerLogic.initialRules(0, 0)) }
    var userPickedAspect by remember(file.id) { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showSubtitleDialog by remember { mutableStateOf(false) }
    var externalSubtitleUri by remember { mutableStateOf<Uri?>(null) }
    var externalSubtitleLabel by remember { mutableStateOf<String?>(null) }

    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var currentPosMs by remember { mutableLongStateOf(file.viewPositionMs.coerceAtLeast(0L)) }
    var bufferedPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(file.viewDurationMs.coerceAtLeast(0L)) }
    var videoWidth by remember { mutableIntStateOf(0) }
    var videoHeight by remember { mutableIntStateOf(0) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var audioTracks by remember { mutableStateOf<List<PlayerTrackOption>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<PlayerTrackOption>>(emptyList()) }

    // Gesture HUD state
    var doubleTapBadge by remember { mutableStateOf<Pair<Boolean, Long>?>(null) } // isForward to tick
    var isSpeedBoostActive by remember { mutableStateOf(false) }
    var hudMode by remember { mutableStateOf<String?>(null) } // "brightness", "volume", "seek"
    var hudValue by remember { mutableFloatStateOf(0f) }
    var scrubTargetMs by remember { mutableLongStateOf(0L) }
    var scrubDeltaMs by remember { mutableLongStateOf(0L) }
    var boxSize by remember { mutableStateOf(IntSize(1, 1)) }
    var brightnessFraction by remember {
        val currentAttr = activity?.window?.attributes?.screenBrightness ?: -1f
        mutableFloatStateOf(if (currentAttr in 0f..1f) currentAttr else 0.6f)
    }
    var volumeFraction by remember {
        val cur = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: (maxVolume / 2)
        mutableFloatStateOf(cur.toFloat() / maxVolume.toFloat())
    }

    var preferSoftwareDecoder by remember(streamUrl) { mutableStateOf(false) }

    val playerInitResult = remember(streamUrl, preferSoftwareDecoder) {
        runCatching {
            val renderersFactory = DefaultRenderersFactory(baseContext)
                .setEnableDecoderFallback(true)
                .setExtensionRendererMode(
                    if (preferSoftwareDecoder) DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
                    else DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON,
                )
            val trackSelector = DefaultTrackSelector(baseContext).apply {
                setParameters(
                    buildUponParameters()
                        .setAllowAudioMixedMimeTypeAdaptiveness(true)
                        .setAllowVideoMixedMimeTypeAdaptiveness(true)
                        .setExceedVideoConstraintsIfNecessary(true)
                        .setAllowInvalidateSelectionsOnRendererCapabilitiesChange(true),
                )
            }
            val httpFactory = DefaultHttpDataSource.Factory()
                .setConnectTimeoutMs(30_000)
                .setReadTimeoutMs(30_000)
                .setAllowCrossProtocolRedirects(true)
            val extractorsFactory = DefaultExtractorsFactory()
                .setConstantBitrateSeekingEnabled(true)
                .setConstantBitrateSeekingAlwaysEnabled(true)
            val mediaSourceFactory = DefaultMediaSourceFactory(httpFactory, extractorsFactory)
            val loadControl = DefaultLoadControl.Builder()
                .setBufferDurationsMs(15_000, 60_000, 1_500, 3_000)
                .build()

            ExoPlayer.Builder(baseContext, renderersFactory)
                .setTrackSelector(trackSelector)
                .setMediaSourceFactory(mediaSourceFactory)
                .setLoadControl(loadControl)
                .build().apply {
                    // Let Media3 sniff the actual container bytes for progressive streams instead of forcing extension MIME.
                    val mediaItem = MediaItem.Builder()
                        .setUri(streamUrl)
                        .setMediaId(file.id)
                        .build()
                    setMediaItem(mediaItem)
                    val resumeAt = currentPosMs.takeIf { preferSoftwareDecoder && it > 1500L } ?: file.viewPositionMs
                    if (resumeAt > 1500L) {
                        seekTo(resumeAt)
                    }
                    playWhenReady = true
                    prepare()
                }
        }
    }
    val player = playerInitResult.getOrNull()
    LaunchedEffect(playerInitResult) {
        playerInitResult.exceptionOrNull()?.let { err ->
            playbackError = err.localizedMessage ?: err.javaClass.simpleName
            isBuffering = false
        }
    }

    val mediaSession = remember(player) {
        player?.let { p ->
            runCatching {
                MediaSession.Builder(baseContext, p).setId("vaultline_${file.id.replace("-", "").take(12)}").build()
            }.getOrNull()
        }
    }

    // SAF local subtitle picker (.srt / .ass / .vtt)
    val subtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val p = player ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            externalSubtitleUri = uri
            externalSubtitleLabel = queryDisplayName(context, uri) ?: uri.lastPathSegment ?: "subtitle"
            val ext = externalSubtitleLabel.orEmpty().substringAfterLast('.', "").lowercase()
            val subMime = when (ext) {
                "vtt" -> MimeTypes.TEXT_VTT
                "ass", "ssa" -> MimeTypes.TEXT_SSA
                else -> MimeTypes.APPLICATION_SUBRIP
            }
            runCatching {
                val pos = p.currentPosition
                val wasPlaying = p.playWhenReady
                val subConfig = MediaItem.SubtitleConfiguration.Builder(uri)
                    .setMimeType(subMime)
                    .setLanguage("und")
                    .setLabel(externalSubtitleLabel)
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
                val updatedItem = MediaItem.Builder()
                    .setUri(streamUrl)
                    .setMediaId(file.id)
                    .setSubtitleConfigurations(listOf(subConfig))
                    .build()
                p.setMediaItem(updatedItem, pos)
                p.playWhenReady = wasPlaying
                p.prepare()
            }
        }
    }

    // Manage portrait-first orientation + toggle to landscape fullscreen cleanly.
    DisposableEffect(activity, rules.isLandscapeFullscreen) {
        if (activity != null) {
            activity.requestedOrientation = if (rules.isLandscapeFullscreen) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            val controller = WindowCompat.getInsetsController(activity.window, view)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (rules.isLandscapeFullscreen || !controlsVisible) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose { }
    }

    DisposableEffect(player, file.id) {
        val p = player
        if (p != null) {
            onPlayerHandleCreated(p)
        }
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) {
                    playbackError = null
                    durationMs = runCatching { p?.duration?.coerceAtLeast(0L) ?: 0L }.getOrDefault(0L)
                }
            }

            override fun onVideoSizeChanged(size: VideoSize) {
                if (size.width > 0 && size.height > 0) {
                    videoWidth = size.width
                    videoHeight = size.height
                    rules = MediaPlayerLogic.onVideoSizeKnown(rules, size.width, size.height, userPickedAspect)
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                audioTracks = extractTracks(tracks, C.TRACK_TYPE_AUDIO)
                subtitleTracks = extractTracks(tracks, C.TRACK_TYPE_TEXT)
            }

            override fun onPlayerError(error: PlaybackException) {
                val isCodecError = error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ||
                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED
                if (isCodecError && !preferSoftwareDecoder) {
                    preferSoftwareDecoder = true
                    isBuffering = true
                    playbackError = null
                } else {
                    playbackError = error.errorCodeName
                    isBuffering = false
                }
            }
        }
        if (p != null) {
            runCatching { p.addListener(listener) }
        }
        onDispose {
            if (p != null) {
                val savedPos = runCatching { p.currentPosition.coerceAtLeast(0L) }.getOrDefault(currentPosMs)
                val savedDur = runCatching { p.duration.coerceAtLeast(0L) }.getOrDefault(durationMs)
                if (savedPos > 0L) {
                    onSavePosition(file.id, savedPos, savedDur)
                }
                runCatching { p.removeListener(listener) }
                runCatching { mediaSession?.release() }
                runCatching { p.release() }
                onPlayerDisposed()
            } else {
                runCatching { mediaSession?.release() }
            }
            if (activity != null) {
                runCatching {
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    val controller = WindowCompat.getInsetsController(activity.window, view)
                    controller.show(WindowInsetsCompat.Type.systemBars())
                    val lp = activity.window.attributes
                    lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    activity.window.attributes = lp
                }
            }
        }
    }

    // Periodic UI position refresh + auto-save every 5 seconds.
    LaunchedEffect(player) {
        val p = player ?: return@LaunchedEffect
        var tick = 0
        while (true) {
            runCatching {
                currentPosMs = p.currentPosition.coerceAtLeast(0L)
                bufferedPosMs = p.bufferedPosition.coerceAtLeast(0L)
                if (p.duration > 0L) durationMs = p.duration
            }
            tick++
            if (tick % 10 == 0 && currentPosMs > 0L) {
                onSavePosition(file.id, currentPosMs, durationMs)
            }
            delay(500L)
        }
    }

    // Auto-hide controls after 3.5s while playing.
    LaunchedEffect(controlsVisible, isPlaying, interactionTick, rules.isLocked) {
        if (controlsVisible && isPlaying && !rules.isLocked && hudMode == null) {
            delay(3500L)
            controlsVisible = false
            if (activity != null) {
                WindowCompat.getInsetsController(activity.window, view).hide(WindowInsetsCompat.Type.systemBars())
            }
        } else if (controlsVisible && !rules.isLandscapeFullscreen && activity != null) {
            WindowCompat.getInsetsController(activity.window, view).show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Hide double-tap badge smoothly.
    LaunchedEffect(doubleTapBadge) {
        if (doubleTapBadge != null) {
            delay(700L)
            doubleTapBadge = null
        }
    }

    // Back returns landscape -> portrait first before closing viewer.
    BackHandler {
        if (rules.isLandscapeFullscreen) {
            rules = rules.copy(isLandscapeFullscreen = false)
            controlsVisible = true
        } else {
            onBack()
        }
    }

    val resizeMode = when (rules.aspectMode) {
        VideoAspectMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        VideoAspectMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        VideoAspectMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        VideoAspectMode.RATIO_16_9 -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
    }

    val playButtonScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 1.08f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "play_btn_scale",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { boxSize = it }
            .testTag("in_app_media_player"),
    ) {
        if (isAudioOnly) {
            // Audio player surface with crisp artwork badge & metadata.
            Column(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = RoundedCornerShape(32.dp),
                    color = Color(0xFF1F2937),
                    modifier = Modifier.size(168.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.AudioFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(72.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = Formatters.formatBytes(file.sizeBytes),
                    style = MonoNumericStyle,
                    color = Color.White.copy(alpha = 0.7f),
                )
            }
        } else {
            val videoBoxModifier = if (!rules.isLandscapeFullscreen && !rules.isPortraitVideo && rules.aspectMode != VideoAspectMode.ZOOM) {
                Modifier.fillMaxWidth().aspectRatio(
                    if (videoWidth > 0 && videoHeight > 0) (videoWidth.toFloat() / videoHeight.toFloat()).coerceIn(0.6f, 2.4f) else 16f / 9f,
                ).align(Alignment.Center)
            } else {
                Modifier.fillMaxSize()
            }
            if (player != null) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(activity ?: ctx).apply {
                            useController = false
                            setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                            this.resizeMode = resizeMode
                            this.player = player
                        }
                    },
                    update = { pv ->
                        pv.resizeMode = resizeMode
                        if (pv.player !== player) pv.player = player
                    },
                    modifier = videoBoxModifier,
                )
            }
        }

        // Gesture layer (disabled when locked or in PiP).
        if (!isInPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(rules.isLocked, durationMs, rules.playbackSpeed) {
                        detectTapGestures(
                            onTap = {
                                if (!rules.isLocked) {
                                    controlsVisible = !controlsVisible
                                    interactionTick++
                                } else {
                                    controlsVisible = true
                                    interactionTick++
                                }
                            },
                            onDoubleTap = { offset ->
                                if (rules.isLocked) return@detectTapGestures
                                val p = player ?: return@detectTapGestures
                                val isForward = offset.x >= boxSize.width / 2f
                                val delta = if (isForward) 10_000L else -10_000L
                                val cur = runCatching { p.currentPosition }.getOrDefault(currentPosMs)
                                val next = MediaPlayerLogic.clampSeekPosition(cur, delta, durationMs)
                                runCatching { p.seekTo(next) }
                                currentPosMs = next
                                doubleTapBadge = isForward to System.currentTimeMillis()
                                interactionTick++
                            },
                            onLongPress = {
                                if (rules.isLocked) return@detectTapGestures
                                val p = player ?: return@detectTapGestures
                                isSpeedBoostActive = true
                                runCatching { p.playbackParameters = PlaybackParameters(2.0f) }
                            },
                            onPress = {
                                try {
                                    awaitRelease()
                                } finally {
                                    if (isSpeedBoostActive) {
                                        isSpeedBoostActive = false
                                        runCatching { player?.playbackParameters = PlaybackParameters(rules.playbackSpeed) }
                                    }
                                }
                            },
                        )
                    }
                    .then(
                        if (!rules.isLocked && !isAudioOnly) {
                            Modifier
                                .pointerInput(boxSize, maxVolume, activity) {
                                    var isLeftSide = true
                                    detectVerticalDragGestures(
                                        onDragStart = { start ->
                                            isLeftSide = start.x < boxSize.width / 2f
                                            hudMode = if (isLeftSide) "brightness" else "volume"
                                        },
                                        onDragEnd = { hudMode = null },
                                        onDragCancel = { hudMode = null },
                                        onVerticalDrag = { _, dragAmount ->
                                            val delta = -dragAmount / boxSize.height.coerceAtLeast(1).toFloat()
                                            if (isLeftSide) {
                                                brightnessFraction = (brightnessFraction + delta).coerceIn(0.02f, 1f)
                                                hudValue = brightnessFraction
                                                activity?.window?.let { win ->
                                                    val lp = win.attributes
                                                    lp.screenBrightness = brightnessFraction
                                                    win.attributes = lp
                                                }
                                            } else {
                                                volumeFraction = (volumeFraction + delta).coerceIn(0f, 1f)
                                                hudValue = volumeFraction
                                                audioManager?.setStreamVolume(
                                                    AudioManager.STREAM_MUSIC,
                                                    (volumeFraction * maxVolume).roundToInt().coerceIn(0, maxVolume),
                                                    0,
                                                )
                                            }
                                        },
                                    )
                                }
                                .pointerInput(durationMs, boxSize) {
                                    var startPos = 0L
                                    var totalDrag = 0f
                                    detectHorizontalDragGestures(
                                        onDragStart = {
                                            startPos = runCatching { player?.currentPosition ?: currentPosMs }.getOrDefault(currentPosMs)
                                            totalDrag = 0f
                                            scrubTargetMs = startPos
                                            scrubDeltaMs = 0L
                                            hudMode = "seek"
                                        },
                                        onDragCancel = { hudMode = null },
                                        onDragEnd = {
                                            if (durationMs > 0L) {
                                                runCatching { player?.seekTo(scrubTargetMs) }
                                                currentPosMs = scrubTargetMs
                                            }
                                            hudMode = null
                                            interactionTick++
                                        },
                                        onHorizontalDrag = { _, dragAmount ->
                                            totalDrag += dragAmount
                                            val ratio = totalDrag / boxSize.width.coerceAtLeast(1).toFloat()
                                            val delta = (ratio * 90_000L).toLong()
                                            scrubDeltaMs = delta
                                            scrubTargetMs = MediaPlayerLogic.clampSeekPosition(startPos, delta, durationMs)
                                        },
                                    )
                                }
                        } else Modifier,
                    ),
            )
        }

        // Buffering spinner
        if (isBuffering && playbackError == null && !isInPipMode) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 3.dp,
                modifier = Modifier.size(48.dp).align(Alignment.Center),
            )
        }

        // Double-tap curved ripple & -10s/+10s badge
        AnimatedVisibility(
            visible = doubleTapBadge != null,
            enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.8f),
            exit = fadeOut(tween(240)),
            modifier = Modifier
                .align(if (doubleTapBadge?.first == true) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(horizontal = 36.dp),
        ) {
            val isFwd = doubleTapBadge?.first == true
            Surface(
                color = Color.Black.copy(alpha = 0.65f),
                shape = RoundedCornerShape(28.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = if (isFwd) Icons.Outlined.FastForward else Icons.Outlined.FastRewind,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = if (isFwd) stringResource(R.string.player_seek_fwd_10) else stringResource(R.string.player_seek_back_10),
                        style = MonoNumericStyle.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                }
            }
        }

        // Long-press 2.0x Speed pill
        AnimatedVisibility(
            visible = isSpeedBoostActive && !isInPipMode,
            enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.9f),
            exit = fadeOut(tween(150)),
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp),
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = CircleShape,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Outlined.FastForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text(
                        text = stringResource(R.string.player_speed_boost_2x),
                        style = MonoNumericStyle.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                    )
                }
            }
        }

        // Swipe HUD pill (Brightness / Volume / Scrub seek)
        AnimatedVisibility(
            visible = hudMode != null && !isInPipMode,
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(18.dp),
            ) {
                when (hudMode) {
                    "brightness", "volume" -> Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = if (hudMode == "brightness") Icons.Outlined.BrightnessHigh else Icons.AutoMirrored.Outlined.VolumeUp,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "${(hudValue * 100f).roundToInt()}%",
                            style = MonoNumericStyle.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                        )
                    }
                    "seek" -> Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = MediaPlayerLogic.formatDurationMs(scrubTargetMs),
                            style = MaterialTheme.typography.titleMedium.merge(MonoNumericStyle),
                            color = Color.White,
                        )
                        Text(
                            text = MediaPlayerLogic.formatDeltaMs(scrubDeltaMs),
                            style = MonoNumericStyle,
                            color = Color.White.copy(alpha = 0.78f),
                        )
                    }
                }
            }
        }

        // Honest codec/stream error overlay with direct external player action
        if (playbackError != null && !isInPipMode) {
            Surface(
                color = Color.Black.copy(alpha = 0.85f),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.player_codec_error_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                    Text(
                        text = playbackError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.75f),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(onClick = onBack) {
                            Text(stringResource(R.string.action_close), color = Color.White)
                        }
                        Button(
                            onClick = onOpenExternal,
                            modifier = Modifier.testTag("player_error_external_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.player_open_external_vlc))
                        }
                    }
                }
            }
        }

        // Lock-only floating unlock chip
        if (rules.isLocked && controlsVisible && !isInPipMode) {
            Surface(
                color = Color.Black.copy(alpha = 0.65f),
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 20.dp)
                    .testTag("player_unlock_button"),
            ) {
                IconButton(onClick = {
                    rules = rules.copy(isLocked = false)
                    controlsVisible = true
                    interactionTick++
                }) {
                    Icon(Icons.Outlined.Lock, contentDescription = stringResource(R.string.player_unlock), tint = Color.White)
                }
            }
        }

        // Animated Top & Bottom overlay bars
        AnimatedVisibility(
            visible = controlsVisible && !rules.isLocked && !isInPipMode,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(220)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top gradient bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)))
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = {
                        if (rules.isLandscapeFullscreen) {
                            rules = rules.copy(isLandscapeFullscreen = false)
                        } else {
                            onBack()
                        }
                    }, modifier = Modifier.testTag("player_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Text(
                            text = file.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (videoWidth > 0 && videoHeight > 0) {
                            Text(
                                text = "${videoWidth}×${videoHeight} · ${Formatters.formatBytes(file.sizeBytes)}",
                                style = MonoNumericStyle,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                            )
                        }
                    }
                    IconButton(onClick = onRequestPip, modifier = Modifier.testTag("player_pip_button")) {
                        Icon(Icons.Outlined.PictureInPictureAlt, contentDescription = stringResource(R.string.player_pip), tint = Color.White)
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }, modifier = Modifier.testTag("player_more_menu")) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.cd_more_options), tint = Color.White)
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_info)) },
                                onClick = {
                                    menuExpanded = false
                                    onShowDetails()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.player_open_with_other)) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onOpenExternal()
                                },
                            )
                        }
                    }
                }

                // Center Play / Pause spring button
                if (playbackError == null) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.52f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(72.dp)
                            .graphicsLayer {
                                scaleX = playButtonScale
                                scaleY = playButtonScale
                            }
                            .clip(CircleShape)
                            .clickable {
                                val p = player ?: return@clickable
                                runCatching {
                                    if (p.isPlaying) p.pause() else p.play()
                                }
                                interactionTick++
                            }
                            .testTag("player_play_pause_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = stringResource(if (isPlaying) R.string.action_pause else R.string.action_resume),
                                tint = Color.White,
                                modifier = Modifier.size(40.dp),
                            )
                        }
                    }
                }

                // Bottom controls gradient bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    // Seek bar + tabular timestamps
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = MediaPlayerLogic.formatDurationMs(currentPosMs),
                            style = MonoNumericStyle,
                            color = Color.White,
                        )
                        Box(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
                            val dur = durationMs.coerceAtLeast(1L).toFloat()
                            val bufferedFrac = (bufferedPosMs.toFloat() / dur).coerceIn(0f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(bufferedFrac)
                                    .height(3.dp)
                                    .align(Alignment.CenterStart)
                                    .background(Color.White.copy(alpha = 0.35f), CircleShape),
                            )
                            Slider(
                                value = currentPosMs.coerceIn(0L, durationMs.coerceAtLeast(1L)).toFloat(),
                                onValueChange = { pos ->
                                    currentPosMs = pos.toLong()
                                    interactionTick++
                                },
                                onValueChangeFinished = {
                                    runCatching { player?.seekTo(currentPosMs) }
                                    interactionTick++
                                },
                                valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                                ),
                                modifier = Modifier.testTag("player_seek_slider"),
                            )
                        }
                        Text(
                            text = MediaPlayerLogic.formatDurationMs(durationMs),
                            style = MonoNumericStyle,
                            color = Color.White.copy(alpha = 0.82f),
                        )
                    }

                    // Action strip: Lock, Speed, Audio, Subtitle, Aspect, Loop, Fullscreen Landscape
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = {
                            rules = rules.copy(isLocked = true)
                            controlsVisible = true
                        }, modifier = Modifier.testTag("player_lock_button")) {
                            Icon(Icons.Outlined.LockOpen, contentDescription = stringResource(R.string.player_lock), tint = Color.White)
                        }
                        IconButton(onClick = { showSpeedDialog = true }, modifier = Modifier.testTag("player_speed_button")) {
                            Icon(Icons.Outlined.Speed, contentDescription = stringResource(R.string.player_speed), tint = Color.White)
                        }
                        if (!isAudioOnly) {
                            IconButton(onClick = { showAudioDialog = true }, modifier = Modifier.testTag("player_audio_track_button")) {
                                Icon(Icons.Outlined.Audiotrack, contentDescription = stringResource(R.string.player_audio_track), tint = Color.White)
                            }
                            IconButton(onClick = { showSubtitleDialog = true }, modifier = Modifier.testTag("player_subtitle_button")) {
                                Icon(
                                    Icons.Outlined.ClosedCaption,
                                    contentDescription = stringResource(R.string.player_subtitles),
                                    tint = if (externalSubtitleUri != null || subtitleTracks.any { it.isSelected }) MaterialTheme.colorScheme.primary else Color.White,
                                )
                            }
                            IconButton(onClick = {
                                userPickedAspect = true
                                rules = rules.copy(aspectMode = MediaPlayerLogic.cycleAspectMode(rules.aspectMode))
                                interactionTick++
                            }, modifier = Modifier.testTag("player_aspect_button")) {
                                Icon(Icons.Outlined.AspectRatio, contentDescription = stringResource(R.string.player_aspect_ratio), tint = Color.White)
                            }
                        }
                        IconButton(onClick = {
                            val nextLoop = !rules.isLooping
                            rules = rules.copy(isLooping = nextLoop)
                            runCatching {
                                player?.repeatMode = if (nextLoop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                            }
                            interactionTick++
                        }, modifier = Modifier.testTag("player_loop_button")) {
                            Icon(
                                if (rules.isLooping) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat,
                                contentDescription = stringResource(R.string.player_loop),
                                tint = if (rules.isLooping) MaterialTheme.colorScheme.primary else Color.White,
                            )
                        }
                        if (!isAudioOnly) {
                            IconButton(onClick = {
                                rules = MediaPlayerLogic.toggleLandscapeFullscreen(rules)
                                interactionTick++
                            }, modifier = Modifier.testTag("player_fullscreen_toggle")) {
                                Icon(
                                    if (rules.isLandscapeFullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                                    contentDescription = stringResource(R.string.player_fullscreen_landscape),
                                    tint = Color.White,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Speed selector dialog
    if (showSpeedDialog) {
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            title = { Text(stringResource(R.string.player_speed)) },
            text = {
                Column {
                    MediaPlayerLogic.speedOptions.forEach { spd ->
                        val selected = rules.playbackSpeed == spd
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    rules = rules.copy(playbackSpeed = spd)
                                    runCatching { player?.playbackParameters = PlaybackParameters(spd) }
                                    showSpeedDialog = false
                                }
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("${spd}x", style = MonoNumericStyle)
                            if (selected) Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSpeedDialog = false }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }

    // Audio track selector dialog
    if (showAudioDialog) {
        AlertDialog(
            onDismissRequest = { showAudioDialog = false },
            title = { Text(stringResource(R.string.player_audio_track)) },
            text = {
                Column {
                    if (audioTracks.isEmpty()) {
                        Text(stringResource(R.string.player_no_extra_tracks))
                    } else {
                        audioTracks.forEach { opt ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        player?.let { p ->
                                            runCatching { applyTrackOverride(p, C.TRACK_TYPE_AUDIO, opt.groupIndex, opt.trackIndex) }
                                        }
                                        showAudioDialog = false
                                    }
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(opt.label)
                                if (opt.isSelected) Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAudioDialog = false }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }

    // Subtitle selector + local SAF loader dialog
    if (showSubtitleDialog) {
        AlertDialog(
            onDismissRequest = { showSubtitleDialog = false },
            title = { Text(stringResource(R.string.player_subtitles)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                player?.let { p ->
                                    runCatching {
                                        p.trackSelectionParameters = p.trackSelectionParameters
                                            .buildUpon()
                                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                            .build()
                                    }
                                }
                                showSubtitleDialog = false
                            }
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(stringResource(R.string.player_subtitles_off))
                    }
                    subtitleTracks.forEach { opt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    player?.let { p ->
                                        runCatching {
                                            p.trackSelectionParameters = p.trackSelectionParameters
                                                .buildUpon()
                                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                                .build()
                                            applyTrackOverride(p, C.TRACK_TYPE_TEXT, opt.groupIndex, opt.trackIndex)
                                        }
                                    }
                                    showSubtitleDialog = false
                                }
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(opt.label)
                            if (opt.isSelected) Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            showSubtitleDialog = false
                            subtitlePicker.launch(arrayOf("*/*"))
                        },
                        modifier = Modifier.fillMaxWidth().testTag("player_load_local_subtitle"),
                    ) {
                        Text(stringResource(R.string.player_load_local_subtitle))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSubtitleDialog = false }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }
}

private fun extractTracks(tracks: Tracks, trackType: Int): List<PlayerTrackOption> {
    val out = ArrayList<PlayerTrackOption>()
    tracks.groups.forEachIndexed { gIdx, group ->
        if (group.type == trackType) {
            for (tIdx in 0 until group.length) {
                val fmt = group.getTrackFormat(tIdx)
                val label = listOfNotNull(fmt.label, fmt.language?.uppercase(), fmt.sampleMimeType)
                    .firstOrNull { it.isNotBlank() } ?: "Track ${out.size + 1}"
                out.add(PlayerTrackOption(gIdx, tIdx, label, group.isTrackSelected(tIdx)))
            }
        }
    }
    return out
}

@OptIn(UnstableApi::class)
private fun applyTrackOverride(player: ExoPlayer, trackType: Int, groupIndex: Int, trackIndex: Int) {
    val groups = player.currentTracks.groups
    if (groupIndex !in groups.indices) return
    val targetGroup = groups[groupIndex]
    if (targetGroup.type != trackType) return
    val override = TrackSelectionOverride(targetGroup.mediaTrackGroup, listOf(trackIndex))
    player.trackSelectionParameters = player.trackSelectionParameters
        .buildUpon()
        .setOverrideForType(override)
        .build()
}

private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    }
}.getOrNull()
