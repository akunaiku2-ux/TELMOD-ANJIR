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

        val cdnW = TlWriter(256)
        cdnW.writeInt(TL_UPLOAD_FILE_CDN_REDIRECT); cdnW.writeInt(77); cdnW.writeBytes(byteArrayOf(5, 5, 5))
        cdnW.writeBytes(ByteArray(32)); cdnW.writeBytes(ByteArray(16)); cdnW.writeVector(emptyList<Byte>()) { _, _ -> }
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

    // ---- Stage 3 (M-3): 17 required symbols ----

    private fun TlObject.ser(): ByteArray {
        val w = TlWriter(128); serialize(w); return w.toByteArray()
    }

    @Test
    fun stage3AuthBuildersSerialize() {
        val cancel = TlReader(ApiFunctions.authCancelCode("+62812", "hash42").bytes())
        assertEquals(TL_AUTH_CANCEL_CODE, cancel.readInt())
        assertEquals("+62812", cancel.readString())
        assertEquals("hash42", cancel.readString())
        cancel.ensureConsumed()

        val token = byteArrayOf(1, 2, 3, 4, 5)
        val accept = TlReader(ApiFunctions.authAcceptLoginToken(token).bytes())
        assertEquals(TL_AUTH_ACCEPT_LOGIN_TOKEN, accept.readInt())
        assertArrayEquals(token, accept.readBytes())
        accept.ensureConsumed()
    }

    @Test
    fun stage3UsersContactsBuildersSerialize() {
        val full = TlReader(ApiFunctions.usersGetFullUser(InputUser(42L, 99L)).bytes())
        assertEquals(TL_USERS_GET_FULL_USER, full.readInt())
        assertEquals(TL_INPUT_USER, full.readInt())
        assertEquals(42L, full.readLong()); assertEquals(99L, full.readLong())
        full.ensureConsumed()

        val plain = TlReader(ApiFunctions.contactsResolveUsername("vaultline").bytes())
        assertEquals(TL_CONTACTS_RESOLVE_USERNAME, plain.readInt())
        assertEquals(0, plain.readInt())
        assertEquals("vaultline", plain.readString())
        plain.ensureConsumed()

        val ref = TlReader(ApiFunctions.contactsResolveUsername("vaultline", "refpage").bytes())
        assertEquals(TL_CONTACTS_RESOLVE_USERNAME, ref.readInt())
        assertEquals(1, ref.readInt()) // referer flag bit0
        assertEquals("vaultline", ref.readString())
        assertEquals("refpage", ref.readString())
        ref.ensureConsumed()
    }

    @Test
    fun stage3ChannelBuildersSerialize() {
        val ch = InputChannel(7L, 8L)
        for ((fn, ctor) in listOf(
            ApiFunctions.channelsEditTitle(ch, "New title") to TL_CHANNELS_EDIT_TITLE,
            ApiFunctions.channelsDeleteChannel(ch) to TL_CHANNELS_DELETE_CHANNEL,
            ApiFunctions.channelsGetFullChannel(ch) to TL_CHANNELS_GET_FULL_CHANNEL,
            ApiFunctions.channelsLeaveChannel(ch) to TL_CHANNELS_LEAVE_CHANNEL,
        )) {
            val r = TlReader(fn.bytes())
            assertEquals(ctor, r.readInt())
            assertEquals(TL_INPUT_CHANNEL, r.readInt())
            assertEquals(7L, r.readLong()); assertEquals(8L, r.readLong())
            if (ctor == TL_CHANNELS_EDIT_TITLE) assertEquals("New title", r.readString())
            r.ensureConsumed()
        }
    }

    @Test
    fun stage3BotsFilterAndGetParticipantsSerialize() {
        val bots = TlReader(ChannelParticipantsBots.ser())
        assertEquals(TL_CHANNEL_PARTICIPANTS_BOTS, bots.readInt())
        bots.ensureConsumed()

        val r = TlReader(
            ApiFunctions.channelsGetParticipants(
                channel = InputChannel(7L, 8L),
                filter = ChannelParticipantsBots,
                offset = 0,
                limit = 100,
            ).bytes(),
        )
        assertEquals(TL_CHANNELS_GET_PARTICIPANTS, r.readInt())
        assertEquals(TL_INPUT_CHANNEL, r.readInt())
        assertEquals(7L, r.readLong()); assertEquals(8L, r.readLong())
        assertEquals(TL_CHANNEL_PARTICIPANTS_BOTS, r.readInt())
        assertEquals(0, r.readInt())
        assertEquals(100, r.readInt())
        assertEquals(0L, r.readLong())
        r.ensureConsumed()
    }

    @Test
    fun stage3MessagesBuildersSerialize() {
        // messages.getMessages wraps ids in inputMessageID (#a676a322)
        val gm = TlReader(ApiFunctions.messagesGetMessages(listOf(3, 4)).bytes())
        assertEquals(TL_MESSAGES_GET_MESSAGES, gm.readInt())
        assertEquals(TL_VECTOR, gm.readInt())
        assertEquals(2, gm.readInt())
        assertEquals(TL_INPUT_MESSAGE_ID, gm.readInt()); assertEquals(3, gm.readInt())
        assertEquals(TL_INPUT_MESSAGE_ID, gm.readInt()); assertEquals(4, gm.readInt())
        gm.ensureConsumed()

        // messages.search minimal: flags 0, no offset_rate in layer 237
        val search = TlReader(ApiFunctions.messagesSearch(peer = InputPeer.Empty, q = "kw").bytes())
        assertEquals(TL_MESSAGES_SEARCH, search.readInt())
        assertEquals(0, search.readInt())
        assertEquals(TL_INPUT_PEER_EMPTY, search.readInt())
        assertEquals("kw", search.readString())
        assertEquals(TL_INPUT_MESSAGES_FILTER_EMPTY, search.readInt())
        repeat(7) { search.readInt() }
        assertEquals(0L, search.readLong())
        search.ensureConsumed()

        // messages.search flagged: from_id (bit0) + top_msg_id (bit1)
        val flagged = TlReader(
            ApiFunctions.messagesSearch(peer = InputPeer.Empty, fromId = InputPeer.Self, topMsgId = 3).bytes(),
        )
        assertEquals(TL_MESSAGES_SEARCH, flagged.readInt())
        assertEquals(0b11, flagged.readInt())
        assertEquals(TL_INPUT_PEER_EMPTY, flagged.readInt())
        assertEquals("", flagged.readString())
        assertEquals(TL_INPUT_PEER_SELF, flagged.readInt())
        assertEquals(3, flagged.readInt())
        assertEquals(TL_INPUT_MESSAGES_FILTER_EMPTY, flagged.readInt())

        // messages.editMessage: message bit11 only
        val edit = TlReader(ApiFunctions.messagesEditMessage(InputPeer.Empty, 9, message = "hi").bytes())
        assertEquals(TL_MESSAGES_EDIT_MESSAGE, edit.readInt())
        assertEquals(1 shl 11, edit.readInt())
        assertEquals(TL_INPUT_PEER_EMPTY, edit.readInt())
        assertEquals(9, edit.readInt())
        assertEquals("hi", edit.readString())
        edit.ensureConsumed()

        // messages.editMessage with media + schedule: bits 11|14|15
        val mediaRaw = byteArrayOf(9, 9, 9, 9)
        val edit2 = TlReader(
            ApiFunctions.messagesEditMessage(
                InputPeer.Empty, 9, message = "m", media = mediaRaw, scheduleDate = 1700000000,
            ).bytes(),
        )
        assertEquals(TL_MESSAGES_EDIT_MESSAGE, edit2.readInt())
        assertEquals((1 shl 11) or (1 shl 14) or (1 shl 15), edit2.readInt())
        assertEquals(TL_INPUT_PEER_EMPTY, edit2.readInt())
        assertEquals(9, edit2.readInt())
        assertEquals("m", edit2.readString())
        assertArrayEquals(mediaRaw, edit2.readRaw(4))
        assertEquals(1700000000, edit2.readInt())
        edit2.ensureConsumed()

        // messages.uploadMedia passes the InputMedia bytes through after the peer
        val doc = TlInputDocument(1L, 2L, byteArrayOf(7))
        val upload = TlReader(ApiFunctions.messagesUploadMedia(InputPeer.Empty, doc.ser()).bytes())
        assertEquals(TL_MESSAGES_UPLOAD_MEDIA, upload.readInt())
        assertEquals(0, upload.readInt())
        assertEquals(TL_INPUT_PEER_EMPTY, upload.readInt())
        assertEquals(doc, TlInputDocument.decode(upload))
        upload.ensureConsumed()
    }

    @Test
    fun stage3UpdatesBuildersSerialize() {
        val state = TlReader(ApiFunctions.updatesGetState().bytes())
        assertEquals(TL_UPDATES_GET_STATE, state.readInt())
        state.ensureConsumed()

        // minimal: flags 0, pts, date, qts
        val minimal = TlReader(ApiFunctions.updatesGetDifference(pts = 10, date = 5, qts = 0).bytes())
        assertEquals(TL_UPDATES_GET_DIFFERENCE, minimal.readInt())
        assertEquals(0, minimal.readInt())
        assertEquals(10, minimal.readInt())
        assertEquals(5, minimal.readInt())
        assertEquals(0, minimal.readInt())
        minimal.ensureConsumed()

        // flagged: order is pts, pts_limit(bit1), pts_total_limit(bit0), date, qts
        val flagged = TlReader(
            ApiFunctions.updatesGetDifference(pts = 10, date = 5, qts = 0, ptsLimit = 100, ptsTotalLimit = 1000).bytes(),
        )
        assertEquals(TL_UPDATES_GET_DIFFERENCE, flagged.readInt())
        assertEquals(0b11, flagged.readInt())
        assertEquals(10, flagged.readInt())
        assertEquals(100, flagged.readInt())
        assertEquals(1000, flagged.readInt())
        assertEquals(5, flagged.readInt())
        assertEquals(0, flagged.readInt())
        flagged.ensureConsumed()
    }

    @Test
    fun stage3UpdatesStateRoundTripAndTooLong() {
        val original = TlUpdatesState(pts = 111, qts = 7, date = 1700000000, seq = 42, unreadCount = 3)
        assertEquals(original, TlUpdatesState.decode(TlReader(original.ser())))

        // updatesTooLong has no fields
        val tooLong = TlReader(TlUpdatesTooLongResult.ser())
        assertEquals(TL_UPDATES_TOO_LONG, tooLong.readInt())
        tooLong.ensureConsumed()

        // wrong constructor is rejected loudly
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            TlUpdatesState.decode(TlReader(TlUpdatesTooLongResult.ser()))
        }
    }

    @Test
    fun stage3DifferenceDecodeVariants() {
        fun bytes(block: TlWriter.() -> Unit): ByteArray {
            val w = TlWriter(128); w.block(); return w.toByteArray()
        }

        val empty = TlUpdatesDifference.decode(
            TlReader(bytes { writeInt(TL_UPDATES_DIFFERENCE_EMPTY); writeInt(123); writeInt(7) }),
        )
        assertTrue(empty.isEmpty); assertTrue(!empty.isSlice); assertEquals(null, empty.tooLongPts)

        val tooLong = TlUpdatesDifference.decode(
            TlReader(bytes { writeInt(TL_UPDATES_DIFFERENCE_TOO_LONG); writeInt(555) }),
        )
        assertEquals(555, tooLong.tooLongPts); assertTrue(!tooLong.isEmpty)

        // slice: opaque tail kept verbatim; trailing updates.state recovered from last 24 bytes
        val stateBytes = TlUpdatesState(111, 7, 1700000000, 42, 3).ser()
        val slice = TlUpdatesDifference.decode(
            TlReader(
                bytes {
                    writeInt(TL_UPDATES_DIFFERENCE_SLICE); writeInt(0)
                    writeRaw(byteArrayOf(1, 2, 3, 4)); writeRaw(stateBytes)
                },
            ),
        )
        assertTrue(slice.isSlice); assertEquals(111, slice.state?.pts)
        assertEquals(4 + 24, slice.rawTail.size)

        // slice without a trailing state: state stays null (caller resyncs via getState)
        val noState = TlUpdatesDifference.decode(
            TlReader(bytes { writeInt(TL_UPDATES_DIFFERENCE_SLICE); writeInt(0); writeRaw(byteArrayOf(1, 2)) }),
        )
        assertEquals(null, noState.state)

        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            TlUpdatesDifference.decode(TlReader(TlUpdatesTooLongResult.ser()))
        }
    }

    @Test
    fun stage3MessagesEnvelopeDecodeHeaders() {
        fun bytes(block: TlWriter.() -> Unit): ByteArray {
            val w = TlWriter(128); w.block(); return w.toByteArray()
        }

        val slice = TlMessagesEnvelope.decode(
            TlReader(
                bytes {
                    writeInt(TL_MESSAGES_MESSAGES_SLICE); writeInt(1 shl 0) // next_rate present
                    writeInt(17); writeInt(999)
                    writeRaw(byteArrayOf(0xAB.toByte(), 0xAB.toByte(), 0xAB.toByte()))
                },
            ),
        )
        assertEquals(17, slice.count); assertEquals(null, slice.pts)
        assertArrayEquals(byteArrayOf(0xAB.toByte(), 0xAB.toByte(), 0xAB.toByte()), slice.rawTail)

        val channel = TlMessagesEnvelope.decode(
            TlReader(
                bytes {
                    writeInt(TL_MESSAGES_CHANNEL_MESSAGES); writeInt(1 shl 2) // offset_id_offset present
                    writeInt(42); writeInt(3); writeInt(2)
                },
            ),
        )
        assertEquals(42, channel.pts); assertEquals(3, channel.count)
        assertEquals(0, channel.rawTail.size)
    }

    @Test
    fun stage3ChatFullAndUserFullHeadlines() {
        fun bytes(block: TlWriter.() -> Unit): ByteArray {
            val w = TlWriter(128); w.block(); return w.toByteArray()
        }

        val chat = TlChatFull.decode(
            TlReader(
                bytes {
                    writeInt(TL_MESSAGES_CHAT_FULL); writeInt(0x2633421b)
                    writeInt(0); writeLong(777L); writeString("vault")
                    writeInt(0x0BADF00D) // trailing fields intentionally not consumed
                },
            ),
        )
        assertEquals(777L, chat.id); assertEquals("vault", chat.about)

        val user = TlUserFull.decode(
            TlReader(
                bytes {
                    writeInt(TL_USERS_USER_FULL); writeInt(0x12c774ad)
                    writeInt(1 shl 1); writeInt(0); writeLong(55L); writeString("about text")
                },
            ),
        )
        assertEquals(55L, user.id); assertEquals("about text", user.about)

        val userNoAbout = TlUserFull.decode(
            TlReader(
                bytes {
                    writeInt(TL_USERS_USER_FULL); writeInt(0x12c774ad)
                    writeInt(0); writeInt(0); writeLong(56L)
                },
            ),
        )
        assertEquals(56L, userNoAbout.id); assertEquals(null, userNoAbout.about)
    }

    @Test
    fun stage3ResolvedPeerAndInputDocument() {
        fun bytes(block: TlWriter.() -> Unit): ByteArray {
            val w = TlWriter(128); w.block(); return w.toByteArray()
        }

        val resolved = TlResolvedPeer.decode(
            TlReader(bytes { writeInt(0x7f077ad9); writeInt(TL_PEER_CHANNEL); writeLong(909L) }),
        )
        assertEquals(TlPeerRef("channel", 909L), resolved.peer)

        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            TlResolvedPeer.decode(TlReader(bytes { writeInt(0x7f077ad9); writeInt(0x12345678) }))
        }

        val doc = TlInputDocument(11L, 22L, byteArrayOf(9, 8, 7))
        val decoded = TlInputDocument.decode(TlReader(doc.ser()))
        assertEquals(doc, decoded)
        assertArrayEquals(byteArrayOf(9, 8, 7), decoded.fileReference)
    }

    @Test
    fun stage3RecoveryPlanAndInspector() {
        fun diff(
            isSlice: Boolean = false,
            isEmpty: Boolean = false,
            tooLongPts: Int? = null,
            state: TlUpdatesState? = null,
        ) = TlUpdatesDifference(isSlice, isEmpty, tooLongPts, state, ByteArray(0))

        assertEquals(UpdatesRecovery.Step.Done, UpdatesRecovery.nextStep(diff(isEmpty = true)))
        assertEquals(UpdatesRecovery.Step.Done, UpdatesRecovery.nextStep(diff()))
        assertEquals(UpdatesRecovery.Step.ResyncFromState, UpdatesRecovery.nextStep(diff(tooLongPts = 5)))
        assertEquals(
            UpdatesRecovery.Step.Continue(111),
            UpdatesRecovery.nextStep(diff(isSlice = true, state = TlUpdatesState(111, 0, 0, 0, 0))),
        )
        assertEquals(
            UpdatesRecovery.Step.ResyncFromState,
            UpdatesRecovery.nextStep(diff(isSlice = true, state = null)),
        )

        assertTrue(TlUpdateInspector.containsUpdatesTooLong(TlUpdatesTooLongResult.ser()))
        assertTrue(!TlUpdateInspector.containsUpdatesTooLong(byteArrayOf(1, 2, 3)))
        assertTrue(!TlUpdateInspector.containsUpdatesTooLong(TlUpdatesState(1, 2, 3, 4, 5).ser()))
    }

    // ---- Stage 4 (M-4): CDN redirect consumption ----

    @Test
    fun stage4FileCdnRedirectDecodeFull() {
        val token = byteArrayOf(1, 2, 3)
        val key = ByteArray(32) { it.toByte() }
        val iv = ByteArray(16) { (16 + it).toByte() }
        val hash = ByteArray(32) { 42 }
        val w = TlWriter(512)
        w.writeInt(TL_UPLOAD_FILE_CDN_REDIRECT)
        w.writeInt(4)
        w.writeBytes(token); w.writeBytes(key); w.writeBytes(iv)
        w.writeVector(listOf(TgFileHash(512L, 48, hash))) { wr, h ->
            wr.writeInt(TL_FILE_HASH); wr.writeLong(h.offset); wr.writeInt(h.limit); wr.writeBytes(h.hash)
        }
        val fn = ApiFunctions.uploadGetFile(InputDocumentFileLocation(1L, 2L, byteArrayOf(3)), 0L, 48)
        val res = fn.responseDecoder.decode(TlReader(w.toByteArray())) as UploadFileResult.CdnRedirect
        assertEquals(4, res.dcId)
        assertArrayEquals(token, res.fileToken)
        assertArrayEquals(key, res.encryptionKey)
        assertArrayEquals(iv, res.encryptionIv)
        assertEquals(listOf(TgFileHash(512L, 48, hash)), res.fileHashes)

        // getFile advertises CDN support with flags bit1
        val flagged = TlReader(
            ApiFunctions.uploadGetFile(
                InputDocumentFileLocation(1L, 2L, byteArrayOf(3)), 0L, 1024, cdnSupported = true,
            ).bytes(),
        )
        assertEquals(TL_UPLOAD_GET_FILE, flagged.readInt())
        assertEquals(2, flagged.readInt())
    }

    @Test
    fun stage4GetCdnFileBuilderAndDecode() {
        val fn = ApiFunctions.uploadGetCdnFile(byteArrayOf(9, 9), 512L, 48)
        val r = TlReader(fn.bytes())
        assertEquals(TL_UPLOAD_GET_CDN_FILE, r.readInt())
        assertArrayEquals(byteArrayOf(9, 9), r.readBytes())
        assertEquals(512L, r.readLong())
        assertEquals(48, r.readInt())
        r.ensureConsumed()

        val w = TlWriter(128); w.writeInt(TL_UPLOAD_CDN_FILE); w.writeBytes(byteArrayOf(5, 6, 7))
        val data = fn.responseDecoder.decode(TlReader(w.toByteArray())) as CdnFileResult.Data
        assertArrayEquals(byteArrayOf(5, 6, 7), data.bytes)

        val w2 = TlWriter(128); w2.writeInt(TL_UPLOAD_CDN_FILE_REUPLOAD_NEEDED); w2.writeBytes(byteArrayOf(8))
        val needed = fn.responseDecoder.decode(TlReader(w2.toByteArray())) as CdnFileResult.ReuploadNeeded
        assertArrayEquals(byteArrayOf(8), needed.requestToken)
    }

    @Test
    fun stage4ReuploadCdnFileBuilderAndDecode() {
        val fn = ApiFunctions.uploadReuploadCdnFile(byteArrayOf(1), byteArrayOf(2))
        val r = TlReader(fn.bytes())
        assertEquals(TL_UPLOAD_REUPLOAD_CDN_FILE, r.readInt())
        assertArrayEquals(byteArrayOf(1), r.readBytes())
        assertArrayEquals(byteArrayOf(2), r.readBytes())
        r.ensureConsumed()

        val hash = ByteArray(32) { 7 }
        val w = TlWriter(128)
        w.writeVector(listOf(TgFileHash(0L, 1048576, hash))) { wr, h ->
            wr.writeInt(TL_FILE_HASH); wr.writeLong(h.offset); wr.writeInt(h.limit); wr.writeBytes(h.hash)
        }
        assertEquals(
            listOf(TgFileHash(0L, 1048576, hash)),
            fn.responseDecoder.decode(TlReader(w.toByteArray())),
        )
    }

    @Test
    fun stage4CdnCtrDecryptFixture() {
        // openssl enc -aes-256-ctr KAT: key 00..1f, iv 0000...0020, plaintext 0..47.
        // Covers 3 counter blocks, so the big-endian counter increment is exercised.
        val key = "000102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f".hexToBytes()
        val cipher = "e2d1392a88c6b2dbbb4691e20f61ac1d43e8322423197df975d172ae75e679aea4c9bee83c89c846a71f9a683a3e609c".hexToBytes()
        val plain = CdnParts.decrypt(key, "00000000000000000000000000000020".hexToBytes(), cipher)
        assertArrayEquals(ByteArray(48) { it.toByte() }, plain)
    }

    @Test
    fun stage4CdnIvForOffsetTrimVerifyRetryBound() {
        assertArrayEquals(
            "00000000000000000000000000000020".hexToBytes(),
            CdnParts.ivForOffset(ByteArray(16), 512L),
        )
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            CdnParts.ivForOffset(ByteArray(16), 513L)
        }

        val key = "000102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f".hexToBytes()
        val cipher = "e2d1392a88c6b2dbbb4691e20f61ac1d43e8322423197df975d172ae75e679aea4c9bee83c89c846a71f9a683a3e609c".hexToBytes()
        val plain48 = ByteArray(48) { it.toByte() }
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(plain48)
        val hashes = listOf(TgFileHash(512L, 48, digest))

        val full = CdnParts.decryptAndTrim(key, ByteArray(16), 512L, cipher, hashes, null)
        assertArrayEquals(plain48, full)

        val trimmed = CdnParts.decryptAndTrim(key, ByteArray(16), 512L, cipher, hashes, 10)
        assertEquals(10, trimmed.size)

        val digest40 = java.security.MessageDigest.getInstance("SHA-256").digest(plain48.copyOf(40))
        val seg = CdnParts.decryptAndTrim(
            key, ByteArray(16), 512L, cipher, listOf(TgFileHash(512L, 40, digest40)), null,
        )
        assertEquals(40, seg.size)

        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            CdnParts.decryptAndTrim(
                key, ByteArray(16), 512L, cipher, listOf(TgFileHash(512L, 48, ByteArray(32))), null,
            )
        }

        assertTrue(CdnParts.shouldReupload(0))
        assertTrue(CdnParts.shouldReupload(1))
        assertTrue(!CdnParts.shouldReupload(2))
    }
}
