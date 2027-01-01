/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Loader artwork musik natif tanpa library gambar tambahan: LruCache RAM + disk cache berbatas 40 MiB (cacheDir/music_art), wajib HTTPS dengan batas unduhan 8 MiB, otomatis upgrade thumbnail lh3.googleusercontent ke 544×544 biar tajam, plus ekstraktor palet warna dominan/kedua/aksen buat backdrop ambient ala Aeri Kawarp & BitChord.
 */

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

@Immutable
data class ArtworkPalette(
    val dominant: Color = Color(0xFF1F2B48),
    val secondColor: Color = Color(0xFF425CA8),
    val accent: Color = Color(0xFF6B8AFF),
    val deep: Color = Color(0xFF0A0D16),
)

object MusicArtworkLoader {
    // Ukuran cache dalam KB beneran (sizeOf = byteCount bitmap): 64 entri hitungan lama
    // bisa numpuk ~64 MB bitmap 512px di RAM dan OOM di HP kelas bawah.
    private val memoryCache = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 1024L / 8L).toInt().coerceIn(2_048, 16_384),
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.byteCount / 1024).coerceAtLeast(1)
    }
    private val paletteCache = LruCache<String, ArtworkPalette>(64)

    @Volatile private var maxDiskCacheBytes: Long = 40L * 1024L * 1024L

    fun setMaxDiskCacheMb(mb: Int) {
        maxDiskCacheBytes = mb.coerceIn(10, 250).toLong() * 1024L * 1024L
    }

    fun enforceDiskCacheLimit(cacheDir: File) {
        val dir = File(cacheDir, "music_art")
        if (dir.exists()) trimDiskCacheIfNeeded(dir)
    }

    fun getDiskCacheBytes(cacheDir: File): Long {
        val dir = File(cacheDir, "music_art")
        if (!dir.exists()) return 0L
        return dir.listFiles()?.sumOf { it.length() } ?: 0L
    }

    fun clearCache(cacheDir: File) {
        memoryCache.evictAll()
        paletteCache.evictAll()
        val dir = File(cacheDir, "music_art")
        if (dir.exists()) {
            dir.listFiles()?.forEach { runCatching { it.delete() } }
        }
    }

    fun upgradeArtworkUrl(rawUrl: String?): String? {
        val raw = rawUrl?.trim() ?: return null
        val u = when {
            raw.startsWith("https://", ignoreCase = true) -> raw
            raw.startsWith("http://", ignoreCase = true) -> "https://" + raw.substring(7)
            else -> return null
        }
        return when {
            u.contains("googleusercontent.com") || u.contains("ggpht.com") -> {
                u.replace(Regex("=w\\d+-h\\d+[^/?&]*"), "=w544-h544-l90-rj")
                    .replace(Regex("=s\\d+[^/?&]*"), "=s544")
            }
            u.contains("i.ytimg.com/vi/") && u.contains("/default.jpg") -> {
                u.replace("/default.jpg", "/hqdefault.jpg")
            }
            else -> u
        }
    }

    private fun hashKey(url: String): String {
        val md = MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
        return md.take(12).joinToString("") { "%02x".format(it) }
    }

    suspend fun load(cacheDir: File, rawUrl: String?): Bitmap? {
        val url = upgradeArtworkUrl(rawUrl) ?: return null
        val key = hashKey(url)
        memoryCache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            val artDir = File(cacheDir, "music_art").apply { mkdirs() }
            val diskFile = File(artDir, "$key.img")
            val fromDisk = if (diskFile.exists() && diskFile.length() > 100L) {
                runCatching {
                    diskFile.setLastModified(System.currentTimeMillis())
                    decodeSampled(diskFile.readBytes())
                }.getOrNull()
            } else {
                null
            }
            if (fromDisk != null) {
                memoryCache.put(key, fromDisk)
                return@withContext fromDisk
            }

            val bytes = runCatching {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 10000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Android 14; Mobile) Vaultline/1.0")
                }
                try {
                    if (conn.responseCode !in 200..299) null
                    else {
                        val out = java.io.ByteArrayOutputStream()
                        val buf = ByteArray(8192)
                        var total = 0
                        val maxBytes = 8 * 1024 * 1024
                        conn.inputStream.use { input ->
                            while (true) {
                                val n = input.read(buf)
                                if (n <= 0) break
                                total += n
                                if (total > maxBytes) return@use null
                                out.write(buf, 0, n)
                            }
                            out.toByteArray()
                        }
                    }
                } finally {
                    conn.disconnect()
                }
            }.getOrNull() ?: return@withContext null

            val bmp = runCatching { decodeSampled(bytes) }.getOrNull() ?: return@withContext null
            runCatching {
                diskFile.writeBytes(bytes)
                trimDiskCacheIfNeeded(artDir)
            }
            memoryCache.put(key, bmp)
            bmp
        }
    }

    private fun trimDiskCacheIfNeeded(dir: File) {
        val limit = maxDiskCacheBytes
        val files = dir.listFiles()?.toList() ?: return
        var total = files.sumOf { it.length() }
        if (total <= limit) return
        val oldestFirst = files.sortedBy { it.lastModified() }
        for (f in oldestFirst) {
            if (total <= (limit * 3L) / 4L) break
            val len = f.length()
            if (f.delete()) total -= len
        }
    }

    suspend fun loadPalette(cacheDir: File, rawUrl: String?): ArtworkPalette {
        val url = upgradeArtworkUrl(rawUrl) ?: return ArtworkPalette()
        val key = hashKey(url)
        paletteCache.get(key)?.let { return it }
        val bmp = load(cacheDir, url) ?: return ArtworkPalette()
        return withContext(Dispatchers.Default) {
            val extracted = extractPalette(bmp)
            paletteCache.put(key, extracted)
            extracted
        }
    }

    private fun extractPalette(bitmap: Bitmap): ArtworkPalette {
        val scaled = Bitmap.createScaledBitmap(bitmap, 28, 28, true)
        val hsv = FloatArray(3)
        var rWeighted = 0f
        var gWeighted = 0f
        var bWeighted = 0f
        var wTotal = 0f

        var bestSatScore = -1f
        var accentColor = android.graphics.Color.rgb(122, 162, 255)
        var secondScore = -1f
        var secondColor = android.graphics.Color.rgb(66, 92, 168)

        for (y in 0 until scaled.height) {
            for (x in 0 until scaled.width) {
                val px = scaled.getPixel(x, y)
                val r = android.graphics.Color.red(px)
                val g = android.graphics.Color.green(px)
                val b = android.graphics.Color.blue(px)

                android.graphics.Color.RGBToHSV(r, g, b, hsv)
                val sat = hsv[1]
                val valB = hsv[2]
                // Weight pixels by saturation so dark backgrounds (e.g. black covers) don't drown out vibrant highlights
                val weight = if (valB > 0.08f) 0.12f + sat * sat * 2.4f else 0.02f
                rWeighted += r * weight
                gWeighted += g * weight
                bWeighted += b * weight
                wTotal += weight

                if (valB in 0.22f..0.96f && sat > 0.25f) {
                    val score = sat * 1.6f + (1f - kotlin.math.abs(valB - 0.65f)) * 0.8f
                    if (score > bestSatScore) {
                        secondScore = bestSatScore
                        secondColor = accentColor
                        bestSatScore = score
                        accentColor = px
                    } else if (score > secondScore) {
                        secondScore = score
                        secondColor = px
                    }
                }
            }
        }
        if (scaled !== bitmap) scaled.recycle()

        val avgR = (rWeighted / wTotal.coerceAtLeast(0.01f)).toInt().coerceIn(0, 255)
        val avgG = (gWeighted / wTotal.coerceAtLeast(0.01f)).toInt().coerceIn(0, 255)
        val avgB = (bWeighted / wTotal.coerceAtLeast(0.01f)).toInt().coerceIn(0, 255)

        val domSource = if (bestSatScore > 0.8f) accentColor else android.graphics.Color.rgb(avgR, avgG, avgB)
        android.graphics.Color.colorToHSV(domSource, hsv)
        val domH = hsv[0]
        val domS = hsv[1].coerceIn(0.28f, 0.72f)
        val domInt = android.graphics.Color.HSVToColor(floatArrayOf(domH, domS, 0.30f))
        val deepInt = android.graphics.Color.HSVToColor(floatArrayOf(domH, domS.coerceAtMost(0.58f), 0.07f))

        android.graphics.Color.colorToHSV(secondColor, hsv)
        val secInt = android.graphics.Color.HSVToColor(
            floatArrayOf(hsv[0], hsv[1].coerceIn(0.32f, 0.78f), hsv[2].coerceIn(0.34f, 0.72f)),
        )
        android.graphics.Color.colorToHSV(accentColor, hsv)
        val accInt = android.graphics.Color.HSVToColor(
            floatArrayOf(hsv[0], hsv[1].coerceIn(0.45f, 0.88f), hsv[2].coerceIn(0.62f, 0.94f)),
        )
        return ArtworkPalette(
            dominant = Color(domInt),
            secondColor = Color(secInt),
            accent = Color(accInt),
            deep = Color(deepInt),
        )
    }

    private fun decodeSampled(bytes: ByteArray, maxDim: Int = 512): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxSide / sample > maxDim) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }
}

@Composable
fun MusicArtwork(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    iconSize: Dp = 24.dp,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val context = LocalContext.current
    var bitmap by remember(url) { mutableStateOf<Bitmap?>(null) }
    var shownForUrl by remember(url) { mutableStateOf(false) }

    LaunchedEffect(url) {
        var attempts = 0
        while (attempts < 3) {
            bitmap = MusicArtworkLoader.load(context.cacheDir, url)
            if (bitmap != null) break
            attempts++
            if (attempts < 3) kotlinx.coroutines.delay(700L)
        }
        shownForUrl = true
    }
    val fadeAlpha by animateFloatAsState(
        targetValue = if (shownForUrl && bitmap != null) 1f else 0f,
        animationSpec = tween(220),
        label = "artwork_fade",
    )

    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        val current = bitmap
        if (current != null) {
            Image(
                bitmap = current.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize().alpha(fadeAlpha),
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.MusicNote,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(iconSize),
            )
        }
    }
}
