/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example

/**
 * Bukti terprogram overhaul Material 3 Expressive: dynamic color hidup secara
 * default, skala radius konsentris terkunci (grup luar 24, celah dalam 4,
 * kartu 20, kontrol 16, sheet/hero 28), outlineVariant tetap terbaca di
 * permukaan tetangga, dan gaya metrik wajib membawa `tnum`.
 */

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.ExpressiveMetricMedium
import com.example.ui.theme.ExpressiveMetricSmall
import com.example.ui.theme.ExpressiveRadii
import com.example.ui.theme.VaultlineExpressiveShapes
import com.example.ui.theme.AmoledBackground
import com.example.ui.theme.AmoledOutlineVariant
import com.example.ui.theme.AmoledSurfaceContainer
import com.example.ui.theme.AmoledSurfaceContainerHigh
import com.example.ui.theme.AmoledSurfaceContainerHighest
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

class ExpressiveThemeDefaultsTest {

    @Test
    fun dynamicColorDefaultsOnInPersistedSettings() {
        assertTrue(AppSettingsSnapshot().dynamicColor)
    }

    @Test
    fun readOnlyModeDefaultsLockedInPersistedSettings() {
        // Stage 1 S1-R09: instalasi baru mulai dari DriveWriteGate terkunci,
        // dan ChatWriteGate juga terkunci secara independen.
        assertTrue(AppSettingsSnapshot().readOnlyMode)
        assertTrue(AppSettingsSnapshot().chatWriteLocked)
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
    fun outlineVariantsStayVisibleOnAdjacentSurfaces() {
        // outlineVariant jarang tampil sebagai garis lagi, tetapi tetap menjadi
        // warna pemisah halus untuk field dan divider; kontras terhadap
        // kontainer tetangga wajib tetap terbaca (>= 1.6:1) di semua mode.
        assertTrue(contrast(LightOutlineVariant, LightSurfaceContainerLow) >= 1.6)
        assertTrue(contrast(LightOutlineVariant, LightSurfaceContainer) >= 1.6)
        assertTrue(contrast(DarkOutlineVariant, DarkSurfaceContainerLow) >= 1.6)
        assertTrue(contrast(DarkOutlineVariant, DarkSurfaceContainer) >= 1.6)
        assertTrue(contrast(AmoledOutlineVariant, AmoledSurfaceContainerLow) >= 1.6)
        assertTrue(contrast(AmoledOutlineVariant, AmoledSurfaceContainer) >= 1.6)
    }

    @Test
    fun amoledTonalLadderStepsClearlyAbovePureBlack() {
        val bg = luminance(AmoledBackground)
        val low = luminance(AmoledSurfaceContainerLow)
        val base = luminance(AmoledSurfaceContainer)
        val high = luminance(AmoledSurfaceContainerHigh)
        val highest = luminance(AmoledSurfaceContainerHighest)
        assertTrue(low > bg)
        assertTrue(base > low)
        assertTrue(high > base)
        assertTrue(highest > high)
    }

    @Test
    fun expressiveRadiiScaleIsLocked() {
        assertEquals(4.dp, ExpressiveRadii.xs)
        assertEquals(16.dp, ExpressiveRadii.sm)
        assertEquals(20.dp, ExpressiveRadii.md)
        assertEquals(28.dp, ExpressiveRadii.lg)
        assertEquals(24.dp, ExpressiveRadii.groupedOuter)
        assertEquals(4.dp, ExpressiveRadii.groupedInner)
        assertEquals(RoundedCornerShape(50), ExpressiveRadii.tag)
        assertEquals(RoundedCornerShape(16.dp), ExpressiveRadii.control)
        assertEquals(RoundedCornerShape(20.dp), ExpressiveRadii.card)
        assertEquals(RoundedCornerShape(28.dp), ExpressiveRadii.sheet)
    }

    @Test
    fun concentricRadiiKeepOuterGreaterThanInner() {
        assertEquals(24.dp, VaultlineExpressiveShapes.segmentedOuter)
        assertEquals(4.dp, VaultlineExpressiveShapes.segmentedInner)
        assertEquals(28.dp, VaultlineExpressiveShapes.cardHero)
        assertEquals(20.dp, VaultlineExpressiveShapes.cardStandard)
        assertEquals(28.dp, VaultlineExpressiveShapes.sheetTop)
        assertEquals(28.dp, VaultlineExpressiveShapes.dialog)
        assertTrue(VaultlineExpressiveShapes.segmentedOuter > VaultlineExpressiveShapes.segmentedInner)
        assertTrue(VaultlineExpressiveShapes.connectedOuter > VaultlineExpressiveShapes.connectedInner)
    }

    @Test
    fun metricStylesCarryTabularNumerals() {
        assertTrue(ExpressiveMetricMedium.fontFeatureSettings.orEmpty().contains("tnum"))
        assertTrue(ExpressiveMetricSmall.fontFeatureSettings.orEmpty().contains("tnum"))
        assertTrue(MonoNumericStyle.fontFeatureSettings.orEmpty().contains("tnum"))
        assertTrue(MonoCodeStyle.fontFeatureSettings.orEmpty().contains("tnum"))
    }
}
