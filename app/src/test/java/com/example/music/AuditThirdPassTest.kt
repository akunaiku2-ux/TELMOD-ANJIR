/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Unit test regresi buat temuan audit ketiga YTM Client: parser lirik bertimed YouTube
 * Music (timestamp string/numerik, baris kosong, tanda musik, urutan), dan pembaca
 * respons HTTP berbatas (readBoundedText) yang dipakai InnerTubeClient.
 */

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Robolectric 4.16.1 maks SDK 36; app targetSdk 37 bikin init gagal total
class AuditThirdPassTest {

    private fun page(json: String) = JSONObject(json)

    // ---------- parseYtTimedLyrics ----------

    @Test
    fun timedLyrics_stringTimestampsSortedWithEnds() {
        val lines = parseYtTimedLyrics(
            page(
                """
                {"contents":{"elementRenderer":{"newElement":{"type":{"componentType":{"model":{
                  "timedLyricsModel":{"lyricsData":{"timedLyricsData":[
                    {"lyricLine":"second line","cueRange":{"startTimeMilliseconds":"7440","endTimeMilliseconds":"9000"}},
                    {"lyricLine":"first line","cueRange":{"startTimeMilliseconds":"2210","endTimeMilliseconds":"7440"}}
                  ]}}}
                }}}}}}
                """.trimIndent(),
            ),
        )
        assertTrue(lines != null)
        assertEquals(listOf("first line", "second line"), lines!!.map { it.text })
        assertEquals(2_210L, lines[0].timeMs)
        assertEquals(7_440L, lines[0].endMs)
        assertEquals(9_000L, lines[1].endMs)
    }

    @Test
    fun timedLyrics_numericTimestampsAndMissingEndFallback() {
        val lines = parseYtTimedLyrics(
            page("""{"timedLyricsData":[{"lyricLine":"line","cueRange":{"startTimeMilliseconds":1200}}]}"""),
        )!!
        assertEquals(1, lines.size)
        assertEquals(1_200L, lines[0].timeMs)
        // Tanpa endTimeMilliseconds: fallback ke start + 4000.
        assertEquals(5_200L, lines[0].endMs)
    }

    @Test
    fun timedLyrics_blankDroppedInstrumentalMarkBecomesGapDoubledGapDropped() {
        val lines = parseYtTimedLyrics(
            page(
                """
                {"timedLyricsData":[
                  {"lyricLine":"   ","cueRange":{"startTimeMilliseconds":"0","endTimeMilliseconds":"9000"}},
                  {"lyricLine":"♪","cueRange":{"startTimeMilliseconds":"0","endTimeMilliseconds":"9000"}},
                  {"lyricLine":"sung","cueRange":{"startTimeMilliseconds":"9000","endTimeMilliseconds":"12000"}},
                  {"lyricLine":" ♪ ♫ ","cueRange":{"startTimeMilliseconds":"12000","endTimeMilliseconds":"14000"}},
                  {"lyricLine":"🎶","cueRange":{"startTimeMilliseconds":"14000","endTimeMilliseconds":"16000"}},
                  {"lyricLine":"♪ la la ♪","cueRange":{"startTimeMilliseconds":"16000","endTimeMilliseconds":"20000"}}
                ]}
                """.trimIndent(),
            ),
        )!!
        assertEquals(listOf("", "sung", "", "♪ la la ♪"), lines.map { it.text })
        assertEquals(listOf(0L, 9_000L, 12_000L, 16_000L), lines.map { it.timeMs })
    }

    @Test
    fun timedLyrics_allNotesOrNoDataReturnsNull() {
        val allNotes = parseYtTimedLyrics(
            page("""{"timedLyricsData":[{"lyricLine":"♪","cueRange":{"startTimeMilliseconds":"0","endTimeMilliseconds":"9000"}}]}"""),
        )
        assertNull(allNotes)
        // Bentuk shelf plain (web client) bukan timed lyrics.
        val plain = parseYtTimedLyrics(
            page("""{"contents":{"sectionListRenderer":{"contents":[{"musicDescriptionShelfRenderer":{"description":{"runs":[{"text":"first line"}]}}}]}}}"""),
        )
        assertNull(plain)
    }

    // ---------- readBoundedText ----------

    @Test
    fun readBoundedText_underLimitNullStreamAndOverLimit() {
        assertEquals("abc", readBoundedText(ByteArrayInputStream("abc".toByteArray(Charsets.UTF_8)), 8))
        assertNull(readBoundedText(null, 8))
        assertNull(readBoundedText(ByteArrayInputStream("abcdef".toByteArray(Charsets.UTF_8)), 3))
        // Tepat di batas masih diterima.
        assertEquals("abc", readBoundedText(ByteArrayInputStream("abc".toByteArray(Charsets.UTF_8)), 3))
    }
}
