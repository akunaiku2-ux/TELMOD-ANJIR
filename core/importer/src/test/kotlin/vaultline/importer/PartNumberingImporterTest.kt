/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.importer

/**
 * Tes importer pg_dump teldrive buat pastiin deteksi dinamis part_no 0-based vs 1-based jalan otomatis dan celah part tetap ke-record di ImportReport tanpa bikin validasi meledak.
 */

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.db.SecretSealer
import vaultline.db.VaultDatabase
import java.io.File
import java.nio.file.Files
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

private class ImporterTestSealer : SecretSealer {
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

class PartNumberingImporterTest {
    @Test
    fun zeroBasedPartNumbersAreNormalizedToOneBased() = runTest {
        val dir = Files.createTempDirectory("vl_imp_zero_").toFile()
        try {
            val dump = File(dir, "teldrive_zero.sql")
            dump.writeText(
                """
                COPY teldrive.files (id, name, kind, mime_type, size, user_id, status, parent_id, encryption, created_at, updated_at) FROM stdin;
                11111111-1111-1111-1111-111111111111	movie_zero.mkv	file	video/x-matroska	3000	100	active	\N	f	2025-01-01 00:00:00+00	2025-01-01 00:00:00+00
                22222222-2222-2222-2222-222222222222	doc_one.pdf	file	application/pdf	2000	100	active	\N	f	2025-01-01 00:00:00+00	2025-01-01 00:00:00+00
                \.
                COPY teldrive.file_parts (file_id, part_no, channel_id, message_id, plain_size, stored_size, salt) FROM stdin;
                11111111-1111-1111-1111-111111111111	0	2001	501	1000	1000	\N
                11111111-1111-1111-1111-111111111111	1	2001	502	1000	1000	\N
                11111111-1111-1111-1111-111111111111	2	2001	503	1000	1000	\N
                22222222-2222-2222-2222-222222222222	1	2001	601	1000	1000	\N
                22222222-2222-2222-2222-222222222222	2	2001	602	1000	1000	\N
                \.
                """.trimIndent() + "\n",
            )
            val driver = BundledSQLiteDriver()
            val sealer = ImporterTestSealer()
            val importer = TeldriveImporter(driver, sealer)
            val report = importer.importPlainDump(
                sourceFile = dump,
                stagingDbFile = File(dir, "staging.db"),
                targetDbFile = File(dir, "target.db"),
                backupDir = File(dir, "backups"),
                selectedUserId = 100L,
            )
            assertEquals(2L, report.filesImported)
            assertEquals(5L, report.partsImported)
            assertEquals(0L, report.filesWithPartGaps)
            assertTrue(report.zeroBasedPartFilesNormalized == 1L)
            assertEquals("mixed (normalized to 1-based)", report.partNumberingDetected)

            val db = VaultDatabase(driver, File(dir, "target.db"), File(dir, "backups"), sealer)
            db.open()
            val detailZero = db.getFileDetail("11111111-1111-1111-1111-111111111111")!!
            assertEquals(listOf(1, 2, 3), detailZero.parts.map { it.partNo })
            val detailOne = db.getFileDetail("22222222-2222-2222-2222-222222222222")!!
            assertEquals(listOf(1, 2), detailOne.parts.map { it.partNo })
            db.close()
        } finally {
            dir.deleteRecursively()
        }
    }
}
