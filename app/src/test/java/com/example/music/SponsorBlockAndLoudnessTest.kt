/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Unit test buat parser SponsorBlock hash-prefix (filter tabrakan hash + buang actionType non-skip)
 * dan fallback loudness LKFS ala Aeri, dua-duanya pernah jadi sumber bug di client lama.
 */

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Robolectric 4.16.1 maks SDK 36; app targetSdk 37 bikin init gagal total
class SponsorBlockAndLoudnessTest {

    private val rawResponse = """
        [
          {
            "videoID": "dQw4w9WgXcQ",
            "videoDuration": 212.05,
            "segments": [
              {"segment": [10.0, 25.5], "category": "sponsor", "actionType": "skip"},
              {"segment": [30.0, 40.0], "category": "intro", "actionType": "mute"},
              {"segment": [50.0, 60.0], "category": "outro", "actionType": "skip"}
            ]
          },
          {
            "videoID": "ZZZZsameprefix",
            "videoDuration": 100.0,
            "segments": [
              {"segment": [1.0, 9.0], "category": "sponsor", "actionType": "skip"}
            ]
          }
        ]
    """.trimIndent()

    @Test
    fun parseSkipSegments_filtersCollisionAndNonSkip() {
        val segments = SponsorBlockClient.parseSkipSegments(rawResponse, "dQw4w9WgXcQ")
        assertEquals(2, segments.size)
        assertEquals("sponsor", segments[0].category)
        assertEquals(10_000L, segments[0].startMs)
        assertEquals(25_500L, segments[0].endMs)
        assertEquals(212_050L, segments[0].videoDurationMs)
        assertEquals("outro", segments[1].category)
        // Kategori mute harus dibuang: itu bukan segmen buat di-seek.
        assertTrue(segments.none { it.category == "intro" })
    }

    @Test
    fun parseSkipSegments_otherVideoGetsNothing() {
        val segments = SponsorBlockClient.parseSkipSegments(rawResponse, "ZZZZsameprefix")
        assertEquals(1, segments.size)
        assertEquals(1_000L, segments[0].startMs)
    }

    @Test
    fun fitsDuration_matchesWithinThreeSeconds() {
        val seg = SponsorBlockSegment(startMs = 0, endMs = 5_000, category = "sponsor", videoDurationMs = 212_000L)
        assertTrue(seg.fitsDuration(210_000L))
        assertTrue(!seg.fitsDuration(200_000L))
        // Durasi tidak diketahui di kedua sisi selalu diterima (kompatibilitas server lama).
        assertTrue(SponsorBlockSegment(0, 1, "sponsor").fitsDuration(123_456L))
        assertTrue(seg.fitsDuration(0L))
    }

    @Test
    fun computeLoudnessDb_prefersLoudnessDbField() {
        val json = JSONObject("""{"playerConfig":{"audioConfig":{"loudnessDb":-9.5}}}""")
        assertEquals(-9.5f, InnerTubeClient().computeLoudnessDb(json)!!, 0.001f)
    }

    @Test
    fun computeLoudnessDb_fallsBackToLkfsMinusTarget() {
        val json = JSONObject(
            """{"playerConfig":{"audioConfig":{"trackAbsoluteLoudnessLkfs":-20.0,"loudnessTargetLkfs":-14.0}}}""",
        )
        assertEquals(-6.0f, InnerTubeClient().computeLoudnessDb(json)!!, 0.001f)

        val perceptual = JSONObject(
            """{"playerConfig":{"audioConfig":{"perceptualLoudnessDb":-11.0}}}""",
        )
        // Target default -14 -> -11 - (-14) = +3
        assertEquals(3.0f, InnerTubeClient().computeLoudnessDb(perceptual)!!, 0.001f)
    }

    @Test
    fun computeLoudnessDb_missingReturnsNull() {
        assertNull(InnerTubeClient().computeLoudnessDb(JSONObject("{}")))
        assertNull(InnerTubeClient().computeLoudnessDb(JSONObject("""{"playerConfig":{"audioConfig":{}}}""")))
    }
}
