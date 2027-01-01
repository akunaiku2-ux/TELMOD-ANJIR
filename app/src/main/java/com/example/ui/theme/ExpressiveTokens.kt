/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.theme

/**
 * Token expressive Vaultline: spacing grid 4dp, radius konsentris besar di luar dan rapat
 * di dalam grup, hierarki lewat tonal container, metrik angka tabular, sama warna semantik
 * gerbang tulis dan chip protokol. Surface utama membaca nilai dari sini, bukan angka liar.
 */

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Skala spacing grid 4.dp. Jarak label↔kontrol < jarak grup < jarak seksi. */
@Immutable
object ExpressiveSpacing {
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 24.dp
    val xxl: Dp = 32.dp
    val gutter: Dp = 16.dp
    val section: Dp = 24.dp
}

/**
 * Radius konsentris expressive. Grup luar besar (24.dp), celah dalam rapat (4.dp),
 * kartu standar 20.dp, kontrol 16.dp, pill penuh untuk chip/badge/kapsul navigasi.
 */
@Immutable
object ExpressiveRadii {
    val xs: Dp = 4.dp
    val sm: Dp = 16.dp
    val md: Dp = 20.dp
    val lg: Dp = 28.dp

    /** Sudut luar grup berkelompok dan celah rapat antaritem di dalamnya. */
    val groupedOuter: Dp = 24.dp
    val groupedInner: Dp = 4.dp
    val heroCard: Dp = 28.dp
    val artwork: Dp = 20.dp

    val tag: RoundedCornerShape = RoundedCornerShape(50)
    val control: RoundedCornerShape = RoundedCornerShape(sm)
    val card: RoundedCornerShape = RoundedCornerShape(md)
    val sheet: RoundedCornerShape = RoundedCornerShape(lg)
    val grouped: RoundedCornerShape = RoundedCornerShape(groupedOuter)
}

/** Gaya angka metrik besar dengan tabular numerals (`tnum`) biar digit nggak joget-joget. */
val ExpressiveMetricMedium = TextStyle(
    fontFamily = PlusJakartaSans,
    fontWeight = FontWeight.SemiBold,
    fontSize = 17.sp,
    lineHeight = 23.sp,
    letterSpacing = (-0.15).sp,
    fontFeatureSettings = "tnum",
)

val ExpressiveMetricSmall = TextStyle(
    fontFamily = PlusJakartaSans,
    fontWeight = FontWeight.SemiBold,
    fontSize = 13.5.sp,
    lineHeight = 19.sp,
    fontFeatureSettings = "tnum",
)

/** Nada chip semantik: teks kontras + isi transparan tenang + border 1.dp sewarna. */
@Immutable
data class ExpressiveChipTone(
    val foreground: Color,
    val container: Color,
    val border: Color,
)

/**
 * Palet semantik Vaultline sebagai CompositionLocal: satu sumber kebenaran untuk nada
 * gerbang tulis dan chip protokol, dipasang oleh VaultlineTheme sesuai mode terang/gelap.
 * Helper `vault*Tone()` di bawah mendelegasikan ke sini agar tidak ada hex ganda.
 */
@Immutable
data class ExpressiveColors(
    val readOnly: ExpressiveChipTone,
    val writeEnabled: ExpressiveChipTone,
    val sourceHttp: ExpressiveChipTone,
    val sourceBt: ExpressiveChipTone,
    val sourceTg: ExpressiveChipTone,
) {
    companion object {
        val light = ExpressiveColors(
            readOnly = ExpressiveChipTone(Color(0xFF33506B), Color(0xFFE8EEF4), Color(0xFF9DB8D2)),
            writeEnabled = ExpressiveChipTone(Color(0xFF8A5300), Color(0xFFFBF0DC), Color(0xFFD18A24)),
            sourceHttp = ExpressiveChipTone(Color(0xFF2356B8), Color(0xFFE3ECFC), Color(0xFFB9CDF2)),
            sourceBt = ExpressiveChipTone(Color(0xFF8A5A12), Color(0xFFF7EBDB), Color(0xFFD9B878)),
            sourceTg = ExpressiveChipTone(Color(0xFF3D4A61), Color(0xFFEAEEF5), Color(0xFFB3BED1)),
        )
        val dark = ExpressiveColors(
            readOnly = ExpressiveChipTone(Color(0xFF9DB8D2), Color(0xFF22303E), Color(0xFF3E5C76)),
            writeEnabled = ExpressiveChipTone(Color(0xFFF2B85E), Color(0xFF3A2E14), Color(0xFF8A5300)),
            sourceHttp = ExpressiveChipTone(Color(0xFF93B4F5), Color(0xFF1F3866), Color(0xFF33507E)),
            sourceBt = ExpressiveChipTone(Color(0xFFE2BA80), Color(0xFF4E3618), Color(0xFF8A6428)),
            sourceTg = ExpressiveChipTone(Color(0xFFB3BED1), Color(0xFF262C36), Color(0xFF4F5D75)),
        )
    }
}

val LocalExpressiveColors = compositionLocalOf { ExpressiveColors.light }

/**
 * Nada gerbang tulis. Read-only = slate tenang (aman), write-enabled = amber waspada
 * (perubahan bisa terkirim). Komponen bannernya disiapkan di ExpressivePanels, tapi
 * belum dipasang persisten karena core belum mengekspos state gerbang ke UI.
 */
@Composable
fun expressiveReadOnlyTone(): ExpressiveChipTone = LocalExpressiveColors.current.readOnly

@Composable
fun expressiveWriteEnabledTone(): ExpressiveChipTone = LocalExpressiveColors.current.writeEnabled

/** Nada chip protokol Transfers: HTTP biru tenang, BT tanah, TG aksen netral. Selalu + label teks. */
@Composable
fun expressiveSourceHttpTone(): ExpressiveChipTone = LocalExpressiveColors.current.sourceHttp

@Composable
fun expressiveSourceBtTone(): ExpressiveChipTone = LocalExpressiveColors.current.sourceBt

@Composable
fun expressiveSourceTgTone(): ExpressiveChipTone = LocalExpressiveColors.current.sourceTg


/** Kanvas poster placeholder pemutar: selalu gelap apa pun tema, biar sampul kosong tetap kebaca. */
val MediaPosterCanvas = Color(0xFF1F2937)

/** Kanvas kosong viewer PDF: gelap konstan supaya halaman putih terbaca sebagai halaman. */
val PdfViewerCanvas = Color(0xFF14171D)
