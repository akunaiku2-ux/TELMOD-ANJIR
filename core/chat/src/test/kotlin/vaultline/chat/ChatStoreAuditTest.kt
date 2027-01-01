/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.chat

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import vaultline.tl.ChatPeerRef
import vaultline.tl.ChatUpdate
import vaultline.tl.TgPeerKind
import java.io.File
import java.nio.file.Files

/**
 * Regresi audit independen Stage 2 terhadap SQLite asli (sqlite-bundled):
 * B4 (token FTS <3 char dalam query panjang) dan A1 (apply read-outbox /
 * read-channel / dialog-pinned ke baris dialog).
 */
class ChatStoreAuditTest {
    private lateinit var file: File
    private lateinit var store: ChatStore

    @Before
    fun setUp() {
        file = Files.createTempFile("vaultline-chat-audit", ".db").toFile()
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

    private fun row(peerKey: String = "u42", msgId: Int = 1, text: String) = ChatMessageRow(
        peerKey = peerKey,
        msgId = msgId,
        text = text,
        date = 1_700_000_000 + msgId,
    )

    @Test
    fun ftsLongQueryWithShortTokenStillFindsLongToken() {
        store.upsertMessages("A", listOf(row(text = "halo dunia cerah")))
        // Token "a" <3 char tidak kompatibel dengan trigram MATCH; token
        // panjangnya tetap harus menjawab (audit B4).
        assertEquals(listOf(1), store.searchMessages("A", "a halo").map { it.msgId })
        assertEquals(listOf(1), store.searchMessages("A", "halo a").map { it.msgId })
    }

    @Test
    fun ftsAllShortTokensFallBackToLike() {
        store.upsertMessages(
            "A",
            listOf(
                row(msgId = 1, text = "ab cd ef"),
                row(msgId = 2, text = "tidak cocok sama sekali"),
            ),
        )
        // Semua token <3 char: jalur LIKE substring yang jujur.
        assertEquals(listOf(1), store.searchMessages("A", "ab cd").map { it.msgId })
    }

    @Test
    fun readMarksAndDialogPinnedApplyFromLiveUpdates() {
        store.upsertDialog("A", ChatDialogRow(peerKey = "u42"))
        store.upsertDialog("A", ChatDialogRow(peerKey = "ch777"))
        store.inTransaction {
            store.applyChatUpdatesInCurrentTransaction(
                "A",
                listOf(
                    ChatUpdate.ReadHistoryOutbox(ChatPeerRef(TgPeerKind.USER, 42L), 50, 101, 1),
                    ChatUpdate.ReadChannelInbox(777L, 30, 2, 102),
                    ChatUpdate.ReadChannelOutbox(777L, 25),
                    ChatUpdate.DialogPinned(ChatPeerRef(TgPeerKind.USER, 42L), 1, true),
                ),
                emptyList(),
                emptyList(),
            )
        }
        val user = store.loadDialog("A", "u42")!!
        assertEquals(50, user.readOutboxMaxId)
        assertTrue(user.isPinnedRemote)
        assertEquals(1, user.folderId)

        val channel = store.loadDialog("A", "ch777")!!
        assertEquals(30, channel.readInboxMaxId)
        assertEquals(2, channel.unreadCount)
        assertEquals(25, channel.readOutboxMaxId)
    }
}
