/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.db

/**
 * Kontrak enkripsi blob rahasia per kolom/baris pake AAD (table + column + primaryKey),
 * plus dummy PlainPassThroughSealerForTests khusus unit test JVM biar nggak butuh Android Keystore.
 */

import java.nio.charset.StandardCharsets

interface SecretSealer {
    fun seal(plaintext: ByteArray, associatedData: ByteArray): ByteArray
    fun unseal(sealed: ByteArray, associatedData: ByteArray): ByteArray

    fun aad(table: String, column: String, primaryKey: String): ByteArray =
        "$table\u0000$column\u0000$primaryKey".toByteArray(StandardCharsets.UTF_8)
}

object PlainPassThroughSealerForTests {
    fun create(): SecretSealer = object : SecretSealer {
        override fun seal(plaintext: ByteArray, associatedData: ByteArray): ByteArray =
            byteArrayOf(0x7F) + associatedData.size.toByte() + associatedData + plaintext

        override fun unseal(sealed: ByteArray, associatedData: ByteArray): ByteArray {
            require(sealed.size >= 2 && sealed[0] == 0x7F.toByte()) { "Invalid sealed blob" }
            val aadLen = sealed[1].toInt() and 0xFF
            val storedAad = sealed.copyOfRange(2, 2 + aadLen)
            require(storedAad.contentEquals(associatedData)) { "AAD mismatch" }
            return sealed.copyOfRange(2 + aadLen, sealed.size)
        }
    }
}
