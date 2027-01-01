/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.tl

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TlRuntimeTest {

    @Test
    fun intLongDoubleRoundtrip() {
        val w = TlWriter(64)
        w.writeInt(0); w.writeInt(-1); w.writeInt(Int.MIN_VALUE); w.writeInt(0x12345678)
        w.writeLong(0L); w.writeLong(-1L); w.writeLong(Long.MAX_VALUE); w.writeLong(0x0102030405060708L)
        w.writeDouble(3.14159); w.writeDouble(-0.0); w.writeDouble(Double.NaN)
        val r = TlReader(w.toByteArray())
        assertEquals(0, r.readInt()); assertEquals(-1, r.readInt())
        assertEquals(Int.MIN_VALUE, r.readInt()); assertEquals(0x12345678, r.readInt())
        assertEquals(0L, r.readLong()); assertEquals(-1L, r.readLong())
        assertEquals(Long.MAX_VALUE, r.readLong()); assertEquals(0x0102030405060708L, r.readLong())
        assertEquals(3.14159, r.readDouble(), 0.0)
        assertEquals((-0.0).toBits(), r.readDouble().toBits())
        assertTrue(r.readDouble().isNaN())
        r.ensureConsumed()
    }

    @Test
    fun bytesLengthBoundariesRoundtrip() {
        for (len in listOf(0, 1, 3, 4, 252, 253, 254, 255, 300, 1024)) {
            val payload = ByteArray(len) { (it * 31 + 7).toByte() }
            val w = TlWriter(64); w.writeBytes(payload)
            val encoded = w.toByteArray()
            val expectedTotal = if (len <= 253) (1 + len + 3) / 4 * 4 else (4 + len + 3) / 4 * 4
            assertEquals("len=$len", expectedTotal, encoded.size)
            assertArrayEquals("len=$len", payload, TlReader(encoded).readBytes())
        }
    }

    @Test
    fun bytes253UsesSingleByteHeader254UsesLongForm() {
        val shortW = TlWriter(8); shortW.writeBytes(ByteArray(253))
        assertEquals(253, shortW.toByteArray()[0].toInt() and 0xFF)
        val longW = TlWriter(8); longW.writeBytes(ByteArray(254))
        assertEquals(254, longW.toByteArray()[0].toInt() and 0xFF)
    }

    @Test
    fun readBytesRejectsTruncatedAndNonCanonical() {
        // Deklarasi panjang 10 tapi data hanya 4 byte.
        val truncated = byteArrayOf(10, 1, 2, 3, 4)
        assertThrows(TlException::class.java) { TlReader(truncated).readBytes() }
        // Bentuk panjang 0xFE dengan panjang < 254 tidak kanonik.
        val nonCanonical = TlWriter(128)
        nonCanonical.writeInt(0xFE or (100 shl 8))
        nonCanonical.writeRaw(ByteArray(100))
        assertThrows(TlException.LengthOutOfRange::class.java) { TlReader(nonCanonical.toByteArray()).readBytes() }
        // Byte pertama 0xFF tidak valid di TL.
        assertThrows(TlException::class.java) { TlReader(byteArrayOf(0xFF.toByte(), 1, 2, 3)).readBytes() }
    }

    @Test
    fun stringUtf8RoundtripMultibyte() {
        val s = "héllo 🌍 ünïcodé — テスト"
        val w = TlWriter(64); w.writeString(s)
        assertEquals(s, TlReader(w.toByteArray()).readString())
    }

    @Test
    fun vectorBoxedAndBareRoundtrip() {
        val w = TlWriter(64)
        w.writeVector(listOf(1, 2, 3)) { wr, v -> wr.writeInt(v) }
        w.writeBareVector(listOf(10L, -5L)) { wr, v -> wr.writeLong(v) }
        val r = TlReader(w.toByteArray())
        assertEquals(listOf(1, 2, 3), r.readVector { it.readInt() })
        assertEquals(listOf(10L, -5L), r.readBareVector { it.readLong() })
        r.ensureConsumed()
    }

    @Test
    fun vectorGuardsRejectBadCtorAndHugeCount() {
        val bad = TlWriter(16); bad.writeInt(0x12345678); bad.writeInt(1)
        assertThrows(TlException.UnknownConstructor::class.java) {
            TlReader(bad.toByteArray()).readVector { it.readInt() }
        }
        val huge = TlWriter(16); huge.writeInt(1_000_000)
        assertThrows(TlException.LengthOutOfRange::class.java) {
            TlReader(huge.toByteArray()).readBareVector { it.readLong() }
        }
        val negative = TlWriter(16); negative.writeInt(-3)
        assertThrows(TlException.LengthOutOfRange::class.java) {
            TlReader(negative.toByteArray()).readBareVector { it.readLong() }
        }
    }

    @Test
    fun depthGuardRejectsDeeplyNestedVectors() {
        // 70 level bare-vector bersarang -> DepthExceeded pada level 65.
        val w = TlWriter(512)
        repeat(70) { w.writeInt(1) }
        w.writeInt(42)
        val bytes = w.toByteArray()
        fun readNested(r: TlReader, depth: Int): Int =
            if (depth == 0) r.readInt() else r.readBareVector { readNested(it, depth - 1) }[0]
        assertThrows(TlException.DepthExceeded::class.java) { readNested(TlReader(bytes), 70) }
    }

    @Test
    fun shallowNestingWithinLimitParses() {
        val w = TlWriter(256)
        repeat(10) { w.writeInt(1) }
        w.writeInt(7)
        fun readNested(r: TlReader, depth: Int): Int =
            if (depth == 0) r.readInt() else r.readBareVector { readNested(it, depth - 1) }[0]
        assertEquals(7, readNested(TlReader(w.toByteArray()), 10))
    }

    @Test
    fun boolDecodingAndUnknownReject() {
        val w = TlWriter(16); w.writeBool(true); w.writeBool(false)
        val r = TlReader(w.toByteArray())
        assertTrue(r.readBool()); assertEquals(false, r.readBool())
        val bad = TlWriter(8); bad.writeInt(0x11111111)
        assertThrows(TlException.UnknownConstructor::class.java) { TlReader(bad.toByteArray()).readBool() }
    }

    @Test
    fun peekAndEnsureConsumed() {
        val w = TlWriter(16); w.writeInt(0x0BADF00D.toInt()); w.writeInt(5)
        val r = TlReader(w.toByteArray())
        assertEquals(0x0BADF00D.toInt(), r.peekInt())
        assertEquals(0x0BADF00D.toInt(), r.peekInt())
        assertThrows(TlException.TrailingBytes::class.java) { r.ensureConsumed() }
        r.readInt(); r.readInt(); r.ensureConsumed()
    }

    @Test
    fun writerGrowsForLargePayload() {
        val payload = ByteArray(100_000) { (it % 251).toByte() }
        val w = TlWriter(32); w.writeBytes(payload); w.writeBytes(payload)
        val r = TlReader(w.toByteArray())
        assertArrayEquals(payload, r.readBytes())
        assertArrayEquals(payload, r.readBytes())
    }

    @Test
    fun int128AndInt256Raw() {
        val a = ByteArray(16) { it.toByte() }
        val b = ByteArray(32) { (255 - it).toByte() }
        val w = TlWriter(64); w.writeInt128(a); w.writeInt256(b)
        val r = TlReader(w.toByteArray())
        assertArrayEquals(a, r.readInt128()); assertArrayEquals(b, r.readInt256())
    }

    @Test
    fun eofThrowsUnexpectedEof() {
        assertThrows(TlException.UnexpectedEof::class.java) { TlReader(byteArrayOf(1, 2)).readInt() }
        assertThrows(TlException.UnexpectedEof::class.java) { TlReader(ByteArray(0)).readLong() }
    }

    @Test
    fun readStringStrictAcceptsValidUtf8() {
        val w = TlWriter(64); w.writeString("h\u00E9llo\u2192hash")
        assertEquals("h\u00E9llo\u2192hash", TlReader(w.toByteArray()).readStringStrict())
    }

    @Test
    fun readStringStrictRejectsInvalidUtf8ButLossyReadTolerates() {
        val w = TlWriter(64); w.writeBytes(byteArrayOf(0x61, 0xFF.toByte(), 0x62))
        assertThrows(TlException.InvalidUtf8::class.java) { TlReader(w.toByteArray()).readStringStrict() }
        assertEquals("a\uFFFDb", TlReader(w.toByteArray()).readString())
    }
}
