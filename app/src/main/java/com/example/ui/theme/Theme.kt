/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package com.example.ui.theme

/**
 * Ngerakit MaterialTheme M3 Expressive milik Vaultline dari kombinasi ThemeMode (Light/Dark/AMOLED/System), AccentPalette, ColorStyle, plus dynamic color Android 12+ dengan tangga surface tonal lengkap (Lowest sampai Highest) biar bebas border 1dp.
 */

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import vaultline.model.AccentPalette
import vaultline.model.ColorStyle
import vaultline.model.SelfCheckStatus
import vaultline.model.ThemeMode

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
    val segmentedOuter = 22.dp
    val segmentedInner = 6.dp
    val connectedOuter = 24.dp
    val connectedInner = 6.dp
    val cardHero = 28.dp
    val cardStandard = 22.dp
    val sheetTop = 28.dp
    val dialog = 28.dp
    val pill = 999.dp
}

private val VaultlineShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Soft organic 8-lobe emblem shape inspired by Material 3 Expressive rounded polygons. */
class SoftEmblemShape(
    private val lobes: Int = 8,
    private val amplitude: Float = 0.065f,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseRadius = min(cx, cy) * (1f - amplitude)
        val steps = 96
        for (i in 0..steps) {
            val theta = (i.toDouble() / steps.toDouble()) * 2.0 * PI
            val r = baseRadius * (1.0 + amplitude * cos(lobes * theta))
            val x = cx + (r * cos(theta)).toFloat()
            val y = cy + (r * sin(theta)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

val VaultlineEmblemShape: Shape = SoftEmblemShape(lobes = 8, amplitude = 0.06f)
val VaultlineSquircleShape: Shape = RoundedCornerShape(percent = 32)

private fun buildLightScheme(palette: AccentPalette, style: ColorStyle): ColorScheme {
    val s = swatchesFor(palette)
    val bgTint = when (style) {
        ColorStyle.TONAL_SPOT -> LightBackground
        ColorStyle.VIBRANT -> lerp(LightBackground, s.lightPrimaryContainer, 0.22f)
        ColorStyle.EXPRESSIVE -> lerp(LightBackground, s.lightPrimaryContainer, 0.36f)
    }
    val containerTint = when (style) {
        ColorStyle.TONAL_SPOT -> LightSurfaceContainer
        ColorStyle.VIBRANT -> lerp(LightSurfaceContainer, s.lightPrimaryContainer, 0.28f)
        ColorStyle.EXPRESSIVE -> lerp(LightSurfaceContainer, s.lightPrimaryContainer, 0.42f)
    }
    val cardTint = when (style) {
        ColorStyle.TONAL_SPOT -> LightSurfaceContainerLow
        ColorStyle.VIBRANT -> lerp(LightSurfaceContainerLow, s.lightPrimaryContainer, 0.06f)
        ColorStyle.EXPRESSIVE -> lerp(LightSurfaceContainerLow, s.lightPrimaryContainer, 0.14f)
    }
    val highTint = lerp(LightSurfaceContainerHigh, s.lightPrimaryContainer, if (style == ColorStyle.TONAL_SPOT) 0f else 0.22f)
    val highestTint = lerp(LightSurfaceContainerHighest, s.lightPrimaryContainer, if (style == ColorStyle.TONAL_SPOT) 0f else 0.24f)
    return lightColorScheme(
        primary = s.lightPrimary,
        onPrimary = s.lightOnPrimary,
        primaryContainer = s.lightPrimaryContainer,
        onPrimaryContainer = s.lightOnPrimaryContainer,
        secondary = s.lightSecondary,
        onSecondary = Color.White,
        secondaryContainer = s.lightSecondaryContainer,
        onSecondaryContainer = s.lightOnSecondaryContainer,
        tertiary = s.previewSwatch,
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
    val bg = if (amoled) {
        AmoledBackground
    } else when (style) {
        ColorStyle.TONAL_SPOT -> DarkBackground
        ColorStyle.VIBRANT -> lerp(DarkBackground, s.darkPrimaryContainer, 0.08f)
        ColorStyle.EXPRESSIVE -> lerp(DarkBackground, s.darkPrimaryContainer, 0.14f)
    }
    val lowest = if (amoled) AmoledSurfaceContainerLowest else DarkSurfaceContainerLowest
    val surfaceLow = if (amoled) {
        AmoledSurfaceContainerLow
    } else when (style) {
        ColorStyle.TONAL_SPOT -> DarkSurfaceContainerLow
        ColorStyle.VIBRANT -> lerp(DarkSurfaceContainerLow, s.darkPrimaryContainer, 0.07f)
        ColorStyle.EXPRESSIVE -> lerp(DarkSurfaceContainerLow, s.darkPrimaryContainer, 0.13f)
    }
    val surface = if (amoled) {
        AmoledSurfaceContainer
    } else when (style) {
        ColorStyle.TONAL_SPOT -> DarkSurfaceContainer
        ColorStyle.VIBRANT -> lerp(DarkSurfaceContainer, s.darkPrimaryContainer, 0.10f)
        ColorStyle.EXPRESSIVE -> lerp(DarkSurfaceContainer, s.darkPrimaryContainer, 0.16f)
    }
    val surfaceHigh = if (amoled) {
        AmoledSurfaceContainerHigh
    } else when (style) {
        ColorStyle.TONAL_SPOT -> DarkSurfaceContainerHigh
        ColorStyle.VIBRANT -> lerp(DarkSurfaceContainerHigh, s.darkPrimaryContainer, 0.12f)
        ColorStyle.EXPRESSIVE -> lerp(DarkSurfaceContainerHigh, s.darkPrimaryContainer, 0.19f)
    }
    val surfaceHighest = if (amoled) {
        AmoledSurfaceContainerHighest
    } else when (style) {
        ColorStyle.TONAL_SPOT -> DarkSurfaceContainerHighest
        ColorStyle.VIBRANT -> lerp(DarkSurfaceContainerHighest, s.darkPrimaryContainer, 0.14f)
        ColorStyle.EXPRESSIVE -> lerp(DarkSurfaceContainerHighest, s.darkPrimaryContainer, 0.22f)
    }
    return darkColorScheme(
        primary = s.darkPrimary,
        onPrimary = s.darkOnPrimary,
        primaryContainer = s.darkPrimaryContainer,
        onPrimaryContainer = s.darkOnPrimaryContainer,
        secondary = s.darkSecondary,
        onSecondary = s.darkOnPrimary,
        secondaryContainer = s.darkSecondaryContainer,
        onSecondaryContainer = s.darkOnSecondaryContainer,
        tertiary = s.previewSwatch,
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
    dynamicColor: Boolean = false,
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
    CompositionLocalProvider(
        LocalIsAmoled provides isAmoled,
        LocalIsDarkTheme provides useDark,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = VaultlineTypography,
            shapes = VaultlineShapes,
            content = content,
        )
    }
}

