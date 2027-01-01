/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.chat

import java.util.Base64
import vaultline.tl.ChatAllStickersDecoded
import vaultline.tl.ChatMediaFunctions
import vaultline.tl.ChatSavedGifsDecoded
import vaultline.tl.ChatStickerSetResult
import vaultline.tl.ChatInputStickerSets
import vaultline.tl.TgDocumentInfo

sealed interface ChatFetcherOutcome {
    data class Done(val stickerSetsCached: Int, val savedGifsCached: Int) : ChatFetcherOutcome
    data class Failed(val reason: String) : ChatFetcherOutcome
}

/**
 * Pengambil metadata stiker/GIF Stage 4 (read RPC): paket stiker terpasang
 * dan GIF tersimpan diisi ke SQLite lokal (terbatas) agar drawer bekerja
 * offline; isi paket diambil atas permintaan saat drawer dibuka.
 */
class ChatMediaFetcher(
    private val store: ChatStore,
    private val bridge: ChatBridge,
    private val accountIdProvider: () -> String?,
) {

    companion object {
        const val MAX_SAVED_GIFS_CACHED: Int = 200
    }

    suspend fun refreshStickerSetsAndSavedGifs(): ChatFetcherOutcome {
        val accountId = accountIdProvider()
            ?: return ChatFetcherOutcome.Failed("Tidak ada akun aktif")
        var setsCached = 0
        var gifsCached = 0
        try {
            val allRaw = bridge.rpc(ChatMediaFunctions.messagesGetAllStickers(0L), "messages")
            val all = ChatAllStickersDecoded.decode(allRaw)
            if (!all.notModified) {
                val now = System.currentTimeMillis()
                store.upsertStickerSets(
                    accountId,
                    all.sets.map { set ->
                        ChatStickerSetRow(
                            setId = set.id,
                            accessHash = set.accessHash,
                            title = set.title,
                            shortName = set.shortName,
                            docCount = set.count,
                            hash = set.hash,
                            official = set.official,
                            masks = set.masks,
                            thumbDocumentId = set.thumbDocumentId,
                            updatedAt = now,
                        )
                    },
                )
                setsCached = all.sets.size
            }
            val gifsRaw = bridge.rpc(ChatMediaFunctions.messagesGetSavedGifs(0L), "messages")
            val gifs = ChatSavedGifsDecoded.decode(gifsRaw)
            if (!gifs.notModified) {
                val rows = gifs.documents.take(MAX_SAVED_GIFS_CACHED).mapIndexed { index, doc ->
                    doc.toSavedGifRow(index)
                }
                store.replaceSavedGifs(accountId, rows)
                gifsCached = rows.size
            }
        } catch (e: ChatRpcException) {
            return ChatFetcherOutcome.Failed(e.rpcMessage.take(120).ifBlank { "Gagal memuat stiker/GIF" })
        } catch (e: Exception) {
            return ChatFetcherOutcome.Failed(e.message?.take(120) ?: "Gagal memuat stiker/GIF")
        }
        return ChatFetcherOutcome.Done(setsCached, gifsCached)
    }

    suspend fun stickerSetDocuments(setId: Long, accessHash: Long): List<TgDocumentInfo> {
        return try {
            val raw = bridge.rpc(
                ChatMediaFunctions.messagesGetStickerSet(ChatInputStickerSets.byId(setId, accessHash), 0),
                "messages",
            )
            ChatStickerSetResult.decode(raw).documents
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun saveOrUnsaveGif(doc: TgDocumentInfo, unsave: Boolean): Boolean {
        return try {
            val inputDoc = ChatInputStickerSets.inputDocument(doc.id, doc.accessHash, doc.fileReference)
            val raw = bridge.rpc(ChatMediaFunctions.messagesSaveGif(inputDoc, unsave), "messages")
            // Bool: true#997275b5 / false#bc799737 sebagai int LE pertama.
            raw.size >= 4 && raw[0] == 0xb5.toByte()
        } catch (e: Exception) {
            false
        }
    }
}

internal fun TgDocumentInfo.toSavedGifRow(position: Int): ChatSavedGifRow =
    ChatSavedGifRow(
        docId = id,
        accessHash = accessHash,
        fileRefB64 = Base64.getEncoder().encodeToString(fileReference),
        mimeType = mimeType,
        sizeBytes = size,
        dcId = dcId,
        date = date,
        position = position,
    )
