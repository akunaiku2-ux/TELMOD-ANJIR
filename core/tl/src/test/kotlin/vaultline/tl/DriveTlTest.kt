/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.tl

/**
 * Unit test parser respons drive: ekstraksi channel, pesan ber-dokumen dengan thumb PhotoSize, message ID dari updates, exported auth, penolakan constructor ngawur, sama vektor DcOption.
 */

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveTlTest {

    @Test
    fun `extractChannels decodes created channel id, accessHash, title, and broadcast flag`() {
        val ch = TlWriter().apply {
            writeInt(TL_UPDATES)
            writeInt(TL_CHANNEL)
            writeInt((1 shl 5) or (1 shl 13)) // broadcast + access_hash
            writeInt(0) // flags2
            writeLong(1234567890L)
            writeLong(9876543210L)
            writeString("Vaultline Storage 01")
        }.toByteArray()

        val channels = DriveTlDecoder.extractChannels(ch)
        assertEquals(1, channels.size)
        assertEquals(1234567890L, channels[0].channelId)
        assertEquals(9876543210L, channels[0].accessHash)
        assertEquals("Vaultline Storage 01", channels[0].title)
        assertTrue(channels[0].isBroadcast)
    }

    @Test
    fun `extractMessages parses message with document containing PhotoSize thumb`() {
        val docRef = byteArrayOf(1, 2, 3, 4, 5, 6)
        val msgBytes = TlWriter().apply {
            writeInt(TL_MESSAGE)
            writeInt(1 shl 9) // media present
            writeInt(0) // flags2
            writeInt(42) // message id
            writeInt(TL_PEER_CHANNEL)
            writeLong(555L)
            writeInt(1_750_000_000) // date
            writeString("#td-delta-v1 ops=1")
            writeInt(TL_MESSAGE_MEDIA_DOCUMENT)
            writeInt(1 shl 0) // document present
            writeInt(TL_DOCUMENT)
            writeInt(1 shl 0) // thumbs vector present
            writeLong(777888L) // doc id
            writeLong(111222L) // access_hash
            writeBytes(docRef)
            writeInt(1_750_000_000) // date
            writeString("application/octet-stream")
            writeLong(4096L) // size
            writeInt(TL_VECTOR)
            writeInt(1)
            writeInt(0x75c78e60) // photoSize
            writeString("m")
            writeInt(100)
            writeInt(100)
            writeInt(256)
            writeInt(5) // dc_id
        }.toByteArray()

        val msgs = DriveTlDecoder.extractMessages(msgBytes)
        assertEquals(1, msgs.size)
        assertEquals(42, msgs[0].id)
        assertEquals(555L, msgs[0].channelId)
        assertEquals("#td-delta-v1 ops=1", msgs[0].text)
        val doc = msgs[0].document!!
        assertEquals(777888L, doc.id)
        assertEquals(111222L, doc.accessHash)
        assertArrayEquals(docRef, doc.fileReference)
        assertEquals(4096L, doc.size)
        assertEquals(5, doc.dcId)
    }

    @Test
    fun `extractMessageIdsFromUpdates extracts updateMessageID values`() {
        val raw = TlWriter().apply {
            writeInt(TL_UPDATES)
            writeInt(TL_UPDATE_MESSAGE_ID)
            writeInt(109)
            writeLong(999999L)
        }.toByteArray()
        assertEquals(listOf(109), DriveTlDecoder.extractMessageIdsFromUpdates(raw))
    }

    @Test
    fun `TgAuthExportedResult decodes id and bytes strictly`() {
        val authBytes = byteArrayOf(10, 20, 30, 40)
        val raw = TlWriter().apply {
            writeInt(TL_AUTH_EXPORTED_AUTHORIZATION)
            writeLong(424242L)
            writeBytes(authBytes)
        }.toByteArray()
        val decoded = TgAuthExportedResult.decode(raw)
        assertEquals(424242L, decoded.id)
        assertArrayEquals(authBytes, decoded.bytes)
    }

    @Test(expected = TlException.UnknownConstructor::class)
    fun `TgUserInfo rejects unknown constructor instead of guessing fields`() {
        val bogus = TlWriter().apply {
            writeInt(0x12345678)
            writeLong(1L)
        }.toByteArray()
        TgUserInfo.decode(TlReader(bogus))
    }

    @Test
    fun `TgDcConfig decodes dcOption vector accurately`() {
        val raw = TlWriter().apply {
            writeInt(TL_CONFIG)
            writeInt(0) // flags
            writeInt(1_750_000_000) // date
            writeInt(1_750_003_600) // expires
            writeBool(false) // test_mode
            writeInt(2) // this_dc
            writeInt(TL_VECTOR)
            writeInt(1)
            writeInt(TL_DC_OPTION)
            writeInt(0)
            writeInt(5)
            writeString("149.154.171.5")
            writeInt(443)
        }.toByteArray()
        val cfg = TgDcConfig.decode(raw)
        assertEquals(false, cfg.testMode)
        assertEquals(2, cfg.thisDc)
        assertEquals(1, cfg.dcOptions.size)
        assertEquals("149.154.171.5", cfg.dcOptions[0].ipAddress)
    }
}
