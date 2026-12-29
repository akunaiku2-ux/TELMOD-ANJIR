/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.mtproto

/**
 * Parser ASN.1 PKCS#1 PEM buat public key RSA Telegram resmi (prod & test), itung fingerprint SHA-1, sama enkripsi RSA_PAD buat ngirim pq_inner_data_dc.
 */

import vaultline.tl.TlWriter
import java.math.BigInteger
import java.security.SecureRandom
import java.util.Base64

class MtprotoRsaPublicKey(
    val modulus: BigInteger,
    val exponent: BigInteger,
) {
    val fingerprint: Long by lazy {
        val w = TlWriter(512)
        w.writeBytes(MtprotoCrypto.toUnsignedBytes(modulus, (modulus.bitLength() + 7) / 8))
        val expClean = MtprotoCrypto.toMinimalUnsignedBytes(exponent)
        w.writeBytes(expClean)
        val hash = MtprotoCrypto.sha1(w.toByteArray())
        var fp = 0L
        for (i in 0..7) {
            fp = fp or ((hash[12 + i].toLong() and 0xFFL) shl (i * 8))
        }
        fp
    }

    fun encryptRsaPad(data: ByteArray, rng: SecureRandom = SecureRandom()): ByteArray {
        require(data.size <= 144) { "RSA_PAD payload must be <= 144 bytes" }
        val padding = ByteArray(192 - data.size)
        while (true) {
            rng.nextBytes(padding)
            val dataWithPadding = data + padding
            val dataPadReversed = dataWithPadding.reversedArray()
            val tempKey = ByteArray(32)
            rng.nextBytes(tempKey)
            val hash = MtprotoCrypto.sha256(tempKey, dataWithPadding)
            val dataWithHash = dataPadReversed + hash
            val aesEncrypted = MtprotoCrypto.aes256IgeEncrypt(tempKey, ByteArray(32), dataWithHash)
            val tempKeyXor = MtprotoCrypto.xor(tempKey, MtprotoCrypto.sha256(aesEncrypted))
            val keyAesEncrypted = tempKeyXor + aesEncrypted
            MtprotoCrypto.zeroize(tempKey)
            val m = MtprotoCrypto.fromUnsignedBytes(keyAesEncrypted)
            if (m >= modulus) continue
            val c = m.modPow(exponent, modulus)
            return MtprotoCrypto.toUnsignedBytes(c, 256)
        }
    }

    companion object {
        fun fromPkcs1Pem(pem: String): MtprotoRsaPublicKey {
            val clean = pem
                .lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("-----") }
                .joinToString("")
            val der = Base64.getDecoder().decode(clean)
            var idx = 0
            fun readLength(): Int {
                require(idx < der.size) { "Truncated ASN.1 length" }
                val first = der[idx++].toInt() and 0xFF
                val len = if ((first and 0x80) == 0) {
                    first
                } else {
                    val count = first and 0x7F
                    require(count in 1..4 && idx + count <= der.size) { "Invalid ASN.1 length count: $count" }
                    var acc = 0
                    repeat(count) { acc = (acc shl 8) or (der[idx++].toInt() and 0xFF) }
                    acc
                }
                require(len >= 0 && len <= der.size - idx) { "ASN.1 length out of bounds: $len" }
                return len
            }
            require(idx < der.size && der[idx++].toInt() == 0x30) { "Expected ASN.1 SEQUENCE" }
            readLength()
            require(idx < der.size && der[idx++].toInt() == 0x02) { "Expected ASN.1 INTEGER modulus" }
            val nLen = readLength()
            val nBytes = der.copyOfRange(idx, idx + nLen)
            idx += nLen
            require(idx < der.size && der[idx++].toInt() == 0x02) { "Expected ASN.1 INTEGER exponent" }
            val eLen = readLength()
            val eBytes = der.copyOfRange(idx, idx + eLen)
            return MtprotoRsaPublicKey(BigInteger(1, nBytes), BigInteger(1, eBytes))
        }
    }
}

object OfficialTelegramKeys {
    const val PRODUCTION_PEM: String =
        "-----BEGIN RSA PUBLIC KEY-----\n" +
            "MIIBCgKCAQEA6LszBcC1LGzyr992NzE0ieY+BSaOW622Aa9Bd4ZHLl+TuFQ4lo4g\n" +
            "5nKaMBwK/BIb9xUfg0Q29/2mgIR6Zr9krM7HjuIcCzFvDtr+L0GQjae9H0pRB2OO\n" +
            "62cECs5HKhT5DZ98K33vmWiLowc621dQuwKWSQKjWf50XYFw42h21P2KXUGyp2y/\n" +
            "+aEyZ+uVgLLQbRA1dEjSDZ2iGRy12Mk5gpYc397aYp438fsJoHIgJ2lgMv5h7WY9\n" +
            "t6N/byY9Nw9p21Og3AoXSL2q/2IJ1WRUhebgAdGVMlV1fkuOQoEzR7EdpqtQD9Cs\n" +
            "5+bfo3Nhmcyvk5ftB0WkJ9z6bNZ7yxrP8wIDAQAB\n" +
            "-----END RSA PUBLIC KEY-----"

    const val TEST_PEM: String =
        "-----BEGIN RSA PUBLIC KEY-----\n" +
            "MIIBCgKCAQEAyMEdY1aR+sCR3ZSJrtztKTKqigvO/vBfqACJLZtS7QMgCGXJ6XIR\n" +
            "yy7mx66W0/sOFa7/1mAZtEoIokDP3ShoqF4fVNb6XeqgQfaUHd8wJpDWHcR2OFwv\n" +
            "plUUI1PLTktZ9uW2WE23b+ixNwJjJGwBDJPQEQFBE+vfmH0JP503wr5INS1poWg/\n" +
            "j25sIWeYPHYeOrFp/eXaqhISP6G+q2IeTaWTXpwZj4LzXq5YOpk4bYEQ6mvRq7D1\n" +
            "aHWfYmlEGepfaYR8Q0YqvvhYtMte3ITnuSJs171+GDqpdKcSwHnd6FudwGO4pcCO\n" +
            "j4WcDuXc2CTHgH8gFTNhp/Y8/SpDOhvn9QIDAQAB\n" +
            "-----END RSA PUBLIC KEY-----"

    val productionKeys: List<MtprotoRsaPublicKey> by lazy {
        listOf(MtprotoRsaPublicKey.fromPkcs1Pem(PRODUCTION_PEM))
    }

    val testKeys: List<MtprotoRsaPublicKey> by lazy {
        listOf(MtprotoRsaPublicKey.fromPkcs1Pem(TEST_PEM))
    }
}
