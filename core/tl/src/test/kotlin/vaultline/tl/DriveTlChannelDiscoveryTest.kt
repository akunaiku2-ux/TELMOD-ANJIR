/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.tl

/**
 * Unit test buat ngebuktiin decoding channel#7ad15240, paginasi dialogsSlice,
 * nama file asli dari documentAttributeFilename, sama skip fwd_from/reply_to biar nggak nyasar lagi.
 */

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveTlChannelDiscoveryTest {
    @Test
    fun `decodeChannelPrefix parses creator broadcast megagroup left min flags`() {
        val w = TlWriter()
        w.writeInt(0) // dummy outer ctor offset so extractChannels starts at idx=4
        val flags = (1 shl 0) or (1 shl 5) or (1 shl 6) or (1 shl 13) // creator + broadcast + username + access_hash
        w.writeInt(TL_CHANNEL)
        w.writeInt(flags)
        w.writeInt(0) // flags2
        w.writeLong(123456789L)
        w.writeLong(987654321L)
        w.writeString("My Vault")
        w.writeString("my_vault")

        val channels = DriveTlDecoder.extractChannels(w.toByteArray())
        assertEquals(1, channels.size)
        val ch = channels.first()
        assertEquals(123456789L, ch.channelId)
        assertEquals(987654321L, ch.accessHash)
        assertEquals("My Vault", ch.title)
        assertEquals("my_vault", ch.username)
        assertTrue(ch.isCreator)
        assertTrue(ch.isBroadcast)
        assertFalse(ch.isMegagroup)
        assertFalse(ch.isLeft)
        assertFalse(ch.isMin)
    }

    @Test
    fun `decodeChannelPrefix parses megagroup and min without access hash`() {
        val w = TlWriter()
        w.writeInt(0)
        val flags = (1 shl 8) or (1 shl 12) or (1 shl 2) // megagroup + min + left
        w.writeInt(TL_CHANNEL)
        w.writeInt(flags)
        w.writeInt(0)
        w.writeLong(222333L)
        w.writeString("Old Group")

        val ch = DriveTlDecoder.extractChannels(w.toByteArray()).single()
        assertEquals(222333L, ch.channelId)
        assertNull(ch.accessHash)
        assertTrue(ch.isMegagroup)
        assertTrue(ch.isMin)
        assertTrue(ch.isLeft)
    }

    @Test
    fun `decodeDialogsPage computes next pagination offset from dialogsSlice`() {
        val w = TlWriter()
        w.writeInt(TL_MESSAGES_DIALOGS_SLICE)
        w.writeInt(0) // flags
        w.writeInt(10) // count
        // dialog vector (1 entry)
        w.writeInt(TL_VECTOR)
        w.writeInt(1)
        w.writeInt(TL_DIALOG)
        w.writeInt(0) // dialog flags
        w.writeInt(TL_PEER_CHANNEL)
        w.writeLong(555L)
        w.writeInt(77) // top_message
        // messages vector (1 entry matching channel 555 msg 77)
        w.writeInt(TL_VECTOR)
        w.writeInt(1)
        w.writeInt(TL_MESSAGE)
        w.writeInt(0) // flags
        w.writeInt(0) // flags2
        w.writeInt(77)
        w.writeInt(TL_PEER_CHANNEL)
        w.writeLong(555L)
        w.writeInt(1_735_000_123) // date
        w.writeString("latest")
        // chats vector (1 channel)
        w.writeInt(TL_VECTOR)
        w.writeInt(1)
        w.writeInt(TL_CHANNEL)
        w.writeInt((1 shl 0) or (1 shl 5) or (1 shl 13))
        w.writeInt(0)
        w.writeLong(555L)
        w.writeLong(8888L)
        w.writeString("Backup Channel")

        val page = DriveTlDecoder.decodeDialogsPage(w.toByteArray(), limit = 1)
        assertTrue(page.isSlice)
        assertEquals(10, page.totalCount)
        assertEquals(1, page.channels.size)
        assertEquals(1, page.dialogCount)
        assertTrue(page.hasMore)
        assertEquals(77, page.nextOffsetId)
        assertEquals(1_735_000_123, page.nextOffsetDate)
        assertEquals(InputPeer.Channel(555L, 8888L), page.nextOffsetPeer)
    }

    @Test
    fun `decodeDialogsPage marks final messages_dialogs page complete`() {
        val w = TlWriter()
        w.writeInt(TL_MESSAGES_DIALOGS)
        w.writeInt(0) // flags
        w.writeInt(TL_VECTOR)
        w.writeInt(1)
        w.writeInt(TL_CHANNEL)
        w.writeInt((1 shl 5) or (1 shl 13))
        w.writeInt(0)
        w.writeLong(700L)
        w.writeLong(999L)
        w.writeString("Final Channel")

        val page = DriveTlDecoder.decodeDialogsPage(w.toByteArray(), limit = 1)
        assertFalse(page.isSlice)
        assertFalse(page.hasMore)
        assertEquals(1, page.channels.size)
    }

    @Test
    fun `decodeMessagePrefix extracts forwarded and replied document with real filename`() {
        val w = TlWriter()
        w.writeInt(TL_MESSAGES_CHANNEL_MESSAGES)
        val flags = (1 shl 2) or (1 shl 3) or (1 shl 9) // fwd_from + reply_to + media
        w.writeInt(TL_MESSAGE)
        w.writeInt(flags)
        w.writeInt(0) // flags2
        w.writeInt(42) // id
        w.writeInt(TL_PEER_CHANNEL)
        w.writeLong(101L)
        // fwd_from (messageFwdHeader#4e4df4bb)
        w.writeInt(0x4e4df4bb)
        w.writeInt((1 shl 5) or (1 shl 2)) // from_name + channel_post
        w.writeString("Source Author")
        w.writeInt(1_730_000_000)
        w.writeInt(9)
        // reply_to (messageReplyHeader#ddb5ab75)
        w.writeInt(0xddb5ab75L.toInt())
        w.writeInt(1 shl 4) // reply_to_msg_id
        w.writeInt(41)
        // date + message text
        w.writeInt(1_735_111_222)
        w.writeString("#backup")
        // media document
        w.writeInt(TL_MESSAGE_MEDIA_DOCUMENT)
        w.writeInt(1 shl 0) // has document
        w.writeInt(TL_DOCUMENT)
        w.writeInt(0) // doc flags (no thumbs)
        w.writeLong(77777L) // doc id
        w.writeLong(88888L) // access hash
        w.writeBytes(byteArrayOf(1, 2, 3, 4)) // file_reference
        w.writeInt(1_735_111_222) // date
        w.writeString("application/octet-stream") // mime
        w.writeLong(1024L * 1024L) // size
        w.writeInt(5) // dc_id
        // attributes vector: video + filename
        w.writeInt(TL_VECTOR)
        w.writeInt(2)
        w.writeInt(0x43c57c48) // documentAttributeVideo
        w.writeInt(1 shl 1) // supports_streaming
        w.writeDouble(12.5)
        w.writeInt(1920)
        w.writeInt(1080)
        w.writeInt(TL_DOC_ATTR_FILENAME)
        w.writeString("archive_backup.tar.001")

        val msgs = DriveTlDecoder.extractMessages(w.toByteArray())
        assertEquals(1, msgs.size)
        val msg = msgs.first()
        assertEquals(42, msg.id)
        assertEquals(101L, msg.channelId)
        val doc = msg.document
        assertNotNull(doc)
        assertEquals(5, doc!!.dcId)
        assertEquals("archive_backup.tar.001", doc.fileName)
    }

    @Test
    fun `api functions serialize messagesGetDialogs and channelsGetAdminedPublicChannels`() {
        val dialogsWriter = TlWriter()
        ApiFunctions.messagesGetDialogs(folderId = 1, offsetDate = 100, offsetId = 5, offsetPeer = InputPeer.Empty, limit = 50)
            .serialize(dialogsWriter)
        val dr = TlReader(dialogsWriter.toByteArray())
        assertEquals(TL_MESSAGES_GET_DIALOGS, dr.readInt())
        assertEquals(1 shl 1, dr.readInt()) // folder_id flag set
        assertEquals(1, dr.readInt()) // folderId
        assertEquals(100, dr.readInt())
        assertEquals(5, dr.readInt())
        assertEquals(TL_INPUT_PEER_EMPTY, dr.readInt())
        assertEquals(50, dr.readInt())
        assertEquals(0L, dr.readLong())

        val adminedWriter = TlWriter()
        ApiFunctions.channelsGetAdminedPublicChannels().serialize(adminedWriter)
        val ar = TlReader(adminedWriter.toByteArray())
        assertEquals(TL_CHANNELS_GET_ADMINED_PUBLIC_CHANNELS, ar.readInt())
        assertEquals(0, ar.readInt())
    }
}
