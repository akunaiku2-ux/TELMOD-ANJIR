/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Unit test regresi buat audit kelima (UI pemutaran & lirik): kunci item antrean
 * harus stabil melewati reorder agar komposisi item yang sedang di-drag tidak
 * dibuang di tengah gesture, dan kemunculan videoId yang sama tetap terbedakan.
 */

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Robolectric 4.16.1 maks SDK 36; app targetSdk 37 bikin init gagal total
class AuditFifthPassTest {

    private fun track(id: String) = MusicTrack(videoId = id, title = "T-$id", artist = "A-$id")

    @Test
    fun queueItemKeys_stableAcrossMoveOfUniqueTracks() {
        val queue = listOf(track("a"), track("b"), track("c"), track("d"))
        val keys1 = queueItemKeys(queue)
        // Simulasikan moveQueueItem(0, 2): a berpindah 0 -> 2.
        val moved = queue.toMutableList().apply { add(2, removeAt(0)) }
        val keys2 = queueItemKeys(moved)
        // Kunci lagu yang dipindah harus sama sebelum-sesudah (komposisi bertahan saat drag),
        // dan himpunan kunci identik.
        assertEquals(keys1[0], keys2[2])
        assertEquals(keys1.toSet(), keys2.toSet())
        assertEquals(listOf("b#0", "c#0", "a#0", "d#0"), keys2)
    }

    @Test
    fun queueItemKeys_duplicatesGetDistinctKeysAndAppendKeepsExisting() {
        val queue = listOf(track("a"), track("a"), track("b"))
        val keys = queueItemKeys(queue)
        assertEquals(listOf("a#0", "a#1", "b#0"), keys)
        assertEquals(3, keys.toSet().size)
        // Menambah lagu di akhir tidak mengubah kunci yang sudah ada.
        val extended = queueItemKeys(queue + track("c"))
        assertEquals(keys, extended.subList(0, 3))
        assertTrue(extended[3] == "c#0")
    }

    @Test
    fun queueItemKeys_emptyAndSingleRemoval() {
        assertEquals(emptyList<String>(), queueItemKeys(emptyList()))
        // Menghapus kemunculan pertama videoId duplikat: yang tersisa ber-rank ulang ke #0.
        assertEquals(listOf("a#0"), queueItemKeys(listOf(track("a"))))
    }
}
