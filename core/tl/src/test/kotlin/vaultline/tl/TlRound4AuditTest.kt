/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.tl

/**
 * Tes regresi ronde 4 buat TlReader: mastiin encoding byte 0xFE yang nggak kanonikal (< 254)
 * dan jumlah elemen readBareVector yang ngawur langsung ditolak sebelum bikin alokasi gede.
 */

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TlRound4AuditTest {
    @Test(expected = TlException.LengthOutOfRange::class)
    fun `readBytes rejects non-canonical 0xFE length below 254`() {
        val raw = byteArrayOf(
            0xFE.toByte(),
            10, 0, 0,
            1, 2, 3, 4, 5, 6, 7, 8, 9, 10,
            0, 0,
        )
        TlReader(raw).readBytes()
    }

    @Test
    fun `readBytes accepts canonical 0xFE length of 254`() {
        val payload = ByteArray(254) { (it and 0xFF).toByte() }
        val encoded = TlWriter(264).apply { writeBytes(payload) }.toByteArray()
        assertEquals(0xFE.toByte(), encoded[0])
        assertArrayEquals(payload, TlReader(encoded).readBytes())
    }

    @Test
    fun `readBareVector rejects count whose byte size overflows remaining buffer`() {
        // Claim 0x40000001 elements so naive Int multiplication (count * 4) would overflow to 4.
        val raw = TlWriter(16).apply {
            writeInt(0x40000001)
            writeInt(1)
            writeInt(2)
        }.toByteArray()
        val err = runCatching {
            TlReader(raw).readBareVector { it.readInt() }
        }.exceptionOrNull()
        assertTrue("Expected LengthOutOfRange, got $err", err is TlException.LengthOutOfRange)
    }
}
