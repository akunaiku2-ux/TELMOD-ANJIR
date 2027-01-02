/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.components

/**
 * Primitif expressive Vaultline: panel tonal tanpa bingkai, tile metrik tabular,
 * bar chart kecepatan yang digambar di draw phase, progress tebal yang baca nilai
 * pas menggambar, chip protokol pill, sama banner gerbang tulis. Kontraknya ala
 * component-design: modifier dari pemanggil ditempel sekali di root, isi variabel
 * lewat slot, ukuran layout persuasi caller — file ini nggak maksa ukuran dari dalam komponen.
 */

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.statusFailForeground
import com.example.ui.theme.statusOkForeground
import com.example.ui.theme.statusWarnForeground
import com.example.ui.theme.StatusFailColor
import com.example.ui.theme.StatusOkColor
import com.example.ui.theme.StatusWarnColor
import com.example.ui.theme.ExpressiveMetricMedium
import com.example.ui.theme.ExpressiveMetricSmall
import com.example.ui.theme.ExpressiveRadii
import com.example.ui.components.vaultCardShape
import com.example.ui.components.vaultControlShape
import com.example.ui.components.vaultSheetShape
import com.example.ui.theme.ExpressiveSpacing
import com.example.ui.theme.expressiveReadOnlyTone
import com.example.ui.theme.expressiveSourceBtTone
import com.example.ui.theme.expressiveSourceHttpTone
import com.example.ui.theme.expressiveSourceTgTone
import com.example.ui.theme.expressiveWriteEnabledTone

/** Panel tonal tenang: hierarki dari surfaceContainer, tanpa bingkai, elevation nol. */
@Composable
fun ExpressivePanel(
    modifier: Modifier = Modifier,
    shape: Shape = ExpressiveRadii.card,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    content: @Composable ColumnScope.() -> Unit,
) {
    val resolvedShape = if (shape === ExpressiveRadii.card) vaultCardShape() else shape
    Surface(
        modifier = modifier,
        shape = resolvedShape,
        color = color,
        shadowElevation = 0.dp,
    ) {
        Column(content = content)
    }
}

/** Tile metrik expressive: nilai besar `tnum`, label kecil, sublabel opsional buat konteks. */
@Composable
fun ExpressiveMetricTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    sublabel: String? = null,
) {
    val container = if (highlight) {
        MaterialTheme.colorScheme.primaryContainer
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
        shape = vaultCardShape(),
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = ExpressiveSpacing.md, vertical = ExpressiveSpacing.sm + 2.dp),
            verticalArrangement = Arrangement.spacedBy(ExpressiveSpacing.xs - 2.dp),
        ) {
            Text(
                text = value,
                style = ExpressiveMetricMedium,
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
 * Bar chart kecepatan expressive: batang kapsul vertikal yang digambar di draw
 * phase, dinormalisasi ke sampel maksimum. Semua batang memakai warna penuh;
 * keadaan kosong (kurang dari 2 sampel) digambar baseline hairline yang jujur.
 */
@Composable
fun ExpressiveSpeedBars(
    samples: List<Long>,
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.colorScheme.primary,
) {
    Canvas(modifier = modifier.fillMaxWidth().height(52.dp)) {
        val maxSample = (samples.maxOrNull() ?: 0L).coerceAtLeast(1L).toFloat()
        val horizontalPad = 2.dp.toPx()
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
        val usableWidth = (size.width - horizontalPad * 2f).coerceAtLeast(0f)
        val slot = usableWidth / samples.size
        val barWidth = (slot * 0.62f).coerceAtLeast(2.dp.toPx())
        val corner = barWidth / 2f
        samples.forEachIndexed { index, sample ->
            val fraction = (sample.toFloat() / maxSample).coerceIn(0f, 1f)
            val barHeight = ((baselineY - topY) * fraction).coerceAtLeast(2.dp.toPx())
            val left = horizontalPad + slot * index + (slot - barWidth) / 2f
            drawRoundRect(
                color = lineColor,
                topLeft = Offset(left, baselineY - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(corner, corner),
            )
        }
    }
}


/**
 * Progress bar expressive: nilai dibaca dari lambda di dalam draw phase, jadi `Box` ini
 * tidak perlu recomposition tiap tick — yang berubah cukup gambarannya. Nilai pada
 * layar tetap disampaikan juga lewat teks byte di sebelahnya.
 */
@Composable
fun ExpressiveProgressBar(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp)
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
enum class ExpressiveProtocol { HTTP, BT, TG }

/** Chip protokol pill tonal; makna selalu dari label teks, bukan warna saja. */
@Composable
fun ExpressiveProtocolChip(
    protocol: ExpressiveProtocol,
    modifier: Modifier = Modifier,
) {
    val tone = when (protocol) {
        ExpressiveProtocol.HTTP -> expressiveSourceHttpTone()
        ExpressiveProtocol.BT -> expressiveSourceBtTone()
        ExpressiveProtocol.TG -> expressiveSourceTgTone()
    }
    val label = when (protocol) {
        ExpressiveProtocol.HTTP -> stringResource(R.string.transfers_source_http)
        ExpressiveProtocol.BT -> stringResource(R.string.transfers_source_bt)
        ExpressiveProtocol.TG -> stringResource(R.string.transfers_source_tg)
    }
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = tone.container,
        shadowElevation = 0.dp,
    ) {
        Text(
            text = label,
            style = MonoNumericStyle,
            color = tone.foreground,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = ExpressiveSpacing.sm - 2.dp, vertical = ExpressiveSpacing.xs - 2.dp),
        )
    }
}

/**
 * Banner status gerbang tulis (read-only vs write-enabled). Komponen ini sengaja belum
 * dipasang persisten di shell: core saat ini selalu melaporkan writable, dan indikator
 * keamanan palsu lebih berbahaya daripada tidak ada indikator sama sekali.
 */
@Composable
fun ExpressiveWriteGateCard(
    readOnly: Boolean,
    modifier: Modifier = Modifier,
    title: String? = null,
    body: String? = null,
) {
    val tone = if (readOnly) expressiveReadOnlyTone() else expressiveWriteEnabledTone()
    Surface(
        modifier = modifier,
        shape = vaultCardShape(),
        color = tone.container,
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = ExpressiveSpacing.md, vertical = ExpressiveSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ExpressiveSpacing.sm),
        ) {
            Icon(
                imageVector = if (readOnly) VaultIcons.Lock else VaultIcons.Unlock,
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
                    style = ExpressiveMetricSmall,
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
fun ExpressiveLoadingState(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        VaultlineLoadingIndicator()
    }
}

/** Header seksi expressive: judul + hitungan `tnum` opsional + aksi trailing opsional. */
@Composable
fun ExpressiveSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    countText: String? = null,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ExpressiveSpacing.sm),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (countText != null) {
            Text(
                text = countText,
                style = MonoNumericStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        trailingAction?.invoke()
    }
}

/** Nada badge status: netral secara default; semantik hanya untuk state nyata. */
enum class ExpressiveBadgeTone { NEUTRAL, OK, WARN, FAIL, INFO }

/** Pill status tonal; makna selalu dari teks, bukan warna saja. */
@Composable
fun ExpressiveStatusPill(
    text: String,
    modifier: Modifier = Modifier,
    toneKind: ExpressiveBadgeTone = ExpressiveBadgeTone.NEUTRAL,
) {
    val (foreground, container, border) = when (toneKind) {
        ExpressiveBadgeTone.NEUTRAL -> Triple(
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.surfaceContainer,
            MaterialTheme.colorScheme.outlineVariant,
        )
        ExpressiveBadgeTone.OK -> Triple(
            statusOkForeground(),
            StatusOkColor.copy(alpha = 0.12f),
            StatusOkColor.copy(alpha = 0.45f),
        )
        ExpressiveBadgeTone.WARN -> Triple(
            statusWarnForeground(),
            StatusWarnColor.copy(alpha = 0.12f),
            StatusWarnColor.copy(alpha = 0.45f),
        )
        ExpressiveBadgeTone.FAIL -> Triple(
            statusFailForeground(),
            StatusFailColor.copy(alpha = 0.12f),
            StatusFailColor.copy(alpha = 0.45f),
        )
        ExpressiveBadgeTone.INFO -> Triple(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
        )
    }
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = container,
        shadowElevation = 0.dp,
    ) {
        Text(
            text = text,
            style = MonoNumericStyle,
            color = foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = ExpressiveSpacing.sm - 2.dp, vertical = ExpressiveSpacing.xs - 2.dp),
        )
    }
}

/** Tombol utama expressive: visual 42.dp ramping, target sentuh tetap ≥48.dp, radius `control`. */
@Composable
fun ExpressivePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    shape: Shape = ExpressiveRadii.control,
) {
    val resolvedShape = if (shape === ExpressiveRadii.control) vaultControlShape() else shape
    Button(
        onClick = onClick,
        modifier = modifier.minimumInteractiveComponentSize().heightIn(min = 42.dp),
        enabled = enabled && !loading,
        shape = resolvedShape,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = LocalContentColor.current,
                strokeWidth = 2.dp,
            )
            Box(modifier = Modifier.size(ExpressiveSpacing.sm))
        }
        Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Tombol sekunder tonal untuk aksi pendukung yang tetap ramping (visual 42.dp, sentuh ≥48.dp). */
@Composable
fun ExpressiveTonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    shape: Shape = ExpressiveRadii.control,
) {
    val resolvedShape = if (shape === ExpressiveRadii.control) vaultControlShape() else shape
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.minimumInteractiveComponentSize().heightIn(min = 42.dp),
        enabled = enabled && !loading,
        shape = resolvedShape,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = LocalContentColor.current,
                strokeWidth = 2.dp,
            )
            Box(modifier = Modifier.size(ExpressiveSpacing.sm))
        }
        Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Tombol destruktif: merah lembut dari token error, bukan merah neon. */
@Composable
fun ExpressiveDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        shape = vaultControlShape(),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
        ),
    ) {
        Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** IconButton expressive: contentDescription wajib (non-null) agar tak pernah bisu di TalkBack. */
@Composable
fun ExpressiveIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = androidx.compose.ui.graphics.Color.Unspecified,
) {
    IconButton(onClick = onClick, modifier = modifier.heightIn(min = 48.dp)) {
        Icon(imageVector = icon, contentDescription = contentDescription, tint = tint)
    }
}

/** Chip filter expressive: radius `control`, label tahan panjang EN/ID, target sentuh M3. */
@Composable
fun ExpressiveFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        label = { Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        shape = CircleShape,
        modifier = modifier,
    )
}

/**
 * Bidang teks expressive: well `surfaceContainerLow`, border hairline yang menguat ke
 * aksen saat fokus, radius `control`. Pemanggil tetap mengendalikan ukuran lewat modifier.
 */
@Composable
fun ExpressiveTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    singleLine: Boolean = true,
    isError: Boolean = false,
    supportingText: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = label?.let { { Text(it, maxLines = 1) } },
        placeholder = placeholder?.let { { Text(it, maxLines = 1) } },
        singleLine = singleLine,
        isError = isError,
        supportingText = supportingText?.let { { Text(it) } },
        shape = vaultControlShape(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
            errorBorderColor = MaterialTheme.colorScheme.error,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    )
}

/** Search bar expressive di atas ExpressiveTextField: ikon cari di kiri, tombol hapus saat terisi. */
@Composable
fun ExpressiveSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
) {
    val effectivePlaceholder = placeholder ?: stringResource(R.string.files_search_hint)
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier,
        placeholder = { Text(effectivePlaceholder, maxLines = 1) },
        singleLine = true,
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        Icons.Outlined.Clear,
                        contentDescription = stringResource(R.string.action_clear_search),
                    )
                }
            }
        },
        shape = vaultControlShape(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    )
}

/**
 * Dialog konfirmasi expressive. Judul wajib menyebut objek + kata kerja dari pemanggil
 * (mis. judul purge memuat nama file lewat body) — bukan "Are you sure?" generik.
 */
@Composable
fun ExpressiveConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    cancelLabel: String? = null,
    destructive: Boolean = false,
    bodyContent: (@Composable () -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        shape = vaultSheetShape(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(text = title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(ExpressiveSpacing.sm)) {
                Text(text = body)
                bodyContent?.invoke()
            }
        },
        confirmButton = {
            if (destructive) {
                Button(
                    onClick = onConfirm,
                    shape = vaultControlShape(),
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text(text = confirmLabel, maxLines = 1)
                }
            } else {
                androidx.compose.material3.TextButton(
                    onClick = onConfirm,
                    shape = vaultControlShape(),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(text = confirmLabel, maxLines = 1)
                }
            }
        },
        dismissButton = {
            if (cancelLabel != null) {
                androidx.compose.material3.TextButton(
                    onClick = onDismiss,
                    shape = vaultControlShape(),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(text = cancelLabel, maxLines = 1)
                }
            }
        },
    )
}
