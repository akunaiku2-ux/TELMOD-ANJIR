/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.tl

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveTlTest {

    // Konstanta private di DriveTl.kt tidak terjangkau dari file test; pakai literal skema.
    private val photoSizeCtor = 0x75c78e60
    private val photoCachedSizeCtor = 0x021e1ad6
    private val videoSizeCtor = 0xde33b094.toInt()
    private val docAttrImageSizeCtor = 0x6c37c15c
    private val docAttrVideoCtor = 0x43c57c48
    private val docAttrAudioCtor = 0x9852f9c6.toInt()

    // Dibangun manual agar urutan vector persis seperti decoder.
    private fun buildDocument(withUnknownAttr: Boolean): ByteArray {
        val w = TlWriter(1024)
        w.writeInt(TL_DOCUMENT)
        w.writeInt(0b11)
        w.writeLong(111L); w.writeLong(222L)
        w.writeBytes(byteArrayOf(9, 9, 9))
        w.writeInt(1700000000)
        w.writeString("video/mp4")
        w.writeLong(1234567L)
        // thumbs vector
        w.writeInt(TL_VECTOR); w.writeInt(2)
        w.writeInt(photoCachedSizeCtor); w.writeString("s"); w.writeInt(100); w.writeInt(100); w.writeBytes(byteArrayOf(1, 2, 3))
        w.writeInt(photoSizeCtor); w.writeString("m"); w.writeInt(320); w.writeInt(320); w.writeInt(9999)
        // video_thumbs vector
        w.writeInt(TL_VECTOR); w.writeInt(1)
        w.writeInt(videoSizeCtor); w.writeInt(0); w.writeString("m"); w.writeInt(320); w.writeInt(180); w.writeInt(555)
        w.writeInt(4) // dc_id
        // attributes vector
        w.writeInt(TL_VECTOR)
        if (withUnknownAttr) {
            w.writeInt(3)
            w.writeInt(TL_DOC_ATTR_FILENAME); w.writeString("clip.mp4")
            w.writeInt(0x7fffffff) // atribut tak dikenal -> abort atlet, field sebelumnya tetap
            w.writeInt(docAttrImageSizeCtor); w.writeInt(640); w.writeInt(360)
        } else {
            w.writeInt(2)
            w.writeInt(docAttrVideoCtor); w.writeInt(1 shl 1); w.writeDouble(12.5); w.writeInt(640); w.writeInt(360)
            w.writeInt(docAttrAudioCtor); w.writeInt(0); w.writeInt(33)
        }
        return w.toByteArray()
    }

    @Test
    fun decodeDocumentFullFieldsAndUnknownAttrAbortKeepsPrior() {
        val doc = DriveTlDecoder.decodeDocument(TlReader(buildDocument(withUnknownAttr = true)))
        assertNotNull(doc)
        doc!!
        assertEquals(111L, doc.id)
        assertEquals(222L, doc.accessHash)
        assertArrayEquals(byteArrayOf(9, 9, 9), doc.fileReference)
        assertEquals("video/mp4", doc.mimeType)
        assertEquals(1234567L, doc.size)
        assertEquals(4, doc.dcId)
        assertEquals("clip.mp4", doc.fileName)
        assertArrayEquals(byteArrayOf(1, 2, 3), doc.strippedThumb)
        assertEquals("m", doc.thumbSizeType)
        // imageSize tidak terbaca karena atribut tak dikenal menghentikan walk.
        assertEquals(0, doc.width)
        assertEquals(0.0, doc.durationSec, 0.0)
    }

    @Test
    fun decodeDocumentVideoAndAudioAttributes() {
        val doc = DriveTlDecoder.decodeDocument(TlReader(buildDocument(withUnknownAttr = false)))!!
        assertEquals(640, doc.width)
        assertEquals(360, doc.height)
        assertEquals(33.0, doc.durationSec, 0.0) // audio terakhir menang atas video
    }

    @Test
    fun decodeDocumentEmptyReturnsNull() {
        val w = TlWriter(16); w.writeInt(TL_DOCUMENT_EMPTY); w.writeLong(5L)
        assertNull(DriveTlDecoder.decodeDocument(TlReader(w.toByteArray())))
    }

    @Test
    fun tgDcConfigDecodeWithSecret() {
        val w = TlWriter(256)
        w.writeInt(TL_CONFIG)
        w.writeInt(0) // flags
        w.writeInt(111) // date
        w.writeInt(222) // expires
        w.writeBool(true) // test_mode
        w.writeInt(3) // this_dc
        w.writeInt(TL_VECTOR); w.writeInt(1)
        w.writeInt(TL_DC_OPTION)
        w.writeInt((1 shl 0) or (1 shl 3) or (1 shl 10)) // ipv6 + cdn + secret
        w.writeInt(3)
        w.writeString("149.154.175.100")
        w.writeInt(443)
        w.writeBytes(byteArrayOf(1, 2, 3, 4))
        val cfg = TgDcConfig.decode(w.toByteArray())
        assertTrue(cfg.testMode)
        assertEquals(3, cfg.thisDc)
        assertEquals(1, cfg.dcOptions.size)
        val opt = cfg.dcOptions[0]
        assertEquals(3, opt.id)
        assertEquals("149.154.175.100", opt.ipAddress)
        assertEquals(443, opt.port)
        assertTrue(opt.ipv6); assertTrue(opt.cdn); assertTrue(!opt.mediaOnly)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), opt.secret)
    }

    @Test
    fun extractMessagesFindsCraftedChannelMessage() {
        val w = TlWriter(256)
        w.writeInt(TL_MESSAGE)
        w.writeInt(0); w.writeInt(0) // flags, flags2
        w.writeInt(77) // id
        w.writeInt(TL_PEER_CHANNEL); w.writeLong(555L)
        w.writeInt(1700000000) // date
        w.writeString("hello world")
        val messages = DriveTlDecoder.extractMessages(w.toByteArray())
        assertEquals(1, messages.size)
        assertEquals(77, messages[0].id)
        assertEquals(555L, messages[0].channelId)
        assertEquals("hello world", messages[0].text)
        assertEquals(1700000000, messages[0].date)
    }

    @Test
    fun decodeChannelPrefixValidAndInvalid() {
        val w = TlWriter(256)
        w.writeInt(TL_CHANNEL)
        w.writeInt((1 shl 0) or (1 shl 5) or (1 shl 6) or (1 shl 13))
        w.writeInt(0)
        w.writeLong(999L); w.writeLong(4242L)
        w.writeString("Chan"); w.writeString("channame")
        val info = DriveTlDecoder.decodeChannelPrefix(w.toByteArray(), 0)
        assertNotNull(info)
        info!!
        assertEquals(999L, info.channelId)
        assertEquals(4242L, info.accessHash)
        assertEquals("Chan", info.title)
        assertEquals("channame", info.username)
        assertTrue(info.isBroadcast); assertTrue(info.isCreator)

        val bad = TlWriter(128)
        bad.writeInt(TL_CHANNEL); bad.writeInt(1); bad.writeInt(0)
        bad.writeLong(0L); bad.writeString("X")
        assertNull(DriveTlDecoder.decodeChannelPrefix(bad.toByteArray(), 0))
    }

    @Test
    fun channelDifferenceEmptyAndTooLongDecode() {
        val w = TlWriter(64)
        w.writeInt(TL_UPDATES_CHANNEL_DIFFERENCE_EMPTY)
        w.writeInt(0b11) // final + timeout
        w.writeInt(55) // pts
        w.writeInt(9) // timeout
        val empty = ChannelDifferenceResult.decode(w.toByteArray())
        assertTrue(empty is ChannelDifferenceResult.Empty)
        empty as ChannelDifferenceResult.Empty
        assertTrue(empty.isFinal); assertEquals(55, empty.pts); assertEquals(9, empty.timeoutSeconds)

        val w2 = TlWriter(64)
        w2.writeInt(TL_UPDATES_CHANNEL_DIFFERENCE_TOO_LONG)
        w2.writeInt(0b10)
        w2.writeInt(9)
        val tooLong = ChannelDifferenceResult.decode(w2.toByteArray())
        assertTrue(tooLong is ChannelDifferenceResult.TooLong)
        assertEquals(9, (tooLong as ChannelDifferenceResult.TooLong).timeoutSeconds)
    }
}
