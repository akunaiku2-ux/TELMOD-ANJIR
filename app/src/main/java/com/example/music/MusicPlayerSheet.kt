/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Antarmuka pemutar musik penuh adaptasi gaya Apple Music × BitChord: sampul full-bleed memudar ke gradien gelap album, info codec inline ke Stats for Nerds, badge sumber lirik yang bisa diketuk buat buka pengaturan provider, penanda segmen SponsorBlock halus di scrubber, transport besar polos, slider volume hardware STREAM_MUSIC real-time, sheet multi-akun & tambah akun Google, dialog tambah ke playlist akun/lokal, plus mode lirik & layar penuh.
 */

import com.example.ui.components.vaultCardShape
import com.example.ui.components.vaultControlShape
import com.example.ui.components.vaultSheetShape
import com.example.ui.components.vaultTagShape
import com.example.ui.components.ExpressiveProgressBar
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import android.media.AudioManager
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ui.components.GestureMath
import com.example.ui.components.SwipeReleaseOutcome
import com.example.ui.components.VaultHaptics
import com.example.ui.theme.VaultlineMotion
import com.example.ui.theme.rememberReducedMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun DockedMusicMiniPlayer(
    state: MusicUiState,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit = {},
    onClose: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val track = state.currentTrack ?: return
    val context = LocalContext.current
    var palette by remember { mutableStateOf(ArtworkPalette()) }
    LaunchedEffect(track.thumbnailUrl) {
        palette = MusicArtworkLoader.loadPalette(context.cacheDir, track.thumbnailUrl)
    }
    val bgTop by animateColorAsState(
        targetValue = lerp(palette.dominant, Color(0xFF1A1A20), 0.58f),
        animationSpec = tween(480),
        label = "mini_top",
    )
    val bgBot by animateColorAsState(
        targetValue = lerp(palette.deep, Color(0xFF111115), 0.62f),
        animationSpec = tween(480),
        label = "mini_bot",
    )

    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val reducedMotion = state.library.reduceAnimation || rememberReducedMotion()
    val miniFg = Color.White
    val miniFgSecondary = Color.White.copy(alpha = 0.65f)
    val dragOffsetX = remember(track.videoId) { Animatable(0f) }
    val dragOffsetY = remember(track.videoId) { Animatable(0f) }
    var dragFromSystemEdge by remember { mutableStateOf(false) }
    val systemEdgeZonePx = with(LocalDensity.current) { GestureMath.SYSTEM_EDGE_CLEARANCE_DP.dp.toPx() }
    val swipeThresholdPx = with(LocalDensity.current) { 52.dp.toPx() }
    val rubberExtentPx = with(LocalDensity.current) { 28.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .graphicsLayer {
                translationX = dragOffsetX.value
                translationY = dragOffsetY.value
                val dismissProgress = (dragOffsetY.value / (swipeThresholdPx * 2.2f)).coerceIn(0f, 1f)
                val skipProgress = (abs(dragOffsetX.value) / (swipeThresholdPx * 2.8f)).coerceIn(0f, 1f)
                alpha = 1f - (dismissProgress * 0.48f).coerceAtLeast(skipProgress * 0.25f)
            }
            .clip(vaultCardShape())
            .background(
                Brush.verticalGradient(listOf(bgTop, bgBot)),
            )
            .pointerInput(track.videoId, reducedMotion) {
                val velocityTracker = VelocityTracker()
                var lastMoveMs = 0L
                var rawX = 0f
                var rawY = 0f
                var lockAxis = 0 // 0 = undecided, 1 = horizontal, 2 = vertical
                val settleSpring = VaultlineMotion.snappySpring<Float>()

                // Satu detektor dua sumbu 1:1: horizontal = next/prev (hormati zona tepi sistem
                // 24dp supaya predictive back tak pernah dibajak), vertikal ke bawah = tutup.
                detectDragGestures(
                    onDragStart = { start ->
                        velocityTracker.resetTracking()
                        lastMoveMs = SystemClock.uptimeMillis()
                        rawX = 0f
                        rawY = 0f
                        lockAxis = 0
                        dragFromSystemEdge = GestureMath.isInSystemEdgeZone(
                            xPx = start.x,
                            widthPx = size.width.toFloat(),
                            edgeZonePx = systemEdgeZonePx,
                        )
                        if (!dragFromSystemEdge) {
                            scope.launch {
                                dragOffsetX.stop()
                                dragOffsetY.stop()
                            }
                        }
                    },
                    onDragEnd = {
                        if (dragFromSystemEdge) return@detectDragGestures
                        val velocity = velocityTracker.calculateVelocity()
                        val idleMs = (SystemClock.uptimeMillis() - lastMoveMs).coerceAtLeast(0L)
                        val effectiveVx = GestureMath.effectiveReleaseVelocity(velocity.x, idleMs)
                        val effectiveVy = GestureMath.effectiveReleaseVelocity(velocity.y, idleMs)
                        if (lockAxis == 2) {
                            val outcome = GestureMath.resolveReleaseAction(
                                offsetPx = rawY,
                                rawVelocityPxPerSec = velocity.y,
                                timeSinceLastMoveMs = idleMs,
                                distanceThresholdPx = swipeThresholdPx,
                                velocityThresholdPxPerSec = 900f,
                                flickBackThresholdPxPerSec = 480f,
                            )
                            if (outcome == SwipeReleaseOutcome.COMMIT_POSITIVE) {
                                VaultHaptics.confirm(view, state.library.hapticFeedbackEnabled)
                                onClose()
                            }
                        } else if (lockAxis == 1) {
                            val outcome = GestureMath.resolveReleaseAction(
                                offsetPx = rawX,
                                rawVelocityPxPerSec = velocity.x,
                                timeSinceLastMoveMs = idleMs,
                                distanceThresholdPx = swipeThresholdPx,
                                velocityThresholdPxPerSec = 900f,
                                flickBackThresholdPxPerSec = 480f,
                            )
                            when (outcome) {
                                SwipeReleaseOutcome.COMMIT_NEGATIVE -> {
                                    VaultHaptics.segmentTick(view, state.library.hapticFeedbackEnabled)
                                    onSkipNext()
                                }
                                SwipeReleaseOutcome.COMMIT_POSITIVE -> {
                                    VaultHaptics.segmentTick(view, state.library.hapticFeedbackEnabled)
                                    onSkipPrevious()
                                }
                                SwipeReleaseOutcome.CANCEL -> Unit
                            }
                        }
                        scope.launch {
                            if (reducedMotion) {
                                dragOffsetX.snapTo(0f)
                            } else {
                                dragOffsetX.animateTo(
                                    0f,
                                    settleSpring,
                                    initialVelocity = if (lockAxis == 1) effectiveVx else 0f,
                                )
                            }
                        }
                        scope.launch {
                            if (reducedMotion) {
                                dragOffsetY.snapTo(0f)
                            } else {
                                dragOffsetY.animateTo(
                                    0f,
                                    settleSpring,
                                    initialVelocity = if (lockAxis == 2) effectiveVy else 0f,
                                )
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            if (reducedMotion) dragOffsetX.snapTo(0f) else dragOffsetX.animateTo(0f, settleSpring)
                        }
                        scope.launch {
                            if (reducedMotion) dragOffsetY.snapTo(0f) else dragOffsetY.animateTo(0f, settleSpring)
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        if (dragFromSystemEdge) return@detectDragGestures
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        lastMoveMs = SystemClock.uptimeMillis()
                        rawX += dragAmount.x
                        rawY += dragAmount.y
                        if (lockAxis == 0 && (abs(rawX) > 10f || abs(rawY) > 10f)) {
                            lockAxis = if (abs(rawY) > abs(rawX)) 2 else 1
                        }
                        scope.launch {
                            if (lockAxis == 2) {
                                val visualY = if (rawY < 0f) {
                                    GestureMath.rubberBand(rawY, rubberExtentPx, coefficient = 0.25f)
                                } else {
                                    rawY
                                }
                                dragOffsetY.snapTo(visualY)
                                dragOffsetX.snapTo(0f)
                            } else {
                                dragOffsetX.snapTo(rawX.coerceIn(-swipeThresholdPx * 2.1f, swipeThresholdPx * 2.1f))
                                dragOffsetY.snapTo(0f)
                            }
                        }
                    },
                )
            }
            .clickable(onClick = onExpand)
            .testTag("music_mini_player"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp, max = 84.dp)
                    .padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MusicArtwork(
                    url = track.thumbnailUrl,
                    contentDescription = track.title,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(vaultControlShape()),
                    iconSize = 20.dp,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    var miniTitleOverflow by remember(track.title) { mutableStateOf(false) }
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = miniFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { miniTitleOverflow = it.hasVisualOverflow },
                        modifier = if (miniTitleOverflow) {
                            Modifier.basicMarquee(iterations = 3, initialDelayMillis = 1800, velocity = 28.dp)
                        } else {
                            Modifier
                        },
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.playbackError != null) {
                            MaterialTheme.colorScheme.error
                        } else {
                            miniFgSecondary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.testTag("music_mini_play_pause"),
                ) {
                    if (state.isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = miniFg,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(if (state.isPlaying) R.string.action_pause else R.string.action_resume),
                            tint = miniFg,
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
                        contentDescription = stringResource(R.string.music_action_next),
                        tint = miniFg.copy(alpha = 0.90f),
                        modifier = Modifier.size(26.dp),
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("music_mini_close"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = miniFg.copy(alpha = 0.90f),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Box(modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 7.dp).clip(CircleShape)) {
            ExpressiveProgressBar(
                progress = {
                    if (state.durationMs > 0L) {
                        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                },
                color = Color.White.copy(alpha = 0.88f),
                trackColor = Color.White.copy(alpha = 0.12f),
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
    if (state.showLoginSheet) {
        MusicLoginWebViewSheet(
            onDismiss = vm::closeLoginSheet,
            onCapturedSession = vm::onWebViewSessionCaptured,
            authManager = vm.authManager,
            isAccountSwitch = state.loginForAccountSwitch,
            isAddAccount = state.loginForAddAccount,
        )
    }

    if (state.showAccountSheet) {
        MusicAccountSheet(
            account = state.account,
            savedAccounts = state.savedAccounts,
            onDismiss = vm::closeAccountSheet,
            onOpenLogin = {
                if (state.account.isSignedIn) vm.openAccountSwitchSheet() else vm.openLoginSheet()
            },
            onAddAccount = vm::openAddAccountLogin,
            onSwitchAccount = vm::switchAccount,
            onRemoveAccount = vm::removeAccount,
            onSignOut = vm::signOutYouTubeMusic,
            onSignOutAll = vm::signOutAllAccounts,
        )
    }

    val track = state.currentTrack ?: return
    val context = LocalContext.current
    var palette by remember { mutableStateOf(ArtworkPalette()) }
    LaunchedEffect(track.thumbnailUrl) {
        palette = MusicArtworkLoader.loadPalette(context.cacheDir, track.thumbnailUrl)
    }

    var showMoreSheet by remember { mutableStateOf(false) }
    var showFxSheet by remember { mutableStateOf(false) }
    var showSleepSheet by remember { mutableStateOf(false) }
    var showAddPlaylistDialog by remember { mutableStateOf(false) }
    var isFullscreenLyrics by remember { mutableStateOf(false) }

    LaunchedEffect(state.nowPlayingTab) {
        if (state.nowPlayingTab != NowPlayingTab.LYRICS) {
            isFullscreenLyrics = false
        }
    }

    val isLiked = remember(state.library.likedTracks, track.videoId) {
        state.library.likedTracks.any { it.videoId == track.videoId }
    }

    val lib = state.library
    val haptic = LocalHapticFeedback.current
    val targetTop = when (lib.playerThemeMode) {
        PlayerThemeMode.DEFAULT -> lerp(palette.dominant, Color(0xFF1A1A1E), 0.55f)
        PlayerThemeMode.LEGACY -> lerp(palette.dominant, Color(0xFF121216), 0.62f)
        PlayerThemeMode.SIMPLE -> Color(0xFF101014)
    }
    val targetMid = when (lib.playerThemeMode) {
        PlayerThemeMode.DEFAULT -> lerp(palette.deep, Color(0xFF141418), 0.58f)
        PlayerThemeMode.LEGACY -> lerp(palette.deep, Color(0xFF0E0E12), 0.68f)
        PlayerThemeMode.SIMPLE -> Color(0xFF0C0C0F)
    }
    val targetBottom = when (lib.playerThemeMode) {
        PlayerThemeMode.DEFAULT -> lerp(palette.deep, Color(0xFF0A0A0D), 0.70f)
        PlayerThemeMode.LEGACY -> Color(0xFF08080A)
        PlayerThemeMode.SIMPLE -> Color(0xFF070709)
    }
    val gradAnimMs = if (lib.reduceAnimation) 0 else 600
    val gradTop by animateColorAsState(
        targetValue = targetTop,
        animationSpec = tween(gradAnimMs),
        label = "bg_top",
    )
    val gradMid by animateColorAsState(
        targetValue = targetMid,
        animationSpec = tween(gradAnimMs),
        label = "bg_mid",
    )
    val gradBottom by animateColorAsState(
        targetValue = targetBottom,
        animationSpec = tween(gradAnimMs),
        label = "bg_bot",
    )
    val controlTint = if (lib.disableBlendEffects) Color.White else lerp(Color.White, palette.accent, 0.22f)

    val dismissThresholdPx = with(LocalDensity.current) { 96.dp.toPx() }
    val sheetScope = rememberCoroutineScope()
    val sheetReducedMotion = lib.reduceAnimation || rememberReducedMotion()
    val dismissOffsetY = remember { Animatable(0f) }
    val predictiveBackAnim = remember { Animatable(0f) }
    var sheetHeightPx by remember { mutableFloatStateOf(0f) }
    val sheetRubberExtentPx = with(LocalDensity.current) { 36.dp.toPx() }
    val sheetView = LocalView.current

    LaunchedEffect(state.isNowPlayingOpen) {
        if (state.isNowPlayingOpen) {
            dismissOffsetY.snapTo(0f)
            predictiveBackAnim.snapTo(0f)
        }
    }

    fun applySheetDismissDrag(delta: Float) {
        val next = dismissOffsetY.value + delta
        val clamped = if (next < 0f) {
            GestureMath.rubberBand(next, sheetRubberExtentPx, coefficient = 0.22f)
        } else {
            next
        }
        sheetScope.launch { dismissOffsetY.snapTo(clamped) }
    }

    fun finishSheetDismissDrag(velocityY: Float, idleMs: Long, canceled: Boolean) {
        val effectiveVy = if (canceled) 0f else GestureMath.effectiveReleaseVelocity(velocityY, idleMs)
        val outcome = GestureMath.resolveReleaseAction(
            offsetPx = dismissOffsetY.value,
            rawVelocityPxPerSec = velocityY,
            timeSinceLastMoveMs = idleMs,
            distanceThresholdPx = dismissThresholdPx,
            velocityThresholdPxPerSec = 950f,
            flickBackThresholdPxPerSec = 520f,
            pointerCanceled = canceled,
        )
        if (outcome == SwipeReleaseOutcome.COMMIT_POSITIVE) {
            VaultHaptics.confirm(sheetView, lib.hapticFeedbackEnabled)
            if (sheetReducedMotion || sheetHeightPx <= 0f) {
                vm.setNowPlayingOpen(false)
            } else {
                sheetScope.launch {
                    dismissOffsetY.animateTo(
                        targetValue = sheetHeightPx,
                        animationSpec = VaultlineMotion.snappySpring(),
                        initialVelocity = effectiveVy,
                    )
                    vm.setNowPlayingOpen(false)
                }
            }
        } else {
            sheetScope.launch {
                if (sheetReducedMotion) {
                    dismissOffsetY.snapTo(0f)
                } else {
                    dismissOffsetY.animateTo(
                        targetValue = 0f,
                        animationSpec = VaultlineMotion.snappySpring(),
                        initialVelocity = effectiveVy,
                    )
                }
            }
        }
    }

    AnimatedVisibility(
        visible = state.isNowPlayingOpen,
        enter = if (sheetReducedMotion) {
            fadeIn(tween(90))
        } else {
            slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
            ) + fadeIn(tween(200))
        },
        exit = if (sheetReducedMotion) {
            fadeOut(tween(90))
        } else {
            slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(240),
            ) + fadeOut(tween(180))
        },
    ) {
        PredictiveBackHandler(enabled = true) { backProgress ->
            try {
                backProgress.collect { event ->
                    predictiveBackAnim.snapTo(event.progress)
                }
                predictiveBackAnim.snapTo(0f)
                when {
                    isFullscreenLyrics -> isFullscreenLyrics = false
                    state.nowPlayingTab != NowPlayingTab.SONG -> vm.setNowPlayingTab(NowPlayingTab.SONG)
                    else -> vm.setNowPlayingOpen(false)
                }
            } catch (e: CancellationException) {
                sheetScope.launch {
                    if (sheetReducedMotion) {
                        predictiveBackAnim.snapTo(0f)
                    } else {
                        predictiveBackAnim.animateTo(
                            targetValue = 0f,
                            animationSpec = VaultlineMotion.snappySpring(),
                            initialVelocity = predictiveBackAnim.velocity,
                        )
                    }
                }
                throw e
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { sheetHeightPx = it.height.toFloat() }
                .graphicsLayer {
                    val p = predictiveBackAnim.value.coerceIn(0f, 1f)
                    val dragY = dismissOffsetY.value
                    val dragP = (dragY / (dismissThresholdPx * 3.5f)).coerceIn(0f, 1f)
                    translationY = dragY
                    scaleX = 1f - 0.07f * p
                    scaleY = 1f - 0.05f * p
                    alpha = (1f - 0.35f * p) * (1f - 0.22f * dragP)
                }
                .background(Brush.verticalGradient(listOf(gradTop, gradMid, gradBottom)))
                .testTag("music_now_playing_sheet"),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
            ) {
                AnimatedContent(
                    targetState = state.nowPlayingTab,
                    transitionSpec = {
                        if (sheetReducedMotion) {
                            fadeIn(tween(90)) togetherWith fadeOut(tween(70))
                        } else {
                            fadeIn(VaultlineMotion.effectsSpring()) togetherWith fadeOut(VaultlineMotion.fastEffectsSpring())
                        }
                    },
                    modifier = Modifier.weight(1f),
                    label = "now_playing_tab",
                ) { tab ->
                    when (tab) {
                        NowPlayingTab.SONG -> {
                            SongFullBleedPane(
                                track = track,
                                state = state,
                                isLiked = isLiked,
                                gradMid = gradMid,
                                onDismissDrag = ::applySheetDismissDrag,
                                onDismissDragEnd = ::finishSheetDismissDrag,
                                onResetDismissDrag = { finishSheetDismissDrag(0f, Long.MAX_VALUE, canceled = false) },
                                onToggleLike = {
                                    if (lib.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    vm.toggleLike(track)
                                },
                                onOpenMore = { showMoreSheet = true },
                                onOpenStats = { vm.setStreamStatsSheetOpen(true) },
                                onOpenLyrics = { vm.setNowPlayingTab(NowPlayingTab.LYRICS) },
                                onOpenArtist = track.artistId?.let { id -> { vm.openArtistById(id, track.artist) } },
                                onRetry = vm::retryCurrentTrack,
                                onSignIn = vm::openLoginSheet,
                                controlTint = controlTint,
                            )
                        }

                        NowPlayingTab.LYRICS -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .statusBarsPadding(),
                            ) {
                                DragPillHeader(
                                    onDragDown = ::applySheetDismissDrag,
                                    onDragEnd = ::finishSheetDismissDrag,
                                    onTap = { vm.setNowPlayingOpen(false) },
                                )
                                CompactTrackHeader(
                                    track = track,
                                    isLiked = isLiked,
                                    showShareInsteadOfMore = isFullscreenLyrics,
                                    onArtworkClick = { vm.setNowPlayingTab(NowPlayingTab.SONG) },
                                    onToggleLike = { vm.toggleLike(track) },
                                    onOpenMore = { showMoreSheet = true },
                                    onShare = { shareMusicTrack(context, track) },
                                )
                                LyricsPane(
                                    state = state,
                                    vm = vm,
                                    isFullscreen = isFullscreenLyrics,
                                    onToggleFullscreen = { isFullscreenLyrics = !isFullscreenLyrics },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        NowPlayingTab.QUEUE -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .statusBarsPadding(),
                            ) {
                                DragPillHeader(
                                    onDragDown = ::applySheetDismissDrag,
                                    onDragEnd = ::finishSheetDismissDrag,
                                    onTap = { vm.setNowPlayingOpen(false) },
                                )
                                CompactTrackHeader(
                                    track = track,
                                    isLiked = isLiked,
                                    showShareInsteadOfMore = false,
                                    onArtworkClick = { vm.setNowPlayingTab(NowPlayingTab.SONG) },
                                    onToggleLike = { vm.toggleLike(track) },
                                    onOpenMore = { showMoreSheet = true },
                                    onShare = { shareMusicTrack(context, track) },
                                )
                                QueuePane(
                                    state = state,
                                    vm = vm,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // Shared lower Apple-Music controls area (collapses cleanly in fullscreen lyrics!)
                AnimatedVisibility(
                    visible = !(state.nowPlayingTab == NowPlayingTab.LYRICS && isFullscreenLyrics),
                    enter = fadeIn(tween(200)) + expandVertically(expandFrom = Alignment.Bottom),
                    exit = fadeOut(tween(150)) + shrinkVertically(shrinkTowards = Alignment.Bottom),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Underlined "Lyrics by <source>" caption right above scrubber in Lyrics view (tap to configure provider)
                        if (state.nowPlayingTab == NowPlayingTab.LYRICS && !state.lyricsSource.isNullOrBlank()) {
                            Text(
                                text = stringResource(R.string.music_lyrics_by, state.lyricsSource),
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.62f),
                                textDecoration = TextDecoration.Underline,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        vm.setNowPlayingOpen(false)
                                        vm.setMusicSettingsSheetOpen(true)
                                    }
                                    .padding(vertical = 12.dp)
                                    .testTag("music_lyrics_source_caption"),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        // Flat Apple-Music progress bar scrubber with subtle SponsorBlock markers
                        AppleMusicScrubber(
                            trackId = track.videoId,
                            positionMs = state.positionMs,
                            durationMs = state.durationMs,
                            sponsorSegments = if (state.library.sponsorBlockEnabled) state.sponsorSegments else emptyList(),
                            showTotalDuration = lib.showTotalDuration,
                            onSeekTo = vm::seekTo,
                        )

                        Spacer(Modifier.height(10.dp))

                        // HUGE bare white transport icons (ZERO circular play button halo!)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = {
                                    if (lib.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    vm.skipPrevious()
                                },
                                modifier = Modifier
                                    .size(64.dp)
                                    .testTag("music_player_prev"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FastRewind,
                                    contentDescription = stringResource(R.string.music_action_previous),
                                    tint = controlTint,
                                    modifier = Modifier.size(48.dp),
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (lib.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    vm.togglePlayPause()
                                },
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.92f))
                                    .testTag("music_player_play_pause"),
                            ) {
                                if (state.isBuffering) {
                                    CircularProgressIndicator(
                                        color = gradBottom,
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(38.dp),
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = stringResource(if (state.isPlaying) R.string.action_pause else R.string.action_resume),
                                        tint = gradBottom,
                                        modifier = Modifier.size(40.dp),
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    if (lib.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    vm.skipNext()
                                },
                                modifier = Modifier
                                    .size(64.dp)
                                    .testTag("music_player_next"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FastForward,
                                    contentDescription = stringResource(R.string.music_action_next),
                                    tint = controlTint,
                                    modifier = Modifier.size(48.dp),
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        // Real hardware AudioManager.STREAM_MUSIC volume slider (Screenshots 1 & 3)
                        SystemVolumeSlider()

                        Spacer(Modifier.height(10.dp))

                        // Bare 3-icon bottom bar (NO capsule dock!)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceAround,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BottomPlayerIconButton(
                                icon = Icons.Outlined.Lyrics,
                                contentDescription = stringResource(R.string.music_lyrics_tab),
                                active = state.nowPlayingTab == NowPlayingTab.LYRICS,
                                onClick = {
                                    val next = if (state.nowPlayingTab == NowPlayingTab.LYRICS) {
                                        NowPlayingTab.SONG
                                    } else {
                                        NowPlayingTab.LYRICS
                                    }
                                    vm.setNowPlayingTab(next)
                                },
                                testTag = "music_tab_lyrics_btn",
                            )
                            BottomPlayerIconButton(
                                icon = Icons.Rounded.Podcasts,
                                contentDescription = stringResource(R.string.music_audio_output_fx),
                                active = state.eqEnabled || state.fxPreset != AudioFxPreset.NORMAL,
                                onClick = { showFxSheet = true },
                                testTag = "music_tab_fx_btn",
                            )
                            BottomPlayerIconButton(
                                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                                contentDescription = stringResource(R.string.music_queue_tab),
                                active = state.nowPlayingTab == NowPlayingTab.QUEUE,
                                onClick = {
                                    val next = if (state.nowPlayingTab == NowPlayingTab.QUEUE) {
                                        NowPlayingTab.SONG
                                    } else {
                                        NowPlayingTab.QUEUE
                                    }
                                    vm.setNowPlayingTab(next)
                                },
                                testTag = "music_tab_queue_btn",
                            )
                        }

                        // Label output audio manusiawi; nama client/teknis tinggal di Stats for Nerds.
                        val outputDeviceLabel = state.audioOutputInfo
                            .substringAfter("AudioTrack · ", "")
                            .substringBefore(" · ")
                            .takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.music_output_phone_speaker)
                        Text(
                            text = outputDeviceLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.50f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
                        )
                    }
                }
            }
        }
    }

    if (showMoreSheet) {
        MoreOptionsSheet(
            track = track,
            state = state,
            palette = palette,
            onDismiss = { showMoreSheet = false },
            onAddToPlaylist = { showAddPlaylistDialog = true },
            onDownloadOffline = { vm.downloadTrackOffline(track) },
            onShare = { shareMusicTrack(context, track) },
            onOpenFx = { showFxSheet = true },
            onOpenSleep = { showSleepSheet = true },
            onOpenStats = { vm.setStreamStatsSheetOpen(true) },
            onToggleDislike = { vm.toggleDislike(track) },
            onOpenArtist = track.artistId?.let { id -> { vm.openArtistById(id, track.artist) } },
            onOpenAlbum = track.albumId?.let { id -> { vm.openAlbumById(id, track.album ?: track.title, track.thumbnailUrl) } },
            onToggleBlur = vm::toggleBlurInactiveLyrics,
            onRefreshLyrics = vm::refreshLyrics,
        )
    }

    if (state.showStreamStatsSheet) {
        StatsForNerdsSheet(
            state = state,
            palette = palette,
            onDismiss = { vm.setStreamStatsSheetOpen(false) },
        )
    }

    if (showFxSheet) {
        AudioFxBottomSheet(
            state = state,
            vm = vm,
            palette = palette,
            onDismiss = { showFxSheet = false },
        )
    }

    if (showSleepSheet) {
        SleepTimerBottomSheet(
            state = state,
            vm = vm,
            palette = palette,
            onDismiss = { showSleepSheet = false },
        )
    }

    if (showAddPlaylistDialog) {
        AddToPlaylistDialog(
            tracks = listOf(track),
            playlists = state.library.playlists,
            accountPlaylists = state.library.syncedAccountPlaylists,
            isSignedIn = state.account.isSignedIn,
            onDismiss = { showAddPlaylistDialog = false },
            onAdd = { pid ->
                vm.addTrackToPlaylist(pid, track)
                showAddPlaylistDialog = false
            },
            onCreateAndAdd = { name ->
                vm.createPlaylistAndAddTrack(name, track)
                showAddPlaylistDialog = false
            },
            palette = palette,
        )
    }
}

@Composable
private fun SongFullBleedPane(
    track: MusicTrack,
    state: MusicUiState,
    isLiked: Boolean,
    gradMid: Color,
    onDismissDrag: (Float) -> Unit,
    onDismissDragEnd: (velocityY: Float, idleMs: Long, canceled: Boolean) -> Unit,
    onResetDismissDrag: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenMore: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenArtist: (() -> Unit)?,
    onRetry: () -> Unit,
    onSignIn: () -> Unit,
    controlTint: Color = Color.White,
) {
    val stereoLabel = stringResource(R.string.music_channel_stereo)
    val monoLabel = stringResource(R.string.music_channel_mono)
    val specLine = remember(state.streamStats, state.audioStreamInfo, stereoLabel, monoLabel) {
        formatAudioSpecLine(state.streamStats, stereoLabel, monoLabel)
            .ifBlank { state.audioStreamInfo.orEmpty() }
    }

    val isOffline = state.library.offlinePaths.containsKey(track.videoId)
    val localBadgeLabel = stringResource(R.string.music_badge_local)
    val offlineBadgeLabel = stringResource(R.string.music_badge_offline)
    val contextBadge: String? = remember(isOffline, track.localUri, state.fxPreset, state.streamStats, localBadgeLabel, offlineBadgeLabel) {
        when {
            track.localUri != null -> localBadgeLabel
            isOffline -> offlineBadgeLabel
            state.fxPreset != AudioFxPreset.NORMAL -> state.fxPreset.name.lowercase().replaceFirstChar { it.titlecase() }
            else -> null
        }
    }

    val offsetMs = state.library.lyricOffsets[track.videoId] ?: 0L
    val effectivePos = (state.positionMs + offsetMs).coerceAtLeast(0L)
    val currentLyricPreview = remember(state.lyrics, effectivePos) {
        if (state.lyrics.isEmpty()) null
        else state.lyrics[activeLyricIndex(state.lyrics, effectivePos)].text
    }

    val playingFromSource = remember(track.album, state.activeSubTab, state.account.isSignedIn) {
        track.album?.takeIf { it.isNotBlank() } ?: track.artist.ifBlank { "YouTube Music" }
    }

    val isCentered = state.library.playerLayout == PlayerLayoutStyle.CENTERED || !state.library.fullscreenCoverArt

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        if (isCentered) {
            val coverWidth = (maxWidth - if (state.library.fullscreenCoverArt) 40.dp else 72.dp).coerceIn(190.dp, 360.dp)
            val coverModifier = if (state.library.coverArt4By3) {
                Modifier.width(coverWidth).aspectRatio(4f / 3f)
            } else {
                Modifier.size(coverWidth.coerceAtMost(minOf(maxHeight * 0.44f, 340.dp)))
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .pointerInput(track.videoId) {
                        val tracker = VelocityTracker()
                        var lastMoveMs = 0L
                        detectVerticalDragGestures(
                            onDragStart = {
                                tracker.resetTracking()
                                lastMoveMs = SystemClock.uptimeMillis()
                            },
                            onDragEnd = {
                                val vy = tracker.calculateVelocity().y
                                val idle = (SystemClock.uptimeMillis() - lastMoveMs).coerceAtLeast(0L)
                                onDismissDragEnd(vy, idle, false)
                            },
                            onDragCancel = { onDismissDragEnd(0f, Long.MAX_VALUE, true) },
                            onVerticalDrag = { change, dragAmount ->
                                tracker.addPosition(change.uptimeMillis, change.position)
                                lastMoveMs = SystemClock.uptimeMillis()
                                onDismissDrag(dragAmount)
                            },
                        )
                    }
                    .padding(start = 24.dp, end = 24.dp, bottom = 148.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                DragPillHeader(
                    onDragDown = onDismissDrag,
                    onDragEnd = onDismissDragEnd,
                    onTap = {},
                )
                Text(
                    text = stringResource(R.string.music_playing_from, playingFromSource),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.weight(1f))
                Surface(
                    shape = vaultSheetShape(),
                    shadowElevation = 0.dp,
                    color = Color.Black.copy(alpha = 0.25f),
                    modifier = coverModifier,
                ) {
                    MusicArtwork(
                        url = track.thumbnailUrl,
                        contentDescription = track.title,
                        modifier = Modifier.fillMaxSize(),
                        iconSize = 72.dp,
                        contentScale = ContentScale.Crop,
                    )
                }
                Spacer(Modifier.weight(1f))
                if (specLine.isNotBlank()) {
                    Text(
                        text = specLine,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                        color = Color.White.copy(alpha = 0.68f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenStats)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("music_audio_spec_line"),
                    )
                }
                if (!contextBadge.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(vaultControlShape())
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable(onClick = onOpenStats)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("music_source_badge"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.90f),
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = contextBadge,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        } else {
            val artHeight = if (state.library.coverArt4By3) {
                (maxWidth * 0.75f).coerceIn(220.dp, 380.dp)
            } else {
                (maxHeight * 0.64f).coerceIn(240.dp, 460.dp)
            }

            // Full-bleed edge-to-edge top artwork fading smoothly downward into dark album gradient
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(artHeight)
                    .align(Alignment.TopCenter)
                    .pointerInput(track.videoId) {
                        val tracker = VelocityTracker()
                        var lastMoveMs = 0L
                        detectVerticalDragGestures(
                            onDragStart = {
                                tracker.resetTracking()
                                lastMoveMs = SystemClock.uptimeMillis()
                            },
                            onDragEnd = {
                                val vy = tracker.calculateVelocity().y
                                val idle = (SystemClock.uptimeMillis() - lastMoveMs).coerceAtLeast(0L)
                                onDismissDragEnd(vy, idle, false)
                            },
                            onDragCancel = { onDismissDragEnd(0f, Long.MAX_VALUE, true) },
                            onVerticalDrag = { change, dragAmount ->
                                tracker.addPosition(change.uptimeMillis, change.position)
                                lastMoveMs = SystemClock.uptimeMillis()
                                onDismissDrag(dragAmount)
                            },
                        )
                    },
            ) {
                MusicArtwork(
                    url = track.thumbnailUrl,
                    contentDescription = track.title,
                    modifier = Modifier.fillMaxSize(),
                    iconSize = 72.dp,
                    contentScale = ContentScale.Crop,
                )
                // Subtle top scrim for "Playing from ..." caption legibility
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.48f), Color.Transparent),
                            ),
                        ),
                )
                // Smooth bottom fade into dark album gradient
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.50f)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.42f to gradMid.copy(alpha = 0.42f),
                                0.78f to gradMid.copy(alpha = 0.88f),
                                1.0f to gradMid,
                            ),
                        ),
                )
                Text(
                    text = stringResource(R.string.music_playing_from, playingFromSource),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(top = 12.dp, start = 24.dp, end = 24.dp)
                        .align(Alignment.TopCenter),
                )
            }
        }

        // Foreground lower info pinned cleanly right above scrubber
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!isCentered) {
                if (specLine.isNotBlank()) {
                    Text(
                        text = specLine,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                        color = Color.White.copy(alpha = 0.68f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenStats)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("music_audio_spec_line"),
                    )
                }

                if (!contextBadge.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(vaultControlShape())
                            .background(Color.White.copy(alpha = 0.09f))
                            .clickable(onClick = onOpenStats)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("music_source_badge"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.90f),
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = contextBadge,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 1,
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
            }

            // Honest error banner ONLY when playback genuinely failed
            if (state.playbackError != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF2B181A).copy(alpha = 0.92f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .testTag("music_error_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = Color(0xFFFF8A80),
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = state.playbackError,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onRetry,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = Color(0xFF141418),
                                ),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("music_error_retry_btn"),
                            ) {
                                Text(stringResource(R.string.music_retry), fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = onOpenStats,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("music_error_diag_btn"),
                            ) {
                                Text(stringResource(R.string.music_diagnostics_button), color = Color.White, fontSize = 12.sp)
                            }
                            if (state.isBotCheckError && !state.account.isSignedIn) {
                                OutlinedButton(
                                    onClick = onSignIn,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(stringResource(R.string.music_sign_in), color = Color.White, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            // Title + Artist + bare Star + bare More (•••)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    var npTitleOverflow by remember(track.videoId, track.title) { mutableStateOf(false) }
                    Text(
                        text = track.title,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { npTitleOverflow = it.hasVisualOverflow },
                        modifier = if (npTitleOverflow) {
                            Modifier.basicMarquee(iterations = 3, initialDelayMillis = 1800, velocity = 28.dp)
                        } else {
                            Modifier
                        },
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = track.artist,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Normal,
                        color = Color.White.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (onOpenArtist != null) {
                            Modifier.clickable(onClick = onOpenArtist)
                        } else {
                            Modifier
                        },
                    )
                }
                IconButton(
                    onClick = onToggleLike,
                    modifier = Modifier.testTag("music_player_like_btn"),
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = stringResource(
                            if (isLiked) R.string.music_action_liked else R.string.music_action_like,
                        ),
                        tint = controlTint,
                        modifier = Modifier.size(28.dp),
                    )
                }
                IconButton(
                    onClick = onOpenMore,
                    modifier = Modifier.testTag("music_player_more_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = stringResource(R.string.music_action_more),
                        tint = controlTint,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            if (!state.library.hideLyricsPreview) {
                Spacer(Modifier.height(8.dp))

                // Single-line live synced lyric preview row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenLyrics)
                        .padding(vertical = 8.dp)
                        .testTag("music_lyric_preview_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = currentLyricPreview ?: if (state.isLoadingLyrics) {
                            stringResource(R.string.music_lyrics_loading)
                        } else {
                            stringResource(R.string.music_lyrics_tab)
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (currentLyricPreview != null) {
                            Color.White.copy(alpha = 0.88f)
                        } else {
                            Color.White.copy(alpha = 0.50f)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = stringResource(R.string.music_lyrics_tab),
                        tint = Color.White.copy(alpha = 0.68f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            } else {
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun DragPillHeader(
    onDragDown: (Float) -> Unit,
    onDragEnd: (velocityY: Float, idleMs: Long, canceled: Boolean) -> Unit,
    onTap: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .pointerInput(Unit) {
                val tracker = VelocityTracker()
                var lastMoveMs = 0L
                detectVerticalDragGestures(
                    onDragStart = {
                        tracker.resetTracking()
                        lastMoveMs = SystemClock.uptimeMillis()
                    },
                    onDragEnd = {
                        val vy = tracker.calculateVelocity().y
                        val idle = (SystemClock.uptimeMillis() - lastMoveMs).coerceAtLeast(0L)
                        onDragEnd(vy, idle, false)
                    },
                    onDragCancel = { onDragEnd(0f, Long.MAX_VALUE, true) },
                    onVerticalDrag = { change, dragAmount ->
                        tracker.addPosition(change.uptimeMillis, change.position)
                        lastMoveMs = SystemClock.uptimeMillis()
                        onDragDown(dragAmount)
                    },
                )
            }
            .clickable(onClick = onTap)
            .padding(top = 8.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 40.dp, height = 4.dp)
                .clip(vaultTagShape())
                .background(Color.White.copy(alpha = 0.45f)),
        )
    }
}

@Composable
private fun CompactTrackHeader(
    track: MusicTrack,
    isLiked: Boolean,
    showShareInsteadOfMore: Boolean,
    onArtworkClick: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenMore: () -> Unit,
    onShare: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MusicArtwork(
            url = track.thumbnailUrl,
            contentDescription = track.title,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onArtworkClick),
            iconSize = 20.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist,
                fontSize = 14.sp,
                color = Color.White.copy(alpha = 0.65f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(
            onClick = onToggleLike,
            modifier = Modifier.testTag("music_header_like_btn"),
        ) {
            Icon(
                imageVector = if (isLiked) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                contentDescription = stringResource(
                    if (isLiked) R.string.music_action_liked else R.string.music_action_like,
                ),
                tint = Color.White,
                modifier = Modifier.size(26.dp),
            )
        }
        if (showShareInsteadOfMore) {
            IconButton(
                onClick = onShare,
                modifier = Modifier.testTag("music_header_share_btn"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.IosShare,
                    contentDescription = stringResource(R.string.music_action_share),
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
        } else {
            IconButton(
                onClick = onOpenMore,
                modifier = Modifier.testTag("music_header_more_btn"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = stringResource(R.string.music_action_more),
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

@Composable
private fun AppleMusicScrubber(
    trackId: String = "",
    positionMs: Long,
    durationMs: Long,
    sponsorSegments: List<SponsorBlockSegment> = emptyList(),
    showTotalDuration: Boolean = false,
    onSeekTo: (Long) -> Unit,
) {
    var isDragging by remember(trackId) { mutableStateOf(false) }
    var dragFraction by remember(trackId) { mutableFloatStateOf(0f) }

    val fraction = if (isDragging) {
        dragFraction
    } else if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val trackHeightDp by animateDpAsState(
        targetValue = if (isDragging) 9.dp else 5.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "scrub_h",
    )
    val shownMs = if (isDragging && durationMs > 0L) (dragFraction * durationMs).toLong() else positionMs
    val remainingMs = (durationMs - shownMs).coerceAtLeast(0L)

    val currentDurationMs by rememberUpdatedState(durationMs)
    val currentPositionMs by rememberUpdatedState(positionMs)
    val currentOnSeekTo by rememberUpdatedState(onSeekTo)
    val seekBackLabel = stringResource(R.string.music_seek_back_10s)
    val seekForwardLabel = stringResource(R.string.music_seek_forward_10s)

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val dur = currentDurationMs
                        if (dur > 0L && size.width > 0) {
                            val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            currentOnSeekTo((f * dur).toLong())
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            val dur = currentDurationMs
                            if (dur > 0L && size.width > 0) {
                                isDragging = true
                                dragFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            }
                        },
                        onDragEnd = {
                            val dur = currentDurationMs
                            if (isDragging && dur > 0L) {
                                currentOnSeekTo((dragFraction * dur).toLong())
                            }
                            isDragging = false
                        },
                        onDragCancel = { isDragging = false },
                        onHorizontalDrag = { change, _ ->
                            val dur = currentDurationMs
                            if (dur > 0L && size.width > 0) {
                                change.consume()
                                dragFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            }
                        },
                    )
                }
                .semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                    if (currentDurationMs > 0L) {
                        customActions = listOf(
                            CustomAccessibilityAction(seekBackLabel) {
                                currentOnSeekTo((currentPositionMs - 10_000L).coerceIn(0L, currentDurationMs))
                                true
                            },
                            CustomAccessibilityAction(seekForwardLabel) {
                                currentOnSeekTo((currentPositionMs + 10_000L).coerceIn(0L, currentDurationMs))
                                true
                            },
                        )
                    }
                }
                .testTag("music_player_scrubber"),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeightDp),
            ) {
                val h = size.height
                val r = CornerRadius(h / 2f, h / 2f)
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.24f),
                    size = Size(size.width, h),
                    cornerRadius = r,
                )
                val filledW = (size.width * fraction).coerceIn(0f, size.width)
                if (filledW > 0f) {
                    drawRoundRect(
                        color = if (isDragging) Color.White else Color.White.copy(alpha = 0.78f),
                        size = Size(filledW, h),
                        cornerRadius = r,
                    )
                }
                if (durationMs > 0L && sponsorSegments.isNotEmpty()) {
                    sponsorSegments.forEach { seg ->
                        val startF = (seg.startMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                        val endF = (seg.endMs.toFloat() / durationMs.toFloat()).coerceIn(startF, 1f)
                        val segW = (endF - startF) * size.width
                        if (segW > 2f) {
                            val segColor = when (seg.category) {
                                "sponsor" -> Color(0xFFFFB300)
                                "intro" -> Color(0xFF4FC3F7)
                                "outro" -> Color(0xFFBA68C8)
                                "music_offtopic" -> Color(0xFF81C784)
                                else -> Color(0xFFFFCA28)
                            }.copy(alpha = 0.72f)
                            drawRoundRect(
                                color = segColor,
                                topLeft = Offset(startF * size.width, 0f),
                                size = Size(segW, h),
                                cornerRadius = r,
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatMusicTime(shownMs),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = 0.75f),
            )
            Text(
                text = when {
                    durationMs <= 0L -> "0:00"
                    showTotalDuration -> formatMusicTime(durationMs)
                    else -> "-${formatMusicTime(remainingMs)}"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = 0.75f),
            )
        }
    }
}

@Composable
private fun SystemVolumeSlider() {
    val context = LocalContext.current
    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val maxVolume = remember(audioManager) {
        audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
    }
    var volumeFraction by remember(audioManager) {
        val cur = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 8
        mutableFloatStateOf((cur.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f))
    }
    var isDragging by remember { mutableStateOf(false) }

    DisposableEffect(context, audioManager) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (!isDragging && audioManager != null) {
                    val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                    volumeFraction = (cur.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f)
                }
            }
        }
        val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
        runCatching {
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    val trackHeightDp by animateDpAsState(
        targetValue = if (isDragging) 9.dp else 5.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "vol_h",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("music_volume_slider"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = if (volumeFraction <= 0.01f) {
                Icons.AutoMirrored.Rounded.VolumeMute
            } else {
                Icons.AutoMirrored.Rounded.VolumeDown
            },
            contentDescription = stringResource(R.string.music_volume_control),
            tint = Color.White.copy(alpha = 0.65f),
            modifier = Modifier.size(20.dp),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(28.dp)
                .pointerInput(audioManager, maxVolume) {
                    detectTapGestures { offset ->
                        if (size.width > 0) {
                            val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            volumeFraction = f
                            runCatching {
                                audioManager?.setStreamVolume(
                                    AudioManager.STREAM_MUSIC,
                                    (f * maxVolume).roundToInt(),
                                    0,
                                )
                            }
                        }
                    }
                }
                .pointerInput(audioManager, maxVolume) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            if (size.width > 0) {
                                isDragging = true
                                val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                volumeFraction = f
                                runCatching {
                                    audioManager?.setStreamVolume(
                                        AudioManager.STREAM_MUSIC,
                                        (f * maxVolume).roundToInt(),
                                        0,
                                    )
                                }
                            }
                        },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false },
                        onHorizontalDrag = { change, _ ->
                            if (size.width > 0) {
                                val f = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                volumeFraction = f
                                runCatching {
                                    audioManager?.setStreamVolume(
                                        AudioManager.STREAM_MUSIC,
                                        (f * maxVolume).roundToInt(),
                                        0,
                                    )
                                }
                            }
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeightDp),
            ) {
                val h = size.height
                val r = CornerRadius(h / 2f, h / 2f)
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.24f),
                    size = Size(size.width, h),
                    cornerRadius = r,
                )
                val filledW = (size.width * volumeFraction).coerceIn(0f, size.width)
                if (filledW > 0f) {
                    drawRoundRect(
                        color = if (isDragging) Color.White else Color.White.copy(alpha = 0.78f),
                        size = Size(filledW, h),
                        cornerRadius = r,
                    )
                }
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = stringResource(R.string.music_volume_control),
            tint = Color.White.copy(alpha = 0.65f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun BottomPlayerIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(52.dp)
            .testTag(testTag),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (active) Color.White.copy(alpha = 0.26f) else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) Color.White else Color.White.copy(alpha = 0.68f),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

private fun shareMusicTrack(context: Context, track: MusicTrack) {
    val shareText = if (track.localUri != null) {
        "${track.title} — ${track.artist}"
    } else {
        "${track.title} — ${track.artist}\nhttps://music.youtube.com/watch?v=${track.videoId}"
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, track.title)
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, track.title))
    }
}

@Composable
fun AddToPlaylistDialog(
    tracks: List<MusicTrack>,
    playlists: List<MusicPlaylist>,
    accountPlaylists: List<MusicBrowseItem> = emptyList(),
    isSignedIn: Boolean = false,
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit,
    onCreateAndAdd: (String) -> Unit,
    palette: ArtworkPalette? = null,
) {
    // Key per kumpulan track: dialog yang sama dipakai ulang buat track berbeda tidak boleh
    // mewarisi nama playlist yang diketik dari sesi sebelumnya.
    var newName by remember(tracks) { mutableStateOf("") }
    val bgColor = palette?.let { lerp(it.deep, Color(0xFF141418), 0.72f) } ?: MaterialTheme.colorScheme.surfaceContainerHigh
    val fgColor = if (palette != null) Color.White else MaterialTheme.colorScheme.onSurface
    val subColor = if (palette != null) Color.White.copy(alpha = 0.68f) else MaterialTheme.colorScheme.onSurfaceVariant
    val rowColor = if (palette != null) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceContainer
    val btnColor = if (palette != null) Color.White else MaterialTheme.colorScheme.primary
    val btnContent = if (palette != null) Color(0xFF121215) else MaterialTheme.colorScheme.onPrimary

    val summaryLabel = when {
        tracks.size == 1 -> tracks.first().title
        tracks.size > 1 -> stringResource(R.string.music_tracks_count, tracks.size)
        else -> ""
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        containerColor = bgColor,
        title = {
            Column {
                Text(
                    text = stringResource(R.string.music_add_to_playlist),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = fgColor,
                )
                if (summaryLabel.isNotBlank()) {
                    Text(
                        text = summaryLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = subColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = { Text(stringResource(R.string.music_playlist_name_hint), color = subColor) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = fgColor,
                            unfocusedTextColor = fgColor,
                            focusedBorderColor = btnColor,
                            unfocusedBorderColor = subColor.copy(alpha = 0.4f),
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("music_add_playlist_name_input"),
                    )
                    Button(
                        onClick = {
                            val clean = newName.trim()
                            if (clean.isNotEmpty()) {
                                onCreateAndAdd(clean)
                                newName = ""
                            }
                        },
                        enabled = newName.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = btnColor, contentColor = btnContent),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("music_add_playlist_create_btn"),
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.music_new_playlist),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (isSignedIn) {
                    Text(
                        text = stringResource(R.string.music_playlist_create_account_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = subColor,
                    )
                }
                if (accountPlaylists.isNotEmpty() || playlists.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (accountPlaylists.isNotEmpty()) {
                            item(key = "hdr_account_pl") {
                                Text(
                                    text = stringResource(R.string.music_account_playlists),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = subColor,
                                    modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                                )
                            }
                            items(accountPlaylists, key = { "acct_${it.id}" }) { pl ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(rowColor)
                                        .clickable { onAdd(pl.id) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                        .testTag("music_add_account_playlist_row_${pl.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(
                                            Icons.Outlined.CloudQueue,
                                            contentDescription = null,
                                            tint = btnColor,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = pl.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = fgColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = pl.subtitle.ifBlank { stringResource(R.string.music_playlist_account_badge) },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = subColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Icon(Icons.Rounded.Add, contentDescription = null, tint = btnColor, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                        if (playlists.isNotEmpty()) {
                            item(key = "hdr_local_pl") {
                                Text(
                                    text = stringResource(R.string.music_local_playlists),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = subColor,
                                    modifier = Modifier.padding(top = if (accountPlaylists.isNotEmpty()) 8.dp else 4.dp, bottom = 2.dp),
                                )
                            }
                            items(playlists, key = { it.id }) { pl ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(rowColor)
                                        .clickable { onAdd(pl.id) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                        .testTag("music_add_playlist_row_${pl.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = pl.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = fgColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = stringResource(R.string.music_tracks_count, pl.tracks.size),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = subColor,
                                        )
                                    }
                                    Icon(Icons.Rounded.Add, contentDescription = null, tint = btnColor, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel), color = fgColor.copy(alpha = 0.85f))
            }
        },
    )
}
