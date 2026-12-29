/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.db

/**
 * Pengujian migrasi V001 sampai V005, cetak versi SQLite bundled, merge LWW per kelompok field (rename vs bookmark nggak saling timpa), plus isolasi penuh dan migrasi index.db lama di AccountsRegistry.
 */

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.model.FileCategory
import vaultline.model.FileItem
import vaultline.model.Uuids
import java.io.File
import java.nio.file.Files
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

private class TestAesSealer : SecretSealer {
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

class ExtensionsAndLwwTest {
    @Test
    fun migrationV005AndPerFieldGroupLwwDoNotClobber() = runTest {
        val dir = Files.createTempDirectory("vl_lww_").toFile()
        try {
            val driver = BundledSQLiteDriver()
            val db = VaultDatabase(driver, File(dir, "index.db"), File(dir, "backups"), TestAesSealer())
            db.open()
            println("BUNDLED_SQLITE_VERSION=${db.sqliteVersion}")
            assertTrue(db.sqliteVersion.isNotBlank())

            val fileId = Uuids.randomString()
            val item = FileItem(
                id = fileId,
                parentId = null,
                name = "original.txt",
                isFolder = false,
                mimeType = "text/plain",
                category = FileCategory.DOCUMENT,
                sizeBytes = 42L,
                modifiedMs = 1_000L,
                createdMs = 1_000L,
            )
            db.insertActiveFileWithParts(item, emptyList(), null, null)

            // Device A renames at lamport=10
            db.applyRemoteSyncOpNoOutbox(
                kind = "Rename",
                targetId = fileId,
                lamportTs = 10L,
                name = "renamed_by_a.txt",
                parentId = null,
                bookmarked = null,
                viewPositionMs = null,
                viewDurationMs = null,
                originDeviceId = "dev_a",
            )
            // Device B bookmarks at lamport=10 (equal lamport, different group!)
            db.applyRemoteSyncOpNoOutbox(
                kind = "SetBookmark",
                targetId = fileId,
                lamportTs = 10L,
                name = null,
                parentId = null,
                bookmarked = true,
                viewPositionMs = null,
                viewDurationMs = null,
                originDeviceId = "dev_b",
            )
            // Stale rename from dev_a at lamport=5 must NOT win
            db.applyRemoteSyncOpNoOutbox(
                kind = "Rename",
                targetId = fileId,
                lamportTs = 5L,
                name = "stale.txt",
                parentId = null,
                bookmarked = null,
                viewPositionMs = null,
                viewDurationMs = null,
                originDeviceId = "dev_a",
            )

            val loaded = db.getFileItem(fileId)!!
            assertEquals("renamed_by_a.txt", loaded.name)
            assertTrue(loaded.bookmarked)
            assertEquals("app", loaded.sourceOrigin)
            assertEquals("none", loaded.encryptionFormat)
            db.close()
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun accountsRegistryMigratesLegacyDbAndIsolatesReadOnlyPerAccount() = runTest {
        val root = Files.createTempDirectory("vl_acc_root_").toFile()
        val cache = Files.createTempDirectory("vl_acc_cache_").toFile()
        try {
            val driver = BundledSQLiteDriver()
            val sealer = TestAesSealer()
            // Simulate legacy single-account index.db in root
            val legacyDbFile = File(root, "index.db")
            val legacyDb = VaultDatabase(driver, legacyDbFile, File(root, "backups"), sealer)
            legacyDb.open()
            val legacyId = Uuids.randomString()
            legacyDb.insertActiveFileWithParts(
                FileItem(legacyId, null, "legacy_200tb_ref.mkv", false, "video/x-matroska", FileCategory.VIDEO, 999L, 1L, 1L),
                emptyList(), null, null,
            )
            legacyDb.close()
            assertTrue(legacyDbFile.exists())

            val registry = AccountsRegistry(driver, root, cache)
            val primary = registry.open()
            assertFalse("Legacy index.db should be moved into isolated account folder", legacyDbFile.exists())
            val primaryPaths = registry.pathsFor(primary.accountId)
            assertTrue(primaryPaths.dbFile.exists())

            val primaryDb = VaultDatabase(driver, primaryPaths.dbFile, primaryPaths.backupsDir, sealer)
            primaryDb.open()
            assertEquals("legacy_200tb_ref.mkv", primaryDb.getFileItem(legacyId)?.name)
            assertTrue(primaryDb.getSettings().readOnlyMode)
            primaryDb.close()

            val second = registry.createAccount(displayName = "Work", setActive = false)
            assertNotEquals(primary.accountId, second.accountId)
            registry.updateAccountProfile(second.accountId, 123L, "work", "Work", true, readOnlyMode = false)
            val accounts = registry.listAccounts()
            assertEquals(2, accounts.size)
            assertTrue(accounts.first { it.accountId == primary.accountId }.readOnlyMode)
            assertFalse(accounts.first { it.accountId == second.accountId }.readOnlyMode)
            registry.close()
        } finally {
            root.deleteRecursively()
            cache.deleteRecursively()
        }
    }
}
