/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Unit test regresi buat temuan audit kedua YTM Client: parser lirik (LRC multi-timestamp,
 * TTML word-sync + desimal koma, romanisasi Jepang), indeks lirik aktif binary-search,
 * format waktu > 1 jam, badan request radio BitChord-exact, langkah reorder playlist akun,
 * dan round-trip persistensi setVideoId + metadata offline di MusicLibraryStore.
 */

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Robolectric 4.16.1 maks SDK 36; app targetSdk 37 bikin init gagal total
class AuditSecondPassTest {

    private val lyrics = LyricsClient()

    // ---------- parseLrc ----------

    @Test
    fun parseLrc_multiTimestampLineDuplicatedPerTimestamp() {
        val lines = lyrics.parseLrc("[00:10.00][00:20.00]hello world")
        assertEquals(2, lines.size)
        assertEquals(10_000L, lines[0].timeMs)
        assertEquals(20_000L, lines[1].timeMs)
        assertEquals("hello world", lines[0].text)
    }

    @Test
    fun parseLrc_wordTagsProduceWordSyncedLine() {
        val raw = "[00:05.00]<00:05.00>hello <00:05.40>world"
        val lines = lyrics.parseLrc(raw)
        assertEquals(1, lines.size)
        assertEquals(2, lines[0].words.size)
        assertEquals(5_000L, lines[0].words[0].startMs)
        assertEquals(5_400L, lines[0].words[1].startMs)
    }

    @Test
    fun parseLrc_skipsBlankBodyAndNonTimestampLines() {
        val lines = lyrics.parseLrc("plain header line\n[00:01.00]\n[00:02.00]real line")
        assertEquals(1, lines.size)
        assertEquals("real line", lines[0].text)
    }

    // ---------- parseTtml ----------

    @Test
    fun parseTtml_wordSpansAndTimes() {
        val ttml = """
            <tt><body><div>
              <p begin="00:01.000" end="00:03.500"><span begin="00:01.000" end="00:01.800">Hello</span> <span begin="00:01.800" end="00:03.500">world</span></p>
            </div></body></tt>
        """.trimIndent()
        val lines = lyrics.parseTtml(ttml)
        assertEquals(1, lines.size)
        assertEquals(1_000L, lines[0].timeMs)
        assertEquals(3_500L, lines[0].endMs)
        assertEquals(2, lines[0].words.size)
        assertEquals("Hello world", lines[0].text)
    }

    @Test
    fun parseTtml_commaDecimalTimes() {
        val ttml = """<tt><body><p begin="00:01,500" end="00:03,000">koma desimal</p></body></tt>"""
        val lines = lyrics.parseTtml(ttml)
        assertEquals(1, lines.size)
        assertEquals(1_500L, lines[0].timeMs)
        assertEquals(3_000L, lines[0].endMs)
    }

    @Test
    fun parseTtml_secondsSuffixTimes() {
        val ttml = """<tt><body><p begin="1.5s" end="4s">plain line</p></body></tt>"""
        val lines = lyrics.parseTtml(ttml)
        assertEquals(1, lines.size)
        assertEquals(1_500L, lines[0].timeMs)
        assertEquals(4_000L, lines[0].endMs)
        assertEquals("plain line", lines[0].text)
    }

    // ---------- romanisasi ----------

    @Test
    fun romanize_kanaDigraphAndGemination() {
        // きゃ = kya, っ + と = tto
        val roman = LyricsClient.romanizeIfNonLatin("きゃっと")
        assertEquals("kyatto", roman)
        assertNull(LyricsClient.romanizeIfNonLatin("hello world"))
        assertNull(LyricsClient.romanizeIfNonLatin("halo dunia"))
    }

    // ---------- formatMusicTime (panel) ----------

    @Test
    fun formatMusicTime_hoursAndMinutes() {
        assertEquals("0:00", formatMusicTime(0L))
        assertEquals("3:05", formatMusicTime(185_000L))
        assertEquals("1:02:03", formatMusicTime(3_723_000L))
        assertEquals("0:00", formatMusicTime(-5_000L))
    }

    // ---------- activeLyricIndex ----------

    @Test
    fun activeLyricIndex_binarySearchBoundaries() {
        fun line(ms: Long) = LyricLine(timeMs = ms, text = "x")
        val lines = listOf(line(0L), line(1_000L), line(3_000L), line(3_000L), line(6_000L))
        assertEquals(0, activeLyricIndex(emptyList(), 5_000L))
        assertEquals(0, activeLyricIndex(lines, -100L))
        assertEquals(0, activeLyricIndex(lines, 0L))
        assertEquals(1, activeLyricIndex(lines, 2_999L))
        // Timestamp dobel: yang menang kemunculan terakhir (indexOfLast lama begitu juga).
        assertEquals(3, activeLyricIndex(lines, 3_000L))
        assertEquals(4, activeLyricIndex(lines, 999_999L))
    }

    // ---------- Reorder playlist akun (satu langkah) ----------

    @Test
    fun adjacentPlaylistMove_successorRules() {
        val ids = listOf("a", "b", "c", "d")
        // Naik: c ke posisi 0 -> tepat sebelum a.
        val up = MusicQueueMath.adjacentPlaylistMove(ids, 2, 0)
        assertEquals("c", up?.setVideoId)
        assertEquals("a", up?.beforeSetVideoId)
        // Turun: a ke posisi 2 -> tepat sebelum d (penerus di daftar asal).
        val down = MusicQueueMath.adjacentPlaylistMove(ids, 0, 2)
        assertEquals("a", down?.setVideoId)
        assertEquals("d", down?.beforeSetVideoId)
        // Turun ke paling akhir: tanpa penerus.
        val end = MusicQueueMath.adjacentPlaylistMove(ids, 0, 3)
        assertEquals("a", end?.setVideoId)
        assertNull(end?.beforeSetVideoId)
        // Invalid / no-op / id ganda ditolak.
        assertNull(MusicQueueMath.adjacentPlaylistMove(ids, 1, 1))
        assertNull(MusicQueueMath.adjacentPlaylistMove(ids, -1, 2))
        assertNull(MusicQueueMath.adjacentPlaylistMove(listOf("a", "a", "b"), 0, 2))
        assertNull(MusicQueueMath.adjacentPlaylistMove(listOf("a", "", "b"), 0, 2))
    }

    // ---------- Persistensi store ----------

    @Test
    fun libraryStore_roundTripsSetVideoIdAndOfflineMeta() {
        val dir = Files.createTempDirectory("vaultline-store-test").toFile()
        try {
            val store = MusicLibraryStore(dir)
            val track = MusicTrack(
                videoId = "dQw4w9WgXcQ",
                title = "Judul Lagu",
                artist = "Artis",
                setVideoId = "setVideo123",
            )
            val offlineFile = File(store.offlineDir, "dQw4w9WgXcQ.m4a").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            val snapshot = MusicLibrarySnapshot(
                likedTracks = listOf(track),
                playlists = listOf(MusicPlaylist(id = "pl1", name = "Tes", tracks = listOf(track))),
                offlinePaths = mapOf(track.videoId to offlineFile.absolutePath),
                offlineTrackMetas = mapOf(track.videoId to track),
            )
            runBlocking {
                store.save(snapshot)
                val loaded = store.load()
                assertEquals("setVideo123", loaded.likedTracks.firstOrNull()?.setVideoId)
                assertEquals("setVideo123", loaded.playlists.firstOrNull()?.tracks?.firstOrNull()?.setVideoId)
                assertEquals("Judul Lagu", loaded.offlineTrackMetas[track.videoId]?.title)
                assertEquals(offlineFile.absolutePath, loaded.offlinePaths[track.videoId])
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    // ---------- RadioMode tuner values ----------

    @Test
    fun radioMode_tunerValuesAreStandards() {
        assertEquals("AUTOMIX_SETTING_NORMAL", RadioMode.NORMAL.tunerSettingValue)
        assertEquals("AUTOMIX_SETTING_FAMILIAR", RadioMode.FAMILIAR.tunerSettingValue)
        assertEquals("AUTOMIX_SETTING_DISCOVER", RadioMode.DISCOVER.tunerSettingValue)
        assertEquals("AUTOMIX_SETTING_DEEP_CUTS", RadioMode.DEEP_CUTS.tunerSettingValue)
    }

    // ---------- format bytes ----------

    @Test
    fun formatMusicBytes_scales() {
        assertEquals("0 B", formatMusicBytes(0L))
        assertEquals("512 B", formatMusicBytes(512L))
        assertTrue(formatMusicBytes(2_048L).endsWith("KB"))
        assertTrue(formatMusicBytes(3L * 1024L * 1024L).endsWith("MB"))
    }
}
