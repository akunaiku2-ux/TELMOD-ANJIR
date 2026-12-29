/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 */
package vaultline.engine

/**
 * Unit test kecil buat mastiin ProxyFailoverPolicy muter proxy secara deterministik dan TransferConcurrencyPolicy nge-clamp nilai uploadThreads plus bufferBudgetMib sesuai batas aman.
 */

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import vaultline.model.ProxyItem
import vaultline.model.ProxyKind

class GapAuditFixesTest {
    @Test
    fun proxyFailoverSelectsNextDeterministicallyAndWraps() {
        assertNull(ProxyFailoverPolicy.selectNext(emptyList()))
        val single = ProxyItem("p1", "One", ProxyKind.SOCKS5, "127.0.0.1", 1080, isActive = true)
        assertNull(ProxyFailoverPolicy.selectNext(listOf(single)))

        val p1 = ProxyItem("p1", "One", ProxyKind.SOCKS5, "127.0.0.1", 1080, isActive = false)
        val p2 = ProxyItem("p2", "Two", ProxyKind.HTTP, "127.0.0.1", 8080, isActive = true)
        val p3 = ProxyItem("p3", "Three", ProxyKind.MTPROTO, "127.0.0.1", 443, isActive = false)
        assertEquals("p3", ProxyFailoverPolicy.selectNext(listOf(p3, p1, p2))?.id)

        val wrappedList = listOf(p1, p2.copy(isActive = false), p3.copy(isActive = true))
        assertEquals("p1", ProxyFailoverPolicy.selectNext(wrappedList)?.id)
    }

    @Test
    fun transferConcurrencyPolicyClampsBounds() {
        assertEquals(1, TransferConcurrencyPolicy.clampUploadThreads(0))
        assertEquals(8, TransferConcurrencyPolicy.clampUploadThreads(8))
        assertEquals(16, TransferConcurrencyPolicy.clampUploadThreads(64))

        assertEquals(16L * 1024L * 1024L, TransferConcurrencyPolicy.clampBufferBudgetBytes(2))
        assertEquals(64L * 1024L * 1024L, TransferConcurrencyPolicy.clampBufferBudgetBytes(64))
        assertEquals(256L * 1024L * 1024L, TransferConcurrencyPolicy.clampBufferBudgetBytes(2048))
    }
}
