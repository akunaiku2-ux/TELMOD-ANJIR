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
import java.math.BigInteger
import java.security.MessageDigest
import java.security.SecureRandom
import vaultline.tl.toHexLower

class MtprotoCryptoTest {

    private val rng = SecureRandom()

    @Test
    fun shaKnownVectors() {
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            MtprotoCrypto.sha256().toHexLower(),
        )
        assertEquals(
            "a9993e364706816aba3e25717850c26c9cd0d89d",
            MtprotoCrypto.sha1("abc".toByteArray()).toHexLower(),
        )
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            MtprotoCrypto.sha256("abc".toByteArray()).toHexLower(),
        )
    }

    @Test
    fun aesIgeRoundTripRandom() {
        val key = ByteArray(32).also { rng.nextBytes(it) }
        val iv = ByteArray(32).also { rng.nextBytes(it) }
        val plain = ByteArray(256).also { rng.nextBytes(it) }
        val enc = MtprotoCrypto.aes256IgeEncrypt(key, iv, plain)
        assertFalse(plain.contentEquals(enc))
        assertArrayEquals(plain, MtprotoCrypto.aes256IgeDecrypt(key, iv, enc))
        // Decrypt-then-encrypt simetris.
        assertArrayEquals(enc, MtprotoCrypto.aes256IgeEncrypt(key, iv, MtprotoCrypto.aes256IgeDecrypt(key, iv, enc)))
        // IV beda -> cipherteks beda.
        val iv2 = ByteArray(32).also { rng.nextBytes(it) }
        assertFalse(enc.contentEquals(MtprotoCrypto.aes256IgeEncrypt(key, iv2, plain)))
    }

    @Test
    fun aesIgeEmptyAndLengthGuards() {
        val key = ByteArray(32); val iv = ByteArray(32)
        assertEquals(0, MtprotoCrypto.aes256IgeEncrypt(key, iv, ByteArray(0)).size)
        assertThrows(IllegalArgumentException::class.java) {
            MtprotoCrypto.aes256IgeEncrypt(key, iv, ByteArray(15))
        }
        assertThrows(IllegalArgumentException::class.java) {
            MtprotoCrypto.aes256IgeDecrypt(key, iv, ByteArray(17))
        }
        assertThrows(IllegalArgumentException::class.java) {
            MtprotoCrypto.aes256IgeEncrypt(ByteArray(16), iv, ByteArray(16))
        }
    }

    private fun sha256Raw(vararg parts: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        for (p in parts) md.update(p)
        return md.digest()
    }

    private fun sha1Raw(vararg parts: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-1")
        for (p in parts) md.update(p)
        return md.digest()
    }

    @Test
    fun kdf2SlicesMatchSpecFormula() {
        val authKey = ByteArray(256) { (it * 13 + 5).toByte() }
        val msgKey = ByteArray(16) { (it * 7 + 3).toByte() }
        for (fromServer in listOf(false, true)) {
            val x = if (fromServer) 8 else 0
            val a = sha256Raw(msgKey, authKey.copyOfRange(x, x + 36))
            val b = sha256Raw(authKey.copyOfRange(40 + x, 76 + x), msgKey)
            val expectedKey = a.copyOfRange(0, 8) + b.copyOfRange(8, 24) + a.copyOfRange(24, 32)
            val expectedIv = b.copyOfRange(0, 8) + a.copyOfRange(8, 24) + b.copyOfRange(24, 32)
            val derived = MtprotoCrypto.deriveKdf2(authKey, msgKey, fromServer)
            assertArrayEquals(expectedKey, derived.key)
            assertArrayEquals(expectedIv, derived.iv)
        }
        // Arah client != arah server.
        val client = MtprotoCrypto.deriveKdf2(authKey, msgKey, false)
        val server = MtprotoCrypto.deriveKdf2(authKey, msgKey, true)
        assertFalse(client.key.contentEquals(server.key))
    }

    @Test
    fun msgKey2MatchesSpecFormula() {
        val authKey = ByteArray(256) { (it * 11 + 1).toByte() }
        val plain = ByteArray(96) { (it * 3).toByte() }
        for (fromServer in listOf(false, true)) {
            val x = if (fromServer) 8 else 0
            val expected = sha256Raw(authKey.copyOfRange(88 + x, 120 + x), plain).copyOfRange(8, 24)
            assertArrayEquals(expected, MtprotoCrypto.computeMsgKey2(authKey, plain, fromServer))
        }
    }

    @Test
    fun tempDhKeyIvMatchesSpecFormula() {
        val newNonce = ByteArray(32) { it.toByte() }
        val serverNonce = ByteArray(16) { (200 - it).toByte() }
        val h1 = sha1Raw(newNonce, serverNonce)
        val h2 = sha1Raw(serverNonce, newNonce)
        val h3 = sha1Raw(newNonce, newNonce)
        val expectedKey = h1 + h2.copyOfRange(0, 12)
        val expectedIv = h2.copyOfRange(12, 20) + h3 + newNonce.copyOfRange(0, 4)
        val derived = MtprotoCrypto.computeTempDhKeyIv(newNonce, serverNonce)
        assertArrayEquals(expectedKey, derived.key)
        assertArrayEquals(expectedIv, derived.iv)
    }

    @Test
    fun unsignedBytesConversion() {
        assertArrayEquals(byteArrayOf(0, 0xFF.toByte()), MtprotoCrypto.toUnsignedBytes(BigInteger.valueOf(255), 2))
        assertArrayEquals(byteArrayOf(0, 0, 0), MtprotoCrypto.toUnsignedBytes(BigInteger.ZERO, 3))
        assertArrayEquals(byteArrayOf(1, 0), MtprotoCrypto.toMinimalUnsignedBytes(BigInteger.valueOf(256)))
        assertArrayEquals(byteArrayOf(0), MtprotoCrypto.toMinimalUnsignedBytes(BigInteger.ZERO))
        assertThrows(IllegalArgumentException::class.java) {
            MtprotoCrypto.toUnsignedBytes(BigInteger.valueOf(256), 1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            MtprotoCrypto.toUnsignedBytes(BigInteger.valueOf(-1), 4)
        }
        val v = BigInteger("123456789012345678901234567890")
        assertEquals(v, MtprotoCrypto.fromUnsignedBytes(MtprotoCrypto.toMinimalUnsignedBytes(v)))
    }

    @Test
    fun constantTimeEqualsAndZeroize() {
        assertTrue(MtprotoCrypto.constantTimeEquals(byteArrayOf(1, 2, 3), byteArrayOf(1, 2, 3)))
        assertFalse(MtprotoCrypto.constantTimeEquals(byteArrayOf(1, 2, 3), byteArrayOf(1, 2, 4)))
        assertFalse(MtprotoCrypto.constantTimeEquals(byteArrayOf(1, 2), byteArrayOf(1, 2, 3)))
        val secret = byteArrayOf(9, 9, 9)
        MtprotoCrypto.zeroize(secret)
        assertArrayEquals(byteArrayOf(0, 0, 0), secret)
    }

    @Test
    fun xorAndKeyIvRedacted() {
        assertArrayEquals(byteArrayOf(0x0F, 0xFF.toByte()), MtprotoCrypto.xor(byteArrayOf(0xF0.toByte(), 0x0F), byteArrayOf(0xFF.toByte(), 0xF0.toByte())))
        assertThrows(IllegalArgumentException::class.java) { MtprotoCrypto.xor(ByteArray(2), ByteArray(3)) }
        val kiv = MtprotoCrypto.KeyIv(ByteArray(32) { 1 }, ByteArray(32) { 2 })
        assertEquals("[REDACTED]", kiv.toString())
    }
}
