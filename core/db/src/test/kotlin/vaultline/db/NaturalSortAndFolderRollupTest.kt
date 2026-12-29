/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 */
package vaultline.db

/**
 * Tes regresi buat pengurutan nama natural (file2 < file10, file2 < file02 deterministik) dan rollup ukuran folder rekursif biar folder aktif selalu nunjukin total byte anak-anaknya sementara file sampah nggak ikut kehitung.
 */

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import vaultline.model.FileCategory
import vaultline.model.FileItem
import vaultline.model.NaturalNameComparator
import vaultline.model.SortDirection
import vaultline.model.SortField
import vaultline.model.SortSpec
import vaultline.model.Uuids
import java.io.File
import java.nio.file.Files

class NaturalSortAndFolderRollupTest {
    private class NoopSealer : SecretSealer {
        override fun seal(plaintext: ByteArray, associatedData: ByteArray): ByteArray = plaintext.copyOf()
        override fun unseal(sealed: ByteArray, associatedData: ByteArray): ByteArray = sealed.copyOf()
    }

    @Test
    fun naturalNameComparatorOrdersNumericRunsCorrectly() {
        val input = listOf("ep10.mkv", "ep2.mkv", "ep1.mkv", "ep02.mkv", "Episode 20.mkv", "Episode 3.mkv")
        val sorted = input.sortedWith(NaturalNameComparator)
        assertEquals(
            listOf("ep1.mkv", "ep2.mkv", "ep02.mkv", "ep10.mkv", "Episode 3.mkv", "Episode 20.mkv"),
            sorted,
        )
    }

    @Test
    fun listFilesNaturalSortAndFolderSizeRollupExcludeTrashed() = runTest {
        val dir = Files.createTempDirectory("vl_rollup_").toFile()
        val db = VaultDatabase(BundledSQLiteDriver(), File(dir, "rollup.db"), File(dir, "backups"), NoopSealer())
        db.open()
        try {
            val now = 1_700_000_000_000L
            val rootFolder = FileItem(Uuids.randomString(), null, "Series", true, "inode/directory", FileCategory.OTHER, 0L, now, now)
            val subFolder = FileItem(Uuids.randomString(), rootFolder.id, "Season 1", true, "inode/directory", FileCategory.OTHER, 0L, now, now)
            val ep10 = FileItem(Uuids.randomString(), subFolder.id, "ep10.mkv", false, "video/x-matroska", FileCategory.VIDEO, 300L, now, now)
            val ep2 = FileItem(Uuids.randomString(), subFolder.id, "ep2.mkv", false, "video/x-matroska", FileCategory.VIDEO, 200L, now, now)
            val trashed = FileItem(Uuids.randomString(), subFolder.id, "old.mkv", false, "video/x-matroska", FileCategory.VIDEO, 999L, now, now)

            db.insertActiveFileWithParts(rootFolder, emptyList(), null, null)
            db.insertActiveFileWithParts(subFolder, emptyList(), null, null)
            db.insertActiveFileWithParts(ep10, emptyList(), null, null)
            db.insertActiveFileWithParts(ep2, emptyList(), null, null)
            db.insertActiveFileWithParts(trashed, emptyList(), null, null)
            db.setTrashState(listOf(trashed.id), trashed = true)

            val page = db.listFiles(subFolder.id, SortSpec(SortField.NAME, SortDirection.ASC))
            assertEquals(listOf("ep2.mkv", "ep10.mkv"), page.items.map { it.name })

            db.recomputeFolderSizes()
            assertEquals(500L, db.getFileItem(subFolder.id)?.sizeBytes)
            assertEquals(500L, db.getFileItem(rootFolder.id)?.sizeBytes)
        } finally {
            db.close()
            dir.deleteRecursively()
        }
    }
}
