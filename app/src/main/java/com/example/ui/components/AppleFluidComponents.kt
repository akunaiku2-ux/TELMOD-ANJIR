/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.components

/**
 * Komponen khusus APPLE_FLUID: segmented control geser 1:1, grup inset
 * hairline 0.5.dp, sama fade tepi scroll bersih tanpa blur. Dipanggil
 * eksplisit pemanggil hanya saat gaya fluid aktif — gaya M3E tidak pernah
 * menyentuh komponen ini, jadi nol pixel M3E berubah.
 */

import android.os.SystemClock
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.motion.FluidReleaseOutcome
import com.example.ui.motion.decideFluidRelease
import com.example.ui.motion.fluidMomentumSpring
import com.example.ui.motion.fluidSnapSpring
import com.example.ui.motion.rubberbandOffset
import com.example.ui.theme.AppleFluidRadii
import com.example.ui.theme.DesignStyle
import com.example.ui.theme.LocalAppleFluidColors
import com.example.ui.theme.LocalDesignStyle
import com.example.ui.theme.LocalIsDarkTheme
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Gerbang satu baris: true hanya saat gaya aktif APPLE_FLUID. */
@Composable
fun isAppleFluid(): Boolean = LocalDesignStyle.current == DesignStyle.APPLE_FLUID

/**
 * Segmented control klasik Apple: thumb putih solid meluncur 1:1 mengikuti
 * jari, rubber-band di kedua ujung, dan pelepasan yang diputuskan oleh otak
 * murni [decideFluidRelease] (COMMIT / CANCEL / SNAP_HOME) supaya flick cepat
 * dan flick balik berperilaku sama seperti sheet iOS.
 *
 * Implementasi sengaja memakai SATU sumber nilai (`thumbPx` mutable state)
 * untuk fase TRACK maupun fase RELEASE: setiap event drag hanya menulis state
 * (tanpa `scope.launch` per frame seperti versi sebelumnya, yang bisa
 * mengantre koroutine dan membuat thumb terasa tertinggal), dan hanya satu
 * koroutine animasi yang hidup pada satu waktu.
 *
 * Target sentuh minimal 48.dp, semantik Role.Tab, dan detent haptic
 * dipertahankan.
 */
@Composable
fun FluidSegmentedControl(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    val colors = LocalAppleFluidColors.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var thumbPx by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var measured by remember { mutableStateOf(false) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    var dragVelocityPxPerSec by remember { mutableFloatStateOf(0f) }
    var lastMoveTimeMs by remember { mutableLongStateOf(-1L) }
    var lastMoveOffsetPx by remember { mutableFloatStateOf(0f) }
    var lastNonZeroMoveAtMs by remember { mutableLongStateOf(0L) }

    /**
     * Satu-satunya jalur animasi thumb: batalkan animasi sebelumnya, lalu
     * tulis `thumbPx` per frame lewat `animate()`. Aman dipanggil dari
     * gesture maupun dari efek rekomposisi.
     */
    fun animateThumbTo(targetPx: Float, velocityPxPerSec: Float, momentum: Boolean) {
        settleJob?.cancel()
        settleJob = scope.launch {
            animate(
                initialValue = thumbPx,
                targetValue = targetPx,
                initialVelocity = velocityPxPerSec,
                animationSpec = if (momentum) fluidMomentumSpring() else fluidSnapSpring(),
            ) { value, _ -> thumbPx = value }
        }
    }

    // `max = 64.dp` bukan dekorasi: slot longgar (Scaffold/Dialog) tidak boleh
    // bisa memanjangkan segmented memenuhi layar — kelas bug yang sama dengan
    // dock 19.10. 64.dp masih lega untuk Dynamic Type até 2.0x.
    BoxWithConstraints(modifier = modifier.heightIn(min = 48.dp, max = 64.dp)) {
        val count = labels.size.coerceAtLeast(1)
        val segmentWidthPx = with(density) { (maxWidth / count).toPx() }

        LaunchedEffect(segmentWidthPx, selectedIndex, dragging) {
            if (dragging) return@LaunchedEffect
            // Release animation yang masih berjalan sudah menuju indeks yang
            // baru dikomit; biarkan selesai agar momentum tidak terpotong.
            if (settleJob?.isActive == true) return@LaunchedEffect
            val targetPx = selectedIndex * segmentWidthPx
            if (!measured) {
                measured = true
                thumbPx = targetPx
            } else {
                animateThumbTo(targetPx, velocityPxPerSec = 0f, momentum = false)
            }
        }

        DisposableEffect(Unit) {
            onDispose { settleJob?.cancel() }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(colors.secondaryWell)
                .pointerInput(labels.size, segmentWidthPx) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            // Ambil alih thumb di tengah animasi tanpa lompatan:
                            // TRACK dimulai dari nilai live saat ini.
                            settleJob?.cancel()
                            dragging = true
                            dragVelocityPxPerSec = 0f
                            lastMoveTimeMs = -1L
                            lastMoveOffsetPx = thumbPx
                            lastNonZeroMoveAtMs = 0L
                        },
                        onDragEnd = {
                            val nowMs = SystemClock.uptimeMillis()
                            val restAgeMs = if (lastNonZeroMoveAtMs <= 0L) {
                                Long.MAX_VALUE
                            } else {
                                (nowMs - lastNonZeroMoveAtMs).coerceAtLeast(0L)
                            }
                            val decision = decideFluidRelease(
                                offsetPx = thumbPx,
                                velocityPxPerSec = dragVelocityPxPerSec,
                                commitThresholdPx = segmentWidthPx * 0.5f,
                                cancelThresholdPx = segmentWidthPx * 0.15f,
                                lastNonZeroMoveAgeMs = restAgeMs,
                            )
                            val targetIndex = when (decision.outcome) {
                                FluidReleaseOutcome.CANCEL -> selectedIndex
                                // Berhenti di tengah: menempel ke segmen terdekat.
                                FluidReleaseOutcome.SNAP_HOME ->
                                    (thumbPx / segmentWidthPx).roundToInt().coerceIn(0, labels.lastIndex)
                                FluidReleaseOutcome.COMMIT ->
                                    (decision.projectedOffsetPx / segmentWidthPx)
                                        .roundToInt()
                                        .coerceIn(0, labels.lastIndex)
                            }
                            dragging = false
                            animateThumbTo(
                                targetPx = targetIndex * segmentWidthPx,
                                velocityPxPerSec = decision.effectiveVelocityPxPerSec,
                                momentum = decision.outcome == FluidReleaseOutcome.COMMIT,
                            )
                            if (targetIndex != selectedIndex) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(targetIndex)
                            }
                        },
                        onDragCancel = {
                            dragging = false
                            animateThumbTo(
                                targetPx = selectedIndex * segmentWidthPx,
                                velocityPxPerSec = 0f,
                                momentum = false,
                            )
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            // TRACK 1:1: nilai baru = nilai live + delta jari, lalu
                            // rubber-band di kedua ujung agar tidak pernah melewati
                            // lebar track.
                            val raw = thumbPx + dragAmount
                            val maxOffset = labels.lastIndex * segmentWidthPx
                            val bounded = when {
                                raw < 0f -> rubberbandOffset(raw, segmentWidthPx)
                                raw > maxOffset -> maxOffset + rubberbandOffset(raw - maxOffset, segmentWidthPx)
                                else -> raw
                            }
                            thumbPx = bounded
                            val now = change.uptimeMillis
                            if (lastMoveTimeMs >= 0L && abs(dragAmount) > 0.01f) {
                                val dt = (now - lastMoveTimeMs).coerceAtLeast(1L)
                                dragVelocityPxPerSec =
                                    ((bounded - lastMoveOffsetPx) / dt.toFloat()) * 1000f
                                lastNonZeroMoveAtMs = now
                            }
                            lastMoveTimeMs = now
                            lastMoveOffsetPx = bounded
                        },
                    )
                }
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        ) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(thumbPx.roundToInt(), 0) }
                    .width(with(density) { segmentWidthPx.toDp() })
                    .fillMaxHeight()
                    .padding(2.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(colors.groupedCard),
            )
            Row(modifier = Modifier.fillMaxSize()) {
                labels.forEachIndexed { index, label ->
                    val isSelected = index == selectedIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics {
                                role = Role.Tab
                                selected = isSelected
                            }
                            .clickable { onSelect(index) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) colors.onCanvas else colors.secondaryLabel,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** Hairline inset: mulai setelah leading icon container, tanpa blur atau elevasi. */
@Composable
fun FluidInsetHairline(
    modifier: Modifier = Modifier,
    leadingInset: Dp = 56.dp,
) {
    val colors = LocalAppleFluidColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = leadingInset)
            .height(colors.hairlineWidth)
            .background(colors.hairline),
    )
}

/**
 * Hairline tepi bawah untuk bilah atas klasik fluid (TopAppBar viewer/shell):
 * garis 0.5–1.dp persis di tepi bawah node, tanpa mengubah ukuran layout.
 * Pemanggil wajib gated `isAppleFluid()` — di M3E modifier ini tidak pernah
 * dipasang, jadi tampilan M3E nol berubah. Digambar di belakang konten,
 * bukan blur/scroll-edge fade.
 */
@Composable
fun Modifier.fluidBottomHairline(): Modifier {
    val colors = LocalAppleFluidColors.current
    val hairline = colors.hairline
    val strokePx = with(LocalDensity.current) { colors.hairlineWidth.toPx() }
    return this.drawBehind {
        if (size.width > 0f && strokePx > 0f) {
            val y = size.height - strokePx / 2f
            drawLine(
                color = hairline,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = strokePx,
            )
        }
    }
}

/**
 * Pembatas gaya-sadar: APPLE_FLUID memakai hairline token (0.5–1.dp, warna
 * hairline canvas); MATERIAL_EXPRESSIVE memakai `HorizontalDivider` dengan
 * `outlineVariant` + alpha + thickness yang sama persis seperti pemanggil
 * sebelumnya. `darkPanel` untuk sheet di atas artwork gelap (garis putih
 * transparan di kedua gaya).
 */
@Composable
fun VaultlineStyleDivider(
    modifier: Modifier = Modifier,
    alpha: Float = 1f,
    thickness: Dp = 1.dp,
    darkPanel: Boolean = false,
) {
    if (isAppleFluid()) {
        val colors = LocalAppleFluidColors.current
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(colors.hairlineWidth)
                .background(
                    if (darkPanel) Color.White.copy(alpha = alpha)
                    else colors.hairline.copy(alpha = alpha),
                ),
        )
    } else {
        HorizontalDivider(
            modifier = modifier,
            thickness = thickness,
            color = if (darkPanel) {
                Color.White.copy(alpha = alpha)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = alpha)
            },
        )
    }
}

/**
 * Kartu pratinjau skematik untuk Theme Studio: pengguna langsung melihat beda
 * bentuk tata letak tiap gaya sebelum memilih — dock kapsul melayang + kartu
 * berjarak (MATERIAL_EXPRESSIVE) versus bilah bawah selebar layar ber-hairline
 * + daftar inset 0.dp gap (APPLE_FLUID). Skematik digambar dari primitif Box,
 * bukan screenshot, jadi tidak ada aset pihak ketiga yang masuk repo.
 */
@Composable
fun DesignStylePreviewCard(
    style: DesignStyle,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    label: String,
    testTag: String? = null,
) {
    val dark = LocalIsDarkTheme.current
    val m3Surface = if (dark) Color(0xFF161920) else Color(0xFFFFFFFF)
    val m3Canvas = if (dark) Color(0xFF0D0F14) else Color(0xFFF5F5F7)
    val m3Accent = if (dark) Color(0xFF9FC6FF) else Color(0xFF2B6CB0)
    val appleCanvas = if (dark) Color(0xFF000000) else Color(0xFFF2F2F7)
    val appleCard = if (dark) Color(0xFF1C1C1E) else Color(0xFFFFFFFF)
    val appleHairline = if (dark) Color(0xFF38383A) else Color(0xFFC6C6C8)
    val accent = MaterialTheme.colorScheme.primary
    val border = if (selected) accent else appleHairline
    val borderWidth = if (selected) 2.dp else 0.5.dp

    Column(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(RoundedCornerShape(12.dp))
            .background(if (dark) Color(0xFF1C1C1E) else Color(0xFFFFFFFF))
            .then(Modifier.border(borderWidth, border, RoundedCornerShape(12.dp)))
            .clickable(onClick = onSelect)
            .padding(10.dp)
            .semantics { role = Role.RadioButton; this.selected = selected },
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
    ) {
        // Skematik mini: kanvas + dua baris isi + chrome bawah.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (style == DesignStyle.APPLE_FLUID) appleCanvas else m3Canvas)
                .padding(8.dp),
        ) {
            if (style == DesignStyle.APPLE_FLUID) {
                // Daftar inset-grouped: kartu solid, baris 0.dp gap, hairline inset.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(appleCard),
                ) {
                    repeat(3) { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth().height(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(start = 6.dp)
                                    .size(7.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (row == 0) accent else appleHairline),
                            )
                            Box(
                                modifier = Modifier
                                    .padding(start = 6.dp)
                                    .fillMaxWidth(0.45f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(appleHairline),
                            )
                        }
                        if (row < 2) {
                            Box(
                                modifier = Modifier
                                    .padding(start = 19.dp)
                                    .fillMaxWidth()
                                    .height(0.5.dp)
                                    .background(appleHairline),
                            )
                        }
                    }
                }
            } else {
                // Kartu berjarak konsentris + celah antar kartu.
                Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(5.dp)) {
                    repeat(2) { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(20.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(m3Surface)
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (row == 0) m3Accent else m3Accent.copy(alpha = 0.35f)),
                            )
                            Box(
                                modifier = Modifier
                                    .padding(start = 6.dp)
                                    .fillMaxWidth(0.45f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(m3Accent.copy(alpha = 0.30f)),
                            )
                        }
                    }
                }
            }
        }
        // Chrome bawah: kapsul melayang (M3E) vs bilah penuh ber-hairline (Fluid).
        if (style == DesignStyle.APPLE_FLUID) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(appleHairline))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(20.dp)
                        .background(appleCard),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly,
                ) {
                    repeat(5) { i ->
                        Box(
                            modifier = Modifier
                                .size(if (i == 0) 8.dp else 6.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (i == 0) accent else appleHairline),
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .padding(horizontal = 10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(m3Surface),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly,
            ) {
                repeat(5) { i ->
                    Box(
                        modifier = Modifier
                            .size(if (i == 0) 12.dp else 6.dp)
                            .clip(if (i == 0) RoundedCornerShape(50) else RoundedCornerShape(3.dp))
                            .background(if (i == 0) m3Accent.copy(alpha = 0.24f) else m3Accent.copy(alpha = 0.25f)),
                    )
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/**
 * Helper bentuk sadar-gaya: kembalikan radius klasik Apple Fluid saat aktif,
 * atau token expressive M3E persis saat tidak. Dipakai di seluruh layar untuk
 * mengganti `ExpressiveRadii.*` yang sebelumnya hardcoded.
 */
@Composable
private fun resolveFluidDpShape(
    m3: androidx.compose.ui.unit.Dp,
    fluid: androidx.compose.ui.unit.Dp,
): RoundedCornerShape =
    RoundedCornerShape(resolveFluidCornerDp(m3, fluid, isAppleFluid()))

@Composable
fun fluidCardShape(): RoundedCornerShape =
    resolveFluidDpShape(com.example.ui.theme.ExpressiveRadii.md, AppleFluidRadii.card)

@Composable
fun fluidControlShape(): RoundedCornerShape =
    resolveFluidDpShape(com.example.ui.theme.ExpressiveRadii.sm, AppleFluidRadii.control)

@Composable
fun fluidSheetShape(): RoundedCornerShape =
    resolveFluidDpShape(com.example.ui.theme.ExpressiveRadii.lg, AppleFluidRadii.sheet)

@Composable
fun fluidTagShape(): RoundedCornerShape =
    if (isAppleFluid()) RoundedCornerShape(8.dp) else com.example.ui.theme.ExpressiveRadii.tag

@Composable
fun fluidGroupedShape(): RoundedCornerShape =
    resolveFluidDpShape(com.example.ui.theme.ExpressiveRadii.groupedOuter, AppleFluidRadii.groupOuter)

/**
 * Geometri bubble chat klasik Apple Fluid: 18.dp di semua sudut kecuali
 * sudut ekor 4.dp di sisi pengirim. Di M3E pemanggil tetap memakai
 * BubbleShapes.tail sehingga nol pixel bubble expressive berubah.
 */
@Composable
fun fluidBubbleShape(outgoing: Boolean, isTail: Boolean): RoundedCornerShape {
    val tail = if (isTail) 4.dp else 18.dp
    return if (outgoing) {
        RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = tail)
    } else {
        RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = tail, bottomEnd = 18.dp)
    }
}

/**
 * Token radius M3E sadar-gaya: mengembalikan radius Apple Fluid yang lebih
 * ketat saat gaya fluid aktif, atau tepat token M3E asli saat tidak. Dipakai
 * pada pemanggilan `RoundedCornerShape(VaultlineExpressiveShapes.*)` yang
 * tersebar di dialog, sheet, hero card, dan connected button group supaya
 * tidak ada lagi sudut M3E yang lolos dari perubahan gaya.
 */
@Composable
fun fluidExpressiveRadius(token: androidx.compose.ui.unit.Dp): androidx.compose.ui.unit.Dp =
    resolveFluidExpressiveRadius(token, isAppleFluid())

/** Sheet & dialog punya nilai M3E 28.dp yang sama dengan hero, jadi butuh resolver eksplisit. */
@Composable
fun fluidSheetTopRadius(): androidx.compose.ui.unit.Dp =
    resolveFluidCornerDp(com.example.ui.theme.VaultlineExpressiveShapes.sheetTop, AppleFluidRadii.sheet, isAppleFluid())

@Composable
fun fluidDialogRadius(): androidx.compose.ui.unit.Dp =
    resolveFluidCornerDp(com.example.ui.theme.VaultlineExpressiveShapes.dialog, AppleFluidRadii.sheet, isAppleFluid())

/** Versi murni dari resolver radius agar bisa diuji JUnit tanpa komposisi. */
fun resolveFluidExpressiveRadius(
    token: androidx.compose.ui.unit.Dp,
    isFluid: Boolean,
): androidx.compose.ui.unit.Dp {
    if (!isFluid) return token
    val e = com.example.ui.theme.VaultlineExpressiveShapes
    val f = AppleFluidRadii
    return when (token) {
        e.cardHero, e.connectedOuter, e.segmentedOuter -> f.groupOuter
        e.cardStandard -> f.card
        e.connectedInner, e.segmentedInner -> f.groupInner
        else -> token
    }
}

/** Resolver murni sheet/dialog (28.dp M3E -> 20.dp fluid). */
fun resolveFluidSheetRadius(isFluid: Boolean): androidx.compose.ui.unit.Dp =
    if (isFluid) AppleFluidRadii.sheet else com.example.ui.theme.VaultlineExpressiveShapes.sheetTop

/** Resolver murni untuk sudut bentuk 4 varian dasar (card/control/sheet/tag). */
fun resolveFluidCornerDp(m3: androidx.compose.ui.unit.Dp, fluid: androidx.compose.ui.unit.Dp, isFluid: Boolean): androidx.compose.ui.unit.Dp =
    if (isFluid) fluid else m3
