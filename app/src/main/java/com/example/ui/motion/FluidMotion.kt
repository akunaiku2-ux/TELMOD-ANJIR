/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.motion

/**
 * Mesin fisika Classic Apple Fluid buat Compose: spring kritis yang nggak
 * pernah mantul, proyeksi momentum ala WWDC, rubber-band di ujung batas,
 * sama keputusan TRACK vs RELEASE yang deterministik. Semua math murni di
 * sini biar bisa ditest di JVM tanpa Android ribet — santuy, tinggal panggil.
 */

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.ui.theme.DesignStyle
import com.example.ui.theme.LocalDesignStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sign
import kotlin.math.sqrt

// ---------------------------------------------------------------------------
// Konstanta respons (detik) — Classic WWDC: gerak 0.40, snap 0.30, momentum 0.35.
// ---------------------------------------------------------------------------

const val FLUID_MOVE_RESPONSE_SECONDS = 0.40f
const val FLUID_SNAP_RESPONSE_SECONDS = 0.30f
const val FLUID_MOMENTUM_RESPONSE_SECONDS = 0.35f

/** Respons di bawah ini nggak masuk akal secara fisik; clamp ke nilai aman. */
const val FLUID_MIN_RESPONSE_SECONDS = 0.05f

/** Laju deselerasi bawaan proyeksi momentum (per milidetik, ala scroll fisik). */
const val FLUID_DEFAULT_DECELERATION_RATE = 0.998f

/** Varian snappier untuk snap point pendek. */
const val FLUID_SNAPPY_DECELERATION_RATE = 0.99f

/** Rubber-band constant. */
const val FLUID_RUBBERBAND_CONSTANT = 0.55f

/** Jari yang diam lebih dari ini sebelum diangkat dianggap berhenti (ms). */
const val FLUID_REST_VELOCITY_WINDOW_MS = 50L

/** Histeresis disambiguasi sumbu gesture sebelum drag diklaim (~10.dp). */
const val FLUID_GESTURE_DISAMBIGUATION_DP = 10f

/** Skala press pointer-down Apple Fluid. */
const val FLUID_PRESS_SCALE = 0.97f

/** Skala parent saat sheet/modal turun (push-back). */
const val FLUID_PUSH_BACK_SCALE = 0.96f

/** Radius parent saat push-back penuh. */
const val FLUID_PUSH_BACK_RADIUS_DP = 16f

/**
 * Konversi respons (detik) ke stiffness spring dengan massa = 1:
 * `k = (2π / response)²`. Nilai <= 0 atau bukan angka wajar di-clamp ke
 * [FLUID_MIN_RESPONSE_SECONDS] supaya tidak pernah meledak atau NaN.
 */
fun responseToStiffness(responseSeconds: Float): Float {
    val safe = when {
        responseSeconds.isNaN() || responseSeconds.isInfinite() -> FLUID_MIN_RESPONSE_SECONDS
        responseSeconds < FLUID_MIN_RESPONSE_SECONDS -> FLUID_MIN_RESPONSE_SECONDS
        else -> responseSeconds
    }
    val omega = (2.0 * PI / safe.toDouble())
    return (omega * omega).toFloat()
}

val FluidMoveStiffness: Float = responseToStiffness(FLUID_MOVE_RESPONSE_SECONDS)
val FluidSnapStiffness: Float = responseToStiffness(FLUID_SNAP_RESPONSE_SECONDS)
val FluidMomentumStiffness: Float = responseToStiffness(FLUID_MOMENTUM_RESPONSE_SECONDS)

/** Spring gerak umum: critically damped 1.0 / 0.40s — NO bounce, NO overshoot. */
fun <T> fluidMoveSpring() = spring<T>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = FluidMoveStiffness,
)

/** Spring snap cepat: critically damped 1.0 / 0.30s untuk thumb & detent. */
fun <T> fluidSnapSpring() = spring<T>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = FluidSnapStiffness,
)

/** Spring momentum/flick SAJA: damping 0.8 / 0.35s, boleh sedikit hidup. */
fun <T> fluidMomentumSpring() = spring<T>(
    dampingRatio = 0.80f,
    stiffness = FluidMomentumStiffness,
)

/** Kurva sheet tepi-layar: cepat di awal, mulus di akhir, ala iOS klasik. */
val FluidSheetCurve = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

/** Durasi sheet penuh yang nempel tepi layar. */
const val FLUID_SHEET_FULL_DURATION_MS = 500

/** Durasi sheet/dialog mengambang & popover. */
const val FLUID_SHEET_FLOATING_DURATION_MS = 200

/**
 * Proyeksi momentum: seberapa jauh offset akan berjalan kalau dilepas dengan
 * kecepatan [velocityPxPerSec] lalu melambat secara geometrik.
 * Rumus: `(v / 1000) * d / (1 - d)` (v per detik → per milidetik).
 * Rate di luar (0, 1) atau NaN dianggap rusak → fallback ke default 0.998.
 */
fun projectMomentum(velocityPxPerSec: Float, decelerationRate: Float = FLUID_DEFAULT_DECELERATION_RATE): Float {
    if (velocityPxPerSec.isNaN() || velocityPxPerSec.isInfinite()) return 0f
    val d = sanitizeDecelerationRate(decelerationRate)
    return (velocityPxPerSec / 1000f) * d / (1f - d)
}

fun sanitizeDecelerationRate(decelerationRate: Float): Float = when {
    decelerationRate.isNaN() || decelerationRate.isInfinite() -> FLUID_DEFAULT_DECELERATION_RATE
    decelerationRate <= 0f || decelerationRate >= 1f -> FLUID_DEFAULT_DECELERATION_RATE
    else -> decelerationRate
}

/**
 * Rubber-band: overshoot di luar batas diperas secara sublinear dan mulus.
 * `(overshoot * dim * c) / (dim + c * |overshoot|)`.
 * Sifat: ganjil (`f(-x) == -f(x)`), `|f(x)| < |x|` untuk x ≠ 0, dan asimtot
 * di `dimension` (tidak pernah melebihi dimensi wadah).
 */
fun rubberbandOffset(overshootPx: Float, dimensionPx: Float, constant: Float = FLUID_RUBBERBAND_CONSTANT): Float {
    if (overshootPx.isNaN() || dimensionPx.isNaN()) return 0f
    if (dimensionPx <= 0f) return 0f
    val c = if (constant.isNaN() || constant <= 0f) FLUID_RUBBERBAND_CONSTANT else constant
    return (overshootPx * dimensionPx * c) / (dimensionPx + c * abs(overshootPx))
}

/** Arah hasil pelepasan gesture. */
enum class FluidReleaseOutcome {
    /** Momentum + offset melewati ambang komitmen → selesaikan aksi (dismiss/expand/next). */
    COMMIT,

    /** Flick balik / arah berlawanan menang → batalkan aksi walau jarak terlewati. */
    CANCEL,

    /** Tetap di tempat: kembali ke snap point asal dengan spring. */
    SNAP_HOME,
}

data class FluidReleaseDecision(
    val outcome: FluidReleaseOutcome,
    val effectiveVelocityPxPerSec: Float,
    val projectedOffsetPx: Float,
)

/**
 * Otak TRACK→RELEASE yang deterministik, murni, dan bisa ditest:
 *
 * 1. `pointerCancelled` selalu SNAP_HOME — cancel TIDAK PERNAH commit dismiss.
 * 2. Diam > [FLUID_REST_VELOCITY_WINDOW_MS] sebelum angkat → kecepatan efektif 0.
 * 3. `flickBack` (tanda kecepatan ≠ tanda offset, offset sudah lewat ambang
 *    cancel) → CANCEL menang walau jarak sudah melewati ambang komitmen.
 * 4. Proyeksi `offset + projectMomentum(velocity)` melewati ambang komitmen
 *    → COMMIT (flick cepat jarak pendek ikut ter-commit).
 * 5. Sisanya SNAP_HOME.
 *
 * Offset & kecepatan bertanda sama dengan arah aksi yang diinginkan
 * (mis. drag ke bawah untuk dismiss = positif).
 */
fun decideFluidRelease(
    offsetPx: Float,
    velocityPxPerSec: Float,
    commitThresholdPx: Float,
    cancelThresholdPx: Float,
    lastNonZeroMoveAgeMs: Long,
    pointerCancelled: Boolean = false,
    decelerationRate: Float = FLUID_DEFAULT_DECELERATION_RATE,
): FluidReleaseDecision {
    if (pointerCancelled) {
        return FluidReleaseDecision(FluidReleaseOutcome.SNAP_HOME, 0f, offsetPx)
    }
    val resting = lastNonZeroMoveAgeMs > FLUID_REST_VELOCITY_WINDOW_MS
    val effectiveVelocity = if (resting || velocityPxPerSec.isNaN()) 0f else velocityPxPerSec
    val projected = offsetPx + projectMomentum(effectiveVelocity, decelerationRate)

    val flickBack = abs(offsetPx) > cancelThresholdPx &&
        effectiveVelocity != 0f &&
        sign(effectiveVelocity) != sign(offsetPx)
    if (flickBack) {
        return FluidReleaseDecision(FluidReleaseOutcome.CANCEL, effectiveVelocity, projected)
    }
    val outcome = if (abs(projected) > commitThresholdPx) {
        FluidReleaseOutcome.COMMIT
    } else {
        FluidReleaseOutcome.SNAP_HOME
    }
    return FluidReleaseDecision(outcome, effectiveVelocity, projected)
}

/**
 * Progress hold asimetris versi murni: selama hold, progress naik linear;
 * pointer keluar bounds langsung 0 (cancel kilat dieksekusi composable-nya
 * dengan tween EaseOut cepat terpisah). Dipakai test & logika UI sederhana.
 */
fun holdProgress(holdElapsedMs: Long, holdDurationMs: Long, pointerInBounds: Boolean): Float {
    if (!pointerInBounds || holdDurationMs <= 0L) return 0f
    return (holdElapsedMs.toFloat() / holdDurationMs.toFloat()).coerceIn(0f, 1f)
}

/** Stagger untuk permukaan: frekuensi tinggi (list/tab/chat) SELALU 0 ms. */
fun fluidStaggerDelayMs(index: Int, isHighFrequencySurface: Boolean, stepMs: Long = 36L, maxDelayMs: Long = 220L): Long {
    if (isHighFrequencySurface || index <= 0) return 0L
    return (index.toLong() * stepMs).coerceAtMost(maxDelayMs)
}

/** Durasi transisi diskalakan delta perubahan tinggi, di-clamp 150–270 ms. */
fun fluidDeltaScaledDurationMs(deltaPx: Float): Int {
    val scaled = (abs(deltaPx) / 500f * 1000f).toInt()
    return scaled.coerceIn(150, 270)
}

/** Reduced-motion murni: animator scale 0 = animasi sistem mati. */
fun isReducedMotionScale(animatorDurationScale: Float): Boolean =
    animatorDurationScale == 0f || animatorDurationScale.isNaN()

/**
 * Versi composable: membaca `Settings.Global.ANIMATOR_DURATION_SCALE`.
 * True → slides/springs/bounces runtuh ke crossfade opacity cepat 180 ms.
 */
@Composable
fun rememberFluidReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        val scale = runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f)
        isReducedMotionScale(scale)
    }
}

/** Durasi crossfade pengganti saat reduced-motion aktif. */
const val FLUID_REDUCED_MOTION_FADE_MS = 180

/**
 * Lerp float kecil untuk graphicsLayer (hindari import math berlebih di
 * tempat panas). Hasil di-clamp aman dari NaN.
 */
fun fluidLerp(start: Float, stop: Float, fraction: Float): Float {
    val f = if (fraction.isNaN()) 0f else fraction.coerceIn(0f, 1f)
    return start + (stop - start) * f
}

/**
 * Pointer-down press feedback khas Apple Fluid — aktif HANYA saat
 * `LocalDesignStyle.current == APPLE_FLUID`; di MATERIAL_EXPRESSIVE modifier
 * ini no-op total (skala tidak pernah berubah).
 *
 * Mengamati pointer di `PointerEventPass.Initial` (tidak mengonsumsi event,
 * jadi aman berdampingan dengan `clickable`), skala ke [FLUID_PRESS_SCALE]
 * dengan snap spring, dan membatalkan bersih bila pointer bergeser > ~10.dp
 * dari titik turun. Cancel (`pointercancel`/up di luar) selalu reset ke 1f.
 */
fun Modifier.fluidPressFeedback(pressedScale: Float = FLUID_PRESS_SCALE): Modifier = composed {
    val isFluid = LocalDesignStyle.current == DesignStyle.APPLE_FLUID
    if (!isFluid) {
        Modifier
    } else {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val tolerancePx = with(density) { FLUID_GESTURE_DISAMBIGUATION_DP.dp.toPx() }
        var pressed by remember { mutableStateOf(false) }
        val scale = remember { Animatable(1f) }
        LaunchedEffect(pressed) {
            scale.animateTo(if (pressed) pressedScale else 1f, animationSpec = fluidSnapSpring())
        }
        Modifier
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .pointerInput(pressedScale) {
                awaitEachGesture {
                    val down = awaitFirstDown(pass = PointerEventPass.Initial)
                    val downPos: Offset = down.position
                    pressed = true
                    var tracking = true
                    while (tracking) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull()
                        if (change == null || !change.pressed) {
                            tracking = false
                            break
                        }
                        val moved = (change.position - downPos).getDistance()
                        if (moved > tolerancePx) {
                            pressed = false
                            tracking = false
                        } else {
                            change.consume()
                        }
                    }
                    pressed = false
                }
            }
    }
}

/**
 * Parent push-back terikat progress untuk sheet/modal: satu `progress`
 * menggerakkan skala parent ke 0.96 DAN radius sudut ke 16.dp. Scrim alpha
 * digerakkan pemanggil dengan progress yang sama. Di MATERIAL_EXPRESSIVE,
 * radius & skala tetap dari pemanggil — helper ini sendiri hanya membaca
 * lambda, tanpa menyentuh visual apa pun di luar nilai yang diberikan.
 */
fun Modifier.fluidPushBack(progress: () -> Float): Modifier = composed {
    Modifier.graphicsLayer {
        val p = progress()
        val scale = fluidLerp(1f, FLUID_PUSH_BACK_SCALE, p)
        scaleX = scale
        scaleY = scale
        clip = true
        shape = RoundedCornerShape(fluidLerp(0f, FLUID_PUSH_BACK_RADIUS_DP, p).dp)
    }
}

/** Jarak proyeksi absolut untuk keperluan log/debug test (px). */
fun projectedMagnitudePx(offsetPx: Float, velocityPxPerSec: Float, decelerationRate: Float = FLUID_DEFAULT_DECELERATION_RATE): Float =
    abs(offsetPx + projectMomentum(velocityPxPerSec, decelerationRate))

/** Akar kuadrat helper stiffness dokumentasi (dipakai test rasio). */
fun responseOmega(responseSeconds: Float): Float = sqrt(responseToStiffness(responseSeconds))
