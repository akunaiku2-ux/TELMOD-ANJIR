/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.importer

/**
 * Regression test buat error SQLite FK 787 waktu migrasi Teldrive: folder kebalik urutannya, parent_id hilang/self-ref/siklus A<->B, dua channel sama-sama selected, sampai UUID huruf gede-kecil.
 */

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.db.SecretSealer
import vaultline.db.VaultDatabase
import vaultline.model.ImportVerdict
import java.io.File
import java.nio.file.Files
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

private class FkTestSealer : SecretSealer {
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

class TeldriveImporterFkTest {

    @Test
    fun nestedFoldersInReverseOrderAndOrphanOrCyclicParentsPassWithoutFkError() = runTest {
        val dir = Files.createTempDirectory("vl_imp_fk_").toFile()
        try {
            val dump = File(dir, "teldrive_fk.sql")
            dump.writeText(
                """
                COPY teldrive.channels (channel_id, name, selected, user_id) FROM stdin;
                2001	Primary Archive	t	100
                2002	Backup Archive	t	100
                \.
                COPY teldrive.files (id, name, kind, mime_type, size, user_id, status, parent_id, encryption, created_at, updated_at) FROM stdin;
                33333333-3333-3333-3333-333333333333	grandchild_file.bin	file	application/octet-stream	1024	100	active	22222222-2222-2222-2222-222222222222	f	2025-01-01 00:00:00+00	2025-01-01 00:00:00+00
                22222222-2222-2222-2222-222222222222	child_folder	folder	application/x-directory	0	100	active	11111111-1111-1111-1111-111111111111	f	2025-01-01 00:00:00+00	2025-01-01 00:00:00+00
                11111111-1111-1111-1111-111111111111	root_folder	folder	application/x-directory	0	100	active	\N	f	2025-01-01 00:00:00+00	2025-01-01 00:00:00+00
                44444444-4444-4444-4444-444444444444	orphan_parent.txt	file	text/plain	100	100	active	99999999-9999-9999-9999-999999999999	f	2025-01-01 00:00:00+00	2025-01-01 00:00:00+00
                55555555-5555-5555-5555-555555555555	self_ref_folder	folder	application/x-directory	0	100	active	55555555-5555-5555-5555-555555555555	f	2025-01-01 00:00:00+00	2025-01-01 00:00:00+00
                66666666-6666-6666-6666-666666666666	cycle_a	folder	application/x-directory	0	100	active	77777777-7777-7777-7777-777777777777	f	2025-01-01 00:00:00+00	2025-01-01 00:00:00+00
                77777777-7777-7777-7777-777777777777	cycle_b	folder	application/x-directory	0	100	active	66666666-6666-6666-6666-666666666666	f	2025-01-01 00:00:00+00	2025-01-01 00:00:00+00
                AAAAAAAA-AAAA-AAAA-AAAA-AAAAAAAAAAAA	mixed_case.mkv	file	video/x-matroska	500	100	active	\N	f	2025-01-01 00:00:00+00	2025-01-01 00:00:00+00
                \.
                COPY teldrive.file_parts (file_id, part_no, channel_id, message_id, plain_size, stored_size, salt) FROM stdin;
                33333333-3333-3333-3333-333333333333	1	2001	101	1024	1024	\N
                44444444-4444-4444-4444-444444444444	1	2001	102	100	100	\N
                aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa	1	2002	103	500	500	\N
                \.
                COPY teldrive.file_bookmarks (file_id) FROM stdin;
                aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa
                \.
                """.trimIndent() + "\n",
            )

            val driver = BundledSQLiteDriver()
            val sealer = FkTestSealer()
            val importer = TeldriveImporter(driver, sealer)
            val targetDbFile = File(dir, "target.db")
            val backupDir = File(dir, "backups")
            val report = importer.importPlainDump(
                sourceFile = dump,
                stagingDbFile = File(dir, "staging.db"),
                targetDbFile = targetDbFile,
                backupDir = backupDir,
                selectedUserId = 100L,
            )

            assertEquals(ImportVerdict.PASSED_WITH_WARNINGS, report.verdict)
            assertTrue("Expected zero errors but got: ${report.errors}", report.errors.isEmpty())
            assertEquals(2L, report.channelsImported)
            assertEquals(5L, report.foldersImported)
            assertEquals(3L, report.filesImported)
            assertEquals(3L, report.partsImported)
            assertTrue(report.warnings.any { it.contains("Detached") })

            val db = VaultDatabase(driver, targetDbFile, backupDir, sealer)
            db.open()
            assertEquals("22222222-2222-2222-2222-222222222222", db.getFileDetail("33333333-3333-3333-3333-333333333333")!!.item.parentId)
            assertEquals("11111111-1111-1111-1111-111111111111", db.getFileDetail("22222222-2222-2222-2222-222222222222")!!.item.parentId)
            assertNull(db.getFileDetail("44444444-4444-4444-4444-444444444444")!!.item.parentId)
            assertNull(db.getFileDetail("55555555-5555-5555-5555-555555555555")!!.item.parentId)

            val mixedDetail = db.getFileDetail("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa")!!
            assertEquals(1, mixedDetail.parts.size)
            assertTrue(mixedDetail.item.bookmarked)

            assertEquals(2, db.listChannels().size)
            assertEquals(1, db.listChannels().count { it.isSelected })

            var fkViolations = 0
            db.inTransaction { conn ->
                conn.execSQL("PRAGMA foreign_keys = ON")
                conn.prepare("PRAGMA foreign_key_check").use { s ->
                    while (s.step()) fkViolations++
                }
            }
            assertEquals(0, fkViolations)
            db.close()
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun importIntoExistingVaultPreservesSessionAndHandlesDuplicatesAndShortOffsets() = runTest {
        val dir = Files.createTempDirectory("vl_imp_merge_").toFile()
        try {
            val driver = BundledSQLiteDriver()
            val sealer = FkTestSealer()
            val targetDbFile = File(dir, "index.db")
            val backupDir = File(dir, "backups")

            // Seed an already signed-in vault with API credentials, MTProto session, and channel access_hash.
            val seedDb = VaultDatabase(driver, targetDbFile, backupDir, sealer)
            seedDb.open()
            seedDb.putSettingString("tg_api_sealed", "sealed-api-placeholder")
            seedDb.putSettingString("tg_use_test_dc", "false")
            seedDb.saveUserProfile(
                userId = 777L,
                username = "vault_owner",
                displayName = "Vault Owner",
                isPremium = true,
                homeDc = 5,
            )
            val dummyKey = ByteArray(256) { (it and 0xFF).toByte() }
            val dummyKeyId = ByteArray(8) { (it + 1).toByte() }
            seedDb.saveSession("user", 777L, 5, dummyKey, dummyKeyId, 123456L, 0L, isTestDc = false)
            seedDb.upsertChannel(
                vaultline.model.ChannelItem(
                    channelId = 2001L,
                    accessHash = 987654321L,
                    title = "Existing Primary",
                    isSelected = true,
                ),
            )
            seedDb.close()

            val dump = File(dir, "teldrive_dupes.sql")
            dump.writeText(
                """
                COPY teldrive.channels (channel_id, name, selected, user_id) FROM stdin;
                2001	Imported Primary	t	100
                2002	New Archive	t	100
                \.
                COPY teldrive.files (id, name, kind, mime_type, size, user_id, status, parent_id, encryption, created_at, updated_at) FROM stdin;
                aaaaaaaa-1111-1111-1111-111111111111	movie.mp4	file	video/mp4	2048	100	active	\N	f	2025-02-01 12:00:00+07	2025-02-01 12:00:00+07
                bbbbbbbb-2222-2222-2222-222222222222	movie.mp4	file	video/mp4	4096	100	active	\N	f	2025-02-01 12:05:00+00	2025-02-01 12:05:00
                \.
                COPY teldrive.file_parts (file_id, part_no, channel_id, message_id, plain_size, stored_size, salt) FROM stdin;
                aaaaaaaa-1111-1111-1111-111111111111	1	2001	10	2048	2048	\N
                aaaaaaaa-1111-1111-1111-111111111111	1	2001	10	2048	2048	\N
                bbbbbbbb-2222-2222-2222-222222222222	1	2002	20	4096	4096	\N
                \.
                """.trimIndent() + "\n",
            )

            val report = TeldriveImporter(driver, sealer).importPlainDump(
                sourceFile = dump,
                stagingDbFile = File(dir, "staging.db"),
                targetDbFile = targetDbFile,
                backupDir = backupDir,
                selectedUserId = 100L,
            )

            assertTrue("Expected no errors, got: ${report.errors}", report.errors.isEmpty())
            assertEquals(2L, report.filesImported)
            assertEquals(2L, report.partsImported)

            val checkDb = VaultDatabase(driver, targetDbFile, backupDir, sealer)
            checkDb.open()
            assertEquals("sealed-api-placeholder", checkDb.getSettingString("tg_api_sealed"))
            val profile = checkDb.loadUserProfile()!!
            assertEquals(777L, profile.userId)
            assertEquals("vault_owner", profile.username)
            assertEquals(5, profile.homeDc)
            assertTrue(profile.isPremium)
            val session = checkDb.loadSession("user", 777L, 5, isTestDc = false)
            assertTrue("MTProto session must survive import", session != null)
            val ch2001 = checkDb.listChannels().first { it.channelId == 2001L }
            assertEquals(987654321L, ch2001.accessHash)
            assertTrue(ch2001.isSelected)
            assertEquals(1, checkDb.listChannels().count { it.isSelected })
            assertTrue(checkDb.getFileDetail("aaaaaaaa-1111-1111-1111-111111111111") != null)
            assertTrue(checkDb.getFileDetail("bbbbbbbb-2222-2222-2222-222222222222") != null)

            var fkViolations = 0
            checkDb.inTransaction { conn ->
                conn.execSQL("PRAGMA foreign_keys = ON")
                conn.prepare("PRAGMA foreign_key_check").use { s ->
                    while (s.step()) fkViolations++
                }
            }
            assertEquals(0, fkViolations)
            checkDb.close()
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun importWhenIndexChannelIsSelectedDoesNotThrowUniqueConstraint2067() = runTest {
        val dir = Files.createTempDirectory("vl_imp_idx_sel_").toFile()
        try {
            val driver = BundledSQLiteDriver()
            val sealer = FkTestSealer()
            val targetDbFile = File(dir, "index.db")
            val backupDir = File(dir, "backups")

            // Exact crash scenario from screenshot: user's index_channel_id holds is_selected = 1.
            val seedDb = VaultDatabase(driver, targetDbFile, backupDir, sealer)
            seedDb.open()
            seedDb.saveUserProfile(
                userId = 777L,
                username = "vault_owner",
                displayName = "Vault Owner",
                isPremium = false,
                homeDc = 5,
            )
            seedDb.upsertChannel(
                vaultline.model.ChannelItem(
                    channelId = 9001L,
                    accessHash = 555555L,
                    title = "Vaultline Index",
                    isSelected = true,
                ),
            )
            seedDb.setIndexChannel(9001L, 555555L)
            seedDb.close()

            val dump = File(dir, "teldrive_pg.sql")
            dump.writeText(
                """
                COPY teldrive.channels (channel_id, name, selected, user_id) FROM stdin;
                2001	Imported Storage A	f	777
                2002	Imported Storage B	t	777
                2002		t	777
                \.
                COPY teldrive.files (id, name, kind, mime_type, size, user_id, status, parent_id, encryption, created_at, updated_at) FROM stdin;
                cccccccc-3333-3333-3333-333333333333	video.mkv	file	video/x-matroska	4096	777	active	\N	f	2025-03-01 10:00:00+00	2025-03-01 10:00:00+00
                \.
                COPY teldrive.file_parts (file_id, part_no, channel_id, message_id, plain_size, stored_size, salt) FROM stdin;
                cccccccc-3333-3333-3333-333333333333	1	2002	55	4096	4096	\N
                \.
                """.trimIndent() + "\n",
            )

            val report = TeldriveImporter(driver, sealer).importPlainDump(
                sourceFile = dump,
                stagingDbFile = File(dir, "staging.db"),
                targetDbFile = targetDbFile,
                backupDir = backupDir,
                selectedUserId = 777L,
            )

            assertTrue("Expected zero errors (no SQLite 2067), got: ${report.errors}", report.errors.isEmpty())
            assertEquals(2L, report.channelsImported)
            assertEquals(1L, report.filesImported)
            assertEquals(1L, report.partsImported)

            val checkDb = VaultDatabase(driver, targetDbFile, backupDir, sealer)
            checkDb.open()
            val channels = checkDb.listChannels()
            assertEquals(3, channels.size)
            assertEquals(1, channels.count { it.isSelected })
            val selectedCh = channels.first { it.isSelected }
            assertEquals(2002L, selectedCh.channelId)
            assertEquals("Imported Storage B", selectedCh.title)
            val idxCh = channels.first { it.channelId == 9001L }
            assertTrue(idxCh.isIndexChannel)
            assertEquals(555555L, idxCh.accessHash)
            checkDb.close()
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun importWithOnlyFilePartsChannelsWhenIndexChannelIsSelectedDoesNotThrow2067() = runTest {
        val dir = Files.createTempDirectory("vl_imp_parts_only_").toFile()
        try {
            val driver = BundledSQLiteDriver()
            val sealer = FkTestSealer()
            val targetDbFile = File(dir, "index.db")
            val backupDir = File(dir, "backups")

            val seedDb = VaultDatabase(driver, targetDbFile, backupDir, sealer)
            seedDb.open()
            seedDb.upsertChannel(
                vaultline.model.ChannelItem(
                    channelId = 9001L,
                    accessHash = 123456L,
                    title = "Index Only",
                    isSelected = true,
                ),
            )
            seedDb.setIndexChannel(9001L, 123456L)
            seedDb.close()

            // No channels rows in dump; channel 3003 only appears in file_parts.
            val dump = File(dir, "teldrive_no_channels.sql")
            dump.writeText(
                """
                COPY teldrive.files (id, name, kind, mime_type, size, user_id, status, parent_id, encryption, created_at, updated_at) FROM stdin;
                dddddddd-4444-4444-4444-444444444444	archive.zip	file	application/zip	1024	777	active	\N	f	2025-03-01 10:00:00+00	2025-03-01 10:00:00+00
                \.
                COPY teldrive.file_parts (file_id, part_no, channel_id, message_id, plain_size, stored_size, salt) FROM stdin;
                dddddddd-4444-4444-4444-444444444444	1	3003	77	1024	1024	\N
                \.
                """.trimIndent() + "\n",
            )

            val report = TeldriveImporter(driver, sealer).importPlainDump(
                sourceFile = dump,
                stagingDbFile = File(dir, "staging.db"),
                targetDbFile = targetDbFile,
                backupDir = backupDir,
                selectedUserId = 777L,
            )

            assertTrue("Expected zero errors (no SQLite 2067), got: ${report.errors}", report.errors.isEmpty())
            val checkDb = VaultDatabase(driver, targetDbFile, backupDir, sealer)
            checkDb.open()
            val channels = checkDb.listChannels()
            assertEquals(2, channels.size)
            assertEquals(1, channels.count { it.isSelected })
            assertEquals(3003L, channels.first { it.isSelected }.channelId)
            checkDb.close()
        } finally {
            dir.deleteRecursively()
        }
    }
}
