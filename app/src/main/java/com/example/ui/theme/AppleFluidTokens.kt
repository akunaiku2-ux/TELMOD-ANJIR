/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.theme

/**
 * Token permukaan & tipografi Classic Apple Fluid: kanvas alabaster tenang,
 * kartu putih solid, hairline inset 0.5.dp, TANPA blur backdrop sama sekali —
 * ini satin matte klasik, bukan kaca cair itu. Semua token hidup di sini dan
 * hanya dipasang oleh VaultlineTheme saat DesignStyle.APPLE_FLUID aktif.
 */

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.math.pow

/** Palet permukaan klasik per mode. Accent TIDAK ada di sini — accent tetap dari seed user/dynamic. */
@Immutable
data class AppleFluidColors(
    val canvas: Color,
    val groupedCard: Color,
    val secondaryWell: Color,
    val inputWell: Color,
    val hairline: Color,
    val hairlineWidth: Dp,
    val onCanvas: Color,
    val secondaryLabel: Color,
) {
    companion object {
        val light = AppleFluidColors(
            canvas = Color(0xFFF2F2F7),
            groupedCard = Color(0xFFFFFFFF),
            secondaryWell = Color(0xFFE5E5EA),
            inputWell = Color(0xFFE5E5EA),
            hairline = Color(0xFFC8C8CC),
            hairlineWidth = 0.5.dp,
            onCanvas = Color(0xFF000000),
            secondaryLabel = Color(0xFF3C3C43).copy(alpha = 0.60f),
        )

        val dark = AppleFluidColors(
            canvas = Color(0xFF0A0A0C),
            groupedCard = Color(0xFF1C1C1E),
            secondaryWell = Color(0xFF2C2C2E),
            inputWell = Color(0xFF2C2C2E),
            hairline = Color(0xFF38383A),
            hairlineWidth = 0.5.dp,
            onCanvas = Color(0xFFFFFFFF),
            secondaryLabel = Color(0xFFEBEBF5).copy(alpha = 0.60f),
        )

        val amoled = AppleFluidColors(
            canvas = Color(0xFF000000),
            groupedCard = Color(0xFF121214),
            secondaryWell = Color(0xFF1D1D20),
            inputWell = Color(0xFF1D1D20),
            hairline = Color(0xFF2C2C32),
            // AMOLED: border wajib lebih kelihatan biar kartu nggak hilang di hitam pekat.
            hairlineWidth = 1.dp,
            onCanvas = Color(0xFFFFFFFF),
            secondaryLabel = Color(0xFFEBEBF5).copy(alpha = 0.60f),
        )

        fun forMode(isDark: Boolean, isAmoled: Boolean, highContrast: Boolean = false): AppleFluidColors {
            val base = when {
                isAmoled -> amoled
                isDark -> dark
                else -> light
            }
            return if (highContrast) base.highContrastBoost() else base
        }
    }

    /** High-contrast: hairline ditebalkan ke 1.dp dan digelapkan/diterangkan seperlunya. */
    fun highContrastBoost(): AppleFluidColors = copy(
        hairlineWidth = 1.dp,
        hairline = if (canvas.red > 0.5f) Color(0xFF8E8E93) else Color(0xFF48484A),
    )
}

val LocalAppleFluidColors = compositionLocalOf { AppleFluidColors.light }

/** Radius klasik: grup luar 14.dp, baris dalam 0.dp gap, kontrol 12.dp, sheet 20.dp. */
@Immutable
object AppleFluidRadii {
    val groupOuter: Dp = 14.dp
    val rowGap: Dp = 0.dp
    val card: Dp = 14.dp
    val control: Dp = 12.dp
    val sheet: Dp = 20.dp
    val groupInner: Dp = 0.dp
    val grouped: RoundedCornerShape = RoundedCornerShape(groupOuter)
    val controlShape: RoundedCornerShape = RoundedCornerShape(control)
    val sheetShape: RoundedCornerShape = RoundedCornerShape(sheet)
}

/** Shapes jembatan M3 untuk APPLE_FLUID saja. MATERIAL_EXPRESSIVE tidak pernah membaca ini. */
val VaultlineFluidShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

/**
 * Terapkan permukaan klasik ke scheme dasar (seed palette/dynamic tetap
 * menggerakkan primary/secondary/error). Warna permukaan diganti total ke
 * kanvas/kartu/well klasik supaya inset-grouped rows terbaca di semua mode.
 */
fun appleFluidColorScheme(base: ColorScheme, colors: AppleFluidColors): ColorScheme = base.copy(
    background = colors.canvas,
    onBackground = colors.onCanvas,
    surface = colors.canvas,
    onSurface = colors.onCanvas,
    surfaceVariant = colors.secondaryWell,
    onSurfaceVariant = colors.secondaryLabel,
    surfaceContainerLowest = colors.groupedCard,
    surfaceContainerLow = colors.groupedCard,
    surfaceContainer = colors.groupedCard,
    surfaceContainerHigh = colors.secondaryWell,
    surfaceContainerHighest = colors.secondaryWell,
    outline = colors.hairline,
    outlineVariant = colors.hairline,
)

/**
 * Tipografi optik Apple Fluid di atas font Vaultline existing (Plus Jakarta
 * Sans + JetBrains Mono). Nol font SF, nol download font — tracking negatif
 * makin rapat di ukuran besar, leading lega di body, tnum wajib di angka.
 */
val AppleFluidTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 39.sp,
        letterSpacing = (-0.02).em,
        fontFeatureSettings = "tnum",
    ),
    displayMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.02).em,
        fontFeatureSettings = "tnum",
    ),
    displaySmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.015).em,
        fontFeatureSettings = "tnum",
    ),
    headlineLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.015).em,
        fontFeatureSettings = "tnum",
    ),
    headlineMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.015).em,
        fontFeatureSettings = "tnum",
    ),
    headlineSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.01).em,
        fontFeatureSettings = "tnum",
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.015).em,
        fontFeatureSettings = "tnum",
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.005).em,
        fontFeatureSettings = "tnum",
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = (-0.005).em,
        fontFeatureSettings = "tnum",
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 17.sp,
        lineHeight = 25.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.005.em,
        fontFeatureSettings = "tnum",
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.01.em,
        fontFeatureSettings = "tnum",
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.01.em,
        fontFeatureSettings = "tnum",
    ),
)

/** Rasio kontras WCAG untuk validasi token (dipakai test & audit). */
fun contrastRatio(foreground: Color, background: Color): Double {
    fun luminance(c: Color): Double {
        fun linearize(v: Float): Double =
            if (v <= 0.03928f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        return 0.2126 * linearize(c.red) + 0.7152 * linearize(c.green) + 0.0722 * linearize(c.blue)
    }
    val a = luminance(foreground)
    val b = luminance(background)
    return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
}
