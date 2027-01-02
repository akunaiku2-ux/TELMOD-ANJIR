/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package com.example.ui.theme

/**
 * Preset animasi spring, transisi tab/detail, pressScale, sama staggeredEntrance di Compose biar tiap interaksi terasa kenyal dan mulus, bukan kaku kayak pindah slide PowerPoint bahahaha.
 */

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.delay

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

    fun tabTransition(direction: Int) =
        (fadeIn(animationSpec = tween(220)) +
            slideInHorizontally(animationSpec = intOffsetSpring) { width ->
                (width / 10) * direction
            }) togetherWith
            (fadeOut(animationSpec = tween(150)) +
                slideOutHorizontally(animationSpec = tween(180)) { width ->
                    -(width / 14) * direction
                })

    fun detailPushTransition() =
        (fadeIn(animationSpec = tween(230)) +
            slideInHorizontally(animationSpec = intOffsetSpring) { width -> width / 4 } +
            scaleIn(initialScale = 0.985f, animationSpec = tween(220))) togetherWith
            (fadeOut(animationSpec = tween(160)) +
                slideOutHorizontally(animationSpec = tween(200)) { width -> -width / 12 })

    fun detailPopTransition() =
        (fadeIn(animationSpec = tween(220)) +
            slideInHorizontally(animationSpec = intOffsetSpring) { width -> -width / 12 }) togetherWith
            (fadeOut(animationSpec = tween(170)) +
                slideOutHorizontally(animationSpec = tween(200)) { width -> width / 4 })
}

fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.968f,
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = VaultlineMotion.snappySpring(),
        label = "press_scale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun Modifier.staggeredEntrance(index: Int, maxDelayMs: Long = 220L): Modifier {
    var visible by rememberSaveable { mutableStateOf(false) }
    val clampedDelay = staggerDelayMs(index = index, isHighFrequencySurface = false, maxDelayMs = maxDelayMs)
    LaunchedEffect(Unit) {
        if (clampedDelay > 0L) delay(clampedDelay)
        visible = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 260),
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
