/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.tl

/**
 * Sanity check singkat buat mastiin TlWriter dan TlReader balikkin int, long, string, sama byte array ber-padding tanpa sisa byte nyangkut.
 */

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class TlRoundTripTest {
    @Test
    fun `writer and reader round trip primitives and padded byte strings`() {
        val sample = byteArrayOf(10, 20, 30, 40, 50)
        val encoded = TlWriter().apply {
            writeInt(TL_LAYER)
            writeLong(0x0102030405060708L)
            writeString("vaultline")
            writeBytes(sample)
        }.toByteArray()

        val reader = TlReader(encoded)
        assertEquals(TL_LAYER, reader.readInt())
        assertEquals(0x0102030405060708L, reader.readLong())
        assertEquals("vaultline", reader.readString())
        assertArrayEquals(sample, reader.readBytes())
        assertEquals(0, reader.remaining)
    }
}
