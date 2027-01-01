/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.chat

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ChatStoreTest {
    private lateinit var file: File
    private lateinit var store: ChatStore

    @Before
    fun setUp() {
        file = Files.createTempFile("vaultline-chat-test", ".db").toFile()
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

    private fun row(
        peerKey: String = "u42",
        msgId: Int = 1,
        text: String = "halo dunia",
        date: Int = 1_700_000_000 + msgId,
        topicId: Int = 0,
        docId: Long? = null,
        mediaKind: String = "none",
    ) = ChatMessageRow(
        peerKey = peerKey,
        msgId = msgId,
        topicId = topicId,
        text = text,
        date = date,
        mediaKind = mediaKind,
        docId = docId,
        docAccessHash = if (docId != null) 666L else null,
        docName = if (docId != null) "film.mp4" else null,
        docMime = if (docId != null) "video/mp4" else null,
        docSize = if (docId != null) 1234L else 0L,
        docDcId = if (docId != null) 2 else 0,
        docFileRefB64 = if (docId != null) "AQID" else null,
    )

    @Test
    fun messageRoundTripPreservesMediaAndFileRef() {
        val input = row(docId = 555L, mediaKind = "video")
        store.upsertMessages("A", listOf(input))
        val loaded = store.loadMessage("A", "u42", 1)!!
        assertEquals(555L, loaded.docId)
        assertEquals(666L, loaded.docAccessHash)
        assertEquals("AQID", loaded.docFileRefB64)
        assertEquals("video/mp4", loaded.docMime)
        assertEquals(1234L, loaded.docSize)
        assertEquals("film.mp4", loaded.docName)
    }

    @Test
    fun ftsFindsSubstringFromNameAndShortQuery() {
        store.upsertMessages(
            "A",
            listOf(
                row(msgId = 1, text = "selamat pagi jakarta"),
                row(msgId = 2, text = "makan siang dulu"),
                row(peerKey = "ch9", msgId = 3, text = "pagi yang cerah"),
            ),
        )
        assertEquals(listOf(1), store.searchMessages("A", "jakarta").map { it.msgId })
        assertEquals(listOf(1, 3), store.searchMessages("A", "pagi").map { it.msgId }.sorted())
        assertEquals(listOf(1), store.searchMessages("A", "pagi", "u42").map { it.msgId })
        // Query 2 karakter dijawab jalur LIKE (<3 tak bisa via trigram FTS5).
        assertTrue(store.searchMessages("A", "pa").any { it.msgId == 1 })
        assertTrue(store.searchMessages("A", "zz").isEmpty())
    }

    @Test
    fun accountsAreIsolatedAndWipeOnlyRemovesOne() {
        store.upsertMessages("A", listOf(row(text = "rahasia akun a")))
        store.upsertMessages("B", listOf(row(text = "rahasia akun b")))
        store.saveUpdateState("A", ChatStore.UpdateState(10, 1, 2, 100))
        store.saveUpdateState("B", ChatStore.UpdateState(20, 1, 2, 100))
        store.wipeAccount("A")
        assertNull(store.loadMessage("A", "u42", 1))
        assertNull(store.loadUpdateState("A"))
        assertEquals("rahasia akun b", store.loadMessage("B", "u42", 1)?.text)
        assertEquals(20, store.loadUpdateState("B")?.pts)
        assertTrue(store.searchMessages("A", "rahasia").isEmpty())
        assertEquals(1, store.searchMessages("B", "rahasia").size)
    }

    @Test
    fun deleteRemovesFromHistoryAndSearch() {
        store.upsertMessages("A", listOf(row(msgId = 1, text = "pesan terhapus"), row(msgId = 2, text = "tetap ada")))
        store.deleteMessages("A", "u42", listOf(1))
        assertNull(store.loadMessage("A", "u42", 1))
        assertEquals(listOf(2), store.loadHistory("A", "u42", 0, 10).map { it.msgId })
        assertTrue(store.searchMessages("A", "terhapus").isEmpty())
    }

    @Test
    fun dialogLastMessageAndLocalFlagsSurviveRemoteUpsert() {
        store.upsertMessages("A", listOf(row(msgId = 5, text = "terakhir", date = 1_700_100_000)))
        store.setDialogLocalFlags("A", "u42", favorite = true, pinned = true)
        store.upsertDialog("A", ChatDialogRow(peerKey = "u42", topMessageId = 5, unreadCount = 3))
        val dialog = store.loadDialog("A", "u42")!!
        assertTrue(dialog.isLocalFavorite)
        assertTrue(dialog.isLocalPinned)
        assertEquals(3, dialog.unreadCount)
        assertEquals("terakhir", dialog.lastMessageText)
        assertEquals(5, dialog.lastMessageId)
    }

    @Test
    fun updateStateAndChannelPtsPersist() {
        store.saveUpdateState("A", ChatStore.UpdateState(77, 3, 9, 1_700_000_000))
        store.saveChannelPts("A", 123L, 55)
        assertEquals(ChatStore.UpdateState(77, 3, 9, 1_700_000_000), store.loadUpdateState("A"))
        assertEquals(55, store.loadChannelPts("A", 123L))
        assertNull(store.loadChannelPts("A", 999L))
    }

    @Test
    fun loadMessagesAfterHonoursCursorAndTopicStarter() {
        store.upsertMessages(
            "A",
            listOf(
                row(msgId = 10, text = "starter", topicId = 0),
                row(msgId = 11, text = "balas topik", topicId = 10),
                row(msgId = 12, text = "pesan lain", topicId = 0),
            ),
        )
        assertEquals(
            listOf(11, 12),
            store.loadMessagesAfter("A", "u42", afterId = 10).map { it.msgId },
        )
        assertEquals(
            listOf(11),
            store.loadMessagesAfter("A", "u42", afterId = 10, topicId = 10).map { it.msgId },
        )
    }

    @Test
    fun autoSaveRuleCursorAdvancesMonotonically() {
        store.saveAutoSaveRule(
            "A",
            ChatAutoSaveRule(peerKey = "u42", enabled = true, lastIndexedMsgId = 0, savedCount = 0),
        )
        store.advanceAutoSaveCursor("A", "u42", 0, msgId = 7, incrementCount = true)
        store.advanceAutoSaveCursor("A", "u42", 0, msgId = 3, incrementCount = true)
        val rule = store.loadAutoSaveRule("A", "u42", 0)!!
        assertEquals(7, rule.lastIndexedMsgId)
        assertEquals(2, rule.savedCount)
        assertEquals(1, store.loadAutoSaveRules("A").size)
    }

    @Test
    fun transactionRollsBackOnFailure() {
        try {
            store.inTransaction {
                store.upsertMessages("A", listOf(row(msgId = 1)))
                throw RuntimeException("boom")
            }
            fail("transaction harus gagal")
        } catch (expected: RuntimeException) {
            assertEquals("boom", expected.message)
        }
        assertNull(store.loadMessage("A", "u42", 1))
    }
    @Test
    fun countsTopicsAndFilterUpsertsExerciseStrictBindings() {
        store.upsertMessages(
            "A",
            listOf(
                row(msgId = 1, text = "satu"),
                row(msgId = 2, text = "dua"),
            ),
        )
        store.upsertMessages("B", listOf(row(msgId = 1, text = "milik b")))
        store.upsertDialog("A", ChatDialogRow(peerKey = "u42", topMessageId = 2, unreadCount = 1))
        assertEquals(1, store.countDialogs("A"))
        assertEquals(2, store.countMessages("A"))
        assertEquals(1, store.countMessages("B"))
        store.upsertTopic(
            "A", "ch9",
            ChatTopicRow(topicId = 5, title = "Umum", unreadCount = 3, topMessageId = 55, isPinned = true),
        )
        val topics = store.loadTopics("A", "ch9")
        assertEquals(1, topics.size)
        assertEquals("Umum", topics.single().title)
        assertTrue(topics.single().isPinned)
        // Jalur tulis STRICT lain (filter) tidak boleh melempar type-mismatch.
        store.upsertDialogFilters(
            "A",
            listOf(
                vaultline.tl.ChatDialogFilterFull(
                    id = 7, title = "Kerja", includePeerKeys = listOf("u42", "ch9"),
                ),
            ),
        )
    }

}
