/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.theme

/**
 * REGRESI LAYOUT — bug nyata yang dilaporkan pengguna (screenshot 2027-01-02):
 * setelah memilih Apple Fluid, seluruh isi layar kosong dan dock 5-tab tampak
 * melayang di tengah layar.
 *
 * Akar masalah (kelas bug Compose): container dengan `heightIn(min = X)` lalu
 * ANAK-ANAKNYA memakai `fillMaxHeight()`. `fillMaxHeight()` mengambil
 * `constraints.maxHeight` — di slot `Scaffold.bottomBar` nilainya setinggi
 * layar. Jadi dock mengembang jadi selayar penuh, `Scaffold` memberikan sisa 0
 * tinggi ke konten, dan ikon-ikonnya tampak di tengah karena Row memusatkan
 * anak secara vertikal.
 *
 * Guard ini mengukur BOUNDS NYATA hasil komposisi, bukan grep:
 * 1. dock wajib tetap setinggi bar (< 140.dp) di kedua gaya,
 * 2. area konten wajib tetap tinggi (> 400.dp) di kedua gaya,
 * 3. dock wajib menempel di dasar layar,
 * 4. teks konten wajib benar-benar berada di dalam viewport,
 * 5. segmented control fluid wajib tetap ringkas (< 72.dp), bukan selayar.
 */

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.example.ui.AppDestination
import com.example.ui.MainUiState
import com.example.ui.components.DockedBottomNavBar
import com.example.ui.components.DockedNavItem
import com.example.ui.components.FluidSegmentedControl
import com.example.ui.screens.HomeScreen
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppleFluidLayoutRegressionTest {

    @get:Rule
    val compose = createComposeRule()

    @Before
    fun resetStyle() {
        DesignStyleStore.resetForTest()
        DesignStyleStore.init(RuntimeEnvironment.getApplication())
    }

    private val navItems = listOf(
        DockedNavItem(AppDestination.HOME, "Beranda", Icons.Outlined.Home, testTag = "nav_home"),
        DockedNavItem(AppDestination.CHAT, "Chat", Icons.Outlined.Chat, testTag = "nav_chat"),
        DockedNavItem(AppDestination.FILES, "Berkas", Icons.Outlined.Folder, testTag = "nav_files"),
        DockedNavItem(AppDestination.MUSIC, "Musik", Icons.Outlined.MusicNote, testTag = "nav_music"),
        DockedNavItem(AppDestination.TOOLS, "Alat", Icons.Outlined.Widgets, testTag = "nav_tools"),
    )

    @Test
    fun materialExpressiveShellKeepsContentArea() = assertShellLayout(DesignStyle.MATERIAL_EXPRESSIVE)

    @Test
    fun appleFluidShellKeepsContentArea() = assertShellLayout(DesignStyle.APPLE_FLUID)

    /**
     * Meniru shell MainActivity: `Scaffold(bottomBar = { dock }, content = {
     * padding -> Box(fillMaxSize) { layar } })` dengan constraint layar penuh.
     */
    private fun assertShellLayout(style: DesignStyle) {
        DesignStyleStore.set(RuntimeEnvironment.getApplication(), style)
        compose.setContent {
            VaultlineTheme(themeMode = ThemeMode.DARK, dynamicColor = false, designStyle = style) {
                Scaffold(
                    bottomBar = {
                        Box(modifier = Modifier.testTag("dock_wrapper")) {
                            DockedBottomNavBar(
                                items = navItems,
                                selected = AppDestination.TOOLS,
                                onSelect = {},
                            )
                        }
                    },
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .testTag("content_area"),
                    ) {
                        Text(text = "konten uji", modifier = Modifier.testTag("content_text"))
                    }
                }
            }
        }
        compose.waitForIdle()

        val root = compose.onRoot().getUnclippedBoundsInRoot()
        val dock = compose.onNodeWithTag("dock_wrapper").getUnclippedBoundsInRoot()
        val content = compose.onNodeWithTag("content_area").getUnclippedBoundsInRoot()
        val contentText = compose.onNodeWithTag("content_text").getUnclippedBoundsInRoot()

        // 1. Dock adalah BAR, bukan selayar penuh.
        assertTrue(
            "[$style] dock tidak boleh setinggi layar (dapat ${dock.height}, layar ${root.height})",
            dock.height < 140.dp,
        )
        // 2. Konten tetap mendapat ruang (bug lama: 0.dp).
        assertTrue(
            "[$style] area konten wajib tetap tinggi (dapat ${content.height})",
            content.height > 400.dp,
        )
        // 3. Dock menempel di dasar layar, bukan melayang di tengah.
        assertEquals(
            "[$style] dock wajib menempel di dasar layar",
            root.bottom.value,
            dock.bottom.value,
            1.5f,
        )
        // 4. Teks konten benar-benar di dalam viewport (tidak terdorong keluar).
        assertTrue(
            "[$style] teks konten keluar viewport (bottom ${contentText.bottom} vs ${root.bottom})",
            contentText.bottom <= root.bottom,
        )
        assertTrue("[$style] teks konten tidak boleh di atas dock", contentText.top < dock.top)
    }

    @Test
    fun fluidSegmentedControlStaysCompact() {
        DesignStyleStore.set(RuntimeEnvironment.getApplication(), DesignStyle.APPLE_FLUID)
        compose.setContent {
            VaultlineTheme(themeMode = ThemeMode.DARK, dynamicColor = false, designStyle = DesignStyle.APPLE_FLUID) {
                Column(modifier = Modifier.fillMaxSize()) {
                    FluidSegmentedControl(
                        labels = listOf("Folder", "Galeri"),
                        selectedIndex = 0,
                        onSelect = {},
                        modifier = Modifier.fillMaxWidth().testTag("seg_fluid"),
                    )
                    Text(text = "setelah kontrol")
                }
            }
        }
        compose.waitForIdle()
        val bounds = compose.onNodeWithTag("seg_fluid").getUnclippedBoundsInRoot()
        assertTrue(
            "segmented control fluid wajib ringkas, bukan memenuhi tinggi layar (dapat ${bounds.height})",
            bounds.height < 72.dp,
        )
        assertTrue("segmented control wajib punya tinggi nyata", bounds.height > 32.dp)
    }

    /** Sanity: dock tetap bisa diklik di dalam shell (bukan overlay yang menelan input). */
    @Test
    fun fluidDockStaysClickableInsideShell() {
        DesignStyleStore.set(RuntimeEnvironment.getApplication(), DesignStyle.APPLE_FLUID)
        var picked: AppDestination? = null
        compose.setContent {
            VaultlineTheme(themeMode = ThemeMode.DARK, dynamicColor = false, designStyle = DesignStyle.APPLE_FLUID) {
                Scaffold(
                    bottomBar = {
                        DockedBottomNavBar(
                            items = navItems,
                            selected = AppDestination.HOME,
                            onSelect = { picked = it },
                        )
                    },
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding))
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("nav_music").performClick()
        assertEquals("dock wajib meneruskan klik", AppDestination.MUSIC, picked)
    }

    /**
     * Bukti paling dekat dengan keluhan pengguna: shell asli (Scaffold + dock)
     * dengan layar Beranda di dalamnya, gaya Apple Fluid. Tombol-tombol nyata
     * Beranda wajib berukuran > 0.dp dan berada di atas dock — bukan konten
     * kosong yang tertutup dock selayar.
     */
    @Test
    fun fluidHomeScreenContentStaysVisibleAboveDock() {
        DesignStyleStore.set(RuntimeEnvironment.getApplication(), DesignStyle.APPLE_FLUID)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            VaultlineTheme(themeMode = ThemeMode.DARK, dynamicColor = false, designStyle = DesignStyle.APPLE_FLUID) {
                Scaffold(
                    bottomBar = {
                        DockedBottomNavBar(
                            items = navItems,
                            selected = AppDestination.HOME,
                            onSelect = {},
                        )
                    },
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        HomeScreen(
                            state = MainUiState(),
                            onRefresh = {},
                            onNavigate = { _ -> },
                            onOpenFile = { _ -> },
                        )
                    }
                }
            }
        }
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        compose.waitForIdle()

        val root = compose.onRoot().getUnclippedBoundsInRoot()
        val dock = compose.onNodeWithTag("nav_home").getUnclippedBoundsInRoot()
        val switcher = compose.onNodeWithTag("home_account_switcher_button").getUnclippedBoundsInRoot()

        assertTrue("switcher akun wajib punya tinggi nyata (dapat ${switcher.height})", switcher.height > 24.dp)
        assertTrue("switcher akun wajib berada di dalam viewport", switcher.bottom <= root.bottom)
        assertTrue("konten Beranda wajib berada DI ATAS dock", switcher.bottom <= dock.top + 2.dp)
        assertTrue("dock wajib ringkas (dapat ${dock.height})", dock.height < 140.dp)
    }
}
