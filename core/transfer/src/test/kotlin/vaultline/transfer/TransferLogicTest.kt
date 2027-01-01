/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.transfer

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.model.JobState

class TransferLogicTest {

    @Test
    fun effectivePartSizeClampsAndIdentityCap() {
        val mib = 1024L * 1024L
        // Di bawah minimum 64 MiB -> naik ke 64 MiB.
        assertEquals(64 * mib, TransferPlanner.effectivePartSizeBytes(1))
        assertEquals(64 * mib, TransferPlanner.effectivePartSizeBytes(63))
        assertEquals(64 * mib, TransferPlanner.effectivePartSizeBytes(64))
        // Nilai tengah apa adanya (di bawah cap identitas 4000 part * 512 KiB = 2.048.000.0\00 byte).
        assertEquals(512 * mib, TransferPlanner.effectivePartSizeBytes(512))
        // Di atas maksimum 1900 MiB -> turun ke 1900 MiB (cap identitas 4000*512KiB lebih besar dari itu).
        assertEquals(1900 * mib, TransferPlanner.effectivePartSizeBytes(5000))
        // Cap identitas mengikat bila preferred besar tapi maxParts kecil.
        assertEquals(100L * TransferPlanner.SLICE_SIZE_BYTES, TransferPlanner.effectivePartSizeBytes(512, identityMaxParts = 100))
    }

    @Test
    fun computePartRangesInclusiveAndExact() {
        assertEquals(emptyList<LongRange>(), TransferPlanner.computePartRanges(0L, 1000L))
        assertEquals(
            listOf(0L..999L, 1000L..1999L, 2000L..2499L),
            TransferPlanner.computePartRanges(2500L, 1000L),
        )
        assertEquals(listOf(0L..999L, 1000L..1999L), TransferPlanner.computePartRanges(2000L, 1000L))
        assertEquals(listOf(0L..0L), TransferPlanner.computePartRanges(1L, 1000L))
        // Rentang tidak tumpang tindih dan menutupi seluruh file.
        val ranges = TransferPlanner.computePartRanges(123456L, 10000L)
        assertEquals(0L, ranges.first().first)
        assertEquals(123455L, ranges.last().last)
        for (i in 1 until ranges.size) {
            assertEquals(ranges[i - 1].last + 1L, ranges[i].first)
        }
        assertEquals(123456L, ranges.sumOf { it.last - it.first + 1L })
    }

    @Test
    fun sliceCountCeiling() {
        val slice = TransferPlanner.SLICE_SIZE_BYTES.toLong()
        assertEquals(1, TransferPlanner.sliceCount(1L))
        assertEquals(1, TransferPlanner.sliceCount(slice))
        assertEquals(2, TransferPlanner.sliceCount(slice + 1L))
        assertEquals(1, TransferPlanner.sliceCount(0L))
        assertEquals(4000, TransferPlanner.sliceCount(4000L * slice))
    }

    @Test
    fun storedNameModes() {
        // Non-random: single part pakai nama asli, multi-part dapat sufiks .part.NNN.
        assertEquals("a.bin", TransferPlanner.storedName("a.bin", partNo = 1, totalParts = 1, randomize = false))
        assertEquals("a.bin.part.002", TransferPlanner.storedName("a.bin", partNo = 2, totalParts = 3, randomize = false))
        assertEquals("a.bin.part.100", TransferPlanner.storedName("a.bin", partNo = 100, totalParts = 120, randomize = false))
        // Random: 32 karakter hex dan (hampir pasti) berbeda antar panggilan.
        val r1 = TransferPlanner.storedName("a.bin", partNo = 1, totalParts = 1, randomize = true)
        val r2 = TransferPlanner.storedName("a.bin", partNo = 1, totalParts = 1, randomize = true)
        assertEquals(32, r1.length)
        assertTrue(r1.all { it in '0'..'9' || it in 'a'..'f' })
        assertFalse(r1 == r2)
    }

    @Test
    fun rolloverRules() {
        assertTrue(TransferPlanner.shouldRolloverChannel(partCountEst = 5, threshold = 5, autoRollover = true))
        assertFalse(TransferPlanner.shouldRolloverChannel(partCountEst = 4, threshold = 5, autoRollover = true))
        assertFalse(TransferPlanner.shouldRolloverChannel(partCountEst = 99, threshold = 5, autoRollover = false))
        assertEquals("Drive-03", TransferPlanner.nextRolloverTitle("Drive", 3))
        assertEquals("Drive-07", TransferPlanner.nextRolloverTitle("Drive", 7))
        assertEquals("Drive-12", TransferPlanner.nextRolloverTitle("Drive", 12))
    }

    @Test
    fun sliceBitmaskBitsAndBounds() {
        val mask = SliceBitmask(10)
        assertFalse(mask.isComplete())
        assertEquals(0, mask.completedCount())
        for (i in listOf(0, 1, 7, 8)) mask.markDone(i)
        assertTrue(mask.isDone(0))
        assertTrue(mask.isDone(1))
        assertFalse(mask.isDone(2))
        assertTrue(mask.isDone(7))
        assertTrue(mask.isDone(8))
        assertFalse(mask.isDone(9))
        assertEquals(4, mask.completedCount())
        // Layout byte: bit LSB-first per byte.
        val bytes = mask.toByteArray()
        assertEquals(0x83.toByte(), bytes[0])
        assertEquals(0x01.toByte(), bytes[1])
        // Di luar rentang: isDone false, markDone no-op.
        assertFalse(mask.isDone(-1))
        assertFalse(mask.isDone(10))
        mask.markDone(10)
        mask.markDone(-5)
        assertEquals(4, mask.completedCount())
        // Backing reconstruction.
        val restored = SliceBitmask(10, bytes)
        assertTrue(restored.isDone(7))
        assertEquals(4, restored.completedCount())
        // Lengkapi semua.
        for (i in 0 until 10) mask.markDone(i)
        assertTrue(mask.isComplete())
        assertEquals(10, mask.completedCount())
    }

    @Test
    fun jobStateMachineMatrix() {
        assertTrue(JobStateMachine.canTransition(JobState.QUEUED, JobState.RUNNING))
        assertTrue(JobStateMachine.canTransition(JobState.QUEUED, JobState.PAUSED))
        assertTrue(JobStateMachine.canTransition(JobState.QUEUED, JobState.FAILED))
        assertTrue(JobStateMachine.canTransition(JobState.QUEUED, JobState.CANCELLED))
        assertFalse(JobStateMachine.canTransition(JobState.QUEUED, JobState.COMPLETED))
        assertFalse(JobStateMachine.canTransition(JobState.QUEUED, JobState.VERIFYING))
        assertTrue(JobStateMachine.canTransition(JobState.RUNNING, JobState.VERIFYING))
        assertTrue(JobStateMachine.canTransition(JobState.RUNNING, JobState.COMPLETED))
        assertTrue(JobStateMachine.canTransition(JobState.PAUSED, JobState.RUNNING))
        assertTrue(JobStateMachine.canTransition(JobState.PAUSED, JobState.QUEUED))
        assertFalse(JobStateMachine.canTransition(JobState.PAUSED, JobState.COMPLETED))
        assertTrue(JobStateMachine.canTransition(JobState.VERIFYING, JobState.COMPLETED))
        assertTrue(JobStateMachine.canTransition(JobState.VERIFYING, JobState.QUEUED))
        assertTrue(JobStateMachine.canTransition(JobState.FAILED, JobState.QUEUED))
        assertFalse(JobStateMachine.canTransition(JobState.FAILED, JobState.RUNNING))
        // Terminal: tidak ada transisi keluar.
        for (to in JobState.values()) {
            assertFalse("COMPLETED -> $to", JobStateMachine.canTransition(JobState.COMPLETED, to))
            assertFalse("CANCELLED -> $to", JobStateMachine.canTransition(JobState.CANCELLED, to))
        }
        assertEquals(JobState.RUNNING, JobStateMachine.requireTransition(JobState.QUEUED, JobState.RUNNING))
        assertThrows(IllegalArgumentException::class.java) {
            JobStateMachine.requireTransition(JobState.QUEUED, JobState.COMPLETED)
        }
    }

    @Test
    fun byteBudgetAcquireReleaseAndExceptionSafety() {
        val budget = ByteBudget(limitBytes = 1024L * 1024L) // 2 permit @512KiB
        val result = runBlocking {
            budget.withReservation(512L * 1024L) { 42 }
        }
        assertEquals(42, result)
        // Exception di dalam blok tetap melepas permit (finally) -> panggilan berikut tidak menggantung.
        assertThrows(IllegalStateException::class.java) {
            runBlocking {
                budget.withReservation(1024L * 1024L) { throw IllegalStateException("boom") }
            }
        }
        val again = runBlocking {
            budget.withReservation(1024L * 1024L) { "ok" }
        }
        assertEquals("ok", again)
        // Request raksasa dicoerce ke total permit, tetap jalan sekuensial.
        val huge = runBlocking {
            budget.withReservation(Long.MAX_VALUE) { "huge" }
        }
        assertEquals("huge", huge)
    }

    @Test
    fun blake3EmptyAndSlicing() {
        // Vektor blake3 resmi untuk input kosong.
        assertEquals(
            "af1349b9f5f9a1a6a0404dea36dcc9499bcb25c9adc112b7cc9a93cae41f3262",
            Blake3Tree.hashEmptyFileHex(),
        )
        assertEquals(32, Blake3Tree.hashSingle("abc".toByteArray()).size)
        // Deterministik.
        val data = "vaultline-transfer".toByteArray()
        assertTrue(Blake3Tree.hashSingle(data).contentEquals(Blake3Tree.hashSingle(data)))
        // Hash dengan offset/length sama dengan hash irisan.
        val sliced = Blake3Tree.hashSingle(data, offset = 5, length = 7)
        val direct = Blake3Tree.hashSingle(data.copyOfRange(5, 12))
        assertTrue(sliced.contentEquals(direct))
        // Input berbeda -> hash berbeda.
        assertFalse(
            Blake3Tree.hashSingle("abc".toByteArray()).contentEquals(Blake3Tree.hashSingle("abd".toByteArray())),
        )
    }

    @Test
    fun blake3PartBlocksAndRoot() {
        assertEquals(0, Blake3Tree.hashPartBlocks(ByteArray(0)).size)
        val part = ByteArray(1000) { (it % 251).toByte() }
        val blocks = Blake3Tree.hashPartBlocks(part)
        // Satu blok 16 MiB belum terlewati -> tepat satu hash 32 byte, sama dengan hashSingle.
        assertEquals(32, blocks.size)
        assertTrue(blocks.contentEquals(Blake3Tree.hashSingle(part)))
        // rootHex atas satu block hash = blake3(blockHash) hex.
        val expectedRoot = Blake3Tree.hashSingle(blocks).joinToString("") { "%02x".format(it) }
        assertEquals(expectedRoot, Blake3Tree.rootHex(listOf(blocks)))
        // rootHex daftar kosong = hash kosong.
        assertEquals(Blake3Tree.hashEmptyFileHex(), Blake3Tree.rootHex(emptyList()))
        assertEquals(64, Blake3Tree.rootHex(listOf(blocks)).length)
    }
}
