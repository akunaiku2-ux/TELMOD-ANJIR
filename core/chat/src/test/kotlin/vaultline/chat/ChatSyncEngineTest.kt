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
import vaultline.tl.TL_MESSAGES_GET_DIALOGS
import vaultline.tl.TL_MESSAGES_GET_DIALOG_FILTERS
import vaultline.tl.TL_UPDATES_GET_DIFFERENCE
import vaultline.tl.TL_UPDATES_GET_STATE
import vaultline.tl.TL_DIALOG_PEER
import vaultline.tl.TL_UPDATE_DIALOG_PINNED
import vaultline.tl.TL_UPDATE_PINNED_MESSAGES
import vaultline.tl.TL_UPDATE_READ_CHANNEL_INBOX
import vaultline.tl.TlWriter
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
    // --- Hotfix v1.0.20: kegagalan runtime nyata (offline->online, error, timeout) ---

    private fun installDialogsHandler() {
        bridge.rpcHandler = { function ->
            when (function.constructorId) {
                TL_UPDATES_GET_STATE -> ChatTlTestEncoder.stateResponse(100)
                TL_UPDATES_GET_DIFFERENCE -> ChatTlTestEncoder.differenceEmpty()
                TL_MESSAGES_GET_DIALOGS -> ChatTlTestEncoder.dialogsWithOneUserDialog()
                TL_MESSAGES_GET_DIALOG_FILTERS -> ChatTlTestEncoder.filtersEmpty()
                else -> throw ChatRpcException("unexpected rpc ${function.constructorId}")
            }
        }
    }

    @Test
    fun offlineBootstrapPublishesOfflineStateThenRetryLoadsDialogs() = runBlocking {
        installDialogsHandler()
        bridge.online = false
        engine.start()
        assertTrue(
            "OFFLINE step not published, state=${engine.state.value}",
            awaitCondition { engine.state.value.syncStep == ChatSyncStep.OFFLINE },
        )
        assertTrue(!engine.state.value.online)
        assertTrue(!engine.state.value.syncing)
        assertEquals(0, engine.diagnosticsSnapshot().dialogCount)
        // Koneksi pulih: start() ulang harus me-rekick bootstrap (bukan no-op).
        bridge.online = true
        assertTrue(
            "dialogs never loaded after retry, state=${engine.state.value} " +
                "rpcDialogs=${bridge.rpcCount(TL_MESSAGES_GET_DIALOGS)} err=${engine.state.value.lastError}",
            awaitCondition { engine.start(); store.loadDialogs("A").isNotEmpty() },
        )
        assertTrue(
            "DONE step not reached, state=${engine.state.value}",
            awaitCondition { engine.state.value.syncStep == ChatSyncStep.DONE },
        )
        assertTrue(!engine.state.value.syncing)
        assertEquals(1, engine.diagnosticsSnapshot().dialogCount)
        assertEquals(1, engine.diagnosticsSnapshot().messageCount)
    }

    @Test
    fun rpcFailureSurfacesErrorAndClearsSyncing() = runBlocking {
        bridge.rpcHandler = { throw ChatRpcException("AUTH_KEY_UNREGISTERED", code = 401) }
        engine.start()
        assertTrue(awaitCondition { engine.state.value.lastError?.contains("AUTH_KEY_UNREGISTERED") == true })
        assertTrue(awaitCondition { engine.state.value.syncStep == ChatSyncStep.ERROR })
        assertTrue(!engine.state.value.syncing)
    }

    @Test
    fun rpcHangTimesOutAsErrorAndReleasesMutex() = runBlocking {
        val slowEngine = ChatSyncEngine(
            store = store,
            bridge = bridge,
            accountIdProvider = { account },
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
            gapDelayMs = 30L,
            rpcTimeoutMs = 300L,
        )
        try {
            bridge.rpcHandler = {
                kotlinx.coroutines.delay(60_000L)
                ChatTlTestEncoder.stateResponse(100)
            }
            slowEngine.start()
            assertTrue(awaitCondition(timeoutMs = 8_000L) {
                slowEngine.state.value.lastError?.contains("timeout", ignoreCase = true) == true
            })
            assertTrue(!slowEngine.state.value.syncing)
            // Mutex bebas: panggilan berikutnya selesai (bukan hang selamanya).
            installDialogsHandler()
            slowEngine.refreshDialogs()
            assertTrue(store.loadDialogs("A").isNotEmpty())
        } finally {
            slowEngine.close()
        }
    }

    // ---- Regresi audit independen Stage 2 (A1): tipe update pts-resmi dulu
    // ter-drop di decoder sehingga pts lompat dan pesan berikutnya nyangkut
    // di buffer gap. Frame di bawah memakai byte TL asli per schema 237. ----

    private fun readChannelInboxUpdate(channelId: Long, maxId: Int, stillUnread: Int, pts: Int): ByteArray {
        val w = TlWriter(128)
        w.writeInt(TL_UPDATE_READ_CHANNEL_INBOX)
        w.writeInt(0) // flags: tanpa folder_id
        w.writeLong(channelId)
        w.writeInt(maxId); w.writeInt(stillUnread); w.writeInt(pts)
        return w.toByteArray()
    }

    private fun pinnedMessagesUpdate(peer: ByteArray, ids: List<Int>, pts: Int): ByteArray {
        val w = TlWriter(256)
        w.writeInt(TL_UPDATE_PINNED_MESSAGES)
        w.writeInt(1) // pinned
        w.writeRaw(peer)
        ChatTlTestEncoder.rawVector(w, ids.map { TlWriter(16).apply { writeInt(it) }.toByteArray() })
        w.writeInt(pts); w.writeInt(1)
        return w.toByteArray()
    }

    private fun dialogPinnedUpdate(peer: ByteArray, folderId: Int): ByteArray {
        val w = TlWriter(128)
        w.writeInt(TL_UPDATE_DIALOG_PINNED)
        w.writeInt(1 or (1 shl 1)) // pinned + folder present
        w.writeInt(folderId)
        w.writeInt(TL_DIALOG_PEER)
        w.writeRaw(peer)
        return w.toByteArray()
    }

    @Test
    fun readChannelInboxAdvancesChannelPtsWithoutGap() = runBlocking {
        store.saveChannelPts("A", 777L, 10)
        bridge.channelPts = 10
        engine.start()
        assertTrue(awaitCondition { store.loadUpdateState("A")?.pts == 100 })
        // pts 11 = readChannelInbox (dulu ter-drop -> pts channel macet di 10).
        bridge.emit(ChatTlTestEncoder.updatesFrame(listOf(readChannelInboxUpdate(777L, 5, 0, pts = 11))))
        assertTrue(awaitCondition { store.loadChannelPts("A", 777L) == 11 })
        // Pesan channel pts 12 berikutnya harus langsung diterapkan, tanpa gap.
        val msg = ChatTlTestEncoder.updateNewMessage(
            ChatTlTestEncoder.textMessage(12, ChatTlTestEncoder.peerChannel(777L), text = "ch 12"),
            pts = 12,
            channel = true,
        )
        bridge.emit(ChatTlTestEncoder.updatesFrame(listOf(msg)))
        assertTrue(awaitCondition { store.loadMessage("A", "ch777", 12) != null })
        assertEquals(12, store.loadChannelPts("A", 777L))
    }

    @Test
    fun pinnedMessagesAdvancesUserPtsWithoutGap() = runBlocking {
        engine.start()
        assertTrue(awaitCondition { store.loadUpdateState("A")?.pts == 100 })
        // pts 101 = pinnedMessages (dulu ter-drop -> pesan 102 ter-buffer gap).
        bridge.emit(
            ChatTlTestEncoder.updatesFrame(
                listOf(pinnedMessagesUpdate(ChatTlTestEncoder.peerUser(42L), listOf(1), pts = 101)),
            ),
        )
        assertTrue(awaitCondition { store.loadUpdateState("A")?.pts == 101 })
        bridge.emit(framesUser(msgId = 102, pts = 102))
        assertTrue(awaitCondition { store.loadMessage("A", "u42", 102) != null })
        assertEquals(102, store.loadUpdateState("A")?.pts)
    }

    @Test
    fun dialogPinnedAppliesImmediatelyWithoutPts() = runBlocking {
        store.upsertDialog("A", ChatDialogRow(peerKey = "u42"))
        engine.start()
        assertTrue(awaitCondition { store.loadUpdateState("A")?.pts == 100 })
        bridge.emit(
            ChatTlTestEncoder.updatesFrame(
                listOf(dialogPinnedUpdate(ChatTlTestEncoder.peerUser(42L), folderId = 1)),
            ),
        )
        assertTrue(
            awaitCondition {
                val d = store.loadDialog("A", "u42")
                d != null && d.isPinnedRemote && d.folderId == 1
            },
        )
        // Unsequenced: state pts user tidak disentuh sama sekali.
        assertEquals(100, store.loadUpdateState("A")?.pts)
    }

}
