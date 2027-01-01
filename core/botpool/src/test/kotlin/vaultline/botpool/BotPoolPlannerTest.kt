/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.botpool

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.model.BotItem
import vaultline.model.BotStatus

class BotPoolPlannerTest {

    private fun bot(
        id: Long,
        status: BotStatus = BotStatus.HEALTHY,
        cooldownUntilMs: Long? = null,
        maxParallel: Int = 4,
    ): BotItem = BotItem(
        botId = id,
        username = "bot$id",
        status = status,
        cooldownUntilMs = cooldownUntilMs,
        rateIntervalMs = 1_000L,
        rateBurst = 2,
        maxParallel = maxParallel,
    )

    @Test
    fun tokenBucketRefillAndCap() {
        var now = 100_000L
        val bucket = TokenBucket(intervalMs = 1_000L, burst = 2) { now }
        assertEquals(2.0, bucket.availableTokens(), 0.0001)
        assertTrue(bucket.tryAcquire())
        assertTrue(bucket.tryAcquire())
        assertFalse(bucket.tryAcquire())
        // Maju 1 interval -> 1 token.
        now += 1_000L
        assertEquals(1.0, bucket.availableTokens(), 0.0001)
        assertTrue(bucket.tryAcquire())
        assertFalse(bucket.tryAcquire())
        // Maju jauh -> capped di burst.
        now += 100_000L
        assertEquals(2.0, bucket.availableTokens(), 0.0001)
    }

    @Test
    fun acquireRejectsOversizedPart() {
        var now = 0L
        val pool = BotPoolScheduler { now }
        val bots = listOf(bot(1))
        assertNull(pool.acquireWorker(bots, pinnedBotId = null, partSizeBytes = BotPoolScheduler.MAX_BOT_PART_BYTES + 1L))
        assertTrue(pool.acquireWorker(bots, pinnedBotId = null, partSizeBytes = BotPoolScheduler.MAX_BOT_PART_BYTES) != null)
    }

    @Test
    fun acquirePinnedHonoredOrRejected() {
        var now = 0L
        val pool = BotPoolScheduler { now }
        val bots = listOf(bot(1), bot(2), bot(3, status = BotStatus.REVOKED))
        assertEquals(2L, pool.acquireWorker(bots, pinnedBotId = 2L, partSizeBytes = 1024L)?.botId)
        assertNull(pool.acquireWorker(bots, pinnedBotId = 3L, partSizeBytes = 1024L))
        assertNull(pool.acquireWorker(bots, pinnedBotId = 99L, partSizeBytes = 1024L))
    }

    @Test
    fun acquireSkipsIneligibleBots() {
        var now = 10_000L
        val pool = BotPoolScheduler { now }
        val bots = listOf(
            bot(1, status = BotStatus.BANNED),
            bot(2, status = BotStatus.DISABLED),
            bot(3, status = BotStatus.COOLDOWN, cooldownUntilMs = now + 60_000L),
            bot(4),
        )
        val picked = pool.acquireWorker(bots, pinnedBotId = null, partSizeBytes = 1024L)
        assertEquals(4L, picked?.botId)
        // Semua tidak eligible -> null.
        val dead = listOf(bot(1, status = BotStatus.REVOKED), bot(2, status = BotStatus.BANNED))
        assertNull(pool.acquireWorker(dead, pinnedBotId = null, partSizeBytes = 1024L))
        assertNull(pool.acquireWorker(emptyList(), pinnedBotId = null, partSizeBytes = 1024L))
    }

    @Test
    fun cooldownElapsedBotEligibleAgain() {
        var now = 10_000L
        val pool = BotPoolScheduler { now }
        val cooling = bot(7, status = BotStatus.COOLDOWN, cooldownUntilMs = now + 5_000L)
        assertFalse(pool.isEligible(cooling, now))
        now += 5_001L
        assertTrue(pool.isEligible(cooling, now))
    }

    @Test
    fun maxParallelGateAndRelease() {
        var now = 0L
        val pool = BotPoolScheduler { now }
        val bots = listOf(bot(1, maxParallel = 1))
        assertTrue(pool.acquireWorker(bots, pinnedBotId = null, partSizeBytes = 1024L) != null)
        // Slot penuh -> tidak ada worker.
        assertNull(pool.acquireWorker(bots, pinnedBotId = null, partSizeBytes = 1024L))
        pool.releaseWorker(1L)
        assertTrue(pool.acquireWorker(bots, pinnedBotId = null, partSizeBytes = 1024L) != null)
        // Release berlebih tidak negatif.
        pool.releaseWorker(1L)
        pool.releaseWorker(1L)
        assertTrue(pool.isEligible(bots.single(), now))
    }

    @Test
    fun cooldownSecondsUntilNextCeil() {
        var now = 100_000L
        val pool = BotPoolScheduler { now }
        assertEquals(0, pool.cooldownSecondsUntilNext(listOf(bot(1), bot(2))))
        assertEquals(30, pool.cooldownSecondsUntilNext(listOf(bot(1, status = BotStatus.COOLDOWN, cooldownUntilMs = now + 30_000L))))
        // Pembulatan ke atas.
        assertEquals(31, pool.cooldownSecondsUntilNext(listOf(bot(1, status = BotStatus.COOLDOWN, cooldownUntilMs = now + 30_500L))))
        // Cooldown lampau -> 0.
        assertEquals(0, pool.cooldownSecondsUntilNext(listOf(bot(1, status = BotStatus.COOLDOWN, cooldownUntilMs = now - 1L))))
        // Yang terdekat menang.
        assertEquals(
            10,
            pool.cooldownSecondsUntilNext(
                listOf(
                    bot(1, status = BotStatus.COOLDOWN, cooldownUntilMs = now + 90_000L),
                    bot(2, status = BotStatus.COOLDOWN, cooldownUntilMs = now + 10_000L),
                ),
            ),
        )
    }

    @Test
    fun companionLimits() {
        assertTrue(BotPoolScheduler.canPromoteAnotherAdmin(49))
        assertFalse(BotPoolScheduler.canPromoteAnotherAdmin(50))
        assertFalse(BotPoolScheduler.shouldWarnAdminLimit(47))
        assertTrue(BotPoolScheduler.shouldWarnAdminLimit(48))
        assertFalse(BotPoolScheduler.shouldSuggestBotLimit(10))
        assertTrue(BotPoolScheduler.shouldSuggestBotLimit(11))
        assertEquals(50, BotPoolScheduler.MAX_CHANNEL_ADMINS)
        assertEquals(2_000L * 1024L * 1024L, BotPoolScheduler.MAX_BOT_PART_BYTES)
    }

    @Test
    fun latencyRecordingDoesNotBreakAcquisition() {
        var now = 0L
        val pool = BotPoolScheduler { now }
        pool.recordLatency(1L, 120L)
        pool.recordLatency(1L, 240L)
        pool.recordLatency(2L, 30L)
        val bots = listOf(bot(1), bot(2))
        val picked = pool.acquireWorker(bots, pinnedBotId = null, partSizeBytes = 1024L)
        assertTrue(picked != null && picked.botId in listOf(1L, 2L))
    }
}
