/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.tl

/**
 * Kumpulan ID konstruktor dan builder RPC Telegram API (auth, upload, channels, messages, users) termasuk pembungkus invokeWithLayer + initConnection dan tipe InputPeer/ChatAdminRights.
 */

const val TL_INVOKE_WITH_LAYER: Int = 0xda9b0d0dL.toInt()
const val TL_INIT_CONNECTION: Int = 0xc1cd5ea9L.toInt()
const val TL_HELP_GET_CONFIG: Int = 0xc4f9186bL.toInt()
const val TL_HELP_GET_NEAREST_DC: Int = 0x1fb33026
const val TL_HELP_GET_APP_CONFIG: Int = 0x61e3f854
const val TL_AUTH_SEND_CODE: Int = 0xa677244fL.toInt()
const val TL_AUTH_SIGN_IN: Int = 0x8d52a951L.toInt()
const val TL_AUTH_CHECK_PASSWORD: Int = 0xd18b4d16L.toInt()
const val TL_AUTH_EXPORT_LOGIN_TOKEN: Int = 0xb7e085feL.toInt()
const val TL_AUTH_IMPORT_BOT_AUTH: Int = 0x67a3ff2c
const val TL_AUTH_EXPORT_AUTH: Int = 0xe5bfffcdL.toInt()
const val TL_AUTH_IMPORT_AUTH: Int = 0xa57a7dadL.toInt()
const val TL_AUTH_LOG_OUT: Int = 0x3e72ba19
const val TL_ACCOUNT_GET_PASSWORD: Int = 0x548a30f5
const val TL_CODE_SETTINGS: Int = 0xad253d78L.toInt()
const val TL_INPUT_CHECK_PASSWORD_EMPTY: Int = 0x9880f658L.toInt()
const val TL_INPUT_CHECK_PASSWORD_SRP: Int = 0xd27ff082L.toInt()
const val TL_INPUT_PEER_EMPTY: Int = 0x7f3b18ea
const val TL_INPUT_PEER_SELF: Int = 0x7da07ec9
const val TL_INPUT_PEER_CHAT: Int = 0x35a95cb9
const val TL_INPUT_PEER_USER: Int = 0xdde8a54cL.toInt()
const val TL_INPUT_PEER_CHANNEL: Int = 0x27bcbbfc
const val TL_INPUT_CHANNEL: Int = 0xf35aec28L.toInt()
const val TL_INPUT_USER: Int = 0xf21158c6L.toInt()
const val TL_INPUT_MESSAGE_ID: Int = 0xa676a322L.toInt()
const val TL_INPUT_FILE: Int = 0xf52ff27fL.toInt()
const val TL_INPUT_FILE_BIG: Int = 0xfa4f0bb5L.toInt()
const val TL_INPUT_MEDIA_UPLOADED_DOCUMENT: Int = 0x037c9330
const val TL_INPUT_MEDIA_DOCUMENT: Int = 0xa8763ab5L.toInt()
const val TL_INPUT_DOC_FILE_LOCATION: Int = 0xbad07584L.toInt()
const val TL_DOC_ATTR_FILENAME: Int = 0x15590068
const val TL_UPLOAD_SAVE_FILE_PART: Int = 0xb304a621L.toInt()
const val TL_UPLOAD_SAVE_BIG_FILE_PART: Int = 0xde7b673dL.toInt()
const val TL_UPLOAD_GET_FILE: Int = 0xbe5335beL.toInt()
const val TL_UPLOAD_GET_FILE_HASHES: Int = 0x9156982aL.toInt()
const val TL_UPLOAD_FILE: Int = 0x096a18d5
const val TL_UPLOAD_FILE_CDN_REDIRECT: Int = 0xf18cda44L.toInt()
const val TL_CHANNELS_CREATE_CHANNEL: Int = 0x91006707L.toInt()
const val TL_CHANNELS_EDIT_ADMIN: Int = 0x9a98ad68L.toInt()
const val TL_CHANNELS_GET_CHANNELS: Int = 0x0a7f6bbb
const val TL_CHANNELS_GET_PARTICIPANTS: Int = 0x77ced9d0
const val TL_CHANNELS_GET_PARTICIPANT: Int = 0xa0ab6cc6L.toInt()
const val TL_CHANNELS_GET_MESSAGES: Int = 0xad8c9a23L.toInt()
const val TL_CHANNELS_DELETE_MESSAGES: Int = 0x84c1fd4eL.toInt()
const val TL_CHANNELS_INVITE_TO_CHANNEL: Int = 0xc9e33d54L.toInt()
const val TL_CHANNELS_GET_ADMINED_PUBLIC_CHANNELS: Int = 0xf8b036afL.toInt()
const val TL_CHANNEL_PARTICIPANTS_ADMINS: Int = 0xb4608969L.toInt()
const val TL_CHAT_ADMIN_RIGHTS: Int = 0x5fb224d5
const val TL_MESSAGES_GET_DIALOGS: Int = 0xa0f4cb4fL.toInt()
const val TL_MESSAGES_GET_HISTORY: Int = 0x4423e6c5
const val TL_MESSAGES_SEND_MEDIA: Int = 0x0330e77f
const val TL_MESSAGES_FORWARD_MESSAGES: Int = 0x13704a7c
const val TL_MESSAGES_DELETE_MESSAGES: Int = 0xe58e95d2L.toInt()
const val TL_AUTH_SENT_CODE: Int = 0x5e002502
const val TL_AUTH_AUTHORIZATION: Int = 0x2ea2c0d4
const val TL_AUTH_LOGIN_TOKEN: Int = 0x629f1980
const val TL_ACCOUNT_PASSWORD: Int = 0x957b50fbL.toInt()
const val TL_UPDATE_MESSAGE_ID: Int = 0x4e90bfd6
const val TL_UPDATE_NEW_CHANNEL_MESSAGE: Int = 0x62ba04d9
const val TL_HELP_APP_CONFIG: Int = 0xdd18782eL.toInt()
const val TL_HELP_APP_CONFIG_NOT_MODIFIED: Int = 0x7cde641d
const val TL_JSON_NULL: Int = 0x3f6d7b68
const val TL_JSON_BOOL: Int = 0xc7345e6aL.toInt()
const val TL_JSON_NUMBER: Int = 0x2be0dfa4
const val TL_JSON_STRING: Int = 0xb71e767aL.toInt()
const val TL_JSON_ARRAY: Int = 0xf7444763L.toInt()
const val TL_JSON_OBJECT: Int = 0x99c1d49dL.toInt()
const val TL_JSON_OBJECT_VALUE: Int = 0xc0de1bd9L.toInt()
const val TL_UPDATES_GET_CHANNEL_DIFFERENCE: Int = 0x03173d78
const val TL_CHANNEL_MESSAGES_FILTER_EMPTY: Int = 0x94d42ee7L.toInt()
const val TL_UPDATES_CHANNEL_DIFFERENCE_EMPTY: Int = 0x3e11affb
const val TL_UPDATES_CHANNEL_DIFFERENCE: Int = 0xd29de13dL.toInt()
const val TL_UPDATES_CHANNEL_DIFFERENCE_TOO_LONG: Int = 0x15b37781

class RawTlFunction(
    override val constructorId: Int,
    private val serializeBody: (TlWriter) -> Unit,
) : TlFunction<ByteArray> {
    override val responseDecoder: TlDecoder<ByteArray> = TlDecoder { it.readRemainingBytes() }
    override fun serialize(writer: TlWriter) {
        writer.writeInt(constructorId)
        serializeBody(writer)
    }
}

class InvokeWithLayer<R>(
    val layer: Int = TL_LAYER,
    val query: TlFunction<R>,
) : TlFunction<R> {
    override val constructorId: Int = TL_INVOKE_WITH_LAYER
    override val responseDecoder: TlDecoder<R> get() = query.responseDecoder
    override fun serialize(writer: TlWriter) {
        writer.writeInt(constructorId)
        writer.writeInt(layer)
        query.serialize(writer)
    }
}

class InitConnection<R>(
    val apiId: Int,
    val deviceModel: String,
    val systemVersion: String,
    val appVersion: String,
    val systemLangCode: String,
    val langPack: String,
    val langCode: String,
    val query: TlFunction<R>,
) : TlFunction<R> {
    override val constructorId: Int = TL_INIT_CONNECTION
    override val responseDecoder: TlDecoder<R> get() = query.responseDecoder
    override fun serialize(writer: TlWriter) {
        writer.writeInt(constructorId)
        writer.writeInt(0)
        writer.writeInt(apiId)
        writer.writeString(deviceModel)
        writer.writeString(systemVersion)
        writer.writeString(appVersion)
        writer.writeString(systemLangCode)
        writer.writeString(langPack)
        writer.writeString(langCode)
        query.serialize(writer)
    }
}

sealed interface InputPeer : TlObject {
    data object Empty : InputPeer {
        override val constructorId: Int = TL_INPUT_PEER_EMPTY
        override fun serialize(writer: TlWriter) = writer.writeInt(constructorId)
    }

    data object Self : InputPeer {
        override val constructorId: Int = TL_INPUT_PEER_SELF
        override fun serialize(writer: TlWriter) = writer.writeInt(constructorId)
    }

    data class Chat(val chatId: Long) : InputPeer {
        override val constructorId: Int = TL_INPUT_PEER_CHAT
        override fun serialize(writer: TlWriter) {
            writer.writeInt(constructorId)
            writer.writeLong(chatId)
        }
    }

    data class User(val userId: Long, val accessHash: Long) : InputPeer {
        override val constructorId: Int = TL_INPUT_PEER_USER
        override fun serialize(writer: TlWriter) {
            writer.writeInt(constructorId)
            writer.writeLong(userId)
            writer.writeLong(accessHash)
        }
    }

    data class Channel(val channelId: Long, val accessHash: Long) : InputPeer {
        override val constructorId: Int = TL_INPUT_PEER_CHANNEL
        override fun serialize(writer: TlWriter) {
            writer.writeInt(constructorId)
            writer.writeLong(channelId)
            writer.writeLong(accessHash)
        }
    }
}

data class InputChannel(val channelId: Long, val accessHash: Long) : TlObject {
    override val constructorId: Int = TL_INPUT_CHANNEL
    override fun serialize(writer: TlWriter) {
        writer.writeInt(constructorId)
        writer.writeLong(channelId)
        writer.writeLong(accessHash)
    }
}

data class InputUser(val userId: Long, val accessHash: Long) : TlObject {
    override val constructorId: Int = TL_INPUT_USER
    override fun serialize(writer: TlWriter) {
        writer.writeInt(constructorId)
        writer.writeLong(userId)
        writer.writeLong(accessHash)
    }
}

data class ChatAdminRights(
    val changeInfo: Boolean = false,
    val postMessages: Boolean = false,
    val editMessages: Boolean = false,
    val deleteMessages: Boolean = false,
    val banUsers: Boolean = false,
    val inviteUsers: Boolean = false,
    val pinMessages: Boolean = false,
    val addAdmins: Boolean = false,
    val anonymous: Boolean = false,
    val manageCall: Boolean = false,
    val other: Boolean = false,
) : TlObject {
    override val constructorId: Int = TL_CHAT_ADMIN_RIGHTS

    fun computeFlags(): Int {
        var f = 0
        if (changeInfo) f = f or (1 shl 0)
        if (postMessages) f = f or (1 shl 1)
        if (editMessages) f = f or (1 shl 2)
        if (deleteMessages) f = f or (1 shl 3)
        if (banUsers) f = f or (1 shl 4)
        if (inviteUsers) f = f or (1 shl 5)
        if (pinMessages) f = f or (1 shl 7)
        if (addAdmins) f = f or (1 shl 9)
        if (anonymous) f = f or (1 shl 10)
        if (manageCall) f = f or (1 shl 11)
        if (other) f = f or (1 shl 12)
        return f
    }

    override fun serialize(writer: TlWriter) {
        writer.writeInt(constructorId)
        writer.writeInt(computeFlags())
    }

    companion object {
        fun minimalStorageBot(): ChatAdminRights = ChatAdminRights(
            postMessages = true,
            editMessages = true,
            deleteMessages = true,
        )

        fun revoked(): ChatAdminRights = ChatAdminRights()
    }
}

data class InputDocumentFileLocation(
    val id: Long,
    val accessHash: Long,
    val fileReference: ByteArray,
    val thumbSize: String = "",
) : TlObject {
    override val constructorId: Int = TL_INPUT_DOC_FILE_LOCATION
    override fun serialize(writer: TlWriter) {
        writer.writeInt(constructorId)
        writer.writeLong(id)
        writer.writeLong(accessHash)
        writer.writeBytes(fileReference)
        writer.writeString(thumbSize)
    }

    override fun equals(other: Any?): Boolean =
        other is InputDocumentFileLocation &&
            id == other.id &&
            accessHash == other.accessHash &&
            fileReference.contentEquals(other.fileReference) &&
            thumbSize == other.thumbSize

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + accessHash.hashCode()
        result = 31 * result + fileReference.contentHashCode()
        result = 31 * result + thumbSize.hashCode()
        return result
    }
}

object ApiFunctions {
    fun helpGetConfig(): TlFunction<ByteArray> = RawTlFunction(TL_HELP_GET_CONFIG) {}

    fun helpGetAppConfig(hash: Int = 0): TlFunction<ByteArray> = RawTlFunction(TL_HELP_GET_APP_CONFIG) {
        it.writeInt(hash)
    }

    fun authSendCode(phone: String, apiId: Int, apiHash: String): TlFunction<ByteArray> =
        RawTlFunction(TL_AUTH_SEND_CODE) { w ->
            w.writeString(phone)
            w.writeInt(apiId)
            w.writeString(apiHash)
            w.writeInt(TL_CODE_SETTINGS)
            w.writeInt(0)
        }

    fun authResendCode(phone: String, phoneCodeHash: String, reason: String? = null): TlFunction<ByteArray> =
        RawTlFunction(TL_AUTH_RESEND_CODE) { w ->
            val flags = if (reason != null) 1 else 0
            w.writeInt(flags)
            w.writeString(phone)
            w.writeString(phoneCodeHash)
            if (reason != null) w.writeString(reason)
        }

    fun authSignIn(phone: String, phoneCodeHash: String, code: String): TlFunction<ByteArray> =
        RawTlFunction(TL_AUTH_SIGN_IN) { w ->
            w.writeInt(1)
            w.writeString(phone)
            w.writeString(phoneCodeHash)
            w.writeString(code)
        }

    fun authCheckPassword(srpId: Long, a: ByteArray, m1: ByteArray): TlFunction<ByteArray> =
        RawTlFunction(TL_AUTH_CHECK_PASSWORD) { w ->
            w.writeInt(TL_INPUT_CHECK_PASSWORD_SRP)
            w.writeLong(srpId)
            w.writeBytes(a)
            w.writeBytes(m1)
        }

    fun authExportLoginToken(apiId: Int, apiHash: String, exceptIds: List<Long> = emptyList()): TlFunction<ByteArray> =
        RawTlFunction(TL_AUTH_EXPORT_LOGIN_TOKEN) { w ->
            w.writeInt(apiId)
            w.writeString(apiHash)
            w.writeVector(exceptIds) { wr, id -> wr.writeLong(id) }
        }

    fun authImportLoginToken(token: ByteArray): TlFunction<ByteArray> =
        RawTlFunction(TL_AUTH_IMPORT_LOGIN_TOKEN) { w ->
            w.writeBytes(token)
        }

    fun authImportBotAuthorization(apiId: Int, apiHash: String, botToken: String): TlFunction<ByteArray> =
        RawTlFunction(TL_AUTH_IMPORT_BOT_AUTH) { w ->
            w.writeInt(0)
            w.writeInt(apiId)
            w.writeString(apiHash)
            w.writeString(botToken)
        }

    fun authExportAuthorization(dcId: Int): TlFunction<ByteArray> = RawTlFunction(TL_AUTH_EXPORT_AUTH) {
        it.writeInt(dcId)
    }

    fun authImportAuthorization(id: Long, bytes: ByteArray): TlFunction<ByteArray> =
        RawTlFunction(TL_AUTH_IMPORT_AUTH) { w ->
            w.writeLong(id)
            w.writeBytes(bytes)
        }

    fun authLogOut(): TlFunction<ByteArray> = RawTlFunction(TL_AUTH_LOG_OUT) {}

    fun accountGetPassword(): TlFunction<ByteArray> = RawTlFunction(TL_ACCOUNT_GET_PASSWORD) {}

    fun uploadSaveFilePart(fileId: Long, filePart: Int, bytes: ByteArray): TlFunction<Boolean> =
        object : TlFunction<Boolean> {
            override val constructorId: Int = TL_UPLOAD_SAVE_FILE_PART
            override val responseDecoder: TlDecoder<Boolean> = TlDecoder { it.readBool() }
            override fun serialize(writer: TlWriter) {
                writer.writeInt(constructorId)
                writer.writeLong(fileId)
                writer.writeInt(filePart)
                writer.writeBytes(bytes)
            }
        }

    fun uploadSaveBigFilePart(
        fileId: Long,
        filePart: Int,
        fileTotalParts: Int,
        bytes: ByteArray,
    ): TlFunction<Boolean> = object : TlFunction<Boolean> {
        override val constructorId: Int = TL_UPLOAD_SAVE_BIG_FILE_PART
        override val responseDecoder: TlDecoder<Boolean> = TlDecoder { it.readBool() }
        override fun serialize(writer: TlWriter) {
            writer.writeInt(constructorId)
            writer.writeLong(fileId)
            writer.writeInt(filePart)
            writer.writeInt(fileTotalParts)
            writer.writeBytes(bytes)
        }
    }

    fun uploadGetFile(
        location: InputDocumentFileLocation,
        offset: Long,
        limit: Int,
        precise: Boolean = false,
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
                    UploadFileResult.CdnRedirect(dcId)
                }
                else -> throw TlException.UnknownConstructor(id, "upload.File")
            }
        }

        override fun serialize(writer: TlWriter) {
            writer.writeInt(constructorId)
            writer.writeInt(if (precise) 1 else 0)
            location.serialize(writer)
            writer.writeLong(offset)
            writer.writeInt(limit)
        }
    }

    fun channelsCreateChannel(title: String, about: String): TlFunction<ByteArray> =
        RawTlFunction(TL_CHANNELS_CREATE_CHANNEL) { w ->
            w.writeInt(1)
            w.writeString(title)
            w.writeString(about)
        }

    fun channelsEditAdmin(
        channel: InputChannel,
        user: InputUser,
        rights: ChatAdminRights,
        rank: String = "",
    ): TlFunction<ByteArray> = RawTlFunction(TL_CHANNELS_EDIT_ADMIN) { w ->
        channel.serialize(w)
        user.serialize(w)
        rights.serialize(w)
        w.writeString(rank)
    }

    fun channelsGetMessages(channel: InputChannel, messageIds: List<Int>): TlFunction<ByteArray> =
        RawTlFunction(TL_CHANNELS_GET_MESSAGES) { w ->
            channel.serialize(w)
            w.writeVector(messageIds) { wr, id ->
                wr.writeInt(TL_INPUT_MESSAGE_ID)
                wr.writeInt(id)
            }
        }

    fun channelsDeleteMessages(channel: InputChannel, messageIds: List<Int>): TlFunction<ByteArray> =
        RawTlFunction(TL_CHANNELS_DELETE_MESSAGES) { w ->
            channel.serialize(w)
            w.writeVector(messageIds) { wr, id -> wr.writeInt(id) }
        }

    fun channelsGetParticipantsAdmins(channel: InputChannel, offset: Int = 0, limit: Int = 100): TlFunction<ByteArray> =
        RawTlFunction(TL_CHANNELS_GET_PARTICIPANTS) { w ->
            channel.serialize(w)
            w.writeInt(TL_CHANNEL_PARTICIPANTS_ADMINS)
            w.writeInt(offset)
            w.writeInt(limit)
            w.writeLong(0L)
        }

    fun messagesSendUploadedDocument(
        peer: InputPeer,
        fileId: Long,
        parts: Int,
        storedName: String,
        mimeType: String,
        isBig: Boolean,
        randomId: Long,
        caption: String = "",
        md5Checksum: String = "",
        thumbFileId: Long? = null,
        thumbParts: Int = 1,
        thumbName: String = "thumb.jpg",
        thumbMd5: String = "",
        imageWidth: Int = 0,
        imageHeight: Int = 0,
        videoDurationSec: Double = 0.0,
        isVideo: Boolean = false,
    ): TlFunction<ByteArray> = RawTlFunction(TL_MESSAGES_SEND_MEDIA) { w ->
        w.writeInt(0)
        peer.serialize(w)
        w.writeInt(TL_INPUT_MEDIA_UPLOADED_DOCUMENT)
        var docFlags = 1 shl 4 // force_file (keeps exact uploaded bytes without server re-encoding)
        if (thumbFileId != null) docFlags = docFlags or (1 shl 2) // thumb
        w.writeInt(docFlags)
        if (isBig) {
            w.writeInt(TL_INPUT_FILE_BIG)
            w.writeLong(fileId)
            w.writeInt(parts)
            w.writeString(storedName)
        } else {
            w.writeInt(TL_INPUT_FILE)
            w.writeLong(fileId)
            w.writeInt(parts)
            w.writeString(storedName)
            w.writeString(md5Checksum)
        }
        if (thumbFileId != null) {
            w.writeInt(TL_INPUT_FILE)
            w.writeLong(thumbFileId)
            w.writeInt(thumbParts.coerceAtLeast(1))
            w.writeString(thumbName)
            w.writeString(thumbMd5)
        }
        w.writeString(mimeType)
        val attrKinds = mutableListOf("filename")
        if (isVideo && imageWidth > 0 && imageHeight > 0) {
            attrKinds.add("video")
        } else if (imageWidth > 0 && imageHeight > 0) {
            attrKinds.add("image")
        }
        w.writeVector(attrKinds) { wr, kind ->
            when (kind) {
                "filename" -> {
                    wr.writeInt(TL_DOC_ATTR_FILENAME)
                    wr.writeString(storedName)
                }
                "image" -> {
                    wr.writeInt(0x6c37c15c) // documentAttributeImageSize
                    wr.writeInt(imageWidth)
                    wr.writeInt(imageHeight)
                }
                "video" -> {
                    wr.writeInt(0x43c57c48) // documentAttributeVideo
                    wr.writeInt(1 shl 1) // supports_streaming
                    wr.writeDouble(videoDurationSec.coerceAtLeast(0.0))
                    wr.writeInt(imageWidth)
                    wr.writeInt(imageHeight)
                }
            }
        }
        w.writeString(caption)
        w.writeLong(randomId)
    }

    fun messagesForwardMessages(
        fromPeer: InputPeer,
        ids: List<Int>,
        randomIds: List<Long>,
        toPeer: InputPeer,
        dropAuthor: Boolean = true,
    ): TlFunction<ByteArray> = RawTlFunction(TL_MESSAGES_FORWARD_MESSAGES) { w ->
        w.writeInt(if (dropAuthor) (1 shl 11) else 0)
        fromPeer.serialize(w)
        w.writeVector(ids) { wr, id -> wr.writeInt(id) }
        w.writeVector(randomIds) { wr, id -> wr.writeLong(id) }
        toPeer.serialize(w)
    }

    fun messagesGetDialogs(
        folderId: Int? = null,
        excludePinned: Boolean = false,
        offsetDate: Int = 0,
        offsetId: Int = 0,
        offsetPeer: InputPeer = InputPeer.Empty,
        limit: Int = 100,
        hash: Long = 0L,
    ): TlFunction<ByteArray> = RawTlFunction(TL_MESSAGES_GET_DIALOGS) { w ->
        var flags = 0
        if (excludePinned) flags = flags or (1 shl 0)
        if (folderId != null) flags = flags or (1 shl 1)
        w.writeInt(flags)
        if (folderId != null) w.writeInt(folderId)
        w.writeInt(offsetDate)
        w.writeInt(offsetId)
        offsetPeer.serialize(w)
        w.writeInt(limit.coerceIn(1, 100))
        w.writeLong(hash)
    }

    fun channelsGetAdminedPublicChannels(
        byLocation: Boolean = false,
        checkLimit: Boolean = false,
        forPersonal: Boolean = false,
    ): TlFunction<ByteArray> = RawTlFunction(TL_CHANNELS_GET_ADMINED_PUBLIC_CHANNELS) { w ->
        var flags = 0
        if (byLocation) flags = flags or (1 shl 0)
        if (checkLimit) flags = flags or (1 shl 1)
        if (forPersonal) flags = flags or (1 shl 2)
        w.writeInt(flags)
    }

    fun messagesGetHistory(
        peer: InputPeer,
        offsetId: Int = 0,
        limit: Int = 100,
    ): TlFunction<ByteArray> = RawTlFunction(TL_MESSAGES_GET_HISTORY) { w ->
        peer.serialize(w)
        w.writeInt(offsetId)
        w.writeInt(0)
        w.writeInt(0)
        w.writeInt(limit)
        w.writeInt(0)
        w.writeInt(0)
        w.writeLong(0L)
    }

    fun channelsGetChannels(channels: List<InputChannel>): TlFunction<ByteArray> =
        RawTlFunction(TL_CHANNELS_GET_CHANNELS) { w ->
            w.writeVector(channels) { wr, ch -> ch.serialize(wr) }
        }

    fun channelsInviteToChannel(channel: InputChannel, users: List<InputUser>): TlFunction<ByteArray> =
        RawTlFunction(TL_CHANNELS_INVITE_TO_CHANNEL) { w ->
            channel.serialize(w)
            w.writeVector(users) { wr, u -> u.serialize(wr) }
        }

    fun messagesDeleteMessages(ids: List<Int>, revoke: Boolean = true): TlFunction<ByteArray> =
        RawTlFunction(TL_MESSAGES_DELETE_MESSAGES) { w ->
            w.writeInt(if (revoke) 1 else 0)
            w.writeVector(ids) { wr, id -> wr.writeInt(id) }
        }

    fun updatesGetChannelDifference(
        channel: InputChannel,
        pts: Int,
        limit: Int = 100,
        force: Boolean = false,
    ): TlFunction<ByteArray> = RawTlFunction(TL_UPDATES_GET_CHANNEL_DIFFERENCE) { w ->
        w.writeInt(if (force) 1 else 0)
        channel.serialize(w)
        w.writeInt(TL_CHANNEL_MESSAGES_FILTER_EMPTY)
        w.writeInt(pts.coerceAtLeast(1))
        w.writeInt(limit.coerceIn(1, 100_000))
    }

    fun usersGetSelf(): TlFunction<ByteArray> =
        RawTlFunction(TL_USERS_GET_USERS) { w ->
            w.writeVector(listOf(Unit)) { wr, _ -> wr.writeInt(TL_INPUT_USER_SELF) }
        }
}

sealed interface UploadFileResult {
    class Data(val fileTypeId: Int, val mtime: Int, val bytes: ByteArray) : UploadFileResult
    class CdnRedirect(val dcId: Int) : UploadFileResult
}

sealed interface TlJsonValue {
    data object Null : TlJsonValue
    data class BoolVal(val value: Boolean) : TlJsonValue
    data class NumberVal(val value: Double) : TlJsonValue
    data class StringVal(val value: String) : TlJsonValue
    data class ArrayVal(val items: List<TlJsonValue>) : TlJsonValue
    data class ObjectVal(val entries: Map<String, TlJsonValue>) : TlJsonValue

    companion object {
        private const val MAX_DEPTH = 16

        fun decode(reader: TlReader, depth: Int = 0): TlJsonValue {
            if (depth > MAX_DEPTH) throw TlException.LengthOutOfRange(depth.toLong())
            return when (val ctor = reader.readInt()) {
                TL_JSON_NULL -> Null
                TL_JSON_BOOL -> BoolVal(reader.readBool())
                TL_JSON_NUMBER -> NumberVal(reader.readDouble())
                TL_JSON_STRING -> StringVal(reader.readString())
                TL_JSON_ARRAY -> ArrayVal(reader.readVector { decode(it, depth + 1) })
                TL_JSON_OBJECT -> {
                    val pairs = reader.readVector { r ->
                        val pairCtor = r.readInt()
                        if (pairCtor != TL_JSON_OBJECT_VALUE) {
                            throw TlException.UnknownConstructor(pairCtor, "JSONObjectValue")
                        }
                        val key = r.readString()
                        val value = decode(r, depth + 1)
                        key to value
                    }
                    val map = LinkedHashMap<String, TlJsonValue>(pairs.size)
                    for ((k, v) in pairs) map[k] = v
                    ObjectVal(map)
                }
                else -> throw TlException.UnknownConstructor(ctor, "JSONValue")
            }
        }
    }
}

sealed interface TgAppConfigResult {
    data object NotModified : TgAppConfigResult
    data class Config(
        val hash: Int,
        val entries: Map<String, TlJsonValue>,
    ) : TgAppConfigResult {
        fun intOrNull(key: String): Int? = when (val v = entries[key]) {
            is TlJsonValue.NumberVal -> v.value.toInt().takeIf { it > 0 }
            else -> null
        }

        val uploadMaxFilePartsDefault: Int
            get() = intOrNull("upload_max_fileparts_default") ?: 4000

        val uploadMaxFilePartsPremium: Int
            get() = intOrNull("upload_max_fileparts_premium") ?: 8000
    }

    companion object {
        fun decode(bytes: ByteArray): TgAppConfigResult = decode(TlReader(bytes))

        fun decode(reader: TlReader): TgAppConfigResult = when (val ctor = reader.readInt()) {
            TL_HELP_APP_CONFIG_NOT_MODIFIED -> NotModified
            TL_HELP_APP_CONFIG -> {
                val hash = reader.readInt()
                val json = TlJsonValue.decode(reader)
                val map = (json as? TlJsonValue.ObjectVal)?.entries ?: emptyMap()
                Config(hash = hash, entries = map)
            }
            else -> throw TlException.UnknownConstructor(ctor, "help.AppConfig")
        }
    }
}

sealed interface ChannelDifferenceResult {
    data class Empty(
        val isFinal: Boolean,
        val pts: Int,
        val timeoutSeconds: Int?,
    ) : ChannelDifferenceResult

    data class Diff(
        val isFinal: Boolean,
        val pts: Int,
        val timeoutSeconds: Int?,
        val documents: List<TgDocumentInfo>,
        val messageIds: List<Int>,
    ) : ChannelDifferenceResult

    data class TooLong(
        val isFinal: Boolean,
        val timeoutSeconds: Int?,
        val documents: List<TgDocumentInfo>,
        val messageIds: List<Int>,
    ) : ChannelDifferenceResult

    companion object {
        fun decode(bytes: ByteArray): ChannelDifferenceResult {
            val reader = TlReader(bytes)
            val ctor = reader.readInt()
            val flags = reader.readInt()
            val isFinal = (flags and 1) != 0
            return when (ctor) {
                TL_UPDATES_CHANNEL_DIFFERENCE_EMPTY -> {
                    val pts = reader.readInt()
                    val timeout = if ((flags and (1 shl 1)) != 0) reader.readInt() else null
                    Empty(isFinal = isFinal, pts = pts, timeoutSeconds = timeout)
                }
                TL_UPDATES_CHANNEL_DIFFERENCE -> {
                    val pts = reader.readInt()
                    val timeout = if ((flags and (1 shl 1)) != 0) reader.readInt() else null
                    val docs = DriveTlDecoder.extractDocuments(bytes)
                    val msgIds = DriveTlDecoder.extractMessages(bytes).map { it.id }.distinct()
                    Diff(
                        isFinal = isFinal,
                        pts = pts,
                        timeoutSeconds = timeout,
                        documents = docs,
                        messageIds = msgIds,
                    )
                }
                TL_UPDATES_CHANNEL_DIFFERENCE_TOO_LONG -> {
                    val timeout = if ((flags and (1 shl 1)) != 0) reader.readInt() else null
                    val docs = DriveTlDecoder.extractDocuments(bytes)
                    val msgIds = DriveTlDecoder.extractMessages(bytes).map { it.id }.distinct()
                    TooLong(
                        isFinal = isFinal,
                        timeoutSeconds = timeout,
                        documents = docs,
                        messageIds = msgIds,
                    )
                }
                else -> throw TlException.UnknownConstructor(ctor, "updates.ChannelDifference")
            }
        }
    }
}
