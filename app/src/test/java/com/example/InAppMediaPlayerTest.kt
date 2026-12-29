/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example

/**
 * Unit test buat aturan state MediaPlayerLogic: mastiin semua video mulai portrait dulu, video vertikal auto-ZOOM, toggle fullscreen landscape mulus, clamp seek -10/+10 dtk aman, dan nggak ada auto external intent.
 */

import com.example.ui.viewers.MediaPlayerLogic
import com.example.ui.viewers.VideoAspectMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InAppMediaPlayerTest {
    @Test
    fun `portrait video starts in portrait with auto zoom and no external intent`() {
        val rules = MediaPlayerLogic.initialRules(videoWidth = 1080, videoHeight = 1920)
        assertTrue(rules.isPortraitVideo)
        assertFalse(rules.isLandscapeFullscreen)
        assertEquals(VideoAspectMode.ZOOM, rules.aspectMode)
        assertFalse(rules.externalIntentTriggeredAutomatically)
    }

    @Test
    fun `landscape video also starts in portrait with fit mode and toggles landscape cleanly`() {
        val initial = MediaPlayerLogic.initialRules(videoWidth = 1920, videoHeight = 1080)
        assertFalse(initial.isPortraitVideo)
        assertFalse(initial.isLandscapeFullscreen)
        assertEquals(VideoAspectMode.FIT, initial.aspectMode)
        assertFalse(initial.externalIntentTriggeredAutomatically)

        val rotated = MediaPlayerLogic.toggleLandscapeFullscreen(initial)
        assertTrue(rotated.isLandscapeFullscreen)
        val back = MediaPlayerLogic.toggleLandscapeFullscreen(rotated)
        assertFalse(back.isLandscapeFullscreen)
    }

    @Test
    fun `aspect ratio cycles and preserves user choice after video size callback`() {
        var mode = VideoAspectMode.FIT
        mode = MediaPlayerLogic.cycleAspectMode(mode)
        assertEquals(VideoAspectMode.FILL, mode)
        mode = MediaPlayerLogic.cycleAspectMode(mode)
        assertEquals(VideoAspectMode.ZOOM, mode)
        mode = MediaPlayerLogic.cycleAspectMode(mode)
        assertEquals(VideoAspectMode.RATIO_16_9, mode)
        mode = MediaPlayerLogic.cycleAspectMode(mode)
        assertEquals(VideoAspectMode.FIT, mode)

        val initial = MediaPlayerLogic.initialRules(0, 0).copy(aspectMode = VideoAspectMode.RATIO_16_9)
        val updated = MediaPlayerLogic.onVideoSizeKnown(initial, 1080, 1920, userChangedAspect = true)
        assertEquals(VideoAspectMode.RATIO_16_9, updated.aspectMode)
        assertTrue(updated.isPortraitVideo)
    }

    @Test
    fun `double tap seek clamping and tabular time formatting stay within bounds`() {
        assertEquals(0L, MediaPlayerLogic.clampSeekPosition(3_000L, -10_000L, 60_000L))
        assertEquals(60_000L, MediaPlayerLogic.clampSeekPosition(55_000L, 10_000L, 60_000L))
        assertEquals(42_000L, MediaPlayerLogic.clampSeekPosition(32_000L, 10_000L, 60_000L))
        assertEquals("00:42", MediaPlayerLogic.formatDurationMs(42_000L))
        assertEquals("01:02:05", MediaPlayerLogic.formatDurationMs(3_725_000L))
        assertEquals("+00:18", MediaPlayerLogic.formatDeltaMs(18_000L))
        assertEquals("-00:10", MediaPlayerLogic.formatDeltaMs(-10_000L))
    }
}
