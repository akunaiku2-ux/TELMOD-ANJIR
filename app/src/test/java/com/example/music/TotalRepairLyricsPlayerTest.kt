/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Regresi total-repair gabungan lirik+player: gerbang durasi ketat ala Aeri, parser LRC
 * (offset header, fraksi 4 digit, dedup), clamp kata TTML, anti-bocor nama client di
 * spec line, plus penjaga sumber untuk tombol Close mini-player, fetch thumbnail yang
 * selamat dari dispose tile, dan larangan marquee di kartu feed.
 */

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Robolectric 4.16.1 maks SDK 36; app targetSdk 37 bikin init gagal total
class TotalRepairLyricsPlayerTest {

    private val client = LyricsClient()

    // --- Gerbang durasi & skor kandidat (pola aeri: tolak >±5dtk, utamakan ≤±2dtk) ---

    @Test
    fun durationGateRejectsBeyondFiveSeconds() {
        assertTrue(LyricsClient.durationAcceptable(200, 205))
        assertTrue(LyricsClient.durationAcceptable(200, 198))
        assertFalse(LyricsClient.durationAcceptable(200, 206))
        assertFalse(LyricsClient.durationAcceptable(200, 187))
    }

    @Test
    fun durationGatePassesWhenDurationUnknown() {
        assertTrue(LyricsClient.durationAcceptable(null, 206))
        assertTrue(LyricsClient.durationAcceptable(200, null))
        assertTrue(LyricsClient.durationAcceptable(0, 206))
        assertTrue(LyricsClient.durationAcceptable(200, 0))
    }

    @Test
    fun candidateScorePrefersCloseDuration() {
        val close = LyricsClient.candidateScore(0.9, durationDeltaSec = 1, fallbackPenalty = 9.9)
        val far = LyricsClient.candidateScore(0.9, durationDeltaSec = 5, fallbackPenalty = 9.9)
        assertTrue(close > far)
        // Delta 1 dtk hanya dihukum 0.15 — judul mirip + durasi dekat selalu menang.
        assertEquals(0.9 * 2.0 - 0.15, close, 1e-9)
    }

    @Test
    fun candidateScoreUsesFallbackPenaltyOnlyWhenDurationUnknown() {
        assertEquals(0.9 * 2.0 - 0.1, LyricsClient.candidateScore(0.9, null, 0.1), 1e-9)
        assertEquals(0.5 * 2.0, LyricsClient.candidateScore(0.5, null, 0.0), 1e-9)
    }

    // --- Parser LRC ---

    @Test
    fun lrcOffsetHeaderWholeNumberIsMilliseconds() {
        val lines = client.parseLrc("[offset:+500]\n[00:05.00]Hello\n[00:07.00]World")
        assertEquals(2, lines.size)
        assertEquals(4_500L, lines[0].timeMs)
        assertEquals(6_500L, lines[1].timeMs)
    }

    @Test
    fun lrcOffsetHeaderDecimalIsSeconds() {
        val lines = client.parseLrc("[offset:+0.5]\n[00:05.00]Hello\n[00:07.00]World")
        assertEquals(4_500L, lines[0].timeMs)
    }

    @Test
    fun lrcOffsetNegativeDelaysWords() {
        val lines = client.parseLrc("[offset:-500]\n[00:05.00]Hello\n[00:07.00]World")
        assertEquals(5_500L, lines[0].timeMs)
    }

    @Test
    fun lrcOffsetAbsurdValueSaturatesWithoutOverflow() {
        val lines = client.parseLrc("[offset:+99999999999]\n[00:05.00]Hello\n[00:07.00]World")
        assertEquals(2, lines.size)
        assertEquals(0L, lines[0].timeMs) // 5000 - clamp 30000 terpotong ke 0, tak pernah negatif/overflow
    }

    @Test
    fun lrcFourDigitFractionIsTruncatedToMillisecondsNotZero() {
        val lines = client.parseLrc("[00:01.3456]pecahan empat digit")
        assertEquals(1, lines.size)
        assertEquals(1_345L, lines[0].timeMs)
    }

    @Test
    fun lrcExactDuplicateLinesAreDeduped() {
        val lines = client.parseLrc("[00:01.00]sama\n[00:01.00]sama\n[00:02.00]beda")
        assertEquals(2, lines.size)
        assertEquals("sama", lines[0].text)
        assertEquals("beda", lines[1].text)
    }

    // --- Parser TTML ---

    @Test
    fun ttmlWordEndIsClampedToLineWindow() {
        val raw = """<p begin="00:01.000" end="00:03.000"><span begin="00:01.000" end="00:09.000">hello</span></p>"""
        val lines = client.parseTtml(raw)
        assertEquals(1, lines.size)
        assertEquals(3_000L, lines[0].endMs)
        assertEquals(1, lines[0].words.size)
        assertEquals(3_000L, lines[0].words[0].endMs)
    }

    // --- Anti-bocor di spec line (nama client/device mentah hanya untuk Stats) ---

    @Test
    fun specLineNeverLeaksClientOrDeviceNames() {
        val stats = StreamStats(
            sourceClient = "VISIONOS_LEGACY",
            audioCodec = "opus",
            sampleRateHz = 48_000,
            bitrateKbps = 160,
            channels = 2,
        )
        val line = formatAudioSpecLine(stats, stereoLabel = "Stereo", monoLabel = "Mono")
        assertFalse(line.contains("VISIONOS"))
        assertFalse(line.contains("M2101K7AG"))
        assertFalse(line.contains("VISIONOS_LEGACY"))
        assertTrue(line.contains("48.0 kHz"))
        assertTrue(line.contains("160 kbps"))
    }

    // --- Penjaga sumber: perilaku yang tak terjangkau unit test murni ---

    private fun sourceText(relative: String): String {
        val roots = listOf(
            File("src/main/java/$relative"),
            File("app/src/main/java/$relative"),
        )
        for (f in roots) if (f.exists()) return f.readText()
        var dir: File? = File(System.getProperty("user.dir") ?: ".")
        repeat(4) {
            val f = File(dir, "app/src/main/java/$relative")
            if (f.exists()) return f.readText()
            dir = dir?.parentFile
        }
        throw AssertionError("file sumber tidak ditemukan dari working dir: $relative")
    }

    @Test
    fun miniPlayerHasExplicitCloseButton() {
        val sheet = sourceText("com/example/music/MusicPlayerSheet.kt")
        assertTrue(sheet.contains("music_mini_close"))
        assertTrue(sheet.contains("onClose"))
    }

    @Test
    fun thumbnailFetchIsDetachedFromTileLifecycle() {
        val pipeline = sourceText("com/example/platform/ThumbnailPipeline.kt")
        assertTrue(pipeline.contains("enqueueAutoThumb"))
        assertTrue(pipeline.contains("fetchScope"))
        val disk = sourceText("com/example/ui/components/DiskThumbnail.kt")
        assertTrue(disk.contains("enqueueAutoThumb"))
        assertTrue(disk.contains("authStep"))
    }

    @Test
    fun lyricsPaneUsesMonotonicClockAndFollowPill() {
        val panels = sourceText("com/example/music/MusicPlayerPanels.kt")
        assertTrue(panels.contains("LyricsClock()"))
        assertTrue(panels.contains("music_lyrics_follow_btn"))
    }

    @Test
    fun feedCardsNeverMarquee() {
        val sheets = sourceText("com/example/music/MusicSheets.kt")
        assertFalse(sheets.contains("basicMarquee"))
    }

    @Test
    fun playGenerationGuardExistsInViewModel() {
        val vm = sourceText("com/example/music/MusicViewModel.kt")
        assertTrue(vm.contains("playGeneration"))
        assertTrue(vm.contains("expectedGeneration"))
    }
}
