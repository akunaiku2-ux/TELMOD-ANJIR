/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example

/**
 * Unit test buat ImageViewerLogic biar zoom pinch kekunci rapi di 1x..5x, double-tap bolak-balik 1x↔2.5x, dan rotasi muter kelipatan 90 derajat.
 */

import com.example.ui.viewers.ImageViewerLogic
import org.junit.Assert.assertEquals
import org.junit.Test

class InAppImageViewerTest {
    @Test
    fun `scale clamping keeps zoom within 1x to 5x`() {
        assertEquals(1f, ImageViewerLogic.clampScale(0.2f), 0.001f)
        assertEquals(5f, ImageViewerLogic.clampScale(12f), 0.001f)
        assertEquals(2.75f, ImageViewerLogic.clampScale(2.75f), 0.001f)
    }

    @Test
    fun `double tap toggles cleanly between 1x and 2_5x`() {
        assertEquals(2.5f, ImageViewerLogic.nextDoubleTapScale(1f), 0.001f)
        assertEquals(1f, ImageViewerLogic.nextDoubleTapScale(2.5f), 0.001f)
        assertEquals(1f, ImageViewerLogic.nextDoubleTapScale(4f), 0.001f)
    }

    @Test
    fun `rotation cycles through 90 degree steps`() {
        assertEquals(90, ImageViewerLogic.rotateNext90(0))
        assertEquals(180, ImageViewerLogic.rotateNext90(90))
        assertEquals(270, ImageViewerLogic.rotateNext90(180))
        assertEquals(0, ImageViewerLogic.rotateNext90(270))
    }
}
