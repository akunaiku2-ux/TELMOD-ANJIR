/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package com.example.ui.theme

/**
 * Kumpulan tujuh palet aksen matte (Nordic Blue sampai Rose Clay) plus surface netral Light, Dark, dan AMOLED hitam pekat beserta warna semantik kategori file, bersih tanpa efek liquid glass sama sekali.
 */

import androidx.compose.ui.graphics.Color
import vaultline.model.AccentPalette

data class AccentSwatches(
    val lightPrimary: Color,
    val lightOnPrimary: Color,
    val lightPrimaryContainer: Color,
    val lightOnPrimaryContainer: Color,
    val lightSecondary: Color,
    val lightSecondaryContainer: Color,
    val lightOnSecondaryContainer: Color,
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkPrimaryContainer: Color,
    val darkOnPrimaryContainer: Color,
    val darkSecondary: Color,
    val darkSecondaryContainer: Color,
    val darkOnSecondaryContainer: Color,
    val previewSwatch: Color,
)

fun swatchesFor(palette: AccentPalette): AccentSwatches = when (palette) {
    // Nordic Blue: crisp editorial cobalt-slate
    AccentPalette.BLUE -> AccentSwatches(
        lightPrimary = Color(0xFF2356B8),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFE3ECFC),
        lightOnPrimaryContainer = Color(0xFF0E295C),
        lightSecondary = Color(0xFF4F5D75),
        lightSecondaryContainer = Color(0xFFEAEEF5),
        lightOnSecondaryContainer = Color(0xFF1D2636),
        darkPrimary = Color(0xFF93B4F5),
        darkOnPrimary = Color(0xFF0E2A5E),
        darkPrimaryContainer = Color(0xFF1F3866),
        darkOnPrimaryContainer = Color(0xFFDCE7FC),
        darkSecondary = Color(0xFFB3BED1),
        darkSecondaryContainer = Color(0xFF262C36),
        darkOnSecondaryContainer = Color(0xFFDFE5EF),
        previewSwatch = Color(0xFF3A6FE0),
    )
    // Alpine Teal: quiet mineral sage-teal
    AccentPalette.TEAL -> AccentSwatches(
        lightPrimary = Color(0xFF126E68),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFDCF0EE),
        lightOnPrimaryContainer = Color(0xFF063330),
        lightSecondary = Color(0xFF4B6160),
        lightSecondaryContainer = Color(0xFFE6EEED),
        lightOnSecondaryContainer = Color(0xFF182A29),
        darkPrimary = Color(0xFF7BCAC3),
        darkOnPrimary = Color(0xFF083532),
        darkPrimaryContainer = Color(0xFF184240),
        darkOnPrimaryContainer = Color(0xFFD2ECEA),
        darkSecondary = Color(0xFFA9C2C0),
        darkSecondaryContainer = Color(0xFF232E2D),
        darkOnSecondaryContainer = Color(0xFFD8E7E6),
        previewSwatch = Color(0xFF1D8C84),
    )
    // Ink Indigo: refined architectural indigo
    AccentPalette.INDIGO -> AccentSwatches(
        lightPrimary = Color(0xFF3E4A9E),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFE6E8F8),
        lightOnPrimaryContainer = Color(0xFF141B52),
        lightSecondary = Color(0xFF565B75),
        lightSecondaryContainer = Color(0xFFECEEF4),
        lightOnSecondaryContainer = Color(0xFF1E2233),
        darkPrimary = Color(0xFFAAB2EE),
        darkOnPrimary = Color(0xFF1C2560),
        darkPrimaryContainer = Color(0xFF2B325E),
        darkOnPrimaryContainer = Color(0xFFE0E3F8),
        darkSecondary = Color(0xFFBAC0D6),
        darkSecondaryContainer = Color(0xFF272A36),
        darkOnSecondaryContainer = Color(0xFFE1E4EF),
        previewSwatch = Color(0xFF5663C2),
    )
    // Dusk Plum: muted editorial violet
    AccentPalette.VIOLET -> AccentSwatches(
        lightPrimary = Color(0xFF6B4A99),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFEEE8F7),
        lightOnPrimaryContainer = Color(0xFF2B1748),
        lightSecondary = Color(0xFF625A70),
        lightSecondaryContainer = Color(0xFFF0EDF4),
        lightOnSecondaryContainer = Color(0xFF251F2E),
        darkPrimary = Color(0xFFCBB5EA),
        darkOnPrimary = Color(0xFF341E54),
        darkPrimaryContainer = Color(0xFF3E2D58),
        darkOnPrimaryContainer = Color(0xFFEAE2F7),
        darkSecondary = Color(0xFFC7BFD3),
        darkSecondaryContainer = Color(0xFF2C2733),
        darkOnSecondaryContainer = Color(0xFFE6E1ED),
        previewSwatch = Color(0xFF8362B5),
    )
    // Moss Green: calm botanical pine
    AccentPalette.EMERALD -> AccentSwatches(
        lightPrimary = Color(0xFF1D6E48),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFDEF0E6),
        lightOnPrimaryContainer = Color(0xFF0A321F),
        lightSecondary = Color(0xFF4B6155),
        lightSecondaryContainer = Color(0xFFE7EFEA),
        lightOnSecondaryContainer = Color(0xFF192A21),
        darkPrimary = Color(0xFF83CCA6),
        darkOnPrimary = Color(0xFF0A3520),
        darkPrimaryContainer = Color(0xFF1C422F),
        darkOnPrimaryContainer = Color(0xFFD5ECDF),
        darkSecondary = Color(0xFFAEC2B7),
        darkSecondaryContainer = Color(0xFF222D27),
        darkOnSecondaryContainer = Color(0xFFDBE7E0),
        previewSwatch = Color(0xFF2B8A5D),
    )
    // Warm Sand: soft ochre terracotta
    AccentPalette.AMBER -> AccentSwatches(
        lightPrimary = Color(0xFF945D1C),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFF7EBDB),
        lightOnPrimaryContainer = Color(0xFF3B2204),
        lightSecondary = Color(0xFF6A5E4E),
        lightSecondaryContainer = Color(0xFFF2ECE4),
        lightOnSecondaryContainer = Color(0xFF2B241A),
        darkPrimary = Color(0xFFE2BA80),
        darkOnPrimary = Color(0xFF422706),
        darkPrimaryContainer = Color(0xFF4E3618),
        darkOnPrimaryContainer = Color(0xFFF5E6CF),
        darkSecondary = Color(0xFFD0C4B2),
        darkSecondaryContainer = Color(0xFF312A22),
        darkOnSecondaryContainer = Color(0xFFECE3D8),
        previewSwatch = Color(0xFFC48636),
    )
    // Rose Clay: quiet muted clay rose
    AccentPalette.CORAL -> AccentSwatches(
        lightPrimary = Color(0xFFA13B4D),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFF7E4E7),
        lightOnPrimaryContainer = Color(0xFF421019),
        lightSecondary = Color(0xFF6E575B),
        lightSecondaryContainer = Color(0xFFF2EAEB),
        lightOnSecondaryContainer = Color(0xFF2C1E20),
        darkPrimary = Color(0xFFE6A2AE),
        darkOnPrimary = Color(0xFF4A121C),
        darkPrimaryContainer = Color(0xFF52252D),
        darkOnPrimaryContainer = Color(0xFFF5DFE3),
        darkSecondary = Color(0xFFD4BFC2),
        darkSecondaryContainer = Color(0xFF322628),
        darkOnSecondaryContainer = Color(0xFFECE0E2),
        previewSwatch = Color(0xFFC45669),
    )
}

// Pure matte alabaster light surfaces (borderless tonal ladder)
val LightBackground = Color(0xFFF5F6FA)
val LightSurface = Color(0xFFF5F6FA)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFFFFFFF)
val LightSurfaceContainer = Color(0xFFEDF0F5)
val LightSurfaceContainerHigh = Color(0xFFE3E7EE)
val LightSurfaceContainerHighest = Color(0xFFD8DDE6)
val LightOnSurface = Color(0xFF12151A)
val LightOnSurfaceVariant = Color(0xFF5A616E)
val LightOutline = Color(0xFF7F8796)
val LightOutlineVariant = Color(0xFFDCE0E8)
val LightError = Color(0xFFB42318)
val LightErrorContainer = Color(0xFFFEE4E2)
val LightOnErrorContainer = Color(0xFF55160C)

// Calm obsidian-slate dark surfaces (borderless tonal ladder)
val DarkBackground = Color(0xFF0E1015)
val DarkSurface = Color(0xFF0E1015)
val DarkSurfaceContainerLowest = Color(0xFF0A0C10)
val DarkSurfaceContainerLow = Color(0xFF151820)
val DarkSurfaceContainer = Color(0xFF1C202A)
val DarkSurfaceContainerHigh = Color(0xFF242935)
val DarkSurfaceContainerHighest = Color(0xFF2D3342)
val DarkOnSurface = Color(0xFFECEFF4)
val DarkOnSurfaceVariant = Color(0xFF98A0AF)
val DarkOutline = Color(0xFF5D6575)
val DarkOutlineVariant = Color(0xFF252A35)
val DarkError = Color(0xFFF08A81)
val DarkErrorContainer = Color(0xFF4F1D1A)
val DarkOnErrorContainer = Color(0xFFFEE4E2)

// Pure black AMOLED matte surfaces
val AmoledBackground = Color(0xFF000000)
val AmoledSurface = Color(0xFF000000)
val AmoledSurfaceContainerLowest = Color(0xFF000000)
val AmoledSurfaceContainerLow = Color(0xFF0D0F13)
val AmoledSurfaceContainer = Color(0xFF15181F)
val AmoledSurfaceContainerHigh = Color(0xFF1E222B)
val AmoledSurfaceContainerHighest = Color(0xFF272C37)
val AmoledOutlineVariant = Color(0xFF1F232C)

// Restrained semantic status & subtle category accents
val StatusOkColor = Color(0xFF1F9D68)
val StatusWarnColor = Color(0xFFD18A24)
val StatusFailColor = Color(0xFFD14B44)
// High-contrast foreground text/icon variants (WCAG AA >= 5.5:1 on tinted & surface backgrounds)
val StatusOkLightText = Color(0xFF0E6B46)
val StatusWarnLightText = Color(0xFF8A5300)
val StatusFailLightText = Color(0xFFA62922)
val StatusOkDarkText = Color(0xFF5AD49F)
val StatusWarnDarkText = Color(0xFFF2B85E)
val StatusFailDarkText = Color(0xFFF58B84)
val CategoryVideoColor = Color(0xFF4A7FE6)
val CategoryAudioColor = Color(0xFF239B68)
val CategoryImageColor = Color(0xFF886BC0)
val CategoryDocColor = Color(0xFFD18A24)
val CategoryArchiveColor = Color(0xFFC25D7E)

