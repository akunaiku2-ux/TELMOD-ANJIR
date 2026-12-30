/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.mtproto

/**
 * Hitungan proof SRP-6a buat 2FA password Telegram pake PBKDF2-HMAC-SHA512 100 ribu iterasi lewat BouncyCastle; langsung validasi batas B/A/u/S dan zeroize semua key sementara.
 */

import org.bouncycastle.crypto.digests.SHA512Digest
import org.bouncycastle.crypto.generators.PKCS5S2ParametersGenerator
import org.bouncycastle.crypto.params.KeyParameter
import java.math.BigInteger
import java.security.SecureRandom

data class SrpProof(val a: ByteArray, val m1: ByteArray) {
    override fun toString(): String = "[REDACTED]"
}

object Srp6a {
    private fun h(data: ByteArray): ByteArray = MtprotoCrypto.sha256(data)
    private fun sh(data: ByteArray, salt: ByteArray): ByteArray = h(salt + data + salt)

    private fun pbkdf2HmacSha512(passwordBytes: ByteArray, salt: ByteArray, iterations: Int, lengthBytes: Int): ByteArray {
        val generator = PKCS5S2ParametersGenerator(SHA512Digest())
        generator.init(passwordBytes, salt, iterations)
        val params = generator.generateDerivedParameters(lengthBytes * 8) as KeyParameter
        return params.key
    }

    fun computeProof(
        passwordUtf8: ByteArray,
        salt1: ByteArray,
        salt2: ByteArray,
        g: Int,
        pBytes: ByteArray,
        bServerBytes: ByteArray,
        rng: SecureRandom = SecureRandom(),
        fixedExponentA: ByteArray? = null,
    ): SrpProof {
        val p = MtprotoCrypto.fromUnsignedBytes(pBytes)
        require(PrimeAndFactor.validateDhParams(g, p, rng)) { "Invalid SRP safe prime parameters" }
        val gBig = BigInteger.valueOf(g.toLong())
        val bBig = MtprotoCrypto.fromUnsignedBytes(bServerBytes)
        val pMinusOne = p.subtract(BigInteger.ONE)
        require(bBig > BigInteger.ONE && bBig < pMinusOne) { "Invalid SRP B parameter" }

        val pPad = MtprotoCrypto.toUnsignedBytes(p, 256)
        val gPad = MtprotoCrypto.toUnsignedBytes(gBig, 256)
        val bPad = MtprotoCrypto.toUnsignedBytes(bBig, 256)

        val ph1 = sh(sh(passwordUtf8, salt1), salt2)
        val stretched = pbkdf2HmacSha512(ph1, salt1, 100_000, 64)
        val ph2 = sh(stretched, salt2)
        MtprotoCrypto.zeroize(ph1, stretched)

        var aBytes = ByteArray(0)
        var sBytes = ByteArray(0)
        var kKey = ByteArray(0)
        return try {
            val x = MtprotoCrypto.fromUnsignedBytes(ph2)
            val k = MtprotoCrypto.fromUnsignedBytes(h(pPad + gPad))
            val v = gBig.modPow(x, p)

            var a: BigInteger
            var aPad: ByteArray
            var u: BigInteger
            if (fixedExponentA != null) {
                aBytes = fixedExponentA.copyOf()
                a = MtprotoCrypto.fromUnsignedBytes(aBytes)
                val bigA = gBig.modPow(a, p)
                require(bigA > BigInteger.ONE && bigA < pMinusOne) { "Invalid SRP A parameter" }
                aPad = MtprotoCrypto.toUnsignedBytes(bigA, 256)
                u = MtprotoCrypto.fromUnsignedBytes(h(aPad + bPad))
                require(u != BigInteger.ZERO) { "SRP u parameter cannot be zero" }
            } else {
                var attempts = 0
                while (true) {
                    attempts++
                    require(attempts <= 16) { "Failed to generate valid SRP exponent" }
                    if (aBytes.isNotEmpty()) MtprotoCrypto.zeroize(aBytes)
                    aBytes = ByteArray(256).also { rng.nextBytes(it) }
                    a = MtprotoCrypto.fromUnsignedBytes(aBytes)
                    val bigA = gBig.modPow(a, p)
                    if (bigA <= BigInteger.ONE || bigA >= pMinusOne) continue
                    aPad = MtprotoCrypto.toUnsignedBytes(bigA, 256)
                    u = MtprotoCrypto.fromUnsignedBytes(h(aPad + bPad))
                    if (u != BigInteger.ZERO) break
                }
            }

            val kv = k.multiply(v).mod(p)
            val base = bBig.subtract(kv).mod(p)
            val exp = a.add(u.multiply(x))
            val s = base.modPow(exp, p)
            require(s > BigInteger.ONE && s < pMinusOne) { "Invalid SRP shared secret S" }
            sBytes = MtprotoCrypto.toUnsignedBytes(s, 256)
            kKey = h(sBytes)

            val hpXorHg = MtprotoCrypto.xor(h(pPad), h(gPad))
            val m1 = h(hpXorHg + h(salt1) + h(salt2) + aPad + bPad + kKey)
            SrpProof(a = aPad, m1 = m1)
        } finally {
            MtprotoCrypto.zeroize(ph2, aBytes, sBytes, kKey)
        }
    }
}
