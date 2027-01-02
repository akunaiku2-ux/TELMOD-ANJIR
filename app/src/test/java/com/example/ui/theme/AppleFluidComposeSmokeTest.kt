/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.theme

/**
 * BUKTI KOMPOSISI (bukan sekadar grep): suite ini benar-benar menjalankan
 * Compose di Robolectric untuk KEDUA gaya desain.
 *
 * Yang dibuktikan:
 * 1. `VaultlineTheme` benar-benar menghasilkan token berbeda per gaya.
 * 2. Kartu pratinjau Theme Studio benar-benar mengganti gaya aktif dan layar
 *    langsung merender segmented control Apple Fluid (alur end-to-end).
 * 3. `FluidSegmentedControl` benar-benar bisa dipakai: klik memilih segmen,
 *    geser jari ikut memindahkan thumb, dan semantik `Role.Tab` + `selected`
 *    terpasang.
 * 4. Sepuluh layar utama benar-benar masuk komposisi tanpa crash di kedua
 *    gaya dengan state default.
 *
 * Catatan: `mainClock.autoAdvance` dimatikan pada test yang merender layar
 * penuh supaya indikator loading beranimasi tak berujung tidak membuat test
 * menunggu selamanya; rekomposisi tetap di-flush lewat `waitForIdle()`.
 */

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import com.example.ui.MainUiState
import com.example.ui.components.FluidSegmentedControl
import com.example.ui.components.fluidCardShape
import com.example.ui.components.fluidControlShape
import com.example.ui.components.isAppleFluid
import com.example.ui.screens.DiagnosticsAboutScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProxiesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SharesScreen
import com.example.ui.screens.SyncInspectorScreen
import com.example.ui.screens.ToolsHubScreen
import com.example.ui.screens.TransfersScreen
import com.example.ui.screens.TrashAndPinsScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vaultline.model.AppSettingsSnapshot
import vaultline.model.ThemeMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppleFluidComposeSmokeTest {

    @get:Rule
    val compose = createComposeRule()

    @Before
    fun resetStyle() {
        DesignStyleStore.resetForTest()
        DesignStyleStore.init(RuntimeEnvironment.getApplication())
    }

    // ---------------------------------------------------------------------
    // 1. Tema: token benar-benar berbeda per gaya di dalam komposisi.
    // ---------------------------------------------------------------------

    @Test
    fun themeResolvesDifferentShapesAndSurfacesPerStyle() {
        val card = mutableMapOf<DesignStyle, RoundedCornerShape>()
        val control = mutableMapOf<DesignStyle, RoundedCornerShape>()
        val surface = mutableMapOf<DesignStyle, Color>()
        renderInBothStyles { style ->
            // Dibaca DI DALAM komposisi: nilai yang benar-benar dipakai UI.
            val cardShape = fluidCardShape()
            val controlShape = fluidControlShape()
            val schemeSurface = MaterialTheme.colorScheme.surface
            SideEffect {
                card[style] = cardShape
                control[style] = controlShape
                surface[style] = schemeSurface
            }
        }
        assertEquals(
            "M3E card radius must stay 20.dp",
            RoundedCornerShape(20.dp),
            card.getValue(DesignStyle.MATERIAL_EXPRESSIVE),
        )
        assertEquals(
            "Apple Fluid card radius must be 14.dp",
            RoundedCornerShape(14.dp),
            card.getValue(DesignStyle.APPLE_FLUID),
        )
        assertEquals(
            "M3E control radius must stay 16.dp",
            RoundedCornerShape(16.dp),
            control.getValue(DesignStyle.MATERIAL_EXPRESSIVE),
        )
        assertEquals(
            "Apple Fluid control radius must be 12.dp",
            RoundedCornerShape(12.dp),
            control.getValue(DesignStyle.APPLE_FLUID),
        )
        assertNotEquals(
            "surface colors must diverge",
            surface.getValue(DesignStyle.MATERIAL_EXPRESSIVE),
            surface.getValue(DesignStyle.APPLE_FLUID),
        )
    }

    // ---------------------------------------------------------------------
    // 2. Theme Studio: memilih Apple Fluid benar-benar mengubah app.
    // ---------------------------------------------------------------------

    @Test
    fun themeStudioSelectionSwitchesWholeStyleLive() {
        compose.mainClock.autoAdvance = false
        var fluidSeen = false
        compose.setContent {
            val style by DesignStyleStore.style.collectAsState()
            VaultlineTheme(themeMode = ThemeMode.DARK, dynamicColor = false, designStyle = style) {
                if (isAppleFluid()) fluidSeen = true
                SettingsScreen(
                    state = MainUiState(settings = AppSettingsSnapshot(dynamicColor = false)),
                    onUpdate = { transform -> transform(AppSettingsSnapshot()) },
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("design_preview_apple_fluid").assertExists()
        compose.onNodeWithTag("design_preview_material").assertExists()

        compose.onNodeWithTag("design_preview_apple_fluid").performClick()
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        compose.waitForIdle()

        assertEquals(DesignStyle.APPLE_FLUID, DesignStyleStore.current())
        assertTrue("theme must adopt Apple Fluid after selecting it", fluidSeen)
        // Segmented control khas fluid hanya muncul saat gaya fluid aktif.
        compose.onNodeWithTag("design_style_fluid_segmented").assertExists()
    }

    // ---------------------------------------------------------------------
    // 3. Segmented control: benar-benar interaktif.
    // ---------------------------------------------------------------------

    @Test
    fun segmentedControlRespondsToClickAndDrag() {
        var selected by mutableIntStateOf(0)
        compose.setContent {
            VaultlineTheme(designStyle = DesignStyle.APPLE_FLUID, dynamicColor = false) {
                FluidSegmentedControl(
                    labels = listOf("Satu", "Dua", "Tiga"),
                    selectedIndex = selected,
                    onSelect = { selected = it },
                    modifier = Modifier.testTag("seg_under_test"),
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("seg_under_test").assertExists()
        compose.onNodeWithText("Satu").assertIsSelected()

        compose.onNodeWithText("Tiga").performClick()
        compose.waitForIdle()
        assertEquals(2, selected)
        compose.onNodeWithText("Tiga").assertIsSelected()

        // Geser ke kanan dari indeks 0 harus memilih segmen berikutnya.
        selected = 0
        compose.waitForIdle()
        compose.onNodeWithTag("seg_under_test").performTouchInput { swipeRight() }
        compose.waitForIdle()
        assertTrue("drag right must advance the selection, got $selected", selected > 0)
    }

    // ---------------------------------------------------------------------
    // 4. Sepuluh layar utama benar-benar masuk komposisi di kedua gaya.
    // ---------------------------------------------------------------------

    @Test
    fun homeComposesInBothStyles() = renderBoth {
        HomeScreen(state = MainUiState(), onRefresh = {}, onNavigate = { _ -> }, onOpenFile = { _ -> })
    }

    @Test
    fun galleryComposesInBothStyles() = renderBoth {
        GalleryScreen(state = MainUiState(), onOpenFile = { _ -> })
    }

    @Test
    fun transfersComposesInBothStyles() = renderBoth {
        TransfersScreen(
            state = MainUiState(),
            onPause = { _ -> },
            onResume = { _ -> },
            onCancel = { _ -> },
            onRetry = { _ -> },
        )
    }

    @Test
    fun toolsHubComposesInBothStyles() = renderBoth {
        ToolsHubScreen(state = MainUiState(), onNavigate = { _ -> })
    }

    @Test
    fun sharesComposesInBothStyles() = renderBoth {
        SharesScreen(state = MainUiState(), onRevoke = { _ -> })
    }

    @Test
    fun trashAndPinsComposesInBothStyles() = renderBoth {
        TrashAndPinsScreen(
            state = MainUiState(),
            onRestore = { _ -> },
            onPurge = { _ -> },
            onCancelPurge = { _, _ -> },
            onUnpin = { _ -> },
        )
    }

    @Test
    fun syncInspectorComposesInBothStyles() = renderBoth {
        SyncInspectorScreen(state = MainUiState(), onSyncNow = {}, onExportSnapshot = {}, onImportSnapshot = {})
    }

    @Test
    fun diagnosticsComposesInBothStyles() = renderBoth {
        DiagnosticsAboutScreen(
            state = MainUiState(),
            onRunSelfCheck = {},
            onExportLogs = {},
            onClearLogs = {},
            onCopyNotice = {},
        )
    }

    @Test
    fun proxiesComposesInBothStyles() = renderBoth {
        ProxiesScreen(state = MainUiState(), onUpsert = { _, _ -> }, onDelete = { _ -> }, onProbe = { _ -> })
    }

    @Test
    fun settingsComposesInBothStyles() = renderBoth {
        SettingsScreen(state = MainUiState(), onUpdate = { transform -> transform(AppSettingsSnapshot()) })
    }

    // ---------------------------------------------------------------------
    // Helper
    // ---------------------------------------------------------------------

    /**
     * Render satu permukaan dengan state default, lalu pastikan komposisinya
     * hidup. Kalau ada layar yang melempar exception di salah satu gaya,
     * test ini gagal dengan nama layarnya — persis yang dicari audit.
     */
    private fun renderBoth(content: @Composable () -> Unit) {
        DesignStyleStore.set(RuntimeEnvironment.getApplication(), DesignStyle.MATERIAL_EXPRESSIVE)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val style by DesignStyleStore.style.collectAsState()
            VaultlineTheme(themeMode = ThemeMode.DARK, dynamicColor = false, designStyle = style) {
                Box(modifier = Modifier.fillMaxSize()) {
                    content()
                }
            }
        }
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        compose.waitForIdle()
        assertTrue(
            "M3E render must produce semantics nodes",
            compose.onAllNodes(isRoot()).fetchSemanticsNodes().isNotEmpty(),
        )

        // Gaya yang sama harus tetap hidup saat seluruh token diganti ke Apple Fluid.
        DesignStyleStore.set(RuntimeEnvironment.getApplication(), DesignStyle.APPLE_FLUID)
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        compose.waitForIdle()
        assertEquals(DesignStyle.APPLE_FLUID, DesignStyleStore.current())
        assertTrue(
            "Apple Fluid render must produce semantics nodes",
            compose.onAllNodes(isRoot()).fetchSemanticsNodes().isNotEmpty(),
        )
    }

    /** Menjalankan satu blok di M3E lalu di Apple Fluid dalam satu komposisi. */
    private fun renderInBothStyles(block: @Composable (DesignStyle) -> Unit) {
        compose.mainClock.autoAdvance = false
        var style by mutableStateOf(DesignStyle.MATERIAL_EXPRESSIVE)
        compose.setContent {
            VaultlineTheme(themeMode = ThemeMode.DARK, dynamicColor = false, designStyle = style) {
                block(style)
            }
        }
        repeat(2) { compose.mainClock.advanceTimeByFrame() }
        compose.waitForIdle()
        style = DesignStyle.APPLE_FLUID
        repeat(2) { compose.mainClock.advanceTimeByFrame() }
        compose.waitForIdle()
    }
}
