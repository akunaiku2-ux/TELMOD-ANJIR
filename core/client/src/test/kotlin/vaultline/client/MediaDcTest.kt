/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.client

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.mtproto.AuthKeyRecord
import vaultline.tl.TgDcConfig
import vaultline.tl.TgDcOption

class MediaDcTest {

    private object NoopSessionStore : SessionStore {
        override suspend fun load(
            ownerKind: String,
            ownerId: Long,
            dcId: Int,
            isTestDc: Boolean,
        ): AuthKeyRecord? = null

        override suspend fun save(
            ownerKind: String,
            ownerId: Long,
            dcId: Int,
            record: AuthKeyRecord,
            isTestDc: Boolean,
        ) = Unit

        override suspend fun updateSalt(
            ownerKind: String,
            ownerId: Long,
            dcId: Int,
            salt: Long,
            isTestDc: Boolean,
        ) = Unit
    }

    private fun pool() = MtprotoClientPool(
        apiIdProvider = { 12345 },
        useTestDcProvider = { false },
        writeGateStateProvider = { ScopedWriteGateState(driveLocked = false) },
        sessionStore = NoopSessionStore,
        proxyProvider = { null },
        scope = CoroutineScope(SupervisorJob()),
    )

    private fun opt(id: Int, ip: String, mediaOnly: Boolean = false) =
        TgDcOption(id = id, ipAddress = ip, port = 443, ipv6 = false, mediaOnly = mediaOnly, cdn = false)

    @Test
    fun idlePredicateBoundaries() {
        val now = 1_000_000L
        assertTrue(MtprotoClientPool.isIdleExpired(now - 120_000L, now))
        assertTrue(MtprotoClientPool.isIdleExpired(now - 120_001L, now))
        assertFalse(MtprotoClientPool.isIdleExpired(now - 119_999L, now))
        assertFalse(MtprotoClientPool.isIdleExpired(now, now))
        // Clock skew (activity timestamp in the future) must never expire.
        assertFalse(MtprotoClientPool.isIdleExpired(now + 5_000L, now))
        assertEquals(120_000L, MtprotoClientPool.LANE_IDLE_CLOSE_MS)
    }

    @Test
    fun mediaConnectionUsesMediaOnlyEndpointAndFlag() {
        val pool = pool()
        pool.updateLearnedEndpoints(
            TgDcConfig(
                testMode = false,
                thisDc = 5,
                dcOptions = listOf(
                    opt(2, "10.0.0.2"),
                    opt(2, "10.0.8.2", mediaOnly = true),
                ),
            ),
        )

        val media = pool.connection(ownerKind = "user", ownerId = 1L, dcId = 2, lane = "dl", media = true)
        assertEquals("10.0.8.2", media.dcEndpoint.host)
        assertTrue(media.isMediaDc)
        assertEquals("dl", media.laneTag)

        val regular = pool.connection(ownerKind = "user", ownerId = 1L, dcId = 2, lane = "dl", media = false)
        assertEquals("10.0.0.2", regular.dcEndpoint.host)
        assertFalse(regular.isMediaDc)
    }

    @Test
    fun mediaConnectionFallsBackToRegularWhenNoMediaEndpointLearned() {
        val pool = pool()
        val conn = pool.connection(ownerKind = "user", ownerId = 1L, dcId = 3, lane = "up", media = true)
        assertEquals(3, conn.dcEndpoint.id)
        assertFalse(conn.isMediaDc)
        assertEquals("up", conn.laneTag)
    }
}
