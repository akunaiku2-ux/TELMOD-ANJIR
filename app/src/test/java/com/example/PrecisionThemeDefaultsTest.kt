/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example

/**
 * Bukti terprogram misi audit ganda: dynamic color mati secara default (jalur sistem
 * hanya opt-in eksplisit pengguna), skala radius presisi terkunci 4/6/10/14, tidak ada
 * radius expressive yang melebihi 14.dp, dan gaya metrik wajib membawa `tnum`.
 */

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.VaultMetricMedium
import com.example.ui.theme.VaultMetricSmall
import com.example.ui.theme.VaultRadii
import com.example.ui.theme.VaultlineExpressiveShapes
import com.example.ui.theme.AmoledOutlineVariant
import com.example.ui.theme.AmoledSurfaceContainer
import com.example.ui.theme.AmoledSurfaceContainerLow
import com.example.ui.theme.DarkOutlineVariant
import com.example.ui.theme.DarkSurfaceContainer
import com.example.ui.theme.DarkSurfaceContainerLow
import com.example.ui.theme.LightOutlineVariant
import com.example.ui.theme.LightSurfaceContainer
import com.example.ui.theme.LightSurfaceContainerLow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow
import vaultline.model.AppSettingsSnapshot

class PrecisionThemeDefaultsTest {

    @Test
    fun dynamicColorDefaultsOffInPersistedSettings() {
        assertFalse(AppSettingsSnapshot().dynamicColor)
    }

    @Test
    fun readOnlyModeDefaultsOffInPersistedSettings() {
        assertFalse(AppSettingsSnapshot().readOnlyMode)
    }

    private fun luminance(c: androidx.compose.ui.graphics.Color): Double {
        fun f(v: Float): Double =
            if (v <= 0.03928f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        return 0.2126 * f(c.red) + 0.7152 * f(c.green) + 0.0722 * f(c.blue)
    }

    private fun contrast(a: androidx.compose.ui.graphics.Color, b: androidx.compose.ui.graphics.Color): Double {
        val la = luminance(a); val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    @Test
    fun hairlineBordersStayVisibleOnAdjacentSurfaces() {
        // Border 1.dp hanya berarti bila terlihat terhadap permukaan tetangga:
        // outlineVariant tiap mode wajib kontras >= 1.6:1 terhadap kontainer utama.
        assertTrue(contrast(LightOutlineVariant, LightSurfaceContainerLow) >= 1.6)
        assertTrue(contrast(LightOutlineVariant, LightSurfaceContainer) >= 1.6)
        assertTrue(contrast(DarkOutlineVariant, DarkSurfaceContainerLow) >= 1.6)
        assertTrue(contrast(DarkOutlineVariant, DarkSurfaceContainer) >= 1.6)
        assertTrue(contrast(AmoledOutlineVariant, AmoledSurfaceContainerLow) >= 1.6)
        assertTrue(contrast(AmoledOutlineVariant, AmoledSurfaceContainer) >= 1.6)
    }

    @Test
    fun precisionRadiiScaleIsLocked() {
        assertEquals(4.dp, VaultRadii.xs)
        assertEquals(6.dp, VaultRadii.sm)
        assertEquals(10.dp, VaultRadii.md)
        assertEquals(14.dp, VaultRadii.lg)
        assertEquals(RoundedCornerShape(4.dp), VaultRadii.tag)
        assertEquals(RoundedCornerShape(6.dp), VaultRadii.control)
        assertEquals(RoundedCornerShape(10.dp), VaultRadii.card)
        assertEquals(RoundedCornerShape(14.dp), VaultRadii.sheet)
    }

    @Test
    fun expressiveRadiiNeverExceedPrecisionMax() {
        val all = listOf(
            VaultlineExpressiveShapes.segmentedOuter,
            VaultlineExpressiveShapes.segmentedInner,
            VaultlineExpressiveShapes.connectedOuter,
            VaultlineExpressiveShapes.connectedInner,
            VaultlineExpressiveShapes.cardHero,
            VaultlineExpressiveShapes.cardStandard,
            VaultlineExpressiveShapes.sheetTop,
            VaultlineExpressiveShapes.dialog,
        )
        assertTrue(all.all { it <= 14.dp })
        assertEquals(14.dp, VaultlineExpressiveShapes.cardHero)
        assertEquals(14.dp, VaultlineExpressiveShapes.dialog)
        assertEquals(14.dp, VaultlineExpressiveShapes.sheetTop)
        assertEquals(10.dp, VaultlineExpressiveShapes.cardStandard)
    }

    @Test
    fun metricStylesCarryTabularNumerals() {
        assertTrue(VaultMetricMedium.fontFeatureSettings.orEmpty().contains("tnum"))
        assertTrue(VaultMetricSmall.fontFeatureSettings.orEmpty().contains("tnum"))
        assertTrue(MonoNumericStyle.fontFeatureSettings.orEmpty().contains("tnum"))
        assertTrue(MonoCodeStyle.fontFeatureSettings.orEmpty().contains("tnum"))
    }
}
