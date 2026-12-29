/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.mtproto

/**
 * Tes dasar kripto lokal: round-trip AES-256-IGE multi-blok, akurasi faktorisasi Brent-Pollard rho, Miller-Rabin, dan perbandingan byte constant-time.
 */

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger
import java.security.SecureRandom

class MtprotoCryptoTest {
    @Test
    fun `aes 256 ige round trips multi block payload`() {
        val rng = SecureRandom()
        val key = ByteArray(32).also(rng::nextBytes)
        val iv = ByteArray(32).also(rng::nextBytes)
        val plain = ByteArray(64).also(rng::nextBytes)
        val encrypted = MtprotoCrypto.aes256IgeEncrypt(key, iv, plain)
        val decrypted = MtprotoCrypto.aes256IgeDecrypt(key, iv, encrypted)
        assertArrayEquals(plain, decrypted)
    }

    @Test
    fun `brent pollard rho factorizes pq accurately`() {
        val p = BigInteger.valueOf(1_000_003L)
        val q = BigInteger.valueOf(1_000_033L)
        val (fp, fq) = PrimeAndFactor.factorizePq(p.multiply(q))
        assertEquals(p, fp)
        assertEquals(q, fq)
    }

    @Test
    fun `miller rabin accepts prime and rejects composite`() {
        assertTrue(PrimeAndFactor.isProbablePrimeMillerRabin(BigInteger.valueOf(1_000_000_007L), 40))
        assertFalse(PrimeAndFactor.isProbablePrimeMillerRabin(BigInteger.valueOf(1_000_000_007L * 3L), 40))
    }

    @Test
    fun `constant time equals detects mismatch`() {
        assertTrue(MtprotoCrypto.constantTimeEquals(byteArrayOf(1, 2, 3), byteArrayOf(1, 2, 3)))
        assertFalse(MtprotoCrypto.constantTimeEquals(byteArrayOf(1, 2, 3), byteArrayOf(1, 2, 4)))
    }
}
