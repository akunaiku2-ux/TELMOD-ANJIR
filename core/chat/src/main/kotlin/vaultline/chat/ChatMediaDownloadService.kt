/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.chat

import java.io.File
import java.util.Base64

/**
 * Fasad unduhan media per-pesan Stage 4: mengubah `ChatMessageRow` lokal
 * menjadi target unduhan, memakai cache bila ada, dan menyegarkan
 * `file_reference` SATU kali dari SQLite bila server menjawab
 * `FILE_REFERENCE_EXPIRED`. Unduhan read-only — tidak pernah lewat gate tulis.
 */
class ChatMediaDownloadService(
    private val store: ChatStore,
    private val engine: ChatMediaEngine,
) {

    fun targetFor(row: ChatMessageRow, thumbSizeOverride: String? = null): ChatDownloadTarget? {
        val docId = row.docId
        val docAccess = row.docAccessHash
        val docRefB64 = row.docFileRefB64
        if (docId != null && docId != 0L && docAccess != null && !docRefB64.isNullOrBlank()) {
            val ref = runCatching { Base64.getDecoder().decode(docRefB64) }.getOrNull() ?: return null
            return ChatDownloadTarget.Document(docId, docAccess, ref, row.docDcId)
        }
        val photoId = row.photoId
        val photoAccess = row.photoAccessHash
        val photoRefB64 = row.photoFileRefB64
        if (photoId != null && photoId != 0L && photoAccess != null && !photoRefB64.isNullOrBlank()) {
            val ref = runCatching { Base64.getDecoder().decode(photoRefB64) }.getOrNull() ?: return null
            val thumb = thumbSizeOverride?.takeIf { it.isNotBlank() }
                ?: row.photoName?.takeIf { it.isNotBlank() && it.length <= 8 }
                ?: "x"
            return ChatDownloadTarget.Photo(photoId, photoAccess, ref, thumb, row.photoDcId)
        }
        return null
    }

    fun categoryFor(row: ChatMessageRow): String = when (row.mediaKind.lowercase()) {
        "photo" -> ChatMediaCacheCategory.PHOTO
        "video", "video_note" -> ChatMediaCacheCategory.VIDEO
        "voice", "audio" -> ChatMediaCacheCategory.VOICE
        "sticker", "gif" -> ChatMediaCacheCategory.STICKER_GIF
        "document" -> ChatMediaCacheCategory.DOC
        else -> {
            val mime = row.docMime ?: ""
            when {
                mime.startsWith("video/") -> ChatMediaCacheCategory.VIDEO
                mime.startsWith("audio/") -> ChatMediaCacheCategory.VOICE
                mime.startsWith("image/") -> ChatMediaCacheCategory.PHOTO
                else -> ChatMediaCacheCategory.DOC
            }
        }
    }

    fun expectedBytesFor(row: ChatMessageRow): Long =
        if (row.docId != null) row.docSize else row.photoSize

    fun cachedFor(accountId: String, row: ChatMessageRow, thumbSizeOverride: String? = null): File? {
        val target = targetFor(row, thumbSizeOverride) ?: return null
        return engine.cachedFile(accountId, target.cacheKey)
    }

    suspend fun downloadForMessage(
        accountId: String,
        row: ChatMessageRow,
        thumbSizeOverride: String? = null,
        onProgress: (Float) -> Unit = {},
    ): ChatDownloadOutcome {
        val target = targetFor(row, thumbSizeOverride)
            ?: return ChatDownloadOutcome.Failed("Media tidak punya referensi server")
        engine.cachedFile(accountId, target.cacheKey)?.let { cached ->
            onProgress(1f)
            return ChatDownloadOutcome.Done(cached, cached.length())
        }
        val expected = expectedBytesFor(row)
        return engine.download(
            targetIn = target,
            transferId = "dl-" + row.peerKey + "-" + row.msgId + "-" + target.cacheKey,
            peerKey = row.peerKey,
            msgId = row.msgId,
            category = categoryFor(row),
            expectedBytes = if (expected > 0L) expected else -1L,
            refreshTarget = {
                val fresh = store.loadMessage(accountId, row.peerKey, row.msgId)
                if (fresh != null) targetFor(fresh, thumbSizeOverride) else null
            },
            onProgress = onProgress,
        )
    }

    fun categoryTotals(accountId: String): Map<String, Long> = engine.categoryTotals(accountId)

    fun totalCacheBytes(accountId: String): Long = engine.totalCacheBytes(accountId)

    fun evictToCap(accountId: String, maxBytes: Long): Long = engine.evictToCap(accountId, maxBytes)
}
