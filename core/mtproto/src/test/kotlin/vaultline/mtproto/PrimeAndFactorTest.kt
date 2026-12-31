/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.mtproto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger

class PrimeAndFactorTest {

    @Test
    fun factorizeKnownProducts() {
        val p = BigInteger.valueOf(1_000_003L)
        val q = BigInteger.valueOf(1_000_033L)
        val (f1, f2) = PrimeAndFactor.factorizePq(p.multiply(q))
        assertEquals(p, f1); assertEquals(q, f2)
        assertTrue(f1 < f2)
        assertEquals(p.multiply(q), f1.multiply(f2))
    }

    @Test
    fun factorizeLarge32BitFactors() {
        val p = BigInteger.valueOf(2_147_483_647L) // 2^31-1 prima
        val q = BigInteger.valueOf(4_294_967_291L) // prima 32-bit terbesar
        val (f1, f2) = PrimeAndFactor.factorizePq(p.multiply(q))
        assertEquals(p, f1); assertEquals(q, f2)
    }

    @Test
    fun factorizeEvenAndInvalid() {
        val prime = BigInteger.valueOf(1_000_003L)
        val (a, b) = PrimeAndFactor.factorizePq(BigInteger.valueOf(2).multiply(prime))
        assertEquals(BigInteger.valueOf(2), a); assertEquals(prime, b)
        assertThrows(IllegalArgumentException::class.java) { PrimeAndFactor.factorizePq(BigInteger.ONE) }
        assertThrows(IllegalArgumentException::class.java) { PrimeAndFactor.factorizePq(BigInteger.ZERO) }
    }

    @Test
    fun millerRabinPrimesAndComposites() {
        assertFalse(PrimeAndFactor.isProbablePrimeMillerRabin(BigInteger.ONE))
        assertFalse(PrimeAndFactor.isProbablePrimeMillerRabin(BigInteger.ZERO))
        assertTrue(PrimeAndFactor.isProbablePrimeMillerRabin(BigInteger.valueOf(2)))
        assertTrue(PrimeAndFactor.isProbablePrimeMillerRabin(BigInteger.valueOf(3)))
        assertTrue(PrimeAndFactor.isProbablePrimeMillerRabin(BigInteger.valueOf(104_729)))
        assertTrue(PrimeAndFactor.isProbablePrimeMillerRabin(BigInteger.valueOf(1_000_000_007)))
        assertTrue(PrimeAndFactor.isProbablePrimeMillerRabin(BigInteger.ONE.shiftLeft(127).subtract(BigInteger.ONE)))
        assertFalse(PrimeAndFactor.isProbablePrimeMillerRabin(BigInteger.valueOf(100)))
        assertFalse(PrimeAndFactor.isProbablePrimeMillerRabin(BigInteger.valueOf(561))) // Carmichael
        assertFalse(PrimeAndFactor.isProbablePrimeMillerRabin(BigInteger.valueOf(2047))) // 23*89
        assertFalse(PrimeAndFactor.isProbablePrimeMillerRabin(BigInteger.valueOf(1_000_003).pow(2)))
    }

    @Test
    fun residueRulesForGenerators() {
        fun p(v: Long) = BigInteger.valueOf(v)
        // g=2 -> p mod 8 == 7
        assertTrue(PrimeAndFactor.checkResidue(2, p(23)))
        assertFalse(PrimeAndFactor.checkResidue(2, p(13)))
        // g=3 -> p mod 3 == 2
        assertTrue(PrimeAndFactor.checkResidue(3, p(11)))
        assertFalse(PrimeAndFactor.checkResidue(3, p(7)))
        // g=4 -> tanpa syarat
        assertTrue(PrimeAndFactor.checkResidue(4, p(10)))
        // g=5 -> p mod 5 in {1,4}
        assertTrue(PrimeAndFactor.checkResidue(5, p(11)))
        assertTrue(PrimeAndFactor.checkResidue(5, p(19)))
        assertFalse(PrimeAndFactor.checkResidue(5, p(7)))
        // g=6 -> p mod 24 in {19,23}
        assertTrue(PrimeAndFactor.checkResidue(6, p(43)))
        assertTrue(PrimeAndFactor.checkResidue(6, p(47)))
        assertFalse(PrimeAndFactor.checkResidue(6, p(41)))
        // g=7 -> p mod 7 in {3,5,6}
        assertTrue(PrimeAndFactor.checkResidue(7, p(31)))
        assertTrue(PrimeAndFactor.checkResidue(7, p(37).let { BigInteger.valueOf(38) }))
        assertFalse(PrimeAndFactor.checkResidue(7, p(37)))
        // di luar 2..7 selalu false
        assertFalse(PrimeAndFactor.checkResidue(1, p(23)))
        assertFalse(PrimeAndFactor.checkResidue(8, p(23)))
    }

    @Test
    fun validateDhParamsRejectsOutOfRangeQuickly() {
        assertFalse(PrimeAndFactor.validateDhParams(2, BigInteger.valueOf(47)))
        assertFalse(PrimeAndFactor.validateDhParams(2, BigInteger.ONE.shiftLeft(2047)))
        assertFalse(PrimeAndFactor.validateDhParams(2, BigInteger.ONE.shiftLeft(2048)))
        // Dalam rentang tapi residu g=2 salah (p mod 8 == 1) -> false tanpa MR mahal.
        val inRangeBadResidue = BigInteger.ONE.shiftLeft(2047).add(BigInteger.ONE)
        assertFalse(PrimeAndFactor.validateDhParams(2, inRangeBadResidue))
    }

    @Test
    fun validateDhPublicValueBoundaries() {
        val p = BigInteger.ONE.shiftLeft(2047).add(BigInteger.valueOf(8))
        val margin = BigInteger.ONE.shiftLeft(1984)
        assertFalse(PrimeAndFactor.validateDhPublicValue(BigInteger.ZERO, p))
        assertFalse(PrimeAndFactor.validateDhPublicValue(BigInteger.ONE, p))
        assertFalse(PrimeAndFactor.validateDhPublicValue(margin.subtract(BigInteger.ONE), p))
        assertTrue(PrimeAndFactor.validateDhPublicValue(margin, p))
        assertTrue(PrimeAndFactor.validateDhPublicValue(p.subtract(margin), p))
        assertFalse(PrimeAndFactor.validateDhPublicValue(p.subtract(margin).add(BigInteger.ONE), p))
        assertFalse(PrimeAndFactor.validateDhPublicValue(p.subtract(BigInteger.ONE), p))
        assertFalse(PrimeAndFactor.validateDhPublicValue(p, p))
    }
}
