/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.stream

/**
 * Tes kecil buat nutup celah DNS rebinding di header Host LoopbackRangeServer, biar domain macem localhost.evil.com langsung ditolak 403.
 */

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoopbackHostHeaderTest {
    @Test
    fun `allows only exact loopback hosts with optional valid port`() {
        assertTrue(LoopbackRangeServer.isAllowedLoopbackHostHeader("127.0.0.1"))
        assertTrue(LoopbackRangeServer.isAllowedLoopbackHostHeader("127.0.0.1:41234"))
        assertTrue(LoopbackRangeServer.isAllowedLoopbackHostHeader("localhost"))
        assertTrue(LoopbackRangeServer.isAllowedLoopbackHostHeader("LOCALHOST:8080"))
        assertTrue(LoopbackRangeServer.isAllowedLoopbackHostHeader("[::1]"))
        assertTrue(LoopbackRangeServer.isAllowedLoopbackHostHeader("[::1]:8080"))

        assertFalse(LoopbackRangeServer.isAllowedLoopbackHostHeader(""))
        assertFalse(LoopbackRangeServer.isAllowedLoopbackHostHeader("localhost.evil.com"))
        assertFalse(LoopbackRangeServer.isAllowedLoopbackHostHeader("localhost.evil.com:8080"))
        assertFalse(LoopbackRangeServer.isAllowedLoopbackHostHeader("127.0.0.1.evil.com"))
        assertFalse(LoopbackRangeServer.isAllowedLoopbackHostHeader("localhost:abc"))
        assertFalse(LoopbackRangeServer.isAllowedLoopbackHostHeader("localhost:0"))
        assertFalse(LoopbackRangeServer.isAllowedLoopbackHostHeader("localhost:65536"))
        assertFalse(LoopbackRangeServer.isAllowedLoopbackHostHeader("localhost:080"))
        assertFalse(LoopbackRangeServer.isAllowedLoopbackHostHeader("[::1]evil"))
        assertFalse(LoopbackRangeServer.isAllowedLoopbackHostHeader("127.0.0.1:80:90"))
    }
}
