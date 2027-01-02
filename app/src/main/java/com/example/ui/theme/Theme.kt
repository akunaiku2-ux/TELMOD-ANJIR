/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.theme

/**
 * Ngerakit MaterialTheme M3 Expressive Vaultline dari ThemeMode, 12 AccentPalette (termasuk tint kanvas Senja Tropis), 3 ColorStyle yang jelas beda nuansanya, plus dynamic color Android 12+.
 */

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import vaultline.model.AccentPalette
import vaultline.model.ColorStyle
import vaultline.model.SelfCheckStatus
import vaultline.model.ThemeMode

/**
 * Sinyal high-contrast teks Android (`high_text_contrast_enabled`). Dibaca
 * toleran: error apa pun → false, permukaan klasik tetap aman tanpa boost.
 */
@Composable
private fun rememberFluidHighContrast(context: android.content.Context): Boolean =
    androidx.compose.runtime.remember {
        runCatching {
            android.provider.Settings.Secure.getInt(
                context.contentResolver,
                "high_text_contrast_enabled", // Settings.Secure.HIGH_TEXT_CONTRAST_ENABLED (hidden API)
                0,
            ) == 1
        }.getOrDefault(false)
    }

val LocalIsAmoled = compositionLocalOf { false }
val LocalIsDarkTheme = compositionLocalOf { true }

@Composable
fun statusOkForeground(): Color = if (LocalIsDarkTheme.current) StatusOkDarkText else StatusOkLightText

@Composable
fun statusWarnForeground(): Color = if (LocalIsDarkTheme.current) StatusWarnDarkText else StatusWarnLightText

@Composable
fun statusFailForeground(): Color = if (LocalIsDarkTheme.current) StatusFailDarkText else StatusFailLightText

@Composable
fun statusForeground(status: SelfCheckStatus): Color = when (status) {
    SelfCheckStatus.OK -> statusOkForeground()
    SelfCheckStatus.WARN -> statusWarnForeground()
    SelfCheckStatus.FAIL -> statusFailForeground()
}

@Composable
fun statusForegroundFor(base: Color): Color = when (base) {
    StatusOkColor -> statusOkForeground()
    StatusWarnColor -> statusWarnForeground()
    StatusFailColor -> statusFailForeground()
    else -> base
}

object VaultlineExpressiveShapes {
    // Skala konsentris expressive: luar grup besar, celah dalam rapat, hero dan sheet lega.
    val segmentedOuter = 24.dp
    val segmentedInner = 4.dp
    val connectedOuter = 28.dp
    val connectedInner = 16.dp
    val cardHero = 28.dp
    val cardStandard = 20.dp
    val sheetTop = 28.dp
    val dialog = 28.dp
}

private val VaultlineShapes = Shapes(
    // Jembatan MaterialTheme.shapes ke skala konsentris expressive agar komponen M3
    // bawaan berbagi lidah desain yang sama dengan komponen Vaultline.
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private fun buildLightScheme(palette: AccentPalette, style: ColorStyle): ColorScheme {
    val s = swatchesFor(palette)
    val baseBg = s.lightCanvasTint ?: LightBackground
    val bgTint = when (style) {
        ColorStyle.TONAL_SPOT -> baseBg
        ColorStyle.VIBRANT -> lerp(baseBg, s.lightPrimaryContainer, 0.30f)
        ColorStyle.EXPRESSIVE -> lerp(lerp(baseBg, s.lightPrimaryContainer, 0.38f), s.lightSecondaryContainer, 0.24f)
    }
    val containerTint = when (style) {
        ColorStyle.TONAL_SPOT -> lerp(LightSurfaceContainer, s.lightPrimaryContainer, if (s.lightCanvasTint != null) 0.14f else 0.04f)
        ColorStyle.VIBRANT -> lerp(LightSurfaceContainer, s.lightPrimaryContainer, 0.38f)
        ColorStyle.EXPRESSIVE -> lerp(LightSurfaceContainer, s.lightSecondaryContainer, 0.45f)
    }
    val cardTint = when (style) {
        ColorStyle.TONAL_SPOT -> LightSurfaceContainerLow
        ColorStyle.VIBRANT -> lerp(LightSurfaceContainerLow, s.lightPrimaryContainer, 0.10f)
        ColorStyle.EXPRESSIVE -> lerp(LightSurfaceContainerLow, s.lightPrimaryContainer, 0.18f)
    }
    val highTint = when (style) {
        ColorStyle.TONAL_SPOT -> lerp(LightSurfaceContainerHigh, s.lightPrimaryContainer, if (s.lightCanvasTint != null) 0.16f else 0.03f)
        ColorStyle.VIBRANT -> lerp(LightSurfaceContainerHigh, s.lightPrimaryContainer, 0.34f)
        ColorStyle.EXPRESSIVE -> lerp(LightSurfaceContainerHigh, s.lightSecondaryContainer, 0.42f)
    }
    val highestTint = when (style) {
        ColorStyle.TONAL_SPOT -> LightSurfaceContainerHighest
        ColorStyle.VIBRANT -> lerp(LightSurfaceContainerHighest, s.lightPrimaryContainer, 0.38f)
        ColorStyle.EXPRESSIVE -> lerp(LightSurfaceContainerHighest, s.lightSecondaryContainer, 0.48f)
    }
    val primaryContainer = when (style) {
        ColorStyle.TONAL_SPOT -> s.lightPrimaryContainer
        ColorStyle.VIBRANT -> lerp(s.lightPrimaryContainer, s.previewSwatch, 0.14f)
        ColorStyle.EXPRESSIVE -> lerp(s.lightPrimaryContainer, s.lightSecondaryContainer, 0.26f)
    }
    return lightColorScheme(
        primary = s.lightPrimary,
        onPrimary = s.lightOnPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = s.lightOnPrimaryContainer,
        secondary = s.lightSecondary,
        onSecondary = Color.White,
        secondaryContainer = s.lightSecondaryContainer,
        onSecondaryContainer = s.lightOnSecondaryContainer,
        tertiary = s.lightTertiary,
        onTertiary = Color.White,
        tertiaryContainer = s.lightSecondaryContainer,
        onTertiaryContainer = s.lightOnSecondaryContainer,
        background = bgTint,
        onBackground = LightOnSurface,
        surface = bgTint,
        onSurface = LightOnSurface,
        surfaceVariant = containerTint,
        onSurfaceVariant = LightOnSurfaceVariant,
        surfaceContainerLowest = LightSurfaceContainerLowest,
        surfaceContainerLow = cardTint,
        surfaceContainer = containerTint,
        surfaceContainerHigh = highTint,
        surfaceContainerHighest = highestTint,
        outline = LightOutline,
        outlineVariant = LightOutlineVariant,
        error = LightError,
        errorContainer = LightErrorContainer,
        onErrorContainer = LightOnErrorContainer,
    )
}

private fun buildDarkScheme(palette: AccentPalette, style: ColorStyle, amoled: Boolean): ColorScheme {
    val s = swatchesFor(palette)
    val baseBg = s.darkCanvasTint ?: DarkBackground
    val bg = if (amoled) {
        AmoledBackground
    } else when (style) {
        ColorStyle.TONAL_SPOT -> baseBg
        ColorStyle.VIBRANT -> lerp(baseBg, s.darkPrimaryContainer, 0.18f)
        ColorStyle.EXPRESSIVE -> lerp(lerp(baseBg, s.darkPrimaryContainer, 0.22f), s.darkSecondaryContainer, 0.16f)
    }
    val lowest = if (amoled) AmoledSurfaceContainerLowest else lerp(DarkSurfaceContainerLowest, baseBg, 0.4f)
    val surfaceLow = if (amoled) {
        if (s.darkCanvasTint != null && style != ColorStyle.TONAL_SPOT) lerp(AmoledSurfaceContainerLow, s.darkPrimaryContainer, 0.08f)
        else AmoledSurfaceContainerLow
    } else when (style) {
        ColorStyle.TONAL_SPOT -> lerp(DarkSurfaceContainerLow, baseBg, if (s.darkCanvasTint != null) 0.45f else 0f)
        ColorStyle.VIBRANT -> lerp(DarkSurfaceContainerLow, s.darkPrimaryContainer, 0.18f)
        ColorStyle.EXPRESSIVE -> lerp(DarkSurfaceContainerLow, s.darkSecondaryContainer, 0.24f)
    }
    val surface = if (amoled) {
        if (s.darkCanvasTint != null && style != ColorStyle.TONAL_SPOT) lerp(AmoledSurfaceContainer, s.darkPrimaryContainer, 0.10f)
        else AmoledSurfaceContainer
    } else when (style) {
        ColorStyle.TONAL_SPOT -> lerp(DarkSurfaceContainer, baseBg, if (s.darkCanvasTint != null) 0.42f else 0f)
        ColorStyle.VIBRANT -> lerp(DarkSurfaceContainer, s.darkPrimaryContainer, 0.22f)
        ColorStyle.EXPRESSIVE -> lerp(DarkSurfaceContainer, s.darkSecondaryContainer, 0.28f)
    }
    val surfaceHigh = if (amoled) {
        if (s.darkCanvasTint != null && style != ColorStyle.TONAL_SPOT) lerp(AmoledSurfaceContainerHigh, s.darkPrimaryContainer, 0.12f)
        else AmoledSurfaceContainerHigh
    } else when (style) {
        ColorStyle.TONAL_SPOT -> lerp(DarkSurfaceContainerHigh, baseBg, if (s.darkCanvasTint != null) 0.35f else 0f)
        ColorStyle.VIBRANT -> lerp(DarkSurfaceContainerHigh, s.darkPrimaryContainer, 0.26f)
        ColorStyle.EXPRESSIVE -> lerp(DarkSurfaceContainerHigh, s.darkSecondaryContainer, 0.34f)
    }
    val surfaceHighest = if (amoled) {
        AmoledSurfaceContainerHighest
    } else when (style) {
        ColorStyle.TONAL_SPOT -> DarkSurfaceContainerHighest
        ColorStyle.VIBRANT -> lerp(DarkSurfaceContainerHighest, s.darkPrimaryContainer, 0.28f)
        ColorStyle.EXPRESSIVE -> lerp(DarkSurfaceContainerHighest, s.darkSecondaryContainer, 0.38f)
    }
    val primaryContainer = when (style) {
        ColorStyle.TONAL_SPOT -> s.darkPrimaryContainer
        ColorStyle.VIBRANT -> lerp(s.darkPrimaryContainer, s.previewSwatch, 0.18f)
        ColorStyle.EXPRESSIVE -> lerp(s.darkPrimaryContainer, s.darkSecondaryContainer, 0.32f)
    }
    return darkColorScheme(
        primary = s.darkPrimary,
        onPrimary = s.darkOnPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = s.darkOnPrimaryContainer,
        secondary = s.darkSecondary,
        onSecondary = s.darkOnPrimary,
        secondaryContainer = s.darkSecondaryContainer,
        onSecondaryContainer = s.darkOnSecondaryContainer,
        tertiary = s.darkTertiary,
        onTertiary = s.darkOnPrimary,
        tertiaryContainer = s.darkSecondaryContainer,
        onTertiaryContainer = s.darkOnSecondaryContainer,
        background = bg,
        onBackground = DarkOnSurface,
        surface = if (amoled) AmoledSurface else bg,
        onSurface = DarkOnSurface,
        surfaceVariant = surface,
        onSurfaceVariant = DarkOnSurfaceVariant,
        surfaceContainerLowest = lowest,
        surfaceContainerLow = surfaceLow,
        surfaceContainer = surface,
        surfaceContainerHigh = surfaceHigh,
        surfaceContainerHighest = surfaceHighest,
        outline = DarkOutline,
        outlineVariant = if (amoled) AmoledOutlineVariant else DarkOutlineVariant,
        error = DarkError,
        errorContainer = DarkErrorContainer,
        onErrorContainer = DarkOnErrorContainer,
    )
}

@Composable
fun VaultlineTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentPalette: AccentPalette = AccentPalette.BLUE,
    colorStyle: ColorStyle = ColorStyle.TONAL_SPOT,
    dynamicColor: Boolean = true,
    designStyle: DesignStyle = DesignStyle.MATERIAL_EXPRESSIVE,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val useDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val isAmoled = themeMode == ThemeMode.AMOLED
    val scheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val base = if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (isAmoled) {
                base.copy(
                    background = AmoledBackground,
                    surface = AmoledSurface,
                    surfaceContainerLowest = AmoledSurfaceContainerLowest,
                    surfaceContainerLow = AmoledSurfaceContainerLow,
                    surfaceContainer = AmoledSurfaceContainer,
                    surfaceContainerHigh = AmoledSurfaceContainerHigh,
                    surfaceContainerHighest = AmoledSurfaceContainerHighest,
                    outlineVariant = AmoledOutlineVariant,
                )
            } else {
                base
            }
        }
        useDark -> buildDarkScheme(accentPalette, colorStyle, isAmoled)
        else -> buildLightScheme(accentPalette, colorStyle)
    }
    val isFluid = designStyle == DesignStyle.APPLE_FLUID
    // Dibaca tanpa syarat (remember stabil) agar toggle gaya tidak mismatch slot.
    val fluidHighContrast = rememberFluidHighContrast(context)
    // APPLE_FLUID: permukaan klasik + tipografi optik + shapes klasik di atas
    // scheme dasar yang SAMA (palette/dynamic user tetap jadi seed accent).
    // MATERIAL_EXPRESSIVE: jalur lama persis, nol pixel berubah.
    val fluidColors = if (isFluid) {
        AppleFluidColors.forMode(isDark = useDark, isAmoled = isAmoled, highContrast = fluidHighContrast)
    } else {
        null
    }
    CompositionLocalProvider(
        LocalIsAmoled provides isAmoled,
        LocalIsDarkTheme provides useDark,
        LocalDesignStyle provides designStyle,
        LocalAppleFluidColors provides (fluidColors ?: AppleFluidColors.light),
        LocalExpressiveColors provides if (useDark) ExpressiveColors.dark else ExpressiveColors.light,
    ) {
        if (isFluid) {
            MaterialExpressiveTheme(
                colorScheme = appleFluidColorScheme(scheme, fluidColors ?: AppleFluidColors.light),
                typography = AppleFluidTypography,
                shapes = VaultlineFluidShapes,
                motionScheme = MotionScheme.standard(),
                content = content,
            )
        } else {
            MaterialExpressiveTheme(
                colorScheme = scheme,
                typography = VaultlineTypography,
                shapes = VaultlineShapes,
                motionScheme = MotionScheme.expressive(),
                content = content,
            )
        }
    }
}

