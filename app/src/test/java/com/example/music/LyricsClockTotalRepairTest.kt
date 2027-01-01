/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Regresi total-repair lirik patah-patah: jam monotonik LyricsClock harus mengekstrapolasi
 * dari anchor, mengabaikan drift kecil ticker, snap keras saat seek, dan freeze total
 * saat pause/buffering — persis penyebab sweep kata sawtooth di build lama.
 */

import org.junit.Assert.assertEquals
import org.junit.Test

class LyricsClockTotalRepairTest {

    @Test
    fun playingInterpolatesFromAnchor() {
        val clock = LyricsClock()
        clock.sync(10_000L, 100_000L, isPlaying = true, isBuffering = false, playbackSpeed = 1f)
        assertEquals(10_000L, clock.interpolated(100_000L))
        assertEquals(10_500L, clock.interpolated(100_500L))
        assertEquals(12_000L, clock.interpolated(102_000L))
    }

    @Test
    fun smallTickerDriftDoesNotReanchor() {
        val clock = LyricsClock()
        clock.sync(10_000L, 100_000L, isPlaying = true, isBuffering = false, playbackSpeed = 1f)
        // Ticker berikutnya membaca 12ms lebih lambat (noise baca posisi player):
        // anchor tidak boleh direset, sweep tetap mulus dari anchor awal.
        clock.sync(10_412L, 100_400L, isPlaying = true, isBuffering = false, playbackSpeed = 1f)
        assertEquals(10_400L, clock.interpolated(100_400L))
        assertEquals(11_000L, clock.interpolated(101_000L))
    }

    @Test
    fun largeDriftHardSnapsToPlayerPosition() {
        val clock = LyricsClock()
        clock.sync(10_000L, 100_000L, isPlaying = true, isBuffering = false, playbackSpeed = 1f)
        // Seek manual: drift belasan detik harus snap keras, bukan merayap.
        clock.sync(30_000L, 100_400L, isPlaying = true, isBuffering = false, playbackSpeed = 1f)
        assertEquals(30_000L, clock.interpolated(100_400L))
        assertEquals(30_600L, clock.interpolated(101_000L))
    }

    @Test
    fun pauseFreezesClockAtPlayerPosition() {
        val clock = LyricsClock()
        clock.sync(10_000L, 100_000L, isPlaying = true, isBuffering = false, playbackSpeed = 1f)
        clock.sync(10_300L, 100_300L, isPlaying = false, isBuffering = false, playbackSpeed = 1f)
        assertEquals(10_300L, clock.interpolated(105_000L))
        assertEquals(10_300L, clock.interpolated(300_000L))
    }

    @Test
    fun bufferingFreezesClock() {
        val clock = LyricsClock()
        clock.sync(10_000L, 100_000L, isPlaying = true, isBuffering = false, playbackSpeed = 1f)
        clock.sync(10_200L, 100_200L, isPlaying = true, isBuffering = true, playbackSpeed = 1f)
        assertEquals(10_200L, clock.interpolated(110_000L))
    }

    @Test
    fun resumeAfterLongPauseDoesNotJump() {
        val clock = LyricsClock()
        clock.sync(10_000L, 100_000L, isPlaying = false, isBuffering = false, playbackSpeed = 1f)
        // Resume 50 detik kemudian: elapsed mati saat pause tak boleh ikut diekstrapolasi.
        clock.sync(10_000L, 150_000L, isPlaying = true, isBuffering = false, playbackSpeed = 1f)
        assertEquals(10_500L, clock.interpolated(150_500L))
    }

    @Test
    fun playbackSpeedScalesExtrapolation() {
        val clock = LyricsClock()
        clock.sync(0L, 0L, isPlaying = true, isBuffering = false, playbackSpeed = 1.5f)
        assertEquals(1_500L, clock.interpolated(1_000L))
    }

    @Test
    fun speedChangeReanchorsWithoutJumping() {
        val clock = LyricsClock()
        clock.sync(10_000L, 100_000L, isPlaying = true, isBuffering = false, playbackSpeed = 1f)
        clock.sync(10_500L, 100_500L, isPlaying = true, isBuffering = false, playbackSpeed = 2f)
        // 500ms nyata berikutnya pada 2x = +1000ms lirik.
        assertEquals(11_500L, clock.interpolated(101_000L))
    }

    @Test
    fun resetClearsAnchor() {
        val clock = LyricsClock()
        clock.sync(10_000L, 100_000L, isPlaying = true, isBuffering = false, playbackSpeed = 1f)
        clock.reset()
        assertEquals(0L, clock.interpolated(200_000L))
    }
}
