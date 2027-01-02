/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example

/**
 * Unit test deterministik Stage 2 buat ngunci fisika gesture (rubber-band simetris, cutoff diam 50ms, flick-back menang atas jarak, zona tepi sistem 24dp) dan aturan timing Motion.kt tanpa perlu emulator.
 */

import com.example.ui.components.GestureMath
import com.example.ui.components.SwipeReleaseOutcome
import com.example.ui.theme.deltaScaledDurationMs
import com.example.ui.theme.staggerDelayMs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class Stage2MotionAndGestureTest {

    @Test
    fun rubberBandIsSymmetricAndSublinear() {
        val posSmall = GestureMath.rubberBand(overshootPx = 40f, maxExtentPx = 120f)
        val negSmall = GestureMath.rubberBand(overshootPx = -40f, maxExtentPx = 120f)
        val posLarge = GestureMath.rubberBand(overshootPx = 400f, maxExtentPx = 120f)

        assertEquals(posSmall, -negSmall, 0.0001f)
        assertTrue(posSmall > 0f && posSmall < 40f)
        assertTrue(posLarge > posSmall && posLarge < 120f)
        assertEquals(0f, GestureMath.rubberBand(0f, 120f), 0.0001f)
    }

    @Test
    fun pointerCancelAlwaysCancelsEvenPastThreshold() {
        val outcome = GestureMath.resolveReleaseAction(
            offsetPx = 300f,
            rawVelocityPxPerSec = 2400f,
            timeSinceLastMoveMs = 5L,
            distanceThresholdPx = 96f,
            pointerCanceled = true,
        )
        assertEquals(SwipeReleaseOutcome.CANCEL, outcome)
    }

    @Test
    fun restCutoffZeroesVelocityAfterFiftyMillis() {
        assertEquals(1200f, GestureMath.effectiveReleaseVelocity(1200f, timeSinceLastMoveMs = 50L), 0.0001f)
        assertEquals(0f, GestureMath.effectiveReleaseVelocity(1200f, timeSinceLastMoveMs = 51L), 0.0001f)

        val outcome = GestureMath.resolveReleaseAction(
            offsetPx = 40f,
            rawVelocityPxPerSec = 1800f,
            timeSinceLastMoveMs = 80L,
            distanceThresholdPx = 96f,
            velocityThresholdPxPerSec = 900f,
        )
        assertEquals(SwipeReleaseOutcome.CANCEL, outcome)
    }

    @Test
    fun flickBackTowardOriginBeatsDistanceThreshold() {
        val outcomePositive = GestureMath.resolveReleaseAction(
            offsetPx = 140f,
            rawVelocityPxPerSec = -700f,
            timeSinceLastMoveMs = 10L,
            distanceThresholdPx = 96f,
            flickBackThresholdPxPerSec = 500f,
        )
        val outcomeNegative = GestureMath.resolveReleaseAction(
            offsetPx = -140f,
            rawVelocityPxPerSec = 700f,
            timeSinceLastMoveMs = 10L,
            distanceThresholdPx = 96f,
            flickBackThresholdPxPerSec = 500f,
        )
        assertEquals(SwipeReleaseOutcome.CANCEL, outcomePositive)
        assertEquals(SwipeReleaseOutcome.CANCEL, outcomeNegative)
    }

    @Test
    fun forwardMomentumCommitsBeforeDistanceThreshold() {
        val next = GestureMath.resolveReleaseAction(
            offsetPx = -28f,
            rawVelocityPxPerSec = -1150f,
            timeSinceLastMoveMs = 12L,
            distanceThresholdPx = 96f,
            velocityThresholdPxPerSec = 900f,
        )
        val close = GestureMath.resolveReleaseAction(
            offsetPx = 24f,
            rawVelocityPxPerSec = 1200f,
            timeSinceLastMoveMs = 12L,
            distanceThresholdPx = 96f,
            velocityThresholdPxPerSec = 900f,
        )
        assertEquals(SwipeReleaseOutcome.COMMIT_NEGATIVE, next)
        assertEquals(SwipeReleaseOutcome.COMMIT_POSITIVE, close)
    }

    @Test
    fun systemEdgeZoneProtectsBothEdges() {
        assertTrue(GestureMath.isInSystemEdgeZone(xPx = 12f, widthPx = 1080f, edgeZonePx = 72f))
        assertTrue(GestureMath.isInSystemEdgeZone(xPx = 1030f, widthPx = 1080f, edgeZonePx = 72f))
        assertFalse(GestureMath.isInSystemEdgeZone(xPx = 540f, widthPx = 1080f, edgeZonePx = 72f))
    }

    @Test
    fun holdProgressFractionClampsLinearly() {
        assertEquals(0f, GestureMath.holdProgressFraction(-50L, 400L), 0.0001f)
        assertEquals(0.5f, GestureMath.holdProgressFraction(200L, 400L), 0.0001f)
        assertEquals(1f, GestureMath.holdProgressFraction(600L, 400L), 0.0001f)
    }

    @Test
    fun highFrequencyStaggerIsAlwaysZeroAndDeltaDurationClamps() {
        assertEquals(0L, staggerDelayMs(index = 4, isHighFrequencySurface = true))
        assertEquals(0L, staggerDelayMs(index = 0, isHighFrequencySurface = false))
        assertTrue(staggerDelayMs(index = 3, isHighFrequencySurface = false) > 0L)

        assertEquals(150, deltaScaledDurationMs(deltaPx = 0f))
        assertEquals(270, deltaScaledDurationMs(deltaPx = 900f))
        assertTrue(abs(deltaScaledDurationMs(deltaPx = 210f) - 210) <= 1)
    }
}
