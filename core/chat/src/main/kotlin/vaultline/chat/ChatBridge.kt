/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.chat

import vaultline.model.FileItem
import vaultline.model.FilePartRecord
import vaultline.tl.InputPeer
import vaultline.tl.TlFunction

/** Error RPC yang sudah diterjemahkan bridge — tidak pernah membawa secret. */
class ChatRpcException(
    val rpcMessage: String,
    val code: Int? = null,
    val floodWaitSeconds: Int? = null,
) : Exception("RPC ${code ?: "?"}: $rpcMessage")

/**
 * Satu-satunya jalan keluar core/chat ke lapisan host.
 *
 * Implementasi hidup di app layer dan membungkus DriveEngine: RPC selalu
 * memakai akun aktif + home DC-nya, update tak-terjadwal diteruskan apa
 * adanya, dan indeks katalog lokal memakai Drive catalog yang sama.
 * core/chat tidak bergantung ke core:client/core:engine.
 */
interface ChatBridge {
    suspend fun rpc(function: TlFunction<ByteArray>, methodFamily: String): ByteArray

    /**
     * Stage 4: RPC bertipe (upload.getFile, saveFilePart, registerDevice, …)
     * dengan migrasi DC opsional. Default menolak jujur — host app
     * (EngineChatBridge) mengimplementasikan lewat DriveEngine.
     */
    suspend fun <R> rpcTyped(
        function: TlFunction<R>,
        methodFamily: String,
        mediaDc: Boolean = false,
        dcId: Int? = null,
    ): R = throw ChatRpcException("RPC_TYPED_UNSUPPORTED")

    /**
     * Stage 4: ambil fragmen terenkripsi dari DC CDN (upload.getCdnFile).
     * Default menolak jujur; host mengimplementasikan via koneksi CDN khusus.
     */
    suspend fun cdnFetch(fileToken: ByteArray, offset: Long, limit: Int, dcId: Int): ChatCdnFetchResult =
        throw ChatRpcException("CDN_FETCH_UNSUPPORTED")

    fun addUpdateListener(listener: (ByteArray) -> Unit)

    fun removeUpdateListener(listener: (ByteArray) -> Unit)

    /** Sisa cooldown FLOOD_WAIT global dalam detik; 0 = bebas. */
    fun floodWaitRemainingSeconds(): Int = 0

    /** False saat perangkat offline — engine cukup membaca SQLite lokal. */
    fun isOnline(): Boolean = true

    /**
     * Syarat mutlak forward Mode-2 dan Auto-Save mode forward:
     * DriveWriteGate sedang terbuka. ChatWriteGate saja tidak pernah cukup.
     */
    fun isDriveWriteUnlocked(): Boolean = false

    /**
     * Syarat penulisan chat interaktif Stage 3 (kirim/edit/hapus/pin/reaksi/
     * polling/bot/typing/read). Default false = fail-closed; host app
     * mengisi dari settings chatLocked.
     */
    fun isChatWriteUnlocked(): Boolean = false

    /**
     * Peer tujuan Mode-2: channel penyimpanan Vaultline terpilih di host.
     * Null = belum ada channel penyimpanan terpilih/ter-hash — forward wajib
     * ditolak jujur, tidak pernah dialihkan diam-diam ke peer lain.
     */
    suspend fun forwardTargetPeer(): InputPeer?

    /**
     * Indeks referensi dokumen ke katalog Drive lokal (Mode-1). Nol byte
     * jaringan: FileItem + satu part yang menunjuk dokumen Telegram asal.
     * Idempotent lewat id deterministik dari pemanggil.
     */
    suspend fun indexDocument(item: FileItem, part: FilePartRecord, fileRef: ByteArray?): String

    /**
     * Indeks foto ke katalog lokal tanpa part unduhan. Foto Telegram tidak
     * punya lokasi dokumen, jadi tidak pernah dipalsukan sebagai dokumen.
     */
    suspend fun indexPhoto(item: FileItem): String
}

/** Hasil satu fragmen CDN mentah (masih terenkripsi AES-256-CTR). */
sealed interface ChatCdnFetchResult {
    class Data(val bytes: ByteArray) : ChatCdnFetchResult {
        override fun equals(other: Any?): Boolean =
            other is Data && bytes.contentEquals(other.bytes)

        override fun hashCode(): Int = bytes.contentHashCode()
    }

    class ReuploadNeeded(val requestToken: ByteArray) : ChatCdnFetchResult {
        override fun equals(other: Any?): Boolean =
            other is ReuploadNeeded && requestToken.contentEquals(other.requestToken)

        override fun hashCode(): Int = requestToken.contentHashCode()
    }
}
