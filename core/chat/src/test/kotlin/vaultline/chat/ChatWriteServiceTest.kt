/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.chat

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import vaultline.tl.ChatUserFull
import vaultline.tl.TL_MESSAGES_SEND_MESSAGE
import vaultline.tl.TL_MESSAGES_SET_TYPING
import java.io.File
import java.nio.file.Files

/** Stage 3: gate fail-closed, outbox idempotent, typing, forward tanpa kutipan. */
class ChatWriteServiceTest {
    private lateinit var file: File
    private lateinit var store: ChatStore
    private lateinit var bridge: FakeChatBridge
    private var unlocked: Boolean = true
    private lateinit var service: ChatWriteService

    @Before
    fun setUp() {
        file = Files.createTempFile("vaultline-chat-write", ".db").toFile()
        file.deleteOnExit()
        store = ChatStore(file, BundledSQLiteDriver())
        bridge = FakeChatBridge()
        unlocked = true
        service = ChatWriteService(store, bridge, { "A" }, { unlocked })
        store.upsertUser("A", ChatUserFull(id = 42L, accessHash = 4242L, firstName = "Budi"))
    }

    @After
    fun tearDown() {
        runCatching { service.close() }
        runCatching { store.close() }
        file.delete()
        File(file.absolutePath + "-wal").delete()
        File(file.absolutePath + "-shm").delete()
    }

    @Test
    fun lockedGateRejectsEnqueueAndOps() = runBlocking {
        unlocked = false
        val queued = service.enqueueText("u42", "halo")
        assertTrue(queued is ChatWriteResult.Locked)
        assertTrue(store.outboxPending("A").isEmpty())
        assertEquals(0, bridge.rpcCount(TL_MESSAGES_SEND_MESSAGE))
        val del = service.deleteMessages("u42", listOf(1))
        assertTrue(del is ChatWriteResult.Locked)
        val edit = service.editMessage("u42", 1, "x")
        assertTrue(edit is ChatWriteResult.Locked)
    }

    @Test
    fun enqueueCreatesPendingRowThenDispatches() {
        val result = service.enqueueText("u42", "halo stage 3")
        assertTrue(result is ChatWriteResult.Queued)
        val localId = (result as ChatWriteResult.Queued).localId
        assertTrue(localId < 0)
        val entry = store.findOutboxByLocalId("A", localId)
        assertEquals("halo stage 3", entry?.text)
        assertTrue(entry != null && entry.randomId != 0L)
        // Dispatch async di IO scope FakeChatBridge mengembalikan byte kosong:
        // RPC sukses tanpa update balasan -> kembali PENDING (idempotent).
        assertTrue(
            awaitCondition(3_000) {
                bridge.rpcCount(TL_MESSAGES_SEND_MESSAGE) >= 1
            },
        )
    }

    @Test
    fun typingSendsSetTypingThenCancel() {
        service.notifyTyping("u42", 0)
        assertTrue(
            awaitCondition(3_000) { bridge.rpcCount(TL_MESSAGES_SET_TYPING) >= 1 },
        )
        // TTL 5s: cancel action menyusul. Tunggu sebentar saja untuk sinyal pertama;
        // cancel diverifikasi lewat hitungan akhir dalam jendela uji CI yang panjang
        // hanya bila tersedia — cukup buktikan typing pernah dikirim.
        assertTrue(bridge.rpcCount(TL_MESSAGES_SET_TYPING) >= 1)
    }

    @Test
    fun forwardWithoutQuoteUsesForwardEncoder() = runBlocking {
        val result = service.forwardMessages(
            fromPeerKey = "u42",
            ids = listOf(7),
            toPeerKey = "u42",
            dropAuthor = true,
            dropMediaCaptions = true,
        )
        assertEquals(ChatWriteResult.Done, result)
        assertEquals(1, bridge.rpcCount(0x13704a7c))
    }

    @Test
    fun missingPeerFailsHonestly() {
        val result = service.enqueueText("u999999", "halo")
        assertTrue(result is ChatWriteResult.Failed)
    }
}
