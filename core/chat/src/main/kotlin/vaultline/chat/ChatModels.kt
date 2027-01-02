/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.chat

import vaultline.tl.ChatDialogFull
import vaultline.tl.ChatMessageFull
import vaultline.tl.ChatPeerRef
import vaultline.tl.TgPeerKind

/** Baris dialog tersimpan (metadata untuk daftar Chat). */
data class ChatDialogRow(
    val peerKey: String,
    val topMessageId: Int = 0,
    val readInboxMaxId: Int = 0,
    val readOutboxMaxId: Int = 0,
    val unreadCount: Int = 0,
    val unreadMentionsCount: Int = 0,
    val unreadReactionsCount: Int = 0,
    val isPinnedRemote: Boolean = false,
    val folderId: Int = 0,
    val ttlPeriod: Int = 0,
    val isLocalFavorite: Boolean = false,
    val isLocalPinned: Boolean = false,
    val isLocalMuted: Boolean = false,
    val lastMessageId: Int = 0,
    val lastMessageDate: Int = 0,
    val lastMessageText: String = "",
    val lastMessageFromId: String? = null,
    val lastMessageHasMedia: Boolean = false,
) {
    val peer: ChatPeerRef? get() = ChatPeerRef.of(peerKey)
}

data class ChatTopicRow(
    val topicId: Int,
    val title: String = "",
    val unreadCount: Int = 0,
    val topMessageId: Int = 0,
    val isPinned: Boolean = false,
    val isClosed: Boolean = false,
)

data class ChatMessageRow(
    val peerKey: String,
    val msgId: Int,
    val topicId: Int = 0,
    val fromKey: String? = null,
    val fromName: String? = null,
    val date: Int = 0,
    val editDate: Int = 0,
    val text: String = "",
    val entitiesJson: String = "[]",
    val mediaKind: String = "none",
    val docId: Long? = null,
    val docAccessHash: Long? = null,
    val docName: String? = null,
    val docMime: String? = null,
    val docSize: Long = 0,
    val docDcId: Int = 0,
    val photoId: Long? = null,
    val photoName: String? = null,
    val photoWidth: Int = 0,
    val photoHeight: Int = 0,
    val photoSize: Long = 0,
    val photoDcId: Int = 0,
    val groupedId: Long = 0,
    val replyToMsgId: Int = 0,
    val replyToTopId: Int = 0,
    val replyPeerKey: String? = null,
    val quoteText: String? = null,
    val fwdPeerKey: String? = null,
    val fwdName: String? = null,
    val fwdDate: Int = 0,
    val isOutgoing: Boolean = false,
    val isPinned: Boolean = false,
    val views: Int = 0,
    val discussionCount: Int = 0,
    val reactionsJson: String = "[]",
    val keyboardJson: String = "[]",
    val savedToVaultlineRef: String? = null,
    val isDeleted: Boolean = false,
    val serviceKind: String? = null,
    val docFileRefB64: String? = null,
    val photoFileRefB64: String? = null,
    val pollJson: String = "",
    val markupKind: String = "",
    val photoAccessHash: Long? = null,
    val docWaveformB64: String? = null,
)

data class ChatAutoSaveRule(
    val peerKey: String,
    val topicId: Int = 0,
    val enabled: Boolean = false,
    val mediaTypes: String = "photo,document,video,audio,voice,video_note,gif,sticker",
    val targetFolderId: String? = null,
    val mode: String = "LOCAL_INDEX_ONLY",
    val lastIndexedMsgId: Int = 0,
    val savedCount: Int = 0,
)

/** Baris antrean kirim idempotent (S3-R07): local_id negatif, random_id stabil per pesan. */
data class ChatOutboxEntry(
    val localId: Long,
    val peerKey: String,
    val topicId: Int = 0,
    val replyToMsgId: Int = 0,
    val replyToTopId: Int = 0,
    val text: String = "",
    val entitiesJson: String = "[]",
    val randomId: Long = 0L,
    val state: String = "PENDING", // PENDING | SENDING | FAILED
    val failReason: String = "",
    val retryAfterEpochMs: Long = 0L,
    val serverMsgId: Int = 0,
    val createdEpochMs: Long = 0L,
) {
    val isTerminalFailed: Boolean get() = state == "FAILED"
}

data class ChatDraft(val text: String, val replyToMsgId: Int)

object ChatOutboxStates {
    const val PENDING = "PENDING"
    const val SENDING = "SENDING"
    const val FAILED = "FAILED"
}

// ---------------------------------------------------------------------------
// Stage 4: media transfers, cache index, stickers/GIFs, push settings
// ---------------------------------------------------------------------------

object ChatMediaTransferStatus {
    const val QUEUED = "QUEUED"
    const val RUNNING = "RUNNING"
    const val PAUSED = "PAUSED"
    const val VERIFYING = "VERIFYING"
    const val DONE = "DONE"
    const val FAILED = "FAILED"
    const val CANCELLED = "CANCELLED"
}

object ChatMediaDirection {
    const val DOWNLOAD = "DOWNLOAD"
    const val UPLOAD = "UPLOAD"
}

object ChatMediaCacheCategory {
    const val PHOTO = "PHOTO"
    const val VIDEO = "VIDEO"
    const val DOC = "DOC"
    const val VOICE = "VOICE"
    const val STICKER_GIF = "STICKER_GIF"
    const val THUMB = "THUMB"
}

data class ChatMediaTransferRow(
    val transferId: String,
    val direction: String,
    val peerKey: String = "",
    val msgId: Int = 0,
    val localOutboxId: Long = 0L,
    val fileId: Long = 0L,
    val fileKeyHash: String = "",
    val partSize: Int = 0,
    val totalParts: Int = 0,
    val completedParts: Int = 0,
    val bytesDone: Long = 0L,
    val totalBytes: Long = 0L,
    val tempPath: String = "",
    val finalPath: String = "",
    val mimeType: String = "",
    val status: String = ChatMediaTransferStatus.QUEUED,
    val errorCode: String = "",
    val updatedAt: Long = 0L,
    val payloadJson: String = "",
)

data class ChatMediaCacheRow(
    val cacheKey: String,
    val category: String,
    val localPath: String,
    val sizeBytes: Long,
    val isProtected: Boolean = false,
    val lastAccessedAt: Long = 0L,
    val createdAt: Long = 0L,
)

data class ChatStickerSetRow(
    val setId: Long,
    val accessHash: Long,
    val title: String,
    val shortName: String,
    val docCount: Int,
    val hash: Int,
    val official: Boolean = false,
    val masks: Boolean = false,
    val thumbDocumentId: Long = 0L,
    val updatedAt: Long = 0L,
)

data class ChatSavedGifRow(
    val docId: Long,
    val accessHash: Long,
    val fileRefB64: String,
    val mimeType: String,
    val sizeBytes: Long,
    val dcId: Int,
    val date: Int,
    val position: Int,
)

object ChatPushModes {
    const val OFF = "OFF"
    const val UNIFIED_PUSH = "UNIFIED_PUSH"
    const val BACKGROUND_POLL = "BACKGROUND_POLL"
}

data class ChatPushSettingsRow(
    val mode: String = ChatPushModes.OFF,
    val distributorPkg: String = "",
    val privacyHidePreview: Boolean = false,
    val muteRespect: Boolean = true,
    val lastSyncAt: Long = 0L,
    val statusRedacted: String = "",
)


enum class ChatTabKind {
    ALL, DM_DIRECT, GROUPS, SUPERGROUPS, CHANNELS, BOTS, UNREAD, FAVORITES,
}

sealed interface ChatEngineEvent {
    data object SyncCompleted : ChatEngineEvent
    data object SyncingChanged : ChatEngineEvent
    data object DialogsChanged : ChatEngineEvent
    data class FloodWait(val seconds: Int, val methodFamily: String) : ChatEngineEvent
    data class Failed(val message: String) : ChatEngineEvent
    data object Disconnected : ChatEngineEvent
}

internal fun ChatMessageFull.toRow(peerKeyOverride: String? = null): ChatMessageRow {
    val doc = media.document
    val photo = media.photo
    val kindLabel = media.kind.name.lowercase()
    return ChatMessageRow(
        peerKey = peerKeyOverride ?: peer.key,
        msgId = id,
        fromKey = fromId?.key,
        date = date,
        editDate = editDate,
        text = text,
        entitiesJson = ChatJson.entitiesToJson(entities),
        mediaKind = kindLabel,
        docId = doc?.id,
        docAccessHash = doc?.accessHash,
        docName = doc?.fileName,
        docMime = doc?.mimeType,
        docSize = doc?.size ?: 0L,
        docFileRefB64 = doc?.fileReference?.takeIf { it.isNotEmpty() }
            ?.let { java.util.Base64.getEncoder().encodeToString(it) },
        docWaveformB64 = doc?.waveform?.takeIf { it.isNotEmpty() }
            ?.let { java.util.Base64.getEncoder().encodeToString(it) },
        docDcId = doc?.dcId ?: 0,
        photoId = photo?.photoId,
        photoName = if (photo != null) "photo_${photo.photoId}.jpg" else null,
        photoWidth = photo?.width ?: 0,
        photoHeight = photo?.height ?: 0,
        photoSize = photo?.sizeBytes ?: 0L,
        photoDcId = photo?.dcId ?: 0,
        photoFileRefB64 = photo?.fileReference?.takeIf { it.isNotEmpty() }
            ?.let { java.util.Base64.getEncoder().encodeToString(it) },
        photoAccessHash = photo?.accessHash?.takeIf { it != 0L },
        topicId = topicId,
        groupedId = groupedId,
        replyToMsgId = replyToMsgId,
        replyToTopId = replyToTopId,
        replyPeerKey = replyToPeerKey,
        fwdPeerKey = fwdFromPeerKey,
        fwdName = fwdFromName,
        fwdDate = fwdDate,
        isOutgoing = isOutgoing,
        isPinned = isPinned,
        views = views,
        discussionCount = discussionCount,
        reactionsJson = ChatJson.reactionsToJson(reactions),
        keyboardJson = ChatJson.keyboardToJson(keyboardRows),
        pollJson = ChatJson.pollToJson(poll),
        markupKind = markupKind,
        serviceKind = serviceKind,
    )
}

internal fun ChatDialogFull.toRow(): ChatDialogRow = ChatDialogRow(
    peerKey = peer.key,
    topMessageId = topMessage,
    readInboxMaxId = readInboxMaxId,
    readOutboxMaxId = readOutboxMaxId,
    unreadCount = unreadCount,
    unreadMentionsCount = unreadMentionsCount,
    unreadReactionsCount = unreadReactionsCount,
    isPinnedRemote = isPinned,
    folderId = folderId,
    ttlPeriod = ttlPeriod,
)

internal fun peerKindOf(peerKey: String): TgPeerKind? = ChatPeerRef.of(peerKey)?.kind
