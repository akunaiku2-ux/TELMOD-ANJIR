/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.botpool

/**
 * Ngatur antrean bot pekerja pake TokenBucket sama skor gabungan (in-flight, EWMA latency, sisa token) biar beban upload/download rata.
 * Sekaligus jaga batas keras 50 admin channel Telegram dan limit 2 GB per part bot.
 */

import vaultline.model.BotItem
import vaultline.model.BotPreset
import vaultline.model.BotStatus
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

class TokenBucket(
    @Volatile var intervalMs: Long,
    @Volatile var burst: Int,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    private var tokens: Double = burst.toDouble()
    private var lastRefillMs: Long = clockMs()

    @Synchronized
    fun availableTokens(): Double {
        refill()
        return tokens
    }

    @Synchronized
    fun tryAcquire(): Boolean {
        refill()
        return if (tokens >= 1.0) {
            tokens -= 1.0
            true
        } else {
            false
        }
    }

    private fun refill() {
        val now = clockMs()
        val elapsed = (now - lastRefillMs).coerceAtLeast(0L)
        if (elapsed <= 0L) return
        val ratePerMs = 1.0 / intervalMs.coerceAtLeast(1L).toDouble()
        tokens = (tokens + elapsed * ratePerMs).coerceAtMost(burst.toDouble())
        lastRefillMs = now
    }
}

class BotPoolScheduler(
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    private val buckets = ConcurrentHashMap<Long, TokenBucket>()
    private val inFlight = ConcurrentHashMap<Long, Int>()
    private val ewmaLatencyMs = ConcurrentHashMap<Long, Double>()

    fun recordLatency(botId: Long, latencyMs: Long) {
        ewmaLatencyMs.compute(botId) { _, prev ->
            if (prev == null) latencyMs.toDouble() else prev * 0.7 + latencyMs * 0.3
        }
    }

    fun acquireWorker(
        bots: List<BotItem>,
        pinnedBotId: Long?,
        partSizeBytes: Long,
    ): BotItem? {
        if (partSizeBytes > MAX_BOT_PART_BYTES) return null
        val now = clockMs()
        if (pinnedBotId != null) {
            val pinned = bots.firstOrNull { it.botId == pinnedBotId } ?: return null
            if (!isEligible(pinned, now)) return null
            inFlight.compute(pinned.botId) { _, c -> (c ?: 0) + 1 }
            return pinned
        }
        val candidates = bots.filter { isEligible(it, now) }
        if (candidates.isEmpty()) return null
        val chosen = candidates.minByOrNull { bot ->
            val bucket = buckets.computeIfAbsent(bot.botId) {
                TokenBucket(bot.rateIntervalMs, bot.rateBurst, clockMs)
            }
            bucket.intervalMs = bot.rateIntervalMs
            bucket.burst = bot.rateBurst
            val flight = inFlight[bot.botId] ?: 0
            val latency = ewmaLatencyMs[bot.botId] ?: 200.0
            val tok = bucket.availableTokens()
            (flight * 10.0) + (latency / 100.0) - (tok * 2.0) + Random.nextDouble(0.0, 0.5)
        } ?: return null
        inFlight.compute(chosen.botId) { _, c -> (c ?: 0) + 1 }
        return chosen
    }

    fun releaseWorker(botId: Long) {
        inFlight.computeIfPresent(botId) { _, c -> (c - 1).coerceAtLeast(0) }
    }

    fun isEligible(bot: BotItem, nowMs: Long = clockMs()): Boolean {
        if (bot.status == BotStatus.REVOKED || bot.status == BotStatus.BANNED || bot.status == BotStatus.DISABLED) {
            return false
        }
        if (bot.status == BotStatus.COOLDOWN) {
            val until = bot.cooldownUntilMs ?: 0L
            if (until > nowMs) return false
        }
        val flight = inFlight[bot.botId] ?: 0
        return flight < bot.maxParallel
    }

    fun cooldownSecondsUntilNext(bots: List<BotItem>): Int {
        val now = clockMs()
        val earliest = bots
            .filter { it.status == BotStatus.COOLDOWN && (it.cooldownUntilMs ?: 0L) > now }
            .minOfOrNull { it.cooldownUntilMs ?: Long.MAX_VALUE }
            ?: return 0
        return (((earliest - now) + 999L) / 1000L).toInt().coerceAtLeast(1)
    }

    fun applyPreset(preset: BotPreset, bots: List<BotItem>) {
        for (bot in bots) {
            buckets[bot.botId]?.let {
                it.intervalMs = preset.rateIntervalMs
                it.burst = preset.rateBurst
            }
        }
    }

    companion object {
        const val MAX_BOT_PART_BYTES: Long = 2_000L * 1024L * 1024L
        const val MAX_CHANNEL_ADMINS: Int = 50
        const val ADMIN_WARNING_THRESHOLD: Int = 48
        const val SOFT_BOT_COUNT_LIMIT: Int = 10

        fun canPromoteAnotherAdmin(currentAdminCount: Int): Boolean = currentAdminCount < MAX_CHANNEL_ADMINS
        fun shouldWarnAdminLimit(currentAdminCount: Int): Boolean = currentAdminCount >= ADMIN_WARNING_THRESHOLD
        fun shouldSuggestBotLimit(healthyBotCount: Int): Boolean = healthyBotCount > SOFT_BOT_COUNT_LIMIT
    }
}
