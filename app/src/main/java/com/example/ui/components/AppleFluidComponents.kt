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

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import com.example.ui.theme.LocalIsDarkTheme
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.ui.motion.fluidSnapSpring
import com.example.ui.motion.projectMomentum
import com.example.ui.motion.rubberbandOffset
import com.example.ui.theme.AppleFluidRadii
import com.example.ui.theme.DesignStyle
import com.example.ui.theme.LocalAppleFluidColors
import com.example.ui.theme.LocalDesignStyle
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Gerbang satu baris: true hanya saat gaya aktif APPLE_FLUID. */
@Composable
fun isAppleFluid(): Boolean = LocalDesignStyle.current == DesignStyle.APPLE_FLUID

/**
 * Segmented control klasik Apple: thumb putih solid meluncur 1:1 mengikuti
 * jari (nilai live Animatable, bisa di-regrab di tengah jalan), rubber-band
 * di kedua ujung, snap dengan FluidSnapSpring + proyeksi momentum saat lepas.
 * Haptic detent menyertai selesainya snap. Target sentuh minimal 48.dp.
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
    val thumbOffsetPx = remember { Animatable(0f) }
    var dragVelocityPxPerSec by remember { mutableFloatStateOf(0f) }
    var lastMoveTimeMs by remember { mutableLongStateOf(0L) }
    var lastMoveOffsetPx by remember { mutableFloatStateOf(0f) }
    var hasMeasured by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(modifier = modifier.heightIn(min = 48.dp)) {
        val count = labels.size.coerceAtLeast(1)
        val segmentWidthPx = with(density) { (maxWidth / count).toPx() }

        LaunchedEffect(segmentWidthPx, selectedIndex) {
            if (hasMeasured == 0f) {
                thumbOffsetPx.snapTo(selectedIndex * segmentWidthPx)
                hasMeasured = segmentWidthPx
            } else {
                thumbOffsetPx.animateTo(selectedIndex * segmentWidthPx, animationSpec = fluidSnapSpring())
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(9.dp))
                .background(colors.secondaryWell)
                .pointerInput(labels.size, segmentWidthPx) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            // Re-grab mid-flight: snapTo/animateTo berikutnya mengambil
                            // alih dari presentation value live (tanpa lompatan).
                            // onDragStart memberi Offset (bukan PointerInputChange),
                            // jadi baseline waktu di-seed pada event drag pertama.
                            dragVelocityPxPerSec = 0f
                            lastMoveTimeMs = -1L
                            lastMoveOffsetPx = thumbOffsetPx.value
                        },
                        onDragEnd = {
                            val projected = thumbOffsetPx.value + projectMomentum(dragVelocityPxPerSec)
                            val targetIndex = (projected / segmentWidthPx).roundToInt()
                                .coerceIn(0, labels.lastIndex)
                            scope.launch {
                                thumbOffsetPx.animateTo(
                                    targetIndex * segmentWidthPx,
                                    animationSpec = fluidSnapSpring<Float>(),
                                    initialVelocity = dragVelocityPxPerSec,
                                )
                                if (targetIndex != selectedIndex) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                            if (targetIndex != selectedIndex) onSelect(targetIndex)
                        },
                        onDragCancel = {
                            scope.launch {
                                thumbOffsetPx.animateTo(
                                    selectedIndex * segmentWidthPx,
                                    animationSpec = fluidSnapSpring(),
                                )
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            // TRACK 1:1: posisi baru = nilai live + delta jari, lalu rubber-band di ujung.
                            val raw = thumbOffsetPx.value + dragAmount // detectHorizontalDragGestures: dragAmount sudah Float sumbu-x
                            val maxOffset = labels.lastIndex * segmentWidthPx
                            val bounded = when {
                                raw < 0f -> rubberbandOffset(raw, segmentWidthPx)
                                raw > maxOffset -> maxOffset + rubberbandOffset(raw - maxOffset, segmentWidthPx)
                                else -> raw
                            }
                            scope.launch { thumbOffsetPx.snapTo(bounded) }
                            val now = change.uptimeMillis
                            if (lastMoveTimeMs >= 0L) {
                                val dt = (now - lastMoveTimeMs).coerceAtLeast(1L)
                                dragVelocityPxPerSec =
                                    ((bounded - lastMoveOffsetPx) / dt.toFloat()) * 1000f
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
                    .offset { IntOffset(thumbOffsetPx.value.roundToInt(), 0) }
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
