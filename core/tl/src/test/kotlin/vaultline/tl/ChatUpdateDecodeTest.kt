/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.tl

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regresi audit independen Stage 2 (A1/B3/B5/A2-encoder): decoder update
 * pts-resmi yang dulu ter-drop diam-diam, urutan seq updatesCombined,
 * fallback offset dialogsSlice, dan layout serializer getReplies.
 * Semua fixture adalah byte TL asli mengikuti schemas/telegram.tl layer 237.
 */
class ChatUpdateDecodeTest {

    private fun emptyVector(w: TlWriter) { w.writeInt(TL_VECTOR); w.writeInt(0) }
    private fun rawVector(w: TlWriter, elements: List<ByteArray>) {
        w.writeInt(TL_VECTOR); w.writeInt(elements.size); elements.forEach { w.writeRaw(it) }
    }
    private fun peerUser(id: Long): ByteArray =
        TlWriter(16).apply { writeInt(TL_PEER_USER); writeLong(id) }.toByteArray()
    private fun peerChannel(id: Long): ByteArray =
        TlWriter(16).apply { writeInt(TL_PEER_CHANNEL); writeLong(id) }.toByteArray()
    private fun emptyVectorBytes(): ByteArray =
        TlWriter(16).apply { writeInt(TL_VECTOR); writeInt(0) }.toByteArray()

    private fun textMessage(id: Int, peer: ByteArray): ByteArray {
        val w = TlWriter(256)
        w.writeInt(TL_MESSAGE)
        w.writeInt(0); w.writeInt(0)
        w.writeInt(id)
        w.writeRaw(peer)
        w.writeInt(1_700_000_000)
        w.writeString("isi $id")
        return w.toByteArray()
    }

    @Test
    fun decodeReadHistoryOutboxCarriesPts() {
        val w = TlWriter(128)
        w.writeInt(TL_UPDATE_READ_HISTORY_OUTBOX)
        w.writeRaw(peerUser(42L))
        w.writeInt(77); w.writeInt(78); w.writeInt(1)
        val upd = ChatTlDecoder.decodeUpdate(TlReader(w.toByteArray()))
        assertTrue(upd is ChatUpdate.ReadHistoryOutbox)
        upd as ChatUpdate.ReadHistoryOutbox
        assertEquals(42L, upd.peer.id)
        assertEquals(77, upd.maxId)
        assertEquals(78, upd.pts)
        assertEquals(1, upd.ptsCount)
    }

    @Test
    fun decodeReadChannelInboxPtsWithoutCount() {
        val w = TlWriter(128)
        w.writeInt(TL_UPDATE_READ_CHANNEL_INBOX)
        w.writeInt(1) // flags: folder_id present
        w.writeInt(3) // folder_id
        w.writeLong(777L)
        w.writeInt(30); w.writeInt(2); w.writeInt(55) // max_id, still_unread, pts
        val upd = ChatTlDecoder.decodeUpdate(TlReader(w.toByteArray()))
        assertTrue(upd is ChatUpdate.ReadChannelInbox)
        upd as ChatUpdate.ReadChannelInbox
        assertEquals(777L, upd.channelId)
        assertEquals(30, upd.maxId)
        assertEquals(2, upd.stillUnreadCount)
        assertEquals(55, upd.pts)
        assertEquals(1, upd.ptsCount)
    }

    @Test
    fun decodeReadChannelOutboxIsUnsequenced() {
        val w = TlWriter(64)
        w.writeInt(TL_UPDATE_READ_CHANNEL_OUTBOX)
        w.writeLong(777L); w.writeInt(25)
        val upd = ChatTlDecoder.decodeUpdate(TlReader(w.toByteArray()))
        assertTrue(upd is ChatUpdate.ReadChannelOutbox)
        upd as ChatUpdate.ReadChannelOutbox
        assertEquals(777L, upd.channelId)
        assertEquals(25, upd.maxId)
        assertEquals(0, upd.pts)
    }

    @Test
    fun decodePinnedChannelMessagesCarriesPts() {
        val w = TlWriter(256)
        w.writeInt(TL_UPDATE_PINNED_CHANNEL_MESSAGES)
        w.writeInt(1) // pinned
        w.writeLong(777L)
        rawVector(w, listOf(TlWriter(16).apply { writeInt(5) }.toByteArray(), TlWriter(16).apply { writeInt(9) }.toByteArray()))
        w.writeInt(60); w.writeInt(1)
        val upd = ChatTlDecoder.decodeUpdate(TlReader(w.toByteArray()))
        assertTrue(upd is ChatUpdate.PinnedMessages)
        upd as ChatUpdate.PinnedMessages
        assertEquals(777L, upd.channelId)
        assertEquals(listOf(5, 9), upd.messageIds)
        assertTrue(upd.pinned)
        assertEquals(60, upd.pts)
    }

    @Test
    fun decodePinnedMessagesUserPeer() {
        val w = TlWriter(256)
        w.writeInt(TL_UPDATE_PINNED_MESSAGES)
        w.writeInt(0) // unpinned
        w.writeRaw(peerUser(42L))
        rawVector(w, listOf(TlWriter(16).apply { writeInt(3) }.toByteArray()))
        w.writeInt(61); w.writeInt(2)
        val upd = ChatTlDecoder.decodeUpdate(TlReader(w.toByteArray()))
        assertTrue(upd is ChatUpdate.PinnedMessages)
        upd as ChatUpdate.PinnedMessages
        assertEquals(42L, upd.peer?.id)
        assertEquals(null, upd.channelId)
        assertEquals(false, upd.pinned)
        assertEquals(61, upd.pts)
        assertEquals(2, upd.ptsCount)
    }

    @Test
    fun decodeWebPageUserAndChannelAdvancePts() {
        val userW = TlWriter(128)
        userW.writeInt(TL_UPDATE_WEB_PAGE)
        userW.writeRaw(emptyVectorBytes()) // webpage placeholder (di-skip struktural)
        userW.writeInt(70); userW.writeInt(1)
        val user = ChatTlDecoder.decodeUpdate(TlReader(userW.toByteArray()))
        assertTrue(user is ChatUpdate.WebPage)
        assertEquals(null, (user as ChatUpdate.WebPage).channelId)

        val chW = TlWriter(128)
        chW.writeInt(TL_UPDATE_CHANNEL_WEB_PAGE)
        chW.writeLong(777L)
        chW.writeRaw(emptyVectorBytes())
        chW.writeInt(71); chW.writeInt(1)
        val ch = ChatTlDecoder.decodeUpdate(TlReader(chW.toByteArray()))
        assertTrue(ch is ChatUpdate.WebPage)
        assertEquals(777L, (ch as ChatUpdate.WebPage).channelId)
        assertEquals(71, ch.pts)
    }

    @Test
    fun decodeDialogPinnedUnsequenced() {
        val w = TlWriter(128)
        w.writeInt(TL_UPDATE_DIALOG_PINNED)
        w.writeInt(1 or (1 shl 1)) // pinned + folder present
        w.writeInt(1) // folder_id
        w.writeInt(TL_DIALOG_PEER)
        w.writeRaw(peerUser(42L))
        val upd = ChatTlDecoder.decodeUpdate(TlReader(w.toByteArray()))
        assertTrue(upd is ChatUpdate.DialogPinned)
        upd as ChatUpdate.DialogPinned
        assertEquals(42L, upd.peer.id)
        assertEquals(1, upd.folderId)
        assertTrue(upd.pinned)
        assertEquals(0, upd.pts)
    }

    @Test
    fun decodeReadMessagesContentsYieldsPtsOther() {
        val w = TlWriter(256)
        w.writeInt(TL_UPDATE_READ_MESSAGES_CONTENTS)
        w.writeInt(1) // date present
        rawVector(w, listOf(TlWriter(16).apply { writeInt(1) }.toByteArray(), TlWriter(16).apply { writeInt(2) }.toByteArray()))
        w.writeInt(55); w.writeInt(2); w.writeInt(1_700_000_000)
        val upd = ChatTlDecoder.decodeUpdate(TlReader(w.toByteArray()))
        assertTrue(upd is ChatUpdate.Other)
        assertEquals(55, upd!!.pts)
        assertEquals(2, upd.ptsCount)
    }

    @Test
    fun channelMessageViewsDoesNotMisalignVector() {
        val views = TlWriter(64).apply {
            writeInt(TL_UPDATE_CHANNEL_MESSAGE_VIEWS)
            writeLong(777L); writeInt(5); writeInt(1234)
        }.toByteArray()
        val newMsg = TlWriter(512).apply {
            writeInt(TL_UPDATE_NEW_CHANNEL_MESSAGE)
            writeRaw(textMessage(5, peerChannel(777L)))
            writeInt(80); writeInt(1)
        }.toByteArray()
        val w = TlWriter(1024)
        w.writeInt(TL_UPDATES)
        rawVector(w, listOf(views, newMsg))
        emptyVector(w); emptyVector(w)
        w.writeInt(1_700_000_000); w.writeInt(0)
        val env = ChatTlDecoder.decodeUpdatesFrame(w.toByteArray())
        assertEquals(2, env.updates.size)
        val second = env.updates[1]
        assertTrue(second is ChatUpdate.NewMessage)
        assertEquals(5, (second as ChatUpdate.NewMessage).message.id)
        assertEquals(80, second.pts)
    }

    @Test
    fun decodeUpdatesCombinedCapturesSeqEnd() {
        val upd = TlWriter(128).apply {
            writeInt(TL_UPDATE_READ_HISTORY_OUTBOX)
            writeRaw(peerUser(42L))
            writeInt(77); w78()
        }.toByteArray()
        val w = TlWriter(512)
        w.writeInt(TL_UPDATES_COMBINED)
        rawVector(w, listOf(upd))
        emptyVector(w); emptyVector(w)
        w.writeInt(1_700_000_000) // date
        w.writeInt(5) // seq_start
        w.writeInt(9) // seq
        val env = ChatTlDecoder.decodeUpdatesFrame(w.toByteArray())
        assertEquals(9, env.seq)
        assertEquals(1_700_000_000, env.date)
        assertEquals(1, env.updates.size)
        assertTrue(env.updates[0] is ChatUpdate.ReadHistoryOutbox)
    }

    private fun TlWriter.w78() { writeInt(78); writeInt(1) }

    @Test
    fun dialogsSliceFallbackOffsetWhenTopMessageMissing() {
        val dialogW = TlWriter(128)
        dialogW.writeInt(TL_DIALOG)
        dialogW.writeInt(0)
        dialogW.writeRaw(peerChannel(777L))
        dialogW.writeInt(99) // top_message TIDAK ada di vektor pesan
        dialogW.writeInt(5); dialogW.writeInt(0); dialogW.writeInt(0)
        dialogW.writeInt(0); dialogW.writeInt(0); dialogW.writeInt(0)
        dialogW.writeInt(0x99622c0c.toInt()); dialogW.writeInt(0)
        val w = TlWriter(512)
        w.writeInt(TL_MESSAGES_DIALOGS_SLICE)
        w.writeInt(0); w.writeInt(2)
        rawVector(w, listOf(dialogW.toByteArray()))
        rawVector(w, listOf(textMessage(7, peerChannel(888L))))
        emptyVector(w); emptyVector(w)
        val page = ChatTlDecoder.decodeDialogsPage(TlReader(w.toByteArray()))
        assertTrue(page.isSlice)
        // Fallback B5: offset dari pesan tertua di vektor, bukan 0 diam-diam.
        assertEquals(7, page.nextOffsetId)
        assertEquals(1_700_000_000, page.nextOffsetDate)
        assertEquals("ch888", page.nextOffsetPeerKey)
    }

    @Test
    fun getRepliesSerializerLayout() {
        val fn = ChatTlFunctions.messagesGetReplies(
            peer = InputPeer.Channel(777L, 999L),
            msgId = 55,
            offsetId = 40,
            limit = 25,
        )
        val w = TlWriter(128); fn.serialize(w)
        val r = TlReader(w.toByteArray())
        assertEquals(TL_MESSAGES_GET_REPLIES, r.readInt())
        assertEquals(TL_INPUT_PEER_CHANNEL, r.readInt())
        assertEquals(777L, r.readLong())
        assertEquals(999L, r.readLong())
        assertEquals(55, r.readInt()) // msg_id (topik)
        assertEquals(40, r.readInt()) // offset_id
        assertEquals(0, r.readInt()) // offset_date
        assertEquals(0, r.readInt()) // add_offset
        assertEquals(25, r.readInt()) // limit
        assertEquals(0, r.readInt()) // max_id
        assertEquals(0, r.readInt()) // min_id
        assertEquals(0L, r.readLong()) // hash
        r.ensureConsumed()
    }
}
