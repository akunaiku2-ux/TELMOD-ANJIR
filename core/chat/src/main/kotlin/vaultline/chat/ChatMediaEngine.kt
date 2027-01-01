/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.chat

import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import vaultline.tl.ApiFunctions
import vaultline.tl.CdnParts
import vaultline.tl.ChatInputFile
import vaultline.tl.ChatMediaFunctions
import vaultline.tl.ChatPhotoFileLocation
import vaultline.tl.InputDocumentFileLocation
import vaultline.tl.UploadFileResult

/** Lane antrian unduhan: kecil (< 20 MB) diprioritaskan, besar dibatasi. */
enum class ChatMediaLane { SMALL, LARGE }

data class ChatChunk(val offset: Long, val limit: Int)

data class ChatUploadPlan(val isBig: Boolean, val parts: Int, val partSize: Int)

/**
 * Matematika chunk `upload.getFile`/`saveFilePart` yang murni dan teruji:
 * alignment 4 KB (1 KB `precise`), limit ≤ 1 MB, tidak pernah menyeberangi
 * batas 1 MB (`offset / 1MB == (offset + limit - 1) / 1MB`), part unggah
 * 512 KB, ambang big-file 10 MB.
 */
object ChatChunkPlanner {

    const val ONE_MIB: Long = 1024L * 1024L
    const val ALIGN: Long = 4096L
    const val ALIGN_PRECISE: Long = 1024L
    const val SMALL_LANE_MAX_BYTES: Long = 20L * 1024L * 1024L
    const val UPLOAD_PART_SIZE: Int = 512 * 1024
    const val BIG_FILE_THRESHOLD: Long = 10L * 1024L * 1024L

    fun laneFor(totalBytes: Long): ChatMediaLane =
        if (totalBytes < 0L || totalBytes >= SMALL_LANE_MAX_BYTES) ChatMediaLane.LARGE else ChatMediaLane.SMALL

    fun crossesOneMibBoundary(offset: Long, limit: Int): Boolean =
        limit > 0 && offset / ONE_MIB != (offset + limit - 1L) / ONE_MIB

    fun plan(totalBytes: Long, precise: Boolean = false): List<ChatChunk> {
        if (totalBytes <= 0L) return emptyList()
        val align = if (precise) ALIGN_PRECISE else ALIGN
        val out = ArrayList<ChatChunk>()
        var offset = 0L
        while (offset < totalBytes) {
            val remaining = totalBytes - offset
            val boundaryRoom = ONE_MIB - (offset % ONE_MIB)
            val wanted = minOf(remaining, boundaryRoom)
            // Bulatkan ke atas ke alignment, tapi TIDAK pernah melampaui
            // sisa byte file (chunk terakhir) maupun batas 1 MiB.
            val aligned = ((wanted + align - 1L) / align * align).coerceAtMost(wanted)
            out.add(ChatChunk(offset, aligned.toInt()))
            offset += aligned
        }
        return out
    }

    fun uploadPlan(totalBytes: Long, partSize: Int = UPLOAD_PART_SIZE): ChatUploadPlan {
        val safePart = partSize.coerceAtLeast(1)
        val parts = if (totalBytes <= 0L) 1 else ((totalBytes + safePart - 1L) / safePart).toInt()
        return ChatUploadPlan(isBig = totalBytes > BIG_FILE_THRESHOLD, parts = parts, partSize = safePart)
    }

    /** Hash stabil untuk kunci cache/transfer — hanya digest, tidak pernah log mentah. */
    fun fileKeyHash(id: Long, accessHash: Long): String =
        sha256Hex("$id:$accessHash".toByteArray(Charsets.UTF_8))

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}

/** Target unduhan dari lokasi file Telegram (dokumen atau foto). */
sealed interface ChatDownloadTarget {
    val dcId: Int
    val cacheKey: String

    data class Document(
        val id: Long,
        val accessHash: Long,
        val fileReference: ByteArray,
        override val dcId: Int,
    ) : ChatDownloadTarget {
        override val cacheKey: String get() = "doc-" + ChatChunkPlanner.fileKeyHash(id, accessHash).take(32)

        override fun equals(other: Any?): Boolean =
            other is Document && id == other.id && accessHash == other.accessHash &&
                fileReference.contentEquals(other.fileReference) && dcId == other.dcId

        override fun hashCode(): Int {
            var r = id.hashCode()
            r = 31 * r + accessHash.hashCode()
            r = 31 * r + fileReference.contentHashCode()
            r = 31 * r + dcId
            return r
        }
    }

    data class Photo(
        val id: Long,
        val accessHash: Long,
        val fileReference: ByteArray,
        val thumbSize: String,
        override val dcId: Int,
    ) : ChatDownloadTarget {
        override val cacheKey: String get() = "pho-" + ChatChunkPlanner.fileKeyHash(id, accessHash).take(32) + "-" + thumbSize

        override fun equals(other: Any?): Boolean =
            other is Photo && id == other.id && accessHash == other.accessHash &&
                fileReference.contentEquals(other.fileReference) && thumbSize == other.thumbSize && dcId == other.dcId

        override fun hashCode(): Int {
            var r = id.hashCode()
            r = 31 * r + accessHash.hashCode()
            r = 31 * r + fileReference.contentHashCode()
            r = 31 * r + thumbSize.hashCode()
            r = 31 * r + dcId
            return r
        }
    }
}

sealed interface ChatDownloadOutcome {
    data class Done(val file: File, val bytes: Long) : ChatDownloadOutcome
    data class Failed(val reason: String, val retryAfterEpochMs: Long = 0L) : ChatDownloadOutcome
}

sealed interface ChatUploadOutcome {
    data class Done(val inputFile: ChatInputFile) : ChatUploadOutcome
    data object Locked : ChatUploadOutcome
    data class Failed(val reason: String, val retryAfterEpochMs: Long = 0L) : ChatUploadOutcome
}

/** Kegagalan media dengan kode aman-log (tidak pernah membawa token/kunci). */
class ChatMediaException(val code: String) : Exception(code)

/**
 * Engine media Stage 4 di `core/chat`: unduhan paralel-plan chunk-aligned
 * dengan verifikasi hostile-CDN (AES-256-CTR + SHA-256 `file_hashes` lewat
 * `vaultline.tl.CdnParts`) dan unggahan resumable `saveFilePart`/
 * `saveBigFilePart`. Semua RPC lewat [ChatBridge]; unduhan selalu boleh
 * (read-only), unggahan fail-closed oleh gate di kedua lapis.
 */
class ChatMediaEngine(
    private val store: ChatStore,
    private val bridge: ChatBridge,
    private val accountIdProvider: () -> String?,
    private val isWriteUnlocked: () -> Boolean,
    private val cacheRootProvider: () -> File,
) {
    private val random = Random(System.nanoTime())

    fun cacheRoot(): File = cacheRootProvider().apply { mkdirs() }

    fun transfersDir(): File = File(cacheRoot(), "transfers").apply { mkdirs() }

    fun categoryDir(category: String): File {
        val safe = category.uppercase().filter { it.isLetterOrDigit() || it == '_' }.ifBlank { "DOC" }
        return File(cacheRoot(), safe.lowercase()).apply { mkdirs() }
    }

    fun finalFileFor(category: String, cacheKey: String): File = File(categoryDir(category), cacheKey)

    fun cachedFile(accountId: String, cacheKey: String): File? {
        val row = store.mediaCacheEntry(accountId, cacheKey) ?: return null
        val file = File(row.localPath)
        if (!file.isFile) return null
        val rootPath = cacheRoot().canonicalPath
        if (!file.canonicalPath.startsWith(rootPath)) return null
        store.touchMediaCache(accountId, cacheKey, System.currentTimeMillis())
        return file
    }

    fun categoryTotals(accountId: String): Map<String, Long> = store.mediaCacheTotalsByCategory(accountId)

    fun totalCacheBytes(accountId: String): Long = store.mediaCacheTotalBytes(accountId)

    /**
     * Eviksi LRU sampai total ≤ [maxBytes]. Hanya file di dalam root cache
     * chat yang dihapus — katalog Vaultline/YTM/SQLite tidak pernah disentuh.
     * Mengembalikan byte yang benar-benar terbebaskan.
     */
    fun evictToCap(accountId: String, maxBytes: Long): Long {
        val rows = store.mediaCacheEvictableLru(accountId, maxBytes)
        val rootPath = cacheRoot().canonicalPath
        var freed = 0L
        for (row in rows) {
            val file = File(row.localPath)
            if (file.canonicalPath.startsWith(rootPath) && file.exists()) {
                val len = file.length()
                if (file.delete()) freed += len
            }
            store.deleteMediaCache(accountId, row.cacheKey)
        }
        return freed
    }

    suspend fun download(
        targetIn: ChatDownloadTarget,
        transferId: String,
        peerKey: String = "",
        msgId: Int = 0,
        category: String = ChatMediaCacheCategory.DOC,
        expectedBytes: Long = -1L,
        refreshTarget: (suspend () -> ChatDownloadTarget?)? = null,
        onProgress: (Float) -> Unit = {},
    ): ChatDownloadOutcome = withContext(Dispatchers.IO) {
        val accountId = accountIdProvider()
            ?: return@withContext ChatDownloadOutcome.Failed("Tidak ada akun aktif")
        var target = targetIn
        val lane = ChatChunkPlanner.laneFor(expectedBytes)
        val chunks = if (expectedBytes > 0L) {
            ChatChunkPlanner.plan(expectedBytes)
        } else {
            // Ukuran tak diketahui: satu chunk pertama menentukan sisanya
            // lewat loop dinamis di bawah (plan ulang per iterasi).
            emptyList()
        }
        val temp = File(transfersDir(), sanitizeId(transferId) + ".part")
        var bytesDone = 0L
        var completedParts = 0
        val prior = store.mediaTransfer(accountId, transferId)
        if (prior != null && prior.bytesDone > 0L && temp.isFile && temp.length() == prior.bytesDone &&
            (expectedBytes <= 0L || prior.bytesDone < expectedBytes)
        ) {
            bytesDone = prior.bytesDone
            completedParts = prior.completedParts
        } else if (temp.exists()) {
            temp.delete()
        }
        val fileIdForRow = when (target) {
            is ChatDownloadTarget.Document -> target.id
            is ChatDownloadTarget.Photo -> target.id
        }
        val keyHash = when (target) {
            is ChatDownloadTarget.Document -> ChatChunkPlanner.fileKeyHash(target.id, target.accessHash)
            is ChatDownloadTarget.Photo -> ChatChunkPlanner.fileKeyHash(target.id, target.accessHash)
        }
        fun persist(status: String, errorCode: String = "", done: Long = bytesDone, parts: Int = completedParts) {
            store.upsertMediaTransfer(
                accountId,
                ChatMediaTransferRow(
                    transferId = transferId,
                    direction = ChatMediaDirection.DOWNLOAD,
                    peerKey = peerKey,
                    msgId = msgId,
                    fileId = fileIdForRow,
                    fileKeyHash = keyHash,
                    partSize = chunks.firstOrNull()?.limit ?: 0,
                    totalParts = chunks.size,
                    completedParts = parts,
                    bytesDone = done,
                    totalBytes = expectedBytes.coerceAtLeast(0L),
                    tempPath = temp.absolutePath,
                    finalPath = "",
                    mimeType = "",
                    status = status,
                    errorCode = errorCode,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }
        persist(ChatMediaTransferStatus.RUNNING, done = bytesDone, parts = completedParts)
        if (expectedBytes > 0L) {
            onProgress(if (bytesDone > 0L) (bytesDone.toFloat() / expectedBytes.toFloat()).coerceIn(0f, 1f) else 0f)
        }
        try {
            RandomAccessFile(temp, "rw").use { raf ->
                if (expectedBytes > 0L) {
                    for (absoluteIndex in chunks.indices) {
                        val chunk = chunks[absoluteIndex]
                        if (chunk.offset < bytesDone) continue
                        currentCoroutineContext().ensureActive()
                        val refreshed = fetchChunkWithRefresh(
                            initial = target,
                            chunk = chunk,
                            expectedTotal = expectedBytes,
                            refreshTarget = refreshTarget,
                        )
                        target = refreshed.target
                        val expectedRemaining = remainingFor(chunk, expectedBytes)
                        val plain = refreshed.bytes.let { b ->
                            if (expectedRemaining != null && b.size > expectedRemaining) {
                                b.copyOf(expectedRemaining)
                            } else {
                                b
                            }
                        }
                        if (plain.size < chunk.limit) {
                            // Byte pendek dari server/CDN: jangan pernah
                            // menambal dengan nol lewat setLength.
                            persist(ChatMediaTransferStatus.FAILED, errorCode = "SIZE_MISMATCH", done = bytesDone, parts = completedParts)
                            return@withContext ChatDownloadOutcome.Failed(reason = "SIZE_MISMATCH")
                        }
                        if (plain.isNotEmpty()) {
                            raf.seek(chunk.offset)
                            raf.write(plain)
                        }
                        if (chunk.offset + plain.size > bytesDone) {
                            bytesDone = chunk.offset + plain.size
                        }
                        completedParts = absoluteIndex + 1
                        persist(ChatMediaTransferStatus.RUNNING)
                        if (expectedBytes > 0L) {
                            onProgress((bytesDone.toFloat() / expectedBytes.toFloat()).coerceIn(0f, 1f))
                        }
                        if (lane == ChatMediaLane.LARGE) {
                            // Lane besar: beri napas agar lane kecil/UI tidak kelaparan.
                            kotlinx.coroutines.delay(1)
                        }
                    }
                    raf.setLength(expectedBytes)
                } else {
                    // Ukuran tak diketahui: unduh berurutan sampai server mengembalikan kosong.
                    var offset = bytesDone
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val chunk = ChatChunk(offset, ChatChunkPlanner.ONE_MIB.toInt())
                        val refreshed = fetchChunkWithRefresh(
                            initial = target,
                            chunk = chunk,
                            expectedTotal = -1L,
                            refreshTarget = refreshTarget,
                        )
                        target = refreshed.target
                        if (refreshed.bytes.isEmpty()) break
                        raf.seek(offset)
                        raf.write(refreshed.bytes)
                        offset += refreshed.bytes.size
                        bytesDone = offset
                        completedParts++
                        persist(ChatMediaTransferStatus.RUNNING)
                        if (refreshed.bytes.size < chunk.limit) break
                    }
                }
            }
        } catch (e: CancellationException) {
            persist(ChatMediaTransferStatus.PAUSED, done = bytesDone, parts = completedParts)
            throw e
        } catch (e: ChatRpcException) {
            persist(ChatMediaTransferStatus.FAILED, errorCode = safeRpcCode(e), done = bytesDone, parts = completedParts)
            val flood = e.floodWaitSeconds ?: 0
            return@withContext ChatDownloadOutcome.Failed(
                reason = if (flood > 0) "FLOOD_WAIT ${flood}s" else (e.rpcMessage.take(120).ifBlank { "Unduhan gagal" }),
                retryAfterEpochMs = if (flood > 0) System.currentTimeMillis() + flood * 1000L else 0L,
            )
        } catch (e: ChatMediaException) {
            persist(ChatMediaTransferStatus.FAILED, errorCode = e.code, done = bytesDone, parts = completedParts)
            return@withContext ChatDownloadOutcome.Failed(reason = e.code)
        } catch (e: IllegalArgumentException) {
            // CdnParts menolak hash mismatch / kunci-IV rusak — byte korup tidak pernah diterima.
            persist(ChatMediaTransferStatus.FAILED, errorCode = "CDN_HASH_MISMATCH", done = bytesDone, parts = completedParts)
            return@withContext ChatDownloadOutcome.Failed(reason = "CDN_HASH_MISMATCH")
        }
        val finalFile = finalFileFor(category, target.cacheKey)
        val actualBytes = temp.length()
        if (expectedBytes > 0L && actualBytes != expectedBytes) {
            persist(ChatMediaTransferStatus.FAILED, errorCode = "SIZE_MISMATCH", done = bytesDone, parts = completedParts)
            return@withContext ChatDownloadOutcome.Failed(reason = "SIZE_MISMATCH")
        }
        if (finalFile.exists()) finalFile.delete()
        val renamed = temp.renameTo(finalFile)
        if (!renamed) {
            temp.inputStream().use { input ->
                finalFile.outputStream().use { output -> input.copyTo(output) }
            }
            temp.delete()
        }
        val now = System.currentTimeMillis()
        store.upsertMediaCache(
            accountId,
            ChatMediaCacheRow(
                cacheKey = target.cacheKey,
                category = category,
                localPath = finalFile.absolutePath,
                sizeBytes = finalFile.length(),
                isProtected = false,
                lastAccessedAt = now,
                createdAt = now,
            ),
        )
        store.upsertMediaTransfer(
            accountId,
            ChatMediaTransferRow(
                transferId = transferId,
                direction = ChatMediaDirection.DOWNLOAD,
                peerKey = peerKey,
                msgId = msgId,
                fileId = fileIdForRow,
                fileKeyHash = keyHash,
                partSize = chunks.firstOrNull()?.limit ?: 0,
                totalParts = chunks.size,
                completedParts = completedParts,
                bytesDone = finalFile.length(),
                totalBytes = expectedBytes.coerceAtLeast(0L),
                tempPath = "",
                finalPath = finalFile.absolutePath,
                mimeType = "",
                status = ChatMediaTransferStatus.DONE,
                errorCode = "",
                updatedAt = now,
            ),
        )
        onProgress(1f)
        ChatDownloadOutcome.Done(finalFile, finalFile.length())
    }

    suspend fun upload(
        transferId: String,
        source: File,
        displayName: String,
        peerKey: String = "",
        msgId: Int = 0,
        localOutboxId: Long = 0L,
        payloadJson: String = "",
        onProgress: (Float) -> Unit = {},
    ): ChatUploadOutcome = withContext(Dispatchers.IO) {
        if (!isWriteUnlocked()) return@withContext ChatUploadOutcome.Locked
        val accountId = accountIdProvider()
            ?: return@withContext ChatUploadOutcome.Failed("Tidak ada akun aktif")
        if (!source.isFile) return@withContext ChatUploadOutcome.Failed("Berkas sumber tidak ditemukan")
        val total = source.length()
        val plan = ChatChunkPlanner.uploadPlan(total)
        val prior = store.mediaTransfer(accountId, transferId)
        val reusable = prior != null && prior.totalBytes == total && prior.partSize == plan.partSize &&
            prior.totalParts == plan.parts
        val fileId = if (reusable && prior!!.fileId > 0L) {
            prior.fileId
        } else {
            (random.nextLong() and Long.MAX_VALUE).takeIf { it > 0L } ?: 1L
        }
        var completed = if (reusable) prior!!.completedParts.coerceIn(0, plan.parts) else 0
        var bytesDone = (completed.toLong() * plan.partSize.toLong()).coerceAtMost(total)
        fun persist(status: String, errorCode: String = "") {
            store.upsertMediaTransfer(
                accountId,
                ChatMediaTransferRow(
                    transferId = transferId,
                    direction = ChatMediaDirection.UPLOAD,
                    peerKey = peerKey,
                    msgId = msgId,
                    localOutboxId = localOutboxId,
                    fileId = fileId,
                    fileKeyHash = "",
                    partSize = plan.partSize,
                    totalParts = plan.parts,
                    completedParts = completed,
                    bytesDone = bytesDone,
                    totalBytes = total,
                    tempPath = source.absolutePath,
                    finalPath = "",
                    mimeType = "",
                    status = status,
                    errorCode = errorCode,
                    updatedAt = System.currentTimeMillis(),
                    payloadJson = payloadJson,
                ),
            )
        }
        val md5Checksum: String = if (!plan.isBig) {
            try {
                md5HexOf(source)
            } catch (e: CancellationException) {
                throw e
            }
        } else {
            ""
        }
        persist(ChatMediaTransferStatus.RUNNING)
        if (total > 0L) {
            onProgress((bytesDone.toFloat() / total.toFloat()).coerceIn(0f, 1f))
        }
        try {
            RandomAccessFile(source, "r").use { raf ->
                val buffer = ByteArray(plan.partSize)
                for (part in completed until plan.parts) {
                    currentCoroutineContext().ensureActive()
                    val offset = part.toLong() * plan.partSize.toLong()
                    val want = minOf(plan.partSize.toLong(), total - offset).toInt().coerceAtLeast(0)
                    raf.seek(offset)
                    var read = 0
                    while (read < want) {
                        val n = raf.read(buffer, read, want - read)
                        if (n < 0) break
                        read += n
                    }
                    val slice = if (read == buffer.size) buffer else buffer.copyOf(read)
                    val ok = if (plan.isBig) {
                        bridge.rpcTyped(
                            ApiFunctions.uploadSaveBigFilePart(fileId, part, plan.parts, slice),
                            "upload",
                        )
                    } else {
                        bridge.rpcTyped(
                            ApiFunctions.uploadSaveFilePart(fileId, part, slice),
                            "upload",
                        )
                    }
                    if (!ok) {
                        persist(ChatMediaTransferStatus.FAILED, errorCode = "SAVE_PART_FALSE")
                        return@withContext ChatUploadOutcome.Failed("Unggahan gagal di bagian ${part + 1}")
                    }
                    completed = part + 1
                    bytesDone = offset + read
                    persist(ChatMediaTransferStatus.RUNNING)
                    if (total > 0L) {
                        onProgress((bytesDone.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
        } catch (e: CancellationException) {
            persist(ChatMediaTransferStatus.PAUSED)
            throw e
        } catch (e: ChatRpcException) {
            persist(ChatMediaTransferStatus.FAILED, errorCode = safeRpcCode(e))
            val flood = e.floodWaitSeconds ?: 0
            return@withContext ChatUploadOutcome.Failed(
                reason = if (flood > 0) "FLOOD_WAIT ${flood}s" else (e.rpcMessage.take(120).ifBlank { "Unggahan gagal" }),
                retryAfterEpochMs = if (flood > 0) System.currentTimeMillis() + flood * 1000L else 0L,
            )
        }
        persist(ChatMediaTransferStatus.DONE)
        onProgress(1f)
        ChatUploadOutcome.Done(
            if (plan.isBig) {
                ChatInputFile.Big(fileId, plan.parts, displayName)
            } else {
                ChatInputFile.Small(fileId, plan.parts, displayName, md5Checksum)
            },
        )
    }

    private data class FetchedChunk(val target: ChatDownloadTarget, val bytes: ByteArray)

    private suspend fun fetchChunkWithRefresh(
        initial: ChatDownloadTarget,
        chunk: ChatChunk,
        expectedTotal: Long,
        refreshTarget: (suspend () -> ChatDownloadTarget?)?,
    ): FetchedChunk {
        var current = initial
        var refreshed = false
        while (true) {
            try {
                val bytes = fetchChunkOnce(current, chunk, remainingFor(chunk, expectedTotal))
                return FetchedChunk(current, bytes)
            } catch (e: ChatRpcException) {
                if (!refreshed && refreshTarget != null &&
                    e.rpcMessage.contains("FILE_REFERENCE_EXPIRED", ignoreCase = true)
                ) {
                    refreshed = true
                    current = refreshTarget() ?: throw e
                    continue
                }
                throw e
            }
        }
    }

    private fun remainingFor(chunk: ChatChunk, expectedTotal: Long): Int? {
        if (expectedTotal <= 0L) return null
        val remaining = expectedTotal - chunk.offset
        return if (remaining in 0L..chunk.limit.toLong()) remaining.toInt() else null
    }

    private suspend fun fetchChunkOnce(
        target: ChatDownloadTarget,
        chunk: ChatChunk,
        expectedRemaining: Int?,
    ): ByteArray {
        val result: UploadFileResult = when (target) {
            is ChatDownloadTarget.Document -> bridge.rpcTyped(
                ApiFunctions.uploadGetFile(
                    InputDocumentFileLocation(target.id, target.accessHash, target.fileReference),
                    chunk.offset,
                    chunk.limit,
                    precise = false,
                    cdnSupported = true,
                ),
                "upload",
                mediaDc = true,
                dcId = target.dcId,
            )
            is ChatDownloadTarget.Photo -> bridge.rpcTyped(
                ChatMediaFunctions.uploadGetFilePhoto(
                    ChatPhotoFileLocation(target.id, target.accessHash, target.fileReference, target.thumbSize),
                    chunk.offset,
                    chunk.limit,
                    precise = false,
                    cdnSupported = true,
                ),
                "upload",
                mediaDc = true,
                dcId = target.dcId,
            )
        }
        return when (result) {
            is UploadFileResult.Data -> {
                if (expectedRemaining != null && result.bytes.size > expectedRemaining) {
                    result.bytes.copyOf(expectedRemaining)
                } else {
                    result.bytes
                }
            }
            is UploadFileResult.CdnRedirect -> fetchCdnChunk(result, chunk, expectedRemaining)
        }
    }

    private suspend fun fetchCdnChunk(
        redirect: UploadFileResult.CdnRedirect,
        chunk: ChatChunk,
        expectedRemaining: Int?,
    ): ByteArray {
        var hashes = redirect.fileHashes
        var reuploads = 0
        while (true) {
            when (val res = bridge.cdnFetch(redirect.fileToken, chunk.offset, chunk.limit, redirect.dcId)) {
                is ChatCdnFetchResult.Data -> return CdnParts.decryptAndTrim(
                    encryptionKey = redirect.encryptionKey,
                    encryptionIv = redirect.encryptionIv,
                    offset = chunk.offset,
                    ciphertext = res.bytes,
                    fileHashes = hashes,
                    expectedPlainSize = expectedRemaining,
                )
                is ChatCdnFetchResult.ReuploadNeeded -> {
                    if (!CdnParts.shouldReupload(reuploads)) {
                        throw ChatMediaException("CDN_REUPLOAD_EXHAUSTED")
                    }
                    reuploads++
                    hashes = bridge.rpcTyped(
                        ApiFunctions.uploadReuploadCdnFile(redirect.fileToken, res.requestToken),
                        "upload",
                        mediaDc = true,
                        dcId = redirect.dcId,
                    )
                }
            }
        }
    }

    private fun safeRpcCode(e: ChatRpcException): String {
        val flood = e.floodWaitSeconds ?: 0
        if (flood > 0) return "FLOOD_WAIT"
        // Pesan error server (mis. FILE_REFERENCE_EXPIRED) aman-log; potong pendek.
        val cleaned = e.rpcMessage.filter { it.isLetterOrDigit() || it == '_' || it == '-' || it == '.' || it == ' ' }
        return cleaned.take(48).ifBlank { "RPC_ERROR" }
    }

    private fun sanitizeId(transferId: String): String =
        transferId.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.ifBlank { "transfer" }

    private fun md5HexOf(file: File): String {
        val digest = MessageDigest.getInstance("MD5")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                if (n > 0) digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
