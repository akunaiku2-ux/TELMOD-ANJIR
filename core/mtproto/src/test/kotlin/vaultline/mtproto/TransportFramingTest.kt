/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.mtproto

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class TransportFramingTest {

    private class SeqRandom(seed: Int) : SecureRandom() {
        private var state = seed
        override fun nextBytes(bytes: ByteArray) {
            for (i in bytes.indices) {
                state = (state * 1103515245 + 12345) and 0x7fffffff
                bytes[i] = (state ushr 8).toByte()
            }
        }
    }

    private fun leInt(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or ((b[off + 3].toInt() and 0xFF) shl 24)

    private fun abridgedFrame(payload: ByteArray): ByteArray {
        val words = payload.size / 4
        return if (words < 127) {
            byteArrayOf(words.toByte()) + payload
        } else {
            byteArrayOf(
                0x7f.toByte(),
                (words and 0xFF).toByte(),
                ((words ushr 8) and 0xFF).toByte(),
                ((words ushr 16) and 0xFF).toByte(),
            ) + payload
        }
    }

    // Mirror sisi server: enkripsi frame dengan kunci turun dari header client
    // (persis cara server membaca rxKey client), termasuk varian MTProxy secret.
    private fun mirrorEncrypt(header: ByteArray, secret16: ByteArray?, framedPlain: ByteArray): ByteArray {
        val rev = header.copyOfRange(8, 56).reversedArray()
        var key = rev.copyOfRange(0, 32)
        val iv = rev.copyOfRange(32, 48)
        if (secret16 != null) key = MtprotoCrypto.sha256(key, secret16)
        val cipher = Cipher.getInstance("AES/CTR/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        return cipher.doFinal(framedPlain)
    }


    // Mirror sisi server untuk ekor header client: 8 byte terakhir header
    // (tag protokol + dcId) terenkripsi AES-CTR mulai offset 56 dengan
    // kunci/iv dari byte 8..56 (persis generate_keys Gramers/TDLib).
    private fun decryptHeaderTail(header: ByteArray, secret16: ByteArray?): ByteArray {
        var key = header.copyOfRange(8, 40)
        val iv = header.copyOfRange(40, 56)
        if (secret16 != null) key = MtprotoCrypto.sha256(key, secret16)
        val cipher = Cipher.getInstance("AES/CTR/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        cipher.update(header.copyOfRange(0, 56))
        return cipher.doFinal(header.copyOfRange(56, 64))
    }

    private fun feedByteByByte(transport: ObfuscatedTransport, wire: ByteArray): List<TransportFrame> {
        val out = ArrayList<TransportFrame>()
        for (b in wire) out.addAll(transport.feed(byteArrayOf(b)))
        return out
    }

    @Test
    fun abridgedCodecRoundtripSplitFeed() {
        val codec = AbridgedCodec()
        assertArrayEquals(byteArrayOf(0xEF.toByte()), codec.initByte())
        val small = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
        val big = ByteArray(600) { (it * 7).toByte() }
        val wire = codec.encode(small) + codec.encode(big)
        val frames = ArrayList<TransportFrame>()
        for (b in wire) frames.addAll(codec.feed(byteArrayOf(b)))
        assertEquals(2, frames.size)
        assertArrayEquals(small, (frames[0] as TransportFrame.Payload).bytes)
        assertArrayEquals(big, (frames[1] as TransportFrame.Payload).bytes)
    }

    @Test
    fun abridgedCodecTransportErrorAndGuards() {
        val codec = AbridgedCodec()
        val errWire = byteArrayOf(1, 0x6C, 0xFE.toByte(), 0xFF.toByte(), 0xFF.toByte()) // -404
        val frames = codec.feed(errWire)
        assertEquals(1, frames.size)
        assertEquals(-404, (frames[0] as TransportFrame.TransportError).code)

        assertThrows(IllegalStateException::class.java) { AbridgedCodec().feed(byteArrayOf(0xC8.toByte())) }
        // Header 0x7F dengan words=5_000_000 -> len 20_000_000 > 16 MiB.
        val oversize = byteArrayOf(
            0x7f,
            (5_000_000 and 0xFF).toByte(),
            ((5_000_000 ushr 8) and 0xFF).toByte(),
            ((5_000_000 ushr 16) and 0xFF).toByte(),
        )
        assertThrows(IllegalStateException::class.java) { AbridgedCodec().feed(oversize) }
        assertThrows(IllegalArgumentException::class.java) { codec.encode(byteArrayOf(1, 2, 3)) }
    }

    @Test
    fun obfuscatedHeaderShapeManySeeds() {
        val forbiddenFirst4 = setOf(0x44414548, 0x54534f50, 0x20544547, 0x4954504f, 0xeeeeeeee.toInt(), 0xdddddddd.toInt(), 0x02010316)
        for (seed in 1..60) {
            val transport = ObfuscatedTransport(dcId = 3, rng = SeqRandom(seed))
            val header = transport.createInitHeader()
            assertEquals(64, header.size)
            assertFalse("seed=$seed byte0 tidak boleh 0xEF", header[0] == 0xEF.toByte())
            assertFalse("seed=$seed first4 terlarang", leInt(header, 0) in forbiddenFirst4)
            assertFalse("seed=$seed bytes[4..8] nol", (4..7).all { header[it] == 0.toByte() })
            val tail = decryptHeaderTail(header, null)
            assertArrayEquals(byteArrayOf(0xEF.toByte(), 0xEF.toByte(), 0xEF.toByte(), 0xEF.toByte()), tail.copyOfRange(0, 4))
            assertEquals(3, tail[4].toInt() and 0xFF)
            assertEquals(0, tail[5].toInt() and 0xFF)
        }
    }

    @Test
    fun obfuscatedNegativeMediaDcIdAndPaddedTag() {
        val media = ObfuscatedTransport(dcId = -5, rng = SeqRandom(7))
        val mh = media.createInitHeader()
        val mediaTail = decryptHeaderTail(mh, null)
        assertEquals(0xFB, mediaTail[4].toInt() and 0xFF)
        assertEquals(0xFF, mediaTail[5].toInt() and 0xFF)

        val padded = ObfuscatedTransport(dcId = 2, paddedIntermediate = true, rng = SeqRandom(9))
        val ph = padded.createInitHeader()
        val paddedTail = decryptHeaderTail(ph, null)
        assertArrayEquals(byteArrayOf(0xDD.toByte(), 0xDD.toByte(), 0xDD.toByte(), 0xDD.toByte()), paddedTail.copyOfRange(0, 4))
    }

    @Test
    fun obfuscatedLoopbackMirrorDecryptSplitFeed() {
        val transport = ObfuscatedTransport(dcId = 2, rng = SeqRandom(42))
        val header = transport.createInitHeader()
        val payload = ByteArray(64) { (it * 3 + 1).toByte() }
        val wire = mirrorEncrypt(header, null, abridgedFrame(payload))
        val frames = feedByteByByte(transport, wire)
        assertEquals(1, frames.size)
        assertArrayEquals(payload, (frames[0] as TransportFrame.Payload).bytes)
    }

    @Test
    fun obfuscatedWithMtProxySecretMirror() {
        val secret = ByteArray(16) { (it * 9 + 2).toByte() }
        val transport = ObfuscatedTransport(dcId = 4, mtProxySecret = secret, rng = SeqRandom(11))
        val header = transport.createInitHeader()
        val payload = byteArrayOf(9, 9, 9, 9, 8, 8, 8, 8)
        val wire = mirrorEncrypt(header, secret, abridgedFrame(payload))
        val frames = transport.feed(wire)
        assertEquals(1, frames.size)
        assertArrayEquals(payload, (frames[0] as TransportFrame.Payload).bytes)
    }

    @Test
    fun obfuscatedDdSecretSelectsPaddedAndEeRejected() {
        val ddSecret = byteArrayOf(0xDD.toByte()) + ByteArray(16) { it.toByte() }
        val transport = ObfuscatedTransport(dcId = 1, mtProxySecret = ddSecret, rng = SeqRandom(3))
        val header = transport.createInitHeader()
        val ddTail = decryptHeaderTail(header, ddSecret.copyOfRange(1, 17))
        assertArrayEquals(byteArrayOf(0xDD.toByte(), 0xDD.toByte(), 0xDD.toByte(), 0xDD.toByte()), ddTail.copyOfRange(0, 4))
        // Mirror memakai 16 byte setelah prefix dd. Packet padded: payload
        // 40 byte + pad 6 -> (46-24)%16 == 6 trailer dibuang penerima.
        val payload = ByteArray(40) { (it + 1).toByte() }
        val raw = payload + ByteArray(6) { 0xAB.toByte() }
        val framed = ByteArray(4 + raw.size)
        framed[0] = raw.size.toByte(); framed[1] = 0; framed[2] = 0; framed[3] = 0
        System.arraycopy(raw, 0, framed, 4, raw.size)
        val wire = mirrorEncrypt(header, ddSecret.copyOfRange(1, 17), framed)
        val frames = transport.feed(wire)
        assertEquals(1, frames.size)
        assertArrayEquals(payload, (frames[0] as TransportFrame.Payload).bytes)

        val fee = ObfuscatedTransport(dcId = 1, mtProxySecret = byteArrayOf(0xEE.toByte()) + ByteArray(16), rng = SeqRandom(1))
        assertThrows(IllegalArgumentException::class.java) { fee.createInitHeader() }
    }

    @Test
    fun paddedIntermediateStripsTrailer() {
        val transport = ObfuscatedTransport(dcId = 5, paddedIntermediate = true, rng = SeqRandom(21))
        val header = transport.createInitHeader()
        val payload = ByteArray(40) { (it + 1).toByte() }
        // raw = payload(40) + pad(6) = 46 -> (46-24)%16 == 6 -> strip 6 byte terakhir.
        val raw = payload + ByteArray(6) { 0xAB.toByte() }
        val framed = ByteArray(4 + raw.size)
        framed[0] = raw.size.toByte(); framed[1] = 0; framed[2] = 0; framed[3] = 0
        System.arraycopy(raw, 0, framed, 4, raw.size)
        val wire = mirrorEncrypt(header, null, framed)
        val frames = feedByteByByte(transport, wire)
        assertEquals(1, frames.size)
        assertArrayEquals(payload, (frames[0] as TransportFrame.Payload).bytes)
    }

    @Test
    fun paddedIntermediateUnencryptedPacketPassthrough() {
        val transport = ObfuscatedTransport(dcId = 5, paddedIntermediate = true, rng = SeqRandom(22))
        val header = transport.createInitHeader()
        // Bentuk paket tak terenkripsi: auth_key_id(8)=0, msg_id(8), len(4)=4, body(4).
        val raw = ByteArray(24)
        raw[16] = 4
        raw[20] = 0x63; raw[21] = 0x24; raw[22] = 0x16; raw[23] = 0x05 // resPQ ctor LE
        val framed = ByteArray(4 + raw.size)
        framed[0] = raw.size.toByte()
        System.arraycopy(raw, 0, framed, 4, raw.size)
        val wire = mirrorEncrypt(header, null, framed)
        val frames = transport.feed(wire)
        assertEquals(1, frames.size)
        assertArrayEquals(raw, (frames[0] as TransportFrame.Payload).bytes)
    }

    @Test
    fun transportGuardsBeforeInitAndAlignment() {
        val transport = ObfuscatedTransport(dcId = 1, rng = SeqRandom(5))
        assertThrows(IllegalStateException::class.java) { transport.encodeFrame(byteArrayOf(1, 2, 3, 4)) }
        assertThrows(IllegalStateException::class.java) { transport.feed(byteArrayOf(1)) }
        transport.createInitHeader()
        assertThrows(IllegalArgumentException::class.java) { transport.encodeFrame(byteArrayOf(1, 2, 3)) }
    }
}
