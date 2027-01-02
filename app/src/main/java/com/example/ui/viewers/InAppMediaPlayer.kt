/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.viewers

/**
 * Pemutar video & audio internal ala TeleDrive berbasis Media3 ExoPlayer + MediaSession + PiP: selalu mulai di portrait dulu (auto-fill buat video vertikal, tombol rotasi fullscreen buat video horizontal), gestur double-tap -10/+10 dtk ber-ripple, geser brightness/volume ber-HUD pill, scrub horizontal lepas-baru-seek, long-press 2x speed, lock layar, pilih speed/audio/subtitle (+ SAF lokal), auto-save resume posisi tiap 5 dtk, dan opsi aplikasi eksternal cuma lewat menu ⋮ atau layar error codec.
 */

import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.provider.OpenableColumns
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.example.platform.ThumbnailPipeline
import java.io.ByteArrayOutputStream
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import com.example.ui.components.GestureMath
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.BrightnessHigh
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.DialogProperties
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.Format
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
import androidx.media3.exoplayer.DecoderCounters
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.session.MediaSession
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.ui.Formatters
import com.example.ui.components.DiskThumbnail
import com.example.ui.components.ExtraFileProperty
import com.example.ui.components.FilePropertiesSheet
import com.example.ui.components.vaultCardShape
import com.example.ui.components.vaultControlShape
import com.example.ui.components.vaultSheetShape
import com.example.ui.theme.MediaPosterCanvas
import com.example.ui.theme.MonoNumericStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vaultline.engine.DriveEngine
import vaultline.model.FileCategory
import vaultline.model.FileItem
import kotlin.math.roundToInt
import androidx.media3.common.AudioAttributes as Media3AudioAttributes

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
    onRequestPip: (videoWidth: Int, videoHeight: Int) -> Unit,
    onShowDetails: () -> Unit = {},
    engine: DriveEngine? = null,
    onToggleBookmark: ((FileItem) -> Unit)? = null,
    onToggleOfflinePin: ((FileItem) -> Unit)? = null,
    onPlayerHandleCreated: (ExoPlayer) -> Unit = {},
    onPlayerDisposed: () -> Unit = {},
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val baseContext = remember(context, activity) { activity ?: context }
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiScope = rememberCoroutineScope()
    val audioManager = remember(baseContext) { baseContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val maxVolume = remember(audioManager) { (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1) }

    var rules by remember(file.id) { mutableStateOf(MediaPlayerLogic.initialRules(0, 0)) }
    var userPickedAspect by remember(file.id) { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showSubtitleDialog by remember { mutableStateOf(false) }
    var showEngineDialog by remember { mutableStateOf(false) }
    var showTechInfoDialog by remember { mutableStateOf(false) }
    var showPropertiesSheet by remember { mutableStateOf(false) }
    var externalSubtitleUri by remember(file.id) { mutableStateOf<Uri?>(null) }
    var externalSubtitleLabel by remember(file.id) { mutableStateOf<String?>(null) }

    var engineMode by remember(streamUrl, isAudioOnly) { mutableStateOf(VideoEngineMode.EXO_PLAYER) }
    var preferSoftwareDecoder by remember(streamUrl) { mutableStateOf(false) }
    var retryNonce by remember(streamUrl) { mutableIntStateOf(0) }
    var autoRetryCount by remember(streamUrl, engineMode) { mutableIntStateOf(0) }
    var techInfo by remember(file.id) { mutableStateOf(StreamTechInfo(engineMode = VideoEngineMode.EXO_PLAYER)) }

    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var currentPosMs by remember(file.id) { mutableLongStateOf(file.viewPositionMs.coerceAtLeast(0L)) }
    var bufferedPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember(file.id) { mutableLongStateOf(file.viewDurationMs.coerceAtLeast(0L)) }
    var videoWidth by remember(file.id) { mutableIntStateOf(0) }
    var videoHeight by remember(file.id) { mutableIntStateOf(0) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var audioTracks by remember { mutableStateOf<List<PlayerTrackOption>>(emptyList()) }
    var nativeAudioTracks by remember { mutableStateOf<List<NativeAudioTrackInfo>>(emptyList()) }
    var selectedNativeAudioIdx by remember { mutableIntStateOf(-1) }
    var subtitleTracks by remember { mutableStateOf<List<PlayerTrackOption>>(emptyList()) }

    // Gesture HUD state
    var doubleTapBadge by remember { mutableStateOf<Pair<Boolean, Long>?>(null) } // isForward to tick
    var isSpeedBoostActive by remember { mutableStateOf(false) }
    var hudMode by remember { mutableStateOf<String?>(null) } // "brightness", "volume", "seek"
    var hudValue by remember { mutableFloatStateOf(0f) }
    var scrubTargetMs by remember { mutableLongStateOf(0L) }
    var isScrubbing by remember { mutableStateOf(false) }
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

    val useNativeEngine = !isAudioOnly && engineMode == VideoEngineMode.VAULTLINE_NATIVE

    fun buildMediaItemWithSub(subUri: Uri?, subLabel: String?): MediaItem {
        val builder = MediaItem.Builder()
            .setUri(streamUrl)
            .setMediaId(file.id)
        if (subUri != null) {
            val ext = subLabel.orEmpty().substringAfterLast('.', "").lowercase()
            val subMime = when (ext) {
                "vtt" -> MimeTypes.TEXT_VTT
                "ass", "ssa" -> MimeTypes.TEXT_SSA
                else -> MimeTypes.APPLICATION_SUBRIP
            }
            val subConfig = MediaItem.SubtitleConfiguration.Builder(subUri)
                .setMimeType(subMime)
                .setLanguage("und")
                .setLabel(subLabel ?: "subtitle")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            builder.setSubtitleConfigurations(listOf(subConfig))
        }
        return builder.build()
    }

    val playerInitResult = remember(streamUrl, preferSoftwareDecoder, useNativeEngine, retryNonce) {
        if (useNativeEngine) {
            Result.success<ExoPlayer?>(null)
        } else {
            runCatching<ExoPlayer?> {
                val codecSelector = createPreferredCodecSelector(preferSoftwareDecoder)
                val renderersFactory = DefaultRenderersFactory(baseContext)
                    .setEnableDecoderFallback(true)
                    .setMediaCodecSelector(codecSelector)
                    .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)
                val trackSelector = DefaultTrackSelector(baseContext).apply {
                    setParameters(
                        buildUponParameters()
                            .clearVideoSizeConstraints()
                            .clearViewportSizeConstraints()
                            .setForceHighestSupportedBitrate(true)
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
                    .setBufferDurationsMs(15_000, 90_000, 1_500, 3_500)
                    .setBackBuffer(15_000, false)
                    .build()
                val audioAttrs = Media3AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(if (isAudioOnly) C.AUDIO_CONTENT_TYPE_MUSIC else C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build()

                ExoPlayer.Builder(baseContext, renderersFactory)
                    .setTrackSelector(trackSelector)
                    .setMediaSourceFactory(mediaSourceFactory)
                    .setLoadControl(loadControl)
                    .setAudioAttributes(audioAttrs, /* handleAudioFocus = */ true)
                    .setHandleAudioBecomingNoisy(true)
                    .build().apply {
                        setMediaItem(buildMediaItemWithSub(externalSubtitleUri, externalSubtitleLabel))
                        val resumeAt = currentPosMs.takeIf { it > 1500L } ?: file.viewPositionMs
                        if (resumeAt > 1500L) {
                            seekTo(resumeAt)
                        }
                        repeatMode = if (rules.isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                        playbackParameters = PlaybackParameters(rules.playbackSpeed)
                        playWhenReady = true
                        prepare()
                    }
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

    val setDurationMs: (Long) -> Unit = { durationMs = it }
    val setTechInfo: (StreamTechInfo) -> Unit = { techInfo = it }
    val setPlaying: (Boolean) -> Unit = { isPlaying = it }
    val setBuffering: (Boolean) -> Unit = { isBuffering = it }

    // Custom zero-dependency native MediaCodec engine instance
    val nativeEngine = remember(streamUrl, useNativeEngine, preferSoftwareDecoder, retryNonce) {
        if (!useNativeEngine) {
            null
        } else {
            val resumeAt = currentPosMs.takeIf { it > 1500L } ?: file.viewPositionMs
            VaultlineNativeVideoEngine(
                context = baseContext,
                streamUrl = streamUrl,
                initialPositionMs = resumeAt,
                preferSoftwareDecoder = preferSoftwareDecoder,
                listener = object : NativeVideoListener {
                    override fun onPrepared(
                        durationMs: Long,
                        techInfo: StreamTechInfo,
                        audioTracks: List<NativeAudioTrackInfo>,
                    ) {
                        val preparedDur = durationMs
                        val preparedTech = techInfo
                        uiScope.launch(Dispatchers.Main.immediate) {
                            if (preparedDur > 0L) setDurationMs(preparedDur)
                            bufferedPosMs = preparedDur
                            setTechInfo(preparedTech)
                            nativeAudioTracks = audioTracks
                            selectedNativeAudioIdx = audioTracks.firstOrNull()?.extractorTrackIndex ?: -1
                            playbackError = null
                        }
                    }

                    override fun onStateChanged(isPlaying: Boolean, isBuffering: Boolean) {
                        val playingNow = isPlaying
                        val bufferingNow = isBuffering
                        uiScope.launch(Dispatchers.Main.immediate) {
                            setPlaying(playingNow)
                            setBuffering(bufferingNow)
                        }
                    }

                    override fun onVideoSizeChanged(displayWidth: Int, displayHeight: Int, rawWidth: Int, rawHeight: Int, rotationDeg: Int) {
                        uiScope.launch(Dispatchers.Main.immediate) {
                            if (displayWidth > 0 && displayHeight > 0) {
                                videoWidth = displayWidth
                                videoHeight = displayHeight
                                rules = MediaPlayerLogic.onVideoSizeKnown(rules, displayWidth, displayHeight, userPickedAspect)
                            }
                        }
                    }

                    override fun onPositionUpdated(positionMs: Long, durationMs: Long) {
                        val updatedPos = positionMs
                        val updatedDur = durationMs
                        uiScope.launch(Dispatchers.Main.immediate) {
                            currentPosMs = updatedPos
                            if (updatedDur > 0L) setDurationMs(updatedDur)
                        }
                    }

                    override fun onTechInfoUpdated(techInfo: StreamTechInfo) {
                        val updatedTech = techInfo
                        uiScope.launch(Dispatchers.Main.immediate) {
                            setTechInfo(updatedTech)
                        }
                    }

                    override fun onCompleted() {
                        uiScope.launch(Dispatchers.Main.immediate) {
                            isPlaying = false
                            isBuffering = false
                        }
                    }

                    override fun onError(message: String, isCodecUnsupported: Boolean) {
                        uiScope.launch(Dispatchers.Main.immediate) {
                            playbackError = message
                            isBuffering = false
                            isPlaying = false
                        }
                    }
                },
            ).apply {
                setLooping(rules.isLooping)
                setSpeed(rules.playbackSpeed)
            }
        }
    }

    // SAF local subtitle picker (.srt / .ass / .vtt)
    val subtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            externalSubtitleUri = uri
            externalSubtitleLabel = queryDisplayName(context, uri) ?: uri.lastPathSegment ?: "subtitle"
            val p = player
            if (p != null) {
                runCatching {
                    val pos = p.currentPosition
                    val wasPlaying = p.playWhenReady
                    p.setMediaItem(buildMediaItemWithSub(uri, externalSubtitleLabel), pos)
                    p.playWhenReady = wasPlaying
                    p.prepare()
                }.onFailure { err ->
                    playbackError = err.localizedMessage ?: err.javaClass.simpleName
                }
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

    // Pause cleanly on background (unless Picture-in-Picture is active).
    DisposableEffect(lifecycleOwner, player, nativeEngine, isInPipMode) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && !isInPipMode) {
                runCatching { player?.pause() }
                runCatching { nativeEngine?.pause() }
                val savePos = runCatching {
                    if (useNativeEngine) nativeEngine?.currentPositionMs() ?: currentPosMs
                    else player?.currentPosition ?: currentPosMs
                }.getOrDefault(currentPosMs)
                if (savePos > 0L) onSavePosition(file.id, savePos, durationMs)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Wire native engine lifecycle & periodic position save
    DisposableEffect(nativeEngine, file.id) {
        val eng = nativeEngine
        if (eng != null) {
            techInfo = StreamTechInfo(engineMode = VideoEngineMode.VAULTLINE_NATIVE)
            eng.start()
        }
        onDispose {
            if (eng != null) {
                val savedPos = eng.currentPositionMs().coerceAtLeast(0L)
                val savedDur = eng.getDurationMs().coerceAtLeast(durationMs)
                if (savedPos > 0L) onSavePosition(file.id, savedPos, savedDur)
                eng.release()
            }
        }
    }

    DisposableEffect(player, file.id) {
        val p = player
        if (p != null) {
            techInfo = StreamTechInfo(engineMode = VideoEngineMode.EXO_PLAYER)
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
                    autoRetryCount = 0
                    durationMs = runCatching { p?.duration?.coerceAtLeast(0L) ?: 0L }.getOrDefault(0L)
                }
            }

            override fun onVideoSizeChanged(size: VideoSize) {
                if (size.width > 0 && size.height > 0) {
                    val (dispW, dispH) = MediaPlayerLogic.computeDisplayDimensions(
                        encodedWidth = size.width,
                        encodedHeight = size.height,
                        rotationDeg = 0,
                        pixelWidthHeightRatio = size.pixelWidthHeightRatio,
                    )
                    videoWidth = dispW
                    videoHeight = dispH
                    techInfo = techInfo.copy(width = dispW, height = dispH)
                    rules = MediaPlayerLogic.onVideoSizeKnown(rules, dispW, dispH, userPickedAspect)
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
                } else if (MediaPlayerLogic.shouldAutoRetryNetworkError(autoRetryCount, isCodecError)) {
                    val attempt = autoRetryCount
                    autoRetryCount = attempt + 1
                    isBuffering = true
                    playbackError = null
                    uiScope.launch {
                        delay(MediaPlayerLogic.retryBackoffMs(attempt))
                        retryNonce++
                    }
                } else {
                    playbackError = error.errorCodeName
                    isBuffering = false
                }
            }
        }
        val analyticsListener = object : AnalyticsListener {
            override fun onVideoDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long,
            ) {
                techInfo = techInfo.copy(
                    videoDecoderName = decoderName,
                    videoIsHardware = !MediaPlayerLogic.isSoftwareCodecName(decoderName),
                )
            }

            override fun onAudioDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long,
            ) {
                techInfo = techInfo.copy(audioDecoderName = decoderName)
            }

            override fun onVideoInputFormatChanged(
                eventTime: AnalyticsListener.EventTime,
                format: Format,
                decoderReuseEvaluation: DecoderReuseEvaluation?,
            ) {
                techInfo = techInfo.copy(
                    videoMime = format.sampleMimeType.orEmpty(),
                    fps = if (format.frameRate > 0f) format.frameRate else techInfo.fps,
                    videoBitrateBps = if (format.bitrate > 0) format.bitrate else techInfo.videoBitrateBps,
                    rotationDeg = format.rotationDegrees,
                )
            }

            override fun onAudioInputFormatChanged(
                eventTime: AnalyticsListener.EventTime,
                format: Format,
                decoderReuseEvaluation: DecoderReuseEvaluation?,
            ) {
                techInfo = techInfo.copy(
                    audioMime = format.sampleMimeType.orEmpty(),
                    audioChannels = if (format.channelCount > 0) format.channelCount else techInfo.audioChannels,
                    audioSampleRateHz = if (format.sampleRate > 0) format.sampleRate else techInfo.audioSampleRateHz,
                )
            }

            override fun onDroppedVideoFrames(
                eventTime: AnalyticsListener.EventTime,
                droppedFrames: Int,
                elapsedMs: Long,
            ) {
                // Keep listener lightweight; counters remain accessible via ExoPlayer internals.
            }

            override fun onVideoDisabled(
                eventTime: AnalyticsListener.EventTime,
                decoderCounters: DecoderCounters,
            ) { }
        }
        if (p != null) {
            runCatching {
                p.addListener(listener)
                p.addAnalyticsListener(analyticsListener)
            }
        }
        onDispose {
            if (p != null) {
                val savedPos = runCatching { p.currentPosition.coerceAtLeast(0L) }.getOrDefault(currentPosMs)
                val savedDur = runCatching { p.duration.coerceAtLeast(0L) }.getOrDefault(durationMs)
                if (savedPos > 0L) {
                    onSavePosition(file.id, savedPos, savedDur)
                }
                runCatching { p.removeAnalyticsListener(analyticsListener) }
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
    LaunchedEffect(player, nativeEngine) {
        var tick = 0
        while (true) {
            if (player != null) {
                runCatching {
                    if (!isScrubbing) currentPosMs = player.currentPosition.coerceAtLeast(0L)
                    bufferedPosMs = player.bufferedPosition.coerceAtLeast(0L)
                    if (player.duration > 0L) durationMs = player.duration
                }
            } else if (nativeEngine != null) {
                if (!isScrubbing) currentPosMs = nativeEngine.currentPositionMs().coerceAtLeast(0L)
                val d = nativeEngine.getDurationMs()
                if (d > 0L) durationMs = d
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
                    color = MediaPosterCanvas,
                    modifier = Modifier.size(188.dp),
                ) {
                    val thumbsDir = remember(engine) { engine?.thumbsCacheDir() }
                    DiskThumbnail(
                        fileId = file.id,
                        thumbsDir = thumbsDir,
                        category = FileCategory.AUDIO,
                        tint = MaterialTheme.colorScheme.primary,
                        iconSize = 72.dp,
                        targetPx = 512,
                        modifier = Modifier.fillMaxSize(),
                    )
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
            val naturalRatio = if (videoWidth > 0 && videoHeight > 0) {
                (videoWidth.toFloat() / videoHeight.toFloat()).coerceIn(0.35f, 3.5f)
            } else {
                16f / 9f
            }
            val videoBoxModifier = when (rules.aspectMode) {
                VideoAspectMode.FIT -> Modifier.aspectRatio(naturalRatio).align(Alignment.Center)
                VideoAspectMode.RATIO_16_9 -> Modifier.fillMaxWidth().aspectRatio(16f / 9f).align(Alignment.Center)
                VideoAspectMode.FILL -> Modifier.fillMaxSize()
                VideoAspectMode.ZOOM -> {
                    val boxRatio = if (boxSize.width > 0 && boxSize.height > 0) {
                        boxSize.width.toFloat() / boxSize.height.toFloat()
                    } else naturalRatio
                    val scaleFactor = if (naturalRatio > boxRatio) naturalRatio / boxRatio else boxRatio / naturalRatio
                    Modifier.aspectRatio(naturalRatio).align(Alignment.Center).graphicsLayer {
                        val s = scaleFactor.coerceIn(1f, 3f)
                        scaleX = s
                        scaleY = s
                    }
                }
            }
            var activeVideoSurface by remember(file.id) { mutableStateOf<SurfaceView?>(null) }
            var activePlayerView by remember(file.id) { mutableStateOf<PlayerView?>(null) }
            var thumbSavedForVideo by remember(file.id) { mutableStateOf(false) }

            LaunchedEffect(file.id, isAudioOnly, isPlaying, videoWidth, videoHeight, engine, activeVideoSurface, activePlayerView) {
                if (isAudioOnly || thumbSavedForVideo || !isPlaying || videoWidth <= 0 || videoHeight <= 0 || engine == null) return@LaunchedEffect
                if (ThumbnailPipeline.getCachedThumbFile(engine, file.id) != null) {
                    thumbSavedForVideo = true
                    return@LaunchedEffect
                }
                delay(650L)
                val targetSurface = activeVideoSurface ?: (activePlayerView?.videoSurfaceView as? SurfaceView) ?: return@LaunchedEffect
                if (!targetSurface.holder.surface.isValid || targetSurface.width <= 0 || targetSurface.height <= 0) return@LaunchedEffect
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val maxDim = ThumbnailPipeline.MAX_THUMB_DIM
                    val srcW = targetSurface.width
                    val srcH = targetSurface.height
                    val scale = (maxDim.toFloat() / maxOf(srcW, srcH).toFloat()).coerceAtMost(1f)
                    val dstW = (srcW * scale).roundToInt().coerceAtLeast(64)
                    val dstH = (srcH * scale).roundToInt().coerceAtLeast(64)
                    val bmp = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888)
                    val handler = Handler(Looper.getMainLooper())
                    runCatching {
                        PixelCopy.request(
                            targetSurface,
                            bmp,
                            { result ->
                                if (result == PixelCopy.SUCCESS) {
                                    uiScope.launch(Dispatchers.IO) {
                                        val baos = ByteArrayOutputStream()
                                        bmp.compress(Bitmap.CompressFormat.JPEG, 82, baos)
                                        val bytes = baos.toByteArray()
                                        bmp.recycle()
                                        if (bytes.size >= 128) {
                                            runCatching { ThumbnailPipeline.saveThumbBytes(engine, file.id, bytes) }
                                            thumbSavedForVideo = true
                                        }
                                    }
                                } else {
                                    bmp.recycle()
                                }
                            },
                            handler,
                        )
                    }.onFailure {
                        bmp.recycle()
                    }
                }
            }

            if (useNativeEngine && nativeEngine != null) {
                AndroidView(
                    factory = { ctx ->
                        SurfaceView(activity ?: ctx).apply {
                            keepScreenOn = isPlaying
                            activeVideoSurface = this
                            holder.addCallback(object : SurfaceHolder.Callback {
                                override fun surfaceCreated(holder: SurfaceHolder) {
                                    nativeEngine.attachSurface(holder.surface)
                                }

                                override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                                    nativeEngine.attachSurface(holder.surface)
                                }

                                override fun surfaceDestroyed(holder: SurfaceHolder) {
                                    nativeEngine.detachSurface()
                                }
                            })
                        }
                    },
                    update = { sv ->
                        sv.keepScreenOn = isPlaying
                        activeVideoSurface = sv
                    },
                    modifier = videoBoxModifier.testTag("native_video_surface"),
                )
            } else if (player != null) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(activity ?: ctx).apply {
                            useController = false
                            setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                            keepScreenOn = isPlaying
                            this.resizeMode = resizeMode
                            this.player = player
                            activePlayerView = this
                        }
                    },
                    update = { pv ->
                        pv.resizeMode = resizeMode
                        pv.keepScreenOn = isPlaying
                        if (pv.player !== player) pv.player = player
                        activePlayerView = pv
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
                    .pointerInput(rules.isLocked, durationMs, rules.playbackSpeed, player, nativeEngine) {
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
                                val isForward = offset.x >= boxSize.width / 2f
                                val delta = if (isForward) 10_000L else -10_000L
                                val cur = when {
                                    nativeEngine != null -> nativeEngine.currentPositionMs()
                                    player != null -> runCatching { player.currentPosition }.getOrDefault(currentPosMs)
                                    else -> return@detectTapGestures
                                }
                                val next = MediaPlayerLogic.clampSeekPosition(cur, delta, durationMs)
                                if (nativeEngine != null) nativeEngine.seekTo(next)
                                else runCatching { player?.seekTo(next) }
                                currentPosMs = next
                                doubleTapBadge = isForward to System.currentTimeMillis()
                                interactionTick++
                            },
                            onLongPress = {
                                if (rules.isLocked) return@detectTapGestures
                                if (nativeEngine == null && player == null) return@detectTapGestures
                                isSpeedBoostActive = true
                                if (nativeEngine != null) nativeEngine.setSpeed(2.0f)
                                else runCatching { player?.playbackParameters = PlaybackParameters(2.0f) }
                            },
                            onPress = {
                                try {
                                    awaitRelease()
                                } finally {
                                    if (isSpeedBoostActive) {
                                        isSpeedBoostActive = false
                                        if (nativeEngine != null) nativeEngine.setSpeed(rules.playbackSpeed)
                                        else runCatching { player?.playbackParameters = PlaybackParameters(rules.playbackSpeed) }
                                    }
                                }
                            },
                        )
                    }
                    .then(
                        if (!rules.isLocked && !isAudioOnly) {
                            Modifier
                                .pointerInput(boxSize, maxVolume, activity) {
                                    val edgeZonePx = GestureMath.SYSTEM_EDGE_CLEARANCE_DP * density
                                    var isLeftSide = true
                                    var blockedByEdge = false
                                    detectVerticalDragGestures(
                                        onDragStart = { start ->
                                            blockedByEdge = GestureMath.isInSystemEdgeZone(
                                                xPx = start.x,
                                                widthPx = size.width.toFloat(),
                                                edgeZonePx = edgeZonePx,
                                            )
                                            if (blockedByEdge) return@detectVerticalDragGestures
                                            isLeftSide = start.x < boxSize.width / 2f
                                            hudMode = if (isLeftSide) "brightness" else "volume"
                                        },
                                        onDragEnd = {
                                            blockedByEdge = false
                                            hudMode = null
                                        },
                                        onDragCancel = {
                                            blockedByEdge = false
                                            hudMode = null
                                        },
                                        onVerticalDrag = { _, dragAmount ->
                                            if (blockedByEdge) return@detectVerticalDragGestures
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
                                .pointerInput(durationMs, boxSize, player, nativeEngine) {
                                    if (durationMs <= 0L) return@pointerInput
                                    val edgeZonePx = GestureMath.SYSTEM_EDGE_CLEARANCE_DP * density
                                    var startPos = 0L
                                    var totalDrag = 0f
                                    var blockedByEdge = false
                                    detectHorizontalDragGestures(
                                        onDragStart = { start ->
                                            blockedByEdge = GestureMath.isInSystemEdgeZone(
                                                xPx = start.x,
                                                widthPx = size.width.toFloat(),
                                                edgeZonePx = edgeZonePx,
                                            )
                                            if (blockedByEdge) return@detectHorizontalDragGestures
                                            startPos = when {
                                                nativeEngine != null -> nativeEngine.currentPositionMs()
                                                player != null -> runCatching { player.currentPosition }.getOrDefault(currentPosMs)
                                                else -> currentPosMs
                                            }
                                            totalDrag = 0f
                                            scrubTargetMs = startPos
                                            scrubDeltaMs = 0L
                                            hudMode = "seek"
                                        },
                                        onDragCancel = {
                                            blockedByEdge = false
                                            hudMode = null
                                        },
                                        onDragEnd = {
                                            if (blockedByEdge) {
                                                blockedByEdge = false
                                                return@detectHorizontalDragGestures
                                            }
                                            if (durationMs > 0L) {
                                                if (nativeEngine != null) nativeEngine.seekTo(scrubTargetMs)
                                                else runCatching { player?.seekTo(scrubTargetMs) }
                                                currentPosMs = scrubTargetMs
                                            }
                                            hudMode = null
                                            interactionTick++
                                        },
                                        onHorizontalDrag = { _, dragAmount ->
                                            if (blockedByEdge) return@detectHorizontalDragGestures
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
                shape = vaultControlShape(),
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
                shape = vaultCardShape(),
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
                shape = vaultCardShape(),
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
                shape = vaultSheetShape(),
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            playbackError = null
                            isBuffering = true
                            autoRetryCount = 0
                            retryNonce++
                        }, modifier = Modifier.testTag("player_error_retry_button")) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_retry), color = Color.White)
                        }
                        if (!isAudioOnly) {
                            TextButton(onClick = {
                                playbackError = null
                                isBuffering = true
                                engineMode = if (engineMode == VideoEngineMode.EXO_PLAYER) {
                                    VideoEngineMode.VAULTLINE_NATIVE
                                } else {
                                    VideoEngineMode.EXO_PLAYER
                                }
                            }, modifier = Modifier.testTag("player_error_switch_engine")) {
                                Text(
                                    text = stringResource(
                                        if (engineMode == VideoEngineMode.EXO_PLAYER) R.string.player_try_native_engine
                                        else R.string.player_try_exo_engine,
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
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
                shape = vaultCardShape(),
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
                        val resMeta = buildString {
                            if (videoWidth > 0 && videoHeight > 0) append("${videoWidth}×${videoHeight}")
                            if (!isAudioOnly) {
                                val engineBadge = if (useNativeEngine) "NATIVE" else "EXO"
                                val hwBadge = when (techInfo.videoIsHardware) {
                                    true -> "HW"
                                    false -> "SW"
                                    null -> ""
                                }
                                if (isNotEmpty()) append(" · ")
                                append(engineBadge)
                                if (hwBadge.isNotEmpty()) append(" ").append(hwBadge)
                            }
                            if (isNotEmpty()) append(" · ")
                            append(Formatters.formatBytes(file.sizeBytes))
                        }
                        if (resMeta.isNotBlank()) {
                            Text(
                                text = resMeta,
                                style = MonoNumericStyle,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (!isAudioOnly) {
                        IconButton(
                            onClick = { onRequestPip(videoWidth, videoHeight) },
                            modifier = Modifier.testTag("player_pip_button"),
                        ) {
                            Icon(Icons.Outlined.PictureInPictureAlt, contentDescription = stringResource(R.string.player_pip), tint = Color.White)
                        }
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }, modifier = Modifier.testTag("player_more_menu")) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.cd_more_options), tint = Color.White)
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            if (!isAudioOnly) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.player_engine_title)) },
                                    leadingIcon = { Icon(Icons.Outlined.Tune, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        showEngineDialog = true
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.player_stream_info_title)) },
                                onClick = {
                                    menuExpanded = false
                                    showTechInfoDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_info)) },
                                onClick = {
                                    menuExpanded = false
                                    if (engine != null) {
                                        showPropertiesSheet = true
                                    } else {
                                        onShowDetails()
                                    }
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
                                if (nativeEngine != null) {
                                    if (nativeEngine.isPlayingNow()) nativeEngine.pause() else nativeEngine.play()
                                } else {
                                    val p = player ?: return@clickable
                                    runCatching {
                                        if (p.isPlaying) p.pause() else p.play()
                                    }
                                }
                                interactionTick++
                            }
                            .testTag("player_play_pause_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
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
                                    isScrubbing = true
                                    currentPosMs = pos.toLong()
                                    interactionTick++
                                },
                                onValueChangeFinished = {
                                    isScrubbing = false
                                    if (nativeEngine != null) nativeEngine.seekTo(currentPosMs)
                                    else runCatching { player?.seekTo(currentPosMs) }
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
                            Icon(com.example.ui.components.VaultIcons.Unlock, contentDescription = stringResource(R.string.player_lock), tint = Color.White)
                        }
                        IconButton(onClick = { showSpeedDialog = true }, modifier = Modifier.testTag("player_speed_button")) {
                            Icon(Icons.Outlined.Speed, contentDescription = stringResource(R.string.player_speed), tint = Color.White)
                        }
                        if (!isAudioOnly) {
                            IconButton(onClick = { showAudioDialog = true }, modifier = Modifier.testTag("player_audio_track_button")) {
                                Icon(Icons.Outlined.Audiotrack, contentDescription = stringResource(R.string.player_audio_track), tint = Color.White)
                            }
                            if (!useNativeEngine) {
                                IconButton(onClick = { showSubtitleDialog = true }, modifier = Modifier.testTag("player_subtitle_button")) {
                                    Icon(
                                        Icons.Outlined.ClosedCaption,
                                        contentDescription = stringResource(R.string.player_subtitles),
                                        tint = if (externalSubtitleUri != null || subtitleTracks.any { it.isSelected }) MaterialTheme.colorScheme.primary else Color.White,
                                    )
                                }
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
                            if (nativeEngine != null) nativeEngine.setLooping(nextLoop)
                            else runCatching {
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

    // Engine switcher dialog
    if (showEngineDialog) {
        PlayerEngineDialog(
            currentEngine = engineMode,
            preferSoftwareDecoder = preferSoftwareDecoder,
            onSelectEngine = { chosen ->
                if (chosen != engineMode) {
                    playbackError = null
                    isBuffering = true
                    autoRetryCount = 0
                    engineMode = chosen
                }
            },
            onToggleSoftwareDecoder = { sw ->
                playbackError = null
                isBuffering = true
                preferSoftwareDecoder = sw
            },
            onDismiss = { showEngineDialog = false },
        )
    }

    // Stream & decoder telemetry dialog
    if (showTechInfoDialog) {
        PlayerTechInfoDialog(
            info = techInfo,
            onDismiss = { showTechInfoDialog = false },
        )
    }

    // In-place file properties sheet — stays inside the active player without leaving video/audio.
    if (showPropertiesSheet && engine != null) {
        val extras = buildList {
            if (techInfo.width > 0 && techInfo.height > 0) {
                val fpsLabel = if (techInfo.fps > 1f) " @ %.2f fps".format(techInfo.fps) else ""
                val rotLabel = if (techInfo.rotationDeg != 0) " (${techInfo.rotationDeg}°)" else ""
                val rawNote = if (techInfo.rawWidth > 0 && techInfo.rawHeight > 0 &&
                    (techInfo.rawWidth != techInfo.width || techInfo.rawHeight != techInfo.height)
                ) " [coded ${techInfo.rawWidth}×${techInfo.rawHeight}]" else ""
                add(ExtraFileProperty(stringResource(R.string.player_info_resolution), "${techInfo.width}×${techInfo.height}$fpsLabel$rotLabel$rawNote"))
            }
            if (techInfo.colorInfo.isNotBlank()) {
                add(ExtraFileProperty(stringResource(R.string.player_info_color), techInfo.colorInfo))
            }
            if (techInfo.videoMime.isNotBlank()) {
                add(ExtraFileProperty(stringResource(R.string.player_info_video_codec), techInfo.videoMime))
            }
            if (techInfo.videoDecoderName.isNotBlank()) {
                val modeTag = when (techInfo.videoIsHardware) {
                    true -> "HW"
                    false -> "SW"
                    null -> ""
                }
                add(ExtraFileProperty(stringResource(R.string.player_info_decoder), listOf(techInfo.videoDecoderName, modeTag).filter { it.isNotBlank() }.joinToString(" · ")))
            }
            if (techInfo.videoBitrateBps > 0) {
                add(ExtraFileProperty(stringResource(R.string.player_info_bitrate), MediaPlayerLogic.formatBitrate(techInfo.videoBitrateBps)))
            }
            if (techInfo.audioMime.isNotBlank()) {
                val audioVal = buildString {
                    append(techInfo.audioMime)
                    if (techInfo.audioChannels > 0) append(" · ${techInfo.audioChannels}ch")
                    if (techInfo.audioSampleRateHz > 0) append(" · ${techInfo.audioSampleRateHz} Hz")
                }
                add(ExtraFileProperty(stringResource(R.string.player_info_audio), audioVal))
            }
            if (durationMs > 0L) {
                add(ExtraFileProperty(stringResource(R.string.properties_duration), MediaPlayerLogic.formatDurationMs(durationMs)))
            }
        }
        FilePropertiesSheet(
            file = file,
            engine = engine,
            extraProperties = extras,
            onToggleBookmark = onToggleBookmark,
            onToggleOfflinePin = onToggleOfflinePin,
            onDismiss = { showPropertiesSheet = false },
        )
    }

    // Speed selector dialog
    if (showSpeedDialog) {
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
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
                                    if (nativeEngine != null) nativeEngine.setSpeed(spd)
                                    else runCatching { player?.playbackParameters = PlaybackParameters(spd) }
                                    showSpeedDialog = false
                                }
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("${spd}x", style = MonoNumericStyle)
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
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
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            title = { Text(stringResource(R.string.player_audio_track)) },
            text = {
                Column {
                    if (useNativeEngine) {
                        if (nativeAudioTracks.isEmpty()) {
                            Text(stringResource(R.string.player_no_extra_tracks))
                        } else {
                            nativeAudioTracks.forEach { opt ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedNativeAudioIdx = opt.extractorTrackIndex
                                            nativeEngine?.selectAudioTrack(opt.extractorTrackIndex)
                                            showAudioDialog = false
                                        }
                                        .padding(vertical = 12.dp, horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(opt.label)
                                    if (selectedNativeAudioIdx == opt.extractorTrackIndex) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    } else if (audioTracks.isEmpty()) {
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
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(opt.label)
                                if (opt.isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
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
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(opt.label)
                            if (opt.isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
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
