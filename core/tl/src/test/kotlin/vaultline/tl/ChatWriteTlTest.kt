/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.tl

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Stage 3: encoder tulis chat diverifikasi byte-exact terhadap skema layer 237. */
class ChatWriteTlTest {

    private fun bytesOf(fn: TlFunction<ByteArray>): ByteArray {
        val w = TlWriter(256)
        fn.serialize(w)
        return w.toByteArray()
    }

    private fun intAt(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)

    @Test
    fun sendMessagePlainCarriesCtorPeerTextRandomId() {
        val fn = ChatTlFunctions.messagesSendMessage(
            peer = InputPeer.User(42L, 4242L),
            text = "halo",
            randomId = 123456789L,
        )
        assertEquals(TL_MESSAGES_SEND_MESSAGE, fn.constructorId)
        val bytes = bytesOf(fn)
        // ctor (4) + flags (4) + inputPeerUser ctor (4) + user_id (8)
        assertEquals(TL_MESSAGES_SEND_MESSAGE, intAt(bytes, 0))
        assertEquals(0, intAt(bytes, 4)) // flags: tanpa reply/entities
        assertEquals(TL_INPUT_PEER_USER, intAt(bytes, 8)) // inputPeerUser
        // teks "halo": length byte 4 lalu 4 byte
        assertEquals(4, bytes[28].toInt())
        assertEquals('h'.code, bytes[29].toInt())
    }

    @Test
    fun sendMessageWithReplySetsFlag0AndWritesInputReplyTo() {
        val fn = ChatTlFunctions.messagesSendMessage(
            peer = InputPeer.Channel(100L, 777L),
            text = "balas",
            randomId = 99L,
            replyToMsgId = 55,
            topMsgId = 12,
            clearDraft = true,
            noWebpage = true,
        )
        val bytes = bytesOf(fn)
        assertEquals((1) or (1 shl 1) or (1 shl 7), intAt(bytes, 4))
        // setelah inputPeerChannel(4+8+8=20B dari offset 8) -> offset 28:
        assertEquals(TL_INPUT_REPLY_TO_MESSAGE, intAt(bytes, 28))
        assertEquals(1, intAt(bytes, 32)) // reply flags: top_msg_id
        assertEquals(55, intAt(bytes, 36))
        assertEquals(12, intAt(bytes, 40))
    }

    @Test
    fun toggleDialogPinWrapsInputDialogPeer() {
        val bytes = bytesOf(
            ChatTlFunctions.messagesToggleDialogPin(InputPeer.User(7L, 70L), pinned = true),
        )
        assertEquals(TL_MESSAGES_TOGGLE_DIALOG_PIN, intAt(bytes, 0))
        assertEquals(1, intAt(bytes, 4))
        assertEquals(TL_INPUT_DIALOG_PEER, intAt(bytes, 8))
    }

    @Test
    fun botCallbackAnswerEncoderSetsDataFlag() {
        val bytes = bytesOf(
            ChatTlFunctions.messagesGetBotCallbackAnswer(
                InputPeer.User(5L, 50L), 9, byteArrayOf(1, 2, 3),
            ),
        )
        assertEquals(TL_MESSAGES_GET_BOT_CALLBACK_ANSWER, intAt(bytes, 0))
        assertEquals(1, intAt(bytes, 4))
    }

    @Test
    fun sendReactionToggleWritesEmptyVectorFlagAbsent() {
        val bytes = bytesOf(
            ChatTlFunctions.messagesSendReaction(InputPeer.User(5L, 50L), 9, emptyList()),
        )
        assertEquals(TL_MESSAGES_SEND_REACTION, intAt(bytes, 0))
        assertEquals(0, intAt(bytes, 4)) // reaction flag.0 tidak diset saat kosong
    }

    @Test
    fun shortSentAndMessageIdDecode() {
        // updateShortSentMessage#9015e101 flags#:1 id pts pts_count date
        val w = TlWriter(64)
        w.writeInt(TL_UPDATE_SHORT_SENT_MESSAGE)
        w.writeInt(1 shl 1) // out
        w.writeInt(77)
        w.writeInt(200)
        w.writeInt(2)
        w.writeInt(1_700_000_000)
        val env = ChatTlDecoder.decodeUpdatesFrame(w.toByteArray())
        val update = env.updates.single() as ChatUpdate.ShortSentMessage
        assertEquals(77, update.serverMsgId)
        assertEquals(200, update.pts)
        assertEquals(2, update.ptsCount)
        assertEquals(1_700_000_000, update.date)

        val w2 = TlWriter(64)
        w2.writeInt(TL_UPDATES)
        w2.writeInt(TL_VECTOR)
        w2.writeInt(1)
        w2.writeInt(TL_UPDATE_MESSAGE_ID)
        w2.writeInt(88)
        w2.writeLong(424242L)
        w2.writeInt(TL_VECTOR)
        w2.writeInt(0)
        w2.writeInt(TL_VECTOR)
        w2.writeInt(0)
        w2.writeInt(1_700_000_100)
        w2.writeInt(0)
        val env2 = ChatTlDecoder.decodeUpdatesFrame(w2.toByteArray())
        val pair = env2.updates.single() as ChatUpdate.MessageIdPair
        assertEquals(88, pair.serverMsgId)
        assertEquals(424242L, pair.randomId)
    }

    @Test
    fun emptyPollAndCallbackDecodersAreSafe() {
        // Constructor tak dikenal -> jawaban kosong aman (tidak crash).
        val w = TlWriter(16)
        w.writeInt(0x11111111)
        w.writeInt(0)
        val ans = ChatTlDecoder.decodeBotCallbackAnswer(TlReader(w.toByteArray()))
        assertEquals(null, ans.message)
        assertEquals(false, ans.alert)
    }

    @Test
    fun serializeEntitiesDropsOutOfRange() {
        val good = ChatEntityInfo("bold", 0, 3, null)
        val bad = ChatEntityInfo("bold", 90, 3, null)
        val bytes = ChatTlFunctions.serializeEntities(listOf(good, bad), 10)
        // vector ctor + count=1
        assertEquals(TL_VECTOR, intAt(bytes, 0))
        assertEquals(1, intAt(bytes, 4))
        assertEquals(0xbd610bc9.toInt(), intAt(bytes, 8))
        assertTrue(bytes.size > 8)
    }
}
