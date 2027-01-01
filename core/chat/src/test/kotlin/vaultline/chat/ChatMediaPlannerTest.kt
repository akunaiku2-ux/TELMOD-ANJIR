package vaultline.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Stage 4: planner chunk deterministik (4 KB align, 1 KB precise, <=1 MB). */
class ChatMediaPlannerTest {

    @Test
    fun emptyAndTinyFiles() {
        assertTrue(ChatChunkPlanner.plan(0).isEmpty())
        assertTrue(ChatChunkPlanner.plan(-5).isEmpty())
        val tiny = ChatChunkPlanner.plan(100)
        assertEquals(1, tiny.size)
        assertEquals(100L, tiny.sumOf { it.limit.toLong() })
    }

    @Test
    fun chunksTileExactlyAndNeverCrossOneMib() {
        for (total in listOf(1L, 4095L, 4096L, 4097L, 1_000_000L, ChatChunkPlanner.ONE_MIB, ChatChunkPlanner.ONE_MIB + 1L, 25_000_000L)) {
            val plan = ChatChunkPlanner.plan(total)
            var offset = 0L
            for (chunk in plan) {
                assertEquals(offset, chunk.offset)
                assertFalse(ChatChunkPlanner.crossesOneMibBoundary(chunk.offset, chunk.limit))
                assertTrue(chunk.limit > 0)
                assertTrue(chunk.limit <= ChatChunkPlanner.ONE_MIB)
                offset += chunk.limit
            }
            assertEquals(total, offset)
        }
    }

    @Test
    fun preciseModeUsesOneKbAlignment() {
        val plan = ChatChunkPlanner.plan(10_000L, precise = true)
        assertEquals(10_000L, plan.sumOf { it.limit.toLong() })
        val defaultPlan = ChatChunkPlanner.plan(10_000L)
        assertEquals(1, defaultPlan.size)
        assertEquals(10_000, defaultPlan[0].limit)
    }

    @Test
    fun lanesAndUploadPlan() {
        assertEquals(ChatMediaLane.SMALL, ChatChunkPlanner.laneFor(1024L))
        assertEquals(ChatMediaLane.SMALL, ChatChunkPlanner.laneFor(ChatChunkPlanner.SMALL_LANE_MAX_BYTES - 1L))
        assertEquals(ChatMediaLane.LARGE, ChatChunkPlanner.laneFor(ChatChunkPlanner.SMALL_LANE_MAX_BYTES))
        assertEquals(ChatMediaLane.LARGE, ChatChunkPlanner.laneFor(-1L))

        val small = ChatChunkPlanner.uploadPlan(1_000_000L)
        assertFalse(small.isBig)
        assertEquals(2, small.parts)

        val atThreshold = ChatChunkPlanner.uploadPlan(ChatChunkPlanner.BIG_FILE_THRESHOLD)
        assertFalse(atThreshold.isBig)
        val overThreshold = ChatChunkPlanner.uploadPlan(ChatChunkPlanner.BIG_FILE_THRESHOLD + 1L)
        assertTrue(overThreshold.isBig)

        val zero = ChatChunkPlanner.uploadPlan(0L)
        assertEquals(1, zero.parts)
        assertFalse(zero.isBig)
    }

    @Test
    fun fileKeyHashStableAndSensitive() {
        val a = ChatChunkPlanner.fileKeyHash(42L, 99L)
        val b = ChatChunkPlanner.fileKeyHash(42L, 99L)
        val c = ChatChunkPlanner.fileKeyHash(42L, 100L)
        assertEquals(a, b)
        assertFalse(a == c)
        assertEquals(64, a.length)
    }

    @Test
    fun sha256KnownVector() {
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            ChatChunkPlanner.sha256Hex(ByteArray(0)),
        )
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            ChatChunkPlanner.sha256Hex("abc".toByteArray(Charsets.UTF_8)),
        )
    }
}
