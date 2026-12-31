/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Unit test buat permutasi shuffle persisten MusicQueueMath: jangkar harus selalu lagu yang
 * lagi jalan, next/previous harus bisa bolak-balik ngikutin urutan yang sama tanpa ngacak ulang.
 */

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Robolectric 4.16.1 maks SDK 36; app targetSdk 37 bikin init gagal total
class MusicQueueMathTest {

    @Test
    fun generateOrder_anchorsCurrentAndIsPermutation() {
        val order = MusicQueueMath.generateOrder(10, 4, Random(42))
        assertEquals(10, order.size)
        assertEquals(4, order.first())
        assertEquals((0 until 10).toSet(), order.toSet())
        assertTrue(MusicQueueMath.isValidOrder(order, 10, 4))
    }

    @Test
    fun generateOrder_emptyAndSingle() {
        assertEquals(emptyList<Int>(), MusicQueueMath.generateOrder(0, 0, Random(1)))
        assertEquals(listOf(0), MusicQueueMath.generateOrder(1, 0, Random(1)))
    }

    @Test
    fun nextAndPrevious_roundTrip() {
        val order = MusicQueueMath.generateOrder(6, 2, Random(7))
        val next = MusicQueueMath.nextInOrder(order, order[0], repeatAll = false)
        assertEquals(order[1], next)
        val backAgain = MusicQueueMath.previousInOrder(order, next!!, repeatAll = false)
        assertEquals(order[0], backAgain)
    }

    @Test
    fun nextAtEnd_noRepeatReturnsNull_repeatAllWraps() {
        val order = listOf(2, 0, 1)
        assertNull(MusicQueueMath.nextInOrder(order, 1, repeatAll = false))
        assertEquals(2, MusicQueueMath.nextInOrder(order, 1, repeatAll = true))
        assertNull(MusicQueueMath.previousInOrder(order, 2, repeatAll = false))
        assertEquals(1, MusicQueueMath.previousInOrder(order, 2, repeatAll = true))
    }

    @Test
    fun isValidOrder_rejectsStaleSizeAndDuplicates() {
        assertTrue(!MusicQueueMath.isValidOrder(listOf(0, 1), 3, 0))
        assertTrue(!MusicQueueMath.isValidOrder(listOf(0, 0, 1), 3, 0))
        assertTrue(!MusicQueueMath.isValidOrder(listOf(0, 1, 9), 3, 0))
        assertTrue(!MusicQueueMath.isValidOrder(listOf(0, 1, 2), 3, 5))
        assertTrue(MusicQueueMath.isValidOrder(listOf(1, 0, 2), 3, 0))
    }
}
