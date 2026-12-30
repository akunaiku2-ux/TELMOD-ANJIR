/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.engine

/**
 * Test regresi buat ChannelScanner supaya halaman kosong (tanpa dokumen) nggak bikin scan berhenti kepagian
 * dan nama file split .001/.002 ke-group dengan bener.
 */

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.db.SecretSealer
import vaultline.db.VaultDatabase
import vaultline.model.ScanCandidateMessage
import java.io.File
import java.nio.file.Files

private class NoOpScannerSealer : SecretSealer {
    override fun seal(plaintext: ByteArray, associatedData: ByteArray): ByteArray = plaintext.copyOf()
    override fun unseal(sealed: ByteArray, associatedData: ByteArray): ByteArray = sealed.copyOf()
}

class ChannelScannerPaginationTest {
    @Test
    fun `scanChannel keeps paginating past empty-document page using oldestMessageId`() = runTest {
        val dir = Files.createTempDirectory("vl-scan-test").toFile()
        val db = VaultDatabase(BundledSQLiteDriver(), File(dir, "test.db"), File(dir, "backups"), NoOpScannerSealer())
        db.open()
        try {
            val scanner = ChannelScanner(db) { 1_000L }
            val calls = mutableListOf<Int>()
            val source = object : ChannelHistorySource {
                override suspend fun fetchDocumentPage(channelId: Long, offsetId: Int, limit: Int): Pair<List<ScanCandidateMessage>, Boolean> =
                    error("fetchHistoryPage should be preferred")

                override suspend fun fetchHistoryPage(channelId: Long, offsetId: Int, limit: Int): ChannelHistoryPage {
                    calls.add(offsetId)
                    return when (offsetId) {
                        0 -> ChannelHistoryPage(
                            documents = emptyList(),
                            rawMessageCount = 50,
                            oldestMessageId = 101,
                            hasMore = true,
                        )
                        101 -> ChannelHistoryPage(
                            documents = listOf(
                                ScanCandidateMessage(channelId, 80, 1L, 10L, 5, "movie.mkv.001", "application/octet-stream", 100L, 1_735_000_000),
                                ScanCandidateMessage(channelId, 79, 2L, 20L, 5, "movie.mkv.002", "application/octet-stream", 100L, 1_735_000_001),
                            ),
                            rawMessageCount = 22,
                            oldestMessageId = 79,
                            hasMore = false,
                        )
                        else -> ChannelHistoryPage(emptyList(), 0, null, false)
                    }
                }
            }

            val (groups, cursor) = scanner.scanChannel(channelId = 555L, source = source, maxPages = 5, pageSize = 50)
            assertEquals(listOf(0, 101), calls)
            assertEquals(1, groups.size)
            assertTrue(groups.first().isSplitArchive)
            assertEquals("movie.mkv", groups.first().displayName)
            assertEquals(200L, groups.first().totalBytes)
            assertEquals(72L, cursor.scannedCount)
            assertEquals(2L, cursor.foundCount)
            assertEquals(79, cursor.oldestMessageId)
            assertTrue(cursor.isComplete)
        } finally {
            db.close()
            dir.deleteRecursively()
        }
    }

    @Test
    fun `scanChannel stops cleanly when oldestMessageId stops advancing`() = runTest {
        val dir = Files.createTempDirectory("vl-scan-loop").toFile()
        val db = VaultDatabase(BundledSQLiteDriver(), File(dir, "test.db"), File(dir, "backups"), NoOpScannerSealer())
        db.open()
        try {
            val scanner = ChannelScanner(db) { 1_000L }
            var calls = 0
            val source = object : ChannelHistorySource {
                override suspend fun fetchDocumentPage(channelId: Long, offsetId: Int, limit: Int): Pair<List<ScanCandidateMessage>, Boolean> =
                    emptyList<ScanCandidateMessage>() to false

                override suspend fun fetchHistoryPage(channelId: Long, offsetId: Int, limit: Int): ChannelHistoryPage {
                    calls++
                    return ChannelHistoryPage(
                        documents = emptyList(),
                        rawMessageCount = 50,
                        oldestMessageId = 50,
                        hasMore = true,
                    )
                }
            }

            val (_, cursor) = scanner.scanChannel(channelId = 777L, source = source, maxPages = 10, pageSize = 50)
            assertEquals(2, calls)
            assertTrue(cursor.isComplete)
        } finally {
            db.close()
            dir.deleteRecursively()
        }
    }

    @Test
    fun `peer_access requires parent channel row in channels table`() = runTest {
        val dir = Files.createTempDirectory("vl-fk-test").toFile()
        val db = VaultDatabase(BundledSQLiteDriver(), File(dir, "test.db"), File(dir, "backups"), NoOpScannerSealer())
        db.open()
        try {
            val fkFailure = runCatching {
                db.savePeerAccess("user", 42L, 999001L, 123456L)
            }.exceptionOrNull()
            assertTrue("Expected FK failure before upsertChannel", fkFailure?.message?.contains("FOREIGN KEY", ignoreCase = true) == true)

            db.upsertChannel(
                vaultline.model.ChannelItem(
                    channelId = 999001L,
                    accessHash = 123456L,
                    title = "Discovered Channel",
                    isSelected = true,
                ),
            )
            db.savePeerAccess("user", 42L, 999001L, 123456L)
            assertEquals(123456L, db.loadPeerAccess("user", 42L, 999001L))
        } finally {
            db.close()
            dir.deleteRecursively()
        }
    }

    @Test
    fun `scanFromNewest discovers messages above lastMessageId while keeping oldestMessageId`() = runTest {
        val dir = Files.createTempDirectory("vl-scan-newest").toFile()
        val db = VaultDatabase(BundledSQLiteDriver(), File(dir, "test.db"), File(dir, "backups"), NoOpScannerSealer())
        db.open()
        try {
            val scanner = ChannelScanner(db) { 2_000L }
            val initialSource = object : ChannelHistorySource {
                override suspend fun fetchDocumentPage(channelId: Long, offsetId: Int, limit: Int) =
                    emptyList<ScanCandidateMessage>() to false

                override suspend fun fetchHistoryPage(channelId: Long, offsetId: Int, limit: Int) = ChannelHistoryPage(
                    documents = listOf(
                        ScanCandidateMessage(channelId, 20, 1L, 1L, 5, "old.pdf", "application/pdf", 500L, 1_735_000_000),
                    ),
                    rawMessageCount = 1,
                    oldestMessageId = 15,
                    hasMore = false,
                )
            }
            val (_, c1) = scanner.scanChannel(channelId = 888L, source = initialSource, maxPages = 3, pageSize = 50)
            assertEquals(20, c1.lastMessageId)
            assertEquals(15, c1.oldestMessageId)
            assertTrue(c1.isComplete)

            val newestSource = object : ChannelHistorySource {
                override suspend fun fetchDocumentPage(channelId: Long, offsetId: Int, limit: Int) =
                    emptyList<ScanCandidateMessage>() to false

                override suspend fun fetchHistoryPage(channelId: Long, offsetId: Int, limit: Int) = ChannelHistoryPage(
                    documents = listOf(
                        ScanCandidateMessage(channelId, 25, 2L, 2L, 5, "new.mp4", "video/mp4", 2048L, 1_735_000_100),
                        ScanCandidateMessage(channelId, 20, 1L, 1L, 5, "old.pdf", "application/pdf", 500L, 1_735_000_000),
                    ),
                    rawMessageCount = 2,
                    oldestMessageId = 20,
                    hasMore = true,
                )
            }
            val (newGroups, c2) = scanner.scanChannel(
                channelId = 888L,
                source = newestSource,
                maxPages = 3,
                pageSize = 50,
                scanFromNewest = true,
            )
            assertEquals(listOf("new.mp4"), newGroups.map { it.displayName })
            assertEquals(25, c2.lastMessageId)
            assertEquals(15, c2.oldestMessageId)
            assertTrue(c2.isComplete)
        } finally {
            db.close()
            dir.deleteRecursively()
        }
    }
}
