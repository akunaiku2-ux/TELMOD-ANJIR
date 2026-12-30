/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.mtproto

/**
 * Primitif kripto MTProto 2.0: AES-256-IGE manual lewat ECB block, KDF2, hitung msg_key, temp DH key/IV, plus zeroize buffer sementara biar bekas kunci nggak nyangkut di heap.
 */

import java.math.BigInteger
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

object MtprotoCrypto {
    fun sha1(vararg parts: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-1")
        for (p in parts) md.update(p)
        return md.digest()
    }

    fun sha256(vararg parts: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        for (p in parts) md.update(p)
        return md.digest()
    }

    fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean = MessageDigest.isEqual(a, b)

    fun zeroize(vararg arrays: ByteArray) {
        for (arr in arrays) arr.fill(0)
    }

    fun toUnsignedBytes(value: BigInteger, length: Int): ByteArray {
        require(value.signum() >= 0) { "Negative BigInteger cannot be converted to unsigned bytes" }
        val raw = value.toByteArray()
        val srcStart = if (raw.size > 1 && raw[0] == 0.toByte()) 1 else 0
        val effectiveLen = raw.size - srcStart
        require(effectiveLen <= length) { "Value requires $effectiveLen bytes, exceeds $length" }
        val out = ByteArray(length)
        System.arraycopy(raw, srcStart, out, length - effectiveLen, effectiveLen)
        return out
    }

    fun toMinimalUnsignedBytes(value: BigInteger): ByteArray {
        require(value.signum() >= 0) { "Negative BigInteger cannot be converted to unsigned bytes" }
        val byteLen = ((value.bitLength() + 7) / 8).coerceAtLeast(1)
        return toUnsignedBytes(value, byteLen)
    }

    fun fromUnsignedBytes(bytes: ByteArray): BigInteger = BigInteger(1, bytes)

    fun aes256IgeEncrypt(key: ByteArray, iv: ByteArray, plaintext: ByteArray): ByteArray {
        require(key.size == 32) { "AES-256 key must be 32 bytes" }
        require(iv.size == 32) { "IGE IV must be 32 bytes" }
        require(plaintext.size % 16 == 0) { "IGE plaintext must be a multiple of 16 bytes" }

        val cipher = Cipher.getInstance("AES/ECB/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"))
        val out = ByteArray(plaintext.size)
        val xPrev = iv.copyOfRange(0, 16)
        val yPrev = iv.copyOfRange(16, 32)
        val block = ByteArray(16)
        val encrypted = ByteArray(16)

        return try {
            var offset = 0
            while (offset < plaintext.size) {
                for (i in 0..15) block[i] = (plaintext[offset + i].toInt() xor xPrev[i].toInt()).toByte()
                cipher.update(block, 0, 16, encrypted, 0)
                for (i in 0..15) {
                    val c = (encrypted[i].toInt() xor yPrev[i].toInt()).toByte()
                    out[offset + i] = c
                    yPrev[i] = plaintext[offset + i]
                    xPrev[i] = c
                }
                offset += 16
            }
            out
        } finally {
            zeroize(xPrev, yPrev, block, encrypted)
        }
    }

    fun aes256IgeDecrypt(key: ByteArray, iv: ByteArray, ciphertext: ByteArray): ByteArray {
        require(key.size == 32) { "AES-256 key must be 32 bytes" }
        require(iv.size == 32) { "IGE IV must be 32 bytes" }
        require(ciphertext.size % 16 == 0) { "IGE ciphertext must be a multiple of 16 bytes" }

        val cipher = Cipher.getInstance("AES/ECB/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"))
        val out = ByteArray(ciphertext.size)
        val xPrev = iv.copyOfRange(0, 16)
        val yPrev = iv.copyOfRange(16, 32)
        val block = ByteArray(16)
        val decrypted = ByteArray(16)

        return try {
            var offset = 0
            while (offset < ciphertext.size) {
                for (i in 0..15) block[i] = (ciphertext[offset + i].toInt() xor yPrev[i].toInt()).toByte()
                cipher.update(block, 0, 16, decrypted, 0)
                for (i in 0..15) {
                    val p = (decrypted[i].toInt() xor xPrev[i].toInt()).toByte()
                    out[offset + i] = p
                    xPrev[i] = ciphertext[offset + i]
                    yPrev[i] = p
                }
                offset += 16
            }
            out
        } finally {
            zeroize(xPrev, yPrev, block, decrypted)
        }
    }

    data class KeyIv(val key: ByteArray, val iv: ByteArray) {
        override fun toString(): String = "[REDACTED]"
    }

    fun deriveKdf2(authKey: ByteArray, msgKey: ByteArray, fromServer: Boolean): KeyIv {
        require(authKey.size == 256) { "authKey must be 256 bytes" }
        require(msgKey.size == 16) { "msgKey must be 16 bytes" }
        val x = if (fromServer) 8 else 0
        val sliceA = authKey.copyOfRange(x, x + 36)
        val sliceB = authKey.copyOfRange(40 + x, 76 + x)
        var a = ByteArray(0)
        var b = ByteArray(0)
        return try {
            a = sha256(msgKey, sliceA)
            b = sha256(sliceB, msgKey)
            val aesKey = ByteArray(32)
            val aesIv = ByteArray(32)
            System.arraycopy(a, 0, aesKey, 0, 8)
            System.arraycopy(b, 8, aesKey, 8, 16)
            System.arraycopy(a, 24, aesKey, 24, 8)
            System.arraycopy(b, 0, aesIv, 0, 8)
            System.arraycopy(a, 8, aesIv, 8, 16)
            System.arraycopy(b, 24, aesIv, 24, 8)
            KeyIv(aesKey, aesIv)
        } finally {
            zeroize(sliceA, sliceB, a, b)
        }
    }

    fun computeMsgKey2(authKey: ByteArray, plaintextAndPadding: ByteArray, fromServer: Boolean): ByteArray {
        val x = if (fromServer) 8 else 0
        val keySlice = authKey.copyOfRange(88 + x, 120 + x)
        var large = ByteArray(0)
        return try {
            large = sha256(keySlice, plaintextAndPadding)
            large.copyOfRange(8, 24)
        } finally {
            zeroize(keySlice, large)
        }
    }

    fun computeTempDhKeyIv(newNonce: ByteArray, serverNonce: ByteArray): KeyIv {
        val h1 = sha1(newNonce, serverNonce)
        val h2 = sha1(serverNonce, newNonce)
        val h3 = sha1(newNonce, newNonce)
        return try {
            val key = ByteArray(32)
            val iv = ByteArray(32)
            System.arraycopy(h1, 0, key, 0, 20)
            System.arraycopy(h2, 0, key, 20, 12)
            System.arraycopy(h2, 12, iv, 0, 8)
            System.arraycopy(h3, 0, iv, 8, 20)
            System.arraycopy(newNonce, 0, iv, 28, 4)
            KeyIv(key, iv)
        } finally {
            zeroize(h1, h2, h3)
        }
    }

    fun xor(a: ByteArray, b: ByteArray): ByteArray {
        require(a.size == b.size) { "XOR inputs must have equal size" }
        return ByteArray(a.size) { i -> (a[i].toInt() xor b[i].toInt()).toByte() }
    }
}
