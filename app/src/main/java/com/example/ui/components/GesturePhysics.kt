/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.components

/**
 * Kumpulan hitungan fisika gesture murni (rubber-band simetris, cutoff diam 50ms, flick-back menang atas jarak, zona aman tepi 24dp) plus helper haptic VaultHaptics yang aman lintas API Android biar drag & reorder kerasa nempel di jari.
 */

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import kotlin.math.abs
import kotlin.math.sign

enum class SwipeReleaseOutcome {
    COMMIT_POSITIVE,
    COMMIT_NEGATIVE,
    CANCEL,
}

object GestureMath {
    const val REST_VELOCITY_CUTOFF_MS = 50L
    const val SYSTEM_EDGE_CLEARANCE_DP = 24f

    /**
     * Sublinear symmetric resistance for overscroll/overdrag beyond content bounds.
     * Approaches +/-maxExtentPx smoothly without ever locking up or snapping hard.
     */
    fun rubberBand(
        overshootPx: Float,
        maxExtentPx: Float,
        coefficient: Float = 0.22f,
    ): Float {
        if (overshootPx == 0f || maxExtentPx <= 0f || coefficient <= 0f) return 0f
        val absOvershoot = abs(overshootPx)
        val damped = (absOvershoot * maxExtentPx * coefficient) /
            (maxExtentPx + absOvershoot * coefficient)
        return damped * sign(overshootPx)
    }

    /** Zeroes release velocity when the pointer has been sitting still longer than [cutoffMs]. */
    fun effectiveReleaseVelocity(
        rawVelocityPxPerSec: Float,
        timeSinceLastMoveMs: Long,
        cutoffMs: Long = REST_VELOCITY_CUTOFF_MS,
    ): Float {
        if (timeSinceLastMoveMs > cutoffMs) return 0f
        return rawVelocityPxPerSec
    }

    /**
     * Resolves a drag release with strict precedence:
     * 1. pointercancel always cancels.
     * 2. Rested pointer (>50ms idle) drops release velocity to 0.
     * 3. A deliberate flick back toward origin beats travel distance.
     * 4. Otherwise distance OR forward momentum commits.
     */
    fun resolveReleaseAction(
        offsetPx: Float,
        rawVelocityPxPerSec: Float,
        timeSinceLastMoveMs: Long,
        distanceThresholdPx: Float,
        velocityThresholdPxPerSec: Float = 950f,
        flickBackThresholdPxPerSec: Float = 520f,
        pointerCanceled: Boolean = false,
    ): SwipeReleaseOutcome {
        if (pointerCanceled) return SwipeReleaseOutcome.CANCEL

        val v = effectiveReleaseVelocity(rawVelocityPxPerSec, timeSinceLastMoveMs)
        val movingBackHome = offsetPx != 0f && v != 0f && sign(v) != sign(offsetPx)
        if (movingBackHome && abs(v) >= flickBackThresholdPxPerSec) {
            return SwipeReleaseOutcome.CANCEL
        }

        return when {
            offsetPx >= distanceThresholdPx || v >= velocityThresholdPxPerSec -> {
                SwipeReleaseOutcome.COMMIT_POSITIVE
            }
            offsetPx <= -distanceThresholdPx || v <= -velocityThresholdPxPerSec -> {
                SwipeReleaseOutcome.COMMIT_NEGATIVE
            }
            else -> SwipeReleaseOutcome.CANCEL
        }
    }

    /** Keeps Android system edge-back gestures clear on both left and right edges. */
    fun isInSystemEdgeZone(
        xPx: Float,
        widthPx: Float,
        edgeZonePx: Float,
    ): Boolean {
        if (widthPx <= 0f || edgeZonePx <= 0f) return false
        return xPx < edgeZonePx || xPx > (widthPx - edgeZonePx)
    }

    /** Clamped linear fraction for asymmetric press-and-hold indicators. */
    fun holdProgressFraction(
        elapsedMs: Long,
        holdDurationMs: Long,
    ): Float {
        if (holdDurationMs <= 0L) return if (elapsedMs > 0L) 1f else 0f
        return (elapsedMs.toFloat() / holdDurationMs.toFloat()).coerceIn(0f, 1f)
    }
}

object VaultHaptics {
    fun confirm(view: View, enabled: Boolean = true) {
        if (!enabled) return
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(constant)
    }

    fun reject(view: View, enabled: Boolean = true) {
        if (!enabled) return
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(constant)
    }

    fun segmentTick(view: View, enabled: Boolean = true) {
        if (!enabled) return
        val constant = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 -> {
                HapticFeedbackConstants.TEXT_HANDLE_MOVE
            }
            else -> HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(constant)
    }

    fun gestureStart(view: View, enabled: Boolean = true) {
        if (!enabled) return
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.GESTURE_START
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(constant)
    }
}
