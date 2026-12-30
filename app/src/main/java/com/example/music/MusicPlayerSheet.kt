/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Pemutar musik penuh bergaya BitChord × Aeri: mesh gradient dinamis 3-orb dari warna cover album, artwork mengambang bebas crop dengan bayangan berwarna, judul marquee + satu tombol suka kaca, ikon transport filled rounded tegas, dock utilitas bawah (Lirik · Offline · Playlist · Antrean), mini-header otomatis pas buka lirik/antrean, plus koneksi halus ke WebViewAudioBridge music.youtube.com biar lagu anti macet cek bot.
 */

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.Formatters
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.VaultlineExpressiveShapes
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode

@Composable
fun DockedMusicMiniPlayer(
    state: MusicUiState,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = state.currentTrack ?: return
    val context = LocalContext.current
    var palette by remember(track.thumbnailUrl) { mutableStateOf(ArtworkPalette()) }
    LaunchedEffect(track.thumbnailUrl) {
        palette = MusicArtworkLoader.loadPalette(context.cacheDir, track.thumbnailUrl)
    }
    val tintBg by animateColorAsState(
        targetValue = lerp(palette.deep, palette.dominant, 0.72f).copy(alpha = 0.96f),
        animationSpec = tween(550),
        label = "mini_bg",
    )
    val tintAccent by animateColorAsState(palette.accent, tween(550), label = "mini_acc")

    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onExpand)
            .testTag("music_mini_player"),
        shape = RoundedCornerShape(18.dp),
        color = tintBg,
        contentColor = Color.White,
        border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.14f)),
        shadowElevation = 10.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .padding(start = 8.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MusicArtwork(
                    url = track.thumbnailUrl,
                    contentDescription = track.title,
                    modifier = Modifier
                        .size(46.dp)
                        .shadow(6.dp, RoundedCornerShape(11.dp))
                        .clip(RoundedCornerShape(11.dp)),
                    iconSize = 20.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (state.isBuffering) {
                    Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            color = tintAccent,
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.2.dp,
                        )
                    }
                } else {
                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier.testTag("music_mini_play_pause"),
                    ) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isPlaying) {
                                stringResource(R.string.action_pause)
                            } else {
                                stringResource(R.string.action_resume)
                            },
                            tint = Color.White,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier.testTag("music_mini_next"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(Color.White.copy(alpha = 0.12f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(2.5.dp)
                        .background(tintAccent),
                )
            }
        }
    }
}

@Composable
fun NowPlayingSheet(
    state: MusicUiState,
    vm: MusicViewModel,
) {
    // Keep authenticated music.youtube.com WebView engine alive even when sheet is minimized
    if (state.useWebViewFallback && state.currentTrack != null) {
        WebViewAudioBridge(
            videoId = state.currentTrack.videoId,
            isPlaying = state.isPlaying,
            playbackRate = state.fxPreset.speed,
            commandSeq = state.webViewCommandSeq,
            seekTargetMs = state.webViewSeekTargetMs,
            onProgress = vm::onWebViewProgress,
            onEnded = vm::onWebViewEnded,
            onError = vm::onWebViewError,
            onStreamIntercepted = vm::onWebViewStreamIntercepted,
        )
    }

    if (state.showLoginSheet) {
        MusicLoginWebViewSheet(
            onDismiss = vm::closeLoginSheet,
            onCapturedSession = vm::onWebViewSessionCaptured,
            authManager = vm.authManager,
        )
    }

    if (state.showAccountSheet) {
        MusicAccountSheet(
            account = state.account,
            onDismiss = vm::closeAccountSheet,
            onOpenLogin = vm::openLoginSheet,
            onSignOut = vm::signOutYouTubeMusic,
        )
    }

    val track = state.currentTrack ?: return
    val context = LocalContext.current
    var palette by remember(track.thumbnailUrl) { mutableStateOf(ArtworkPalette()) }
    LaunchedEffect(track.thumbnailUrl) {
        palette = MusicArtworkLoader.loadPalette(context.cacheDir, track.thumbnailUrl)
    }

    val dominantColor by animateColorAsState(palette.dominant, tween(700), label = "np_dom")
    val accentColor by animateColorAsState(palette.accent, tween(700), label = "np_acc")
    val deepColor by animateColorAsState(palette.deep, tween(700), label = "np_deep")

    var showFxSheet by remember { mutableStateOf(false) }
    var showSleepSheet by remember { mutableStateOf(false) }
    var playlistTarget by remember { mutableStateOf<MusicTrack?>(null) }

    AnimatedVisibility(
        visible = state.isNowPlayingOpen,
        enter = slideInVertically { it } + fadeIn(tween(240)),
        exit = slideOutVertically { it } + fadeOut(tween(200)),
    ) {
        BackHandler {
            if (state.nowPlayingTab != NowPlayingTab.SONG) {
                vm.setNowPlayingTab(NowPlayingTab.SONG)
            } else {
                vm.setNowPlayingOpen(false)
            }
        }

        val isLiked = state.library.likedTracks.any { it.videoId == track.videoId }
        val isOffline = state.library.offlinePaths.containsKey(track.videoId)
        val isDownloading = track.videoId in state.downloadingIds

        val glowTransition = rememberInfiniteTransition(label = "ambient_mesh")
        val orbPhase by glowTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 8500, easing = LinearEasing),
                repeatMode = AnimRepeatMode.Reverse,
            ),
            label = "orb_phase",
        )

        val artworkScale by animateFloatAsState(
            targetValue = if (state.isPlaying) 1.0f else 0.90f,
            animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.72f),
            label = "art_scale",
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(deepColor),
        ) {
            // Aeri Kawarp × BitChord 3-orb dynamic mesh backdrop
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            lerp(dominantColor, deepColor, 0.15f),
                            lerp(dominantColor, deepColor, 0.65f),
                            deepColor,
                        ),
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (state.isPlaying) 0.36f else 0.18f),
                            Color.Transparent,
                        ),
                        center = Offset(w * (0.22f + 0.56f * orbPhase), h * 0.28f),
                        radius = w * 0.85f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            dominantColor.copy(alpha = 0.52f),
                            Color.Transparent,
                        ),
                        center = Offset(w * (0.80f - 0.50f * orbPhase), h * 0.54f),
                        radius = w * 0.78f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.14f),
                            Color.Transparent,
                        ),
                        center = Offset(w * (0.50f + 0.25f * (1f - orbPhase)), h * 0.86f),
                        radius = w * 0.68f,
                    ),
                )
            }

            CompositionLocalProvider(LocalContentColor provides Color.White) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp),
                ) {
                    // Subtle BitChord top grab handle
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(38.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.28f)),
                        )
                    }

                    // Minimal top chrome bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { vm.setNowPlayingOpen(false) },
                            modifier = Modifier.testTag("music_player_close"),
                        ) {
                            Icon(
                                Icons.Rounded.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = Color.White,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f),
                        ) {
                            val badgeText = when {
                                state.useWebViewFallback -> stringResource(R.string.music_webview_active)
                                isOffline -> stringResource(R.string.music_offline_badge)
                                else -> stringResource(R.string.nav_music)
                            }.uppercase()
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                if (state.isPlaying || state.isBuffering) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(accentColor),
                                    )
                                }
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            if (state.sleepTimerRemainingMs > 0L || state.sleepAtEndOfTrack) {
                                Text(
                                    text = if (state.sleepAtEndOfTrack) {
                                        stringResource(R.string.music_sleep_end_track)
                                    } else {
                                        Formatters.formatDuration(state.sleepTimerRemainingMs)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentColor,
                                )
                            }
                        }
                        IconButton(
                            onClick = { showSleepSheet = true },
                            modifier = Modifier.testTag("music_sleep_button"),
                        ) {
                            Icon(
                                Icons.Rounded.Bedtime,
                                contentDescription = stringResource(R.string.music_sleep_timer),
                                tint = if (state.sleepTimerRemainingMs > 0L || state.sleepAtEndOfTrack) {
                                    accentColor
                                } else {
                                    Color.White.copy(alpha = 0.85f)
                                },
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        IconButton(
                            onClick = { showFxSheet = true },
                            modifier = Modifier.testTag("music_fx_button"),
                        ) {
                            Icon(
                                Icons.Rounded.GraphicEq,
                                contentDescription = stringResource(R.string.music_fx_title),
                                tint = if (state.eqEnabled || state.fxPreset != AudioFxPreset.NORMAL) {
                                    accentColor
                                } else {
                                    Color.White.copy(alpha = 0.85f)
                                },
                                modifier = Modifier.size(23.dp),
                            )
                        }
                    }

                    // Main adaptive body — NEVER cropped inside a scroll container!
                    AnimatedContent(
                        targetState = state.nowPlayingTab,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        label = "np_body",
                    ) { tab ->
                        when (tab) {
                            NowPlayingTab.SONG -> Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                // Floating album artwork sized cleanly to remaining vertical space
                                BoxWithConstraints(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val side = minOf(maxWidth, maxHeight, 360.dp)
                                    Box(
                                        modifier = Modifier
                                            .size(side)
                                            .graphicsLayer {
                                                scaleX = artworkScale
                                                scaleY = artworkScale
                                            }
                                            .shadow(
                                                elevation = 28.dp,
                                                shape = RoundedCornerShape(24.dp),
                                                ambientColor = accentColor.copy(alpha = 0.55f),
                                                spotColor = accentColor.copy(alpha = 0.55f),
                                            )
                                            .clip(RoundedCornerShape(24.dp)),
                                    ) {
                                        MusicArtwork(
                                            url = track.thumbnailUrl,
                                            contentDescription = track.title,
                                            modifier = Modifier.fillMaxSize(),
                                            iconSize = 72.dp,
                                        )
                                    }
                                }

                                // Slim unobtrusive status chip ONLY if there is an actual failure
                                if (state.playbackError != null) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.14f),
                                        border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.18f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 10.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                Icons.Rounded.Public,
                                                contentDescription = null,
                                                tint = accentColor,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = if (state.isBotCheckError && !state.account.isSignedIn) {
                                                    stringResource(R.string.music_sign_in_ytm)
                                                } else {
                                                    state.playbackError
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (!state.account.isSignedIn) {
                                                TextButton(
                                                    onClick = vm::openLoginSheet,
                                                    modifier = Modifier.heightIn(min = 48.dp).testTag("music_error_signin"),
                                                ) {
                                                    Text(stringResource(R.string.music_sign_in), color = accentColor, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                            IconButton(
                                                onClick = vm::retryCurrentTrack,
                                                modifier = Modifier.testTag("music_error_retry"),
                                            ) {
                                                Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.music_retry), tint = Color.White)
                                            }
                                        }
                                    }
                                }

                                // Track title + artist + single crisp circular glass Like button
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            maxLines = 1,
                                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = track.artist,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White.copy(alpha = 0.72f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(if (isLiked) accentColor.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.12f))
                                            .clickable { vm.toggleLike(track) }
                                            .testTag("music_like_button"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                            contentDescription = stringResource(
                                                if (isLiked) R.string.music_action_liked else R.string.music_action_like,
                                            ),
                                            tint = if (isLiked) accentColor else Color.White,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }
                            }

                            NowPlayingTab.LYRICS -> Column(modifier = Modifier.fillMaxSize()) {
                                CompactTrackHeader(
                                    track = track,
                                    isPlaying = state.isPlaying,
                                    isBuffering = state.isBuffering,
                                    accent = accentColor,
                                    onTogglePlay = vm::togglePlayPause,
                                    onTapHeader = { vm.setNowPlayingTab(NowPlayingTab.SONG) },
                                )
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    LyricsPane(
                                        state = state,
                                        accent = accentColor,
                                        onSeek = vm::seekTo,
                                    )
                                }
                            }

                            NowPlayingTab.QUEUE -> Column(modifier = Modifier.fillMaxSize()) {
                                CompactTrackHeader(
                                    track = track,
                                    isPlaying = state.isPlaying,
                                    isBuffering = state.isBuffering,
                                    accent = accentColor,
                                    onTogglePlay = vm::togglePlayPause,
                                    onTapHeader = { vm.setNowPlayingTab(NowPlayingTab.SONG) },
                                )
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    QueuePane(
                                        state = state,
                                        accent = accentColor,
                                        onRadioMode = vm::setRadioMode,
                                        onPlayAt = vm::playQueueAt,
                                        onRemoveAt = vm::removeFromQueue,
                                    )
                                }
                            }
                        }
                    }

                    // Scrubber + Transport (always visible on Song tab, compactly hidden on Lyrics/Queue for immersion)
                    if (state.nowPlayingTab == NowPlayingTab.SONG) {
                        Spacer(modifier = Modifier.height(6.dp))
                        SleekScrubber(
                            positionMs = state.positionMs,
                            durationMs = state.durationMs,
                            accent = accentColor,
                            onSeek = vm::seekTo,
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            IconButton(
                                onClick = vm::toggleShuffle,
                                modifier = Modifier.testTag("music_shuffle_button"),
                            ) {
                                Icon(
                                    Icons.Rounded.Shuffle,
                                    contentDescription = stringResource(R.string.music_shuffle),
                                    tint = if (state.shuffleEnabled) accentColor else Color.White.copy(alpha = 0.65f),
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            IconButton(
                                onClick = vm::skipPrevious,
                                modifier = Modifier.size(56.dp).testTag("music_prev_button"),
                            ) {
                                Icon(
                                    Icons.Rounded.SkipPrevious,
                                    contentDescription = "Previous",
                                    tint = Color.White,
                                    modifier = Modifier.size(42.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(74.dp)
                                    .shadow(16.dp, CircleShape, ambientColor = accentColor.copy(alpha = 0.5f))
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .clickable(onClick = vm::togglePlayPause)
                                    .testTag("music_play_pause_button"),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (state.isBuffering) {
                                    CircularProgressIndicator(
                                        color = deepColor,
                                        modifier = Modifier.size(28.dp),
                                        strokeWidth = 3.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (state.isPlaying) {
                                            stringResource(R.string.action_pause)
                                        } else {
                                            stringResource(R.string.action_resume)
                                        },
                                        tint = deepColor,
                                        modifier = Modifier.size(42.dp),
                                    )
                                }
                            }
                            IconButton(
                                onClick = vm::skipNext,
                                modifier = Modifier.size(56.dp).testTag("music_next_button"),
                            ) {
                                Icon(
                                    Icons.Rounded.SkipNext,
                                    contentDescription = "Next",
                                    tint = Color.White,
                                    modifier = Modifier.size(42.dp),
                                )
                            }
                            IconButton(
                                onClick = vm::cycleRepeatMode,
                                modifier = Modifier.testTag("music_repeat_button"),
                            ) {
                                Icon(
                                    imageVector = if (state.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                    contentDescription = "Repeat",
                                    tint = if (state.repeatMode != RepeatMode.OFF) accentColor else Color.White.copy(alpha = 0.65f),
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }

                    // Bottom BitChord / Apple Music utility dock
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BottomDockIcon(
                            icon = Icons.Rounded.Lyrics,
                            contentDescription = stringResource(R.string.music_lyrics_tab),
                            active = state.nowPlayingTab == NowPlayingTab.LYRICS,
                            accent = accentColor,
                            onClick = {
                                vm.setNowPlayingTab(
                                    if (state.nowPlayingTab == NowPlayingTab.LYRICS) NowPlayingTab.SONG else NowPlayingTab.LYRICS,
                                )
                            },
                            testTag = "music_np_tab_lyrics",
                        )
                        BottomDockIcon(
                            icon = if (isOffline) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                            contentDescription = stringResource(R.string.music_offline_badge),
                            active = isOffline,
                            accent = accentColor,
                            isLoading = isDownloading,
                            onClick = { vm.downloadTrackOffline(track) },
                            testTag = "music_offline_button",
                        )
                        BottomDockIcon(
                            icon = Icons.Rounded.PlaylistAdd,
                            contentDescription = stringResource(R.string.music_playlists),
                            active = false,
                            accent = accentColor,
                            onClick = { playlistTarget = track },
                            testTag = "music_add_playlist_button",
                        )
                        BottomDockIcon(
                            icon = Icons.Rounded.QueueMusic,
                            contentDescription = stringResource(R.string.music_queue_tab),
                            active = state.nowPlayingTab == NowPlayingTab.QUEUE,
                            accent = accentColor,
                            onClick = {
                                vm.setNowPlayingTab(
                                    if (state.nowPlayingTab == NowPlayingTab.QUEUE) NowPlayingTab.SONG else NowPlayingTab.QUEUE,
                                )
                            },
                            testTag = "music_np_tab_queue",
                        )
                    }
                }
            }
        }
    }

    if (showFxSheet) {
        AudioFxBottomSheet(
            state = state,
            onDismiss = { showFxSheet = false },
            onSelectFx = vm::setFxPreset,
            onToggleEq = vm::setEqEnabled,
            onSelectEqPreset = vm::setEqPreset,
            onBandChange = vm::setEqBandLevel,
            onBassChange = vm::setBassBoost,
        )
    }

    if (showSleepSheet) {
        SleepTimerBottomSheet(
            state = state,
            onDismiss = { showSleepSheet = false },
            onMinutes = vm::setSleepTimerMinutes,
            onEndOfTrack = vm::setSleepAtEndOfTrack,
        )
    }

    playlistTarget?.let { target ->
        AddToPlaylistDialog(
            track = target,
            playlists = state.library.playlists,
            onDismiss = { playlistTarget = null },
            onAdd = { pid ->
                vm.addTrackToPlaylist(pid, target)
                playlistTarget = null
            },
            onCreateAndAdd = { name ->
                vm.createPlaylistAndAddTrack(name, target)
                playlistTarget = null
            },
        )
    }
}

@Composable
private fun CompactTrackHeader(
    track: MusicTrack,
    isPlaying: Boolean,
    isBuffering: Boolean,
    accent: Color,
    onTogglePlay: () -> Unit,
    onTapHeader: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable(onClick = onTapHeader)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MusicArtwork(
            url = track.thumbnailUrl,
            contentDescription = track.title,
            modifier = Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)),
            iconSize = 18.dp,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isBuffering) {
            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accent, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            }
        } else {
            IconButton(onClick = onTogglePlay) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}

@Composable
private fun BottomDockIcon(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    accent: Color,
    isLoading: Boolean = false,
    onClick: () -> Unit,
    testTag: String,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .size(width = 64.dp, height = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) Color.White.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick)
            .testTag(testTag),
        verticalArrangement = Arrangement.Center,
    ) {
        if (isLoading) {
            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) accent else Color.White.copy(alpha = 0.76f),
                modifier = Modifier.size(23.dp),
            )
        }
        if (active) {
            Spacer(modifier = Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
        }
    }
}

@Composable
private fun SleekScrubber(
    positionMs: Long,
    durationMs: Long,
    accent: Color,
    onSeek: (Long) -> Unit,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    val actualFraction = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val shownFraction = if (dragging) dragFraction else actualFraction
    val shownMs = if (dragging) (dragFraction * durationMs).toLong() else positionMs
    val remainingMs = (durationMs - shownMs).coerceAtLeast(0L)

    val trackHeight by animateFloatAsState(if (dragging) 7f else 4f, label = "track_h")
    val thumbRadius by animateFloatAsState(if (dragging) 8.5f else 5f, label = "thumb_r")

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(durationMs) {
                    detectTapGestures { offset ->
                        if (durationMs > 0L) {
                            val frac = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                            onSeek((frac * durationMs).toLong())
                        }
                    }
                }
                .pointerInput(durationMs) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            dragFraction = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            if (durationMs > 0L) onSeek((dragFraction * durationMs).toLong())
                            dragging = false
                        },
                        onDragCancel = { dragging = false },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragFraction = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                        },
                    )
                }
                .testTag("music_seek_slider"),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cy = size.height / 2f
                val th = trackHeight.dp.toPx()
                val cr = CornerRadius(th / 2f, th / 2f)
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.22f),
                    topLeft = Offset(0f, cy - th / 2f),
                    size = Size(size.width, th),
                    cornerRadius = cr,
                )
                val fillW = (size.width * shownFraction).coerceIn(0f, size.width)
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(0f, cy - th / 2f),
                    size = Size(fillW, th),
                    cornerRadius = cr,
                )
                drawCircle(
                    color = Color.White,
                    radius = thumbRadius.dp.toPx(),
                    center = Offset(fillW.coerceIn(thumbRadius.dp.toPx(), size.width - thumbRadius.dp.toPx()), cy),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = Formatters.formatDuration(shownMs),
                style = MonoNumericStyle,
                color = Color.White.copy(alpha = 0.7f),
            )
            Text(
                text = if (durationMs > 0L) "-${Formatters.formatDuration(remainingMs)}" else "0:00",
                style = MonoNumericStyle,
                color = Color.White.copy(alpha = 0.7f),
            )
        }
    }
}

@Composable
private fun LyricsPane(
    state: MusicUiState,
    accent: Color,
    onSeek: (Long) -> Unit,
) {
    if (state.isLoadingLyrics) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(color = accent, modifier = Modifier.size(28.dp))
                Text(stringResource(R.string.music_lyrics_loading), color = Color.White.copy(alpha = 0.72f))
            }
        }
        return
    }

    if (state.lyrics.isNotEmpty()) {
        val listState = rememberLazyListState()
        val activeIdx = remember(state.positionMs, state.lyrics) {
            state.lyrics.indexOfLast { it.timeMs <= state.positionMs }.coerceAtLeast(0)
        }
        LaunchedEffect(activeIdx) {
            listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 24.dp, horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            itemsIndexed(state.lyrics) { idx, line ->
                val isActive = idx == activeIdx
                val scale by animateFloatAsState(
                    targetValue = if (isActive) 1.04f else 0.96f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "lyric_scale",
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isActive) accent.copy(alpha = 0.16f) else Color.Transparent)
                        .clickable { onSeek(line.timeMs) }
                        .padding(vertical = 8.dp, horizontal = 10.dp),
                ) {
                    Text(
                        text = line.text,
                        style = if (isActive) {
                            MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold)
                        } else {
                            MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        },
                        color = if (isActive) Color.White else Color.White.copy(alpha = 0.34f),
                    )
                }
            }
        }
        return
    }

    if (!state.plainLyrics.isNullOrBlank()) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(10.dp),
        ) {
            Text(
                text = state.plainLyrics,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.92f),
            )
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.music_lyrics_empty),
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White.copy(alpha = 0.65f),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun QueuePane(
    state: MusicUiState,
    accent: Color,
    onRadioMode: (RadioMode) -> Unit,
    onPlayAt: (Int) -> Unit,
    onRemoveAt: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val modes = listOf(
                RadioMode.NORMAL to R.string.music_radio_normal,
                RadioMode.FAMILIAR to R.string.music_radio_familiar,
                RadioMode.DISCOVER to R.string.music_radio_discover,
                RadioMode.DEEP_CUTS to R.string.music_radio_deep,
            )
            items(modes) { (mode, res) ->
                val selected = state.radioMode == mode
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { onRadioMode(mode) },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.10f))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = stringResource(res),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) accent else Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        if (state.isLoadingRadio) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = accent, trackColor = Color.White.copy(alpha = 0.12f))
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            itemsIndexed(state.queue, key = { idx, t -> "${t.videoId}_$idx" }) { idx, track ->
                val isCurrent = idx == state.queueIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isCurrent) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f))
                        .clickable { onPlayAt(idx) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MusicArtwork(
                        url = track.thumbnailUrl,
                        contentDescription = track.title,
                        modifier = Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)),
                        iconSize = 18.dp,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                            color = if (isCurrent) accent else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!isCurrent) {
                        IconButton(onClick = { onRemoveAt(idx) }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = Color.White.copy(alpha = 0.6f))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AudioFxBottomSheet(
    state: MusicUiState,
    onDismiss: () -> Unit,
    onSelectFx: (AudioFxPreset) -> Unit,
    onToggleEq: (Boolean) -> Unit,
    onSelectEqPreset: (EqPreset) -> Unit,
    onBandChange: (Int, Int) -> Unit,
    onBassChange: (Int) -> Unit,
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.music_fx_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val fxLabels = listOf(
                    AudioFxPreset.NORMAL to R.string.music_speed_normal,
                    AudioFxPreset.SLOWED to R.string.music_speed_slowed,
                    AudioFxPreset.SPED_UP to R.string.music_speed_spedup,
                    AudioFxPreset.NIGHTCORE to R.string.music_speed_nightcore,
                    AudioFxPreset.DAYCORE to R.string.music_speed_daycore,
                )
                fxLabels.forEach { (preset, labelRes) ->
                    FilterChip(
                        selected = state.fxPreset == preset,
                        onClick = { onSelectFx(preset) },
                        label = { Text(stringResource(labelRes), maxLines = 1) },
                        shape = CircleShape,
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.music_eq_enable), style = MaterialTheme.typography.titleSmall)
                Switch(checked = state.eqEnabled, onCheckedChange = onToggleEq)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                EqPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = state.eqPreset == preset && state.eqEnabled,
                        onClick = { onSelectEqPreset(preset) },
                        label = { Text(preset.name.replace('_', ' '), style = MaterialTheme.typography.labelSmall) },
                        shape = CircleShape,
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }

            state.eqBandLevels.forEachIndexed { idx, gainDb ->
                val freq = state.eqBandFreqsHz.getOrElse(idx) { 0 }
                val freqLabel = if (freq >= 1000) "${freq / 1000} kHz" else "$freq Hz"
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(freqLabel, style = MonoNumericStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${if (gainDb >= 0) "+" else ""}$gainDb dB", style = MonoNumericStyle)
                    }
                    Slider(
                        value = gainDb.toFloat(),
                        onValueChange = { onBandChange(idx, it.toInt()) },
                        valueRange = -12f..12f,
                        enabled = state.eqEnabled,
                    )
                }
            }

            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.music_bass_boost), style = MaterialTheme.typography.bodyMedium)
                    Text("${state.bassBoostStrength / 10}%", style = MonoNumericStyle)
                }
                Slider(
                    value = state.bassBoostStrength.toFloat(),
                    onValueChange = { onBassChange(it.toInt()) },
                    valueRange = 0f..1000f,
                    enabled = state.eqEnabled,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SleepTimerBottomSheet(
    state: MusicUiState,
    onDismiss: () -> Unit,
    onMinutes: (Int) -> Unit,
    onEndOfTrack: () -> Unit,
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
                .padding(horizontal = 14.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.music_sleep_timer),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            listOf(5, 15, 30, 45, 60).forEach { min ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable {
                        onMinutes(min)
                        onDismiss()
                    },
                ) {
                    Text(
                        text = "$min min",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (state.sleepAtEndOfTrack) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable {
                    onEndOfTrack()
                    onDismiss()
                },
            ) {
                Text(
                    text = stringResource(R.string.music_sleep_end_track),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                )
            }
            TextButton(
                onClick = {
                    onMinutes(0)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.music_sleep_off))
            }
        }
    }
}

@Composable
fun AddToPlaylistDialog(
    track: MusicTrack,
    playlists: List<MusicPlaylist>,
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit,
    onCreateAndAdd: (String) -> Unit,
) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        shape = RoundedCornerShape(VaultlineExpressiveShapes.dialog),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(stringResource(R.string.music_add_to_playlist)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(track.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = { Text(stringResource(R.string.music_playlist_name_hint)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            if (newName.isNotBlank()) {
                                onCreateAndAdd(newName.trim())
                                newName = ""
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("+")
                    }
                }
                playlists.forEach { p ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onAdd(p.id) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(p.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text("${p.tracks.size}", style = MonoNumericStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        },
    )
}
