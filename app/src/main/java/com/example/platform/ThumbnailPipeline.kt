/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.platform

/**
 * Pipeline thumbnail native Vaultline (<= 512 px): memory LRU + miss cache biar scroll santuy, auto-fetch remote dengan semaphore anti-banjir, SharedFlow `thumbUpdated` biar kartu langsung refresh, ImageDecoder (API 28+) + fallback RGB_565, EXIF, album art audio, frame video, PDF halaman 1 lewat PdfRenderLock, dan CoverExtractor.
 */

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import vaultline.engine.DriveEngine
import vaultline.model.CacheCategory
import vaultline.model.FileCategory
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max
import kotlin.math.roundToInt

data class GeneratedThumb(
    val jpegBytes: ByteArray,
    val width: Int,
    val height: Int,
    val durationSec: Double = 0.0,
)

object ThumbnailPipeline {
    const val MAX_THUMB_DIM = 512
    private const val JPEG_QUALITY = 82
    private const val EVICT_INTERVAL_MS = 15_000L
    private const val MISS_TTL_MS = 60_000L
    private const val REMOTE_MISS_TTL_MS = 60_000L

    private val decodeSemaphore = Semaphore(4)
    private val autoFetchSemaphore = Semaphore(3)
    // Scope pipeline sendiri: fetch thumbnail TIDAK boleh mati hanya karena tile keluar
    // komposisi saat user scroll cepat (akar kotak abu permanen di Galeri).
    private val fetchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lastEvictAtMs = AtomicLong(0L)
    private val inFlightAutoFetch: MutableSet<String> = Collections.newSetFromMap(ConcurrentHashMap())
    private val remoteMissCache = LruCache<String, Long>(2_048)

    private val _thumbUpdated = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val thumbUpdated: SharedFlow<String> = _thumbUpdated.asSharedFlow()

    // Bounded in-memory LRU cache (4–24 MiB) so gallery/file scrolling is instant and OOM-safe.
    private val memoryCacheBytes: Int = run {
        val target = Runtime.getRuntime().maxMemory() / 16L
        target.coerceIn(4L * 1024L * 1024L, 24L * 1024L * 1024L).toInt()
    }
    private val memoryCache = object : LruCache<String, Bitmap>(memoryCacheBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            value.allocationByteCount.coerceAtLeast(1)
    }

    // Bounded negative cache to skip repeated File.exists() / corrupt decodes during fast scroll.
    private val missCache = LruCache<String, Long>(2_048)

    private val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "heix", "avif")
    private val VIDEO_EXTS = setOf("mp4", "m4v", "mkv", "webm", "mov", "avi", "3gp", "3g2", "ts", "m2ts", "flv", "wmv", "mpg", "mpeg", "m2v", "ogv")
    private val AUDIO_EXTS = setOf("mp3", "m4a", "aac", "flac", "ogg", "opus", "wav", "mka", "wma")

    // Standard Telegram PhotoStrippedSize JPEG header/footer reconstruction bytes (clean-room MTProto spec).
    private val STRIPPED_JPEG_HEADER = byteArrayOf(
        0xff.toByte(), 0xd8.toByte(), 0xff.toByte(), 0xe0.toByte(), 0x00, 0x10, 0x4a, 0x46, 0x49, 0x46,
        0x00, 0x01, 0x01, 0x00, 0x00, 0x01, 0x00, 0x01, 0x00, 0x00, 0xff.toByte(), 0xdb.toByte(), 0x00, 0x43,
        0x00, 0x28, 0x1c, 0x1e, 0x23, 0x1e, 0x17, 0x28, 0x23, 0x21, 0x23, 0x2d, 0x2b, 0x28, 0x30, 0x3c,
        0x64, 0x41, 0x3c, 0x37, 0x37, 0x3c, 0x7b, 0x58, 0x5d, 0x49, 0x64, 0x91.toByte(), 0x80.toByte(),
        0x99.toByte(), 0x96.toByte(), 0x8f.toByte(), 0x80.toByte(), 0x8c.toByte(), 0x8a.toByte(), 0xa0.toByte(),
        0xb4.toByte(), 0xe6.toByte(), 0xc3.toByte(), 0xa0.toByte(), 0xaa.toByte(), 0xda.toByte(), 0xad.toByte(),
        0x8a.toByte(), 0x8c.toByte(), 0xc8.toByte(), 0xff.toByte(), 0xcb.toByte(), 0xda.toByte(), 0xee.toByte(),
        0xf5.toByte(), 0xff.toByte(), 0xff.toByte(), 0xff.toByte(), 0x9b.toByte(), 0xc1.toByte(), 0xff.toByte(),
        0xff.toByte(), 0xff.toByte(), 0xfa.toByte(), 0xff.toByte(), 0xe6.toByte(), 0xfd.toByte(), 0xff.toByte(),
        0xf8.toByte(), 0xff.toByte(), 0xdb.toByte(), 0x00, 0x43, 0x01, 0x2b, 0x2d, 0x2d, 0x3c, 0x35,
        0x3c, 0x76, 0x41, 0x41, 0x76, 0xf8.toByte(), 0xa5.toByte(), 0x8c.toByte(), 0xa5.toByte(), 0xf8.toByte(),
        0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(),
        0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(),
        0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(),
        0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(),
        0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(),
        0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(), 0xf8.toByte(),
        0xff.toByte(), 0xc0.toByte(), 0x00, 0x11, 0x08, 0x00, 0x00, 0x00, 0x00, 0x03, 0x01, 0x22,
        0x00, 0x02, 0x11, 0x01, 0x03, 0x11, 0x01, 0xff.toByte(), 0xc4.toByte(), 0x00, 0x1f, 0x00, 0x00,
        0x01, 0x05, 0x01, 0x01, 0x01, 0x01, 0x01, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
        0x00, 0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08, 0x09, 0x0a, 0x0b, 0xff.toByte(), 0xc4.toByte(),
        0x00, 0xb5.toByte(), 0x10, 0x00, 0x02, 0x01, 0x03, 0x03, 0x02, 0x04, 0x03, 0x05, 0x05, 0x04,
        0x04, 0x00, 0x00, 0x01, 0x7d, 0x01, 0x02, 0x03, 0x00, 0x04, 0x11, 0x05, 0x12, 0x21, 0x31,
        0x41, 0x06, 0x13, 0x51, 0x61, 0x07, 0x22, 0x71, 0x14, 0x32, 0x81.toByte(), 0x91.toByte(), 0xa1.toByte(),
        0x08, 0x23, 0x42, 0xb1.toByte(), 0xc1.toByte(), 0x15, 0x52, 0xd1.toByte(), 0xf0.toByte(), 0x24,
        0x33, 0x62, 0x72, 0x82.toByte(), 0x09, 0x0a, 0x16, 0x17, 0x18, 0x19, 0x1a, 0x25, 0x26, 0x27,
        0x28, 0x29, 0x2a, 0x34, 0x35, 0x36, 0x37, 0x38, 0x39, 0x3a, 0x43, 0x44, 0x45, 0x46, 0x47,
        0x48, 0x49, 0x4a, 0x53, 0x54, 0x55, 0x56, 0x57, 0x58, 0x59, 0x5a, 0x63, 0x64, 0x65, 0x66,
        0x67, 0x68, 0x69, 0x6a, 0x73, 0x74, 0x75, 0x76, 0x77, 0x78, 0x79, 0x7a, 0x83.toByte(), 0x84.toByte(),
        0x85.toByte(), 0x86.toByte(), 0x87.toByte(), 0x88.toByte(), 0x89.toByte(), 0x8a.toByte(), 0x92.toByte(),
        0x93.toByte(), 0x94.toByte(), 0x95.toByte(), 0x96.toByte(), 0x97.toByte(), 0x98.toByte(), 0x99.toByte(),
        0x9a.toByte(), 0xa2.toByte(), 0xa3.toByte(), 0xa4.toByte(), 0xa5.toByte(), 0xa6.toByte(), 0xa7.toByte(),
        0xa8.toByte(), 0xa9.toByte(), 0xaa.toByte(), 0xb2.toByte(), 0xb3.toByte(), 0xb4.toByte(), 0xb5.toByte(),
        0xb6.toByte(), 0xb7.toByte(), 0xb8.toByte(), 0xb9.toByte(), 0xba.toByte(), 0xc2.toByte(), 0xc3.toByte(),
        0xc4.toByte(), 0xc5.toByte(), 0xc6.toByte(), 0xc7.toByte(), 0xc8.toByte(), 0xc9.toByte(), 0xca.toByte(),
        0xd2.toByte(), 0xd3.toByte(), 0xd4.toByte(), 0xd5.toByte(), 0xd6.toByte(), 0xd7.toByte(), 0xd8.toByte(),
        0xd9.toByte(), 0xda.toByte(), 0xe1.toByte(), 0xe2.toByte(), 0xe3.toByte(), 0xe4.toByte(), 0xe5.toByte(),
        0xe6.toByte(), 0xe7.toByte(), 0xe8.toByte(), 0xe9.toByte(), 0xea.toByte(), 0xf1.toByte(), 0xf2.toByte(),
        0xf3.toByte(), 0xf4.toByte(), 0xf5.toByte(), 0xf6.toByte(), 0xf7.toByte(), 0xf8.toByte(), 0xf9.toByte(),
        0xfa.toByte(), 0xff.toByte(), 0xc4.toByte(), 0x00, 0x1f, 0x01, 0x00, 0x03, 0x01, 0x01, 0x01,
        0x01, 0x01, 0x01, 0x01, 0x01, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x01, 0x02, 0x03,
        0x04, 0x05, 0x06, 0x07, 0x08, 0x09, 0x0a, 0x0b, 0xff.toByte(), 0xc4.toByte(), 0x00, 0xb5.toByte(),
        0x11, 0x00, 0x02, 0x01, 0x02, 0x04, 0x04, 0x03, 0x04, 0x07, 0x05, 0x04, 0x04, 0x00, 0x01,
        0x02, 0x77, 0x00, 0x01, 0x02, 0x03, 0x11, 0x04, 0x05, 0x21, 0x31, 0x06, 0x12, 0x41, 0x51,
        0x07, 0x61, 0x71, 0x13, 0x22, 0x32, 0x81.toByte(), 0x08, 0x14, 0x42, 0x91.toByte(), 0xa1.toByte(),
        0xb1.toByte(), 0xc1.toByte(), 0x09, 0x23, 0x33, 0x52, 0xf0.toByte(), 0x15, 0x62, 0x72, 0xd1.toByte(),
        0x0a, 0x16, 0x24, 0x34, 0xe1.toByte(), 0x25, 0xf1.toByte(), 0x17, 0x18, 0x19, 0x1a, 0x26, 0x27,
        0x28, 0x29, 0x2a, 0x35, 0x36, 0x37, 0x38, 0x39, 0x3a, 0x43, 0x44, 0x45, 0x46, 0x47, 0x48,
        0x49, 0x4a, 0x53, 0x54, 0x55, 0x56, 0x57, 0x58, 0x59, 0x5a, 0x63, 0x64, 0x65, 0x66, 0x67,
        0x68, 0x69, 0x6a, 0x73, 0x74, 0x75, 0x76, 0x77, 0x78, 0x79, 0x7a, 0x82.toByte(), 0x83.toByte(),
        0x84.toByte(), 0x85.toByte(), 0x86.toByte(), 0x87.toByte(), 0x88.toByte(), 0x89.toByte(), 0x8a.toByte(),
        0x92.toByte(), 0x93.toByte(), 0x94.toByte(), 0x95.toByte(), 0x96.toByte(), 0x97.toByte(), 0x98.toByte(),
        0x99.toByte(), 0x9a.toByte(), 0xa2.toByte(), 0xa3.toByte(), 0xa4.toByte(), 0xa5.toByte(), 0xa6.toByte(),
        0xa7.toByte(), 0xa8.toByte(), 0xa9.toByte(), 0xaa.toByte(), 0xb2.toByte(), 0xb3.toByte(), 0xb4.toByte(),
        0xb5.toByte(), 0xb6.toByte(), 0xb7.toByte(), 0xb8.toByte(), 0xb9.toByte(), 0xba.toByte(), 0xc2.toByte(),
        0xc3.toByte(), 0xc4.toByte(), 0xc5.toByte(), 0xc6.toByte(), 0xc7.toByte(), 0xc8.toByte(), 0xc9.toByte(),
        0xca.toByte(), 0xd2.toByte(), 0xd3.toByte(), 0xd4.toByte(), 0xd5.toByte(), 0xd6.toByte(), 0xd7.toByte(),
        0xd8.toByte(), 0xd9.toByte(), 0xda.toByte(), 0xe2.toByte(), 0xe3.toByte(), 0xe4.toByte(), 0xe5.toByte(),
        0xe6.toByte(), 0xe7.toByte(), 0xe8.toByte(), 0xe9.toByte(), 0xea.toByte(), 0xf2.toByte(), 0xf3.toByte(),
        0xf4.toByte(), 0xf5.toByte(), 0xf6.toByte(), 0xf7.toByte(), 0xf8.toByte(), 0xf9.toByte(), 0xfa.toByte(),
        0xff.toByte(), 0xda.toByte(), 0x00, 0x0c, 0x03, 0x01, 0x00, 0x02, 0x11, 0x03, 0x11, 0x00,
        0x3f, 0x00,
    )

    private fun normalizedId(fileId: String): String = fileId.replace("-", "")

    private fun memKey(fileId: String, targetPx: Int): String =
        "${normalizedId(fileId)}@${targetPx.coerceIn(64, MAX_THUMB_DIM)}"

    fun clearMemoryCache() {
        memoryCache.evictAll()
        missCache.evictAll()
        remoteMissCache.evictAll()
    }

    fun invalidateThumb(fileId: String) {
        val norm = normalizedId(fileId)
        val snap = memoryCache.snapshot().keys.filter { it.startsWith("$norm@") }
        snap.forEach { memoryCache.remove(it) }
        missCache.remove(norm)
        remoteMissCache.remove(norm)
    }

    fun peekMemoryThumb(fileId: String, targetPx: Int): Bitmap? {
        val bmp = memoryCache.get(memKey(fileId, targetPx))
        if (bmp != null && !bmp.isRecycled) return bmp
        return memoryCache.snapshot().entries.firstOrNull { (k, v) ->
            k.startsWith("${normalizedId(fileId)}@") && !v.isRecycled &&
                max(v.width, v.height) >= targetPx
        }?.value
    }

    /**
     * Loads an already-cached thumbnail bitmap using bounded native LRU memory cache,
     * miss cache, and concurrency semaphore. Never triggers network calls.
     */
    suspend fun loadCachedThumbBitmap(
        thumbsDir: File?,
        fileId: String,
        targetPx: Int,
        ignoreMissCache: Boolean = false,
    ): Bitmap? {
        if (thumbsDir == null) return null
        val safeTarget = targetPx.coerceIn(64, MAX_THUMB_DIM)
        val key = memKey(fileId, safeTarget)
        peekMemoryThumb(fileId, safeTarget)?.let { return it }

        val norm = normalizedId(fileId)
        if (!ignoreMissCache) {
            val missedAt = missCache.get(norm)
            if (missedAt != null && System.currentTimeMillis() - missedAt < MISS_TTL_MS) {
                return null
            }
        }

        return withContext(Dispatchers.IO) {
            decodeSemaphore.withPermit {
                peekMemoryThumb(fileId, safeTarget)?.let { return@withPermit it }
                val file = File(thumbsDir, "$norm.jpg")
                if (!file.exists() || file.length() <= 0L) {
                    missCache.put(norm, System.currentTimeMillis())
                    return@withPermit null
                }
                val bmp = runCatching { decodeThumbnailFast(file, safeTarget) }.getOrNull()
                if (bmp == null || bmp.isRecycled) {
                    // Corrupt cached JPEG — delete so it cannot crash or stay stuck forever.
                    runCatching { file.delete() }
                    missCache.put(norm, System.currentTimeMillis())
                    return@withPermit null
                }
                missCache.remove(norm)
                memoryCache.put(key, bmp)
                bmp
            }
        }
    }

    fun thumbFile(engine: DriveEngine, fileId: String): File =
        File(engine.thumbsCacheDir(), "${normalizedId(fileId)}.jpg")

    fun expandStrippedThumb(raw: ByteArray): ByteArray? {
        if (raw.size < 3 || raw[0].toInt() != 0x01) return null
        val height = (raw[1].toInt() and 0xFF) * 8
        val width = (raw[2].toInt() and 0xFF) * 8
        if (width <= 0 || height <= 0) return null
        val header = STRIPPED_JPEG_HEADER.copyOf()
        header[163] = ((height ushr 8) and 0xFF).toByte()
        header[164] = (height and 0xFF).toByte()
        header[165] = ((width ushr 8) and 0xFF).toByte()
        header[166] = (width and 0xFF).toByte()
        val out = ByteArrayOutputStream(header.size + raw.size)
        out.write(header)
        out.write(raw, 3, raw.size - 3)
        out.write(0xFF)
        out.write(0xD9)
        return out.toByteArray()
    }

    /** Reads only already-cached disk thumbnail (never triggers heavy network download). */
    fun getCachedThumbFile(engine: DriveEngine, fileId: String): File? {
        val f = thumbFile(engine, fileId)
        return f.takeIf { it.exists() && it.length() > 0L }
    }

    suspend fun saveThumbBytes(engine: DriveEngine, fileId: String, bytes: ByteArray): File =
        withContext(Dispatchers.IO) {
            val target = thumbFile(engine, fileId)
            target.parentFile?.mkdirs()
            engine.tmpCacheDir().mkdirs()
            val tmp = File(engine.tmpCacheDir(), "${target.name}_${System.nanoTime()}.tmp")
            try {
                FileOutputStream(tmp).use { it.write(bytes) }
                if (target.exists()) target.delete()
                if (!tmp.renameTo(target)) {
                    tmp.copyTo(target, overwrite = true)
                    tmp.delete()
                }
            } finally {
                if (tmp.exists()) runCatching { tmp.delete() }
            }
            invalidateThumb(fileId)
            _thumbUpdated.tryEmit(normalizedId(fileId))
            val now = System.currentTimeMillis()
            val prev = lastEvictAtMs.get()
            if (now - prev >= EVICT_INTERVAL_MS && lastEvictAtMs.compareAndSet(prev, now)) {
                runCatching { engine.evictCacheIfNeeded() }
            }
            target
        }

    fun isSameThumbId(a: String, b: String): Boolean = normalizedId(a) == normalizedId(b)

    /** True bila fetch remote terakhir gagal dalam jendela TTL — dipakai UI untuk state gagal jujur. */
    fun isRemoteMissed(fileId: String): Boolean {
        val missedAt = remoteMissCache.get(normalizedId(fileId)) ?: return false
        return System.currentTimeMillis() - missedAt < REMOTE_MISS_TTL_MS
    }

    /**
     * Antrekan fetch thumbnail di scope pipeline (detached dari komposisi tile).
     * Dedupe in-flight tetap berlaku; dispose tile tidak membatalkan download.
     * Hasil tetap lewat [ensureAutoThumb] — semaphore 3 & TTL negatif sama.
     */
    fun enqueueAutoThumb(engine: DriveEngine, fileId: String, category: FileCategory) {
        if (getCachedThumbFile(engine, fileId) != null) return
        if (isRemoteMissed(fileId)) return
        fetchScope.launch { runCatching { ensureAutoThumb(engine, fileId, category) } }
    }

    /**
     * Automatically fetches a thumbnail for gallery/list tiles when missing from disk cache.
     * Uses bounded concurrency (Semaphore 3), in-flight dedupe, and negative TTL cache.
     */
    suspend fun ensureAutoThumb(
        engine: DriveEngine,
        fileId: String,
        category: FileCategory,
    ): File? = withContext(Dispatchers.IO) {
        if (category != FileCategory.IMAGE && category != FileCategory.VIDEO && category != FileCategory.AUDIO && category != FileCategory.DOCUMENT) {
            return@withContext null
        }
        getCachedThumbFile(engine, fileId)?.let { return@withContext it }
        val norm = normalizedId(fileId)
        val missedAt = remoteMissCache.get(norm)
        if (missedAt != null && System.currentTimeMillis() - missedAt < REMOTE_MISS_TTL_MS) {
            return@withContext null
        }
        if (!inFlightAutoFetch.add(norm)) return@withContext null
        try {
            autoFetchSemaphore.withPermit {
                getCachedThumbFile(engine, fileId)?.let { return@withPermit it }
                val remote = runCatching { engine.fetchRemoteThumbnail(fileId) }.getOrNull()
                if (remote != null) {
                    val (rawBytes, isStripped) = remote
                    val finalBytes = if (isStripped) expandStrippedThumb(rawBytes) else rawBytes
                    if (finalBytes != null && finalBytes.size >= 32) {
                        val saved = saveThumbBytes(engine, fileId, finalBytes)
                        remoteMissCache.remove(norm)
                        return@withPermit saved
                    }
                }
                remoteMissCache.put(norm, System.currentTimeMillis())
                null
            }
        } finally {
            inFlightAutoFetch.remove(norm)
        }
    }

    /** Explicit user-initiated lightweight preview fetch (checks disk -> remote JPEG/strippedThumb metadata). */
    suspend fun fetchExplicitPreview(engine: DriveEngine, fileId: String): File? =
        withContext(Dispatchers.IO) {
            getCachedThumbFile(engine, fileId)?.let { return@withContext it }
            val norm = normalizedId(fileId)
            remoteMissCache.remove(norm)
            val remote = runCatching { engine.fetchRemoteThumbnail(fileId) }.getOrNull()
            if (remote != null) {
                val (rawBytes, isStripped) = remote
                val finalBytes = if (isStripped) expandStrippedThumb(rawBytes) else rawBytes
                if (finalBytes != null && finalBytes.size >= 32) {
                    return@withContext saveThumbBytes(engine, fileId, finalBytes)
                }
            }
            // Fallback to legacy stripped helper for compatibility.
            val stripped = engine.fetchLightStrippedThumb(fileId)
            if (stripped != null) {
                val expanded = expandStrippedThumb(stripped)
                if (expanded != null) {
                    return@withContext saveThumbBytes(engine, fileId, expanded)
                }
            }
            null
        }

    /** Decode safely downsampled thumbnail bitmap using RGB_565 on opaque JPEGs to halve RAM usage. */
    private fun decodeThumbnailFast(file: File, reqMaxDim: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decoded = runCatching {
                val source = ImageDecoder.createSource(file)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                    val w = info.size.width
                    val h = info.size.height
                    val largest = max(w, h)
                    if (largest > reqMaxDim && largest > 0) {
                        val ratio = reqMaxDim.toFloat() / largest.toFloat()
                        decoder.setTargetSize(
                            (w * ratio).roundToInt().coerceAtLeast(1),
                            (h * ratio).roundToInt().coerceAtLeast(1),
                        )
                    }
                    decoder.setMemorySizePolicy(ImageDecoder.MEMORY_POLICY_LOW_RAM)
                }
            }.getOrNull()
            if (decoded != null) return decoded
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqMaxDim)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
        val oriented = applyExifOrientation(decoded, file.absolutePath)
        val scaled = scaleDownIfNeeded(oriented, reqMaxDim)
        if (scaled !== oriented) oriented.recycle()
        return scaled
    }

    /** Decode safely downsampled bitmap from file (prevents OOM on 50 MP images). */
    fun decodeSampledBitmap(file: File, reqMaxDim: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decoded = runCatching {
                val source = ImageDecoder.createSource(file)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val largest = max(info.size.width, info.size.height)
                    if (largest > reqMaxDim && largest > 0) {
                        val ratio = reqMaxDim.toFloat() / largest.toFloat()
                        decoder.setTargetSize(
                            (info.size.width * ratio).roundToInt().coerceAtLeast(1),
                            (info.size.height * ratio).roundToInt().coerceAtLeast(1),
                        )
                    }
                }
            }.getOrNull()
            if (decoded != null) return decoded
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqMaxDim)
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
        return applyExifOrientation(decoded, file.absolutePath)
    }

    fun decodeImageDimensions(file: File): Pair<Int, Int> {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        return bounds.outWidth.coerceAtLeast(0) to bounds.outHeight.coerceAtLeast(0)
    }

    suspend fun generateFromLocalFile(file: File, fileName: String, mimeType: String): GeneratedThumb? =
        withContext(Dispatchers.IO) {
            decodeSemaphore.withPermit {
                generateFromLocalFileUnlocked(file, fileName, mimeType)
            }
        }

    suspend fun generateFromUri(context: Context, uri: Uri, fileName: String, mimeType: String): GeneratedThumb? =
        withContext(Dispatchers.IO) {
            decodeSemaphore.withPermit {
                val ext = MediaMimeHelper.extOf(fileName)
                if (mimeType.startsWith("video/") || ext in VIDEO_EXTS) {
                    return@withPermit extractVideoThumb { it.setDataSource(context, uri) }
                }
                if (mimeType.startsWith("audio/") || ext in AUDIO_EXTS) {
                    return@withPermit extractAudioArtThumb { it.setDataSource(context, uri) }
                }
                val tmp = File(context.cacheDir, "thumb_src_${System.nanoTime()}.${ext.ifEmpty { "bin" }}")
                try {
                    // Only copy up to 48 MiB for upload thumbnailing to keep UX snappy on huge files.
                    val copiedComplete = context.contentResolver.openInputStream(uri)?.use { input ->
                        copyBounded(input, tmp, maxBytes = 48L * 1024L * 1024L)
                    } ?: return@withPermit null
                    if (!copiedComplete) return@withPermit null
                    generateFromLocalFileUnlocked(tmp, fileName, mimeType)
                } finally {
                    runCatching { tmp.delete() }
                }
            }
        }

    private suspend fun generateFromLocalFileUnlocked(file: File, fileName: String, mimeType: String): GeneratedThumb? =
        runCatching {
            val ext = MediaMimeHelper.extOf(fileName)
            when {
                mimeType.startsWith("image/") || ext in IMAGE_EXTS -> {
                    val (w, h) = decodeImageDimensions(file)
                    val bmp = decodeSampledBitmap(file, MAX_THUMB_DIM) ?: return@runCatching null
                    val scaled = scaleDownIfNeeded(bmp, MAX_THUMB_DIM)
                    val bytes = compressJpeg(scaled)
                    val outW = if (w > 0) w else scaled.width
                    val outH = if (h > 0) h else scaled.height
                    if (scaled !== bmp) scaled.recycle()
                    bmp.recycle()
                    GeneratedThumb(bytes, outW, outH)
                }
                mimeType.startsWith("video/") || ext in VIDEO_EXTS -> {
                    extractVideoThumb { it.setDataSource(file.absolutePath) }
                }
                mimeType.startsWith("audio/") || ext in AUDIO_EXTS -> {
                    extractAudioArtThumb { it.setDataSource(file.absolutePath) }
                }
                ext == "pdf" || mimeType == "application/pdf" -> {
                    renderPdfFirstPageThumb(file)
                }
                else -> {
                    val coverBytes = CoverExtractor.extractCoverBytes(fileName) { file.inputStream() }
                        ?: return@runCatching null
                    val bmp = decodeSampledBytes(coverBytes, MAX_THUMB_DIM) ?: return@runCatching null
                    val scaled = scaleDownIfNeeded(bmp, MAX_THUMB_DIM)
                    val jpeg = compressJpeg(scaled)
                    val w = scaled.width
                    val h = scaled.height
                    if (scaled !== bmp) scaled.recycle()
                    bmp.recycle()
                    GeneratedThumb(jpeg, w, h)
                }
            }
        }.getOrNull()

    private fun extractVideoThumb(bindSource: (MediaMetadataRetriever) -> Unit): GeneratedThumb? {
        val retriever = MediaMetadataRetriever()
        return try {
            bindSource(retriever)
            val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val timeUs = minOf(durMs * 1000L / 4L, 2_000_000L)
            val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && rawW > 0 && rawH > 0) {
                val ratio = (MAX_THUMB_DIM.toFloat() / max(rawW, rawH)).coerceAtMost(1f)
                val targetW = (rawW * ratio).roundToInt().coerceAtLeast(64)
                val targetH = (rawH * ratio).roundToInt().coerceAtLeast(64)
                runCatching {
                    retriever.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, targetW, targetH)
                }.getOrNull() ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } else {
                retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } ?: retriever.frameAtTime ?: return null
            val displayW = if (rot == 90 || rot == 270) {
                if (rawH > 0) rawH else frame.width
            } else {
                if (rawW > 0) rawW else frame.width
            }
            val displayH = if (rot == 90 || rot == 270) {
                if (rawW > 0) rawW else frame.height
            } else {
                if (rawH > 0) rawH else frame.height
            }
            val scaled = scaleDownIfNeeded(frame, MAX_THUMB_DIM)
            val bytes = compressJpeg(scaled)
            if (scaled !== frame) scaled.recycle()
            frame.recycle()
            GeneratedThumb(bytes, displayW, displayH, durMs / 1000.0)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun extractAudioArtThumb(bindSource: (MediaMetadataRetriever) -> Unit): GeneratedThumb? {
        val retriever = MediaMetadataRetriever()
        return try {
            bindSource(retriever)
            val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val artBytes = retriever.embeddedPicture ?: return null
            val bmp = decodeSampledBytes(artBytes, MAX_THUMB_DIM) ?: return null
            val scaled = scaleDownIfNeeded(bmp, MAX_THUMB_DIM)
            val bytes = compressJpeg(scaled)
            val w = scaled.width
            val h = scaled.height
            if (scaled !== bmp) scaled.recycle()
            bmp.recycle()
            GeneratedThumb(bytes, w, h, durMs / 1000.0)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private suspend fun renderPdfFirstPageThumb(pdfFile: File): GeneratedThumb? =
        PdfRenderLock.withPdfLock {
            var pfd: ParcelFileDescriptor? = null
            var renderer: PdfRenderer? = null
            try {
                pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
                renderer = PdfRenderer(pfd)
                if (renderer.pageCount <= 0) return@withPdfLock null
                val page = renderer.openPage(0)
                try {
                    val ratio = MAX_THUMB_DIM.toFloat() / max(page.width, page.height).coerceAtLeast(1)
                    val w = (page.width * ratio).roundToInt().coerceIn(64, MAX_THUMB_DIM)
                    val h = (page.height * ratio).roundToInt().coerceIn(64, MAX_THUMB_DIM)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    val bytes = compressJpeg(bmp)
                    bmp.recycle()
                    GeneratedThumb(bytes, w, h)
                } finally {
                    page.close()
                }
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { renderer?.close() }
                runCatching { pfd?.close() }
            }
        }

    private fun decodeSampledBytes(data: ByteArray, reqMaxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqMaxDim)
        }
        return BitmapFactory.decodeByteArray(data, 0, data.size, opts)
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqMaxDim: Int): Int {
        var sample = 1
        val largest = max(width, height)
        while (largest / sample > reqMaxDim * 2) {
            sample *= 2
        }
        return sample
    }

    private fun scaleDownIfNeeded(bmp: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bmp.width, bmp.height)
        if (largest <= maxDim) return bmp
        val ratio = maxDim.toFloat() / largest.toFloat()
        val w = (bmp.width * ratio).roundToInt().coerceAtLeast(1)
        val h = (bmp.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bmp, w, h, true)
    }

    private fun compressJpeg(bmp: Bitmap): ByteArray {
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
        return out.toByteArray()
    }

    private fun applyExifOrientation(bmp: Bitmap, path: String): Bitmap {
        val orientation = runCatching {
            ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
            else -> return bmp
        }
        return runCatching {
            val transformed = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
            if (transformed !== bmp) bmp.recycle()
            transformed
        }.getOrDefault(bmp)
    }

    private fun copyBounded(input: InputStream, dst: File, maxBytes: Long): Boolean {
        val buf = ByteArray(16 * 1024)
        var total = 0L
        FileOutputStream(dst).use { out ->
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                total += n
                if (total > maxBytes) {
                    runCatching { out.flush() }
                    runCatching { dst.delete() }
                    return false
                }
                out.write(buf, 0, n)
            }
        }
        return true
    }

    /** Ensure thumbnail cache category exists for accounting. */
    fun cacheCategory(): CacheCategory = CacheCategory.THUMBNAIL
}
