/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package com.example

/**
 * Test Robolectric + Compose UI buat mastiin MainActivity nggak crash ActivityResultRegistryOwner,
 * semua tab bawah nongol, terus scroll ke Settings buat buktiin toggle Liquid Glass udah ilang total.
 */

import android.content.ContextWrapper
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.ui.viewers.findActivity
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class MainActivityLaunchTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `main activity composes without missing ActivityResultRegistryOwner`() {
        val app = composeTestRule.activity.application as VaultlineApp
        val deadline = System.currentTimeMillis() + 5_000L
        while (!app.isEngineReady.value && app.startupError.value == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(50L)
        }
        composeTestRule.waitForIdle()

        if (app.isEngineReady.value) {
            composeTestRule.onNodeWithTag("nav_home").assertExists()
            composeTestRule.onNodeWithTag("nav_files").assertExists()
            composeTestRule.onNodeWithTag("nav_gallery").assertExists()
            composeTestRule.onNodeWithTag("nav_transfers").assertExists()
            composeTestRule.onNodeWithTag("nav_tools").assertExists()
            composeTestRule.onNodeWithTag("home_import_button").assertExists()
            composeTestRule.onNodeWithTag("read_only_banner").assertDoesNotExist()

            // Navigate to Tools -> Settings and confirm Liquid Glass toggle is gone and matte palettes exist
            val verticalScroll = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
            composeTestRule.onNodeWithTag("nav_tools").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNode(verticalScroll).performScrollToNode(hasTestTag("tool_diagnostics"))
            composeTestRule.onNodeWithTag("tool_settings").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("settings_glass_ui").assertDoesNotExist()
            composeTestRule.onNodeWithTag("theme_mode_system").assertExists()
            composeTestRule.onNodeWithTag("theme_mode_amoled").assertExists()
            composeTestRule.onNodeWithTag("accent_blue").assertExists()
        } else {
            // Startup gate must NOT expose the unopened bootstrapEngine AuthScreen when engine init fails or stalls.
            composeTestRule.onNodeWithTag("startup_retry_button").assertExists()
        }
    }

    @Test
    fun `findActivity unwraps nested ContextWrapper`() {
        val activity = composeTestRule.activity
        val wrapped = ContextWrapper(ContextWrapper(activity))
        assertSame(activity, wrapped.findActivity())
    }
}
