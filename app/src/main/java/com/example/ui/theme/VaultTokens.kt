/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.theme

/**
 * Token presisi Vaultline buat overhaul Precision Utility: skala spacing grid 4dp, radius rapat
 * buat panel utilitas, elevation yang pelit, metrik angka tabular, sama warna semantik gerbang
 * tulis dan chip protokol. Hero media tetap pakai VaultlineExpressiveShapes, file ini khusus
 * vernis utilitas biar Transfers sama Settings nggak bloated kayak bantal.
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
object VaultSpacing {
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
 * Radius presisi permukaan utilitas. Bersarang mengikuti inner ≈ max(0, outer − gap).
 * Pill `999.dp` hanya untuk tab/filter yang memang disengaja, bukan default kartu.
 */
@Immutable
object VaultRadii {
    val xs: Dp = 4.dp
    val sm: Dp = 6.dp
    val md: Dp = 10.dp
    val lg: Dp = 14.dp

    val tag: RoundedCornerShape = RoundedCornerShape(xs)
    val control: RoundedCornerShape = RoundedCornerShape(sm)
    val card: RoundedCornerShape = RoundedCornerShape(md)
    val sheet: RoundedCornerShape = RoundedCornerShape(lg)
}

/** Borders over shadows: kartu harian tanpa elevation, overlay mengambang saja yang boleh tipis. */
@Immutable
object VaultElevation {
    val card: Dp = 0.dp
    val overlay: Dp = 2.dp
}

/** Gaya angka metrik besar dengan tabular numerals (`tnum`) biar digit nggak joget-joget. */
val VaultMetricLarge = TextStyle(
    fontFamily = PlusJakartaSans,
    fontWeight = FontWeight.Bold,
    fontSize = 22.sp,
    lineHeight = 28.sp,
    letterSpacing = (-0.3).sp,
    fontFeatureSettings = "tnum",
)

val VaultMetricMedium = TextStyle(
    fontFamily = PlusJakartaSans,
    fontWeight = FontWeight.SemiBold,
    fontSize = 17.sp,
    lineHeight = 23.sp,
    letterSpacing = (-0.15).sp,
    fontFeatureSettings = "tnum",
)

val VaultMetricSmall = TextStyle(
    fontFamily = PlusJakartaSans,
    fontWeight = FontWeight.SemiBold,
    fontSize = 13.5.sp,
    lineHeight = 19.sp,
    fontFeatureSettings = "tnum",
)

/** Nada chip semantik: teks kontras + isi transparan tenang + border 1.dp sewarna. */
@Immutable
data class VaultChipTone(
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
data class VaultColors(
    val readOnly: VaultChipTone,
    val writeEnabled: VaultChipTone,
    val sourceHttp: VaultChipTone,
    val sourceBt: VaultChipTone,
    val sourceTg: VaultChipTone,
) {
    companion object {
        val light = VaultColors(
            readOnly = VaultChipTone(Color(0xFF33506B), Color(0xFFE8EEF4), Color(0xFF9DB8D2)),
            writeEnabled = VaultChipTone(Color(0xFF8A5300), Color(0xFFFBF0DC), Color(0xFFD18A24)),
            sourceHttp = VaultChipTone(Color(0xFF2356B8), Color(0xFFE3ECFC), Color(0xFFB9CDF2)),
            sourceBt = VaultChipTone(Color(0xFF8A5A12), Color(0xFFF7EBDB), Color(0xFFD9B878)),
            sourceTg = VaultChipTone(Color(0xFF3D4A61), Color(0xFFEAEEF5), Color(0xFFB3BED1)),
        )
        val dark = VaultColors(
            readOnly = VaultChipTone(Color(0xFF9DB8D2), Color(0xFF22303E), Color(0xFF3E5C76)),
            writeEnabled = VaultChipTone(Color(0xFFF2B85E), Color(0xFF3A2E14), Color(0xFF8A5300)),
            sourceHttp = VaultChipTone(Color(0xFF93B4F5), Color(0xFF1F3866), Color(0xFF33507E)),
            sourceBt = VaultChipTone(Color(0xFFE2BA80), Color(0xFF4E3618), Color(0xFF8A6428)),
            sourceTg = VaultChipTone(Color(0xFFB3BED1), Color(0xFF262C36), Color(0xFF4F5D75)),
        )
    }
}

val LocalVaultColors = compositionLocalOf { VaultColors.light }

/**
 * Nada gerbang tulis. Read-only = slate tenang (aman), write-enabled = amber waspada
 * (perubahan bisa terkirim). Komponen bannernya disiapkan di PrecisionComponents, tapi
 * belum dipasang persisten karena core belum mengekspos state gerbang ke UI.
 */
@Composable
fun vaultReadOnlyTone(): VaultChipTone = LocalVaultColors.current.readOnly

@Composable
fun vaultWriteEnabledTone(): VaultChipTone = LocalVaultColors.current.writeEnabled

/** Nada chip protokol Transfers: HTTP biru tenang, BT tanah, TG aksen netral. Selalu + label teks. */
@Composable
fun vaultSourceHttpTone(): VaultChipTone = LocalVaultColors.current.sourceHttp

@Composable
fun vaultSourceBtTone(): VaultChipTone = LocalVaultColors.current.sourceBt

@Composable
fun vaultSourceTgTone(): VaultChipTone = LocalVaultColors.current.sourceTg


/** Kanvas poster placeholder pemutar: selalu gelap apa pun tema, biar sampul kosong tetap kebaca. */
val MediaPosterCanvas = Color(0xFF1F2937)

/** Kanvas kosong viewer PDF: gelap konstan supaya halaman putih terbaca sebagai halaman. */
val PdfViewerCanvas = Color(0xFF14171D)

/** Alias tipografi presisi: metrik tabular + codeMono untuk hash/ID/path/diagnostik. */
@Immutable
object VaultTypography {
    val metricLarge: TextStyle = VaultMetricLarge
    val metricMedium: TextStyle = VaultMetricMedium
    val metricSmall: TextStyle = VaultMetricSmall
    val codeMono: TextStyle = MonoCodeStyle
}

/** Alias nama presisi untuk sistem motion existing (VaultlineMotion di Motion.kt). */
typealias VaultMotion = VaultlineMotion
