/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.tl

/**
 * Tambahan TL khusus Stage 4 (media chat) mengikuti schema ter-bundle
 * `schemas/telegram.tl` layer 237 apa adanya. Semua constructor ID di bawah
 * diverifikasi dari file skema tersebut; serializer mengikuti pola
 * writer-based Stage 2/3 (`ChatTlFunctions`) dan decoder defensif.
 *
 * Cakupan: inputFile/inputMedia/sendMedia/sendMultiMedia untuk unggahan
 * dan pengiriman ulang nol-byte, atribut dokumen (filename/imageSize/
 * animated/sticker/video/audio incl. voice+waveform), hash CDN, stiker/GIF,
 * dan registrasi perangkat push (WebPush token_type=10).
 */

// ---- Constructor constants (prefix TL_S4_ agar nol tabrakan dengan Stage 1–3) ----

const val TL_S4_INPUT_MEDIA_UPLOADED_PHOTO: Int = 0x7d8375da
const val TL_S4_INPUT_MEDIA_PHOTO: Int = 0xe3af4434L.toInt()
const val TL_S4_INPUT_PHOTO: Int = 0x3bb3b94a
const val TL_S4_INPUT_DOCUMENT: Int = 0x1abfb575L.toInt()
const val TL_S4_INPUT_SINGLE_MEDIA: Int = 0x1cc6e91fL.toInt()
const val TL_S4_DOC_ATTR_IMAGE_SIZE: Int = 0x6c37c15c
const val TL_S4_DOC_ATTR_ANIMATED: Int = 0x11b58939
const val TL_S4_DOC_ATTR_STICKER: Int = 0x6319d612L.toInt()
const val TL_S4_DOC_ATTR_VIDEO: Int = 0x43c57c48
const val TL_S4_DOC_ATTR_AUDIO: Int = 0x9852f9c6L.toInt()
const val TL_S4_DOC_ATTR_HAS_STICKERS: Int = 0x9801d2f7L.toInt()
const val TL_S4_MESSAGES_SEND_MULTI_MEDIA: Int = 0x1bf89d74L.toInt()
const val TL_S4_UPLOAD_GET_CDN_FILE_HASHES: Int = 0x91dc3f31L.toInt()
const val TL_S4_MESSAGES_GET_ALL_STICKERS: Int = 0xb8a0a1a8L.toInt()
const val TL_S4_MESSAGES_GET_STICKER_SET: Int = 0xc8a0ec74L.toInt()
const val TL_S4_MESSAGES_GET_SAVED_GIFS: Int = 0x5cf09635L.toInt()
const val TL_S4_MESSAGES_SAVE_GIF: Int = 0x327a30cb
const val TL_S4_ACCOUNT_REGISTER_DEVICE: Int = 0xec86017aL.toInt()
const val TL_S4_ACCOUNT_UNREGISTER_DEVICE: Int = 0x6a0d3206
const val TL_S4_MESSAGES_ALL_STICKERS: Int = 0xcdbbcebbL.toInt()
const val TL_S4_MESSAGES_ALL_STICKERS_NOT_MODIFIED: Int = 0xe86602c3L.toInt()
const val TL_S4_MESSAGES_SAVED_GIFS: Int = 0x84a02a0dL.toInt()
const val TL_S4_MESSAGES_SAVED_GIFS_NOT_MODIFIED: Int = 0xe8025ca2L.toInt()
const val TL_S4_MESSAGES_STICKER_SET_RESULT: Int = 0x6e153f16
const val TL_S4_STICKER_SET: Int = 0x2dd14edc
const val TL_S4_INPUT_STICKER_SET_ID: Int = 0x9de7a269L.toInt()
const val TL_S4_INPUT_STICKER_SET_SHORT_NAME: Int = 0x861cc8a0L.toInt()
const val TL_S4_STICKER_PACK: Int = 0x12b299d4

/** Token type `account.registerDevice` (fakta protokol layer 237). */
const val TL_PUSH_TOKEN_TYPE_FCM: Int = 2
const val TL_PUSH_TOKEN_TYPE_SIMPLE: Int = 4
const val TL_PUSH_TOKEN_TYPE_WEB_PUSH: Int = 10

private fun tlBuild(block: (TlWriter) -> Unit): ByteArray {
    val w = TlWriter(256)
    block(w)
    return w.toByteArray()
}

// ---- InputFile ----

sealed interface ChatInputFile : TlObject {
    data class Small(val id: Long, val parts: Int, val name: String, val md5Checksum: String) : ChatInputFile {
        override val constructorId: Int = TL_INPUT_FILE

        override fun serialize(writer: TlWriter) {
            writer.writeInt(TL_INPUT_FILE)
            writer.writeLong(id)
            writer.writeInt(parts)
            writer.writeString(name)
            writer.writeString(md5Checksum)
        }
    }

    data class Big(val id: Long, val parts: Int, val name: String) : ChatInputFile {
        override val constructorId: Int = TL_INPUT_FILE_BIG

        override fun serialize(writer: TlWriter) {
            writer.writeInt(TL_INPUT_FILE_BIG)
            writer.writeLong(id)
            writer.writeInt(parts)
            writer.writeString(name)
        }
    }
}

// ---- DocumentAttribute builders (hasil: byte TL siap tulis) ----

object ChatDocAttrs {

    fun filename(name: String): ByteArray = tlBuild { w ->
        w.writeInt(TL_DOC_ATTR_FILENAME)
        w.writeString(name)
    }

    fun imageSize(width: Int, height: Int): ByteArray = tlBuild { w ->
        w.writeInt(TL_S4_DOC_ATTR_IMAGE_SIZE)
        w.writeInt(width)
        w.writeInt(height)
    }

    fun animated(): ByteArray = tlBuild { w -> w.writeInt(TL_S4_DOC_ATTR_ANIMATED) }

    fun video(
        durationSec: Double,
        width: Int,
        height: Int,
        roundMessage: Boolean = false,
        supportsStreaming: Boolean = true,
        nosound: Boolean = false,
        codec: String? = null,
    ): ByteArray = tlBuild { w ->
        var flags = 0
        if (roundMessage) flags = flags or (1 shl 0)
        if (supportsStreaming) flags = flags or (1 shl 1)
        if (nosound) flags = flags or (1 shl 3)
        if (!codec.isNullOrBlank()) flags = flags or (1 shl 5)
        w.writeInt(TL_S4_DOC_ATTR_VIDEO)
        w.writeInt(flags)
        w.writeDouble(durationSec.coerceAtLeast(0.0))
        w.writeInt(width)
        w.writeInt(height)
        if (!codec.isNullOrBlank()) w.writeString(codec)
    }

    fun audio(
        durationSec: Int,
        title: String? = null,
        performer: String? = null,
        voice: Boolean = false,
        waveform: ByteArray? = null,
    ): ByteArray = tlBuild { w ->
        var flags = 0
        if (!title.isNullOrBlank()) flags = flags or (1 shl 0)
        if (!performer.isNullOrBlank()) flags = flags or (1 shl 1)
        if (waveform != null && waveform.isNotEmpty()) flags = flags or (1 shl 2)
        if (voice) flags = flags or (1 shl 10)
        w.writeInt(TL_S4_DOC_ATTR_AUDIO)
        w.writeInt(flags)
        w.writeInt(durationSec.coerceAtLeast(0))
        if (!title.isNullOrBlank()) w.writeString(title)
        if (!performer.isNullOrBlank()) w.writeString(performer)
        if (waveform != null && waveform.isNotEmpty()) w.writeBytes(waveform)
    }
}

// ---- InputMedia ----

sealed interface ChatInputMedia : TlObject {

    data class UploadedPhoto(
        val file: ChatInputFile,
        val spoiler: Boolean = false,
        val stickers: List<ByteArray> = emptyList(),
        val ttlSeconds: Int? = null,
    ) : ChatInputMedia {
        override val constructorId: Int = TL_S4_INPUT_MEDIA_UPLOADED_PHOTO

        override fun serialize(writer: TlWriter) {
            var flags = 0
            if (stickers.isNotEmpty()) flags = flags or 1
            if (ttlSeconds != null) flags = flags or (1 shl 1)
            if (spoiler) flags = flags or (1 shl 2)
            writer.writeInt(TL_S4_INPUT_MEDIA_UPLOADED_PHOTO)
            writer.writeInt(flags)
            file.serialize(writer)
            if (stickers.isNotEmpty()) writer.writeVector(stickers) { w, b -> w.writeRaw(b) }
            ttlSeconds?.let { writer.writeInt(it) }
        }
    }

    data class ExistingPhoto(
        val id: Long,
        val accessHash: Long,
        val fileReference: ByteArray,
        val spoiler: Boolean = false,
        val ttlSeconds: Int? = null,
    ) : ChatInputMedia {
        override val constructorId: Int = TL_S4_INPUT_MEDIA_PHOTO

        override fun serialize(writer: TlWriter) {
            var flags = 0
            if (ttlSeconds != null) flags = flags or 1
            if (spoiler) flags = flags or (1 shl 1)
            writer.writeInt(TL_S4_INPUT_MEDIA_PHOTO)
            writer.writeInt(flags)
            writer.writeInt(TL_S4_INPUT_PHOTO)
            writer.writeLong(id)
            writer.writeLong(accessHash)
            writer.writeBytes(fileReference)
            ttlSeconds?.let { writer.writeInt(it) }
        }

        override fun equals(other: Any?): Boolean =
            other is ExistingPhoto && id == other.id && accessHash == other.accessHash &&
                fileReference.contentEquals(other.fileReference) && spoiler == other.spoiler && ttlSeconds == other.ttlSeconds

        override fun hashCode(): Int {
            var r = id.hashCode()
            r = 31 * r + accessHash.hashCode()
            r = 31 * r + fileReference.contentHashCode()
            r = 31 * r + spoiler.hashCode()
            r = 31 * r + (ttlSeconds ?: 0)
            return r
        }
    }

    data class UploadedDocument(
        val file: ChatInputFile,
        val mimeType: String,
        val attributes: List<ByteArray> = emptyList(),
        val thumb: ChatInputFile? = null,
        val forceFile: Boolean = false,
        val spoiler: Boolean = false,
        val nosoundVideo: Boolean = false,
        val ttlSeconds: Int? = null,
        val stickers: List<ByteArray> = emptyList(),
    ) : ChatInputMedia {
        override val constructorId: Int = TL_INPUT_MEDIA_UPLOADED_DOCUMENT

        override fun serialize(writer: TlWriter) {
            var flags = 0
            if (stickers.isNotEmpty()) flags = flags or 1
            if (ttlSeconds != null) flags = flags or (1 shl 1)
            if (thumb != null) flags = flags or (1 shl 2)
            if (nosoundVideo) flags = flags or (1 shl 3)
            if (forceFile) flags = flags or (1 shl 4)
            if (spoiler) flags = flags or (1 shl 5)
            writer.writeInt(TL_INPUT_MEDIA_UPLOADED_DOCUMENT)
            writer.writeInt(flags)
            file.serialize(writer)
            thumb?.serialize(writer)
            writer.writeString(mimeType)
            writer.writeVector(attributes) { w, b -> w.writeRaw(b) }
            if (stickers.isNotEmpty()) writer.writeVector(stickers) { w, b -> w.writeRaw(b) }
            ttlSeconds?.let { writer.writeInt(it) }
        }
    }

    data class ExistingDocument(
        val id: Long,
        val accessHash: Long,
        val fileReference: ByteArray,
        val spoiler: Boolean = false,
        val ttlSeconds: Int? = null,
    ) : ChatInputMedia {
        override val constructorId: Int = TL_INPUT_MEDIA_DOCUMENT

        override fun serialize(writer: TlWriter) {
            var flags = 0
            if (ttlSeconds != null) flags = flags or 1
            if (spoiler) flags = flags or (1 shl 2)
            writer.writeInt(TL_INPUT_MEDIA_DOCUMENT)
            writer.writeInt(flags)
            writer.writeInt(TL_S4_INPUT_DOCUMENT)
            writer.writeLong(id)
            writer.writeLong(accessHash)
            writer.writeBytes(fileReference)
            ttlSeconds?.let { writer.writeInt(it) }
        }

        override fun equals(other: Any?): Boolean =
            other is ExistingDocument && id == other.id && accessHash == other.accessHash &&
                fileReference.contentEquals(other.fileReference) && spoiler == other.spoiler && ttlSeconds == other.ttlSeconds

        override fun hashCode(): Int {
            var r = id.hashCode()
            r = 31 * r + accessHash.hashCode()
            r = 31 * r + fileReference.contentHashCode()
            r = 31 * r + spoiler.hashCode()
            r = 31 * r + (ttlSeconds ?: 0)
            return r
        }
    }
}

/** Satu item album untuk `messages.sendMultiMedia`. Caption hanya di item pertama. */
data class ChatSingleMedia(
    val media: ChatInputMedia,
    val randomId: Long,
    val message: String = "",
    val entities: List<ChatEntityInfo> = emptyList(),
) {
    fun serialize(writer: TlWriter) {
        var flags = 0
        if (entities.isNotEmpty()) flags = flags or 1
        writer.writeInt(TL_S4_INPUT_SINGLE_MEDIA)
        writer.writeInt(flags)
        media.serialize(writer)
        writer.writeLong(randomId)
        writer.writeString(message)
        if (entities.isNotEmpty()) writer.writeRaw(ChatTlFunctions.serializeEntities(entities, message.length))
    }
}

// ---- Serializers Stage 4 ----

object ChatMediaFunctions {

    fun messagesSendMedia(
        peer: InputPeer,
        media: ChatInputMedia,
        randomId: Long,
        caption: String = "",
        entities: List<ChatEntityInfo> = emptyList(),
        replyToMsgId: Int = 0,
        topMsgId: Int = 0,
        silent: Boolean = false,
        clearDraft: Boolean = false,
    ): TlFunction<ByteArray> = RawTlFunction(TL_MESSAGES_SEND_MEDIA) { w ->
        var flags = 0
        if (replyToMsgId > 0 || topMsgId > 0) flags = flags or 1
        if (entities.isNotEmpty()) flags = flags or (1 shl 3)
        if (silent) flags = flags or (1 shl 5)
        if (clearDraft) flags = flags or (1 shl 7)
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
        media.serialize(w)
        w.writeString(caption)
        w.writeLong(randomId)
        if (entities.isNotEmpty()) w.writeRaw(ChatTlFunctions.serializeEntities(entities, caption.length))
    }

    fun messagesSendMultiMedia(
        peer: InputPeer,
        items: List<ChatSingleMedia>,
        replyToMsgId: Int = 0,
        topMsgId: Int = 0,
        silent: Boolean = false,
        clearDraft: Boolean = false,
    ): TlFunction<ByteArray> = RawTlFunction(TL_S4_MESSAGES_SEND_MULTI_MEDIA) { w ->
        var flags = 0
        if (replyToMsgId > 0 || topMsgId > 0) flags = flags or 1
        if (silent) flags = flags or (1 shl 5)
        if (clearDraft) flags = flags or (1 shl 7)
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
        w.writeVector(items) { wr, item -> item.serialize(wr) }
    }

    fun uploadGetCdnFileHashes(fileToken: ByteArray, offset: Long): TlFunction<List<TgFileHash>> =
        object : TlFunction<List<TgFileHash>> {
            override val constructorId: Int = TL_S4_UPLOAD_GET_CDN_FILE_HASHES
            override val responseDecoder: TlDecoder<List<TgFileHash>> =
                TlDecoder { r -> r.readVector { TgFileHash.decode(it) } }

            override fun serialize(writer: TlWriter) {
                writer.writeInt(constructorId)
                writer.writeBytes(fileToken)
                writer.writeLong(offset)
            }
        }

    fun uploadGetFilePhoto(
        location: ChatPhotoFileLocation,
        offset: Long,
        limit: Int,
        precise: Boolean = false,
        cdnSupported: Boolean = false,
    ): TlFunction<UploadFileResult> = object : TlFunction<UploadFileResult> {
        override val constructorId: Int = TL_UPLOAD_GET_FILE
        override val responseDecoder: TlDecoder<UploadFileResult> = TlDecoder { r ->
            when (val id = r.readInt()) {
                TL_UPLOAD_FILE -> {
                    val fileType = r.readInt()
                    val mtime = r.readInt()
                    val bytes = r.readBytes()
                    UploadFileResult.Data(fileType, mtime, bytes)
                }
                TL_UPLOAD_FILE_CDN_REDIRECT -> {
                    val dcId = r.readInt()
                    val fileToken = r.readBytes()
                    val encryptionKey = r.readBytes()
                    val encryptionIv = r.readBytes()
                    val fileHashes = r.readVector { TgFileHash.decode(it) }
                    UploadFileResult.CdnRedirect(dcId, fileToken, encryptionKey, encryptionIv, fileHashes)
                }
                else -> throw TlException.UnknownConstructor(id, "upload.File")
            }
        }

        override fun serialize(writer: TlWriter) {
            writer.writeInt(constructorId)
            writer.writeInt((if (precise) 1 else 0) or (if (cdnSupported) 1 shl 1 else 0))
            location.serialize(writer)
            writer.writeLong(offset)
            writer.writeInt(limit)
        }
    }

    fun messagesGetAllStickers(hash: Long): TlFunction<ByteArray> =
        RawTlFunction(TL_S4_MESSAGES_GET_ALL_STICKERS) { w -> w.writeLong(hash) }

    fun messagesGetStickerSet(stickerSet: ByteArray, hash: Int): TlFunction<ByteArray> =
        RawTlFunction(TL_S4_MESSAGES_GET_STICKER_SET) { w ->
            w.writeRaw(stickerSet)
            w.writeInt(hash)
        }

    fun messagesGetSavedGifs(hash: Long): TlFunction<ByteArray> =
        RawTlFunction(TL_S4_MESSAGES_GET_SAVED_GIFS) { w -> w.writeLong(hash) }

    fun messagesSaveGif(inputDocument: ByteArray, unsave: Boolean): TlFunction<ByteArray> =
        RawTlFunction(TL_S4_MESSAGES_SAVE_GIF) { w ->
            w.writeRaw(inputDocument)
            w.writeBool(unsave)
        }

    fun accountRegisterDevice(
        tokenType: Int,
        token: String,
        secret: ByteArray = ByteArray(0),
        noMuted: Boolean = false,
        appSandbox: Boolean = false,
        otherUids: List<Long> = emptyList(),
    ): TlFunction<Boolean> = object : TlFunction<Boolean> {
        override val constructorId: Int = TL_S4_ACCOUNT_REGISTER_DEVICE
        override val responseDecoder: TlDecoder<Boolean> = TlDecoder { it.readBool() }

        override fun serialize(writer: TlWriter) {
            writer.writeInt(constructorId)
            writer.writeInt(if (noMuted) 1 else 0)
            writer.writeInt(tokenType)
            writer.writeString(token)
            writer.writeBool(appSandbox)
            writer.writeBytes(secret)
            writer.writeVector(otherUids) { w, id -> w.writeLong(id) }
        }
    }

    fun accountUnregisterDevice(
        tokenType: Int,
        token: String,
        otherUids: List<Long> = emptyList(),
    ): TlFunction<Boolean> = object : TlFunction<Boolean> {
        override val constructorId: Int = TL_S4_ACCOUNT_UNREGISTER_DEVICE
        override val responseDecoder: TlDecoder<Boolean> = TlDecoder { it.readBool() }

        override fun serialize(writer: TlWriter) {
            writer.writeInt(constructorId)
            writer.writeInt(tokenType)
            writer.writeString(token)
            writer.writeVector(otherUids) { w, id -> w.writeLong(id) }
        }
    }
}

const val TL_S4_INPUT_PHOTO_FILE_LOCATION: Int = 0x40181ffe

/** `inputPhotoFileLocation#40181ffe` untuk `upload.getFile` foto. */
data class ChatPhotoFileLocation(
    val id: Long,
    val accessHash: Long,
    val fileReference: ByteArray,
    val thumbSize: String = "",
) : TlObject {
    override val constructorId: Int get() = TL_S4_INPUT_PHOTO_FILE_LOCATION

    override fun serialize(writer: TlWriter) {
        writer.writeInt(TL_S4_INPUT_PHOTO_FILE_LOCATION)
        writer.writeLong(id)
        writer.writeLong(accessHash)
        writer.writeBytes(fileReference)
        writer.writeString(thumbSize)
    }

    override fun equals(other: Any?): Boolean =
        other is ChatPhotoFileLocation && id == other.id && accessHash == other.accessHash &&
            fileReference.contentEquals(other.fileReference) && thumbSize == other.thumbSize

    override fun hashCode(): Int {
        var r = id.hashCode()
        r = 31 * r + accessHash.hashCode()
        r = 31 * r + fileReference.contentHashCode()
        r = 31 * r + thumbSize.hashCode()
        return r
    }
}

// ---- InputStickerSet builders ----

object ChatInputStickerSets {
    fun byId(id: Long, accessHash: Long): ByteArray = tlBuild { w ->
        w.writeInt(TL_S4_INPUT_STICKER_SET_ID)
        w.writeLong(id)
        w.writeLong(accessHash)
    }

    fun byShortName(shortName: String): ByteArray = tlBuild { w ->
        w.writeInt(TL_S4_INPUT_STICKER_SET_SHORT_NAME)
        w.writeString(shortName)
    }

    /** `inputDocument` TL siap untuk `messages.saveGif` / pengiriman ulang dokumen. */
    fun inputDocument(id: Long, accessHash: Long, fileReference: ByteArray): ByteArray = tlBuild { w ->
        w.writeInt(TL_S4_INPUT_DOCUMENT)
        w.writeLong(id)
        w.writeLong(accessHash)
        w.writeBytes(fileReference)
    }
}

// ---- Hasil decode stiker/GIF ----

data class ChatStickerSetInfo(
    val id: Long,
    val accessHash: Long,
    val title: String,
    val shortName: String,
    val count: Int,
    val hash: Int,
    val official: Boolean = false,
    val masks: Boolean = false,
    val emojis: Boolean = false,
    val thumbDcId: Int = 0,
    val thumbVersion: Int = 0,
    val thumbDocumentId: Long = 0L,
) {
    companion object {
        fun decode(r: TlReader): ChatStickerSetInfo? {
            val ctor = r.readInt()
            if (ctor != TL_S4_STICKER_SET) return null
            val flags = r.readInt()
            if ((flags and (1 shl 0)) != 0) r.readInt() // installed_date
            val id = r.readLong()
            val accessHash = r.readLong()
            val title = r.readString()
            val shortName = r.readString()
            if ((flags and (1 shl 4)) != 0) {
                val count = r.readVectorCountS4()
                repeat(count) { if (!skipPhotoSizeS4(r)) return null }
                r.readInt() // thumb_dc_id
                r.readInt() // thumb_version
            }
            val thumbDocumentId = if ((flags and (1 shl 8)) != 0) r.readLong() else 0L
            val docCount = r.readInt()
            val hash = r.readInt()
            return ChatStickerSetInfo(
                id = id,
                accessHash = accessHash,
                title = title,
                shortName = shortName,
                count = docCount,
                hash = hash,
                official = (flags and (1 shl 2)) != 0,
                masks = (flags and (1 shl 3)) != 0,
                emojis = (flags and (1 shl 7)) != 0,
                thumbDocumentId = thumbDocumentId,
            )
        }
    }
}

private fun TlReader.readVectorCountS4(): Int {
    val ctor = readInt()
    if (ctor != TL_VECTOR) throw TlException.UnknownConstructor(ctor, "Vector")
    val count = readInt()
    if (count < 0 || count > 4096) throw TlException.LengthOutOfRange(count.toLong())
    return count
}

private fun skipPhotoSizeS4(r: TlReader): Boolean = when (r.readInt()) {
    0x0e17e23c -> { r.readString(); true } // photoSizeEmpty
    0x75c78e60 -> { r.readString(); r.readInt(); r.readInt(); r.readInt(); true } // photoSize
    0x021e1ad6 -> { r.readString(); r.readInt(); r.readInt(); r.readBytes(); true } // photoCachedSize
    0xe0b0bc2eL.toInt() -> { r.readString(); r.readBytes(); true } // photoSizeStripped (tl: photoStrippedSize)
    0xfa3efb95L.toInt() -> { r.readString(); r.readVector { it.readInt() }; true } // photoSizeProgressive
    0xd8214d41L.toInt() -> { r.readString(); r.readBytes(); true } // photoPathSize
    else -> false
}

data class ChatAllStickersDecoded(
    val sets: List<ChatStickerSetInfo> = emptyList(),
    val hash: Long = 0L,
    val notModified: Boolean = false,
) {
    companion object {
        fun decode(bytes: ByteArray): ChatAllStickersDecoded {
            val r = TlReader(bytes)
            return when (val ctor = r.readInt()) {
                TL_S4_MESSAGES_ALL_STICKERS_NOT_MODIFIED -> ChatAllStickersDecoded(notModified = true)
                TL_S4_MESSAGES_ALL_STICKERS -> {
                    val hash = r.readLong()
                    val count = r.readVectorCountS4()
                    val sets = ArrayList<ChatStickerSetInfo>(count)
                    repeat(count) {
                        ChatStickerSetInfo.decode(r)?.let { sets.add(it) }
                    }
                    ChatAllStickersDecoded(sets = sets, hash = hash)
                }
                else -> throw TlException.UnknownConstructor(ctor, "messages.AllStickers")
            }
        }
    }
}

data class ChatSavedGifsDecoded(
    val documents: List<TgDocumentInfo> = emptyList(),
    val hash: Long = 0L,
    val notModified: Boolean = false,
) {
    companion object {
        fun decode(bytes: ByteArray): ChatSavedGifsDecoded {
            val r = TlReader(bytes)
            return when (val ctor = r.readInt()) {
                TL_S4_MESSAGES_SAVED_GIFS_NOT_MODIFIED -> ChatSavedGifsDecoded(notModified = true)
                TL_S4_MESSAGES_SAVED_GIFS -> {
                    val hash = r.readLong()
                    val count = r.readVectorCountS4()
                    val docs = ArrayList<TgDocumentInfo>(count)
                    repeat(count) {
                        DriveTlDecoder.decodeDocument(r)?.let { docs.add(it) }
                    }
                    ChatSavedGifsDecoded(documents = docs, hash = hash)
                }
                else -> throw TlException.UnknownConstructor(ctor, "messages.SavedGifs")
            }
        }
    }
}

data class ChatStickerSetResult(
    val set: ChatStickerSetInfo,
    val documents: List<TgDocumentInfo> = emptyList(),
) {
    companion object {
        fun decode(bytes: ByteArray): ChatStickerSetResult {
            val r = TlReader(bytes)
            val ctor = r.readInt()
            if (ctor != TL_S4_MESSAGES_STICKER_SET_RESULT) {
                throw TlException.UnknownConstructor(ctor, "messages.StickerSet")
            }
            val set = ChatStickerSetInfo.decode(r)
                ?: throw TlException.UnknownConstructor(0, "stickerSet")
            // packs: Vector<StickerPack> (emoticon + document ids)
            run {
                val count = r.readVectorCountS4()
                repeat(count) {
                    val packCtor = r.readInt()
                    if (packCtor != TL_S4_STICKER_PACK) throw TlException.UnknownConstructor(packCtor, "stickerPack")
                    r.readString() // emoticon
                    val idCount = r.readVectorCountS4()
                    repeat(idCount) { r.readLong() }
                }
            }
            // keywords: Vector<StickerKeyword> emoticon:string keywords:Vector<string>
            run {
                val count = r.readVectorCountS4()
                repeat(count) {
                    r.readString()
                    val kwCount = r.readVectorCountS4()
                    repeat(kwCount) { r.readString() }
                }
            }
            val docs = ArrayList<TgDocumentInfo>()
            val docCount = r.readVectorCountS4()
            repeat(docCount) {
                DriveTlDecoder.decodeDocument(r)?.let { docs.add(it) }
            }
            return ChatStickerSetResult(set = set, documents = docs)
        }
    }
}

// ---- Atribut dokumen lengkap untuk bubble media (voice/waveform/dll.) ----

data class ChatDocumentAttrs(
    val fileName: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    val durationSec: Double = 0.0,
    val voice: Boolean = false,
    val waveform: ByteArray? = null,
    val audioTitle: String? = null,
    val audioPerformer: String? = null,
    val animated: Boolean = false,
    val sticker: Boolean = false,
    val stickerAlt: String? = null,
    val roundMessage: Boolean = false,
    val videoNosound: Boolean = false,
    val videoCodec: String? = null,
) {
    override fun equals(other: Any?): Boolean =
        other is ChatDocumentAttrs && fileName == other.fileName && width == other.width && height == other.height &&
            durationSec == other.durationSec && voice == other.voice &&
            ((waveform == null && other.waveform == null) ||
                (waveform != null && other.waveform != null && waveform.contentEquals(other.waveform))) &&
            audioTitle == other.audioTitle && audioPerformer == other.audioPerformer &&
            animated == other.animated && sticker == other.sticker && stickerAlt == other.stickerAlt &&
            roundMessage == other.roundMessage && videoNosound == other.videoNosound && videoCodec == other.videoCodec

    override fun hashCode(): Int {
        var r = fileName?.hashCode() ?: 0
        r = 31 * r + width
        r = 31 * r + height
        r = 31 * r + durationSec.hashCode()
        r = 31 * r + voice.hashCode()
        r = 31 * r + (waveform?.contentHashCode() ?: 0)
        r = 31 * r + (audioTitle?.hashCode() ?: 0)
        r = 31 * r + (audioPerformer?.hashCode() ?: 0)
        r = 31 * r + animated.hashCode()
        r = 31 * r + sticker.hashCode()
        r = 31 * r + (stickerAlt?.hashCode() ?: 0)
        r = 31 * r + roundMessage.hashCode()
        r = 31 * r + videoNosound.hashCode()
        r = 31 * r + (videoCodec?.hashCode() ?: 0)
        return r
    }

    companion object {
        /**
         * Parse ulang satu `document` TL penuh dan tangkap SEMUA atribut Stage 4.
         * `TgDocumentInfo` lama hanya menyimpan subset (filename/dim/durasi) —
         * parser ini mandiri agar jalur Drive tidak berubah sama sekali.
         * Mengembalikan null bila struktur tidak dikenal (defensif per item).
         */
        fun parse(documentBytes: ByteArray): ChatDocumentAttrs? = runCatching {
            val r = TlReader(documentBytes)
            val ctor = r.readInt()
            if (ctor == TL_DOCUMENT_EMPTY) {
                r.readLong()
                return null
            }
            if (ctor != TL_DOCUMENT) return null
            val flags = r.readInt()
            r.readLong() // id
            r.readLong() // access_hash
            r.readBytes() // file_reference
            r.readInt() // date
            r.readString() // mime_type
            r.readLong() // size
            if ((flags and (1 shl 0)) != 0) {
                val count = r.readVectorCountS4()
                repeat(count) { if (!skipPhotoSizeS4(r)) return null }
            }
            if ((flags and (1 shl 1)) != 0) {
                val count = r.readVectorCountS4()
                repeat(count) { if (!skipVideoSizeS4(r)) return null }
            }
            r.readInt() // dc_id
            if (r.remaining < 8) return ChatDocumentAttrs()
            var fileName: String? = null
            var width = 0
            var height = 0
            var durationSec = 0.0
            var voice = false
            var waveform: ByteArray? = null
            var audioTitle: String? = null
            var audioPerformer: String? = null
            var animated = false
            var sticker = false
            var stickerAlt: String? = null
            var roundMessage = false
            var videoNosound = false
            var videoCodec: String? = null
            val attrCount = r.readVectorCountS4()
            for (i in 0 until attrCount) {
                when (r.readInt()) {
                    TL_DOC_ATTR_FILENAME -> {
                        val name = r.readString()
                        if (name.isNotBlank()) fileName = name
                    }
                    TL_S4_DOC_ATTR_IMAGE_SIZE -> {
                        width = r.readInt()
                        height = r.readInt()
                    }
                    TL_S4_DOC_ATTR_ANIMATED -> animated = true
                    TL_S4_DOC_ATTR_HAS_STICKERS -> Unit
                    TL_S4_DOC_ATTR_STICKER -> {
                        val sf = r.readInt()
                        sticker = true
                        stickerAlt = r.readString()
                        if (!skipInputStickerSetS4(r)) return null
                        if ((sf and (1 shl 0)) != 0) {
                            if (!skipMaskCoordsS4(r)) return null
                        }
                    }
                    TL_S4_DOC_ATTR_VIDEO -> {
                        val vf = r.readInt()
                        durationSec = r.readDouble()
                        width = r.readInt()
                        height = r.readInt()
                        if ((vf and (1 shl 2)) != 0) r.readInt()
                        if ((vf and (1 shl 4)) != 0) r.readDouble()
                        if ((vf and (1 shl 5)) != 0) {
                            val codec = r.readString()
                            if (codec.isNotBlank()) videoCodec = codec
                        }
                        roundMessage = (vf and (1 shl 0)) != 0
                        videoNosound = (vf and (1 shl 3)) != 0
                    }
                    TL_S4_DOC_ATTR_AUDIO -> {
                        val af = r.readInt()
                        durationSec = r.readInt().toDouble()
                        if ((af and (1 shl 0)) != 0) audioTitle = r.readString()
                        if ((af and (1 shl 1)) != 0) audioPerformer = r.readString()
                        if ((af and (1 shl 2)) != 0) waveform = r.readBytes()
                        voice = (af and (1 shl 10)) != 0
                    }
                    else -> return null
                }
            }
            ChatDocumentAttrs(
                fileName = fileName,
                width = width,
                height = height,
                durationSec = durationSec,
                voice = voice,
                waveform = waveform,
                audioTitle = audioTitle,
                audioPerformer = audioPerformer,
                animated = animated,
                sticker = sticker,
                stickerAlt = stickerAlt,
                roundMessage = roundMessage,
                videoNosound = videoNosound,
                videoCodec = videoCodec,
            )
        }.getOrNull()

    }
}

private fun skipVideoSizeS4(r: TlReader): Boolean = when (r.readInt()) {
    0xde33b094L.toInt() -> { // videoSize
        val f = r.readInt()
        r.readString(); r.readInt(); r.readInt(); r.readInt()
        if ((f and 1) != 0) r.readDouble()
        true
    }
    0xf85c413cL.toInt() -> { // videoSizeEmojiMarkup
        r.readLong()
        val count = r.readVectorCountS4()
        repeat(count) { r.readInt() }
        true
    }
    0x0da082fe -> { // videoSizeStickerMarkup: stickerset, sticker_id, background_colors
        if (!skipInputStickerSetS4(r)) return false
        r.readLong()
        val count = r.readVectorCountS4()
        repeat(count) { r.readInt() }
        true
    }
    else -> false
}

private fun skipInputStickerSetS4(r: TlReader): Boolean = when (r.readInt()) {
    0xffb62b95L.toInt(), // inputStickerSetEmpty
    0x028703c8, // inputStickerSetAnimatedEmoji
    0x0cde3739, // inputStickerSetAnimatedEmojiAnimations
    0xc88b3b02L.toInt(), // inputStickerSetPremiumGifts
    0x04c4d4ce, // inputStickerSetEmojiGenericAnimations
    0x29d0f5ee, // inputStickerSetEmojiDefaultStatuses
    0x44c1f8e9, // inputStickerSetEmojiDefaultTopicIcons
    0x49748553, // inputStickerSetEmojiChannelDefaultStatuses
    0x1cf671a0, // inputStickerSetTonGifts
    -> true
    TL_S4_INPUT_STICKER_SET_ID -> { r.readLong(); r.readLong(); true }
    TL_S4_INPUT_STICKER_SET_SHORT_NAME, 0xe67f520eL.toInt() -> { r.readString(); true }
    else -> false
}

private fun skipMaskCoordsS4(r: TlReader): Boolean {
    if (r.readInt() != 0xaed6dbb2L.toInt()) return false // maskCoords#aed6dbb2
    r.readInt()
    r.readDouble()
    r.readDouble()
    r.readDouble()
    return true
}
