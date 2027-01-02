/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.theme

/**
 * Preset animasi spring, transisi tab/detail sadar reduced-motion, pressScale, dan staggeredEntrance yang otomatis matiin delay di permukaan frekuensi tinggi biar UI kerasa sigap tanpa nunggu animasi basi.
 */

import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

/** Scales expansion/panel duration proportionally with travel delta while clamping to a crisp window. */
fun deltaScaledDurationMs(
    deltaPx: Float,
    minMs: Int = 150,
    maxMs: Int = 270,
    referenceSpanPx: Float = 420f,
): Int {
    if (referenceSpanPx <= 0f) return minMs
    val t = (abs(deltaPx) / referenceSpanPx).coerceIn(0f, 1f)
    return (minMs + (maxMs - minMs) * t).roundToInt().coerceIn(minMs, maxMs)
}

object VaultlineMotion {
    fun <T> spatialSpring() = spring<T>(
        dampingRatio = 0.72f,
        stiffness = 380f,
    )

    fun <T> fastSpatialSpring() = spring<T>(
        dampingRatio = 0.68f,
        stiffness = 800f,
    )

    fun <T> slowSpatialSpring() = spring<T>(
        dampingRatio = 0.80f,
        stiffness = 220f,
    )

    fun <T> snappySpring() = spring<T>(
        dampingRatio = 0.66f,
        stiffness = Spring.StiffnessMedium,
    )

    fun <T> effectsSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )

    fun <T> fastEffectsSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 1600f,
    )

    val intOffsetSpring = spring<IntOffset>(
        dampingRatio = 0.82f,
        stiffness = Spring.StiffnessMediumLow,
    )

    fun tabTransition(direction: Int, reducedMotion: Boolean = false) =
        if (reducedMotion) {
            fadeIn(animationSpec = tween(110)) togetherWith fadeOut(animationSpec = tween(90))
        } else {
            (fadeIn(animationSpec = effectsSpring()) +
                slideInHorizontally(animationSpec = intOffsetSpring) { width ->
                    (width / 10) * direction
                }) togetherWith
                (fadeOut(animationSpec = fastEffectsSpring()) +
                    slideOutHorizontally(animationSpec = intOffsetSpring) { width ->
                        -(width / 14) * direction
                    })
        }

    fun detailPushTransition(reducedMotion: Boolean = false) =
        if (reducedMotion) {
            fadeIn(animationSpec = tween(110)) togetherWith fadeOut(animationSpec = tween(90))
        } else {
            (fadeIn(animationSpec = effectsSpring()) +
                slideInHorizontally(animationSpec = intOffsetSpring) { width -> width / 4 } +
                scaleIn(initialScale = 0.985f, animationSpec = spatialSpring())) togetherWith
                (fadeOut(animationSpec = fastEffectsSpring()) +
                    slideOutHorizontally(animationSpec = intOffsetSpring) { width -> -width / 12 } +
                    scaleOut(targetScale = 0.985f, animationSpec = effectsSpring()))
        }

    fun detailPopTransition(reducedMotion: Boolean = false) =
        if (reducedMotion) {
            fadeIn(animationSpec = tween(110)) togetherWith fadeOut(animationSpec = tween(90))
        } else {
            (fadeIn(animationSpec = effectsSpring()) +
                slideInHorizontally(animationSpec = intOffsetSpring) { width -> -width / 12 } +
                scaleIn(initialScale = 0.985f, animationSpec = spatialSpring())) togetherWith
                (fadeOut(animationSpec = fastEffectsSpring()) +
                    slideOutHorizontally(animationSpec = intOffsetSpring) { width -> width / 4 } +
                    scaleOut(targetScale = 0.985f, animationSpec = effectsSpring()))
        }
}

fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.968f,
): Modifier = composed {
    val reducedMotion = rememberReducedMotion()
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) pressedScale else 1f,
        animationSpec = VaultlineMotion.snappySpring(),
        label = "press_scale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun Modifier.staggeredEntrance(
    index: Int,
    maxDelayMs: Long = 220L,
    isHighFrequencySurface: Boolean = false,
): Modifier {
    val reducedMotion = rememberReducedMotion()
    val clampedDelay = staggerDelayMs(
        index = index,
        isHighFrequencySurface = isHighFrequencySurface || reducedMotion,
        maxDelayMs = maxDelayMs,
    )
    if (isHighFrequencySurface || reducedMotion) return this
    var visible by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (clampedDelay > 0L) delay(clampedDelay)
        visible = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = VaultlineMotion.effectsSpring(),
        label = "entrance_alpha",
    )
    val offsetY by animateFloatAsState(
        targetValue = if (visible) 0f else 18f,
        animationSpec = VaultlineMotion.spatialSpring(),
        label = "entrance_y",
    )
    return graphicsLayer {
        this.alpha = alpha
        translationY = offsetY
    }
}

/** Stagger untuk permukaan: frekuensi tinggi (list/tab/chat) SELALU 0 ms. */
fun staggerDelayMs(index: Int, isHighFrequencySurface: Boolean, stepMs: Long = 36L, maxDelayMs: Long = 220L): Long {
    if (isHighFrequencySurface || index <= 0) return 0L
    return (index.toLong() * stepMs).coerceAtMost(maxDelayMs)
}
