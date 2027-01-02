/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.components

/**
 * Gudang komponen Material 3 Expressive racikan sendiri buat Vaultline (soalnya material3:1.4.0 di compileSdk 37 belum bawa API eksperimental M3E). Isinya mulai dari segmented list tanpa border, connected button group yang morfin sudutnya, FAB menu ber-scrim, floating toolbar, progress bar bergelombang, empty state langsung di kanvas, sampai accordion detail lanjutan.
 */

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import android.provider.Settings
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.vaultCardShape
import com.example.ui.components.vaultControlShape
import com.example.ui.components.vaultSheetShape
import com.example.ui.components.vaultTagShape
import com.example.ui.theme.VaultlineExpressiveShapes
import com.example.ui.theme.VaultlineMotion
import com.example.ui.theme.pressScale
import kotlin.math.PI
import kotlin.math.sin

@Composable
private fun rememberReducedMotion(): Boolean {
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

/** Borderless segmented list container with tight 2dp gaps inspired by M3 Expressive lists. */
@Composable
fun VaultlineSegmentedColumn(
    modifier: Modifier = Modifier,
    gap: Dp = 2.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(gap),
        content = content,
    )
}

/** Single row inside a [VaultlineSegmentedColumn] using outer/inner expressive corner morphing. */
@Composable
fun VaultlineSegmentedItem(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    ExpressiveGroupCard(
        shape = expressiveGroupShape(index, count),
        modifier = modifier,
        containerColor = containerColor,
        onClick = onClick,
        content = content,
    )
}

/** Empty state sitting directly on canvas with generous whitespace, organic emblem, and optional CTA. */
@Composable
fun VaultlineEmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    actionIcon: ImageVector? = null,
    actionTestTag: String? = null,
    onAction: (() -> Unit)? = null,
    tonalAction: Boolean = true,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .clip(vaultSheetShape())
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(14.dp))
            val btnMod = Modifier
                .minimumInteractiveComponentSize()
                .heightIn(min = 42.dp)
                .then(if (actionTestTag != null) Modifier.testTag(actionTestTag) else Modifier)
            if (tonalAction) {
                FilledTonalButton(
                    onClick = onAction,
                    shape = vaultControlShape(),
                    modifier = btnMod,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                ) {
                    if (actionIcon != null) {
                        Icon(actionIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(actionLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else {
                Button(
                    onClick = onAction,
                    shape = vaultControlShape(),
                    modifier = btnMod,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                ) {
                    if (actionIcon != null) {
                        Icon(actionIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(actionLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

data class ConnectedOption<T>(
    val value: T,
    val label: String,
    val icon: ImageVector? = null,
    val testTag: String? = null,
)

/** M3 Expressive connected button group with animated corner & container morphing on selection. */
@Composable
fun <T> VaultlineConnectedButtonGroup(
    options: List<ConnectedOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val outer = vaultExpressiveRadius(VaultlineExpressiveShapes.connectedOuter)
    val inner = vaultExpressiveRadius(VaultlineExpressiveShapes.connectedInner)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { idx, opt ->
            val isSelected = opt.value == selected
            val isFirst = idx == 0
            val isLast = idx == options.lastIndex
            val targetStart by animateDpAsState(
                targetValue = if (isSelected || isFirst) outer else inner,
                animationSpec = VaultlineMotion.fastSpatialSpring(),
                label = "conn_start",
            )
            val targetEnd by animateDpAsState(
                targetValue = if (isSelected || isLast) outer else inner,
                animationSpec = VaultlineMotion.fastSpatialSpring(),
                label = "conn_end",
            )
            val bg by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                animationSpec = VaultlineMotion.effectsSpring(),
                label = "conn_bg",
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = VaultlineMotion.effectsSpring(),
                label = "conn_fg",
            )
            val shape = RoundedCornerShape(
                topStart = targetStart,
                bottomStart = targetStart,
                topEnd = targetEnd,
                bottomEnd = targetEnd,
            )
            val interactionSource = remember { MutableInteractionSource() }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .pressScale(interactionSource, pressedScale = 0.96f)
                    .clip(shape)
                    .semantics {
                        this.role = Role.RadioButton
                        this.selected = isSelected
                    }
                    .clickable(
                        interactionSource = interactionSource,
                        indication = ripple(),
                        onClick = { onSelect(opt.value) },
                    )
                    .then(if (opt.testTag != null) Modifier.testTag(opt.testTag) else Modifier),
                color = bg,
                shape = shape,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (opt.icon != null) {
                        Icon(
                            imageVector = opt.icon,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = opt.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = fg,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

data class FilterPillItem<T>(
    val value: T,
    val label: String,
    val count: Int? = null,
    val icon: ImageVector? = null,
    val testTag: String? = null,
)

/** Full-bleed edge-to-edge horizontally scrollable filter chip row with borderless tonal pills. */
@Composable
fun <T> VaultlineFilterChipRow(
    items: List<FilterPillItem<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 16.dp,
    trailingFadeColor: Color? = MaterialTheme.colorScheme.background,
) {
    val rowState = rememberLazyListState()
    val showEndFade by remember { derivedStateOf { rowState.canScrollForward } }
    Box(modifier = modifier.fillMaxWidth()) {
        LazyRow(
            state = rowState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            itemsIndexed(items, key = { idx, it -> "${it.label}_$idx" }) { _, item ->
                val isSelected = item.value == selected
                val bg by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    animationSpec = VaultlineMotion.effectsSpring(),
                    label = "pill_bg",
                )
                val fg by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = VaultlineMotion.effectsSpring(),
                    label = "pill_fg",
                )
                val interactionSource = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .pressScale(interactionSource, pressedScale = 0.96f)
                        .semantics {
                            this.role = Role.Tab
                            this.selected = isSelected
                        }
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = ripple(),
                            onClick = { onSelect(item.value) },
                        )
                        .then(if (item.testTag != null) Modifier.testTag(item.testTag) else Modifier),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = bg,
                        shadowElevation = 0.dp,
                        modifier = Modifier.heightIn(min = 36.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (item.icon != null) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = fg,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = fg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (item.count != null) {
                                Text(
                                    text = "${item.count}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = fg.copy(alpha = 0.8f),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
        if (trailingFadeColor != null && showEndFade) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(28.dp)
                    .height(48.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, trailingFadeColor),
                        ),
                    ),
            )
        }
    }
}

/** Kapsul filter tersegmentasi ala TeleDrive: satu wadah tonal, segmen aktif primaryContainer. Tinggi visual 36dp, area sentuh tetap 48dp. */
@Composable
fun <T> VaultSegmentedFilter(
    items: List<FilterPillItem<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = vaultTagShape(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = 0.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item ->
                val isSelected = item.value == selected
                val bg by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    animationSpec = VaultlineMotion.effectsSpring(),
                    label = "segmented_bg",
                )
                val fg by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = VaultlineMotion.effectsSpring(),
                    label = "segmented_fg",
                )
                val interactionSource = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .pressScale(interactionSource, pressedScale = 0.96f)
                        .clip(vaultTagShape())
                        .semantics {
                            this.role = Role.Tab
                            this.selected = isSelected
                        }
                        .clickable(
                            interactionSource = interactionSource,
                            indication = ripple(),
                            onClick = { onSelect(item.value) },
                        )
                        .then(if (item.testTag != null) Modifier.testTag(item.testTag) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .clip(vaultTagShape())
                            .background(bg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

data class FabMenuAction(
    val label: String,
    val icon: ImageVector,
    val testTag: String? = null,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/** M3 Expressive expandable Floating Action Button Menu with scrim, BackHandler, and rotating + -> ×. */
@Composable
fun VaultlineFabMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: List<FabMenuAction>,
    toggleContentDescription: String,
    modifier: Modifier = Modifier,
    toggleTestTag: String = "fab_menu_toggle",
    iconTint: Color = MaterialTheme.colorScheme.onPrimary,
    containerColor: Color = MaterialTheme.colorScheme.primary,
) {
    if (expanded) {
        BackHandler { onExpandedChange(false) }
    }
    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(160)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onExpandedChange(false) },
                    ),
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(160)) + slideInVertically(VaultlineMotion.fastSpatialSpring()) { it / 2 },
                exit = fadeOut(tween(120)) + slideOutVertically(tween(120)) { it / 2 },
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items.forEach { item ->
                        Surface(
                            shape = vaultControlShape(),
                            color = if (item.enabled) {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(vaultControlShape())
                                .clickable(enabled = item.enabled) {
                                    onExpandedChange(false)
                                    item.onClick()
                                }
                                .then(if (item.testTag != null) Modifier.testTag(item.testTag) else Modifier),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 18.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (item.enabled) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    },
                                    maxLines = 1,
                                )
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = if (item.enabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
            val rotation by animateFloatAsState(
                targetValue = if (expanded) 45f else 0f,
                animationSpec = VaultlineMotion.fastSpatialSpring(),
                label = "fab_rot",
            )
            FloatingActionButton(
                onClick = { onExpandedChange(!expanded) },
                containerColor = if (expanded) MaterialTheme.colorScheme.primary else containerColor,
                contentColor = if (expanded) MaterialTheme.colorScheme.onPrimary else iconTint,
                shape = if (expanded) vaultSheetShape() else vaultCardShape(),
                modifier = Modifier.size(56.dp).testTag(toggleTestTag),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = toggleContentDescription,
                    modifier = Modifier
                        .size(26.dp)
                        .graphicsLayer { rotationZ = rotation },
                )
            }
        }
    }
}

/** M3 Expressive floating horizontal pill toolbar for contextual multi-select or editor actions. */
@Composable
fun VaultlineHorizontalFloatingToolbar(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    content: @Composable RowScope.() -> Unit,
) {
    Surface(
        modifier = modifier.heightIn(min = 56.dp),
        shape = vaultControlShape(),
        color = containerColor,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            content = content,
        )
    }
}

/** M3 Expressive animated wavy linear progress indicator; smoothly flattens near 0% and 100%. */
@Composable
fun VaultlineWavyLinearProgressIndicator(
    progress: Float = 0f,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    amplitudeDp: Dp = 2.6.dp,
    wavelengthDp: Dp = 28.dp,
    strokeWidthDp: Dp = 3.5.dp,
    animateWave: Boolean = true,
    indeterminate: Boolean = false,
) {
    val clamped = progress.coerceIn(0f, 1f)
    val reducedMotion = rememberReducedMotion()
    val sweepProgress: Float = if (indeterminate && !reducedMotion) {
        val infiniteSweep = rememberInfiniteTransition(label = "wavy_sweep")
        infiniteSweep.animateFloat(
            initialValue = 0.06f,
            targetValue = 0.94f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "wavy_sweep_val",
        ).value
    } else if (indeterminate) {
        0.5f
    } else {
        clamped
    }
    val animatedProgress by animateFloatAsState(
        targetValue = if (indeterminate) sweepProgress else clamped,
        animationSpec = if (reducedMotion) tween(0) else VaultlineMotion.effectsSpring(),
        label = "wavy_progress",
    )
    val phase = if (reducedMotion || !animateWave || animatedProgress !in 0.02f..0.98f) {
        0f
    } else {
        val infinite = rememberInfiniteTransition(label = "wavy_phase")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "wavy_phase_val",
        ).value
    }
    val waveFactor = if (!reducedMotion && animateWave && animatedProgress in 0.02f..0.98f) 1f else 0f
    val smoothWave by animateFloatAsState(
        targetValue = waveFactor,
        animationSpec = tween(if (reducedMotion) 0 else 260),
        label = "wave_amp",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(12.dp)
            .semantics {
                progressBarRangeInfo = if (indeterminate) ProgressBarRangeInfo.Indeterminate else ProgressBarRangeInfo(clamped, 0f..1f)
            },
    ) {
        val midY = size.height / 2f
        val strokePx = strokeWidthDp.toPx()
        val ampPx = amplitudeDp.toPx() * smoothWave
        val wlPx = wavelengthDp.toPx().coerceAtLeast(12f)
        val activeEndX = size.width * animatedProgress
        val gapPx = 6.dp.toPx()

        if (activeEndX + gapPx < size.width) {
            drawLine(
                color = trackColor,
                start = androidx.compose.ui.geometry.Offset((activeEndX + gapPx).coerceAtLeast(0f), midY),
                end = androidx.compose.ui.geometry.Offset(size.width, midY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
        }

        if (activeEndX > 1f) {
            val path = Path()
            val step = 3f
            var x = 0f
            while (x <= activeEndX) {
                val y = midY + sin((x / wlPx) * 2f * PI.toFloat() - phase) * ampPx
                if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
                x += step
            }
            val endY = midY + sin((activeEndX / wlPx) * 2f * PI.toFloat() - phase) * ampPx
            path.lineTo(activeEndX, endY)
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

/** Organic rotating polygon loading indicator inspired by M3 Expressive LoadingIndicator. */
@Composable
fun VaultlineLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    indicatorColor: Color = MaterialTheme.colorScheme.primary,
) {
    val reducedMotion = rememberReducedMotion()
    val rotation: Float
    val pulse: Float
    if (reducedMotion) {
        rotation = 0f
        pulse = 1f
    } else {
        val infinite = rememberInfiniteTransition(label = "expressive_loader")
        rotation = infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
            label = "loader_rot",
        ).value
        pulse = infinite.animateFloat(
            initialValue = 0.88f,
            targetValue = 1.04f,
            animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
            label = "loader_pulse",
        ).value
    }
    Box(
        modifier = modifier
            .size(size)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            }
            .graphicsLayer {
                scaleX = pulse
                scaleY = pulse
                rotationZ = rotation
            }
            .clip(vaultControlShape())
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size * 0.44f)
                .clip(vaultTagShape())
                .background(indicatorColor),
        )
    }
}

/** Clean borderless accordion card used to tuck advanced sliders or technical diagnostics away. */
@Composable
fun VaultlineExpandableSection(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    testTag: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val chevronRot by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = VaultlineMotion.fastSpatialSpring(),
        label = "accordion_chevron",
    )
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(vaultExpressiveRadius(VaultlineExpressiveShapes.cardStandard)),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val stateText = stringResource(if (expanded) R.string.state_expanded else R.string.state_collapsed)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .semantics {
                        this.role = Role.Button
                        this.stateDescription = stateText
                    }
                    .clickable(onClick = onToggle)
                    .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (icon != null) {
                    ExpressiveIconBadge(
                        icon = icon,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        sizeDp = 36,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer { rotationZ = chevronRot },
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(VaultlineMotion.spatialSpring()) + fadeIn(tween(180)),
                exit = shrinkVertically(VaultlineMotion.effectsSpring()) + fadeOut(tween(120)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content,
                )
            }
        }
    }
}

/** Small helper chip with concise leading icon + text, borderless tonal. */
@Composable
fun VaultlineTonalBadge(
    text: String,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = vaultTagShape(),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/** Helper composable for calm M3E tonal icon button inside floating toolbars. */
@Composable
fun ToolbarActionChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    FilledTonalButton(
        onClick = onClick,
        shape = vaultControlShape(),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
