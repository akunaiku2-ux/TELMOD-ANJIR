/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.chat

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import vaultline.tl.ChatUserFull
import vaultline.tl.TgPeerKind
import java.io.File
import java.nio.file.Files
import java.util.Base64

class ChatSaveServiceTest {
    private lateinit var file: File
    private lateinit var store: ChatStore
    private lateinit var bridge: FakeChatBridge
    private lateinit var service: ChatSaveService

    @Before
    fun setUp() {
        file = Files.createTempFile("vaultline-chat-save", ".db").toFile()
        file.deleteOnExit()
        store = ChatStore(file, BundledSQLiteDriver())
        bridge = FakeChatBridge()
        service = ChatSaveService(store, bridge, { "A" })
        store.upsertUser("A", ChatUserFull(id = 42L, accessHash = 4242L, firstName = "Budi"))
    }

    @After
    fun tearDown() {
        runCatching { store.close() }
        file.delete()
        File(file.absolutePath + "-wal").delete()
        File(file.absolutePath + "-shm").delete()
    }

    private fun docRow(msgId: Int = 7, peerKey: String = "u42") = ChatMessageRow(
        peerKey = peerKey,
        msgId = msgId,
        date = 1_700_000_100,
        text = "video",
        mediaKind = "video",
        docId = 555L,
        docAccessHash = 666L,
        docName = "film.mp4",
        docMime = "video/mp4",
        docSize = 1234L,
        docDcId = 2,
        docFileRefB64 = Base64.getEncoder().encodeToString(byteArrayOf(1, 2, 3)),
    )

    @Test
    fun localIndexWorksWhileDriveLockedAndIsIdempotent() = runBlocking {
        store.upsertMessages("A", listOf(docRow()))
        bridge.driveUnlocked = false
        val first = service.save("u42", 7, ChatSaveMode.LOCAL_INDEX_ONLY)
        assertEquals(1, bridge.indexedDocs.size)
        val (item, part, ref) = bridge.indexedDocs.single()
        assertEquals(first.itemId, item.id)
        assertEquals(555L, part.tgDocId)
        assertEquals(666L, part.tgAccessHash)
        assertEquals(1234L, part.plainSize)
        assertArrayEquals(byteArrayOf(1, 2, 3), ref)
        assertEquals(0, bridge.rpcCounts.values.sum())
        // Kedua: sudah tersimpan -> tidak ada panggilan indeks ulang.
        val second = service.save("u42", 7, ChatSaveMode.LOCAL_INDEX_ONLY)
        assertTrue(second.alreadySaved)
        assertEquals(1, bridge.indexedDocs.size)
        assertEquals(first.itemId, store.loadMessage("A", "u42", 7)?.savedToVaultlineRef)
    }

    @Test
    fun forwardDeniedWhileDriveLockedWithoutLocalFallback() = runBlocking {
        store.upsertMessages("A", listOf(docRow()))
        bridge.driveUnlocked = false
        try {
            service.save("u42", 7, ChatSaveMode.FORWARD_TO_STORAGE)
            fail("forward harus ditolak saat Drive terkunci")
        } catch (expected: ChatSaveException.DriveLocked) {
            // diharapkan
        }
        assertEquals(0, bridge.rpcCounts.values.sum())
        assertTrue(bridge.indexedDocs.isEmpty())
        assertNull(store.loadMessage("A", "u42", 7)?.savedToVaultlineRef)
    }

    @Test
    fun forwardWhenUnlockedIndexesResultInStorageChannel() = runBlocking {
        store.upsertMessages("A", listOf(docRow()))
        bridge.driveUnlocked = true
        bridge.targetPeer = vaultline.tl.InputPeer.Channel(999L, 777L)
        bridge.rpcHandler = {
            ChatTlTestEncoder.updatesFrame(
                listOf(
                    ChatTlTestEncoder.updateNewMessage(
                        ChatTlTestEncoder.documentMessage(
                            id = 77,
                            peer = ChatTlTestEncoder.peerChannel(999L),
                        ),
                        pts = 5,
                    ),
                ),
            )
        }
        val result = service.save("u42", 7, ChatSaveMode.FORWARD_TO_STORAGE)
        assertTrue(result.forwarded)
        assertEquals(1, bridge.indexedDocs.size)
        val part = bridge.indexedDocs.single().second
        assertEquals(999L, part.channelId)
        assertEquals(77, part.messageId)
        assertEquals(result.itemId, store.loadMessage("A", "u42", 7)?.savedToVaultlineRef)
    }

    @Test
    fun forwardWithoutStorageChannelIsDeniedHonestly() = runBlocking {
        store.upsertMessages("A", listOf(docRow()))
        bridge.driveUnlocked = true
        bridge.targetPeer = null
        try {
            service.save("u42", 7, ChatSaveMode.FORWARD_TO_STORAGE)
            fail("forward tanpa channel penyimpanan harus ditolak")
        } catch (expected: ChatSaveException.NoStorageChannel) {
            // diharapkan
        }
        assertEquals(0, bridge.rpcCounts.values.sum())
    }

    @Test
    fun photoIndexesWithoutDocumentPartAndTextIsNotMedia() = runBlocking {
        val photo = ChatMessageRow(
            peerKey = "u42", msgId = 8, date = 1_700_000_100, mediaKind = "photo",
            photoId = 909L, photoName = "photo_909.jpg", photoWidth = 800, photoHeight = 600,
        )
        val text = ChatMessageRow(peerKey = "u42", msgId = 9, date = 1_700_000_100, text = "halo")
        store.upsertMessages("A", listOf(photo, text))
        service.save("u42", 8, ChatSaveMode.LOCAL_INDEX_ONLY)
        assertEquals(1, bridge.indexedPhotos.size)
        assertTrue(bridge.indexedDocs.isEmpty())
        try {
            service.save("u42", 9, ChatSaveMode.LOCAL_INDEX_ONLY)
            fail("teks bukan media")
        } catch (expected: ChatSaveException.NotMedia) {
            // diharapkan
        }
    }

    @Test
    fun autoSaveLocalIsIdempotentAndAdvancesCursor() = runBlocking {
        store.upsertMessages(
            "A",
            listOf(
                docRow(msgId = 1),
                ChatMessageRow(peerKey = "u42", msgId = 2, date = 1_700_000_101, text = "teks saja"),
                docRow(msgId = 3),
            ),
        )
        store.saveAutoSaveRule(
            "A",
            ChatAutoSaveRule(peerKey = "u42", enabled = true, mode = "LOCAL_INDEX_ONLY"),
        )
        val first = service.runAutoSave("A")
        assertEquals(2, first.savedCount)
        assertEquals(3, first.scannedCount)
        val second = service.runAutoSave("A")
        assertEquals(0, second.savedCount)
        val rule = store.loadAutoSaveRule("A", "u42", 0)!!
        assertEquals(3, rule.lastIndexedMsgId)
        assertEquals(2, rule.savedCount)
        assertEquals(2, bridge.indexedDocs.size)
        assertEquals(TgPeerKind.USER, ChatMessageRow(peerKey = "u42", msgId = 1).peerKey.let { vaultline.tl.ChatPeerRef.of(it)?.kind })
    }

    @Test
    fun autoSaveForwardDefersWhileDriveLocked() = runBlocking {
        store.upsertMessages("A", listOf(docRow(msgId = 1)))
        store.saveAutoSaveRule(
            "A",
            ChatAutoSaveRule(peerKey = "u42", enabled = true, mode = "FORWARD_IF_DRIVE_UNLOCKED"),
        )
        bridge.driveUnlocked = false
        val report = service.runAutoSave("A")
        assertEquals(0, report.savedCount)
        assertEquals(1, report.deferredForwardCount)
        assertTrue(bridge.indexedDocs.isEmpty())
        assertEquals(0, store.loadAutoSaveRule("A", "u42", 0)?.lastIndexedMsgId)
    }
}
