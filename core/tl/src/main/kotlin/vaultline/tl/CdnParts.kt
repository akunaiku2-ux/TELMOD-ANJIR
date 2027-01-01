/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.tl

import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * CDN part cryptography (Stage 4, M-4), following TDLib FileDownloader semantics:
 * parts fetched via upload.getCdnFile are AES-256-CTR encrypted; the per-part IV is the
 * redirect IV with the last 4 bytes replaced by the big-endian block index (offset/16).
 * Plaintext segments are verified against the redirect file hashes (SHA-256).
 */
object CdnParts {

    /** Bounded reupload attempts before giving up on a CDN part. */
    const val MAX_CDN_REUPLOADS: Int = 2

    fun shouldReupload(reuploadsUsed: Int): Boolean = reuploadsUsed < MAX_CDN_REUPLOADS

    /** IV for the part starting at [offset] (must be 16-aligned). */
    fun ivForOffset(baseIv: ByteArray, offset: Long): ByteArray {
        require(baseIv.size == 16) { "CDN IV must be 16 bytes, got ${baseIv.size}" }
        require(offset % 16L == 0L) { "CDN offset must be 16-aligned: $offset" }
        val iv = baseIv.copyOf()
        val block = offset ushr 4
        iv[12] = (block ushr 24).toByte()
        iv[13] = (block ushr 16).toByte()
        iv[14] = (block ushr 8).toByte()
        iv[15] = block.toByte()
        return iv
    }

    /**
     * AES-256-CTR decrypt (CTR is symmetric). Implemented over AES/ECB encrypt with a
     * 128-bit big-endian incrementing counter, matching OpenSSL/TDLib AesCtrState.
     */
    fun decrypt(encryptionKey: ByteArray, iv: ByteArray, ciphertext: ByteArray): ByteArray {
        require(encryptionKey.size == 32) { "CDN key must be 32 bytes, got ${encryptionKey.size}" }
        require(iv.size == 16) { "CDN IV must be 16 bytes, got ${iv.size}" }
        if (ciphertext.isEmpty()) return ByteArray(0)
        val cipher = Cipher.getInstance("AES/ECB/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(encryptionKey, "AES"))
        val out = ByteArray(ciphertext.size)
        val counter = iv.copyOf()
        var pos = 0
        while (pos < ciphertext.size) {
            val stream = cipher.doFinal(counter)
            val n = minOf(16, ciphertext.size - pos)
            for (i in 0 until n) {
                out[pos + i] = (ciphertext[pos + i].toInt() xor stream[i].toInt()).toByte()
            }
            pos += n
            increment(counter)
        }
        return out
    }

    private fun increment(counter: ByteArray) {
        for (i in 15 downTo 0) {
            counter[i]++
            if (counter[i].toInt() != 0) break
        }
    }

    /**
     * Decrypts one CDN part, verifies its SHA-256 against the redirect hash entry that
     * starts exactly at [offset] (when present and fully covered), and trims padding:
     * to [expectedPlainSize] when known, otherwise to the covering hash segment limit.
     *
     * @throws IllegalArgumentException on hash mismatch or malformed key/iv/offset.
     */
    fun decryptAndTrim(
        encryptionKey: ByteArray,
        encryptionIv: ByteArray,
        offset: Long,
        ciphertext: ByteArray,
        fileHashes: List<TgFileHash>,
        expectedPlainSize: Int?,
    ): ByteArray {
        val plain = decrypt(encryptionKey, ivForOffset(encryptionIv, offset), ciphertext)
        var end = plain.size
        if (expectedPlainSize != null && expectedPlainSize in 0..plain.size) {
            end = expectedPlainSize
        }
        val entry = fileHashes.firstOrNull { it.offset == offset }
        if (entry != null && entry.limit in 0..plain.size) {
            val segment = plain.copyOfRange(0, entry.limit)
            val digest = MessageDigest.getInstance("SHA-256").digest(segment)
            require(digest.contentEquals(entry.hash)) {
                "CDN part SHA-256 mismatch at offset $offset (limit ${entry.limit})"
            }
            if (entry.limit < end) end = entry.limit
        }
        return if (end == plain.size) plain else plain.copyOf(end)
    }
}
