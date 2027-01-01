/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.client

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import vaultline.mtproto.AuthKeyRecord
import vaultline.tl.TgDcConfig
import vaultline.tl.TgDcOption

class CdnEndpointTest {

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

    private fun opt(
        id: Int,
        ip: String,
        cdn: Boolean = false,
        mediaOnly: Boolean = false,
    ) = TgDcOption(id = id, ipAddress = ip, port = 443, ipv6 = false, mediaOnly = mediaOnly, cdn = cdn)

    @Test
    fun cdnEndpointsLearnedSeparatelyFromRegularAndMedia() {
        val pool = pool()
        pool.updateLearnedEndpoints(
            TgDcConfig(
                testMode = false,
                thisDc = 5,
                dcOptions = listOf(
                    opt(2, "10.0.0.2"),
                    opt(2, "10.0.9.2", cdn = true),
                    opt(2, "10.0.8.2", mediaOnly = true),
                    opt(4, "10.0.9.4", cdn = true),
                ),
            ),
        )
        assertEquals("10.0.9.2", pool.cdnEndpointFor(2)?.host)
        assertEquals("10.0.9.4", pool.cdnEndpointFor(4)?.host)
        assertEquals("10.0.0.2", pool.endpointFor(2).host)
        assertEquals("10.0.8.2", pool.mediaEndpointFor(2)?.host)
        assertNull(pool.cdnEndpointFor(3))
    }
}
