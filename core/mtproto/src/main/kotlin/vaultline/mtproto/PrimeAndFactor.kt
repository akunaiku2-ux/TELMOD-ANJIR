/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.mtproto

/**
 * Matematika handshake Telegram: faktorisasi pq pake Brent-Pollard rho, tes prima Miller-Rabin 40 ronde, validasi safe-prime + residu DH dengan cache biar nggak ngulang itung berat terus.
 */

import java.math.BigInteger
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

object PrimeAndFactor {
    private val smallPrimes = intArrayOf(
        2, 3, 5, 7, 11, 13, 17, 19, 23, 29, 31, 37, 41, 43, 47, 53, 59, 61, 67, 71,
        73, 79, 83, 89, 97, 101, 103, 107, 109, 113, 127, 131, 137, 139, 149, 151, 157, 163, 167, 173,
    )
    private val two = BigInteger.valueOf(2)
    private val minPrime = two.pow(2047)
    private val maxPrime = two.pow(2048)
    private val gaMargin = two.pow(1984)
    private val validatedDhCache = ConcurrentHashMap<Pair<Int, BigInteger>, Boolean>()

    fun factorizePq(pq: BigInteger, maxIterationsPerSeed: Int = 200_000): Pair<BigInteger, BigInteger> {
        require(pq > BigInteger.ONE) { "pq must be > 1" }
        if (pq.testBit(0).not()) {
            val q = pq.shiftRight(1)
            return if (two < q) two to q else q to two
        }
        for (seed in 1..16) {
            val c = BigInteger.valueOf(seed.toLong())
            val factor = brentPollardRho(pq, c, maxIterationsPerSeed)
            if (factor != null && factor > BigInteger.ONE && factor < pq) {
                val other = pq.divide(factor)
                val (p, q) = if (factor < other) factor to other else other to factor
                if (p > BigInteger.ONE && q > BigInteger.ONE && p < q && p.multiply(q) == pq) {
                    return p to q
                }
            }
        }
        error("Failed to factorize pq")
    }

    private fun brentPollardRho(n: BigInteger, c: BigInteger, maxIter: Int): BigInteger? {
        var y = BigInteger.valueOf(2)
        val m = 128
        var g = BigInteger.ONE
        var r = 1
        var q = BigInteger.ONE
        var x = y
        var ys = y
        var iterations = 0

        while (g == BigInteger.ONE && iterations < maxIter) {
            x = y
            var i = 0
            while (i < r && iterations < maxIter) {
                y = y.multiply(y).add(c).mod(n)
                iterations++
                i++
            }
            var k = 0
            while (k < r && g == BigInteger.ONE && iterations < maxIter) {
                ys = y
                val step = minOf(m, r - k)
                var j = 0
                while (j < step && iterations < maxIter) {
                    y = y.multiply(y).add(c).mod(n)
                    q = q.multiply(x.subtract(y).abs()).mod(n)
                    iterations++
                    j++
                }
                g = q.gcd(n)
                k += m
            }
            r = r shl 1
        }
        if (g == n) {
            var guard = 0
            do {
                ys = ys.multiply(ys).add(c).mod(n)
                g = x.subtract(ys).abs().gcd(n)
                guard++
            } while (g == BigInteger.ONE && guard < 10_000)
        }
        return if (g > BigInteger.ONE && g < n) g else null
    }

    fun isProbablePrimeMillerRabin(n: BigInteger, rounds: Int = 40, rng: SecureRandom = SecureRandom()): Boolean {
        if (n < two) return false
        for (p in smallPrimes) {
            val bp = BigInteger.valueOf(p.toLong())
            if (n == bp) return true
            if (n.mod(bp) == BigInteger.ZERO) return false
        }
        var d = n.subtract(BigInteger.ONE)
        var s = 0
        while (!d.testBit(0)) {
            d = d.shiftRight(1)
            s++
        }
        val nMinusTwo = n.subtract(two)
        val bitLen = n.bitLength()
        repeat(rounds) {
            var a: BigInteger
            do {
                a = BigInteger(bitLen, rng)
            } while (a < two || a > nMinusTwo)
            var x = a.modPow(d, n)
            if (x == BigInteger.ONE || x == n.subtract(BigInteger.ONE)) return@repeat
            var composite = true
            for (r in 1 until s) {
                x = x.modPow(two, n)
                if (x == n.subtract(BigInteger.ONE)) {
                    composite = false
                    break
                }
            }
            if (composite) return false
        }
        return true
    }

    fun validateDhParams(g: Int, p: BigInteger, rng: SecureRandom = SecureRandom()): Boolean {
        if (p <= minPrime || p >= maxPrime) return false
        if (!checkResidue(g, p)) return false
        val key = g to p
        validatedDhCache[key]?.let { return it }
        val safePrime = isProbablePrimeMillerRabin(p, 40, rng) &&
            isProbablePrimeMillerRabin(p.subtract(BigInteger.ONE).shiftRight(1), 40, rng)
        if (safePrime && validatedDhCache.size < 16) validatedDhCache[key] = true
        return safePrime
    }

    fun checkResidue(g: Int, p: BigInteger): Boolean = when (g) {
        2 -> p.mod(BigInteger.valueOf(8)).toInt() == 7
        3 -> p.mod(BigInteger.valueOf(3)).toInt() == 2
        4 -> true
        5 -> p.mod(BigInteger.valueOf(5)).toInt() in setOf(1, 4)
        6 -> p.mod(BigInteger.valueOf(24)).toInt() in setOf(19, 23)
        7 -> p.mod(BigInteger.valueOf(7)).toInt() in setOf(3, 5, 6)
        else -> false
    }

    fun validateDhPublicValue(value: BigInteger, p: BigInteger): Boolean {
        if (value <= BigInteger.ONE || value >= p.subtract(BigInteger.ONE)) return false
        return value >= gaMargin && value <= p.subtract(gaMargin)
    }
}
