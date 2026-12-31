/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.tl

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiTlTest {

    private fun TlFunction<*>.bytes(): ByteArray {
        val w = TlWriter(512); serialize(w); return w.toByteArray()
    }

    @Test
    fun invokeWithLayerInitConnectionLayout() {
        val fn = InvokeWithLayer(
            query = InitConnection(
                apiId = 123, deviceModel = "Pixel", systemVersion = "Android 15",
                appVersion = "1.0.11", systemLangCode = "en", langPack = "", langCode = "en",
                query = ApiFunctions.helpGetConfig(),
            ),
        )
        val r = TlReader(fn.bytes())
        assertEquals(TL_INVOKE_WITH_LAYER, r.readInt())
        assertEquals(TL_LAYER, r.readInt())
        assertEquals(TL_INIT_CONNECTION, r.readInt())
        assertEquals(0, r.readInt()) // flags
        assertEquals(123, r.readInt())
        assertEquals("Pixel", r.readString())
        assertEquals("Android 15", r.readString())
        assertEquals("1.0.11", r.readString())
        assertEquals("en", r.readString())
        assertEquals("", r.readString())
        assertEquals("en", r.readString())
        assertEquals(TL_HELP_GET_CONFIG, r.readInt())
        r.ensureConsumed()
    }

    @Test
    fun authSignInSerializeFlagsOne() {
        val r = TlReader(ApiFunctions.authSignIn("+62812", "hash", "12345").bytes())
        assertEquals(TL_AUTH_SIGN_IN, r.readInt())
        assertEquals(1, r.readInt()) // flags bit0 -> phone_code hadir
        assertEquals("+62812", r.readString())
        assertEquals("hash", r.readString())
        assertEquals("12345", r.readString())
        r.ensureConsumed()
    }

    @Test
    fun authSendCodeAndImportBotSerialize() {
        val r = TlReader(ApiFunctions.authSendCode("+62812", 2040, "apiHash").bytes())
        assertEquals(TL_AUTH_SEND_CODE, r.readInt())
        assertEquals("+62812", r.readString())
        assertEquals(2040, r.readInt())
        assertEquals("apiHash", r.readString())
        assertEquals(TL_CODE_SETTINGS, r.readInt())
        assertEquals(0, r.readInt())
        r.ensureConsumed()

        val rb = TlReader(ApiFunctions.authImportBotAuthorization(2040, "h", "123:ABC").bytes())
        assertEquals(TL_AUTH_IMPORT_BOT_AUTH, rb.readInt())
        assertEquals(0, rb.readInt()) // flags:int
        assertEquals(2040, rb.readInt())
        assertEquals("h", rb.readString())
        assertEquals("123:ABC", rb.readString())
        rb.ensureConsumed()
    }

    @Test
    fun uploadGetFileSerializeAndResponseDecode() {
        val fn = ApiFunctions.uploadGetFile(
            InputDocumentFileLocation(111L, 222L, byteArrayOf(9, 9), "m"),
            offset = 1048576L, limit = 524288, precise = false,
        )
        val r = TlReader(fn.bytes())
        assertEquals(TL_UPLOAD_GET_FILE, r.readInt())
        assertEquals(0, r.readInt())
        assertEquals(TL_INPUT_DOC_FILE_LOCATION, r.readInt())
        assertEquals(111L, r.readLong()); assertEquals(222L, r.readLong())
        assertArrayEquals(byteArrayOf(9, 9), r.readBytes())
        assertEquals("m", r.readString())
        assertEquals(1048576L, r.readLong()); assertEquals(524288, r.readInt())
        r.ensureConsumed()

        val dataW = TlWriter(64)
        dataW.writeInt(TL_UPLOAD_FILE); dataW.writeInt(2); dataW.writeInt(1700000000); dataW.writeBytes(byteArrayOf(1, 2, 3))
        val data = fn.responseDecoder.decode(TlReader(dataW.toByteArray()))
        assertTrue(data is UploadFileResult.Data)
        assertArrayEquals(byteArrayOf(1, 2, 3), (data as UploadFileResult.Data).bytes)

        val cdnW = TlWriter(64)
        cdnW.writeInt(TL_UPLOAD_FILE_CDN_REDIRECT); cdnW.writeInt(77); cdnW.writeBytes(byteArrayOf(5, 5, 5))
        val cdn = fn.responseDecoder.decode(TlReader(cdnW.toByteArray()))
        assertTrue(cdn is UploadFileResult.CdnRedirect)
        assertEquals(77, (cdn as UploadFileResult.CdnRedirect).dcId)
    }

    @Test
    fun sendUploadedDocumentBigVideoLayout() {
        val fn = ApiFunctions.messagesSendUploadedDocument(
            peer = InputPeer.Channel(555L, 777L),
            fileId = 9999L, parts = 20, storedName = "f.bin.part.001", mimeType = "video/mp4",
            isBig = true, randomId = 424242L, caption = "cap", md5Checksum = "",
            imageWidth = 640, imageHeight = 360, videoDurationSec = 12.5, isVideo = true,
        )
        val r = TlReader(fn.bytes())
        assertEquals(TL_MESSAGES_SEND_MEDIA, r.readInt())
        assertEquals(0, r.readInt()) // sendMedia flags
        assertEquals(TL_INPUT_PEER_CHANNEL, r.readInt())
        assertEquals(555L, r.readLong()); assertEquals(777L, r.readLong())
        assertEquals(TL_INPUT_MEDIA_UPLOADED_DOCUMENT, r.readInt())
        val docFlags = r.readInt()
        assertTrue("force_file bit4 harus set", (docFlags and (1 shl 4)) != 0)
        assertTrue("tanpa thumb bit2 harus kosong", (docFlags and (1 shl 2)) == 0)
        assertEquals(TL_INPUT_FILE_BIG, r.readInt())
        assertEquals(9999L, r.readLong()); assertEquals(20, r.readInt())
        assertEquals("f.bin.part.001", r.readString())
        assertEquals("video/mp4", r.readString())
        assertEquals(TL_VECTOR, r.readInt()); assertEquals(2, r.readInt())
        assertEquals(TL_DOC_ATTR_FILENAME, r.readInt()); assertEquals("f.bin.part.001", r.readString())
        assertEquals(0x43c57c48, r.readInt()) // documentAttributeVideo
        assertEquals(1 shl 1, r.readInt()) // supports_streaming
        assertEquals(12.5, r.readDouble(), 0.0)
        assertEquals(640, r.readInt()); assertEquals(360, r.readInt())
        assertEquals("cap", r.readString())
        assertEquals(424242L, r.readLong())
        r.ensureConsumed()
    }

    @Test
    fun sendUploadedDocumentSmallFileMd5Branch() {
        val fn = ApiFunctions.messagesSendUploadedDocument(
            peer = InputPeer.Chat(42L), fileId = 31337L, parts = 3, storedName = "a.txt",
            mimeType = "text/plain", isBig = false, randomId = 7L, md5Checksum = "deadbeef",
        )
        val r = TlReader(fn.bytes())
        assertEquals(TL_MESSAGES_SEND_MEDIA, r.readInt())
        r.readInt()
        assertEquals(TL_INPUT_PEER_CHAT, r.readInt()); assertEquals(42L, r.readLong())
        assertEquals(TL_INPUT_MEDIA_UPLOADED_DOCUMENT, r.readInt())
        r.readInt() // docFlags
        assertEquals(TL_INPUT_FILE, r.readInt())
        assertEquals(31337L, r.readLong()); assertEquals(3, r.readInt())
        assertEquals("a.txt", r.readString())
        assertEquals("deadbeef", r.readString()) // md5 hanya untuk inputFile kecil
        assertEquals("text/plain", r.readString())
        assertEquals(TL_VECTOR, r.readInt()); assertEquals(1, r.readInt())
        r.readInt(); r.readString() // filename attr
        assertEquals("", r.readString()) // caption
        assertEquals(7L, r.readLong())
        r.ensureConsumed()
    }

    @Test
    fun adminRightsFlagsAndCreateChannel() {
        assertEquals(0b1110, ChatAdminRights.minimalStorageBot().computeFlags())
        assertEquals(0, ChatAdminRights.revoked().computeFlags())

        val r = TlReader(ApiFunctions.channelsCreateChannel("Title", "About").bytes())
        assertEquals(TL_CHANNELS_CREATE_CHANNEL, r.readInt())
        assertEquals(1, r.readInt()) // broadcast bit0
        assertEquals("Title", r.readString())
        assertEquals("About", r.readString())
        r.ensureConsumed()
    }

    @Test
    fun inputPeerSerializers() {
        fun bytesOf(peer: InputPeer): ByteArray {
            val w = TlWriter(32); peer.serialize(w); return w.toByteArray()
        }
        val self = TlReader(bytesOf(InputPeer.Self))
        assertEquals(TL_INPUT_PEER_SELF, self.readInt()); self.ensureConsumed()

        val empty = TlReader(bytesOf(InputPeer.Empty))
        assertEquals(TL_INPUT_PEER_EMPTY, empty.readInt()); empty.ensureConsumed()

        val user = TlReader(bytesOf(InputPeer.User(10L, 20L)))
        assertEquals(TL_INPUT_PEER_USER, user.readInt())
        assertEquals(10L, user.readLong()); assertEquals(20L, user.readLong())
    }
}
