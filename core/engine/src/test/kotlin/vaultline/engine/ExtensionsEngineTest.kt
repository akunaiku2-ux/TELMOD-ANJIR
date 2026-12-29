/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.engine

/**
 * Tes fitur inti engine: round-trip TDE1 semua ukuran tepi plus O(1) RangeReader seek dan penolakan tamper, backup kunci TDKB (10k & 600k), codec konfigurasi VLCF, ChannelScanner dedup + grouping .001/.002, serta validasi AutoFolderTemplate.
 */

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.db.SecretSealer
import vaultline.db.VaultDatabase
import vaultline.model.AutoFolderTemplate
import vaultline.model.EncryptedConfigPayload
import vaultline.model.FilePartRecord
import vaultline.model.ScanCandidateMessage
import vaultline.stream.PartChunkFetcher
import vaultline.stream.PlainRangeInterceptor
import vaultline.stream.RangeReader
import java.io.File
import java.nio.file.Files
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

private class EngineTestSealer : SecretSealer {
    private val key = ByteArray(32).also { SecureRandom().nextBytes(it) }
    override fun seal(plaintext: ByteArray, associatedData: ByteArray): ByteArray {
        val nonce = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
        c.updateAAD(associatedData)
        return nonce + c.doFinal(plaintext)
    }
    override fun unseal(sealed: ByteArray, associatedData: ByteArray): ByteArray {
        val nonce = sealed.copyOfRange(0, 12)
        val ct = sealed.copyOfRange(12, sealed.size)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
        c.updateAAD(associatedData)
        return c.doFinal(ct)
    }
}

class ExtensionsEngineTest {
    @Test
    fun tde1RoundTripEdgeSizesAndO1RangeSeekAndTamperReject() {
        val key = Tde1Cipher.generateContentKey()
        val sizes = listOf(0, 1, 1_048_575, 1_048_576, 1_048_577, 3_670_016)
        for (sz in sizes) {
            val pt = ByteArray(sz) { (it * 29 + sz).toByte() }
            val ct = Tde1Cipher.encryptBytes(pt, key)
            assertEquals(Tde1Cipher.encryptedTotalSize(sz.toLong()), ct.size.toLong())
            assertArrayEquals(pt, Tde1Cipher.decryptBytes(ct, key))
        }

        // O(1) seek via RangeReader + PlainRangeInterceptor over 3.5 MiB encrypted file
        val bigPlain = ByteArray(3_670_016) { (it * 17 + 5).toByte() }
        val bigEnc = Tde1Cipher.encryptBytes(bigPlain, key)
        val part = FilePartRecord("f1", 1, 100L, 1, 1L, 1L, 2, bigEnc.size.toLong(), bigEnc.size.toLong(), "big.tde1")
        val fetcher = object : PartChunkFetcher {
            override fun fetchChunk(part: FilePartRecord, alignedOffset: Long, limit: Int): ByteArray {
                val end = (alignedOffset + limit).coerceAtMost(bigEnc.size.toLong()).toInt()
                return bigEnc.copyOfRange(alignedOffset.toInt(), end)
            }
        }
        val interceptor = object : PlainRangeInterceptor {
            override val plainTotalSize: Long = bigPlain.size.toLong()
            override fun readPlain(startInclusive: Long, length: Int, rawReader: (Long, Int) -> ByteArray): ByteArray =
                Tde1Cipher.readPlainRange(key, startInclusive, length, bigPlain.size.toLong(), bigEnc.size.toLong(), rawReader)
        }
        val reader = RangeReader(listOf(part), fetcher, interceptor = interceptor)
        val sliceStart = 2_100_000L
        val sliceLen = 5_001
        val readSlice = reader.readRange(sliceStart, sliceLen)
        assertArrayEquals(bigPlain.copyOfRange(sliceStart.toInt(), (sliceStart + sliceLen).toInt()), readSlice)

        // Tamper ciphertext byte -> must fail authentication
        val tampered = bigEnc.copyOf()
        tampered[tampered.size / 2] = (tampered[tampered.size / 2].toInt() xor 0xFF).toByte()
        var threw = false
        try {
            Tde1Cipher.decryptBytes(tampered, key)
        } catch (_: Exception) {
            threw = true
        }
        assertTrue("Tampered TDE1 stream must throw", threw)
    }

    @Test
    fun tdkbKeyBackupAndVlcfConfigRejectWrongPassphrase() {
        val key = Tde1Cipher.generateContentKey()
        val fastBlob = TdkbKeyBackup.sealKey(key, "secret123".toCharArray(), "hint", iterations = 10_000)
        val (unsealedFast, hint) = TdkbKeyBackup.unsealKey(fastBlob, "secret123".toCharArray())
        assertArrayEquals(key, unsealedFast)
        assertEquals("hint", hint)

        val defaultBlob = TdkbKeyBackup.sealKey(key, "strongpass".toCharArray(), "default600k")
        val (unsealedDefault, _) = TdkbKeyBackup.unsealKey(defaultBlob, "strongpass".toCharArray())
        assertArrayEquals(key, unsealedDefault)

        var wrongFailed = false
        try {
            TdkbKeyBackup.unsealKey(fastBlob, "wrongpass".toCharArray())
        } catch (_: Exception) {
            wrongFailed = true
        }
        assertTrue(wrongFailed)

        var boundsFailed = false
        try {
            TdkbKeyBackup.sealKey(key, "secret123".toCharArray(), "", iterations = 9_999)
        } catch (_: IllegalArgumentException) {
            boundsFailed = true
        }
        assertTrue(boundsFailed)

        // EncryptedConfigCodec (VLCF)
        val payload = EncryptedConfigPayload(exportedAtMs = 1_234L)
        val cfgBlob = EncryptedConfigCodec.exportConfig(payload, "cfgpass123".toCharArray(), iterations = 10_000)
        assertEquals(1_234L, EncryptedConfigCodec.importConfig(cfgBlob, "cfgpass123".toCharArray()).exportedAtMs)
        var cfgWrong = false
        try {
            EncryptedConfigCodec.importConfig(cfgBlob, "badpass123".toCharArray())
        } catch (_: Exception) {
            cfgWrong = true
        }
        assertTrue(cfgWrong)
    }

    @Test
    fun channelScannerGroupsSplitsDedupsAndTagsImportedChannel() = runTest {
        val dir = Files.createTempDirectory("vl_scan_").toFile()
        try {
            val db = VaultDatabase(BundledSQLiteDriver(), File(dir, "index.db"), File(dir, "backups"), EngineTestSealer())
            db.open()
            val scanner = ChannelScanner(db)
            val msgs = listOf(
                ScanCandidateMessage(99L, 10, 1L, 1L, 2, "archive.zip.001", "application/octet-stream", 100L, 1000),
                ScanCandidateMessage(99L, 11, 2L, 2L, 2, "archive.zip.002", "application/octet-stream", 120L, 1001),
                ScanCandidateMessage(99L, 12, 3L, 3L, 2, "photo.jpg", "image/jpeg", 50L, 1002),
            )
            val src = object : ChannelHistorySource {
                override suspend fun fetchDocumentPage(channelId: Long, offsetId: Int, limit: Int) = msgs to false
            }
            val (groups, cursor) = scanner.scanChannel(99L, src)
            assertEquals(2, groups.size)
            assertEquals(3L, cursor.foundCount)
            assertTrue(groups.any { it.isSplitArchive && it.displayName == "archive.zip" && it.parts.size == 2 })

            val imported = scanner.importSelectedGroups(groups)
            assertEquals(2, imported)
            val listed = db.listFiles(null).items
            assertTrue(listed.all { it.sourceOrigin == "imported_channel" })

            // Re-scan must find 0 duplicates!
            val (groups2, _) = scanner.scanChannel(99L, src)
            assertEquals(0, groups2.size)
            db.close()
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun autoFolderTemplateValidatesAndExpandsSafely() {
        assertTrue(AutoFolderTemplate.validate("Backups/{device}/{yyyy}/{mm}"))
        assertFalse(AutoFolderTemplate.validate("../escape/{device}"))
        assertFalse(AutoFolderTemplate.validate("Backups/{unknown}"))
        val segs = AutoFolderTemplate.expand(
            "Backups/{device}/{yyyy}/{mm}",
            deviceName = "Pixel 9",
            year = 2026,
            month = 12,
            day = 28,
            itemName = "clip.mp4",
            mimeType = "video/mp4",
            sortByMime = true,
        )
        assertEquals(listOf("Backups", "Pixel 9", "2026", "12", "Videos"), segs)
    }
}
