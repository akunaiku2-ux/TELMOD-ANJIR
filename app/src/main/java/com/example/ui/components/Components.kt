/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package com.example.ui.components

/**
 * Koleksi komponen UI reusable Vaultline: card grup rounded ala M3, DockedBottomNavBar nempel rapi di bawah, ReadOnlyBanner, grafik segmen kategori, generator matriks QR via ZXing, sampai VaultPullToRefreshBox yang springy buat empat tab utama.
 */

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.CategoryArchiveColor
import com.example.ui.theme.CategoryAudioColor
import com.example.ui.theme.CategoryDocColor
import com.example.ui.theme.CategoryImageColor
import com.example.ui.theme.CategoryVideoColor
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.StatusWarnColor
import com.example.ui.theme.VaultlineMotion
import com.example.ui.theme.pressScale
import com.example.ui.theme.statusForeground
import com.example.ui.theme.statusWarnForeground
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import vaultline.model.FileCategory
import vaultline.model.SelfCheckStatus

fun expressiveGroupShape(index: Int, count: Int): Shape {
    val outer = 22.dp
    val inner = 6.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

@Composable
fun matteHairlineBorder(alphaScale: Float = 1f): BorderStroke =
    BorderStroke(
        width = 0.75.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = alphaScale.coerceIn(0f, 1f)),
    )

@Composable
fun ExpressiveIconBadge(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    sizeDp: Int = 40,
    containerColor: Color? = null,
) {
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(percent = 32))
            .background(containerColor ?: tint.copy(alpha = 0.13f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size((sizeDp * 0.50f).dp),
        )
    }
}

@Composable
fun ExpressiveGroupCard(
    shape: Shape,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .pressScale(interactionSource, pressedScale = 0.985f)
                        .clip(shape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = ripple(),
                            onClick = onClick,
                        )
                } else {
                    Modifier
                },
            ),
        color = containerColor,
        shape = shape,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        content()
    }
}

data class DockedNavItem<T>(
    val route: T,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon,
    val testTag: String,
    val badgeCount: Int = 0,
)

@Composable
fun <T> DockedBottomNavBar(
    items: List<DockedNavItem<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .height(66.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items.forEach { item ->
                        val active = item.route == selected
                        val interactionSource = remember { MutableInteractionSource() }
                        val fg by animateColorAsState(
                            targetValue = if (active) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = tween(160),
                            label = "dock_nav_fg",
                        )
                        val indicatorWidth by animateDpAsState(
                            targetValue = if (active) 52.dp else 0.dp,
                            animationSpec = VaultlineMotion.snappySpring(),
                            label = "dock_nav_indicator_w",
                        )
                        val indicatorAlpha by animateFloatAsState(
                            targetValue = if (active) 1f else 0f,
                            animationSpec = tween(150),
                            label = "dock_nav_indicator_a",
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (active) 1.04f else 1f,
                            animationSpec = VaultlineMotion.snappySpring(),
                            label = "dock_nav_icon_scale",
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .semantics {
                                    this.role = Role.Tab
                                    this.selected = active
                                }
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    onClick = { onSelect(item.route) },
                                )
                                .testTag(item.testTag),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Box(
                                    modifier = Modifier.height(30.dp).width(56.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(indicatorWidth)
                                            .height(30.dp)
                                            .graphicsLayer { alpha = indicatorAlpha }
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                    )
                                    Box(contentAlignment = Alignment.TopEnd) {
                                        Icon(
                                            imageVector = if (active) item.selectedIcon else item.icon,
                                            contentDescription = item.label,
                                            tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer else fg,
                                            modifier = Modifier
                                                .size(21.dp)
                                                .graphicsLayer {
                                                    scaleX = iconScale
                                                    scaleY = iconScale
                                                },
                                        )
                                        if (item.badgeCount > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .offset(x = 4.dp, y = (-2).dp)
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) MaterialTheme.colorScheme.onSurface else fg,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReadOnlyBanner(
    readOnly: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val bg by animateColorAsState(
        targetValue = if (readOnly) {
            StatusWarnColor.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        },
        animationSpec = tween(220),
        label = "banner_bg",
    )
    val warnFg = statusWarnForeground()
    val fg by animateColorAsState(
        targetValue = if (readOnly) {
            warnFg
        } else {
            MaterialTheme.colorScheme.primary
        },
        animationSpec = tween(220),
        label = "banner_fg",
    )
    val titleColor by animateColorAsState(
        targetValue = if (readOnly) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onPrimaryContainer
        },
        animationSpec = tween(220),
        label = "banner_title",
    )
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .pressScale(interactionSource, pressedScale = 0.985f)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(
                            interactionSource = interactionSource,
                            indication = ripple(),
                            onClick = onClick,
                        )
                } else {
                    Modifier
                },
            ),
        color = bg,
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedContent(
                targetState = readOnly,
                transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                label = "lock_icon_swap",
            ) { isLocked ->
                Icon(
                    imageVector = if (isLocked) VaultIcons.Lock else VaultIcons.Unlock,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(if (readOnly) R.string.banner_read_only_title else R.string.banner_read_write_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = titleColor,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = stringResource(if (readOnly) R.string.banner_read_only_body else R.string.banner_read_write_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onClick != null) {
                Icon(
                    imageVector = VaultIcons.ChevronRight,
                    contentDescription = null,
                    tint = fg.copy(alpha = 0.8f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
fun AnimatedMetricText(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (slideInVertically(animationSpec = tween(220)) { it / 2 } + fadeIn(tween(200))) togetherWith
                (slideOutVertically(animationSpec = tween(160)) { -it / 2 } + fadeOut(tween(140)))
        },
        modifier = modifier,
        label = "metric_swap",
    ) { target ->
        Text(
            text = target,
            style = style,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

data class StorageSegment(val fraction: Float, val color: Color)

@Composable
fun CategoryBreakdownBar(
    segments: List<StorageSegment>,
    trackColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(CircleShape)
            .drawBehind {
                drawRoundRect(
                    color = trackColor,
                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                )
            },
    ) {
        val gap = 3.dp.toPx()
        val nonZero = segments.filter { it.fraction > 0.01f }
        if (nonZero.isEmpty()) return@Canvas
        val totalFraction = nonZero.sumOf { it.fraction.toDouble() }.toFloat().coerceAtLeast(0.01f)
        val totalGap = gap * (nonZero.size - 1).coerceAtLeast(0)
        val available = (size.width - totalGap).coerceAtLeast(0f)
        var cursorX = 0f
        nonZero.forEachIndexed { idx, seg ->
            val w = if (idx == nonZero.lastIndex) {
                (size.width - cursorX).coerceAtLeast(0f)
            } else {
                (available * (seg.fraction / totalFraction)).coerceAtLeast(6.dp.toPx())
            }
            drawRoundRect(
                color = seg.color,
                topLeft = Offset(cursorX, 0f),
                size = Size(w.coerceAtMost(size.width - cursorX), size.height),
                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
            )
            cursorX += w + gap
        }
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { heading() },
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = MonoNumericStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    VaultlineEmptyState(
        icon = icon,
        title = title,
        body = body,
        modifier = modifier,
    )
}

@Composable
fun StatusPill(text: String, status: SelfCheckStatus, modifier: Modifier = Modifier) {
    val bgBase = when (status) {
        SelfCheckStatus.OK -> com.example.ui.theme.StatusOkColor
        SelfCheckStatus.WARN -> StatusWarnColor
        SelfCheckStatus.FAIL -> com.example.ui.theme.StatusFailColor
    }
    val fg = statusForeground(status)
    Surface(
        modifier = modifier,
        color = bgBase.copy(alpha = 0.14f),
        shape = CircleShape,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

fun categoryIcon(isFolder: Boolean, category: FileCategory): ImageVector = when {
    isFolder -> VaultIcons.Files
    category == FileCategory.VIDEO -> VaultFileIcons.Video
    category == FileCategory.AUDIO -> VaultFileIcons.Audio
    category == FileCategory.IMAGE -> VaultIcons.Gallery
    category == FileCategory.DOCUMENT -> VaultFileIcons.Document
    category == FileCategory.ARCHIVE -> VaultFileIcons.Archive
    else -> VaultFileIcons.Generic
}

@Composable
fun categoryTint(isFolder: Boolean, category: FileCategory): Color = when {
    isFolder -> MaterialTheme.colorScheme.primary
    category == FileCategory.VIDEO -> CategoryVideoColor
    category == FileCategory.AUDIO -> CategoryAudioColor
    category == FileCategory.IMAGE -> CategoryImageColor
    category == FileCategory.DOCUMENT -> CategoryDocColor
    category == FileCategory.ARCHIVE -> CategoryArchiveColor
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

fun encodeQrBitMatrix(payload: String, errorCorrection: ErrorCorrectionLevel = ErrorCorrectionLevel.M): BitMatrix {
    val hints = mapOf(
        EncodeHintType.CHARACTER_SET to "UTF-8",
        EncodeHintType.ERROR_CORRECTION to errorCorrection,
        EncodeHintType.MARGIN to 4,
    )
    return QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 0, 0, hints)
}

@Composable
fun QrCodeMatrix(payload: String, description: String, modifier: Modifier = Modifier) {
    val matrix = remember(payload) { runCatching { encodeQrBitMatrix(payload) }.getOrNull() }
    Surface(
        modifier = modifier.semantics { contentDescription = description },
        color = if (matrix != null) Color.White else MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        if (matrix != null) {
            Canvas(modifier = Modifier.padding(12.dp).size(220.dp)) {
                val moduleW = size.width / matrix.width.toFloat()
                val moduleH = size.height / matrix.height.toFloat()
                for (y in 0 until matrix.height) {
                    for (x in 0 until matrix.width) {
                        if (matrix.get(x, y)) {
                            drawRect(
                                color = Color.Black,
                                topLeft = Offset(x * moduleW, y * moduleH),
                                size = Size(moduleW + 0.35f, moduleH + 0.35f),
                            )
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier.padding(12.dp).size(220.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val ptrState = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = ptrState,
        modifier = modifier,
        indicator = {
            VaultRefreshIndicator(
                state = ptrState,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        },
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VaultRefreshIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier,
) {
    val fraction = if (isRefreshing) 1f else state.distanceFraction.coerceIn(0f, 1.35f)
    val visible = isRefreshing || fraction > 0.04f
    val targetScale = when {
        isRefreshing -> 1f
        fraction > 0.04f -> (0.55f + 0.45f * fraction.coerceAtMost(1f))
        else -> 0f
    }
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = VaultlineMotion.snappySpring(),
        label = "ptr_scale",
    )
    val offsetY by animateDpAsState(
        targetValue = if (isRefreshing) 14.dp else (fraction * 56f).dp - 42.dp,
        animationSpec = VaultlineMotion.spatialSpring(),
        label = "ptr_offset",
    )

    if (visible || scale > 0.02f) {
        Surface(
            modifier = modifier
                .offset(y = offsetY)
                .size(44.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    alpha = (fraction * 1.4f).coerceIn(0f, 1f)
                }
                .testTag("pull_refresh_indicator"),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 0.dp,
            shadowElevation = 3.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isRefreshing) {
                    VaultlineLoadingIndicator(
                        size = 28.dp,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        indicatorColor = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Icon(
                        imageVector = VaultIcons.Refresh,
                        contentDescription = stringResource(R.string.action_refresh),
                        tint = if (fraction >= 1f) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer {
                                rotationZ = fraction * 270f
                            },
                    )
                }
            }
        }
    }
}

