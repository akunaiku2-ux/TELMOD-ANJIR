/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Unit test regresi audit ketujuh (lirik tidak bergerak/mulut tidak realtime):
 * indeks baris aktif harus mengikuti binary search yang sama pada posisi
 * sebelum baris pertama, di tengah, dan melewati baris terakhir.
 */

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Robolectric 4.16.1 maks SDK 36; app targetSdk 37 bikin init gagal total
class AuditSeventhPassTest {

    private val lines = listOf(
        LyricLine(timeMs = 1_000L, text = "satu", endMs = 3_000L),
        LyricLine(timeMs = 3_000L, text = "dua", endMs = 5_500L),
        LyricLine(timeMs = 5_500L, text = "tiga", endMs = 9_000L),
        LyricLine(timeMs = 9_000L, text = "empat", endMs = 12_000L),
    )

    @Test
    fun activeIndexClampsBeforeFirstAndAfterLastLine() {
        assertEquals(0, activeLyricIndex(lines, 0L))
        assertEquals(0, activeLyricIndex(lines, 999L))
        assertEquals(0, activeLyricIndex(lines, 1_000L))
        assertEquals(3, activeLyricIndex(lines, 60_000L))
        assertEquals(0, activeLyricIndex(emptyList(), 5_000L))
    }

    @Test
    fun activeIndexSwitchesExactlyOnLineStarts() {
        assertEquals(0, activeLyricIndex(lines, 2_999L))
        assertEquals(1, activeLyricIndex(lines, 3_000L))
        assertEquals(1, activeLyricIndex(lines, 5_499L))
        assertEquals(2, activeLyricIndex(lines, 5_500L))
        assertEquals(3, activeLyricIndex(lines, 9_000L))
    }

    @Test
    fun activeIndexHandlesDuplicateStartsByTakingTheLast() {
        val dup = listOf(
            LyricLine(timeMs = 2_000L, text = "a"),
            LyricLine(timeMs = 2_000L, text = "b"),
            LyricLine(timeMs = 4_000L, text = "c"),
        )
        assertEquals(1, activeLyricIndex(dup, 2_000L))
        assertEquals(2, activeLyricIndex(dup, 4_000L))
    }
}
