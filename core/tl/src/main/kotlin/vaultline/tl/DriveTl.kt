/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.tl

/**
 * Parser respons Telegram buat kebutuhan drive: narik channel, pesan, dcOption lengkap sama flags Layer 237, dokumen lengkap fileReference, dimensi gambar/video, durasi, byte strippedThumb, plus kode thumbSizeType biar thumbnail HD bisa langsung ditarik.
 */

// Verified against /schemas/telegram.tl (Layer 237)
const val TL_CHANNEL: Int = 0x7ad15240
const val TL_CHANNEL_FORBIDDEN: Int = 0x17d493d5
const val TL_CHAT: Int = 0x41cbf256
const val TL_CHAT_FORBIDDEN: Int = 0x6592a1a7
const val TL_CHAT_EMPTY: Int = 0x29562865

const val TL_MESSAGE: Int = 0x7600b9d3
const val TL_MESSAGE_EMPTY: Int = 0x90a6ca84L.toInt()
const val TL_MESSAGE_SERVICE: Int = 0x7a800e0a

const val TL_MESSAGE_MEDIA_DOCUMENT: Int = 0x52d8ccd9
const val TL_MESSAGE_MEDIA_PHOTO: Int = 0xe216eb63L.toInt()
const val TL_MESSAGE_MEDIA_EMPTY: Int = 0x3ded6320

const val TL_DOCUMENT: Int = 0x8fd4c4d8L.toInt()
const val TL_DOCUMENT_EMPTY: Int = 0x36f8c871

const val TL_PEER_CHANNEL: Int = 0xa2a5371eL.toInt()
const val TL_PEER_CHAT: Int = 0x36c6019a
const val TL_PEER_USER: Int = 0x59511722

const val TL_MESSAGES_MESSAGES: Int = 0x1d73e7ea
const val TL_MESSAGES_MESSAGES_SLICE: Int = 0x5f206716
const val TL_MESSAGES_CHANNEL_MESSAGES: Int = 0xc776ba4eL.toInt()
const val TL_MESSAGES_MESSAGES_NOT_MODIFIED: Int = 0x74535f21
const val TL_MESSAGES_CHATS: Int = 0x64ff9fd5
const val TL_MESSAGES_CHATS_SLICE: Int = 0x9cd81144L.toInt()
const val TL_MESSAGES_AFFECTED_MESSAGES: Int = 0x84d19185L.toInt()

const val TL_AUTH_EXPORTED_AUTHORIZATION: Int = 0xb434e2b8L.toInt()
const val TL_AUTH_LOGGED_OUT: Int = 0xc3a2835fL.toInt()

const val TL_CONFIG: Int = 0xcc1a241eL.toInt()
const val TL_DC_OPTION: Int = 0x18b7a10d

const val TL_USERS_GET_USERS: Int = 0x0d91a548
const val TL_INPUT_USER_SELF: Int = 0xf7c1b13fL.toInt()

const val TL_MESSAGES_DIALOGS: Int = 0x2dfdd993
const val TL_MESSAGES_DIALOGS_SLICE: Int = 0xd1747044L.toInt()
const val TL_MESSAGES_DIALOGS_NOT_MODIFIED: Int = 0xf0e3e596L.toInt()
const val TL_DIALOG: Int = 0xfc89f7f3L.toInt()

private const val TL_MESSAGE_FWD_HEADER = 0x4e4df4bb
private const val TL_MESSAGE_REPLY_HEADER = 0xddb5ab75L.toInt()
private const val TL_MESSAGE_REPLY_STORY_HEADER = 0x0e5af939

private const val TL_DOC_ATTR_IMAGE_SIZE = 0x6c37c15c
private const val TL_DOC_ATTR_ANIMATED = 0x11b58939
private const val TL_DOC_ATTR_STICKER = 0x6319d612
private const val TL_DOC_ATTR_VIDEO = 0x43c57c48
private const val TL_DOC_ATTR_AUDIO = 0x9852f9c6L.toInt()
private const val TL_DOC_ATTR_HAS_STICKERS = 0x9801d2f7L.toInt()
private const val TL_DOC_ATTR_CUSTOM_EMOJI = 0xfd149899L.toInt()

private const val TL_PHOTO_SIZE_EMPTY = 0x0e17e23c
private const val TL_PHOTO_SIZE = 0x75c78e60
private const val TL_PHOTO_CACHED_SIZE = 0x021e1ad6
private const val TL_PHOTO_STRIPPED_SIZE = 0xe0b0bc2eL.toInt()
private const val TL_PHOTO_SIZE_PROGRESSIVE = 0xfa3efb95L.toInt()
private const val TL_PHOTO_PATH_SIZE = 0xd8214d41L.toInt()

private const val TL_VIDEO_SIZE = 0xde33b094L.toInt()
private const val TL_VIDEO_SIZE_EMOJI_MARKUP = 0xf85c413cL.toInt()
private const val TL_VIDEO_SIZE_STICKER_MARKUP = 0x0da082fe

private const val TL_INPUT_STICKER_SET_EMPTY = 0xffb62b95L.toInt()
private const val TL_INPUT_STICKER_SET_SHORT_NAME = 0x861cc8a0L.toInt()
private const val TL_INPUT_STICKER_SET_ID = 0x9de7a269L.toInt()
private const val TL_INPUT_STICKER_SET_ANIMATED_EMOJI = 0x028703c8
private const val TL_INPUT_STICKER_SET_DICE = 0xe67f520eL.toInt()
private const val TL_INPUT_STICKER_SET_ANIMATED_EMOJI_ANIMS = 0x0cde3739
private const val TL_INPUT_STICKER_SET_PREMIUM_GIFTS = 0xc88b3b02L.toInt()
private const val TL_INPUT_STICKER_SET_EMOJI_GENERIC_ANIMS = 0x04c4d4ce
private const val TL_INPUT_STICKER_SET_EMOJI_DEFAULT_STATUSES = 0x29d0f5ee
private const val TL_INPUT_STICKER_SET_EMOJI_DEFAULT_TOPIC_ICONS = 0x44c1f8e9
private const val TL_INPUT_STICKER_SET_EMOJI_CHANNEL_DEFAULT_STATUSES = 0x49748553
private const val TL_INPUT_STICKER_SET_TON_GIFTS = 0x1cf671a0
private const val TL_MASK_COORDS = 0xaed6dbb2L.toInt()

data class TgChannelInfo(
    val channelId: Long,
    val accessHash: Long?,
    val title: String,
    val username: String? = null,
    val isBroadcast: Boolean = false,
    val isCreator: Boolean = false,
    val isLeft: Boolean = false,
    val isMegagroup: Boolean = false,
    val isMin: Boolean = false,
)

enum class TgPeerKind { USER, CHAT, CHANNEL }

data class TgDialogRef(
    val peerKind: TgPeerKind,
    val peerId: Long,
    val topMessage: Int,
)

data class TgDialogsPage(
    val channels: List<TgChannelInfo>,
    val dialogCount: Int,
    val totalCount: Int?,
    val isSlice: Boolean,
    val nextOffsetDate: Int,
    val nextOffsetId: Int,
    val nextOffsetPeer: InputPeer?,
    val hasMore: Boolean,
)

data class TgDocumentInfo(
    val id: Long,
    val accessHash: Long,
    val fileReference: ByteArray,
    val date: Int,
    val mimeType: String,
    val size: Long,
    val dcId: Int,
    val fileName: String? = null,
    val strippedThumb: ByteArray? = null,
    val width: Int = 0,
    val height: Int = 0,
    val durationSec: Double = 0.0,
    val thumbSizeType: String? = null,
) {
    override fun equals(other: Any?): Boolean =
        other is TgDocumentInfo &&
            id == other.id &&
            accessHash == other.accessHash &&
            fileReference.contentEquals(other.fileReference) &&
            date == other.date &&
            mimeType == other.mimeType &&
            size == other.size &&
            dcId == other.dcId &&
            fileName == other.fileName &&
            ((strippedThumb == null && other.strippedThumb == null) ||
                (strippedThumb != null && other.strippedThumb != null && strippedThumb.contentEquals(other.strippedThumb))) &&
            width == other.width &&
            height == other.height &&
            durationSec == other.durationSec &&
            thumbSizeType == other.thumbSizeType

    override fun hashCode(): Int {
        var r = id.hashCode()
        r = 31 * r + accessHash.hashCode()
        r = 31 * r + fileReference.contentHashCode()
        r = 31 * r + date
        r = 31 * r + mimeType.hashCode()
        r = 31 * r + size.hashCode()
        r = 31 * r + dcId
        r = 31 * r + (fileName?.hashCode() ?: 0)
        r = 31 * r + (strippedThumb?.contentHashCode() ?: 0)
        r = 31 * r + width
        r = 31 * r + height
        r = 31 * r + durationSec.hashCode()
        r = 31 * r + (thumbSizeType?.hashCode() ?: 0)
        return r
    }
}

data class TgMessageInfo(
    val id: Int,
    val channelId: Long? = null,
    val date: Int = 0,
    val text: String = "",
    val document: TgDocumentInfo? = null,
)

data class TgAuthExportedResult(
    val id: Long,
    val bytes: ByteArray,
) {
    companion object {
        fun decode(bytes: ByteArray): TgAuthExportedResult {
            val r = TlReader(bytes)
            val ctor = r.readInt()
            if (ctor != TL_AUTH_EXPORTED_AUTHORIZATION) {
                throw TlException.UnknownConstructor(ctor, "auth.ExportedAuthorization")
            }
            return TgAuthExportedResult(id = r.readLong(), bytes = r.readBytes())
        }
    }
}

data class TgDcOption(
    val id: Int,
    val ipAddress: String,
    val port: Int,
    val ipv6: Boolean,
    val mediaOnly: Boolean,
    val cdn: Boolean,
    val tcpoOnly: Boolean = false,
    val isStatic: Boolean = false,
    val thisPortOnly: Boolean = false,
    val secret: ByteArray? = null,
) {
    override fun equals(other: Any?): Boolean =
        other is TgDcOption &&
            id == other.id &&
            ipAddress == other.ipAddress &&
            port == other.port &&
            ipv6 == other.ipv6 &&
            mediaOnly == other.mediaOnly &&
            cdn == other.cdn &&
            tcpoOnly == other.tcpoOnly &&
            isStatic == other.isStatic &&
            thisPortOnly == other.thisPortOnly &&
            ((secret == null && other.secret == null) || (secret != null && other.secret != null && secret.contentEquals(other.secret)))

    override fun hashCode(): Int {
        var r = id
        r = 31 * r + ipAddress.hashCode()
        r = 31 * r + port
        r = 31 * r + ipv6.hashCode()
        r = 31 * r + mediaOnly.hashCode()
        r = 31 * r + cdn.hashCode()
        r = 31 * r + tcpoOnly.hashCode()
        r = 31 * r + isStatic.hashCode()
        r = 31 * r + thisPortOnly.hashCode()
        r = 31 * r + (secret?.contentHashCode() ?: 0)
        return r
    }
}

data class TgDcConfig(
    val testMode: Boolean,
    val thisDc: Int,
    val dcOptions: List<TgDcOption>,
) {
    companion object {
        fun decode(bytes: ByteArray): TgDcConfig {
            val r = TlReader(bytes)
            val ctor = r.readInt()
            if (ctor != TL_CONFIG) throw TlException.UnknownConstructor(ctor, "Config")
            r.readInt() // flags
            r.readInt() // date
            r.readInt() // expires
            val testMode = r.readBool()
            val thisDc = r.readInt()
            val options = r.readVector { dr ->
                val dcCtor = dr.readInt()
                if (dcCtor != TL_DC_OPTION) throw TlException.UnknownConstructor(dcCtor, "DcOption")
                val df = dr.readInt()
                val id = dr.readInt()
                val ip = dr.readString()
                val port = dr.readInt()
                val secret = if ((df and (1 shl 10)) != 0) dr.readBytes() else null
                TgDcOption(
                    id = id,
                    ipAddress = ip,
                    port = port,
                    ipv6 = (df and (1 shl 0)) != 0,
                    mediaOnly = (df and (1 shl 1)) != 0,
                    cdn = (df and (1 shl 3)) != 0,
                    tcpoOnly = (df and (1 shl 2)) != 0,
                    isStatic = (df and (1 shl 4)) != 0,
                    thisPortOnly = (df and (1 shl 5)) != 0,
                    secret = secret,
                )
            }
            return TgDcConfig(testMode = testMode, thisDc = thisDc, dcOptions = options)
        }
    }
}

object DriveTlDecoder {
    fun decodeChannelPrefix(bytes: ByteArray, startPos: Int): TgChannelInfo? {
        return runCatching {
            val r = TlReader(bytes, startPos, bytes.size - startPos)
            val ctor = r.readInt()
            if (ctor != TL_CHANNEL) return null
            val flags = r.readInt()
            r.readInt() // flags2
            val id = r.readLong()
            val accessHash = if ((flags and (1 shl 13)) != 0) r.readLong() else null
            val title = r.readString()
            val username = if ((flags and (1 shl 6)) != 0) r.readString() else null
            if (id <= 0L || id > 999_999_999_999_999L || title.isEmpty()) return null
            TgChannelInfo(
                channelId = id,
                accessHash = accessHash,
                title = title,
                username = username,
                isBroadcast = (flags and (1 shl 5)) != 0,
                isCreator = (flags and (1 shl 0)) != 0,
                isLeft = (flags and (1 shl 2)) != 0,
                isMegagroup = (flags and (1 shl 8)) != 0,
                isMin = (flags and (1 shl 12)) != 0,
            )
        }.getOrNull()
    }

    /**
     * Extracts created/referenced channel info from `updates`, `updatesCombined`, `messages.chats`,
     * or `messages.dialogs*`.
     */
    fun extractChannels(bytes: ByteArray): List<TgChannelInfo> {
        if (bytes.size < 4) return emptyList()
        val out = LinkedHashMap<Long, TgChannelInfo>()
        val target = intToLeBytes(TL_CHANNEL)
        // Scan 4-byte TL word boundaries inside Updates / messages.Chats / messages.Dialogs response.
        var idx = 4
        while (idx + 24 <= bytes.size) {
            if (matches(bytes, idx, target)) {
                val info = decodeChannelPrefix(bytes, idx)
                if (info != null) {
                    val prev = out[info.channelId]
                    // Prefer non-min entries or entries carrying a real access_hash.
                    if (prev == null || (prev.accessHash == null && info.accessHash != null) || (prev.isMin && !info.isMin)) {
                        out[info.channelId] = info
                    }
                }
            }
            idx += 4
        }
        return out.values.toList()
    }

    /**
     * Decodes a `messages.Dialogs` response (`dialogs`, `dialogsSlice`, or `dialogsNotModified`)
     * into discovered channels and pagination state for the next `messages.getDialogs` page.
     */
    fun decodeDialogsPage(bytes: ByteArray, limit: Int): TgDialogsPage {
        if (bytes.size < 4) {
            return TgDialogsPage(emptyList(), 0, null, false, 0, 0, null, false)
        }
        val r = TlReader(bytes)
        val ctor = r.readInt()
        if (ctor == TL_MESSAGES_DIALOGS_NOT_MODIFIED) {
            val count = if (r.remaining >= 4) r.readInt() else 0
            return TgDialogsPage(emptyList(), 0, count, false, 0, 0, null, false)
        }
        val isSlice = ctor == TL_MESSAGES_DIALOGS_SLICE
        val totalCount = if (isSlice && r.remaining >= 8) {
            r.readInt() // flags
            r.readInt() // count
        } else {
            null
        }
        val channels = extractChannels(bytes)
        val channelHashes = channels.mapNotNull { ch -> ch.accessHash?.let { ch.channelId to it } }.toMap()
        val userHashes = extractUserAccessHashes(bytes)
        val dialogs = extractDialogs(bytes)
        val messages = extractMessages(bytes)
        val messageDateByPeerAndId = HashMap<Pair<Long, Int>, Int>()
        val messageDateById = HashMap<Int, Int>()
        for (m in messages) {
            val key = (m.channelId ?: 0L) to m.id
            messageDateByPeerAndId[key] = m.date
            messageDateById.putIfAbsent(m.id, m.date)
        }

        // Choose the last dialog whose peer can be encoded as an InputPeer for pagination.
        var nextOffsetDate = 0
        var nextOffsetId = 0
        var nextOffsetPeer: InputPeer? = null
        for (d in dialogs.asReversed()) {
            val peer: InputPeer? = when (d.peerKind) {
                TgPeerKind.CHANNEL -> channelHashes[d.peerId]?.let { InputPeer.Channel(d.peerId, it) }
                TgPeerKind.CHAT -> InputPeer.Chat(d.peerId)
                TgPeerKind.USER -> userHashes[d.peerId]?.let { InputPeer.User(d.peerId, it) }
            }
            val msgDate = when (d.peerKind) {
                TgPeerKind.CHANNEL -> messageDateByPeerAndId[d.peerId to d.topMessage]
                else -> messageDateByPeerAndId[0L to d.topMessage]
            } ?: messageDateById[d.topMessage] ?: 0
            if (peer != null && d.topMessage > 0 && msgDate > 0) {
                nextOffsetPeer = peer
                nextOffsetId = d.topMessage
                nextOffsetDate = msgDate
                break
            }
        }
        val hasMore = isSlice &&
            dialogs.isNotEmpty() &&
            dialogs.size >= limit.coerceIn(1, 100) &&
            nextOffsetPeer != null &&
            nextOffsetId > 0 &&
            nextOffsetDate > 0
        return TgDialogsPage(
            channels = channels,
            dialogCount = dialogs.size,
            totalCount = totalCount,
            isSlice = isSlice,
            nextOffsetDate = nextOffsetDate,
            nextOffsetId = nextOffsetId,
            nextOffsetPeer = nextOffsetPeer,
            hasMore = hasMore,
        )
    }

    private fun extractDialogs(bytes: ByteArray): List<TgDialogRef> {
        val out = ArrayList<TgDialogRef>()
        val sig = intToLeBytes(TL_DIALOG)
        var idx = 4
        while (idx + 20 <= bytes.size) {
            if (matches(bytes, idx, sig)) {
                val parsed = runCatching {
                    val r = TlReader(bytes, idx, bytes.size - idx)
                    if (r.readInt() != TL_DIALOG) return@runCatching null
                    r.readInt() // flags
                    val peer = readPeerRef(r)
                    val topMessage = r.readInt()
                    if (peer.second <= 0L || topMessage < 0) return@runCatching null
                    TgDialogRef(peer.first, peer.second, topMessage)
                }.getOrNull()
                if (parsed != null && out.none { it.peerKind == parsed.peerKind && it.peerId == parsed.peerId }) {
                    out.add(parsed)
                }
            }
            idx += 4
        }
        return out
    }

    private fun extractUserAccessHashes(bytes: ByteArray): Map<Long, Long> {
        val out = HashMap<Long, Long>()
        val sig = intToLeBytes(TL_USER)
        var idx = 4
        while (idx + 28 <= bytes.size) {
            if (matches(bytes, idx, sig)) {
                runCatching {
                    val r = TlReader(bytes, idx, bytes.size - idx)
                    if (r.readInt() != TL_USER) return@runCatching
                    val flags = r.readInt()
                    r.readInt() // flags2
                    val id = r.readLong()
                    if (id <= 0L || id > 999_999_999_999_999L) return@runCatching
                    if ((flags and (1 shl 0)) != 0) {
                        val hash = r.readLong()
                        if (hash != 0L) out.putIfAbsent(id, hash)
                    }
                }
            }
            idx += 4
        }
        return out
    }

    fun decodeDocument(r: TlReader): TgDocumentInfo? {
        val ctor = r.readInt()
        if (ctor == TL_DOCUMENT_EMPTY) {
            r.readLong()
            return null
        }
        if (ctor != TL_DOCUMENT) return null
        val flags = r.readInt()
        val id = r.readLong()
        val accessHash = r.readLong()
        val fileRef = r.readBytes()
        val date = r.readInt()
        val mimeType = r.readString()
        val size = r.readLong()
        var strippedThumb: ByteArray? = null
        var bestThumbType: String? = null
        var bestThumbRank = Int.MAX_VALUE
        if ((flags and (1 shl 0)) != 0) {
            val count = r.readVectorCount()
            repeat(count) {
                val read = readPhotoSize(r)
                if (!read.ok) return null
                if (strippedThumb == null && read.bytes != null && read.bytes.isNotEmpty()) {
                    strippedThumb = read.bytes
                }
                val sizeType = read.sizeType
                if (sizeType != null && sizeType.isNotEmpty() && read.isFetchable) {
                    val rank = thumbSizePriority(sizeType)
                    if (rank < bestThumbRank) {
                        bestThumbRank = rank
                        bestThumbType = sizeType
                    }
                }
            }
        }
        if ((flags and (1 shl 1)) != 0) {
            val count = r.readVectorCount()
            repeat(count) { if (!skipVideoSize(r)) return null }
        }
        val dcId = r.readInt()
        var fileName: String? = null
        var width = 0
        var height = 0
        var durationSec = 0.0
        if (r.remaining >= 8) {
            runCatching {
                val attrCount = r.readVectorCount()
                for (i in 0 until attrCount) {
                    val attrCtor = r.readInt()
                    when (attrCtor) {
                        TL_DOC_ATTR_FILENAME -> {
                            val name = r.readString()
                            if (name.isNotBlank()) fileName = name
                        }
                        TL_DOC_ATTR_IMAGE_SIZE -> {
                            width = r.readInt()
                            height = r.readInt()
                        }
                        TL_DOC_ATTR_ANIMATED, TL_DOC_ATTR_HAS_STICKERS -> Unit
                        TL_DOC_ATTR_STICKER -> {
                            val sf = r.readInt()
                            r.readString() // alt
                            if (!skipInputStickerSet(r)) return@runCatching
                            if ((sf and (1 shl 0)) != 0) {
                                if (!skipMaskCoords(r)) return@runCatching
                            }
                        }
                        TL_DOC_ATTR_VIDEO -> {
                            val vf = r.readInt()
                            durationSec = r.readDouble() // duration
                            width = r.readInt() // w
                            height = r.readInt() // h
                            if ((vf and (1 shl 2)) != 0) r.readInt() // preload_prefix_size
                            if ((vf and (1 shl 4)) != 0) r.readDouble() // video_start_ts
                            if ((vf and (1 shl 5)) != 0) r.readString() // video_codec
                        }
                        TL_DOC_ATTR_AUDIO -> {
                            val af = r.readInt()
                            durationSec = r.readInt().toDouble() // duration
                            if ((af and (1 shl 0)) != 0) r.readString() // title
                            if ((af and (1 shl 1)) != 0) r.readString() // performer
                            if ((af and (1 shl 2)) != 0) r.readBytes() // waveform
                        }
                        TL_DOC_ATTR_CUSTOM_EMOJI -> {
                            r.readInt() // flags
                            r.readString() // alt
                            if (!skipInputStickerSet(r)) return@runCatching
                        }
                        else -> return@runCatching
                    }
                }
            }
        }
        return TgDocumentInfo(
            id = id,
            accessHash = accessHash,
            fileReference = fileRef,
            date = date,
            mimeType = mimeType,
            size = size,
            dcId = dcId,
            fileName = fileName,
            strippedThumb = strippedThumb,
            width = width,
            height = height,
            durationSec = durationSec,
            thumbSizeType = bestThumbType,
        )
    }

    fun extractDocuments(bytes: ByteArray): List<TgDocumentInfo> {
        if (bytes.size < 4) return emptyList()
        val out = ArrayList<TgDocumentInfo>()
        val docSig = intToLeBytes(TL_DOCUMENT)
        var idx = 0
        while (idx + 40 <= bytes.size) {
            if (matches(bytes, idx, docSig)) {
                val parsed = runCatching {
                    val r = TlReader(bytes, idx, bytes.size - idx)
                    decodeDocument(r)
                }.getOrNull()
                if (parsed != null && parsed.dcId in 1..5 && parsed.size >= 0L && out.none { it.id == parsed.id }) {
                    out.add(parsed)
                }
            }
            idx += 4
        }
        return out
    }

    fun extractMessageIdsFromUpdates(bytes: ByteArray): List<Int> {
        if (bytes.size < 4) return emptyList()
        val out = ArrayList<Int>()
        val msgIdSig = intToLeBytes(TL_UPDATE_MESSAGE_ID)
        var idx = 0
        while (idx + 16 <= bytes.size) {
            if (matches(bytes, idx, msgIdSig)) {
                val r = TlReader(bytes, idx + 4, 12)
                val id = r.readInt()
                if (id > 0 && id !in out) out.add(id)
            }
            idx += 4
        }
        return out
    }

    /**
     * Parses `messages.Messages` / `messages.channelMessages` / `messages.messagesSlice`
     * extracting `message#7600b9d3` entries (id, channelId, date, text, document).
     */
    fun extractMessages(bytes: ByteArray): List<TgMessageInfo> {
        if (bytes.size < 4) return emptyList()
        val out = ArrayList<TgMessageInfo>()
        val msgSig = intToLeBytes(TL_MESSAGE)
        var idx = 0
        while (idx + 28 <= bytes.size) {
            if (matches(bytes, idx, msgSig)) {
                val parsed = runCatching { decodeMessagePrefix(bytes, idx) }.getOrNull()
                if (parsed != null && parsed.id > 0 && out.none { it.id == parsed.id }) {
                    out.add(parsed)
                }
            }
            idx += 4
        }
        return out
    }

    private fun decodeMessagePrefix(bytes: ByteArray, startPos: Int): TgMessageInfo? {
        val r = TlReader(bytes, startPos, bytes.size - startPos)
        if (r.readInt() != TL_MESSAGE) return null
        val flags = r.readInt()
        val flags2 = r.readInt()
        val id = r.readInt()
        if ((flags and (1 shl 8)) != 0) skipPeer(r) // from_id
        if ((flags and (1 shl 29)) != 0) r.readInt() // from_boosts_applied
        if ((flags2 and (1 shl 12)) != 0) r.readString() // from_rank
        val channelId = readPeerChannelId(r)
        if ((flags and (1 shl 28)) != 0) skipPeer(r) // saved_peer_id
        if ((flags and (1 shl 2)) != 0) {
            if (!skipMessageFwdHeader(r)) return null
        }
        if ((flags and (1 shl 11)) != 0) r.readLong() // via_bot_id
        if ((flags2 and (1 shl 0)) != 0) r.readLong() // via_business_bot_id
        if ((flags2 and (1 shl 19)) != 0) skipPeer(r) // guestchat_via_from
        if ((flags and (1 shl 3)) != 0) {
            if (!skipMessageReplyHeader(r)) return null
        }
        val date = r.readInt()
        val text = r.readString()
        var doc: TgDocumentInfo? = null
        if ((flags and (1 shl 9)) != 0 && r.remaining >= 4) {
            val mediaCtor = r.readInt()
            if (mediaCtor == TL_MESSAGE_MEDIA_DOCUMENT) {
                val mFlags = r.readInt()
                if ((mFlags and (1 shl 0)) != 0) {
                    doc = decodeDocument(r)
                }
            }
        }
        val dateUnsigned = date.toLong() and 0xFFFFFFFFL
        if (dateUnsigned < 1_000_000_000L || dateUnsigned > 2_500_000_000L) return null
        return TgMessageInfo(id = id, channelId = channelId, date = date, text = text, document = doc)
    }

    private fun readPeerRef(r: TlReader): Pair<TgPeerKind, Long> = when (val ctor = r.readInt()) {
        TL_PEER_CHANNEL -> TgPeerKind.CHANNEL to r.readLong()
        TL_PEER_CHAT -> TgPeerKind.CHAT to r.readLong()
        TL_PEER_USER -> TgPeerKind.USER to r.readLong()
        else -> throw TlException.UnknownConstructor(ctor, "Peer")
    }

    private fun readPeerChannelId(r: TlReader): Long? {
        val (kind, id) = readPeerRef(r)
        return if (kind == TgPeerKind.CHANNEL) id else null
    }

    private fun skipPeer(r: TlReader) {
        readPeerRef(r)
    }

    private fun skipMessageFwdHeader(r: TlReader): Boolean {
        val ctor = r.readInt()
        if (ctor != TL_MESSAGE_FWD_HEADER) return false
        val f = r.readInt()
        if ((f and (1 shl 0)) != 0) skipPeer(r) // from_id
        if ((f and (1 shl 5)) != 0) r.readString() // from_name
        r.readInt() // date
        if ((f and (1 shl 2)) != 0) r.readInt() // channel_post
        if ((f and (1 shl 3)) != 0) r.readString() // post_author
        if ((f and (1 shl 4)) != 0) {
            skipPeer(r) // saved_from_peer
            r.readInt() // saved_from_msg_id
        }
        if ((f and (1 shl 8)) != 0) skipPeer(r) // saved_from_id
        if ((f and (1 shl 9)) != 0) r.readString() // saved_from_name
        if ((f and (1 shl 10)) != 0) r.readInt() // saved_date
        if ((f and (1 shl 6)) != 0) r.readString() // psa_type
        return true
    }

    private fun skipMessageReplyHeader(r: TlReader): Boolean {
        return when (r.readInt()) {
            TL_MESSAGE_REPLY_STORY_HEADER -> {
                skipPeer(r)
                r.readInt() // story_id
                true
            }
            TL_MESSAGE_REPLY_HEADER -> {
                val rf = r.readInt()
                if ((rf and (1 shl 4)) != 0) r.readInt() // reply_to_msg_id
                if ((rf and (1 shl 0)) != 0) skipPeer(r) // reply_to_peer_id
                if ((rf and (1 shl 5)) != 0) {
                    if (!skipMessageFwdHeader(r)) return false
                }
                if ((rf and (1 shl 8)) != 0) return false // reply_media (complex nested media)
                if ((rf and (1 shl 1)) != 0) r.readInt() // reply_to_top_id
                if ((rf and (1 shl 6)) != 0) r.readString() // quote_text
                if ((rf and (1 shl 7)) != 0) return false // quote_entities
                if ((rf and (1 shl 10)) != 0) r.readInt() // quote_offset
                if ((rf and (1 shl 11)) != 0) r.readInt() // todo_item_id
                if ((rf and (1 shl 12)) != 0) r.readBytes() // poll_option
                if ((rf and (1 shl 14)) != 0) return false // quote_rich
                true
            }
            else -> false
        }
    }

    private fun skipInputStickerSet(r: TlReader): Boolean = when (r.readInt()) {
        TL_INPUT_STICKER_SET_EMPTY,
        TL_INPUT_STICKER_SET_ANIMATED_EMOJI,
        TL_INPUT_STICKER_SET_ANIMATED_EMOJI_ANIMS,
        TL_INPUT_STICKER_SET_PREMIUM_GIFTS,
        TL_INPUT_STICKER_SET_EMOJI_GENERIC_ANIMS,
        TL_INPUT_STICKER_SET_EMOJI_DEFAULT_STATUSES,
        TL_INPUT_STICKER_SET_EMOJI_DEFAULT_TOPIC_ICONS,
        TL_INPUT_STICKER_SET_EMOJI_CHANNEL_DEFAULT_STATUSES,
        TL_INPUT_STICKER_SET_TON_GIFTS,
        -> true
        TL_INPUT_STICKER_SET_ID -> { r.readLong(); r.readLong(); true }
        TL_INPUT_STICKER_SET_SHORT_NAME, TL_INPUT_STICKER_SET_DICE -> { r.readString(); true }
        else -> false
    }

    private fun skipMaskCoords(r: TlReader): Boolean {
        if (r.readInt() != TL_MASK_COORDS) return false
        r.readInt()
        r.readDouble()
        r.readDouble()
        r.readDouble()
        return true
    }

    private fun TlReader.readVectorCount(): Int {
        val ctor = readInt()
        if (ctor != TL_VECTOR) throw TlException.UnknownConstructor(ctor, "Vector")
        val count = readInt()
        if (count < 0 || count > 256) throw TlException.LengthOutOfRange(count.toLong())
        return count
    }

    private data class PhotoSizeRead(
        val ok: Boolean,
        val sizeType: String? = null,
        val bytes: ByteArray? = null,
        val isFetchable: Boolean = false,
    )

    private fun thumbSizePriority(type: String): Int = when (type) {
        "m" -> 0 // 320px JPEG — sharp and tiny for gallery tiles
        "x" -> 1 // 800px
        "s" -> 2 // 100px
        "y" -> 3 // 1280px
        else -> 4
    }

    private fun readPhotoSize(r: TlReader): PhotoSizeRead = when (r.readInt()) {
        TL_PHOTO_SIZE_EMPTY -> {
            r.readString()
            PhotoSizeRead(ok = true)
        }
        TL_PHOTO_SIZE -> {
            val type = r.readString()
            r.readInt()
            r.readInt()
            r.readInt()
            PhotoSizeRead(ok = true, sizeType = type, isFetchable = true)
        }
        TL_PHOTO_CACHED_SIZE -> {
            val type = r.readString()
            r.readInt()
            r.readInt()
            val b = r.readBytes()
            PhotoSizeRead(ok = true, sizeType = type, bytes = b, isFetchable = false)
        }
        TL_PHOTO_STRIPPED_SIZE -> {
            r.readString()
            val b = r.readBytes()
            PhotoSizeRead(ok = true, bytes = b, isFetchable = false)
        }
        TL_PHOTO_SIZE_PROGRESSIVE -> {
            val type = r.readString()
            r.readInt()
            r.readInt()
            r.readVector { it.readInt() }
            PhotoSizeRead(ok = true, sizeType = type, isFetchable = true)
        }
        TL_PHOTO_PATH_SIZE -> {
            r.readString()
            r.readBytes()
            PhotoSizeRead(ok = true)
        }
        else -> PhotoSizeRead(ok = false)
    }

    private fun skipVideoSize(r: TlReader): Boolean = when (r.readInt()) {
        TL_VIDEO_SIZE -> {
            val vf = r.readInt()
            r.readString(); r.readInt(); r.readInt(); r.readInt()
            if ((vf and (1 shl 0)) != 0) r.readDouble()
            true
        }
        TL_VIDEO_SIZE_EMOJI_MARKUP -> {
            r.readLong()
            r.readVector { it.readInt() }
            true
        }
        TL_VIDEO_SIZE_STICKER_MARKUP -> {
            if (!skipInputStickerSet(r)) return false
            r.readLong()
            r.readVector { it.readInt() }
            true
        }
        else -> false
    }

    private fun intToLeBytes(v: Int): ByteArray = byteArrayOf(
        (v and 0xFF).toByte(),
        ((v ushr 8) and 0xFF).toByte(),
        ((v ushr 16) and 0xFF).toByte(),
        ((v ushr 24) and 0xFF).toByte(),
    )

    private fun matches(buf: ByteArray, offset: Int, pattern: ByteArray): Boolean =
        buf[offset] == pattern[0] &&
            buf[offset + 1] == pattern[1] &&
            buf[offset + 2] == pattern[2] &&
            buf[offset + 3] == pattern[3]
}
