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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Brush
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

/**
 * Grup inset klasik: kartu solid 14.dp, baris-baris di dalamnya dipisah
 * hairline inset (bukan kartu terpisah dengan gap). Border mengikuti lebar
 * token (0.5.dp light/dark, 1.dp AMOLED/high-contrast).
 */
@Composable
fun FluidInsetGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalAppleFluidColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = AppleFluidRadii.grouped,
        color = colors.groupedCard,
        border = BorderStroke(colors.hairlineWidth, colors.hairline),
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

/** Hairline inset: mulai setelah leading icon container (default 56.dp = 40 + padding). */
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

/** Hairline full-width sesuai token (0.5.dp, atau 1.dp di AMOLED). */
@Composable
fun FluidHairline(modifier: Modifier = Modifier) {
    val colors = LocalAppleFluidColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(colors.hairlineWidth)
            .background(colors.hairline),
    )
}

/**
 * Fade tepi scroll vertikal yang bersih: gradien solid→transparan di atas &
 * bawah, tanpa efek blur apa pun. Hanya digambar di APPLE_FLUID; di gaya
 * lain fungsi ini diam total supaya nol pixel M3E berubah.
 */
@Composable
fun BoxScope.FluidScrollEdgeFades(
    fadeColor: Color,
    topHeight: Dp = 28.dp,
    bottomHeight: Dp = 28.dp,
) {
    if (!isAppleFluid()) return
    Box(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .height(topHeight)
            .background(Brush.verticalGradient(listOf(fadeColor, Color.Transparent))),
    )
    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(bottomHeight)
            .background(Brush.verticalGradient(listOf(Color.Transparent, fadeColor))),
    )
}
