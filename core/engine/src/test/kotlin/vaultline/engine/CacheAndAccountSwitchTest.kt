/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.engine

/**
 * Pengujian JVM murni buat migrasi V006 (cache docs + viewer state), LRU eviction yang ngejaga Offline Pins & thumbnail, serta auto-clear cache pas tambah/ganti akun tanpa pernah nyentuh index.db, mtproto_sessions, atau bots.
 */

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import vaultline.client.MtprotoClientMetadata
import vaultline.db.FileViewerMeta
import vaultline.db.SecretSealer
import vaultline.db.VaultDatabase
import vaultline.model.CacheCategory
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream

class CacheAndAccountSwitchTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private val passThroughSealer = object : SecretSealer {
        override fun seal(plaintext: ByteArray, associatedData: ByteArray): ByteArray = plaintext.copyOf()
        override fun unseal(sealed: ByteArray, associatedData: ByteArray): ByteArray = sealed.copyOf()
    }

    private val noopStreams = object : LocalStreamProvider {
        override fun openInput(uri: String): InputStream = FileInputStream(File(uri))
        override fun openOutput(uri: String): OutputStream = FileOutputStream(File(uri))
    }

    @Test
    fun `v006 supports docs cache category, viewer meta, and pinned-safe LRU eviction`() = runBlocking {
        val root = tempFolder.newFolder("db_test")
        val cacheDir = tempFolder.newFolder("cache_test")
        val db = VaultDatabase(
            driver = BundledSQLiteDriver(),
            dbFile = File(root, "index.db"),
            backupDir = File(root, "backups"),
            sealer = passThroughSealer,
        )
        db.open()

        val pinnedMedia = File(cacheDir, "pinned.mp4").apply { writeBytes(ByteArray(2048)) }
        val oldMedia = File(cacheDir, "old.mp4").apply { writeBytes(ByteArray(4096)) }
        val thumbFile = File(cacheDir, "thumb.jpg").apply { writeBytes(ByteArray(1024)) }
        val docFile = File(cacheDir, "doc.pdf").apply { writeBytes(ByteArray(1024)) }

        db.upsertCacheEntry(pinnedMedia.absolutePath, CacheCategory.MEDIA, 2048L, isPinned = true, lastAccessedMs = 100L)
        db.upsertCacheEntry(oldMedia.absolutePath, CacheCategory.MEDIA, 4096L, isPinned = false, lastAccessedMs = 200L)
        db.upsertCacheEntry(thumbFile.absolutePath, CacheCategory.THUMBNAIL, 1024L, isPinned = false, lastAccessedMs = 300L)
        db.upsertCacheEntry(docFile.absolutePath, CacheCategory.DOCS, 1024L, isPinned = false, lastAccessedMs = 400L)

        val stats = db.getCacheStats(quotaBytes = 10L * 1024L * 1024L)
        assertEquals(2048L, stats.pinnedBytes)
        assertEquals(6144L, stats.categoryBytes[CacheCategory.MEDIA])
        assertEquals(1024L, stats.categoryBytes[CacheCategory.THUMBNAIL])
        assertEquals(1024L, stats.categoryBytes[CacheCategory.DOCS])

        val docId = vaultline.model.Uuids.randomString()
        val docItem = vaultline.model.FileItem(
            id = docId,
            parentId = null,
            name = "sample.pdf",
            isFolder = false,
            mimeType = "application/pdf",
            category = vaultline.model.FileCategory.DOCUMENT,
            sizeBytes = 1024L,
            modifiedMs = 1_000L,
            createdMs = 1_000L,
        )
        db.insertActiveFileWithParts(docItem, emptyList(), null, null)
        db.saveFileViewerMeta(FileViewerMeta(fileId = docId, lastPage = 7, pageCount = 42, rotationDeg = 90))
        val meta = db.loadFileViewerMeta(docId)
        assertNotNull(meta)
        assertEquals(7, meta?.lastPage)
        assertEquals(90, meta?.rotationDeg)

        val evicted = db.evictCacheLru(
            maxTotalBytes = 1500L,
            categoryMaxBytes = emptyMap(),
            keepThumbnailsWhenFull = true,
        )
        assertTrue(evicted.any { it.contains("old.mp4") })
        assertFalse(evicted.any { it.contains("pinned.mp4") })
        assertFalse(evicted.any { it.contains("thumb.jpg") })
        evicted.forEach { File(it).delete() }
        assertTrue(pinnedMedia.exists())
        assertTrue(thumbFile.exists())
        assertFalse(oldMedia.exists())
        db.close()
    }

    @Test
    fun `switching account auto-clears old cache while preserving index db and sessions`() = runBlocking {
        val filesRoot = tempFolder.newFolder("files_root")
        val cacheRoot = tempFolder.newFolder("cache_root")
        val manager = AccountEngineManager(
            driver = BundledSQLiteDriver(),
            sealer = passThroughSealer,
            appRootDir = filesRoot,
            appCacheRootDir = cacheRoot,
            streamProvider = noopStreams,
            clientMetadata = MtprotoClientMetadata(
                deviceModel = "Test",
                systemVersion = "Android 16",
                appVersion = "1.0.0",
                systemLangCode = "en",
                langCode = "en",
                langPack = "",
            ),
        )
        var hookCalled = false
        manager.beforeSwitchHook = { hookCalled = true }

        val firstEngine = manager.openInitial()
        val firstId = manager.activeAccount.value!!.accountId
        val mediaFile = File(firstEngine.mediaCacheDir(), "stream.mp4").apply { writeBytes(ByteArray(2048)) }
        val thumbFile = File(firstEngine.thumbsCacheDir(), "a1.jpg").apply { writeBytes(ByteArray(512)) }
        assertTrue(mediaFile.exists() && thumbFile.exists())
        val firstDbFile = File(filesRoot, "accounts/$firstId/index.db")
        assertTrue(firstDbFile.exists())

        manager.addAccount("Second Account", switchImmediately = true)
        assertTrue("beforeSwitchHook must run before account switch", hookCalled)
        assertFalse("old media cache must be wiped on switch", mediaFile.exists())
        assertFalse("old thumb cache must be wiped on switch", thumbFile.exists())
        assertTrue("index.db must NEVER be deleted on switch", firstDbFile.exists())
    }

    @Test
    fun `auth session and credentials survive importDump and engine restart`() = runBlocking {
        val dataRoot = tempFolder.newFolder("engine_data")
        val cacheRoot = tempFolder.newFolder("engine_cache")
        val spoolRoot = tempFolder.newFolder("engine_spool")
        val backupRoot = File(dataRoot, "backups")
        val dbFile = File(dataRoot, "index.db")
        val driver = BundledSQLiteDriver()

        val seedDb = VaultDatabase(driver, dbFile, backupRoot, passThroughSealer)
        seedDb.open()
        val key = ByteArray(256) { (it and 0xFF).toByte() }
        val keyId = ByteArray(8) { 7 }
        seedDb.saveSession("user", 999L, 2, key, keyId, 42L, 0L, isTestDc = false)
        seedDb.saveUserProfile(999L, "tester", "Test User", isPremium = false, homeDc = 2)
        seedDb.upsertChannel(vaultline.model.ChannelItem(channelId = 555L, accessHash = 111L, title = "Main", isSelected = true))
        val sealedApi = java.util.Base64.getEncoder().encodeToString("123456:0123456789abcdef0123456789abcdef".toByteArray(Charsets.UTF_8))
        seedDb.putSettingString("tg_api_sealed", sealedApi)
        seedDb.putSettingString("tg_use_test_dc", "false")
        seedDb.close()

        val engine1 = DriveEngine(
            database = VaultDatabase(driver, dbFile, backupRoot, passThroughSealer),
            sealer = passThroughSealer,
            dataDir = dataRoot,
            cacheDir = cacheRoot,
            spoolDir = spoolRoot,
            driver = driver,
            streamProvider = noopStreams,
        )
        engine1.open()
        assertEquals(vaultline.model.AuthStep.AUTHENTICATED, engine1.authState.value.step)
        assertEquals(999L, engine1.authState.value.userId)

        val dumpFile = File(dataRoot, "import.sql")
        dumpFile.writeText(
            """
            COPY teldrive.channels (channel_id, name, selected, user_id) FROM stdin;
            555	Main Imported	t	42
            \.
            COPY teldrive.files (id, name, kind, mime_type, size, user_id, status, parent_id, encryption, created_at, updated_at) FROM stdin;
            12345678-1234-1234-1234-1234567890ab	clip.mp4	file	video/mp4	1024	42	active	\N	f	2025-03-01 10:00:00+00	2025-03-01 10:00:00+00
            \.
            COPY teldrive.file_parts (file_id, part_no, channel_id, message_id, plain_size, stored_size, salt) FROM stdin;
            12345678-1234-1234-1234-1234567890ab	1	555	77	1024	1024	\N
            \.
            """.trimIndent() + "\n",
        )

        val report = engine1.importDump(dumpFile, selectedUserId = 42L)
        assertEquals(vaultline.model.ImportVerdict.PASSED_WITH_WARNINGS, report.verdict)
        assertTrue(report.sourceAccountMismatch)
        assertEquals(999L, report.activeAccountUserId)
        assertEquals(listOf(555L), report.boundChannelIds)
        assertEquals(vaultline.model.AuthStep.AUTHENTICATED, engine1.authState.value.step)
        assertEquals(999L, engine1.authState.value.userId)
        assertTrue(engine1.getDetail("12345678-1234-1234-1234-1234567890ab") != null)
        engine1.shutdown()

        // Simulate app close & cold reopen.
        val engine2 = DriveEngine(
            database = VaultDatabase(driver, dbFile, backupRoot, passThroughSealer),
            sealer = passThroughSealer,
            dataDir = dataRoot,
            cacheDir = cacheRoot,
            spoolDir = spoolRoot,
            driver = driver,
            streamProvider = noopStreams,
        )
        engine2.open()
        assertEquals(vaultline.model.AuthStep.AUTHENTICATED, engine2.authState.value.step)
        assertEquals(999L, engine2.authState.value.userId)
        assertTrue(engine2.hasApiCredentials())
        assertTrue(engine2.getDetail("12345678-1234-1234-1234-1234567890ab") != null)
        assertEquals(111L, engine2.channels().first { it.channelId == 555L }.accessHash)
        engine2.shutdown()
    }
}
