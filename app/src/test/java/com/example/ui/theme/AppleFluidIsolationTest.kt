/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.theme

/**
 * Bukti isolasi ganda: MATERIAL_EXPRESSIVE tidak berubah setitik pun,
 * APPLE_FLUID memenuhi token klasik + kontras, dan tidak ada Liquid Glass
 * (blur/refraction) menyusup ke kode fluid. Scan sumber memakai working
 * directory modul app saat Gradle test berjalan.
 */

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import vaultline.model.AppSettingsSnapshot

class AppleFluidIsolationTest {

    @Test
    fun materialExpressiveTokensUnaltered() {
        assertEquals(24.dp, ExpressiveRadii.groupedOuter)
        assertEquals(4.dp, ExpressiveRadii.groupedInner)
        assertEquals(20.dp, ExpressiveRadii.md)
        assertEquals(28.dp, ExpressiveRadii.lg)
        assertEquals(RoundedCornerShape(50), ExpressiveRadii.tag)
        assertEquals(24.dp, VaultlineExpressiveShapes.segmentedOuter)
        assertEquals(4.dp, VaultlineExpressiveShapes.segmentedInner)
        assertEquals(16.dp, VaultlineExpressiveShapes.connectedInner)
        assertEquals(28.dp, VaultlineExpressiveShapes.cardHero)
        assertTrue(ExpressiveMetricMedium.fontFeatureSettings.orEmpty().contains("tnum"))
    }

    @Test
    fun designStyleDefaultsToMaterialExpressive() {
        assertEquals(DesignStyle.MATERIAL_EXPRESSIVE, parseDesignStyle(null))
        assertEquals(DesignStyle.MATERIAL_EXPRESSIVE, parseDesignStyle(""))
        assertEquals(DesignStyle.MATERIAL_EXPRESSIVE, parseDesignStyle("apapun"))
        assertEquals(DesignStyle.APPLE_FLUID, parseDesignStyle("APPLE_FLUID"))
        assertEquals(DesignStyle.MATERIAL_EXPRESSIVE, DesignStyleStore.current())
        // Default core tetap read-only + chat locked (tidak disentuh fitur ini).
        assertTrue(AppSettingsSnapshot().readOnlyMode)
        assertTrue(AppSettingsSnapshot().chatWriteLocked)
    }

    @Test
    fun appleFluidClassicTokensAreLocked() {
        val light = AppleFluidColors.light
        assertEquals(Color(0xFFF2F2F7), light.canvas)
        assertEquals(Color(0xFFFFFFFF), light.groupedCard)
        assertEquals(Color(0xFFE5E5EA), light.secondaryWell)
        assertEquals(Color(0xFFC8C8CC), light.hairline)
        assertEquals(0.5.dp, light.hairlineWidth)

        val dark = AppleFluidColors.dark
        assertEquals(Color(0xFF0A0A0C), dark.canvas)
        assertEquals(Color(0xFF1C1C1E), dark.groupedCard)
        assertEquals(Color(0xFF2C2C2E), dark.secondaryWell)
        assertEquals(Color(0xFF38383A), dark.hairline)
        assertEquals(0.5.dp, dark.hairlineWidth)

        val amoled = AppleFluidColors.amoled
        assertEquals(Color(0xFF000000), amoled.canvas)
        assertEquals(Color(0xFF121214), amoled.groupedCard)
        assertEquals(Color(0xFF2C2C32), amoled.hairline)
        assertEquals(1.dp, amoled.hairlineWidth)

        assertEquals(14.dp, AppleFluidRadii.groupOuter)
        assertEquals(0.dp, AppleFluidRadii.rowGap)
        assertEquals(12.dp, AppleFluidRadii.control)
    }

    @Test
    fun appleFluidContrastAtLeast45ForPrimaryText() {
        listOf(AppleFluidColors.light, AppleFluidColors.dark, AppleFluidColors.amoled).forEach { c ->
            assertTrue(
                "onCanvas vs canvas ${contrastRatio(c.onCanvas, c.canvas)}",
                contrastRatio(c.onCanvas, c.canvas) >= 4.5,
            )
            assertTrue(
                "onCanvas vs groupedCard ${contrastRatio(c.onCanvas, c.groupedCard)}",
                contrastRatio(c.onCanvas, c.groupedCard) >= 4.5,
            )
        }
        // High contrast menebalkan hairline, tidak mengubah warna teks utama.
        val boosted = AppleFluidColors.light.highContrastBoost()
        assertEquals(1.dp, boosted.hairlineWidth)
        assertTrue(contrastRatio(boosted.onCanvas, boosted.canvas) >= 4.5)
    }

    @Test
    fun appleFluidOpticalTypographyTracking() {
        assertEquals((-0.02).em, AppleFluidTypography.displayLarge.letterSpacing)
        assertEquals((-0.015).em, AppleFluidTypography.headlineLarge.letterSpacing)
        assertEquals((-0.005).em, AppleFluidTypography.titleMedium.letterSpacing)
        assertEquals(0.01.em, AppleFluidTypography.labelSmall.letterSpacing)
        // Display leading rapat (~1.14x), body lega (~1.47x).
        val display = AppleFluidTypography.displayLarge
        val body = AppleFluidTypography.bodyLarge
        assertTrue(display.lineHeight.value / display.fontSize.value < 1.2f)
        assertTrue(body.lineHeight.value / body.fontSize.value > 1.4f)
        // Semua slot numerik membawa tnum.
        listOf(
            AppleFluidTypography.displayLarge,
            AppleFluidTypography.bodyLarge,
            AppleFluidTypography.labelSmall,
        ).forEach { style ->
            assertTrue(style.fontFeatureSettings.orEmpty().contains("tnum"))
        }
    }

    @Test
    fun noLiquidGlassAnywhereInFluidSources() {
        val roots = listOf(
            File("src/main/java/com/example/ui/motion"),
            File("src/main/java/com/example/ui/theme"),
            File("src/main/java/com/example/ui/components"),
        ).filter { it.exists() }
        assertTrue("fluid source dirs must exist: $roots", roots.isNotEmpty())
        val banned = listOf(
            "rendereffect" to "RenderEffect backdrop blur",
            "haze" to "Haze glass library",
            "blur(" to "Modifier.blur glass chain",
            "liquidglass" to "liquid glass",
            "liquid_glass" to "liquid glass",
            "chromatic" to "chromatic refraction",
            "backdropfilter" to "backdrop-filter blur",
            "createblur" to "blur RenderEffect",
        )
        val violations = mutableListOf<String>()
        roots.forEach { root ->
            root.walkTopDown()
                .filter { it.isFile && (it.name.contains("Fluid") || it.name.contains("AppleFluid")) }
                .forEach { file ->
                    val text = file.readText().lowercase()
                    banned.forEach { (needle, label) ->
                        if (text.contains(needle)) violations += "${file.path}: $label ($needle)"
                    }
                }
        }
        assertTrue("liquid-glass violations: $violations", violations.isEmpty())
    }

    @Test
    fun fluidChromeVariantsExistAndAreGated() {
        // Regresi screenshot v1.0.24: dock/mini-player/katalog harus punya
        // varian fluid nyata yang digerbang isAppleFluid(), bukan sekadar
        // recolor theme di atas komponen M3E.
        val components = File("src/main/java/com/example/ui/components/Components.kt").readText()
        assertTrue(components.contains("fun <T> FluidDockedBottomNavBar"))
        assertTrue(components.contains("if (isAppleFluid())"))
        val home = File("src/main/java/com/example/ui/screens/HomeScreen.kt").readText()
        assertTrue(home.contains("FluidInsetHairline(leadingInset = 32.dp)"))
        assertTrue(home.contains("RoundedCornerShape(14.dp)"))
        val mini = File("src/main/java/com/example/music/MusicPlayerSheet.kt").readText()
        assertTrue(mini.contains("miniFluidColors.groupedCard"))
        assertTrue(mini.contains("RoundedCornerShape(12.dp)"))
    }

    @Test
    fun materialPreviewPillKeepsOriginalTwoPartLabel() {
        val settings = File(
            "src/main/java/com/example/ui/screens/CleanerSettingsDiagnosticsScreens.kt",
        ).readText()
        assertTrue(settings.contains("R.string.theme_summary_label"))
        assertTrue(settings.contains("R.string.theme_summary_design_label"))
    }

    @Test
    fun themeStudioStringKeysExistInBothLocales() {
        val keys = listOf(
            "settings_design_style",
            "settings_design_material_expressive",
            "settings_design_apple_fluid",
            "settings_design_style_desc",
            "theme_summary_design_label",
        )
        val en = File("src/main/res/values/strings.xml").readText()
        val id = File("src/main/res/values-in/strings.xml").readText()
        keys.forEach { key ->
            assertTrue("EN missing $key", en.contains("name=\"$key\""))
            assertTrue("ID missing $key", id.contains("name=\"$key\""))
        }
    }
}
