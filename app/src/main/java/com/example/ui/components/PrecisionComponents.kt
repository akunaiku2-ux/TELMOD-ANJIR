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
import androidx.compose.foundation.clickable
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
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.StatusOkLightText
import com.example.ui.theme.StatusOkDarkText
import com.example.ui.theme.StatusWarnDarkText
import com.example.ui.theme.StatusWarnLightText
import com.example.ui.theme.StatusFailDarkText
import com.example.ui.theme.StatusFailLightText
import com.example.ui.theme.StatusFailColor
import com.example.ui.theme.StatusOkColor
import com.example.ui.theme.StatusWarnColor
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
 * Sparkline kecepatan ringan idiom BoltTorrent: batang vertikal yang digambar di draw
 * phase, dinormalisasi ke sampel maksimum. Batang terakhir memakai warna penuh sebagai
 * penanda "sekarang"; sisanya alpha penuh juga — refleksi referensi gelap & terang.
 * Keadaan kosong (kurang dari 2 sampel) digambar baseline hairline yang jujur.
 */
@Composable
fun VaultSpeedSparkline(
    samples: List<Long>,
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.colorScheme.primary,
) {
    Canvas(modifier = modifier.fillMaxWidth().height(36.dp)) {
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
        val corner = 2.dp.toPx()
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

/** Header seksi presisi: judul + hitungan `tnum` opsional + aksi trailing opsional. */
@Composable
fun VaultSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    countText: String? = null,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VaultSpacing.sm),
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
enum class VaultBadgeTone { NEUTRAL, OK, WARN, FAIL, INFO }

/** Badge status berbingkai 1.dp isi muted; makna selalu dari teks, bukan warna saja. */
@Composable
fun VaultStatusBadge(
    text: String,
    modifier: Modifier = Modifier,
    toneKind: VaultBadgeTone = VaultBadgeTone.NEUTRAL,
) {
    val (foreground, container, border) = when (toneKind) {
        VaultBadgeTone.NEUTRAL -> Triple(
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.surfaceContainer,
            MaterialTheme.colorScheme.outlineVariant,
        )
        VaultBadgeTone.OK -> Triple(
            StatusOkLightText,
            StatusOkColor.copy(alpha = 0.12f),
            StatusOkColor.copy(alpha = 0.45f),
        )
        VaultBadgeTone.WARN -> Triple(
            StatusWarnLightText,
            StatusWarnColor.copy(alpha = 0.12f),
            StatusWarnColor.copy(alpha = 0.45f),
        )
        VaultBadgeTone.FAIL -> Triple(
            StatusFailLightText,
            StatusFailColor.copy(alpha = 0.12f),
            StatusFailColor.copy(alpha = 0.45f),
        )
        VaultBadgeTone.INFO -> Triple(
            MaterialTheme.colorScheme.onPrimaryContainer,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
        )
    }
    Surface(
        modifier = modifier,
        shape = VaultRadii.tag,
        color = container,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, border),
    ) {
        Text(
            text = text,
            style = MonoNumericStyle,
            color = foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = VaultSpacing.sm - 2.dp, vertical = VaultSpacing.xs - 2.dp),
        )
    }
}

/**
 * Baris daftar generik: slot ikon depan, judul, subjudul/metadata, slot kanan.
 * Kontrak modifier sekali di root; klik opsional dengan target minimal 48.dp.
 */
@Composable
fun VaultListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .heightIn(min = 48.dp)
            .padding(horizontal = VaultSpacing.lg, vertical = VaultSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VaultSpacing.md),
    ) {
        leading?.invoke()
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke()
    }
}

/** Tombol utama presisi: radius `control`, target ≥48.dp, loading tanpa lompatan layout. */
@Composable
fun VaultPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled && !loading,
        shape = VaultRadii.control,
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = LocalContentColor.current,
                strokeWidth = 2.dp,
            )
            Box(modifier = Modifier.size(VaultSpacing.sm))
        }
        Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Tombol sekunder tonal untuk aksi pendukung yang tetap menonjol fisiknya. */
@Composable
fun VaultSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled && !loading,
        shape = VaultRadii.control,
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = LocalContentColor.current,
                strokeWidth = 2.dp,
            )
            Box(modifier = Modifier.size(VaultSpacing.sm))
        }
        Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Tombol ghost teks untuk aksi tenang (batal, tautan aksi internal). */
@Composable
fun VaultGhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    androidx.compose.material3.TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        shape = VaultRadii.control,
    ) {
        Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Tombol destruktif: merah lembut dari token error, bukan merah neon. */
@Composable
fun VaultDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        shape = VaultRadii.control,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
        ),
    ) {
        Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** IconButton presisi: contentDescription wajib (non-null) agar tak pernah bisu di TalkBack. */
@Composable
fun VaultIconButton(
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

/** Chip filter presisi: radius `control`, label tahan panjang EN/ID, target sentuh M3. */
@Composable
fun VaultFilterChip(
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
        shape = VaultRadii.control,
        modifier = modifier,
    )
}

/**
 * Bidang teks presisi: well `surfaceContainerLow`, border hairline yang menguat ke
 * aksen saat fokus, radius `control`. Pemanggil tetap mengendalikan ukuran lewat modifier.
 */
@Composable
fun VaultTextField(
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
        shape = VaultRadii.control,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            errorBorderColor = MaterialTheme.colorScheme.error,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    )
}

/** Search bar presisi di atas VaultTextField: ikon cari di kiri, tombol hapus saat terisi. */
@Composable
fun VaultSearchBar(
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
        shape = VaultRadii.control,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    )
}

/**
 * Dialog konfirmasi presisi. Judul wajib menyebut objek + kata kerja dari pemanggil
 * (mis. judul purge memuat nama file lewat body) — bukan "Are you sure?" generik.
 */
@Composable
fun VaultConfirmDialog(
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
        shape = VaultRadii.sheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(text = title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(VaultSpacing.sm)) {
                Text(text = body)
                bodyContent?.invoke()
            }
        },
        confirmButton = {
            if (destructive) {
                Button(
                    onClick = onConfirm,
                    shape = VaultRadii.control,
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
                    shape = VaultRadii.control,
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
                    shape = VaultRadii.control,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(text = cancelLabel, maxLines = 1)
                }
            }
        },
    )
}
