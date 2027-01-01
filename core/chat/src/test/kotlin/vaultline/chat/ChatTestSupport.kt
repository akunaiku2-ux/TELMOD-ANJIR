/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.chat

import vaultline.model.FileItem
import vaultline.model.FilePartRecord
import vaultline.tl.InputPeer
import vaultline.tl.TL_DOCUMENT
import vaultline.tl.TL_MESSAGE
import vaultline.tl.TL_MESSAGE_MEDIA_DOCUMENT
import vaultline.tl.TL_MESSAGES_DIALOGS
import vaultline.tl.TL_MESSAGES_DIALOG_FILTERS_RESULT
import vaultline.tl.TL_MESSAGES_FORUM_TOPICS
import vaultline.tl.TL_MESSAGES_GET_DIALOGS
import vaultline.tl.TL_MESSAGES_GET_DIALOG_FILTERS
import vaultline.tl.TL_MESSAGES_GET_FORUM_TOPICS
import vaultline.tl.TL_MESSAGES_GET_HISTORY
import vaultline.tl.TL_MESSAGES_MESSAGES
import vaultline.tl.TL_MESSAGES_SEARCH
import vaultline.tl.TL_MESSAGES_SEARCH_GLOBAL
import vaultline.tl.TL_PEER_CHANNEL
import vaultline.tl.TL_PEER_CHAT
import vaultline.tl.TL_PEER_USER
import vaultline.tl.TL_UPDATE_NEW_CHANNEL_MESSAGE
import vaultline.tl.TL_UPDATE_NEW_MESSAGE
import vaultline.tl.TL_UPDATES
import vaultline.tl.TL_UPDATES_CHANNEL_DIFFERENCE_EMPTY
import vaultline.tl.TL_UPDATES_DIFFERENCE_EMPTY
import vaultline.tl.TL_UPDATES_DIFFERENCE_SLICE
import vaultline.tl.TL_UPDATES_DIFFERENCE_TOO_LONG
import vaultline.tl.TL_UPDATES_GET_CHANNEL_DIFFERENCE
import vaultline.tl.TL_UPDATES_GET_DIFFERENCE
import vaultline.tl.TL_UPDATES_GET_STATE
import vaultline.tl.TL_VECTOR
import vaultline.tl.TlFunction
import vaultline.tl.TlUpdatesState
import vaultline.tl.TlWriter

/** Encoder TL minimal yang valid untuk decoder Stage 2 (hanya buat test). */
object ChatTlTestEncoder {

    fun emptyVector(w: TlWriter) {
        w.writeInt(TL_VECTOR); w.writeInt(0)
    }

    fun rawVector(w: TlWriter, elements: List<ByteArray>) {
        w.writeInt(TL_VECTOR); w.writeInt(elements.size)
        elements.forEach { w.writeRaw(it) }
    }

    fun peerUser(id: Long): ByteArray = TlWriter(16).apply { writeInt(TL_PEER_USER); writeLong(id) }.toByteArray()
    fun peerChat(id: Long): ByteArray = TlWriter(16).apply { writeInt(TL_PEER_CHAT); writeLong(id) }.toByteArray()
    fun peerChannel(id: Long): ByteArray = TlWriter(16).apply { writeInt(TL_PEER_CHANNEL); writeLong(id) }.toByteArray()

    fun textMessage(
        id: Int,
        peer: ByteArray,
        date: Int = 1_700_000_000,
        text: String = "halo",
        boldRange: IntRange? = null,
    ): ByteArray {
        val w = TlWriter(256)
        w.writeInt(TL_MESSAGE)
        w.writeInt(if (boldRange != null) (1 shl 7) else 0) // flags: entities bit7
        w.writeInt(0) // flags2
        w.writeInt(id)
        w.writeRaw(peer)
        w.writeInt(date)
        w.writeString(text)
        if (boldRange != null) {
            w.writeInt(TL_VECTOR); w.writeInt(1)
            w.writeInt(0xbd610bc9L.toInt()) // messageEntityBold
            w.writeInt(boldRange.first); w.writeInt(boldRange.last - boldRange.first + 1)
        }
        return w.toByteArray()
    }

    fun documentMessage(
        id: Int,
        peer: ByteArray,
        date: Int = 1_700_000_000,
        text: String = "",
        docId: Long = 555L,
        docAccessHash: Long = 666L,
        fileRef: ByteArray = byteArrayOf(1, 2, 3),
        mime: String = "video/mp4",
        size: Long = 1234L,
        dcId: Int = 2,
    ): ByteArray {
        val w = TlWriter(384)
        w.writeInt(TL_MESSAGE)
        w.writeInt(1 shl 9) // flags: media bit9
        w.writeInt(0)
        w.writeInt(id)
        w.writeRaw(peer)
        w.writeInt(date)
        w.writeString(text)
        w.writeInt(TL_MESSAGE_MEDIA_DOCUMENT)
        w.writeInt(1) // flags: document bit0
        w.writeInt(TL_DOCUMENT)
        w.writeInt(0) // document flags
        w.writeLong(docId); w.writeLong(docAccessHash); w.writeBytes(fileRef)
        w.writeInt(date); w.writeString(mime); w.writeLong(size); w.writeInt(dcId)
        emptyVector(w) // attributes
        return w.toByteArray()
    }

    fun updateNewMessage(message: ByteArray, pts: Int, ptsCount: Int = 1, channel: Boolean = false): ByteArray {
        val w = TlWriter(512)
        w.writeInt(if (channel) TL_UPDATE_NEW_CHANNEL_MESSAGE else TL_UPDATE_NEW_MESSAGE)
        w.writeRaw(message)
        w.writeInt(pts); w.writeInt(ptsCount)
        return w.toByteArray()
    }

    fun updatesFrame(updates: List<ByteArray>, date: Int = 1_700_000_000): ByteArray {
        val w = TlWriter(1024)
        w.writeInt(TL_UPDATES)
        rawVector(w, updates)
        emptyVector(w) // users
        emptyVector(w) // chats
        w.writeInt(date); w.writeInt(0) // seq
        return w.toByteArray()
    }

    fun stateResponse(pts: Int, qts: Int = 0, date: Int = 1_700_000_000, seq: Int = 0): ByteArray {
        val w = TlWriter(64)
        TlUpdatesState(pts, qts, date, seq, 0).serialize(w)
        return w.toByteArray()
    }

    fun differenceEmpty(): ByteArray = TlWriter(32).apply {
        writeInt(TL_UPDATES_DIFFERENCE_EMPTY); writeInt(1_700_000_000); writeInt(0)
    }.toByteArray()

    fun differenceTooLong(pts: Int): ByteArray = TlWriter(32).apply {
        writeInt(TL_UPDATES_DIFFERENCE_TOO_LONG); writeInt(pts)
    }.toByteArray()

    fun differenceSliceEmpty(statePts: Int): ByteArray {
        val w = TlWriter(128)
        w.writeInt(TL_UPDATES_DIFFERENCE_SLICE)
        w.writeInt(0) // flags (no topics)
        emptyVector(w) // new_messages
        emptyVector(w) // new_encrypted_messages
        emptyVector(w) // other_updates
        emptyVector(w) // chats
        emptyVector(w) // users
        TlUpdatesState(statePts, 0, 1_700_000_000, 0, 0).serialize(w)
        return w.toByteArray()
    }

    fun channelDifferenceEmpty(pts: Int): ByteArray = TlWriter(32).apply {
        writeInt(TL_UPDATES_CHANNEL_DIFFERENCE_EMPTY); writeInt(1); writeInt(pts) // flags final + pts
    }.toByteArray()

    fun dialogsEmpty(): ByteArray = TlWriter(128).apply {
        writeInt(TL_MESSAGES_DIALOGS); writeInt(0)
        emptyVector(this); emptyVector(this); emptyVector(this); emptyVector(this)
    }.toByteArray()

    /** Halaman dialogs berisi satu dialog user + top-message-nya (skema Layer 237). */
    fun dialogsWithOneUserDialog(): ByteArray {
        val dialog = TlWriter(256).apply {
            writeInt(vaultline.tl.TL_DIALOG)
            writeInt(0) // flags
            writeRaw(peerUser(42L))
            writeInt(1) // top_message
            writeInt(1); writeInt(0); writeInt(0) // read inbox/outbox/unread
            writeInt(0); writeInt(0); writeInt(0) // mentions/reactions/poll
            writeInt(0x99622c0c.toInt()); writeInt(0) // notify settings empty
        }.toByteArray()
        val w = TlWriter(1024)
        w.writeInt(TL_MESSAGES_DIALOGS)
        w.writeInt(0) // flags
        rawVector(w, listOf(dialog))
        rawVector(w, listOf(textMessage(1, peerUser(42L), text = "halo dari dialog")))
        emptyVector(w) // chats
        val user = TlWriter(256).apply {
            writeInt(vaultline.tl.TL_USER)
            writeInt(1 or (1 shl 1) or (1 shl 2)) // access_hash, first, last
            writeInt(0)
            writeLong(42L); writeLong(4242L)
            writeString("Budi"); writeString("Tester")
        }.toByteArray()
        rawVector(w, listOf(user))
        return w.toByteArray()
    }

    fun filtersEmpty(): ByteArray = TlWriter(64).apply {
        writeInt(TL_MESSAGES_DIALOG_FILTERS_RESULT); writeInt(0); emptyVector(this)
    }.toByteArray()

    fun historyEmpty(): ByteArray = TlWriter(128).apply {
        writeInt(TL_MESSAGES_MESSAGES)
        emptyVector(this); emptyVector(this); emptyVector(this); emptyVector(this)
    }.toByteArray()

    fun forumTopicsEmpty(): ByteArray = TlWriter(128).apply {
        writeInt(TL_MESSAGES_FORUM_TOPICS); writeInt(0); writeInt(0)
        emptyVector(this); emptyVector(this); emptyVector(this); emptyVector(this)
        writeInt(0) // pts
    }.toByteArray()
}

enum class FakeDifference { EMPTY, TOO_LONG, SLICE_THEN_EMPTY }

class FakeChatBridge : ChatBridge {
    var online: Boolean = true
    var driveUnlocked: Boolean = false
    var chatUnlocked: Boolean = true
    var floodSeconds: Int = 0
    var targetPeer: InputPeer? = InputPeer.Channel(999L, 777L)
    var statePts: Int = 100
    var differenceMode: FakeDifference = FakeDifference.EMPTY
    var slicePts: Int = 101
    var channelPts: Int = 12
    var rpcHandler: (suspend (TlFunction<ByteArray>) -> ByteArray)? = null

    val rpcCounts = HashMap<Int, Int>()
    var lastFunction: TlFunction<ByteArray>? = null
    val indexedDocs = ArrayList<Triple<FileItem, FilePartRecord, ByteArray?>>()
    val indexedPhotos = ArrayList<FileItem>()
    private val listeners = ArrayList<(ByteArray) -> Unit>()
    private var differenceCalls: Int = 0

    fun rpcCount(ctor: Int): Int = rpcCounts[ctor] ?: 0
    fun resetCounts() { rpcCounts.clear(); lastFunction = null }

    fun emit(frame: ByteArray) {
        listeners.toList().forEach { it(frame) }
    }

    override suspend fun rpc(function: TlFunction<ByteArray>, methodFamily: String): ByteArray {
        rpcCounts[function.constructorId] = (rpcCounts[function.constructorId] ?: 0) + 1
        lastFunction = function
        rpcHandler?.let { return it(function) }
        return when (function.constructorId) {
            TL_UPDATES_GET_STATE -> ChatTlTestEncoder.stateResponse(statePts)
            TL_UPDATES_GET_DIFFERENCE -> {
                differenceCalls++
                when (differenceMode) {
                    FakeDifference.EMPTY -> ChatTlTestEncoder.differenceEmpty()
                    FakeDifference.TOO_LONG -> ChatTlTestEncoder.differenceTooLong(statePts)
                    FakeDifference.SLICE_THEN_EMPTY ->
                        if (differenceCalls == 1) ChatTlTestEncoder.differenceSliceEmpty(slicePts)
                        else ChatTlTestEncoder.differenceEmpty()
                }
            }
            TL_UPDATES_GET_CHANNEL_DIFFERENCE -> ChatTlTestEncoder.channelDifferenceEmpty(channelPts)
            TL_MESSAGES_GET_DIALOGS -> ChatTlTestEncoder.dialogsEmpty()
            TL_MESSAGES_GET_DIALOG_FILTERS -> ChatTlTestEncoder.filtersEmpty()
            TL_MESSAGES_GET_HISTORY, TL_MESSAGES_SEARCH, TL_MESSAGES_SEARCH_GLOBAL -> ChatTlTestEncoder.historyEmpty()
            TL_MESSAGES_GET_FORUM_TOPICS -> ChatTlTestEncoder.forumTopicsEmpty()
            else -> ByteArray(0)
        }
    }

    override fun addUpdateListener(listener: (ByteArray) -> Unit) { listeners.add(listener) }
    override fun removeUpdateListener(listener: (ByteArray) -> Unit) { listeners.remove(listener) }
    override fun floodWaitRemainingSeconds(): Int = floodSeconds
    override fun isOnline(): Boolean = online
    override fun isDriveWriteUnlocked(): Boolean = driveUnlocked
    override fun isChatWriteUnlocked(): Boolean = chatUnlocked
    override suspend fun forwardTargetPeer(): InputPeer? = targetPeer

    override suspend fun indexDocument(item: FileItem, part: FilePartRecord, fileRef: ByteArray?): String {
        indexedDocs.add(Triple(item, part, fileRef))
        return item.id
    }

    override suspend fun indexPhoto(item: FileItem): String {
        indexedPhotos.add(item)
        return item.id
    }
}

fun awaitCondition(timeoutMs: Long = 5_000L, condition: () -> Boolean): Boolean {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (System.currentTimeMillis() < deadline) {
        if (condition()) return true
        Thread.sleep(10L)
    }
    return condition()
}
