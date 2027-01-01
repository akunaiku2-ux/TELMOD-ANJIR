/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.chat

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import vaultline.tl.ChatReactionCount
import java.io.File
import java.nio.file.Files

/** Stage 3: migrasi v3 + outbox/drafts/bot commands/reply keyboards/reaksi/pin. */
class ChatStage3StoreTest {
    private lateinit var file: File
    private lateinit var store: ChatStore

    @Before
    fun setUp() {
        file = Files.createTempFile("vaultline-chat-s3", ".db").toFile()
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

    private fun entry(localId: Long, randomId: Long, text: String = "halo") = ChatOutboxEntry(
        localId = localId,
        peerKey = "u42",
        topicId = 0,
        replyToMsgId = 0,
        replyToTopId = 0,
        text = text,
        entitiesJson = "[]",
        randomId = randomId,
        createdEpochMs = System.currentTimeMillis(),
    )

    @Test
    fun outboxRoundTripAndRandomIdLookup() {
        assertEquals(-1L, store.nextOutboxLocalId("A"))
        store.enqueueOutbox("A", entry(-1L, 111L))
        assertEquals(-2L, store.nextOutboxLocalId("A"))
        store.enqueueOutbox("A", entry(-2L, 222L, "kedua"))
        val pending = store.outboxPending("A")
        assertEquals(2, pending.size)
        assertEquals("halo", pending[0].text)
        assertEquals(111L, store.findOutboxByRandomId("A", 111L)?.randomId)
        assertEquals(-2L, store.findOutboxByLocalId("A", -2L)?.localId)
        // Akun lain tidak melihat antrean A.
        assertTrue(store.outboxPending("B").isEmpty())
    }

    @Test
    fun outboxStateTransitionsAndStuckReset() {
        store.enqueueOutbox("A", entry(-1L, 111L))
        store.updateOutboxState("A", -1L, "SENDING")
        assertEquals("SENDING", store.findOutboxByLocalId("A", -1L)?.state)
        store.resetStuckSending("A")
        assertEquals("PENDING", store.findOutboxByLocalId("A", -1L)?.state)
        store.updateOutboxState("A", -1L, "FAILED", failReason = "SLOWMODE_WAIT 9")
        assertEquals(1, store.outboxFailed("A").size)
        store.deleteOutbox("A", -1L)
        assertNull(store.findOutboxByLocalId("A", -1L))
    }

    @Test
    fun draftsPerPeerAndTopic() {
        store.saveDraft("A", "u42", 0, "draf dm", 0)
        store.saveDraft("A", "u42", 5, "draf topik", 9)
        assertEquals("draf dm", store.loadDraft("A", "u42", 0)?.text)
        assertEquals(9, store.loadDraft("A", "u42", 5)?.replyToMsgId)
        store.clearDraft("A", "u42", 0)
        assertNull(store.loadDraft("A", "u42", 0))
        assertNotNull(store.loadDraft("A", "u42", 5))
    }

    @Test
    fun botCommandsCache() {
        store.saveBotCommands("A", "u99", listOf("start" to "Mulai", "help" to "Bantuan"))
        val loaded = store.loadBotCommands("A", "u99")
        assertEquals(2, loaded.size)
        assertTrue(loaded.contains("start" to "Mulai"))
        assertTrue(store.loadBotCommands("A", "u100").isEmpty())
    }

    @Test
    fun replyKeyboardLatestWins() {
        store.saveReplyKeyboard("A", "u99", 10, "reply", "[]")
        store.saveReplyKeyboard("A", "u99", 12, "reply", "[\"b\"]")
        store.saveReplyKeyboard("A", "u99", 13, "hide", "[]")
        val active = store.loadActiveReplyKeyboard("A", "u99")
        assertEquals("hide", active?.first)
    }

    @Test
    fun reactionsAndPinApplyToMessages() {
        store.upsertMessages(
            "A",
            listOf(ChatMessageRow(peerKey = "u42", msgId = 1, date = 1_700_000_000, text = "satu")),
        )
        store.upsertMessages(
            "A",
            listOf(ChatMessageRow(peerKey = "u42", msgId = 2, date = 1_700_000_060, text = "dua")),
        )
        store.applyReactions(
            "A", "u42", 1,
            listOf(ChatReactionCount("👍", 3, true)),
        )
        val row1 = store.loadMessage("A", "u42", 1)
        assertTrue(row1!!.reactionsJson.contains("👍"))
        store.applyPinState("A", "u42", 2)
        assertEquals(false, store.loadMessage("A", "u42", 1)?.isPinned)
        assertEquals(true, store.loadMessage("A", "u42", 2)?.isPinned)
        store.applyPinState("A", "u42", 0)
        assertEquals(false, store.loadMessage("A", "u42", 2)?.isPinned)
    }

    @Test
    fun pollJsonRoundTripAndOutgoingFlagSurvive() {
        store.upsertMessages(
            "A",
            listOf(
                ChatMessageRow(
                peerKey = "u42",
                msgId = 3,
                date = 1_700_000_120,
                text = "poll?",
                isOutgoing = true,
                pollJson = """{"id":7,"closed":false,"multipleChoice":false,"quiz":false,"question":"Setuju?","options":[{"text":"Ya","optionB64":"MQ==","voters":2,"chosen":true,"correct":false}],"totalVoters":2,"hash":99}""",
                markupKind = "inline",
                ),
            ),
        )
        val row = store.loadMessage("A", "u42", 3)
        assertEquals(true, row?.isOutgoing)
        assertEquals("inline", row?.markupKind)
        val poll = ChatJson.pollFromJson(row!!.pollJson)
        assertEquals("Setuju?", poll?.question)
        assertEquals(true, poll?.options?.firstOrNull()?.chosen)
    }

    @Test
    fun wipeAccountClearsStage3Tables() {
        store.enqueueOutbox("A", entry(-1L, 111L))
        store.saveDraft("A", "u42", 0, "x", 0)
        store.saveBotCommands("A", "u9", listOf("go" to "pergi"))
        store.saveReplyKeyboard("A", "u9", 1, "reply", "[]")
        store.wipeAccount("A")
        assertTrue(store.outboxPending("A").isEmpty())
        assertNull(store.loadDraft("A", "u42", 0))
        assertTrue(store.loadBotCommands("A", "u9").isEmpty())
        assertNull(store.loadActiveReplyKeyboard("A", "u9"))
    }
}
