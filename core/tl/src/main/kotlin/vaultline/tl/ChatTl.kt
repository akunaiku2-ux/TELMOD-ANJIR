/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.tl

/**
 * Tambahan TL khusus Stage 2 (Chat) mengikuti schema ter-bundle di
 * `schemas/telegram.tl` apa adanya: serializer method baca/sinkron yang belum
 * ada plus decoder penuh buat message/dialog/peer/topic/filter dan envelope
 * updates. Semua decode defensif per item — satu pesan rusak dilewati,
 * sinkron nggak pernah ikut tumbang gara-gara satu item yatim.
 */

// ---- Constructor constants (additive; existing IDs untouched) ----

const val TL_MESSAGES_SEARCH_GLOBAL: Int = 0x6126a43c
const val TL_MESSAGES_GET_DIALOG_FILTERS: Int = 0xefd48c89L.toInt()
const val TL_MESSAGES_GET_PINNED_DIALOGS: Int = 0xd6b94df2L.toInt()
const val TL_MESSAGES_GET_FORUM_TOPICS: Int = 0xc68c219aL.toInt()
const val TL_MESSAGES_GET_DISCUSSION_MESSAGE: Int = 0x446972fd
const val TL_UPDATE_DELETE_MESSAGES: Int = 0xa20db0e5L.toInt()
const val TL_UPDATE_DELETE_CHANNEL_MESSAGES: Int = 0xc32d5b12L.toInt()
const val TL_UPDATE_READ_HISTORY_INBOX: Int = 0x9e84bc99L.toInt()
const val TL_UPDATE_CHANNEL_TOO_LONG: Int = 0x0f4e4e5a
const val TL_UPDATE_READ_HISTORY_OUTBOX: Int = 0x2f2f21bf
const val TL_UPDATE_WEB_PAGE: Int = 0x7f891213
const val TL_UPDATE_READ_MESSAGES_CONTENTS: Int = 0xf8227181L.toInt()
const val TL_UPDATE_READ_CHANNEL_INBOX: Int = 0x922e6e10L.toInt()
const val TL_UPDATE_READ_CHANNEL_OUTBOX: Int = 0xb75f99a9L.toInt()
const val TL_UPDATE_CHANNEL_WEB_PAGE: Int = 0x2f2ba99f
const val TL_UPDATE_PINNED_MESSAGES: Int = 0xed85eab5L.toInt()
const val TL_UPDATE_PINNED_CHANNEL_MESSAGES: Int = 0x5bb98608
const val TL_UPDATE_DIALOG_PINNED: Int = 0x6e6fe51c
const val TL_UPDATE_CHANNEL_MESSAGE_VIEWS: Int = 0xf226ac08L.toInt()
const val TL_UPDATE_CHANNEL_READ_MESSAGES_CONTENTS: Int = 0x25f324f7
const val TL_DIALOG_PEER: Int = 0xe56dbf05L.toInt()
const val TL_MESSAGES_GET_REPLIES: Int = 0x22ddd30c
const val TL_MESSAGES_SEND_MESSAGE: Int = 0xfef48f62L.toInt()
const val TL_INPUT_REPLY_TO_MESSAGE: Int = 0x75c1ad70L.toInt()
const val TL_MESSAGES_UPDATE_PINNED_MESSAGE: Int = 0xd2aaf7ecL.toInt()
const val TL_MESSAGES_TOGGLE_DIALOG_PIN: Int = 0xa731e257L.toInt()
const val TL_INPUT_DIALOG_PEER: Int = 0xfcaafeb7L.toInt()
const val TL_MESSAGES_READ_HISTORY: Int = 0x0e306d3a
const val TL_CHANNELS_READ_HISTORY: Int = 0xcc104937L.toInt()
const val TL_MESSAGES_READ_MENTIONS: Int = 0x36e5bf4d
const val TL_MESSAGES_READ_REACTIONS: Int = 0x9ec44f93L.toInt()
const val TL_MESSAGES_READ_MESSAGE_CONTENTS: Int = 0x36a73f77
const val TL_MESSAGES_SET_TYPING: Int = 0x58943ee2
const val TL_SEND_MESSAGE_TYPING_ACTION: Int = 0x16bf744e
const val TL_SEND_MESSAGE_CANCEL_ACTION: Int = 0xfd5ec8f5L.toInt()
const val TL_MESSAGES_SEND_REACTION: Int = 0xd30d78d4L.toInt()
const val TL_MESSAGES_GET_AVAILABLE_REACTIONS: Int = 0x18dea0ac
const val TL_MESSAGES_SEND_VOTE: Int = 0x10ea6184
const val TL_MESSAGES_GET_POLL_RESULTS: Int = 0xeda3e33bL.toInt()
const val TL_MESSAGES_GET_BOT_CALLBACK_ANSWER: Int = 0x9342ca07L.toInt()
const val TL_MESSAGES_BOT_CALLBACK_ANSWER: Int = 0x36585ea4
const val TL_UPDATE_SHORT_SENT_MESSAGE: Int = 0x9015e101L.toInt()
const val TL_UPDATE_MESSAGE_ID: Int = 0x4e90bfd6
const val TL_MESSAGE_MEDIA_POLL: Int = 0x773f4e66
const val TL_POLL: Int = 0x966e2dbfL.toInt()
const val TL_POLL_RESULTS: Int = 0xba7bb15eL.toInt()
const val TL_POLL_ANSWER_VOTERS: Int = 0x3645230a
const val TL_REACTION_EMOJI: Int = 0x1b2286b8
const val TL_REACTION_CUSTOM_EMOJI: Int = 0x8935fc73L.toInt()
const val TL_AVAILABLE_REACTION: Int = 0xc077ec01L.toInt()
const val TL_CHAT_FWD_HEADER: Int = 0x4e4df4bb
const val TL_CHAT_REPLY_HEADER: Int = 0xddb5ab75L.toInt()
const val TL_CHAT_REPLY_STORY_HEADER: Int = 0x0e5af939
const val TL_DIALOG_FILTER: Int = 0xaa472651L.toInt()
const val TL_TEXT_WITH_ENTITIES: Int = 0x751f3146
const val TL_DIALOG_FILTER_DEFAULT: Int = 0x363293ae
const val TL_DIALOG_FILTER_CHATLIST: Int = 0x96537bd7L.toInt()
const val TL_FORUM_TOPIC: Int = 0xfcdad815L.toInt()
const val TL_FORUM_TOPIC_DELETED: Int = 0x23f109b
const val TL_MESSAGES_FORUM_TOPICS: Int = 0xa9ce6e95L.toInt()
const val TL_MESSAGES_PEER_DIALOGS: Int = 0xa749f3e5L.toInt()
const val TL_MESSAGES_DIALOG_FILTERS_RESULT: Int = 0x2ad93719
const val TL_MESSAGES_DISCUSSION_MESSAGE: Int = 0xa6341782L.toInt()
const val TL_CHAT_PHOTO: Int = 0xfb197a65L.toInt()
const val TL_CHAT_PHOTO_EMPTY: Int = 0x2331b22d
const val TL_CHAT_MESSAGE_REACTIONS: Int = 0x0a339f0b
const val TL_CHAT_REACTION_COUNT: Int = 0xa3d1cb80L.toInt()
const val TL_CHAT_REACTION_EMOJI: Int = 0x1b2286b8
const val TL_CHAT_REACTION_CUSTOM_EMOJI: Int = 0x8935fc73L.toInt()
const val TL_CHAT_REACTION_EMPTY: Int = 0x79f5d419
const val TL_CHAT_REPLY_INLINE_MARKUP: Int = 0xb2b15770L.toInt()
const val TL_CHAT_REPLY_KEYBOARD_MARKUP: Int = 0x85dd99d1L.toInt()
const val TL_CHAT_KEYBOARD_INLINE_BUTTON_ROW: Int = 0x19420af6
const val TL_CHAT_KEYBOARD_INLINE_BUTTON: Int = 0x11c1a322
const val TL_CHAT_KEYBOARD_BUTTON_ROW: Int = 0x77608b83
const val TL_CHAT_KEYBOARD_BUTTON: Int = 0x2f67a72f

/** Serializers Stage 2 yang belum ada di ApiFunctions (aditif). */
object ChatTlFunctions {

    fun messagesSearchGlobal(
        q: String,
        folderId: Int? = null,
        offsetRate: Int = 0,
        offsetPeer: InputPeer = InputPeer.Empty,
        offsetId: Int = 0,
        limit: Int = 100,
    ): TlFunction<ByteArray> = RawTlFunction(TL_MESSAGES_SEARCH_GLOBAL) { w ->
        var flags = 0
        if (folderId != null) flags = flags or 1
        w.writeInt(flags)
        if (folderId != null) w.writeInt(folderId)
        w.writeString(q)
        w.writeInt(TL_INPUT_MESSAGES_FILTER_EMPTY)
        w.writeInt(0) // min_date
        w.writeInt(0) // max_date
        w.writeInt(offsetRate)
        offsetPeer.serialize(w)
        w.writeInt(offsetId)
        w.writeInt(limit.coerceIn(1, 100))
    }

    fun messagesGetDialogFilters(): TlFunction<ByteArray> =
        RawTlFunction(TL_MESSAGES_GET_DIALOG_FILTERS) { Unit }

    fun messagesGetPinnedDialogs(folderId: Int = 0): TlFunction<ByteArray> =
        RawTlFunction(TL_MESSAGES_GET_PINNED_DIALOGS) { w -> w.writeInt(folderId) }

    fun messagesGetForumTopics(
        peer: InputPeer,
        q: String? = null,
        closed: Boolean? = null,
        offsetDate: Int = 0,
        offsetId: Int = 0,
        offsetTopic: Int = 0,
        limit: Int = 100,
    ): TlFunction<ByteArray> = RawTlFunction(TL_MESSAGES_GET_FORUM_TOPICS) { w ->
        var flags = 0
        if (q != null) flags = flags or 1
        if (closed != null) flags = flags or (1 shl 2)
        w.writeInt(flags)
        peer.serialize(w)
        if (q != null) w.writeString(q)
        if (closed != null) w.writeBool(closed)
        w.writeInt(offsetDate)
        w.writeInt(offsetId)
        w.writeInt(offsetTopic)
        w.writeInt(limit.coerceIn(1, 100))
    }

    fun messagesGetReplies(
        peer: InputPeer,
        msgId: Int,
        offsetId: Int = 0,
        offsetDate: Int = 0,
        addOffset: Int = 0,
        limit: Int = 100,
        maxId: Int = 0,
        minId: Int = 0,
        hash: Long = 0L,
    ): TlFunction<ByteArray> = RawTlFunction(TL_MESSAGES_GET_REPLIES) { w ->
        peer.serialize(w)
        w.writeInt(msgId)
        w.writeInt(offsetId)
        w.writeInt(offsetDate)
        w.writeInt(addOffset)
        w.writeInt(limit.coerceIn(1, 100))
        w.writeInt(maxId)
        w.writeInt(minId)
        w.writeLong(hash)
    }

    /** Serializer MessageEntity (UTF-16 offsets dari ChatEntityInfo; item tak dikenal dilewati). */
    fun serializeEntities(entities: List<ChatEntityInfo>, textUtf16Length: Int): ByteArray {
        val items = ArrayList<ByteArray>()
        for (e in entities) {
            if (e.offset < 0 || e.length <= 0 || e.offset + e.length > textUtf16Length.coerceAtLeast(0)) continue
            val w = TlWriter(64)
            when (e.type) {
                "bold" -> { w.writeInt(0xbd610bc9.toInt()); w.writeInt(e.offset); w.writeInt(e.length) }
                "italic" -> { w.writeInt(0x826f8b60.toInt()); w.writeInt(e.offset); w.writeInt(e.length) }
                "underline" -> { w.writeInt(0x9c4e7e8b.toInt()); w.writeInt(e.offset); w.writeInt(e.length) }
                "strike" -> { w.writeInt(0xbf0693d4.toInt()); w.writeInt(e.offset); w.writeInt(e.length) }
                "code" -> { w.writeInt(0x28a20571); w.writeInt(e.offset); w.writeInt(e.length) }
                "pre" -> { w.writeInt(0x73924be0); w.writeInt(e.offset); w.writeInt(e.length); w.writeString(e.extra.orEmpty()) }
                "spoiler" -> { w.writeInt(0x32ca960f.toInt()); w.writeInt(e.offset); w.writeInt(e.length) }
                "textUrl" -> { w.writeInt(0x76a6d327); w.writeInt(e.offset); w.writeInt(e.length); w.writeString(e.extra.orEmpty()) }
                "url" -> { w.writeInt(0x6ed02538); w.writeInt(e.offset); w.writeInt(e.length) }
                "email" -> { w.writeInt(0x64e475c2); w.writeInt(e.offset); w.writeInt(e.length) }
                "phone" -> { w.writeInt(0x9b69e34b.toInt()); w.writeInt(e.offset); w.writeInt(e.length) }
                "mention" -> { w.writeInt(0xfa04579d.toInt()); w.writeInt(e.offset); w.writeInt(e.length) }
                "hashtag" -> { w.writeInt(0x6f635b0d); w.writeInt(e.offset); w.writeInt(e.length) }
                "botCommand" -> { w.writeInt(0x6cef8ac7); w.writeInt(e.offset); w.writeInt(e.length) }
                "cashtag" -> { w.writeInt(0x4c4e743f); w.writeInt(e.offset); w.writeInt(e.length) }
                "mentionName" -> {
                    val uid = e.extra?.toLongOrNull() ?: continue
                    w.writeInt(0xdc7b1140.toInt()); w.writeInt(e.offset); w.writeInt(e.length); w.writeLong(uid)
                }
                "customEmoji" -> {
                    val doc = e.extra?.toLongOrNull() ?: continue
                    w.writeInt(0xc8cf05f8.toInt()); w.writeInt(e.offset); w.writeInt(e.length); w.writeLong(doc)
                }
                else -> continue
            }
            items.add(w.toByteArray())
        }
        val w = TlWriter(64 + items.size * 32)
        w.writeInt(TL_VECTOR); w.writeInt(items.size)
        items.forEach { w.writeRaw(it) }
        return w.toByteArray()
    }

    fun messagesSendMessage(
        peer: InputPeer,
        text: String,
        randomId: Long,
        replyToMsgId: Int = 0,
        topMsgId: Int = 0,
        noWebpage: Boolean = false,
        silent: Boolean = false,
        clearDraft: Boolean = false,
        entities: List<ChatEntityInfo> = emptyList(),
    ): TlFunction<ByteArray> = RawTlFunction(TL_MESSAGES_SEND_MESSAGE) { w ->
        var flags = 0
        if (replyToMsgId > 0 || topMsgId > 0) flags = flags or 1
        if (noWebpage) flags = flags or (1 shl 1)
        if (silent) flags = flags or (1 shl 5)
        if (clearDraft) flags = flags or (1 shl 7)
        if (entities.isNotEmpty()) flags = flags or (1 shl 3)
        w.writeInt(flags)
        peer.serialize(w)
        if ((flags and 1) != 0) {
            var rFlags = 0
            if (topMsgId > 0) rFlags = rFlags or 1
            w.writeInt(TL_INPUT_REPLY_TO_MESSAGE)
            w.writeInt(rFlags)
            w.writeInt(replyToMsgId)
            if (topMsgId > 0) w.writeInt(topMsgId)
        }
        w.writeString(text)
        w.writeLong(randomId)
        if (entities.isNotEmpty()) w.writeRaw(serializeEntities(entities, text.length))
    }

    fun messagesUpdatePinnedMessage(
        peer: InputPeer,
        id: Int,
        silent: Boolean = false,
        unpin: Boolean = false,
        pmOneside: Boolean = false,
    ): TlFunction<ByteArray> = RawTlFunction(TL_MESSAGES_UPDATE_PINNED_MESSAGE) { w ->
        var flags = 0
        if (silent) flags = flags or 1
        if (unpin) flags = flags or (1 shl 1)
        if (pmOneside) flags = flags or (1 shl 2)
        w.writeInt(flags)
        peer.serialize(w)
        w.writeInt(id)
    }

    fun messagesToggleDialogPin(peer: InputPeer, pinned: Boolean): TlFunction<ByteArray> =
        RawTlFunction(TL_MESSAGES_TOGGLE_DIALOG_PIN) { w ->
            w.writeInt(if (pinned) 1 else 0)
            w.writeInt(TL_INPUT_DIALOG_PEER)
            peer.serialize(w)
        }

    fun messagesReadHistory(peer: InputPeer, maxId: Int): TlFunction<ByteArray> =
        RawTlFunction(TL_MESSAGES_READ_HISTORY) { w ->
            peer.serialize(w)
            w.writeInt(maxId)
        }

    fun channelsReadHistory(channel: InputChannel, maxId: Int): TlFunction<ByteArray> =
        RawTlFunction(TL_CHANNELS_READ_HISTORY) { w ->
            channel.serialize(w)
            w.writeInt(maxId)
        }

    fun messagesReadMentions(peer: InputPeer, topMsgId: Int = 0): TlFunction<ByteArray> =
        RawTlFunction(TL_MESSAGES_READ_MENTIONS) { w ->
            w.writeInt(if (topMsgId > 0) 1 else 0)
            peer.serialize(w)
            if (topMsgId > 0) w.writeInt(topMsgId)
        }

    fun messagesReadReactions(peer: InputPeer, topMsgId: Int = 0): TlFunction<ByteArray> =
        RawTlFunction(TL_MESSAGES_READ_REACTIONS) { w ->
            w.writeInt(if (topMsgId > 0) 1 else 0)
            peer.serialize(w)
            if (topMsgId > 0) w.writeInt(topMsgId)
        }

    fun messagesReadMessageContents(ids: List<Int>): TlFunction<ByteArray> =
        RawTlFunction(TL_MESSAGES_READ_MESSAGE_CONTENTS) { w ->
            w.writeVector(ids) { wr, id -> wr.writeInt(id) }
        }

    fun messagesSetTyping(peer: InputPeer, topMsgId: Int = 0, typing: Boolean = true): TlFunction<ByteArray> =
        RawTlFunction(TL_MESSAGES_SET_TYPING) { w ->
            w.writeInt(if (topMsgId > 0) 1 else 0)
            peer.serialize(w)
            if (topMsgId > 0) w.writeInt(topMsgId)
            w.writeInt(if (typing) TL_SEND_MESSAGE_TYPING_ACTION else TL_SEND_MESSAGE_CANCEL_ACTION)
        }

    fun messagesSendReaction(
        peer: InputPeer,
        msgId: Int,
        emoticons: List<String> = emptyList(),
        customDocIds: List<Long> = emptyList(),
        big: Boolean = false,
        addToRecent: Boolean = false,
    ): TlFunction<ByteArray> = RawTlFunction(TL_MESSAGES_SEND_REACTION) { w ->
        var flags = if (big) (1 shl 1) else 0
        if (addToRecent) flags = flags or (1 shl 2)
        val total = emoticons.size + customDocIds.size
        if (total > 0) flags = flags or 1
        w.writeInt(flags)
        peer.serialize(w)
        w.writeInt(msgId)
        if (total > 0) {
            w.writeInt(TL_VECTOR); w.writeInt(total)
            for (emo in emoticons) {
                w.writeInt(TL_REACTION_EMOJI); w.writeString(emo)
            }
            for (doc in customDocIds) {
                w.writeInt(TL_REACTION_CUSTOM_EMOJI); w.writeLong(doc)
            }
        }
    }

    fun messagesGetAvailableReactions(hash: Int = 0): TlFunction<ByteArray> =
        RawTlFunction(TL_MESSAGES_GET_AVAILABLE_REACTIONS) { w -> w.writeInt(hash) }

    fun messagesSendVote(peer: InputPeer, msgId: Int, optionsB64: List<String>): TlFunction<ByteArray> =
        RawTlFunction(TL_MESSAGES_SEND_VOTE) { w ->
            peer.serialize(w)
            w.writeInt(msgId)
            w.writeInt(TL_VECTOR); w.writeInt(optionsB64.size)
            for (b64 in optionsB64) {
                val bytes = runCatching { java.util.Base64.getDecoder().decode(b64) }.getOrDefault(ByteArray(0))
                w.writeBytes(bytes)
            }
        }

    fun messagesGetPollResults(peer: InputPeer, msgId: Int, pollHash: Long): TlFunction<ByteArray> =
        RawTlFunction(TL_MESSAGES_GET_POLL_RESULTS) { w ->
            peer.serialize(w)
            w.writeInt(msgId)
            w.writeLong(pollHash)
        }

    fun messagesGetBotCallbackAnswer(peer: InputPeer, msgId: Int, data: ByteArray): TlFunction<ByteArray> =
        RawTlFunction(TL_MESSAGES_GET_BOT_CALLBACK_ANSWER) { w ->
            w.writeInt(1) // data present flags.0
            peer.serialize(w)
            w.writeInt(msgId)
            w.writeBytes(data)
        }

    fun messagesGetDiscussionMessage(peer: InputPeer, msgId: Int): TlFunction<ByteArray> =
        RawTlFunction(TL_MESSAGES_GET_DISCUSSION_MESSAGE) { w ->
            peer.serialize(w)
            w.writeInt(msgId)
        }
}

// ---- Decoded models ----

data class ChatPeerRef(val kind: TgPeerKind, val id: Long) {
    val key: String get() = when (kind) {
        TgPeerKind.USER -> "u$id"
        TgPeerKind.CHAT -> "c$id"
        TgPeerKind.CHANNEL -> "ch$id"
    }

    fun toInputPeer(accessHash: Long?): InputPeer = when (kind) {
        TgPeerKind.USER -> InputPeer.User(id, accessHash ?: 0L)
        TgPeerKind.CHAT -> InputPeer.Chat(id)
        TgPeerKind.CHANNEL -> InputPeer.Channel(id, accessHash ?: 0L)
    }

    fun toInputChannel(accessHash: Long?): InputChannel = InputChannel(id, accessHash ?: 0L)

    companion object {
        fun of(key: String): ChatPeerRef? {
            if (key.length < 2) return null
            val id = key.dropWhile { it.isLetter() }.toLongOrNull() ?: return null
            return when {
                key.startsWith("ch") -> ChatPeerRef(TgPeerKind.CHANNEL, id)
                key.startsWith("u") -> ChatPeerRef(TgPeerKind.USER, id)
                key.startsWith("c") -> ChatPeerRef(TgPeerKind.CHAT, id)
                else -> null
            }
        }
    }
}

data class ChatEntityInfo(val type: String, val offset: Int, val length: Int, val extra: String? = null)

data class ChatPhotoInfo(
    val photoId: Long,
    val accessHash: Long,
    val fileReference: ByteArray = ByteArray(0),
    val date: Int = 0,
    val width: Int = 0,
    val height: Int = 0,
    val sizeBytes: Long = 0L,
    val dcId: Int = 0,
) {
    override fun equals(other: Any?): Boolean =
        other is ChatPhotoInfo && photoId == other.photoId && accessHash == other.accessHash &&
            fileReference.contentEquals(other.fileReference) && date == other.date &&
            width == other.width && height == other.height && sizeBytes == other.sizeBytes && dcId == other.dcId

    override fun hashCode(): Int {
        var h = photoId.hashCode()
        h = 31 * h + accessHash.hashCode()
        h = 31 * h + fileReference.contentHashCode()
        h = 31 * h + date
        h = 31 * h + width
        h = 31 * h + height
        h = 31 * h + sizeBytes.hashCode()
        h = 31 * h + dcId
        return h
    }
}

enum class ChatMediaKind { NONE, PHOTO, DOCUMENT, VIDEO, AUDIO, VOICE, VIDEO_NOTE, GIF, STICKER, OTHER }

data class ChatMediaInfo(
    val kind: ChatMediaKind = ChatMediaKind.NONE,
    val document: TgDocumentInfo? = null,
    val photo: ChatPhotoInfo? = null,
    val ttlSeconds: Int? = null,
    val poll: ChatPollInfo? = null,
)

data class ChatPollOption(
    val text: String,
    val optionB64: String,
    val voters: Int = 0,
    val chosen: Boolean = false,
    val correct: Boolean = false,
)

data class ChatPollInfo(
    val id: Long = 0L,
    val closed: Boolean = false,
    val multipleChoice: Boolean = false,
    val quiz: Boolean = false,
    val question: String = "",
    val options: List<ChatPollOption> = emptyList(),
    val totalVoters: Int = 0,
    val hash: Long = 0L,
)

data class ChatBotCallbackAnswer(
    val message: String? = null,
    val alert: Boolean = false,
    val url: String? = null,
    val cacheTime: Int = 0,
)

data class ChatReactionCount(val label: String, val count: Int, val chosen: Boolean)

data class ChatKeyboardButton(
    val text: String,
    val kind: String,
    val url: String? = null,
    val dataB64: String? = null,
)

data class ChatMessageFull(
    val id: Int,
    val peer: ChatPeerRef,
    val fromId: ChatPeerRef? = null,
    val date: Int = 0,
    val editDate: Int = 0,
    val text: String = "",
    val entities: List<ChatEntityInfo> = emptyList(),
    val media: ChatMediaInfo = ChatMediaInfo(),
    val groupedId: Long = 0L,
    val replyToMsgId: Int = 0,
    val replyToTopId: Int = 0,
    val replyToPeerKey: String? = null,
    val fwdFromPeerKey: String? = null,
    val fwdFromName: String? = null,
    val fwdDate: Int = 0,
    val isOutgoing: Boolean = false,
    val isPinned: Boolean = false,
    val topicId: Int = 0,
    val postAuthor: String? = null,
    val views: Int = 0,
    val discussionCount: Int = 0,
    val reactions: List<ChatReactionCount> = emptyList(),
    val keyboardRows: List<List<ChatKeyboardButton>> = emptyList(),
    val markupKind: String = "", // "", "inline", "reply", "hide", "forceReply"
    val poll: ChatPollInfo? = null,
    /** Jenis pesan layanan ("service") bila ctor messageService; null untuk pesan biasa. */
    val serviceKind: String? = null,
)

data class ChatUserFull(
    val id: Long,
    val accessHash: Long? = null,
    val firstName: String = "",
    val lastName: String = "",
    val username: String? = null,
    val isBot: Boolean = false,
    val isVerified: Boolean = false,
    val isScam: Boolean = false,
    val isFake: Boolean = false,
) {
    val displayName: String get() = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ")
}

data class ChatGroupFull(
    val kind: TgPeerKind,
    val id: Long,
    val accessHash: Long? = null,
    val title: String = "",
    val username: String? = null,
    val isMegagroup: Boolean = false,
    val isBroadcast: Boolean = false,
    val isForum: Boolean = false,
    val isVerified: Boolean = false,
    val isScam: Boolean = false,
    val isFake: Boolean = false,
    val participantsCount: Int = 0,
)

data class ChatDialogFull(
    val peer: ChatPeerRef,
    val topMessage: Int = 0,
    val readInboxMaxId: Int = 0,
    val readOutboxMaxId: Int = 0,
    val unreadCount: Int = 0,
    val unreadMentionsCount: Int = 0,
    val unreadReactionsCount: Int = 0,
    val isPinned: Boolean = false,
    val folderId: Int = 0,
    val ttlPeriod: Int = 0,
    val pts: Int = 0,
)

data class ChatForumTopicFull(
    val id: Int,
    val title: String = "",
    val iconColor: Int = 0,
    val topMessage: Int = 0,
    val unreadCount: Int = 0,
    val unreadMentionsCount: Int = 0,
    val isPinned: Boolean = false,
    val isClosed: Boolean = false,
    val date: Int = 0,
    val peerKey: String? = null,
)

data class ChatDialogFilterFull(
    val id: Int,
    val title: String = "",
    val emoticon: String? = null,
    val isDefault: Boolean = false,
    val includePeerKeys: List<String> = emptyList(),
    val excludePeerKeys: List<String> = emptyList(),
    val pinnedPeerKeys: List<String> = emptyList(),
)

sealed interface ChatUpdate {
    val pts: Int
    val ptsCount: Int

    data class NewMessage(val message: ChatMessageFull, override val pts: Int, override val ptsCount: Int) : ChatUpdate
    data class EditMessage(val message: ChatMessageFull, override val pts: Int, override val ptsCount: Int) : ChatUpdate
    data class DeleteMessages(
        val channelId: Long?,
        val ids: List<Int>,
        override val pts: Int,
        override val ptsCount: Int,
    ) : ChatUpdate

    data class ReadHistoryInbox(
        val peer: ChatPeerRef,
        val folderId: Int,
        val maxId: Int,
        val stillUnread: Int,
        override val pts: Int,
        override val ptsCount: Int,
    ) : ChatUpdate

    data class ChannelTooLong(val channelId: Long, val ptsHint: Int?) : ChatUpdate {
        override val pts: Int = 0
        override val ptsCount: Int = 0
    }

    data class Other(override val pts: Int, override val ptsCount: Int) : ChatUpdate

    /** Tanda-baca keluar user (updateReadHistoryOutbox#2f2f21bf): pts resmi. */
    data class ReadHistoryOutbox(
        val peer: ChatPeerRef,
        val maxId: Int,
        override val pts: Int,
        override val ptsCount: Int,
    ) : ChatUpdate

    /** Tanda-baca masuk channel (updateReadChannelInbox#922e6e10): pts tanpa pts_count. */
    data class ReadChannelInbox(
        val channelId: Long,
        val maxId: Int,
        val stillUnreadCount: Int,
        override val pts: Int,
    ) : ChatUpdate {
        override val ptsCount: Int = 1
    }

    /** Tanda-baca keluar channel (updateReadChannelOutbox#b75f99a9): tanpa pts. */
    data class ReadChannelOutbox(val channelId: Long, val maxId: Int) : ChatUpdate {
        override val pts: Int = 0
        override val ptsCount: Int = 0
    }

    /** Pesan disematkan user/channel (updatePinned*Messages): pts resmi, advance saja di Stage 2. */
    data class PinnedMessages(
        val peer: ChatPeerRef?,
        val channelId: Long?,
        val messageIds: List<Int>,
        val pinned: Boolean,
        override val pts: Int,
        override val ptsCount: Int,
    ) : ChatUpdate

    /** WebPage berubah (updateWebPage / updateChannelWebPage): pts resmi, konten diabaikan Stage 2. */
    data class WebPage(
        val channelId: Long?,
        override val pts: Int,
        override val ptsCount: Int,
    ) : ChatUpdate

    /** updateShortSentMessage#9015e101: id server sudah final (pts resmi, user-scope). */
    data class ShortSentMessage(
        val serverMsgId: Int,
        val date: Int,
        override val pts: Int,
        override val ptsCount: Int,
    ) : ChatUpdate

    /** updateMessageID#4e90bfd6: pasangan random_id outbox -> id server. */
    data class MessageIdPair(val serverMsgId: Int, val randomId: Long) : ChatUpdate {
        override val pts: Int = 0
        override val ptsCount: Int = 0
    }

    /** Dialog di-pin/unpin live (updateDialogPinned#6e6fe51c): seq-based, tanpa pts. */
    data class DialogPinned(
        val peer: ChatPeerRef,
        val folderId: Int,
        val pinned: Boolean,
    ) : ChatUpdate {
        override val pts: Int = 0
        override val ptsCount: Int = 0
    }
}

data class ChatDifference(
    val updates: List<ChatUpdate> = emptyList(),
    val newMessages: List<ChatMessageFull> = emptyList(),
    val users: List<ChatUserFull> = emptyList(),
    val groups: List<ChatGroupFull> = emptyList(),
    val topics: List<ChatForumTopicFull> = emptyList(),
    val state: TlUpdatesState? = null,
    val isSlice: Boolean = false,
    val isEmpty: Boolean = false,
    val tooLong: Boolean = false,
)

data class ChatChannelDifference(
    val channelId: Long = 0,
    val pts: Int = 0,
    val isFinal: Boolean = false,
    val isTooLong: Boolean = false,
    val messages: List<ChatMessageFull> = emptyList(),
    val updates: List<ChatUpdate> = emptyList(),
    val users: List<ChatUserFull> = emptyList(),
    val groups: List<ChatGroupFull> = emptyList(),
    val topics: List<ChatForumTopicFull> = emptyList(),
    val dialog: ChatDialogFull? = null,
)

data class ChatUpdatesEnvelope(
    val updates: List<ChatUpdate> = emptyList(),
    val users: List<ChatUserFull> = emptyList(),
    val groups: List<ChatGroupFull> = emptyList(),
    val date: Int = 0,
    val seq: Int = 0,
    val tooLong: Boolean = false,
)

/** Vector header reader (ctor + count), mirroring DriveTl's private helper. */
private fun TlReader.chatVectorCount(): Int {
    val ctor = readInt()
    if (ctor != TL_VECTOR) throw TlException.UnknownConstructor(ctor, "Vector")
    val count = readInt()
    if (count < 0 || count > 1_000_000) throw TlException.LengthOutOfRange(count.toLong())
    return count
}

/** Full Stage-2 decoders following the bundled schema field-for-field. */
object ChatTlDecoder {

    fun decodePeer(r: TlReader): ChatPeerRef? {
        return when (r.peekInt()) {
            TL_PEER_USER -> { r.readInt(); ChatPeerRef(TgPeerKind.USER, r.readLong()) }
            TL_PEER_CHAT -> { r.readInt(); ChatPeerRef(TgPeerKind.CHAT, r.readLong()) }
            TL_PEER_CHANNEL -> { r.readInt(); ChatPeerRef(TgPeerKind.CHANNEL, r.readLong()) }
            else -> { TlStructuralSkipper.skipValue(r); null }
        }
    }

    fun decodeUser(r: TlReader): ChatUserFull? {
        if (r.peekInt() != TL_USER) { TlStructuralSkipper.skipValue(r); return null }
        r.readInt()
        val flags = r.readInt()
        val flags2 = r.readInt()
        val id = r.readLong()
        val accessHash = if ((flags and 1) != 0) r.readLong() else null
        val firstName = if ((flags and (1 shl 1)) != 0) r.readString() else ""
        val lastName = if ((flags and (1 shl 2)) != 0) r.readString() else ""
        val username = if ((flags and (1 shl 3)) != 0) r.readString() else null
        if ((flags and (1 shl 4)) != 0) r.readString() // phone — read & dropped, never stored
        if ((flags and (1 shl 5)) != 0) TlStructuralSkipper.skipValue(r) // photo
        if ((flags and (1 shl 6)) != 0) TlStructuralSkipper.skipValue(r) // status
        if ((flags and (1 shl 14)) != 0) r.readInt() // bot_info_version
        if ((flags and (1 shl 18)) != 0) TlStructuralSkipper.skipValue(r) // restriction_reason
        if ((flags and (1 shl 19)) != 0) r.readString() // bot_inline_placeholder
        if ((flags and (1 shl 22)) != 0) r.readString() // lang_code
        if ((flags and (1 shl 30)) != 0) TlStructuralSkipper.skipValue(r) // emoji_status
        if ((flags2 and 1) != 0) TlStructuralSkipper.skipValue(r) // usernames
        if ((flags2 and (1 shl 5)) != 0) TlStructuralSkipper.skipValue(r) // stories_max_id
        if ((flags2 and (1 shl 8)) != 0) TlStructuralSkipper.skipValue(r) // color
        if ((flags2 and (1 shl 9)) != 0) TlStructuralSkipper.skipValue(r) // profile_color
        if ((flags2 and (1 shl 12)) != 0) r.readInt() // bot_active_users
        if ((flags2 and (1 shl 14)) != 0) r.readLong() // bot_verification_icon
        if ((flags2 and (1 shl 15)) != 0) r.readLong() // send_paid_messages_stars
        if ((flags2 and (1 shl 21)) != 0) r.readLong() // linked_community_id
        return ChatUserFull(
            id = id,
            accessHash = accessHash,
            firstName = firstName,
            lastName = lastName,
            username = username,
            isBot = (flags and (1 shl 14)) != 0,
            isVerified = (flags and (1 shl 17)) != 0,
            isScam = (flags and (1 shl 24)) != 0,
            isFake = (flags and (1 shl 26)) != 0,
        )
    }

    fun decodeChatOrChannel(r: TlReader): ChatGroupFull? = when (r.peekInt()) {
        TL_CHAT -> {
            r.readInt()
            val flags = r.readInt()
            val id = r.readLong()
            val title = r.readString()
            TlStructuralSkipper.skipValue(r) // photo
            val participants = r.readInt()
            r.readInt() // date
            r.readInt() // version
            if ((flags and (1 shl 6)) != 0) TlStructuralSkipper.skipValue(r) // migrated_to
            if ((flags and (1 shl 14)) != 0) TlStructuralSkipper.skipValue(r) // admin_rights
            if ((flags and (1 shl 18)) != 0) TlStructuralSkipper.skipValue(r) // default_banned_rights
            ChatGroupFull(TgPeerKind.CHAT, id, title = title, participantsCount = participants)
        }
        TL_CHANNEL -> {
            r.readInt()
            val flags = r.readInt()
            val flags2 = r.readInt()
            val id = r.readLong()
            val accessHash = if ((flags and (1 shl 13)) != 0) r.readLong() else null
            val title = r.readString()
            val username = if ((flags and (1 shl 6)) != 0) r.readString() else null
            TlStructuralSkipper.skipValue(r) // photo
            r.readInt() // date
            if ((flags and (1 shl 9)) != 0) TlStructuralSkipper.skipValue(r) // restriction_reason
            if ((flags and (1 shl 14)) != 0) TlStructuralSkipper.skipValue(r) // admin_rights
            if ((flags and (1 shl 15)) != 0) TlStructuralSkipper.skipValue(r) // banned_rights
            if ((flags and (1 shl 18)) != 0) TlStructuralSkipper.skipValue(r) // default_banned_rights
            val participants = if ((flags and (1 shl 17)) != 0) r.readInt() else 0
            if ((flags2 and 1) != 0) TlStructuralSkipper.skipValue(r) // usernames
            if ((flags2 and (1 shl 4)) != 0) TlStructuralSkipper.skipValue(r) // stories_max_id
            if ((flags2 and (1 shl 7)) != 0) TlStructuralSkipper.skipValue(r) // color
            if ((flags2 and (1 shl 8)) != 0) TlStructuralSkipper.skipValue(r) // profile_color
            if ((flags2 and (1 shl 9)) != 0) TlStructuralSkipper.skipValue(r) // emoji_status
            if ((flags2 and (1 shl 10)) != 0) r.readInt() // level
            if ((flags2 and (1 shl 11)) != 0) r.readInt() // subscription_until_date
            if ((flags2 and (1 shl 13)) != 0) r.readLong() // bot_verification_icon
            if ((flags2 and (1 shl 14)) != 0) r.readLong() // send_paid_messages_stars
            if ((flags2 and (1 shl 18)) != 0) r.readLong() // linked_monoforum_id
            if ((flags2 and (1 shl 20)) != 0) r.readLong() // linked_community_id
            if ((flags2 and (1 shl 22)) != 0) r.readInt() // pinned_msg_id
            ChatGroupFull(
                kind = TgPeerKind.CHANNEL, id = id, accessHash = accessHash, title = title,
                username = username,
                isMegagroup = (flags and (1 shl 8)) != 0,
                isBroadcast = (flags and (1 shl 5)) != 0,
                isForum = (flags and (1 shl 30)) != 0,
                isVerified = (flags and (1 shl 7)) != 0,
                isScam = (flags and (1 shl 19)) != 0,
                isFake = (flags and (1 shl 25)) != 0,
                participantsCount = participants,
            )
        }
        else -> { TlStructuralSkipper.skipValue(r); null }
    }

    fun decodeDialog(r: TlReader): ChatDialogFull? {
        if (r.peekInt() != TL_DIALOG) { TlStructuralSkipper.skipValue(r); return null }
        r.readInt()
        val flags = r.readInt()
        val peer = decodePeer(r) ?: return null
        val topMessage = r.readInt()
        val readInbox = r.readInt()
        val readOutbox = r.readInt()
        val unread = r.readInt()
        val mentions = r.readInt() // unread_mentions_count (always present in this layer)
        val reactionsUnread = r.readInt() // unread_reactions_count
        r.readInt() // unread_poll_votes_count
        TlStructuralSkipper.skipValue(r) // notify_settings
        val dialogPts = if ((flags and 1) != 0) r.readInt() else 0 // pts
        if ((flags and (1 shl 1)) != 0) TlStructuralSkipper.skipValue(r) // draft
        val folderId = if ((flags and (1 shl 4)) != 0) r.readInt() else 0
        val ttl = if ((flags and (1 shl 5)) != 0) r.readInt() else 0
        return ChatDialogFull(
            peer = peer, topMessage = topMessage,
            readInboxMaxId = readInbox, readOutboxMaxId = readOutbox,
            unreadCount = unread, isPinned = (flags and (1 shl 2)) != 0,
            folderId = folderId, ttlPeriod = ttl,
            unreadMentionsCount = mentions, unreadReactionsCount = reactionsUnread,
            pts = dialogPts,
        )
    }

    fun decodeForumTopic(r: TlReader): ChatForumTopicFull? {
        val ctor = r.peekInt()
        if (ctor == TL_FORUM_TOPIC_DELETED) {
            r.readInt(); r.readInt()
            return null
        }
        if (ctor != TL_FORUM_TOPIC) { TlStructuralSkipper.skipValue(r); return null }
        r.readInt()
        val flags = r.readInt()
        val id = r.readInt()
        val topicDate = r.readInt()
        val topicPeerKey = decodePeer(r)?.key
        val title = r.readString()
        val iconColor = r.readInt()
        if ((flags and 1) != 0) r.readLong() // icon_emoji_id
        val topMessage = r.readInt()
        r.readInt() // read_inbox_max_id
        r.readInt() // read_outbox_max_id
        val unread = r.readInt()
        val unreadMentions = r.readInt()
        r.readInt() // unread_reactions_count
        r.readInt() // unread_poll_votes_count
        decodePeer(r) // from_id
        TlStructuralSkipper.skipValue(r) // notify_settings
        if ((flags and (1 shl 4)) != 0) TlStructuralSkipper.skipValue(r) // draft
        return ChatForumTopicFull(
            id = id, title = title, iconColor = iconColor, topMessage = topMessage,
            unreadCount = unread, unreadMentionsCount = unreadMentions,
            isPinned = (flags and (1 shl 3)) != 0, isClosed = (flags and (1 shl 2)) != 0,
            date = topicDate,
            peerKey = topicPeerKey,
        )
    }

    fun decodeDialogFilter(r: TlReader): ChatDialogFilterFull? {
        val ctor = r.peekInt()
        return when (ctor) {
            TL_DIALOG_FILTER_DEFAULT -> {
                r.readInt()
                ChatDialogFilterFull(id = -1, isDefault = true)
            }
            TL_DIALOG_FILTER, TL_DIALOG_FILTER_CHATLIST -> {
                r.readInt()
                val flags = r.readInt()
                val id = r.readInt()
                val titleCtor = r.readInt()
                require(titleCtor == TL_TEXT_WITH_ENTITIES) { "textWithEntities ctor" }
                val title = r.readString() // textWithEntities.text
                decodeEntities(r) // title entities (read & dropped)
                val emoticon = if ((flags and (1 shl 25)) != 0) r.readString() else null
                if ((flags and (1 shl 27)) != 0) r.readInt() // color
                val pinned = decodeInputPeerKeys(r)
                val include = decodeInputPeerKeys(r)
                val exclude = if (ctor == TL_DIALOG_FILTER) decodeInputPeerKeys(r) else emptyList()
                ChatDialogFilterFull(
                    id = id, title = title, emoticon = emoticon,
                    includePeerKeys = include, excludePeerKeys = exclude, pinnedPeerKeys = pinned,
                )
            }
            else -> { TlStructuralSkipper.skipValue(r); null }
        }
    }

    private fun decodeInputPeerKeys(r: TlReader): List<String> {
        val count = r.chatVectorCount()
        val out = ArrayList<String>(count.coerceIn(0, 512))
        repeat(count) {
            runCatching {
                val ctor = r.readInt()
                when (ctor) {
                    TL_INPUT_PEER_USER -> { val id = r.readLong(); r.readLong(); out.add("u$id") }
                    TL_INPUT_PEER_CHAT -> out.add("c${r.readLong()}")
                    TL_INPUT_PEER_CHANNEL -> { val id = r.readLong(); r.readLong(); out.add("ch$id") }
                    TL_INPUT_PEER_SELF -> out.add("self")
                    TL_INPUT_PEER_EMPTY -> Unit
                    else -> throw IllegalArgumentException("inputPeer ctor")
                }
            }
        }
        return out
    }

    fun decodeEntities(r: TlReader): List<ChatEntityInfo> {
        val count = r.chatVectorCount()
        val out = ArrayList<ChatEntityInfo>(count.coerceIn(0, 1024))
        repeat(count) {
            val item = runCatching { decodeEntity(r) }.getOrNull()
            if (item != null) out.add(item)
        }
        return out
    }

    private fun decodeEntity(r: TlReader): ChatEntityInfo? {
        fun plain(type: String): ChatEntityInfo {
            r.readInt(); val off = r.readInt(); val len = r.readInt()
            return ChatEntityInfo(type, off, len)
        }
        return when (r.peekInt()) {
            0xbb92ba95.toInt() -> plain("unknown")
            0xfa04579d.toInt() -> plain("mention")
            0x6f635b0d -> plain("hashtag")
            0x6cef8ac7 -> plain("botCommand")
            0x6ed02538 -> plain("url")
            0x64e475c2 -> plain("email")
            0xbd610bc9.toInt() -> plain("bold")
            0x826f8b60.toInt() -> plain("italic")
            0x28a20571 -> plain("code")
            0x73924be0 -> {
                r.readInt(); val off = r.readInt(); val len = r.readInt()
                ChatEntityInfo("pre", off, len, r.readString())
            }
            0x76a6d327 -> {
                r.readInt(); val off = r.readInt(); val len = r.readInt()
                ChatEntityInfo("textUrl", off, len, r.readString())
            }
            0xdc7b1140.toInt() -> {
                r.readInt(); val off = r.readInt(); val len = r.readInt()
                ChatEntityInfo("mentionName", off, len, r.readLong().toString())
            }
            0x9b69e34b.toInt() -> plain("phone")
            0x4c4e743f -> plain("cashtag")
            0x9c4e7e8b.toInt() -> plain("underline")
            0xbf0693d4.toInt() -> plain("strike")
            0x761e6af4 -> plain("bankCard")
            0x32ca960f -> plain("spoiler")
            0xc8cf05f8.toInt() -> {
                r.readInt(); val off = r.readInt(); val len = r.readInt()
                ChatEntityInfo("customEmoji", off, len, r.readLong().toString())
            }
            0xf1ccaaac.toInt() -> {
                r.readInt(); r.readInt(); val off = r.readInt(); val len = r.readInt()
                ChatEntityInfo("blockquote", off, len)
            }
            0x904ac7c7.toInt() -> {
                r.readInt(); r.readInt(); val off = r.readInt(); val len = r.readInt(); r.readInt()
                ChatEntityInfo("formattedDate", off, len)
            }
            0x71777116 -> plain("diffInsert")
            0xc6c1e5a7.toInt() -> {
                r.readInt(); val off = r.readInt(); val len = r.readInt()
                ChatEntityInfo("diffReplace", off, len, r.readString())
            }
            0x0652c1c5 -> plain("diffDelete")
            0xfdabbfcd.toInt() -> plain("tonAddress")
            else -> {
                TlStructuralSkipper.skipValue(r)
                null
            }
        }
    }

    fun decodeMessage(r: TlReader): ChatMessageFull? {
        val ctor = r.peekInt()
        if (ctor == TL_MESSAGE_EMPTY) {
            r.readInt()
            val flags = r.readInt()
            r.readInt() // id
            if ((flags and 1) != 0) decodePeer(r)
            return null
        }
        if (ctor == TL_MESSAGE_SERVICE) {
            // messageService (Layer 237): flags, id, from_id bit8, peer_id,
            // saved_peer_id bit28, reply_to bit3, date, action, reactions
            // bit20, ttl_period bit25. Action tidak diterjemahkan (Stage 2
            // hanya menampilkan label layanan), tapi pesan tetap disimpan
            // agar riwayat/top_message dialog tidak berlubang diam-diam.
            r.readInt()
            val sFlags = r.readInt()
            val sId = r.readInt()
            val sFrom = if ((sFlags and (1 shl 8)) != 0) decodePeer(r) else null
            val sPeer = decodePeer(r) ?: return null
            if ((sFlags and (1 shl 28)) != 0) decodePeer(r)
            var sReplyTop = 0
            if ((sFlags and (1 shl 3)) != 0) {
                sReplyTop = decodeReplyHeader(r)?.second ?: 0
            }
            val sDate = r.readInt()
            TlStructuralSkipper.skipValue(r) // action
            if ((sFlags and (1 shl 20)) != 0) decodeReactions(r)
            if ((sFlags and (1 shl 25)) != 0) r.readInt() // ttl_period
            return ChatMessageFull(
                id = sId, peer = sPeer, fromId = sFrom, date = sDate,
                isOutgoing = (sFlags and (1 shl 1)) != 0,
                topicId = sReplyTop,
                serviceKind = "service",
            )
        }
        if (ctor != TL_MESSAGE) { TlStructuralSkipper.skipValue(r); return null }
        r.readInt()
        val flags = r.readInt()
        val flags2 = r.readInt()
        val id = r.readInt()
        val fromId = if ((flags and (1 shl 8)) != 0) decodePeer(r) else null
        if ((flags and (1 shl 29)) != 0) r.readInt() // from_boosts_applied
        if ((flags2 and (1 shl 12)) != 0) r.readString() // from_rank
        val peer = decodePeer(r) ?: return null
        if ((flags and (1 shl 28)) != 0) decodePeer(r) // saved_peer_id
        var fwdPeer: String? = null
        var fwdName: String? = null
        var fwdDate = 0
        if ((flags and (1 shl 2)) != 0) {
            val fwd = decodeFwdHeader(r)
            fwdPeer = fwd?.first; fwdName = fwd?.second; fwdDate = fwd?.third ?: 0
        }
        if ((flags and (1 shl 11)) != 0) r.readLong() // via_bot_id
        if ((flags2 and 1) != 0) r.readLong() // via_business_bot_id
        if ((flags2 and (1 shl 19)) != 0) decodePeer(r) // guestchat_via_from
        var replyMsgId = 0
        var replyTopId = 0
        var replyPeerKey: String? = null
        if ((flags and (1 shl 3)) != 0) {
            val hdr = decodeReplyHeader(r)
            replyMsgId = hdr?.first ?: 0
            replyTopId = hdr?.second ?: 0
            replyPeerKey = hdr?.third
        }
        val date = r.readInt()
        val text = r.readString()
        val media = if ((flags and (1 shl 9)) != 0) decodeMedia(r) else ChatMediaInfo()
        val markupInfo = if ((flags and (1 shl 6)) != 0) decodeReplyMarkup(r) else ("" to emptyList())
        val keyboard = markupInfo.second
        val entities = if ((flags and (1 shl 7)) != 0) decodeEntities(r) else emptyList()
        var views = 0
        if ((flags and (1 shl 10)) != 0) {
            views = r.readInt() // views
            r.readInt() // forwards (same bit)
        }
        var discussion = 0
        if ((flags and (1 shl 23)) != 0) {
            // messageReplies#83d60fc2: flags, replies, replies_pts,
            // recent_repliers:flags.1?Vector<Peer>, channel_id:flags.0?long,
            // max_id:flags.2?int, read_max_id:flags.3?int
            r.readInt()
            val rFlags = r.readInt()
            discussion = r.readInt()
            r.readInt() // replies_pts
            if ((rFlags and (1 shl 1)) != 0) {
                val n = r.chatVectorCount(); repeat(n) { TlStructuralSkipper.skipValue(r) }
            }
            if ((rFlags and 1) != 0) r.readLong() // channel_id (shares bit 0 with comments flag)
            if ((rFlags and (1 shl 2)) != 0) r.readInt() // max_id
            if ((rFlags and (1 shl 3)) != 0) r.readInt() // read_max_id
        }
        val editDate = if ((flags and (1 shl 15)) != 0) r.readInt() else 0
        val postAuthor = if ((flags and (1 shl 16)) != 0) r.readString() else null
        val groupedId = if ((flags and (1 shl 17)) != 0) r.readLong() else 0L
        val reactions = if ((flags and (1 shl 20)) != 0) decodeReactions(r) else emptyList()
        if ((flags and (1 shl 22)) != 0) TlStructuralSkipper.skipValue(r) // restriction_reason
        if ((flags and (1 shl 25)) != 0) r.readInt() // ttl_period
        if ((flags and (1 shl 30)) != 0) r.readInt() // quick_reply_shortcut_id
        if ((flags2 and (1 shl 2)) != 0) r.readLong() // effect
        if ((flags2 and (1 shl 3)) != 0) TlStructuralSkipper.skipValue(r) // factcheck
        if ((flags2 and (1 shl 5)) != 0) r.readInt() // report_delivery_until_date
        if ((flags2 and (1 shl 6)) != 0) r.readLong() // paid_message_stars
        if ((flags2 and (1 shl 7)) != 0) TlStructuralSkipper.skipValue(r) // suggested_post
        if ((flags2 and (1 shl 10)) != 0) r.readInt() // schedule_repeat_period
        if ((flags2 and (1 shl 11)) != 0) r.readString() // summary_from_language
        if ((flags2 and (1 shl 13)) != 0) TlStructuralSkipper.skipValue(r) // rich_message
        return ChatMessageFull(
            id = id, peer = peer, fromId = fromId, date = date, editDate = editDate,
            text = text, entities = entities, media = media, groupedId = groupedId,
            replyToMsgId = replyMsgId, replyToTopId = replyTopId, replyToPeerKey = replyPeerKey,
            fwdFromPeerKey = fwdPeer, fwdFromName = fwdName, fwdDate = fwdDate,
            isOutgoing = (flags and (1 shl 1)) != 0, isPinned = (flags and (1 shl 24)) != 0,
            topicId = replyTopId,
            postAuthor = postAuthor,
            views = views, discussionCount = discussion,
            reactions = reactions, keyboardRows = keyboard,
            markupKind = markupInfo.first, poll = media.poll,
        )
    }

    private fun decodeReplyHeader(r: TlReader): Triple<Int, Int, String?>? {
        val ctor = r.readInt()
        if (ctor == TL_CHAT_REPLY_STORY_HEADER) {
            decodePeer(r); r.readInt()
            return null
        }
        if (ctor != TL_CHAT_REPLY_HEADER) throw IllegalArgumentException("reply header ctor")
        val flags = r.readInt()
        val msgId = if ((flags and (1 shl 4)) != 0) r.readInt() else 0
        val peerKey = if ((flags and 1) != 0) decodePeer(r)?.key else null
        if ((flags and (1 shl 5)) != 0) decodeFwdHeader(r) // reply_from
        if ((flags and (1 shl 8)) != 0) TlStructuralSkipper.skipValue(r) // reply_media
        val topId = if ((flags and (1 shl 1)) != 0) r.readInt() else 0
        if ((flags and (1 shl 6)) != 0) r.readString() // quote_text
        if ((flags and (1 shl 7)) != 0) decodeEntities(r) // quote_entities (dropped in Stage 2)
        if ((flags and (1 shl 10)) != 0) r.readInt() // quote_offset
        if ((flags and (1 shl 11)) != 0) r.readInt() // todo_item_id
        if ((flags and (1 shl 12)) != 0) r.readBytes() // poll_option
        if ((flags and (1 shl 14)) != 0) {
            val n = r.chatVectorCount(); repeat(n) { TlStructuralSkipper.skipValue(r) }
        }
        return Triple(msgId, topId, peerKey)
    }

    private fun decodeFwdHeader(r: TlReader): Triple<String?, String?, Int>? {
        val ctor = r.readInt()
        if (ctor != TL_CHAT_FWD_HEADER) throw IllegalArgumentException("fwd header ctor")
        val flags = r.readInt()
        val fromPeer = if ((flags and 1) != 0) decodePeer(r) else null
        val fromName = if ((flags and (1 shl 5)) != 0) r.readString() else null
        val date = r.readInt()
        if ((flags and (1 shl 2)) != 0) r.readInt() // channel_post
        if ((flags and (1 shl 3)) != 0) r.readString() // post_author
        if ((flags and (1 shl 4)) != 0) {
            decodePeer(r); r.readInt() // saved_from_peer + msg_id
        }
        if ((flags and (1 shl 8)) != 0) decodePeer(r) // saved_from_id
        if ((flags and (1 shl 9)) != 0) r.readString() // saved_from_name
        if ((flags and (1 shl 10)) != 0) r.readInt() // saved_date
        if ((flags and (1 shl 6)) != 0) r.readString() // psa_type
        val label = fromPeer?.key ?: fromName?.let { "name:$it" }
        return Triple(label, fromName, date)
    }

    private fun decodeMedia(r: TlReader): ChatMediaInfo {
        val ctor = r.peekInt()
        return when (ctor) {
            TL_MESSAGE_MEDIA_PHOTO -> {
                r.readInt()
                val flags = r.readInt()
                val photo = if ((flags and 1) != 0) decodePhoto(r) else null
                val ttl = if ((flags and (1 shl 2)) != 0) r.readInt() else null
                val liveVideo = if ((flags and (1 shl 4)) != 0) {
                    runCatching { DriveTlDecoder.decodeDocument(r) }.getOrNull()
                } else null
                ChatMediaInfo(
                    kind = if (liveVideo != null) ChatMediaKind.VIDEO else ChatMediaKind.PHOTO,
                    document = liveVideo, photo = photo, ttlSeconds = ttl,
                )
            }
            TL_MESSAGE_MEDIA_DOCUMENT -> {
                r.readInt()
                val flags = r.readInt()
                val doc = if ((flags and 1) != 0) DriveTlDecoder.decodeDocument(r) else null
                if ((flags and (1 shl 5)) != 0) {
                    val n = r.chatVectorCount()
                    repeat(n) { runCatching { DriveTlDecoder.decodeDocument(r) } }
                }
                if ((flags and (1 shl 9)) != 0) runCatching { decodePhoto(r) } // video_cover
                if ((flags and (1 shl 10)) != 0) r.readInt() // video_timestamp
                val ttl = if ((flags and (1 shl 2)) != 0) r.readInt() else null
                ChatMediaInfo(
                    kind = classifyDocument(doc, flags),
                    document = doc, ttlSeconds = ttl,
                )
            }
            TL_MESSAGE_MEDIA_POLL -> {
                r.readInt()
                val flags = r.readInt()
                val poll = runCatching { decodePoll(r) }.getOrNull()
                val results = runCatching { decodePollResults(r) }.getOrNull()
                if ((flags and 1) != 0) runCatching { decodeMedia(r) } // attached_media
                ChatMediaInfo(kind = ChatMediaKind.OTHER, poll = mergePollResults(poll, results))
            }
            else -> {
                TlStructuralSkipper.skipValue(r)
                ChatMediaInfo(ChatMediaKind.OTHER)
            }
        }
    }

    private fun decodeTextWithEntities(r: TlReader): String {
        val ctor = r.readInt()
        if (ctor != TL_TEXT_WITH_ENTITIES) {
            TlStructuralSkipper.skipValue(r)
            return ""
        }
        val text = r.readString()
        runCatching { decodeEntities(r) }
        return text
    }

    private fun decodePoll(r: TlReader): ChatPollInfo {
        val ctor = r.readInt()
        if (ctor != TL_POLL) throw IllegalArgumentException("poll ctor")
        val id = r.readLong()
        val flags = r.readInt()
        val question = decodeTextWithEntities(r)
        val count = r.chatVectorCount()
        val options = ArrayList<ChatPollOption>(count.coerceIn(0, 1024))
        repeat(count) {
            val item = runCatching {
                val c = r.readInt()
                if (c != 0x4b7d786a) throw IllegalArgumentException("pollAnswer ctor")
                val f = r.readInt()
                val text = decodeTextWithEntities(r)
                val option = r.readBytes()
                if ((f and 1) != 0) TlStructuralSkipper.skipValue(r) // media
                if ((f and (1 shl 1)) != 0) { decodePeer(r); r.readInt() } // added_by + date
                ChatPollOption(text, java.util.Base64.getEncoder().encodeToString(option))
            }.getOrNull()
            if (item != null) options.add(item)
        }
        if ((flags and (1 shl 4)) != 0) r.readInt() // close_period
        if ((flags and (1 shl 5)) != 0) r.readInt() // close_date
        if ((flags and (1 shl 12)) != 0) {
            val n = r.chatVectorCount(); repeat(n) { r.readString() } // countries_iso2
        }
        val hash = r.readLong()
        return ChatPollInfo(
            id = id,
            closed = (flags and 1) != 0,
            multipleChoice = (flags and (1 shl 2)) != 0,
            quiz = (flags and (1 shl 3)) != 0,
            question = question,
            options = options,
            hash = hash,
        )
    }

    private fun decodePollResults(r: TlReader): Pair<List<ChatPollOption>, Int> {
        val ctor = r.readInt()
        if (ctor != TL_POLL_RESULTS) throw IllegalArgumentException("pollResults ctor")
        val flags = r.readInt()
        val out = ArrayList<ChatPollOption>()
        if ((flags and (1 shl 1)) != 0) {
            val count = r.chatVectorCount()
            repeat(count) {
                val item = runCatching {
                    val c = r.readInt()
                    if (c != TL_POLL_ANSWER_VOTERS) throw IllegalArgumentException("voters ctor")
                    val f = r.readInt()
                    val chosen = (f and 1) != 0
                    val correct = (f and (1 shl 1)) != 0
                    val option = r.readBytes()
                    var voters = 0
                    if ((f and (1 shl 2)) != 0) {
                        voters = r.readInt()
                        val n = r.chatVectorCount()
                        repeat(n) { decodePeer(r) } // recent_voters
                    }
                    ChatPollOption(
                        text = "",
                        optionB64 = java.util.Base64.getEncoder().encodeToString(option),
                        voters = voters, chosen = chosen, correct = correct,
                    )
                }.getOrNull()
                if (item != null) out.add(item)
            }
        }
        val total = if ((flags and (1 shl 2)) != 0) r.readInt() else 0
        if ((flags and (1 shl 3)) != 0) {
            val n = r.chatVectorCount(); repeat(n) { decodePeer(r) } // recent_voters
        }
        if ((flags and (1 shl 4)) != 0) {
            r.readString(); runCatching { decodeEntities(r) } // solution + entities
        }
        if ((flags and (1 shl 5)) != 0) TlStructuralSkipper.skipValue(r) // solution_media
        return out to total
    }

    private fun mergePollResults(
        poll: ChatPollInfo?,
        results: Pair<List<ChatPollOption>, Int>?,
    ): ChatPollInfo? {
        if (poll == null) return null
        if (results == null) return poll
        val byOption = results.first.associateBy { it.optionB64 }
        return poll.copy(
            options = poll.options.map { opt ->
                val res = byOption[opt.optionB64]
                if (res == null) opt else opt.copy(
                    voters = res.voters, chosen = res.chosen, correct = res.correct,
                )
            },
            totalVoters = results.second,
        )
    }

    private fun classifyDocument(doc: TgDocumentInfo?, mediaFlags: Int): ChatMediaKind {
        if (doc == null) return ChatMediaKind.OTHER
        if ((mediaFlags and (1 shl 8)) != 0) return ChatMediaKind.VOICE
        if ((mediaFlags and (1 shl 7)) != 0) return ChatMediaKind.VIDEO_NOTE
        val mime = doc.mimeType.lowercase()
        val name = (doc.fileName ?: "").lowercase()
        return when {
            mime == "image/webp" || name.endsWith(".webp") || name.endsWith(".tgs") -> ChatMediaKind.STICKER
            mime.startsWith("video/") -> ChatMediaKind.VIDEO
            mime.startsWith("audio/") -> ChatMediaKind.AUDIO
            mime.startsWith("image/gif") || name.endsWith(".gif") -> ChatMediaKind.GIF
            mime.startsWith("image/") -> ChatMediaKind.PHOTO
            else -> ChatMediaKind.DOCUMENT
        }
    }

    private fun decodePhoto(r: TlReader): ChatPhotoInfo? {
        val ctor = r.readInt()
        if (ctor == TL_CHAT_PHOTO_EMPTY) {
            r.readLong()
            return null
        }
        if (ctor != TL_CHAT_PHOTO) throw IllegalArgumentException("photo ctor")
        val flags = r.readInt()
        val id = r.readLong()
        val accessHash = r.readLong()
        val fileRef = r.readBytes()
        val date = r.readInt()
        var width = 0
        var height = 0
        var size = 0L
        val count = r.chatVectorCount()
        repeat(count) {
            val dim = runCatching { decodePhotoSizeDims(r) }.getOrNull()
            if (dim != null) {
                width = dim.first; height = dim.second; size = dim.third
            }
        }
        if ((flags and (1 shl 1)) != 0) {
            val vc = r.chatVectorCount()
            repeat(vc) { TlStructuralSkipper.skipValue(r) }
        }
        val dcId = r.readInt()
        return ChatPhotoInfo(id, accessHash, fileRef, date, width, height, size, dcId)
    }

    private fun decodePhotoSizeDims(r: TlReader): Triple<Int, Int, Long>? {
        val ctor = r.readInt()
        return when (ctor) {
            0x75c78e60 -> {
                r.readString(); val w = r.readInt(); val h = r.readInt(); val s = r.readInt()
                Triple(w, h, s.toLong())
            }
            0x021e1ad6 -> {
                r.readString(); val w = r.readInt(); val h = r.readInt(); val b = r.readBytes()
                Triple(w, h, b.size.toLong())
            }
            0xe0b0bc2e.toInt() -> {
                r.readString(); val b = r.readBytes()
                Triple(0, 0, b.size.toLong())
            }
            0xfa3efb95.toInt() -> {
                r.readString(); val w = r.readInt(); val h = r.readInt()
                val n = r.chatVectorCount(); repeat(n) { r.readInt() }
                Triple(w, h, 0L)
            }
            0xd8214d41L.toInt() -> {
                // photoPathSize: type + bytes
                r.readString(); val b = r.readBytes()
                Triple(0, 0, b.size.toLong())
            }
            0x0e17e23c -> {
                r.readString()
                Triple(0, 0, 0L)
            }
            else -> throw IllegalArgumentException("photoSize ctor")
        }
    }

    private fun decodeReplyMarkup(r: TlReader): Pair<String, List<List<ChatKeyboardButton>>> {
        val ctor = r.peekInt()
        return when (ctor) {
            TL_CHAT_REPLY_INLINE_MARKUP -> {
                r.readInt(); r.readInt() // ctor + flags
                val rows = r.chatVectorCount()
                val out = ArrayList<List<ChatKeyboardButton>>()
                repeat(rows) {
                    val row = runCatching { decodeInlineButtonRow(r) }.getOrNull()
                    if (row != null) out.add(row)
                }
                "inline" to out
            }
            TL_CHAT_REPLY_KEYBOARD_MARKUP -> {
                r.readInt()
                val flags = r.readInt()
                val rows = r.chatVectorCount()
                val out = ArrayList<List<ChatKeyboardButton>>()
                repeat(rows) {
                    val row = runCatching { decodeKeyboardButtonRow(r) }.getOrNull()
                    if (row != null) out.add(row)
                }
                if ((flags and (1 shl 3)) != 0) r.readString() // placeholder
                "reply" to out
            }
            0xa03e5b85.toInt() -> { // replyKeyboardHide
                r.readInt(); r.readInt()
                "hide" to emptyList()
            }
            0x86b40b08.toInt() -> { // replyKeyboardForceReply
                r.readInt()
                val flags = r.readInt()
                if ((flags and (1 shl 3)) != 0) r.readString() // placeholder
                "forceReply" to emptyList()
            }
            else -> {
                TlStructuralSkipper.skipValue(r)
                "" to emptyList()
            }
        }
    }

    private fun decodeInlineButtonRow(r: TlReader): List<ChatKeyboardButton> {
        val ctor = r.readInt()
        if (ctor != TL_CHAT_KEYBOARD_INLINE_BUTTON_ROW) throw IllegalArgumentException("inline row ctor")
        val count = r.chatVectorCount()
        val out = ArrayList<ChatKeyboardButton>()
        repeat(count) {
            val btn = runCatching { decodeInlineButton(r) }.getOrNull()
            if (btn != null) out.add(btn)
        }
        return out
    }

    private fun decodeInlineButton(r: TlReader): ChatKeyboardButton? {
        val ctor = r.readInt()
        if (ctor != TL_CHAT_KEYBOARD_INLINE_BUTTON) return null
        val flags = r.readInt()
        if ((flags and (1 shl 10)) != 0) TlStructuralSkipper.skipValue(r) // style
        val text = r.readString()
        val typeCtor = r.readInt()
        return when (typeCtor) {
            0xeca4f8d4.toInt() -> ChatKeyboardButton(text, "url", r.readString())
            0xbfd02da2.toInt() -> {
                val f = r.readInt()
                if ((f and 1) != 0) r.readString()
                val url = r.readString(); r.readInt()
                ChatKeyboardButton(text, "url", url)
            }
            0x3bcab5b4 -> ChatKeyboardButton(text, "webview", r.readString())
            0x2955bc38 -> {
                val f = r.readInt()
                val data = r.readBytes()
                ChatKeyboardButton(
                    text, "callback",
                    dataB64 = if (data.isEmpty()) null else java.util.Base64.getEncoder().encodeToString(data),
                )
            }
            0x5cd3709d -> ChatKeyboardButton(text, "game")
            0x48bad7a5 -> ChatKeyboardButton(text, "pay")
            0x93773ff5.toInt() -> {
                val f = r.readInt(); r.readString()
                if ((f and (1 shl 1)) != 0) {
                    val n = r.chatVectorCount(); repeat(n) { TlStructuralSkipper.skipValue(r) }
                }
                ChatKeyboardButton(text, "switchInline")
            }
            0x3fa33fcf -> {
                r.readLong()
                ChatKeyboardButton(text, "userProfile")
            }
            0xb41d3272.toInt() -> ChatKeyboardButton(text, "copy", r.readString())
            0xa438619d.toInt() -> ChatKeyboardButton(text, "disabled")
            else -> ChatKeyboardButton(text, "other")
        }
    }

    private fun decodeKeyboardButtonRow(r: TlReader): List<ChatKeyboardButton> {
        val ctor = r.readInt()
        if (ctor != TL_CHAT_KEYBOARD_BUTTON_ROW) throw IllegalArgumentException("kbd row ctor")
        val count = r.chatVectorCount()
        val out = ArrayList<ChatKeyboardButton>()
        repeat(count) {
            val btn = runCatching { decodeKeyboardButton(r) }.getOrNull()
            if (btn != null) out.add(btn)
        }
        return out
    }

    private fun decodeKeyboardButton(r: TlReader): ChatKeyboardButton? {
        val ctor = r.readInt()
        if (ctor != TL_CHAT_KEYBOARD_BUTTON) return null
        val flags = r.readInt()
        if ((flags and (1 shl 10)) != 0) TlStructuralSkipper.skipValue(r) // style
        val text = r.readString()
        val typeCtor = r.readInt()
        return when (typeCtor) {
            0xc9dd90e9.toInt() -> ChatKeyboardButton(text, "text")
            0xdf3d36f9.toInt() -> ChatKeyboardButton(text, "requestPhone")
            0x9beee140.toInt() -> ChatKeyboardButton(text, "requestGeo")
            0xaacfff84.toInt() -> {
                val f = r.readInt()
                if ((f and 1) != 0) r.readBool()
                ChatKeyboardButton(text, "requestPoll")
            }
            0x4f58a237 -> {
                r.readInt(); r.readInt(); TlStructuralSkipper.skipValue(r); r.readInt()
                ChatKeyboardButton(text, "requestPeer")
            }
            0xc01a597a.toInt() -> ChatKeyboardButton(text, "webview", r.readString())
            else -> ChatKeyboardButton(text, "other")
        }
    }

    private fun decodeReactions(r: TlReader): List<ChatReactionCount> {
        val ctor = r.readInt()
        if (ctor != TL_CHAT_MESSAGE_REACTIONS) throw IllegalArgumentException("reactions ctor")
        val flags = r.readInt()
        val out = ArrayList<ChatReactionCount>()
        val count = r.chatVectorCount()
        repeat(count) {
            val item = runCatching { decodeReactionCount(r) }.getOrNull()
            if (item != null) out.add(item)
        }
        if ((flags and (1 shl 1)) != 0) {
            val n = r.chatVectorCount(); repeat(n) { TlStructuralSkipper.skipValue(r) } // recent_reactions
        }
        if ((flags and (1 shl 4)) != 0) {
            val n = r.chatVectorCount(); repeat(n) { TlStructuralSkipper.skipValue(r) } // top_reactors
        }
        return out
    }

    private fun decodeReactionCount(r: TlReader): ChatReactionCount? {
        val ctor = r.readInt()
        if (ctor != TL_CHAT_REACTION_COUNT) return null
        val flags = r.readInt()
        val chosen = (flags and 1) != 0
        if (chosen) r.readInt() // chosen_order
        val label = decodeReaction(r) ?: return null
        val count = r.readInt()
        return ChatReactionCount(label, count, chosen)
    }

    private fun decodeReaction(r: TlReader): String? {
        val ctor = r.readInt()
        return when (ctor) {
            TL_CHAT_REACTION_EMOJI -> r.readString()
            TL_CHAT_REACTION_CUSTOM_EMOJI -> "custom:${r.readLong()}"
            TL_CHAT_REACTION_EMPTY -> ""
            else -> null
        }
    }

    // ---- Vectors ----

    fun decodeUsers(r: TlReader): List<ChatUserFull> {
        val count = r.chatVectorCount()
        val out = ArrayList<ChatUserFull>()
        repeat(count) {
            val u = runCatching { decodeUser(r) }.getOrNull()
            if (u != null) out.add(u)
        }
        return out
    }

    fun decodeGroups(r: TlReader): List<ChatGroupFull> {
        val count = r.chatVectorCount()
        val out = ArrayList<ChatGroupFull>()
        repeat(count) {
            val g = runCatching { decodeChatOrChannel(r) }.getOrNull()
            if (g != null) out.add(g)
        }
        return out
    }

    fun decodeMessagesVector(r: TlReader): List<ChatMessageFull> {
        val count = r.chatVectorCount()
        val out = ArrayList<ChatMessageFull>()
        repeat(count) {
            val m = runCatching { decodeMessage(r) }.getOrNull()
            if (m != null) out.add(m)
        }
        return out
    }

    fun decodeTopicsVector(r: TlReader): List<ChatForumTopicFull> {
        val count = r.chatVectorCount()
        val out = ArrayList<ChatForumTopicFull>()
        repeat(count) {
            val t = runCatching { decodeForumTopic(r) }.getOrNull()
            if (t != null) out.add(t)
        }
        return out
    }

    fun decodeDialogsVector(r: TlReader): List<ChatDialogFull> {
        val count = r.chatVectorCount()
        val out = ArrayList<ChatDialogFull>()
        repeat(count) {
            val d = runCatching { decodeDialog(r) }.getOrNull()
            if (d != null) out.add(d)
        }
        return out
    }

    fun decodeUpdatesVector(r: TlReader): List<ChatUpdate> {
        val count = r.chatVectorCount()
        val out = ArrayList<ChatUpdate>()
        repeat(count) {
            val u = runCatching { decodeUpdate(r) }.getOrNull()
            if (u != null) out.add(u)
        }
        return out
    }

    private fun decodeIntVector(r: TlReader): List<Int> {
        val count = r.chatVectorCount()
        val out = ArrayList<Int>(count.coerceIn(0, 8192))
        repeat(count) { out.add(r.readInt()) }
        return out
    }

    private fun decodeEncryptedVectorSkip(r: TlReader) {
        val count = r.chatVectorCount()
        repeat(count) { TlStructuralSkipper.skipValue(r) }
    }

    // ---- Updates ----

    fun decodeUpdate(r: TlReader): ChatUpdate? {
        val ctor = r.peekInt()
        return when (ctor) {
            TL_UPDATE_NEW_MESSAGE, TL_UPDATE_NEW_CHANNEL_MESSAGE -> {
                r.readInt()
                val msg = decodeMessage(r) ?: return null
                val pts = r.readInt(); val ptsCount = r.readInt()
                ChatUpdate.NewMessage(msg, pts, ptsCount)
            }
            TL_UPDATE_EDIT_MESSAGE, TL_UPDATE_EDIT_CHANNEL_MESSAGE -> {
                r.readInt()
                val msg = decodeMessage(r) ?: return null
                val pts = r.readInt(); val ptsCount = r.readInt()
                ChatUpdate.EditMessage(msg, pts, ptsCount)
            }
            TL_UPDATE_DELETE_MESSAGES -> {
                r.readInt()
                val ids = decodeIntVector(r)
                val pts = r.readInt(); val ptsCount = r.readInt()
                ChatUpdate.DeleteMessages(null, ids, pts, ptsCount)
            }
            TL_UPDATE_DELETE_CHANNEL_MESSAGES -> {
                r.readInt()
                val channelId = r.readLong()
                val ids = decodeIntVector(r)
                val pts = r.readInt(); val ptsCount = r.readInt()
                ChatUpdate.DeleteMessages(channelId, ids, pts, ptsCount)
            }
            TL_UPDATE_READ_HISTORY_INBOX -> {
                r.readInt()
                val flags = r.readInt()
                val folderId = if ((flags and 1) != 0) r.readInt() else 0
                val peer = decodePeer(r) ?: return null
                val topMsgId = if ((flags and (1 shl 1)) != 0) r.readInt() else 0
                val maxId = r.readInt()
                val stillUnread = r.readInt()
                val pts = r.readInt(); val ptsCount = r.readInt()
                ChatUpdate.ReadHistoryInbox(peer, folderId, maxOf(maxId, topMsgId), stillUnread, pts, ptsCount)
            }
            TL_UPDATE_CHANNEL_TOO_LONG -> {
                r.readInt()
                val flags = r.readInt()
                val channelId = r.readLong()
                val pts = if ((flags and 1) != 0) r.readInt() else null
                if ((flags and (1 shl 1)) != 0) {
                    r.readInt(); r.readInt() // last_msg_id/date
                }
                ChatUpdate.ChannelTooLong(channelId, pts)
            }
            TL_UPDATE_READ_HISTORY_OUTBOX -> {
                r.readInt()
                val peer = decodePeer(r) ?: return null
                val maxId = r.readInt()
                val pts = r.readInt(); val ptsCount = r.readInt()
                ChatUpdate.ReadHistoryOutbox(peer, maxId, pts, ptsCount)
            }
            TL_UPDATE_READ_MESSAGES_CONTENTS -> {
                r.readInt()
                val flags = r.readInt()
                decodeIntVector(r) // messages: konten dibaca, Stage 2 advance pts saja
                val pts = r.readInt(); val ptsCount = r.readInt()
                if ((flags and 1) != 0) r.readInt() // date
                ChatUpdate.Other(pts, ptsCount)
            }
            TL_UPDATE_WEB_PAGE -> {
                r.readInt()
                TlStructuralSkipper.skipValue(r) // webpage
                val pts = r.readInt(); val ptsCount = r.readInt()
                ChatUpdate.WebPage(null, pts, ptsCount)
            }
            TL_UPDATE_READ_CHANNEL_INBOX -> {
                r.readInt()
                val flags = r.readInt()
                if ((flags and 1) != 0) r.readInt() // folder_id
                val channelId = r.readLong()
                val maxId = r.readInt()
                val stillUnread = r.readInt()
                val pts = r.readInt()
                ChatUpdate.ReadChannelInbox(channelId, maxId, stillUnread, pts)
            }
            TL_UPDATE_READ_CHANNEL_OUTBOX -> {
                r.readInt()
                val channelId = r.readLong()
                val maxId = r.readInt()
                ChatUpdate.ReadChannelOutbox(channelId, maxId)
            }
            TL_UPDATE_CHANNEL_WEB_PAGE -> {
                r.readInt()
                val channelId = r.readLong()
                TlStructuralSkipper.skipValue(r) // webpage
                val pts = r.readInt(); val ptsCount = r.readInt()
                ChatUpdate.WebPage(channelId, pts, ptsCount)
            }
            TL_UPDATE_PINNED_MESSAGES -> {
                r.readInt()
                val flags = r.readInt()
                val peer = decodePeer(r)
                val ids = decodeIntVector(r)
                val pts = r.readInt(); val ptsCount = r.readInt()
                ChatUpdate.PinnedMessages(peer, null, ids, (flags and 1) != 0, pts, ptsCount)
            }
            TL_UPDATE_PINNED_CHANNEL_MESSAGES -> {
                r.readInt()
                val flags = r.readInt()
                val channelId = r.readLong()
                val ids = decodeIntVector(r)
                val pts = r.readInt(); val ptsCount = r.readInt()
                ChatUpdate.PinnedMessages(null, channelId, ids, (flags and 1) != 0, pts, ptsCount)
            }
            TL_UPDATE_DIALOG_PINNED -> {
                r.readInt()
                val flags = r.readInt()
                val folderId = if ((flags and (1 shl 1)) != 0) r.readInt() else 0
                val peerCtor = r.readInt()
                if (peerCtor != TL_DIALOG_PEER) {
                    TlStructuralSkipper.skipValue(r)
                    null
                } else {
                    val peer = decodePeer(r)
                    if (peer == null) null else ChatUpdate.DialogPinned(peer, folderId, (flags and 1) != 0)
                }
            }
            TL_UPDATE_CHANNEL_MESSAGE_VIEWS -> {
                r.readInt()
                r.readLong(); r.readInt(); r.readInt() // channel_id, id, views: tanpa pts, no-op
                ChatUpdate.Other(0, 0)
            }
            TL_UPDATE_MESSAGE_ID -> {
                r.readInt()
                val id = r.readInt()
                val randomId = r.readLong()
                ChatUpdate.MessageIdPair(id, randomId)
            }
            TL_UPDATE_CHANNEL_READ_MESSAGES_CONTENTS -> {
                r.readInt()
                val flags = r.readInt()
                r.readLong() // channel_id
                if ((flags and 1) != 0) r.readInt() // top_msg_id
                if ((flags and (1 shl 1)) != 0) decodePeer(r) // saved_peer_id
                decodeIntVector(r) // messages
                ChatUpdate.Other(0, 0)
            }
            else -> {
                TlStructuralSkipper.skipValue(r)
                null
            }
        }
    }

    fun decodeUpdatesFrame(bytes: ByteArray): ChatUpdatesEnvelope {
        val r = TlReader(bytes)
        val ctor = r.readInt()
        return when (ctor) {
            TL_UPDATES_TOO_LONG -> ChatUpdatesEnvelope(tooLong = true)
            TL_UPDATE_SHORT -> {
                val upd = runCatching { decodeUpdate(r) }.getOrNull()
                val date = runCatching { r.readInt() }.getOrDefault(0)
                ChatUpdatesEnvelope(updates = listOfNotNull(upd), date = date)
            }
            TL_UPDATES, TL_UPDATES_COMBINED -> {
                val updates = decodeUpdatesVector(r)
                val users = runCatching { decodeUsers(r) }.getOrDefault(emptyList())
                val groups = runCatching { decodeGroups(r) }.getOrDefault(emptyList())
                val date = runCatching { r.readInt() }.getOrDefault(0)
                var seqEnd = 0
                if (ctor == TL_UPDATES_COMBINED) {
                    runCatching { r.readInt() } // seq_start
                    seqEnd = runCatching { r.readInt() }.getOrDefault(0) // seq (terakhir)
                }
                ChatUpdatesEnvelope(updates, users, groups, date, seqEnd)
            }
            TL_UPDATE_SHORT_SENT_MESSAGE -> {
                r.readInt()
                val flags = r.readInt()
                val id = r.readInt()
                val pts = r.readInt(); val ptsCount = r.readInt()
                val date = r.readInt()
                if ((flags and (1 shl 9)) != 0) runCatching { decodeMedia(r) }
                if ((flags and (1 shl 7)) != 0) runCatching { decodeEntities(r) }
                if ((flags and (1 shl 25)) != 0) r.readInt() // ttl_period
                ChatUpdatesEnvelope(
                    updates = listOf(ChatUpdate.ShortSentMessage(id, date, pts, ptsCount)),
                )
            }
            TL_UPDATE_SHORT_MESSAGE -> {
                val upd = runCatching { decodeShortUserMessage(r) }.getOrNull()
                ChatUpdatesEnvelope(updates = listOfNotNull(upd))
            }
            TL_UPDATE_SHORT_CHAT_MESSAGE -> {
                val upd = runCatching { decodeShortChatMessage(r) }.getOrNull()
                ChatUpdatesEnvelope(updates = listOfNotNull(upd))
            }
            else -> ChatUpdatesEnvelope()
        }
    }

    private fun decodeShortUserMessage(r: TlReader): ChatUpdate.NewMessage? {
        val flags = r.readInt()
        val id = r.readInt()
        val userId = r.readLong()
        val text = r.readString()
        val pts = r.readInt(); val ptsCount = r.readInt(); val date = r.readInt()
        if ((flags and (1 shl 2)) != 0) runCatching { decodeFwdHeader(r) }
        if ((flags and (1 shl 11)) != 0) r.readLong() // via_bot_id
        var replyMsgId = 0
        var replyTopId = 0
        if ((flags and (1 shl 3)) != 0) {
            val hdr = runCatching { decodeReplyHeader(r) }.getOrNull()
            replyMsgId = hdr?.first ?: 0
            replyTopId = hdr?.second ?: 0
        }
        val entities = if ((flags and (1 shl 7)) != 0) runCatching { decodeEntities(r) }.getOrDefault(emptyList()) else emptyList()
        if ((flags and (1 shl 25)) != 0) r.readInt() // ttl_period
        val msg = ChatMessageFull(
            id = id, peer = ChatPeerRef(TgPeerKind.USER, userId), date = date, text = text,
            entities = entities, replyToMsgId = replyMsgId, replyToTopId = replyTopId,
            isOutgoing = (flags and (1 shl 1)) != 0,
        )
        return ChatUpdate.NewMessage(msg, pts, ptsCount)
    }

    private fun decodeShortChatMessage(r: TlReader): ChatUpdate.NewMessage? {
        val flags = r.readInt()
        val id = r.readInt()
        val fromId = r.readLong()
        val chatId = r.readLong()
        val text = r.readString()
        val pts = r.readInt(); val ptsCount = r.readInt(); val date = r.readInt()
        if ((flags and (1 shl 2)) != 0) runCatching { decodeFwdHeader(r) }
        if ((flags and (1 shl 11)) != 0) r.readLong() // via_bot_id
        var replyMsgId = 0
        var replyTopId = 0
        if ((flags and (1 shl 3)) != 0) {
            val hdr = runCatching { decodeReplyHeader(r) }.getOrNull()
            replyMsgId = hdr?.first ?: 0
            replyTopId = hdr?.second ?: 0
        }
        val entities = if ((flags and (1 shl 7)) != 0) runCatching { decodeEntities(r) }.getOrDefault(emptyList()) else emptyList()
        if ((flags and (1 shl 25)) != 0) r.readInt() // ttl_period
        val msg = ChatMessageFull(
            id = id, peer = ChatPeerRef(TgPeerKind.CHAT, chatId),
            fromId = ChatPeerRef(TgPeerKind.USER, fromId),
            date = date, text = text, entities = entities,
            replyToMsgId = replyMsgId, replyToTopId = replyTopId,
            isOutgoing = (flags and (1 shl 1)) != 0,
        )
        return ChatUpdate.NewMessage(msg, pts, ptsCount)
    }

    fun decodeDifference(r: TlReader): ChatDifference {
        val ctor = r.readInt()
        return when (ctor) {
            TL_UPDATES_DIFFERENCE_EMPTY -> {
                r.readInt(); r.readInt()
                ChatDifference(isEmpty = true)
            }
            TL_UPDATES_DIFFERENCE_TOO_LONG -> {
                r.readInt()
                ChatDifference(tooLong = true)
            }
            TL_UPDATES_DIFFERENCE, TL_UPDATES_DIFFERENCE_SLICE -> {
                val isSlice = ctor == TL_UPDATES_DIFFERENCE_SLICE
                runCatching {
                    val flags = r.readInt()
                    val topics = if ((flags and 1) != 0) decodeTopicsVector(r) else emptyList()
                    val newMessages = decodeMessagesVector(r)
                    decodeEncryptedVectorSkip(r)
                    val otherUpdates = decodeUpdatesVector(r)
                    val chats = decodeGroups(r)
                    val users = decodeUsers(r)
                    val state = TlUpdatesState.decode(r)
                    ChatDifference(otherUpdates, newMessages, users, chats, topics, state, isSlice)
                }.getOrElse {
                    // Decode parsial yang gagal tidak boleh diam-diam melewatkan
                    // pesan: paksa jalur resync-from-state yang jujur di engine.
                    ChatDifference(isSlice = isSlice, tooLong = true)
                }
            }
            else -> ChatDifference(tooLong = true)
        }
    }

    fun decodeChannelDifference(r: TlReader): ChatChannelDifference {
        val ctor = r.readInt()
        return when (ctor) {
            TL_UPDATES_CHANNEL_DIFFERENCE_EMPTY -> {
                val flags = r.readInt()
                val pts = r.readInt()
                if ((flags and (1 shl 1)) != 0) r.readInt() // timeout
                ChatChannelDifference(pts = pts, isFinal = (flags and 1) != 0)
            }
            TL_UPDATES_CHANNEL_DIFFERENCE_TOO_LONG -> {
                runCatching {
                    val flags = r.readInt()
                    if ((flags and (1 shl 1)) != 0) r.readInt() // timeout
                    val topics = if ((flags and (1 shl 2)) != 0) decodeTopicsVector(r) else emptyList()
                    val dialog = decodeDialog(r)
                    val messages = decodeMessagesVector(r)
                    val chats = decodeGroups(r)
                    val users = decodeUsers(r)
                    ChatChannelDifference(
                        channelId = dialog?.peer?.id ?: 0L, isFinal = (flags and 1) != 0,
                        isTooLong = true, messages = messages, users = users, groups = chats,
                        topics = topics, dialog = dialog,
                    )
                }.getOrDefault(ChatChannelDifference(isTooLong = true))
            }
            TL_UPDATES_CHANNEL_DIFFERENCE -> {
                runCatching {
                    val flags = r.readInt()
                    val pts = r.readInt()
                    if ((flags and (1 shl 1)) != 0) r.readInt() // timeout
                    val topics = if ((flags and (1 shl 2)) != 0) decodeTopicsVector(r) else emptyList()
                    val messages = decodeMessagesVector(r)
                    val otherUpdates = decodeUpdatesVector(r)
                    val chats = decodeGroups(r)
                    val users = decodeUsers(r)
                    ChatChannelDifference(
                        pts = pts, isFinal = (flags and 1) != 0, messages = messages,
                        updates = otherUpdates, users = users, groups = chats, topics = topics,
                    )
                }.getOrDefault(ChatChannelDifference(isTooLong = true))
            }
            else -> ChatChannelDifference()
        }
    }

    // ---- messages.* envelopes ----

    data class DialogsPage(
        val dialogs: List<ChatDialogFull> = emptyList(),
        val messages: List<ChatMessageFull> = emptyList(),
        val users: List<ChatUserFull> = emptyList(),
        val groups: List<ChatGroupFull> = emptyList(),
        val topics: List<ChatForumTopicFull> = emptyList(),
        val isSlice: Boolean = false,
        val totalCount: Int? = null,
        val nextOffsetDate: Int = 0,
        val nextOffsetId: Int = 0,
        val nextOffsetPeerKey: String? = null,
    )

    fun decodeDialogsPage(r: TlReader): DialogsPage {
        val ctor = r.readInt()
        return when (ctor) {
            TL_MESSAGES_DIALOGS_NOT_MODIFIED -> DialogsPage()
            TL_MESSAGES_DIALOGS -> {
                val flags = r.readInt()
                val topics = if ((flags and 1) != 0) decodeTopicsVector(r) else emptyList()
                val dialogs = decodeDialogsVector(r)
                val messages = decodeMessagesVector(r)
                val chats = decodeGroups(r)
                val users = decodeUsers(r)
                DialogsPage(dialogs, messages, users, chats, topics)
            }
            TL_MESSAGES_DIALOGS_SLICE -> {
                val flags = r.readInt()
                val count = r.readInt()
                val topics = if ((flags and 1) != 0) decodeTopicsVector(r) else emptyList()
                val dialogs = decodeDialogsVector(r)
                val messages = decodeMessagesVector(r)
                val chats = decodeGroups(r)
                val users = decodeUsers(r)
                // dialogsSlice tidak membawa field offset trailing: offset page
                // berikutnya diturunkan dari dialog terakhir (sam seperti
                // decoder DriveTl legacy), bukan dibaca dari stream.
                val lastDialog = dialogs.asReversed().firstOrNull { d ->
                    d.topMessage > 0 && messages.any { it.id == d.topMessage }
                }
                // Fallback B5: bila pesan atas dialog terakhir tidak ikut di vektor,
                // offset diambil dari pesan tertua di vektor (date/id/peer) supaya
                // pagination tidak berhenti diam-diam di offset 0.
                val fallbackMsg = if (lastDialog == null) {
                    messages.minWithOrNull(compareBy<ChatMessageFull> { it.date }.thenBy { it.id })
                } else null
                val offId = lastDialog?.topMessage ?: fallbackMsg?.id ?: 0
                val offDate = messages.firstOrNull { it.id == offId }?.date ?: fallbackMsg?.date ?: 0
                DialogsPage(
                    dialogs, messages, users, chats, topics, true, count, offDate, offId,
                    lastDialog?.peer?.key ?: fallbackMsg?.peer?.key,
                )
            }
            TL_MESSAGES_PEER_DIALOGS -> {
                val flags = r.readInt()
                val topics = if ((flags and 1) != 0) decodeTopicsVector(r) else emptyList()
                val dialogs = decodeDialogsVector(r)
                val messages = decodeMessagesVector(r)
                val chats = decodeGroups(r)
                val users = decodeUsers(r)
                DialogsPage(dialogs, messages, users, chats, topics)
            }
            else -> DialogsPage()
        }
    }

    data class HistoryPage(
        val messages: List<ChatMessageFull> = emptyList(),
        val users: List<ChatUserFull> = emptyList(),
        val groups: List<ChatGroupFull> = emptyList(),
        val topics: List<ChatForumTopicFull> = emptyList(),
        val count: Int = 0,
        val pts: Int = 0,
        val hasMore: Boolean = false,
    )

    fun decodeHistoryPage(r: TlReader): HistoryPage {
        val ctor = r.readInt()
        return when (ctor) {
            TL_MESSAGES_MESSAGES -> {
                val msgs = decodeMessagesVector(r)
                val topics = decodeTopicsVector(r)
                val chats = decodeGroups(r)
                val users = decodeUsers(r)
                HistoryPage(msgs, users, chats, topics, count = msgs.size)
            }
            TL_MESSAGES_MESSAGES_SLICE -> {
                val flags = r.readInt()
                val count = r.readInt()
                if ((flags and 1) != 0) r.readInt() // next_rate
                if ((flags and (1 shl 2)) != 0) r.readInt() // offset_id_offset
                if ((flags and (1 shl 3)) != 0) TlStructuralSkipper.skipValue(r) // search_flood
                val msgs = decodeMessagesVector(r)
                val topics = decodeTopicsVector(r)
                val chats = decodeGroups(r)
                val users = decodeUsers(r)
                HistoryPage(msgs, users, chats, topics, count = count, hasMore = msgs.isNotEmpty())
            }
            TL_MESSAGES_CHANNEL_MESSAGES -> {
                val flags = r.readInt()
                val pts = r.readInt()
                val count = r.readInt()
                if ((flags and (1 shl 2)) != 0) r.readInt() // offset_id_offset
                val msgs = decodeMessagesVector(r)
                val topics = decodeTopicsVector(r)
                val chats = decodeGroups(r)
                val users = decodeUsers(r)
                HistoryPage(msgs, users, chats, topics, count = count, pts = pts, hasMore = msgs.isNotEmpty())
            }
            TL_MESSAGES_MESSAGES_NOT_MODIFIED -> HistoryPage(count = r.readInt())
            else -> HistoryPage()
        }
    }

    data class ForumTopicsPage(
        val topics: List<ChatForumTopicFull> = emptyList(),
        val messages: List<ChatMessageFull> = emptyList(),
        val users: List<ChatUserFull> = emptyList(),
        val groups: List<ChatGroupFull> = emptyList(),
        val count: Int = 0,
        val pts: Int = 0,
    )

    fun decodeForumTopicsPage(r: TlReader): ForumTopicsPage {
        val ctor = r.readInt()
        if (ctor != TL_MESSAGES_FORUM_TOPICS) return ForumTopicsPage()
        val flags = r.readInt()
        if ((flags and (1 shl 1)) != 0) {
            val n = r.chatVectorCount(); repeat(n) { r.readLong() } // top_icons
        }
        val count = r.readInt()
        val topics = decodeTopicsVector(r)
        val messages = decodeMessagesVector(r)
        val chats = decodeGroups(r)
        val users = decodeUsers(r)
        val pts = runCatching { r.readInt() }.getOrDefault(0)
        return ForumTopicsPage(topics, messages, users, chats, count, pts)
    }

    fun decodeDialogFilters(r: TlReader): List<ChatDialogFilterFull> {
        val ctor = r.readInt()
        if (ctor != TL_MESSAGES_DIALOG_FILTERS_RESULT) return emptyList()
        r.readInt() // flags (tags_enabled)
        val count = r.chatVectorCount()
        val out = ArrayList<ChatDialogFilterFull>()
        repeat(count) {
            val f = runCatching { decodeDialogFilter(r) }.getOrNull()
            if (f != null) out.add(f)
        }
        return out
    }


    fun decodeBotCallbackAnswer(r: TlReader): ChatBotCallbackAnswer {
        val ctor = r.readInt()
        if (ctor != TL_MESSAGES_BOT_CALLBACK_ANSWER) return ChatBotCallbackAnswer()
        val flags = r.readInt()
        val message = if ((flags and 1) != 0) r.readString() else null
        val alert = (flags and (1 shl 1)) != 0
        val url = if ((flags and (1 shl 2)) != 0) r.readString() else null
        val cacheTime = r.readInt()
        return ChatBotCallbackAnswer(message, alert, url, cacheTime)
    }

    fun decodeAvailableReactionEmoticons(r: TlReader): List<String> {
        val ctor = r.readInt()
        if (ctor != 0x768e3aad.toInt()) return emptyList()
        r.readInt() // hash
        val count = r.chatVectorCount()
        val out = ArrayList<String>(count.coerceIn(0, 512))
        repeat(count) {
            val emoticon = runCatching {
                val c = r.readInt()
                if (c != TL_AVAILABLE_REACTION) throw IllegalArgumentException("availableReaction ctor")
                val f = r.readInt()
                val emo = r.readString()
                r.readString() // title
                repeat(5) { TlStructuralSkipper.skipValue(r) }
                if ((f and (1 shl 1)) != 0) {
                    TlStructuralSkipper.skipValue(r) // around_animation
                    TlStructuralSkipper.skipValue(r) // center_icon
                }
                if ((f and 1) == 0) emo else null
            }.getOrNull()
            if (emoticon != null) out.add(emoticon)
        }
        return out
    }

    /** Command bot dari users.getFullUser: pasangan (command, description). */
    fun decodeBotCommands(r: TlReader): List<Pair<String, String>> {
        val outer = r.readInt()
        if (outer != 0x3b6d152e.toInt()) return emptyList()
        val inner = r.readInt()
        if (inner != 0x12c774ad.toInt()) return emptyList()
        val flags = r.readInt()
        r.readInt() // flags2
        r.readLong() // id
        if ((flags and (1 shl 1)) != 0) r.readString() // about
        TlStructuralSkipper.skipValue(r) // settings
        if ((flags and (1 shl 21)) != 0) TlStructuralSkipper.skipValue(r) // personal_photo
        if ((flags and (1 shl 2)) != 0) TlStructuralSkipper.skipValue(r) // profile_photo
        if ((flags and (1 shl 22)) != 0) TlStructuralSkipper.skipValue(r) // fallback_photo
        TlStructuralSkipper.skipValue(r) // notify_settings
        if ((flags and (1 shl 3)) == 0) return emptyList()
        val infoCtor = r.readInt()
        if (infoCtor != 0x4d8a0299.toInt()) return emptyList()
        val infoFlags = r.readInt()
        if ((infoFlags and 1) != 0) r.readLong() // user_id
        if ((infoFlags and (1 shl 1)) != 0) r.readString() // description
        if ((infoFlags and (1 shl 4)) != 0) TlStructuralSkipper.skipValue(r) // description_photo
        if ((infoFlags and (1 shl 5)) != 0) TlStructuralSkipper.skipValue(r) // description_document
        if ((infoFlags and (1 shl 2)) == 0) return emptyList()
        val count = r.chatVectorCount()
        val out = ArrayList<Pair<String, String>>(count.coerceIn(0, 256))
        repeat(count) {
            val cmd = runCatching {
                val c = r.readInt()
                if (c != 0x9852d6d2.toInt()) throw IllegalArgumentException("botCommand ctor")
                val f = r.readInt()
                val name = r.readString()
                val desc = r.readString()
                if ((f and 1) != 0) Unit
                name to desc
            }.getOrNull()
            if (cmd != null) out.add(cmd)
        }
        return out
    }

    data class DiscussionPage(
        val messages: List<ChatMessageFull> = emptyList(),
        val users: List<ChatUserFull> = emptyList(),
        val groups: List<ChatGroupFull> = emptyList(),
        val unreadCount: Int = 0,
        val maxId: Int = 0,
    )

    fun decodeDiscussionMessage(r: TlReader): DiscussionPage {
        val ctor = r.readInt()
        if (ctor != TL_MESSAGES_DISCUSSION_MESSAGE) return DiscussionPage()
        val flags = r.readInt()
        val msgs = decodeMessagesVector(r)
        val maxId = if ((flags and 1) != 0) r.readInt() else 0
        if ((flags and (1 shl 1)) != 0) r.readInt() // read_inbox_max_id
        if ((flags and (1 shl 2)) != 0) r.readInt() // read_outbox_max_id
        val unread = r.readInt()
        val chats = decodeGroups(r)
        val users = decodeUsers(r)
        return DiscussionPage(msgs, users, chats, unread, maxId)
    }
}
