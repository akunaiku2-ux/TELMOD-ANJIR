/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.components

/**
 * Fondasi expressive yang dipakai ulang lintas layar: segmented distribution bar buat
 * breakdown data, hero card angka display ala Tomato, grouped list konsentris buat
 * baris pengaturan dan kategori, live speed chart buat Transfers, sama A-Z rail
 * buat daftar panjang yang diurutkan alfabet. Semua ditulis ulang orisinal di sini.
 */

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ExpressiveRadii
import com.example.ui.theme.AppleFluidRadii
import com.example.ui.theme.MonoNumericStyle

/**
 * Segmented distribution bar tebal membulat untuk data proporsional.
 * Mengikuti bahasa visual bar distribusi Tomato: track tonal, segmen kapsul
 * dengan celah kecil, nilai nol dibuang pelan-pelan tanpa mengubah total.
 */
@Composable
fun ExpressiveSegmentedBar(
    segments: List<StorageSegment>,
    trackColor: Color,
    modifier: Modifier = Modifier,
) {
    CategoryBreakdownBar(
        segments = segments,
        trackColor = trackColor,
        modifier = modifier,
    )
}

/**
 * Kartu hero angka display besar: nilai `tnum` ala Tomato di atas tonal
 * container, label kecil di bawahnya, sublabel opsional sebagai konteks.
 * Pemanggil tetap mengendalikan ukuran lewat modifier.
 */
@Composable
fun ExpressiveHeroCard(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    sublabel: String? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = if (isAppleFluid()) AppleFluidRadii.grouped else androidx.compose.foundation.shape.RoundedCornerShape(ExpressiveRadii.heroCard),
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (sublabel != null) {
                Text(
                    text = sublabel,
                    style = MonoNumericStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Daftar berkelompok konsentris: item-itemnya dipisahkan celah rapat
 * `groupedInner` di dalam satu rumah `groupedOuter`. Pasangan wajibnya
 * adalah [ExpressiveGroupedItem] dengan shape dari [expressiveGroupShape].
 */
@Composable
fun ExpressiveGroupedList(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier,
        // APPLE_FLUID: baris butt-jointed tanpa celah (pemisah = hairline),
        // M3E: celah rapat 4.dp persis seperti sebelumnya.
        verticalArrangement = Arrangement.spacedBy(
            if (isAppleFluid()) AppleFluidRadii.groupInner else ExpressiveRadii.groupedInner,
        ),
        content = content,
    )
}

/** Satu item di dalam [ExpressiveGroupedList], dengan suduk luar yang konsisten. */
@Composable
fun ExpressiveGroupedItem(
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

/**
 * Chart kecepatan live untuk Transfers: delegasi ke bar kapsul draw-phase
 * [ExpressiveSpeedBars] supaya tidak ada recomposition per tick sampel.
 */
@Composable
fun ExpressiveLiveSpeedChart(
    samples: List<Long>,
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.colorScheme.primary,
) {
    ExpressiveSpeedBars(
        samples = samples,
        modifier = modifier,
        lineColor = lineColor,
    )
}

/**
 * Rel A–Z untuk daftar panjang yang diurutkan alfabet (inspirasi Smart
 * Library Rhythm, ditulis ulang). Pemanggil memasok huruf yang benar-benar
 * ada di data dan menangani scroll ke item pertamanya.
 */
@Composable
fun ExpressiveAZRail(
    letters: List<String>,
    selectedLetter: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .heightIn(max = 460.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        letters.forEach { letter ->
            val selected = letter == selectedLetter
            Box(
                modifier = Modifier
                    .size(width = 36.dp, height = 32.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primaryContainer
                        else Color.Transparent,
                    )
                    .clickable { onSelect(letter) }
                    .semantics { contentDescription = letter },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = letter,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                )
            }
        }
    }
}
