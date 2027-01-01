/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.tl

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatTlTest {

    private fun emptyVector(w: TlWriter) { w.writeInt(TL_VECTOR); w.writeInt(0) }
    private fun rawVector(w: TlWriter, elements: List<ByteArray>) {
        w.writeInt(TL_VECTOR); w.writeInt(elements.size); elements.forEach { w.writeRaw(it) }
    }
    private fun peerUser(id: Long): ByteArray = TlWriter(16).apply { writeInt(TL_PEER_USER); writeLong(id) }.toByteArray()
    private fun peerChannel(id: Long): ByteArray = TlWriter(16).apply { writeInt(TL_PEER_CHANNEL); writeLong(id) }.toByteArray()

    private fun textMessage(
        id: Int,
        peer: ByteArray,
        text: String,
        date: Int = 1_700_000_000,
        withEntities: Boolean = false,
    ): ByteArray {
        val w = TlWriter(256)
        w.writeInt(TL_MESSAGE)
        w.writeInt(if (withEntities) (1 shl 7) else 0)
        w.writeInt(0)
        w.writeInt(id)
        w.writeRaw(peer)
        w.writeInt(date)
        w.writeString(text)
        if (withEntities) {
            w.writeInt(TL_VECTOR); w.writeInt(2)
            w.writeInt(0xbd610bc9L.toInt()); w.writeInt(0); w.writeInt(4) // bold "halo"
            w.writeInt(0x76a6d327); w.writeInt(5); w.writeInt(4); w.writeString("https://example.com")
        }
        return w.toByteArray()
    }

    private fun documentMessage(id: Int, peer: ByteArray): ByteArray {
        val w = TlWriter(384)
        w.writeInt(TL_MESSAGE)
        w.writeInt((1 shl 9) or (1 shl 7))
        w.writeInt(0)
        w.writeInt(id)
        w.writeRaw(peer)
        w.writeInt(1_700_000_000)
        w.writeString("film")
        // Urutan wire message: media (bit9) SEBELUM entities (bit7).
        w.writeInt(TL_MESSAGE_MEDIA_DOCUMENT)
        w.writeInt(1)
        w.writeInt(TL_DOCUMENT)
        w.writeInt(0)
        w.writeLong(555L); w.writeLong(666L); w.writeBytes(byteArrayOf(9, 8, 7))
        w.writeInt(1_700_000_000); w.writeString("video/mp4"); w.writeLong(1234L); w.writeInt(2)
        emptyVector(w) // document attributes
        w.writeInt(TL_VECTOR); w.writeInt(1)
        w.writeInt(0xbd610bc9L.toInt()); w.writeInt(0); w.writeInt(4)
        return w.toByteArray()
    }

    @Test
    fun decodeMessageEntitiesAndDocumentMedia() {
        val bytes = TlWriter(64).apply { writeRaw(documentMessage(10, peerChannel(777L))) }.toByteArray()
        val msg = ChatTlDecoder.decodeMessage(TlReader(bytes))!!
        assertEquals(10, msg.id)
        assertEquals(TgPeerKind.CHANNEL, msg.peer.kind)
        assertEquals(777L, msg.peer.id)
        assertEquals(ChatMediaKind.VIDEO, msg.media.kind)
        assertEquals(555L, msg.media.document?.id)
        assertEquals(1234L, msg.media.document?.size)
        assertEquals(listOf("bold"), msg.entities.map { it.type })
    }

    @Test
    fun decodeMessageTextUrlEntityExtra() {
        val bytes = textMessage(3, peerUser(42L), "halo link", withEntities = true)
        val msg = ChatTlDecoder.decodeMessage(TlReader(bytes))!!
        assertEquals(listOf("bold", "textUrl"), msg.entities.map { it.type })
        assertEquals("https://example.com", msg.entities[1].extra)
        assertEquals(5, msg.entities[1].offset)
    }

    @Test
    fun decodeDialogFilterConsumesTextWithEntitiesCtor() {
        val w = TlWriter(256)
        w.writeInt(TL_MESSAGES_DIALOG_FILTERS_RESULT)
        w.writeInt(0)
        w.writeInt(TL_VECTOR); w.writeInt(1)
        w.writeInt(TL_DIALOG_FILTER)
        w.writeInt(0) // flags
        w.writeInt(7) // id
        w.writeInt(TL_TEXT_WITH_ENTITIES)
        w.writeString("Kerja")
        emptyVector(w) // title entities
        // pinned_peers berisi InputPeer, bukan Peer: ctor inputPeerUser + id + access_hash.
        val inputUser = TlWriter(32).apply {
            writeInt(TL_INPUT_PEER_USER); writeLong(42L); writeLong(4242L)
        }.toByteArray()
        rawVector(w, listOf(inputUser))
        emptyVector(w) // include_peers -> actually pinned consumed above; include empty
        emptyVector(w) // exclude_peers
        val filters = ChatTlDecoder.decodeDialogFilters(TlReader(w.toByteArray()))
        assertEquals(1, filters.size)
        assertEquals(7, filters[0].id)
        assertEquals("Kerja", filters[0].title)
        assertEquals(listOf("u42"), filters[0].pinnedPeerKeys)
    }

    @Test
    fun decodeChannelDifferenceReadsPtsBeforeTimeout() {
        val w = TlWriter(128)
        w.writeInt(TL_UPDATES_CHANNEL_DIFFERENCE)
        w.writeInt(3) // flags: final bit0 + timeout bit1
        w.writeInt(42) // pts (sebelum timeout sesuai schema)
        w.writeInt(9) // timeout
        emptyVector(w) // messages
        emptyVector(w) // other_updates
        emptyVector(w) // chats
        emptyVector(w) // users
        val diff = ChatTlDecoder.decodeChannelDifference(TlReader(w.toByteArray()))
        assertEquals(42, diff.pts)
        assertTrue(diff.isFinal)
    }

    @Test
    fun decodeDifferenceSliceUsesTrailingState() {
        val w = TlWriter(128)
        w.writeInt(TL_UPDATES_DIFFERENCE_SLICE)
        w.writeInt(0)
        emptyVector(w); emptyVector(w); emptyVector(w); emptyVector(w); emptyVector(w)
        TlUpdatesState(145, 0, 1_700_000_000, 0, 0).serialize(w)
        val diff = ChatTlDecoder.decodeDifference(TlReader(w.toByteArray()))
        assertTrue(diff.isSlice)
        assertEquals(145, diff.state?.pts)
    }

    @Test
    fun decodeDialogsSliceDerivesNextOffset() {
        val dialogW = TlWriter(128)
        dialogW.writeInt(TL_DIALOG)
        dialogW.writeInt(0)
        dialogW.writeRaw(peerChannel(777L))
        dialogW.writeInt(5) // top_message
        dialogW.writeInt(5); dialogW.writeInt(0); dialogW.writeInt(0) // read inbox/outbox/unread
        dialogW.writeInt(0); dialogW.writeInt(0); dialogW.writeInt(0) // mentions/reactions/poll
        dialogW.writeInt(0x99622c0c.toInt()); dialogW.writeInt(0) // notify settings empty
        val w = TlWriter(512)
        w.writeInt(TL_MESSAGES_DIALOGS_SLICE)
        w.writeInt(0); w.writeInt(2)
        rawVector(w, listOf(dialogW.toByteArray()))
        rawVector(w, listOf(textMessage(5, peerChannel(777L), "isi", date = 1_700_000_500)))
        emptyVector(w); emptyVector(w)
        val page = ChatTlDecoder.decodeDialogsPage(TlReader(w.toByteArray()))
        assertTrue(page.isSlice)
        assertEquals(5, page.nextOffsetId)
        assertEquals(1_700_000_500, page.nextOffsetDate)
        assertEquals("ch777", page.nextOffsetPeerKey)
    }

    @Test
    fun getForumTopicsSerializerLayout() {
        val fn = ChatTlFunctions.messagesGetForumTopics(peer = InputPeer.Chat(5L), limit = 50)
        val w = TlWriter(128); fn.serialize(w)
        val r = TlReader(w.toByteArray())
        assertEquals(TL_MESSAGES_GET_FORUM_TOPICS, r.readInt())
        assertEquals(0, r.readInt()) // flags
        assertEquals(TL_INPUT_PEER_CHAT, r.readInt())
        assertEquals(5L, r.readLong())
        assertEquals(0, r.readInt()); assertEquals(0, r.readInt()); assertEquals(0, r.readInt())
        assertEquals(50, r.readInt())
        r.ensureConsumed()
    }

    @Test
    fun searchGlobalSerializerLayout() {
        val fn = ChatTlFunctions.messagesSearchGlobal("halo", limit = 25)
        val w = TlWriter(256); fn.serialize(w)
        val r = TlReader(w.toByteArray())
        assertEquals(TL_MESSAGES_SEARCH_GLOBAL, r.readInt())
        assertEquals(0, r.readInt())
        assertEquals("halo", r.readString())
        assertEquals(TL_INPUT_MESSAGES_FILTER_EMPTY, r.readInt())
        r.readInt(); r.readInt(); r.readInt() // min/max date, offset rate
        assertEquals(TL_INPUT_PEER_EMPTY, r.readInt())
        assertEquals(0, r.readInt())
        assertEquals(25, r.readInt())
        r.ensureConsumed()
    }
}
