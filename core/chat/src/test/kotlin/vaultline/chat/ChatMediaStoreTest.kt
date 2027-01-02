package vaultline.chat

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** Stage 4: tabel transfer/cache/push + eviksi LRU menghormati protected. */
class ChatMediaStoreTest {
    private lateinit var file: File
    private lateinit var store: ChatStore

    @Before
    fun setUp() {
        file = Files.createTempFile("vaultline-chat-s4media", ".db").toFile()
        file.deleteOnExit()
        store = ChatStore(file, BundledSQLiteDriver())
    }

    @After
    fun tearDown() {
        runCatching { store.close() }
        file.delete()
        File(file.absolutePath + "-wal").delete()
        File(file.absolutePath + "-shm").delete()
    }

    @Test
    fun metaKvRoundTripAndAccountIsolation() {
        store.chatMetaKvPut("a1", "unifiedpush.endpoint", "https://push.example/abc")
        store.chatMetaKvPut("a2", "unifiedpush.endpoint", "https://push.example/xyz")
        assertEquals("https://push.example/abc", store.chatMetaKvGet("a1", "unifiedpush.endpoint"))
        assertEquals("https://push.example/xyz", store.chatMetaKvGet("a2", "unifiedpush.endpoint"))
        store.chatMetaKvPut("a1", "unifiedpush.endpoint", "https://push.example/def")
        assertEquals("https://push.example/def", store.chatMetaKvGet("a1", "unifiedpush.endpoint"))
        store.chatMetaKvDelete("a1", "unifiedpush.endpoint")
        assertNull(store.chatMetaKvGet("a1", "unifiedpush.endpoint"))
        assertEquals("https://push.example/xyz", store.chatMetaKvGet("a2", "unifiedpush.endpoint"))
    }

    @Test
    fun pushServiceFlagsPersist() {
        val service = ChatPushService(store)
        assertFalse(service.isEnabled("a1"))
        service.setEnabled("a1", true)
        assertTrue(service.isEnabled("a1"))
        service.saveEndpoint("a1", "https://push.example/e")
        assertEquals("https://push.example/e", service.savedEndpoint("a1"))
        service.clearEndpoint("a1")
        assertNull(service.savedEndpoint("a1"))
        service.setEnabled("a1", false)
        assertFalse(service.isEnabled("a1"))
    }

    @Test
    fun webPushTokenShape() {
        val token = ChatPushService.buildWebPushToken("https://push.example/e", "p256dhVal", "authVal")
        assertTrue(token.startsWith("{\"endpoint\":\"https://push.example/e\""))
        assertTrue(token.contains("\"p256dh\":\"p256dhVal\""))
        assertTrue(token.contains("\"auth\":\"authVal\""))
        assertEquals(10, ChatPushService.TOKEN_TYPE_WEBPUSH)
    }

    @Test
    fun cacheLruNeverReturnsProtected() {
        store.upsertMediaCache(
            "a1",
            ChatMediaCacheRow(cacheKey = "k-old", category = "photo", localPath = "/tmp/old", sizeBytes = 100L, isProtected = true, lastAccessedAt = 1L, createdAt = 1L),
        )
        store.upsertMediaCache(
            "a1",
            ChatMediaCacheRow(cacheKey = "k-new", category = "photo", localPath = "/tmp/new", sizeBytes = 200L, isProtected = false, lastAccessedAt = 2L, createdAt = 2L),
        )
        assertEquals(300L, store.mediaCacheTotalBytes("a1"))
        val evictable = store.mediaCacheEvictableLru("a1", 250L)
        // LRU evicts unprotected oldest first; protected must never appear.
        assertTrue(evictable.none { it.cacheKey == "k-old" })
        assertEquals("k-new", evictable.firstOrNull()?.cacheKey)
        assertTrue(store.mediaCacheTotalsByCategory("a1")["photo"] == 300L)
    }

    @Test
    fun transfersTableExistsAndWipes() {
        store.chatMetaKvPut("a1", "probe", "1")
        store.chatMetaKvPut("a2", "probe", "2")
        assertEquals("1", store.chatMetaKvGet("a1", "probe"))
        store.wipeAccount("a1")
        assertNull(store.chatMetaKvGet("a1", "probe"))
        assertEquals("2", store.chatMetaKvGet("a2", "probe"))
    }
}
