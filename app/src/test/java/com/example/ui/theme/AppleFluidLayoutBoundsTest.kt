/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.theme

/**
 * BUKTI BATAS TATA LETAK NYATA (bukan grep, bukan klaim visual).
 *
 * Screenshot 19.10: tab `Alat` di gaya Apple Fluid jadi layar gelap polos
 * dengan bilah 5-tab melayang di tengah, menenggelamkan semua konten. Akar
 * masalah: `FluidDockedBottomNavBar` memakai `heightIn(min = 60.dp)` sementara
 * anaknya `fillMaxHeight()`. Slot `bottomBar` Scaffold diukur dengan constraint
 * longgar (maxHeight = tinggi penuh), jadi dock memanjang memenuhi layar dan
 * ikon-ikon terpusat vertikal.
 *
 * Suite ini benar-benar mengukur bounds node di Robolectric untuk:
 * 1. dock flush di bawah, TIDAK pernah terpusat vertikal;
 * 2. dock kompak (tinggi terbatas) dengan dan tanpa mini-player;
 * 3. konten utama terlihat dan menempati mayoritas viewport;
 * 4. kelima tab akar punya dock yang sama rapi di kedua gaya.
 *
 * Cara tahu: *verified via tests/CI* untuk semua angka di file ini.
 *
 * Catatan harness: `createComposeRule` hanya mengizinkan SATU `setContent`
 * per test, jadi shell dipasang sekali dan variasi tab/gaya/mini-player
 * digerakkan lewat state (pola yang sama dengan
 * `AppleFluidComposeSmokeTest`).
 */

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.example.ui.AppDestination
import com.example.ui.components.DockedBottomNavBar
import com.example.ui.components.DockedNavItem
import com.example.ui.components.VaultIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vaultline.model.ThemeMode
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppleFluidLayoutBoundsTest {

    @get:Rule
    val compose = createComposeRule()

    private val tabs = listOf(
        AppDestination.HOME,
        AppDestination.CHAT,
        AppDestination.FILES,
        AppDestination.MUSIC,
        AppDestination.TOOLS,
    )

    private fun navItems(): List<DockedNavItem<AppDestination>> = tabs.map { dest ->
        DockedNavItem(
            route = dest,
            label = dest.name,
            icon = VaultIcons.Home,
            selectedIcon = VaultIcons.HomeActive,
            testTag = "nav_${dest.name.lowercase()}",
        )
    }

    /** State shell yang bisa diganti antar-assert tanpa setContent ulang. */
    private class ShellState(
        initialSelected: AppDestination = AppDestination.HOME,
        initialWithMiniPlayer: Boolean = false,
    ) {
        var selected by mutableStateOf(initialSelected)
        var withMiniPlayer by mutableStateOf(initialWithMiniPlayer)
        var label by mutableStateOf("tab")
    }

    @Before
    fun resetStyle() {
        DesignStyleStore.resetForTest()
        DesignStyleStore.init(RuntimeEnvironment.getApplication())
    }

    private fun setStyle(style: DesignStyle) {
        DesignStyleStore.set(RuntimeEnvironment.getApplication(), style)
    }

    /**
     * Pasang shell SATU KALI (meniru chrome asli: Scaffold + bottomBar berisi
     * mini-player opsional + dock). Variasi berikutnya lewat [uiState].
     */
    private fun renderShellOnce(uiState: ShellState) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val live by DesignStyleStore.style.collectAsState()
            VaultlineTheme(themeMode = ThemeMode.DARK, dynamicColor = false, designStyle = live) {
                Scaffold(
                    modifier = Modifier.testTag("shell"),
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (uiState.withMiniPlayer) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .testTag("fake_mini_player"),
                                )
                            }
                            DockedBottomNavBar(
                                items = navItems(),
                                selected = uiState.selected,
                                onSelect = { uiState.selected = it },
                            )
                        }
                    },
                ) { inner ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(inner)
                            .testTag("shell_content"),
                    ) {
                        Text(uiState.label)
                    }
                }
            }
        }
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        compose.waitForIdle()
    }

    /** Ganti variasi shell yang sudah terpasang, lalu tunggu layout selesai. */
    private fun updateShell(block: () -> Unit) {
        compose.runOnIdle { block() }
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        compose.waitForIdle()
    }

    private fun bounds(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    private fun assertDockIsFlushCompactAndContentVisible(withMiniPlayer: Boolean) {
        val shell = bounds("shell")
        val content = bounds("shell_content")
        // Ukur badan dock (Surface), bukan itemnya: item punya padding 6.dp +
        // inset nav bar, sedangkan Surface yang benar-benar flush dengan tepi.
        val dock = bounds("dock_bar")

        // 1. Konten wajib ada dan menempati mayoritas viewport.
        assertTrue(
            "content must be visible: height=${content.height} shell=${shell.height}",
            content.height > shell.height * 0.45f,
        )
        assertTrue(
            "content must start in the top region: top=${content.top} shell=${shell.height}",
            content.top < shell.height * 0.30f,
        )

        // 2. Dock wajib flush dengan tepi bawah viewport (toleransi 2% tinggi,
        //    cukup longgar untuk inset nav bar tapi tetap membuktikan "bawah").
        assertTrue(
            "dock bottom=${dock.bottom} must sit flush at shell bottom=${shell.bottom}",
            abs(dock.bottom - shell.bottom) <= shell.height * 0.02f,
        )

        // 3. Dock wajib kompak: tidak lebih dari 28% tinggi layar.
        assertTrue(
            "dock height=${dock.height} must be compact (<=28% of ${shell.height})",
            dock.height <= shell.height * 0.28f,
        )

        // 4. Dock wajib di sepertiga bawah — tidak pernah terpusat vertikal.
        assertTrue(
            "dock top=${dock.top} must be in the bottom third (shell=${shell.height})",
            dock.top >= shell.height * 0.60f,
        )
        assertTrue(
            "dock must not be vertically centered: center=${(dock.top + dock.bottom) / 2f} " +
                "vs shell center=${shell.height / 2f}",
            (dock.top + dock.bottom) / 2f > shell.height * 0.70f,
        )

        // 5. Mini-player (bila ada) tetap di atas dock dan tidak menutup konten.
        if (withMiniPlayer) {
            val mini = bounds("fake_mini_player")
            assertTrue(
                "mini-player bottom=${mini.bottom} must meet dock top=${dock.top}",
                abs(mini.bottom - dock.top) <= 2f,
            )
            assertTrue(
                "mini-player must stay compact: ${mini.height}",
                mini.height <= shell.height * 0.20f,
            )
        }
    }

    @Test
    fun fluidDockIsFlushCompactNotCenteredForEveryTab() {
        setStyle(DesignStyle.APPLE_FLUID)
        val uiState = ShellState()
        renderShellOnce(uiState)
        tabs.forEachIndexed { index, dest ->
            updateShell {
                uiState.selected = dest
                uiState.label = "tab $index"
            }
            assertDockIsFlushCompactAndContentVisible(withMiniPlayer = false)
        }
    }

    @Test
    fun fluidDockStaysFlushWhenMiniPlayerIsPresent() {
        setStyle(DesignStyle.APPLE_FLUID)
        val uiState = ShellState(initialWithMiniPlayer = true)
        renderShellOnce(uiState)
        tabs.forEach { dest ->
            updateShell {
                uiState.selected = dest
                uiState.label = "tab ${dest.name}"
            }
            assertDockIsFlushCompactAndContentVisible(withMiniPlayer = true)
        }
    }

    @Test
    fun materialDockIsAlsoFlushCompactAndContentVisible() {
        // M3E tidak boleh ikut berubah: dock kapsul tetap di bawah & konten terlihat.
        setStyle(DesignStyle.MATERIAL_EXPRESSIVE)
        val uiState = ShellState()
        renderShellOnce(uiState)
        tabs.forEachIndexed { index, dest ->
            updateShell {
                uiState.selected = dest
                uiState.label = "tab $index"
            }
            assertDockIsFlushCompactAndContentVisible(withMiniPlayer = false)
        }
    }

    @Test
    fun materialDockStaysFlushWhenMiniPlayerIsPresent() {
        setStyle(DesignStyle.MATERIAL_EXPRESSIVE)
        val uiState = ShellState(initialWithMiniPlayer = true)
        renderShellOnce(uiState)
        tabs.forEach { dest ->
            updateShell {
                uiState.selected = dest
                uiState.label = "tab ${dest.name}"
            }
            assertDockIsFlushCompactAndContentVisible(withMiniPlayer = true)
        }
    }

    @Test
    fun dockSelectionTracksActiveTab() {
        setStyle(DesignStyle.APPLE_FLUID)
        val uiState = ShellState()
        renderShellOnce(uiState)
        tabs.forEach { dest ->
            updateShell { uiState.selected = dest }
            val node = compose.onNodeWithTag("nav_${dest.name.lowercase()}")
                .fetchSemanticsNode()
            val selected = runCatching { node.config[SemanticsProperties.Selected] }
                .getOrDefault(false)
            assertEquals("nav_${dest.name.lowercase()} must report selected=true", true, selected)
        }
    }

    /** Regresi langsung bug 19.10: dock tidak boleh punya tinggi mendekati layar. */
    @Test
    fun fluidDockNeverExpandsToFullScreenHeight() {
        setStyle(DesignStyle.APPLE_FLUID)
        val uiState = ShellState(initialSelected = AppDestination.TOOLS)
        renderShellOnce(uiState)
        val shell = bounds("shell")
        val dock = bounds("nav_tools")
        assertTrue(
            "REGRESI 19.10: dock height=${dock.height} vs shell=${shell.height}",
            dock.height < shell.height * 0.5f,
        )
    }
}
