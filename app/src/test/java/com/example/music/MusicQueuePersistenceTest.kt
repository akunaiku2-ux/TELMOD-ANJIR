/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Unit test buat persistensi antrean lintas process-death (music_queue.json):
 * round-trip save/load harus mempertahankan daftar lagu, indeks, mode shuffle/repeat,
 * dan posisi; file utama korup harus jatuh ke salinan .bak, bukan mengosongkan antrean;
 * indeks liar di file harus dijepit ke rentang valid.
 */

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Robolectric maks SDK 36; app targetSdk 37 bikin init gagal total
class MusicQueuePersistenceTest {

    private fun track(id: String, title: String = "Title $id") = MusicTrack(
        videoId = id,
        title = title,
        artist = "Artist $id",
        album = "Album $id",
        durationMs = 180_000L,
        thumbnailUrl = "https://example.invalid/$id.jpg",
    )

    private fun snapshot() = MusicQueueSnapshot(
        queue = listOf(track("aaa"), track("bbb"), track("ccc")),
        index = 1,
        shuffleEnabled = true,
        repeatMode = RepeatMode.ALL,
        positionMs = 42_500L,
    )

    @Test
    fun roundTripPreservesQueueAndModes() = runBlocking {
        val dir = Files.createTempDirectory("music-queue-test").toFile()
        val store = MusicLibraryStore(dir)

        store.saveQueueSnapshot(snapshot())
        val loaded = store.loadQueueSnapshot()

        assertEquals(listOf("aaa", "bbb", "ccc"), loaded?.queue?.map { it.videoId })
        assertEquals("Title bbb", loaded?.queue?.get(1)?.title)
        assertEquals(1, loaded?.index)
        assertEquals(true, loaded?.shuffleEnabled)
        assertEquals(RepeatMode.ALL, loaded?.repeatMode)
        assertEquals(42_500L, loaded?.positionMs)
        assertTrue(File(dir, "music_queue.json").exists())
    }

    @Test
    fun loadWithoutFileReturnsNull() = runBlocking {
        val dir = Files.createTempDirectory("music-queue-empty").toFile()
        val store = MusicLibraryStore(dir)

        assertNull(store.loadQueueSnapshot())
    }

    @Test
    fun corruptMainFileFallsBackToBackup() = runBlocking {
        val dir = Files.createTempDirectory("music-queue-bak").toFile()
        val store = MusicLibraryStore(dir)
        val first = snapshot()
        val second = snapshot().copy(queue = listOf(track("zzz")), index = 0)

        store.saveQueueSnapshot(first)
        store.saveQueueSnapshot(second) // file utama = second, .bak = first
        File(dir, "music_queue.json").writeText("bukan json sama sekali")

        val loaded = store.loadQueueSnapshot()
        assertEquals(listOf("aaa", "bbb", "ccc"), loaded?.queue?.map { it.videoId })
        assertEquals(1, loaded?.index)
    }

    @Test
    fun wildIndexIsClampedOnSaveAndLoad() = runBlocking {
        val dir = Files.createTempDirectory("music-queue-index").toFile()
        val store = MusicLibraryStore(dir)

        store.saveQueueSnapshot(snapshot().copy(index = 99))
        val loaded = store.loadQueueSnapshot()

        assertEquals(2, loaded?.index)
    }
}
