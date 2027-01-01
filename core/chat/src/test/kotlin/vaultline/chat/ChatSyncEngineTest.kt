/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.chat

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import vaultline.tl.TL_UPDATES_GET_DIFFERENCE
import java.io.File
import java.nio.file.Files

class ChatSyncEngineTest {
    private lateinit var file: File
    private lateinit var store: ChatStore
    private lateinit var bridge: FakeChatBridge
    private lateinit var engine: ChatSyncEngine
    private var account: String? = "A"

    @Before
    fun setUp() {
        file = Files.createTempFile("vaultline-chat-engine", ".db").toFile()
        file.deleteOnExit()
        store = ChatStore(file, BundledSQLiteDriver())
        bridge = FakeChatBridge()
        engine = ChatSyncEngine(
            store = store,
            bridge = bridge,
            accountIdProvider = { account },
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
            gapDelayMs = 30L,
        )
    }

    @After
    fun tearDown() {
        runCatching { engine.close() }
        runCatching { store.close() }
        file.delete()
        File(file.absolutePath + "-wal").delete()
        File(file.absolutePath + "-shm").delete()
    }

    private fun framesUser(msgId: Int, pts: Int): ByteArray =
        ChatTlTestEncoder.updatesFrame(
            listOf(
                ChatTlTestEncoder.updateNewMessage(
                    ChatTlTestEncoder.textMessage(msgId, ChatTlTestEncoder.peerUser(42L), text = "pesan $msgId"),
                    pts = pts,
                ),
            ),
        )

    @Test
    fun bootstrapSeedsStateThenLiveGapBuffersAndDrains() = runBlocking {
        engine.start()
        assertTrue(awaitCondition { store.loadUpdateState("A")?.pts == 100 })
        // Celah: pts 102 datang sebelum 101 -> harus di-buffer, bukan diterapkan.
        bridge.emit(framesUser(msgId = 102, pts = 102))
        Thread.sleep(150L)
        assertNull(store.loadMessage("A", "u42", 102))
        // Pengisi celah datang -> keduanya diterapkan berurutan, pts maju ke 102.
        bridge.emit(framesUser(msgId = 101, pts = 101))
        assertTrue(awaitCondition { store.loadMessage("A", "u42", 101) != null })
        assertTrue(awaitCondition { store.loadMessage("A", "u42", 102) != null })
        assertEquals(102, store.loadUpdateState("A")?.pts)
        // Duplikat/stale dibuang: kirim ulang 101, hitungan pesan tetap.
        bridge.emit(framesUser(msgId = 101, pts = 101))
        Thread.sleep(150L)
        assertEquals(listOf(101, 102), store.loadHistory("A", "u42", 0, 10).map { it.msgId })
    }

    @Test
    fun channelGapBuffersUntilPreviousPtsArrives() = runBlocking {
        store.saveChannelPts("A", 777L, 10)
        // Fake server: difference kosong melaporkan pts yang sama dengan
        // permintaan (10) — pesan 11/12 hanya datang lewat live update di
        // test ini, jadi pts tidak boleh meloncat melewati buffer.
        bridge.channelPts = 10
        engine.start()
        assertTrue(awaitCondition { store.loadUpdateState("A")?.pts == 100 })
        fun channelFrame(msgId: Int, pts: Int): ByteArray =
            ChatTlTestEncoder.updatesFrame(
                listOf(
                    ChatTlTestEncoder.updateNewMessage(
                        ChatTlTestEncoder.textMessage(msgId, ChatTlTestEncoder.peerChannel(777L), text = "ch $msgId"),
                        pts = pts,
                        channel = true,
                    ),
                ),
            )
        bridge.emit(channelFrame(msgId = 12, pts = 12))
        Thread.sleep(150L)
        assertNull(store.loadMessage("A", "ch777", 12))
        bridge.emit(channelFrame(msgId = 11, pts = 11))
        assertTrue(awaitCondition { store.loadMessage("A", "ch777", 11) != null })
        assertTrue(awaitCondition { store.loadMessage("A", "ch777", 12) != null })
        assertEquals(12, store.loadChannelPts("A", 777L))
    }

    @Test
    fun sliceFollowsTrailingStateNotBlindIncrement() = runBlocking {
        bridge.differenceMode = FakeDifference.SLICE_THEN_EMPTY
        bridge.slicePts = 145
        engine.syncDifference()
        assertEquals(145, store.loadUpdateState("A")?.pts)
        assertEquals(2, bridge.rpcCount(TL_UPDATES_GET_DIFFERENCE))
    }

    @Test
    fun tooLongResyncsFromServerState() = runBlocking {
        bridge.differenceMode = FakeDifference.TOO_LONG
        bridge.statePts = 555
        engine.syncDifference()
        assertEquals(555, store.loadUpdateState("A")?.pts)
    }

    @Test
    fun floodWaitBlocksRpcAndPublishesCooldown() = runBlocking {
        bridge.floodSeconds = 30
        engine.syncDifference()
        assertEquals(0, bridge.rpcCounts.values.sum())
        assertEquals(30, engine.state.value.floodWaitSeconds)
    }

    @Test
    fun logoutWipeClearsOnlyThatAccount() = runBlocking {
        store.upsertMessages(
            "A",
            listOf(ChatMessageRow(peerKey = "u42", msgId = 1, text = "punya a", date = 1_700_000_001)),
        )
        store.upsertMessages(
            "B",
            listOf(ChatMessageRow(peerKey = "u42", msgId = 1, text = "punya b", date = 1_700_000_001)),
        )
        engine.logoutAndWipe("A")
        assertNull(store.loadMessage("A", "u42", 1))
        assertEquals("punya b", store.loadMessage("B", "u42", 1)?.text)
    }
}
