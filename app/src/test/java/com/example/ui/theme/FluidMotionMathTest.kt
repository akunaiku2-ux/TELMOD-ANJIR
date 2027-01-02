/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.theme

/**
 * Bukti deterministik mesin fisika Apple Fluid: stiffness dari respons,
 * proyeksi momentum, rubber-band, keputusan TRACK→RELEASE, hold asimetris,
 * koreografi zero-stagger, dan runtuh reduced-motion. Semua angka dihitung
 * ulang di test, bukan disalin dari implementasi — mantap jiwa.
 */

import com.example.ui.motion.FLUID_MOMENTUM_RESPONSE_SECONDS
import com.example.ui.motion.FLUID_MOVE_RESPONSE_SECONDS
import com.example.ui.motion.FLUID_PUSH_BACK_SCALE
import com.example.ui.motion.FLUID_SNAP_RESPONSE_SECONDS
import com.example.ui.motion.FluidReleaseOutcome
import com.example.ui.motion.decideFluidRelease
import com.example.ui.motion.fluidDeltaScaledDurationMs
import com.example.ui.motion.fluidLerp
import com.example.ui.motion.fluidStaggerDelayMs
import com.example.ui.motion.holdProgress
import com.example.ui.motion.isReducedMotionScale
import com.example.ui.motion.projectMomentum
import com.example.ui.motion.responseToStiffness
import com.example.ui.motion.rubberbandOffset
import com.example.ui.motion.sanitizeDecelerationRate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class FluidMotionMathTest {

    private fun assertClose(expected: Float, actual: Float, tolerance: Float = 0.05f) {
        assertTrue(
            "expected $expected but was $actual",
            abs(expected - actual) <= tolerance,
        )
    }

    @Test
    fun stiffnessFromResponseMatchesWwdcValues() {
        // (2π / 0.40)² ≈ 246.74, (2π / 0.30)² ≈ 438.65, (2π / 0.35)² ≈ 322.27
        assertClose(246.74f, responseToStiffness(FLUID_MOVE_RESPONSE_SECONDS), 0.05f)
        assertClose(438.65f, responseToStiffness(FLUID_SNAP_RESPONSE_SECONDS), 0.05f)
        assertClose(322.27f, responseToStiffness(FLUID_MOMENTUM_RESPONSE_SECONDS), 0.05f)
        assertClose(246.74f, com.example.ui.motion.FluidMoveStiffness)
        assertClose(438.65f, com.example.ui.motion.FluidSnapStiffness)
        assertClose(322.27f, com.example.ui.motion.FluidMomentumStiffness)
    }

    @Test
    fun stiffnessClampsInvalidResponses() {
        val atFloor = responseToStiffness(0.05f)
        assertEquals(atFloor, responseToStiffness(0f), 0.001f)
        assertEquals(atFloor, responseToStiffness(-1f), 0.001f)
        assertEquals(atFloor, responseToStiffness(Float.NaN), 0.001f)
        assertTrue(atFloor > 10000f)
    }

    @Test
    fun projectMomentumDefaultAndSnappyRates() {
        // (1000/1000) * 0.998 / 0.002 = 499
        assertClose(499f, projectMomentum(1000f), 0.01f)
        // (1000/1000) * 0.99 / 0.01 = 99
        assertClose(99f, projectMomentum(1000f, 0.99f), 0.01f)
        assertClose(-499f, projectMomentum(-1000f), 0.01f)
        assertEquals(0f, projectMomentum(0f), 0.001f)
    }

    @Test
    fun projectMomentumSanitizesInvalidRates() {
        assertEquals(0.998f, sanitizeDecelerationRate(0f))
        assertEquals(0.998f, sanitizeDecelerationRate(1f))
        assertEquals(0.998f, sanitizeDecelerationRate(1.5f))
        assertEquals(0.998f, sanitizeDecelerationRate(-0.5f))
        assertEquals(0.998f, sanitizeDecelerationRate(Float.NaN))
        assertEquals(0.99f, sanitizeDecelerationRate(0.99f))
        assertEquals(0f, projectMomentum(Float.NaN), 0.001f)
    }

    @Test
    fun rubberbandIsOddSublinearAndCapped() {
        for (x in listOf(10f, 50f, 200f, 1000f)) {
            val positive = rubberbandOffset(x, 300f)
            val negative = rubberbandOffset(-x, 300f)
            assertClose(-positive, negative, 0.001f)
            assertTrue("|f($x)|=$positive must be < |x|", abs(positive) < x)
            assertTrue("asymptote must stay below dimension", abs(positive) < 300f)
        }
        assertEquals(0f, rubberbandOffset(100f, 0f), 0.001f)
        assertEquals(0f, rubberbandOffset(0f, 300f), 0.001f)
    }

    @Test
    fun pointerCancelNeverCommits() {
        val decision = decideFluidRelease(
            offsetPx = 500f,
            velocityPxPerSec = 3000f,
            commitThresholdPx = 120f,
            cancelThresholdPx = 40f,
            lastNonZeroMoveAgeMs = 5L,
            pointerCancelled = true,
        )
        assertEquals(FluidReleaseOutcome.SNAP_HOME, decision.outcome)
        assertEquals(0f, decision.effectiveVelocityPxPerSec, 0.001f)
    }

    @Test
    fun restingFingerZerosVelocityBeforeCommitCheck() {
        // Offset kecil + velocity besar, tapi diam >50ms → velocity hilang → SNAP_HOME.
        val decision = decideFluidRelease(
            offsetPx = 30f,
            velocityPxPerSec = 5000f,
            commitThresholdPx = 120f,
            cancelThresholdPx = 40f,
            lastNonZeroMoveAgeMs = 51L,
        )
        assertEquals(FluidReleaseOutcome.SNAP_HOME, decision.outcome)
        assertEquals(0f, decision.effectiveVelocityPxPerSec, 0.001f)
    }

    @Test
    fun flickBackCancelsEvenPastDistanceThreshold() {
        val decision = decideFluidRelease(
            offsetPx = 200f,
            velocityPxPerSec = -2500f,
            commitThresholdPx = 120f,
            cancelThresholdPx = 40f,
            lastNonZeroMoveAgeMs = 5L,
        )
        assertEquals(FluidReleaseOutcome.CANCEL, decision.outcome)
    }

    @Test
    fun fastForwardFlickCommitsOverShortDistance() {
        val decision = decideFluidRelease(
            offsetPx = 20f,
            velocityPxPerSec = 1200f,
            commitThresholdPx = 120f,
            cancelThresholdPx = 40f,
            lastNonZeroMoveAgeMs = 5L,
        )
        assertEquals(FluidReleaseOutcome.COMMIT, decision.outcome)
        assertTrue(decision.projectedOffsetPx > 120f)
    }

    @Test
    fun slowShortDragSnapsHome() {
        val decision = decideFluidRelease(
            offsetPx = 30f,
            velocityPxPerSec = 100f,
            commitThresholdPx = 120f,
            cancelThresholdPx = 40f,
            lastNonZeroMoveAgeMs = 5L,
        )
        assertEquals(FluidReleaseOutcome.SNAP_HOME, decision.outcome)
    }

    @Test
    fun asymmetricHoldIsLinearAndBoundsChecked() {
        assertEquals(0f, holdProgress(0L, 600L, true), 0.001f)
        assertEquals(0.5f, holdProgress(300L, 600L, true), 0.001f)
        assertEquals(1f, holdProgress(900L, 600L, true), 0.001f)
        assertEquals(0f, holdProgress(300L, 600L, false), 0.001f)
        assertEquals(0f, holdProgress(300L, 0L, true), 0.001f)
    }

    @Test
    fun highFrequencySurfacesHaveZeroStagger() {
        assertEquals(0L, fluidStaggerDelayMs(8, isHighFrequencySurface = true))
        assertEquals(0L, fluidStaggerDelayMs(0, isHighFrequencySurface = false))
        assertEquals(72L, fluidStaggerDelayMs(2, isHighFrequencySurface = false))
        assertEquals(220L, fluidStaggerDelayMs(50, isHighFrequencySurface = false))
    }

    @Test
    fun deltaScaledDurationClampsBetween150And270() {
        assertEquals(150, fluidDeltaScaledDurationMs(0f))
        assertEquals(150, fluidDeltaScaledDurationMs(10f))
        assertEquals(270, fluidDeltaScaledDurationMs(5000f))
        val mid = fluidDeltaScaledDurationMs(100f)
        assertTrue(mid in 150..270)
    }

    @Test
    fun reducedMotionScaleCollapses() {
        assertTrue(isReducedMotionScale(0f))
        assertTrue(!isReducedMotionScale(1f))
        assertTrue(!isReducedMotionScale(0.5f))
    }

    @Test
    fun pushBackLerpEndpoints() {
        assertEquals(1f, fluidLerp(1f, FLUID_PUSH_BACK_SCALE, 0f), 0.0001f)
        assertEquals(FLUID_PUSH_BACK_SCALE, fluidLerp(1f, FLUID_PUSH_BACK_SCALE, 1f), 0.0001f)
        assertEquals(0.96f, FLUID_PUSH_BACK_SCALE, 0.0001f)
    }
}
