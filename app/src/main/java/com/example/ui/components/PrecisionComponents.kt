/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.components

/**
 * Primitif Precision Utility Vaultline: panel berbingkai 1dp tanpa bayangan, tile metrik
 * tabular, sparkline kecepatan yang digambar di draw phase, progress bar yang baca nilai
 * pas menggambar, chip protokol, sama banner gerbang tulis. Kontraknya ala component-design:
 * modifier dari pemanggil ditempel sekali di root, isi variabel lewat slot, ukuran layout
 * persuasi caller — file ini nggak maksa ukuran dari dalam komponen.
 */

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.VaultMetricMedium
import com.example.ui.theme.VaultMetricSmall
import com.example.ui.theme.VaultRadii
import com.example.ui.theme.VaultSpacing
import com.example.ui.theme.vaultReadOnlyTone
import com.example.ui.theme.vaultSourceBtTone
import com.example.ui.theme.vaultSourceHttpTone
import com.example.ui.theme.vaultSourceTgTone
import com.example.ui.theme.vaultWriteEnabledTone

/** Panel utilitas tenang: permukaan datar + border 1.dp hairline, elevation nol. */
@Composable
fun VaultPanel(
    modifier: Modifier = Modifier,
    shape: Shape = VaultRadii.card,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = color,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(content = content)
    }
}

/** Varian panel yang bisa diketuk; target sentuh dijaga minimal 48.dp oleh pemanggil layout. */
@Composable
fun VaultClickablePanel(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = VaultRadii.card,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = shape,
        color = color,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(content = content)
    }
}

/** Tile metrik presisi: nilai besar `tnum`, label kecil, sublabel opsional buat konteks. */
@Composable
fun VaultMetricTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    sublabel: String? = null,
) {
    val container = if (highlight) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val contentColor = if (highlight) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Surface(
        modifier = modifier,
        color = container,
        shape = VaultRadii.card,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = VaultSpacing.md, vertical = VaultSpacing.sm + 2.dp),
            verticalArrangement = Arrangement.spacedBy(VaultSpacing.xs - 2.dp),
        ) {
            Text(
                text = value,
                style = VaultMetricMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = if (highlight) 0.85f else 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (sublabel != null) {
                Text(
                    text = sublabel,
                    style = MonoNumericStyle,
                    color = contentColor.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Sparkline kecepatan ringan: semua perhitungan dan Path lifecycle-nya di draw phase,
 * jadi recomposition daftar transfer nggak ikut menanggung gambar grafik.
 */
@Composable
fun VaultSpeedSparkline(
    samples: List<Long>,
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.colorScheme.primary,
    fillColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
) {
    val path = remember { Path() }
    Canvas(modifier = modifier.fillMaxWidth().height(36.dp)) {
        val maxSample = (samples.maxOrNull() ?: 0L).coerceAtLeast(1L).toFloat()
        val horizontalPad = 2.dp.toPx()
        val usableWidth = (size.width - horizontalPad * 2f).coerceAtLeast(0f)
        val baselineY = size.height - 2.dp.toPx()
        val topY = 3.dp.toPx()
        if (samples.size < 2) {
            drawLine(
                color = lineColor.copy(alpha = 0.4f),
                start = Offset(horizontalPad, baselineY),
                end = Offset(size.width - horizontalPad, baselineY),
                strokeWidth = 1.5.dp.toPx(),
            )
            return@Canvas
        }
        path.reset()
        samples.forEachIndexed { index, sample ->
            val x = horizontalPad + usableWidth * (index.toFloat() / (samples.size - 1).toFloat())
            val normalized = sample.toFloat() / maxSample
            val y = baselineY - (baselineY - topY) * normalized
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        // Area isian lembut di bawah garis.
        val fillPath = Path()
        fillPath.addPath(path)
        fillPath.lineTo(horizontalPad + usableWidth, baselineY)
        fillPath.lineTo(horizontalPad, baselineY)
        fillPath.close()
        drawPath(fillPath, color = fillColor)
        drawPath(path, color = lineColor, style = Stroke(width = 1.5.dp.toPx()))
    }
}

/**
 * Progress bar presisi: nilai dibaca dari lambda di dalam draw phase, jadi `Box` ini
 * tidak perlu recomposition tiap tick — yang berubah cukup gambarannya. Nilai pada
 * layar tetap disampaikan juga lewat teks byte di sebelahnya.
 */
@Composable
fun VaultProgressBar(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(4.dp)
            .drawBehind {
                val radius = size.height / 2f
                drawRoundRect(
                    color = trackColor,
                    cornerRadius = CornerRadius(radius, radius),
                )
                val fraction = progress().coerceIn(0f, 1f)
                if (fraction > 0f) {
                    drawRoundRect(
                        color = color,
                        size = Size(size.width * fraction, size.height),
                        cornerRadius = CornerRadius(radius, radius),
                    )
                }
            },
    )
}

/** Protokol transfer buat chip: HTTP (unduhan web), BT (torrent), TG (lane Telegram). */
enum class VaultProtocol { HTTP, BT, TG }

/** Chip protokol ringkas berbingkai 1.dp; makna selalu dari label teks, bukan warna saja. */
@Composable
fun VaultProtocolChip(
    protocol: VaultProtocol,
    modifier: Modifier = Modifier,
) {
    val tone = when (protocol) {
        VaultProtocol.HTTP -> vaultSourceHttpTone()
        VaultProtocol.BT -> vaultSourceBtTone()
        VaultProtocol.TG -> vaultSourceTgTone()
    }
    val label = when (protocol) {
        VaultProtocol.HTTP -> stringResource(R.string.transfers_source_http)
        VaultProtocol.BT -> stringResource(R.string.transfers_source_bt)
        VaultProtocol.TG -> stringResource(R.string.transfers_source_tg)
    }
    Surface(
        modifier = modifier,
        shape = VaultRadii.tag,
        color = tone.container,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, tone.border),
    ) {
        Text(
            text = label,
            style = MonoNumericStyle,
            color = tone.foreground,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = VaultSpacing.sm - 2.dp, vertical = VaultSpacing.xs - 2.dp),
        )
    }
}

/**
 * Banner status gerbang tulis (read-only vs write-enabled). Komponen ini sengaja belum
 * dipasang persisten di shell: core saat ini selalu melaporkan writable, dan indikator
 * keamanan palsu lebih berbahaya daripada tidak ada indikator sama sekali.
 */
@Composable
fun VaultWriteGateBanner(
    readOnly: Boolean,
    modifier: Modifier = Modifier,
    title: String? = null,
    body: String? = null,
) {
    val tone = if (readOnly) vaultReadOnlyTone() else vaultWriteEnabledTone()
    Surface(
        modifier = modifier,
        shape = VaultRadii.card,
        color = tone.container,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, tone.border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = VaultSpacing.md, vertical = VaultSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VaultSpacing.sm),
        ) {
            Icon(
                imageVector = if (readOnly) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                contentDescription = null,
                tint = tone.foreground,
                modifier = Modifier.size(18.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = title ?: stringResource(
                        if (readOnly) R.string.write_gate_readonly_title else R.string.write_gate_enabled_title,
                    ),
                    style = VaultMetricSmall,
                    color = tone.foreground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = body ?: stringResource(
                        if (readOnly) R.string.write_gate_readonly_body else R.string.write_gate_enabled_body,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = tone.foreground.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** State loading awal yang tenang: satu indikator di tengah, tanpa shimmer dekoratif. */
@Composable
fun VaultLoadingState(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        VaultlineLoadingIndicator()
    }
}

/** State error yang bisa ditindaklanjuti, di atas VaultlineEmptyState existing. */
@Composable
fun VaultErrorState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    VaultlineEmptyState(
        icon = Icons.Outlined.ErrorOutline,
        title = title,
        body = body,
        modifier = modifier,
        actionLabel = actionLabel,
        onAction = onAction,
    )
}
