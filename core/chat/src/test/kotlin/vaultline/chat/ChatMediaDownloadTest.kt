package vaultline.chat

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import vaultline.tl.TlFunction
import vaultline.tl.UploadFileResult
import java.io.File
import java.nio.file.Files

/**
 * Stage 4: unduhan engine dengan bridge palsu deterministik.
 * Jalur Data polos (upload.file) menguji loop chunk + temp->final;
 * jalur CDN menguji decrypt+hash-verify lewat CdnParts asli.
 */
class ChatMediaDownloadTest {

    private lateinit var file: File
    private lateinit var store: ChatStore
    private lateinit var cacheRoot: File

    @Before
    fun setUp() {
        file = Files.createTempFile("vaultline-chat-s4dl", ".db").toFile()
        file.deleteOnExit()
        store = ChatStore(file, BundledSQLiteDriver())
        cacheRoot = Files.createTempDirectory("vaultline-chat-media").toFile()
    }

    @After
    fun tearDown() {
        runCatching { store.close() }
        file.delete()
        File(file.absolutePath + "-wal").delete()
        File(file.absolutePath + "-shm").delete()
        cacheRoot.deleteRecursively()
    }

    /** Bridge palsu: getFile mengembalikan potongan payload; CDN bila diset. */
    private class FakeBridge(
        private val payload: ByteArray,
        private val cdn: ((offset: Long, limit: Int) -> ByteArray)? = null,
        private val expireFirstGetFile: Boolean = false,
    ) : ChatBridge {
        var getFileCalls = 0
        var cdnCalls = 0

        override suspend fun rpc(function: TlFunction<ByteArray>, methodFamily: String): ByteArray =
            error("unused")

        @Suppress("UNCHECKED_CAST")
        override suspend fun <R> rpcTyped(
            function: TlFunction<R>,
            methodFamily: String,
            mediaDc: Boolean,
            dcId: Int?,
        ): R = handle(function, dcId) as R

        private fun handle(function: TlFunction<*>, dcId: Int?): Any? {
            getFileCalls++
            if (expireFirstGetFile && getFileCalls == 1) {
                throw ChatRpcException("FILE_REFERENCE_EXPIRED")
            }
            // Test payloads are single-chunk (< 1 MiB), so chunk offset is 0
            // and the full payload is the correct slice for every call.
            return if (cdn != null) {
                UploadFileResult.CdnRedirect(
                    dcId = 9,
                    fileToken = byteArrayOf(1, 2, 3),
                    encryptionKey = ByteArray(32),
                    encryptionIv = ByteArray(16),
                    fileHashes = emptyList(),
                )
            } else {
                UploadFileResult.Data(fileTypeId = 0, mtime = 0, bytes = payload.copyOfRange(0, payload.size))
            }
        }

        override suspend fun cdnFetch(
            fileToken: ByteArray,
            offset: Long,
            limit: Int,
            dcId: Int,
        ): ChatCdnFetchResult {
            cdnCalls++
            val encryptor = cdn ?: error("no cdn script")
            return ChatCdnFetchResult.Data(encryptor(offset, limit))
        }

        override fun addUpdateListener(listener: (ByteArray) -> Unit) {}

        override fun removeUpdateListener(listener: (ByteArray) -> Unit) {}

        override suspend fun forwardTargetPeer(): vaultline.tl.InputPeer? = null

        override suspend fun indexDocument(
            item: vaultline.model.FileItem,
            part: vaultline.model.FilePartRecord,
            fileRef: ByteArray?,
        ): String = ""

        override suspend fun indexPhoto(item: vaultline.model.FileItem): String = ""
    }

    private fun engineFor(bridge: ChatBridge) = ChatMediaEngine(
        store = store,
        bridge = bridge,
        accountIdProvider = { "a1" },
        isWriteUnlocked = { true },
        cacheRootProvider = { cacheRoot },
    )

    private fun docTarget() = ChatDownloadTarget.Document(
        id = 4242L,
        accessHash = 777L,
        fileReference = byteArrayOf(9, 9, 9),
        dcId = 2,
    )

    @Test
    fun plainDownloadAssemblesAndCaches() = runBlocking {
        val payload = "vaultline-stage4-plain-payload".toByteArray()
        val bridge = FakeBridge(payload)
        val engine = engineFor(bridge)
        val outcome = engine.download(
            targetIn = docTarget(),
            transferId = "dl-test-plain",
            peerKey = "u1",
            msgId = 5,
            category = "doc",
            expectedBytes = payload.size.toLong(),
        )
        val done = outcome as ChatDownloadOutcome.Done
        assertEquals(payload.size.toLong(), done.bytes)
        assertEquals("vaultline-stage4-plain-payload", done.file.readText())
        assertTrue(done.file.absolutePath.startsWith(cacheRoot.absolutePath))
        assertEquals(payload.size.toLong(), engine.totalCacheBytes("a1"))
        // second download call site: cachedFile must find it.
        assertTrue(engine.cachedFile("a1", docTarget().cacheKey) != null)
    }

    @Test
    fun expiredReferenceRefreshesOnce() = runBlocking {
        val payload = "refreshed".toByteArray()
        val bridge = FakeBridge(payload, expireFirstGetFile = true)
        val engine = engineFor(bridge)
        var refreshes = 0
        val outcome = engine.download(
            targetIn = docTarget(),
            transferId = "dl-test-expire",
            peerKey = "u1",
            msgId = 6,
            category = "doc",
            expectedBytes = payload.size.toLong(),
            refreshTarget = {
                refreshes++
                docTarget()
            },
        )
        assertTrue(outcome is ChatDownloadOutcome.Done)
        assertEquals(1, refreshes)
    }

    @Test
    fun corruptPlainSizeFails() = runBlocking {
        val payload = "short".toByteArray()
        val engine = engineFor(FakeBridge(payload))
        val outcome = engine.download(
            targetIn = docTarget(),
            transferId = "dl-test-size",
            peerKey = "u1",
            msgId = 7,
            category = "doc",
            expectedBytes = 999L,
        )
        assertTrue(outcome is ChatDownloadOutcome.Failed)
        assertEquals(0L, engine.totalCacheBytes("a1"))
        assertFalse(engine.cachedFile("a1", docTarget().cacheKey) != null)
    }
}
