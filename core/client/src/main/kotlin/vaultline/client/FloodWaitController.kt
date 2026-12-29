/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.client

/**
 * Penahan cooldown FLOOD_WAIT per (owner, methodFamily, dcId) lengkap sama jitter random 1-4 detik biar nggak nyerang server berjamaah.
 * Kalau sisanya <= 5 detik bakal nunggu otomatis; di atas itu langsung dilempar ke atas.
 */

import kotlinx.coroutines.delay
import vaultline.model.EngineError
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

class FloodWaitController(
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    private data class Key(val ownerKey: String, val methodFamily: String, val dcId: Int)
    private val cooldowns = ConcurrentHashMap<Key, Long>()

    fun record(ownerKey: String, methodFamily: String, dcId: Int, waitSeconds: Int) {
        val jitterMs = Random.nextLong(1_000L, 4_001L)
        val until = clockMs() + (waitSeconds.toLong() * 1000L) + jitterMs
        val key = Key(ownerKey, methodFamily, dcId)
        cooldowns.compute(key) { _, prev -> maxOf(prev ?: 0L, until) }
    }

    fun remainingSeconds(ownerKey: String, methodFamily: String, dcId: Int): Int {
        val until = cooldowns[Key(ownerKey, methodFamily, dcId)] ?: return 0
        val diff = until - clockMs()
        if (diff <= 0L) {
            cooldowns.remove(Key(ownerKey, methodFamily, dcId))
            return 0
        }
        return ((diff + 999L) / 1000L).toInt()
    }

    suspend fun awaitOrThrow(ownerKey: String, methodFamily: String, dcId: Int) {
        val rem = remainingSeconds(ownerKey, methodFamily, dcId)
        if (rem <= 0) return
        if (rem <= AUTO_WAIT_THRESHOLD_SECONDS) {
            delay(rem * 1000L)
        } else {
            throw EngineError.FloodWait(rem)
        }
    }

    fun clearAll() = cooldowns.clear()

    companion object {
        const val AUTO_WAIT_THRESHOLD_SECONDS: Int = 5
    }
}
