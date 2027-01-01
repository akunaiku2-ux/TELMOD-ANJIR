/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import vaultline.tl.ChatEntityInfo

class ChatViewerEntityTest {

    @Test
    fun rangeClampsToTextBounds() {
        val text = "halo dunia"
        assertEquals(5 until 10, safeEntityRange(text, ChatEntityInfo("bold", 5, 99)))
        assertEquals(0 until 4, safeEntityRange(text, ChatEntityInfo("bold", -3, 7)))
    }

    @Test
    fun emptyOrOutOfRangeEntityIsDropped() {
        assertNull(safeEntityRange("halo", ChatEntityInfo("bold", 1, 0)))
        assertNull(safeEntityRange("", ChatEntityInfo("bold", 0, 2)))
        assertNull(safeEntityRange("halo", ChatEntityInfo("bold", 99, 2)))
    }

    @Test
    fun surrogatePairIsNeverSplit() {
        // "a" + emoji (2 unit UTF-16) + "b": indeks a=0, emoji=1..2, b=3.
        val text = "a\uD83D\uDE00b"
        assertEquals(1 until 3, safeEntityRange(text, ChatEntityInfo("customEmoji", 1, 1)))
        assertEquals(1 until 3, safeEntityRange(text, ChatEntityInfo("customEmoji", 2, 1)))
        assertEquals(0 until 1, safeEntityRange(text, ChatEntityInfo("bold", 0, 1)))
    }
}
