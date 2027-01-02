/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.platform

/**
 * Ngamanin rahasia lokal pake skema envelope encryption: master key 32-byte disegel XChaCha20Poly1305 terus dibungkus lagi sama AES/GCM di AndroidKeyStore (pakai StrongBox kalau HP lu support). Kalau file master.key.enc korup ya langsung gagal tegas daripada diam-diam ambyar.
 */

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.google.crypto.tink.subtle.XChaCha20Poly1305
import vaultline.db.SecretSealer
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class AndroidKeystoreSealer(private val context: Context) : SecretSealer {
    private val keyFile = File(context.filesDir, "master.key.enc")
    private val cipherAead: XChaCha20Poly1305 by lazy { XChaCha20Poly1305(loadOrCreateMasterKey()) }

    override fun seal(plaintext: ByteArray, associatedData: ByteArray): ByteArray {
        val ciphertext = cipherAead.encrypt(plaintext, associatedData)
        return byteArrayOf(FORMAT_VERSION) + ciphertext
    }

    override fun unseal(sealed: ByteArray, associatedData: ByteArray): ByteArray {
        require(sealed.isNotEmpty() && sealed[0] == FORMAT_VERSION) { "Unsupported sealed blob version" }
        val payload = sealed.copyOfRange(1, sealed.size)
        return cipherAead.decrypt(payload, associatedData)
    }

    @Synchronized
    private fun loadOrCreateMasterKey(): ByteArray {
        val wrappingKey = getOrCreateWrappingKey()
        if (keyFile.exists()) {
            val wrapped = keyFile.readBytes()
            require(wrapped.size > 12) { "Corrupt wrapped master key file" }
            val iv = wrapped.copyOfRange(0, 12)
            val ct = wrapped.copyOfRange(12, wrapped.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, wrappingKey, GCMParameterSpec(128, iv))
            return cipher.doFinal(ct)
        }
        val rawMaster = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, wrappingKey)
        val iv = cipher.iv
        val ct = cipher.doFinal(rawMaster)
        keyFile.parentFile?.mkdirs()
        val tmpFile = File(keyFile.parentFile, "${keyFile.name}.tmp")
        tmpFile.writeBytes(iv + ct)
        if (!tmpFile.renameTo(keyFile)) {
            tmpFile.copyTo(keyFile, overwrite = true)
            tmpFile.delete()
        }
        return rawMaster
    }

    private fun getOrCreateWrappingKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val hasStrongBox = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE)
        val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        if (hasStrongBox) {
            val strongBoxKey = runCatching {
                kg.init(buildWrappingKeySpec(useStrongBox = true))
                kg.generateKey()
            }.getOrNull()
            if (strongBoxKey != null) return strongBoxKey
        }
        kg.init(buildWrappingKeySpec(useStrongBox = false))
        return kg.generateKey()
    }

    private fun buildWrappingKeySpec(useStrongBox: Boolean): KeyGenParameterSpec {
        val builder = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
        if (useStrongBox && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            builder.setIsStrongBoxBacked(true)
        }
        return builder.build()
    }

    companion object {
        private const val FORMAT_VERSION: Byte = 0x01
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "vaultline_master_wrap_v1"
    }
}
