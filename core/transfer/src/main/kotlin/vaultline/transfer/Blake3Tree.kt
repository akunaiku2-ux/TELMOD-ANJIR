/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.transfer

/**
 * Pembungkus Blake3Digest BouncyCastle buat hashing blok 16 MiB per part sekaligus gabungin root hash file kosong maupun multi-part biar integritas upload/download gampang dicek.
 */

import org.bouncycastle.crypto.digests.Blake3Digest
import java.io.ByteArrayOutputStream

object Blake3Tree {
    const val BLOCK_SIZE_BYTES: Int = 16 * 1024 * 1024
    const val HASH_BYTES: Int = 32

    fun hashSingle(data: ByteArray, offset: Int = 0, length: Int = data.size - offset): ByteArray {
        val digest = Blake3Digest(HASH_BYTES * 8)
        if (length > 0) digest.update(data, offset, length)
        val out = ByteArray(HASH_BYTES)
        digest.doFinal(out, 0)
        return out
    }

    fun hashPartBlocks(partBytes: ByteArray): ByteArray {
        if (partBytes.isEmpty()) return ByteArray(0)
        val out = ByteArrayOutputStream()
        var offset = 0
        while (offset < partBytes.size) {
            val len = minOf(BLOCK_SIZE_BYTES, partBytes.size - offset)
            out.write(hashSingle(partBytes, offset, len))
            offset += len
        }
        return out.toByteArray()
    }

    fun rootHex(partBlockHashes: List<ByteArray>): String {
        val digest = Blake3Digest(HASH_BYTES * 8)
        for (h in partBlockHashes) {
            if (h.isNotEmpty()) digest.update(h, 0, h.size)
        }
        val out = ByteArray(HASH_BYTES)
        digest.doFinal(out, 0)
        return out.joinToString("") { "%02x".format(it) }
    }

    fun hashEmptyFileHex(): String = hashSingle(ByteArray(0)).joinToString("") { "%02x".format(it) }
}
