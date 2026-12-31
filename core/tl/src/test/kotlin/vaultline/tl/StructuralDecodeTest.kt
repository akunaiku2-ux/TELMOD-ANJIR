/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.tl

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Golden tests for structural TL decoding (Stage 7, M-7). Payloads are hand-built
 * per the layer-237 schema; the bait test embeds fake constructor bytes inside a
 * message text, which the legacy byte-scan could misread as a phantom message.
 */
class StructuralDecodeTest {

    private fun TlWriter.rawVector(segments: List<ByteArray>) {
        writeVector(segments) { wr, seg -> wr.writeRaw(seg) }
    }

    private fun documentBytes(): ByteArray {
        val w = TlWriter(512)
        w.writeInt(TL_DOCUMENT)
        w.writeInt(0) // flags: no thumbs / video thumbs
        w.writeLong(9001L)
        w.writeLong(777L)
        w.writeBytes(byteArrayOf(1, 2, 3))
        w.writeInt(1700000000)
        w.writeString("video/mp4")
        w.writeLong(123456L)
        w.writeInt(2) // dc_id
        w.writeVector(listOf("clip.mp4")) { wr, name ->
            wr.writeInt(TL_DOC_ATTR_FILENAME)
            wr.writeString(name)
        }
        return w.toByteArray()
    }

    private fun messageBytes(
        id: Int,
        channelId: Long,
        date: Int,
        text: String,
        withDocument: Boolean = false,
    ): ByteArray {
        val w = TlWriter(1024)
        w.writeInt(TL_MESSAGE)
        w.writeInt(if (withDocument) 1 shl 9 else 0) // flags: media bit9
        w.writeInt(0) // flags2
        w.writeInt(id)
        w.writeInt(TL_PEER_CHANNEL)
        w.writeLong(channelId)
        w.writeInt(date)
        w.writeString(text)
        if (withDocument) {
            w.writeInt(0x52d8ccd9) // messageMediaDocument
            w.writeInt(1) // flags: document present
            w.writeRaw(documentBytes())
        }
        return w.toByteArray()
    }

    private fun channelBytes(id: Long, accessHash: Long, title: String): ByteArray {
        val w = TlWriter(512)
        w.writeInt(TL_CHANNEL)
        w.writeInt((1 shl 5) or (1 shl 13)) // broadcast + access_hash present
        w.writeInt(0) // flags2
        w.writeLong(id)
        w.writeLong(accessHash)
        w.writeString(title)
        // username absent (bit6 off)
        w.writeInt(0x1c6e1c11) // chatPhoto
        w.writeInt(0) // photo flags
        w.writeLong(555L) // photo_id
        w.writeInt(2) // dc_id
        w.writeInt(1700000000) // date
        return w.toByteArray()
    }

    private fun userBytes(id: Long, accessHash: Long): ByteArray {
        val w = TlWriter(256)
        w.writeInt(TL_USER)
        w.writeInt(1) // flags: access_hash present (bit0)
        w.writeInt(0) // flags2
        w.writeLong(id)
        w.writeLong(accessHash)
        return w.toByteArray()
    }

    private fun dialogBytes(peerChannelId: Long, topMessage: Int): ByteArray {
        val w = TlWriter(256)
        w.writeInt(TL_DIALOG)
        w.writeInt(0) // flags
        w.writeInt(TL_PEER_CHANNEL)
        w.writeLong(peerChannelId)
        w.writeInt(topMessage)
        w.writeInt(topMessage) // read_inbox_max_id
        w.writeInt(topMessage) // read_outbox_max_id
        w.writeInt(0) // unread_count
        w.writeInt(0) // unread_mentions_count
        w.writeInt(0) // unread_reactions_count
        w.writeInt(0) // unread_poll_votes_count
        w.writeInt(0x99622c0cL.toInt()) // peerNotifySettings
        w.writeInt(0) // notify flags: everything conditional absent
        return w.toByteArray()
    }

    @Test
    fun structuralMessagesEnvelopeIgnoresCtorBaitInText() {
        // Embed the TL_MESSAGE constructor signature (little-endian) inside the text.
        val bait = String(byteArrayOf(0xd3.toByte(), 0xb9.toByte(), 0, 0x76), Charsets.UTF_8)
        val baitText = "look:$bait" + "y".repeat(64)
        val w = TlWriter(2048)
        w.writeInt(TL_MESSAGES_MESSAGES)
        w.rawVector(
            listOf(
                messageBytes(1, 777L, 1700000000, baitText),
                messageBytes(2, 777L, 1700000100, "second"),
            ),
        )
        w.rawVector(emptyList()) // topics
        w.rawVector(emptyList()) // chats
        w.rawVector(emptyList()) // users
        val bytes = w.toByteArray()

        val logs = ArrayList<String>()
        DriveTlDecoder.structuralFallbackLogger = { logs.add(it) }
        try {
            val messages = DriveTlDecoder.extractMessages(bytes)
            assertEquals(listOf(1, 2), messages.map { it.id })
            assertEquals(baitText, messages[0].text)
            assertEquals("second", messages[1].text)
            assertTrue("structural path must not fall back, logs=$logs", logs.isEmpty())
        } finally {
            DriveTlDecoder.structuralFallbackLogger = null
        }
    }

    @Test
    fun structuralDialogsPage() {
        val w = TlWriter(2048)
        w.writeInt(TL_MESSAGES_DIALOGS_SLICE)
        w.writeInt(0) // flags: no topics
        w.writeInt(1) // count
        w.rawVector(listOf(dialogBytes(777L, 42)))
        w.rawVector(listOf(messageBytes(42, 777L, 1700000000, "top")))
        w.rawVector(listOf(channelBytes(777L, 31337L, "Vault")))
        w.rawVector(emptyList()) // users
        val page = DriveTlDecoder.decodeDialogsPage(w.toByteArray(), limit = 1)
        assertEquals(1, page.dialogCount)
        assertEquals(1, page.totalCount)
        assertTrue(page.isSlice)
        assertEquals(listOf(777L), page.channels.map { it.channelId })
        assertEquals("Vault", page.channels[0].title)
        assertEquals(31337L, page.channels[0].accessHash)
        assertEquals(InputPeer.Channel(777L, 31337L), page.nextOffsetPeer)
        assertEquals(42, page.nextOffsetId)
        assertEquals(1700000000, page.nextOffsetDate)
        assertTrue(page.hasMore)
    }

    @Test
    fun structuralChannelDifferenceViaResult() {
        val w = TlWriter(2048)
        w.writeInt(TL_UPDATES_CHANNEL_DIFFERENCE)
        w.writeInt(1) // flags: final bit0
        w.writeInt(99) // pts
        w.rawVector(listOf(messageBytes(7, 777L, 1700000000, "part", withDocument = true)))
        w.rawVector(emptyList()) // other_updates
        w.rawVector(emptyList()) // chats
        w.rawVector(emptyList()) // users
        val result = ChannelDifferenceResult.decode(w.toByteArray()) as ChannelDifferenceResult.Diff
        assertTrue(result.isFinal)
        assertEquals(99, result.pts)
        assertEquals(listOf(7), result.messageIds)
        assertEquals(1, result.documents.size)
        assertEquals(9001L, result.documents[0].id)
        assertEquals("clip.mp4", result.documents[0].fileName)
        assertEquals(123456L, result.documents[0].size)
    }

    @Test
    fun structuralUpdatesWrapperAndMessageIds() {
        val updateMsg = TlWriter(1024).apply {
            writeInt(TL_UPDATE_NEW_MESSAGE)
            writeRaw(messageBytes(55, 777L, 1700000000, "hello"))
            writeInt(100) // pts
            writeInt(1) // pts_count
        }.toByteArray()
        val updateId = TlWriter(64).apply {
            writeInt(TL_UPDATE_MESSAGE_ID)
            writeInt(4242)
            writeLong(987654321L)
        }.toByteArray()
        val w = TlWriter(2048)
        w.writeInt(TL_UPDATES)
        w.rawVector(listOf(updateMsg, updateId))
        w.rawVector(emptyList()) // users
        w.rawVector(emptyList()) // chats
        w.writeInt(1700000000) // date
        w.writeInt(7) // seq
        val bytes = w.toByteArray()

        val messages = DriveTlDecoder.extractMessages(bytes)
        assertEquals(listOf(55), messages.map { it.id })
        assertEquals("hello", messages[0].text)
        assertEquals(listOf(4242), DriveTlDecoder.extractMessageIdsFromUpdates(bytes))
    }

    @Test
    fun structuralFallbackOnUnknownTopCtor() {
        val w = TlWriter(1024)
        w.writeInt(0x0badf00d)
        w.writeRaw(messageBytes(9, 777L, 1700000000, "rescued"))
        val logs = ArrayList<String>()
        DriveTlDecoder.structuralFallbackLogger = { logs.add(it) }
        try {
            val messages = DriveTlDecoder.extractMessages(w.toByteArray())
            assertEquals(listOf(9), messages.map { it.id })
            assertEquals(1, logs.size)
            assertTrue(logs[0].contains("extractMessages"))
        } finally {
            DriveTlDecoder.structuralFallbackLogger = null
        }
    }

    @Test
    fun skipperConsumesSegmentsExactlyAndRejectsUnknown() {
        for (segment in listOf(userBytes(4242L, 987654321L), dialogBytes(777L, 42), channelBytes(777L, 31337L, "Vault"))) {
            val reader = TlReader(segment)
            TlStructuralSkipper.skipValue(reader)
            assertEquals(0, reader.remaining)
            val rawReader = TlReader(segment)
            assertArrayEquals(segment, TlStructuralSkipper.readRawValue(rawReader))
        }

        val unknown = TlWriter(16).apply { writeInt(0x12345678) }.toByteArray()
        try {
            TlStructuralSkipper.skipValue(TlReader(unknown))
            fail("unknown constructor must fail loudly")
        } catch (expected: TlStructuralSkipper.StructuralException) {
            assertTrue(expected.message.orEmpty().contains("unknown"))
        }
    }
}
