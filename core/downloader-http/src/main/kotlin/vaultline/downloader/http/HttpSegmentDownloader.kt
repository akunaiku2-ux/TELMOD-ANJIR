/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.downloader.http

/**
 * Mesin download HTTP/HTTPS multi-segmen pure Kotlin ala aria2: probe HEAD/Range, parser nama RFC 5987, work-stealing dinamis (>2 MiB), guard anti-SSRF per redirect, token-bucket limit, verifikasi SHA-256, plus mode pipe langsung ke sink tanpa nyimpen file utuh di HP.
 */

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import vaultline.model.DownloadSegmentRecord
import vaultline.model.PathSanitizer
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URI
import java.net.URL
import java.net.URLDecoder
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale
import kotlin.random.Random

data class HttpProbeResult(
    val finalUrl: String,
    val contentLength: Long,
    val supportsRanges: Boolean,
    val etag: String?,
    val lastModified: String?,
    val suggestedFileName: String,
    val contentType: String?,
)

data class HttpDownloadRequest(
    val taskId: String,
    val url: String,
    val targetFile: File,
    val connections: Int = 4,
    val allowLan: Boolean = false,
    val expectedChecksum: String? = null,
    val checksumAlg: String? = null,
    val speedLimitBps: Long = 0L,
    val existingEtag: String? = null,
    val existingLastModified: String? = null,
    val existingSegments: List<DownloadSegmentRecord> = emptyList(),
    val proxy: Proxy? = null,
    val maxRedirects: Int = 8,
    val connectTimeoutMs: Int = 15_000,
    val readTimeoutMs: Int = 20_000,
)

data class HttpDownloadResult(
    val finalUrl: String,
    val fileName: String,
    val totalBytes: Long,
    val etag: String?,
    val lastModified: String?,
    val sha256Hex: String,
    val resetDueToRemoteChange: Boolean,
)

class SsrfBlockedException(message: String) : SecurityException(message)

object SsrfGuard {
    fun validateAndResolveUrl(rawUrl: String, allowLan: Boolean): URI {
        val uri = try {
            URI(rawUrl.trim())
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid URL: ${e.message}")
        }
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        if (scheme != "http" && scheme != "https") {
            throw SsrfBlockedException("Blocked non-HTTP scheme: ${scheme ?: "none"}")
        }
        val host = uri.host?.trim()?.trim('[', ']')
        if (host.isNullOrEmpty()) {
            throw IllegalArgumentException("URL missing host")
        }
        if (!allowLan) {
            val lowerHost = host.lowercase(Locale.ROOT)
            if (lowerHost == "localhost" || lowerHost.endsWith(".localhost") || lowerHost.endsWith(".local")) {
                throw SsrfBlockedException("Blocked loopback/local host: $host")
            }
            val resolved = try {
                InetAddress.getAllByName(host)
            } catch (e: Exception) {
                throw IllegalArgumentException("Cannot resolve host '$host': ${e.message}")
            }
            for (addr in resolved) {
                if (isBlockedAddress(addr)) {
                    throw SsrfBlockedException("Blocked private/loopback/metadata IP: ${addr.hostAddress}")
                }
            }
        }
        return uri
    }

    fun isBlockedAddress(addr: InetAddress): Boolean {
        if (addr.isAnyLocalAddress || addr.isLoopbackAddress || addr.isLinkLocalAddress || addr.isMulticastAddress) {
            return true
        }
        if (addr.isSiteLocalAddress) return true
        if (addr is Inet4Address) {
            val b = addr.address
            val o0 = b[0].toInt() and 0xFF
            val o1 = b[1].toInt() and 0xFF
            // 0.0.0.0/8, 10.0.0.0/8, 100.64.0.0/10 (CGNAT), 127.0.0.0/8, 169.254.0.0/16 (metadata), 172.16.0.0/12, 192.168.0.0/16
            if (o0 == 0 || o0 == 10 || o0 == 127) return true
            if (o0 == 100 && o1 in 64..127) return true
            if (o0 == 169 && o1 == 254) return true
            if (o0 == 172 && o1 in 16..31) return true
            if (o0 == 192 && o1 == 168) return true
        } else if (addr is Inet6Address) {
            val b = addr.address
            val first = b[0].toInt() and 0xFF
            // fc00::/7 unique local addresses
            if ((first and 0xFE) == 0xFC) return true
            // IPv4-mapped IPv6 ::ffff:a.b.c.d
            val isMapped = (0..9).all { b[it] == 0.toByte() } &&
                b[10] == 0xFF.toByte() && b[11] == 0xFF.toByte()
            if (isMapped) {
                val v4 = InetAddress.getByAddress(b.copyOfRange(12, 16))
                if (isBlockedAddress(v4)) return true
            }
        }
        return false
    }
}

object ContentDispositionParser {
    private val extRegex = Regex("""filename\*\s*=\s*([^']*)'[^']*'([^;\r\n]+)""", RegexOption.IGNORE_CASE)
    private val basicRegex = Regex("""filename\s*=\s*(?:"([^"]*)"|([^;\r\n]+))""", RegexOption.IGNORE_CASE)

    fun extractFileName(header: String?, fallbackUrl: String): String {
        if (!header.isNullOrBlank()) {
            val ext = extRegex.find(header)
            if (ext != null) {
                val charsetName = ext.groupValues[1].ifBlank { "UTF-8" }
                val rawEncoded = ext.groupValues[2].trim().trim('"')
                val decoded = runCatching {
                    URLDecoder.decode(rawEncoded, charsetName)
                }.getOrElse {
                    runCatching { URLDecoder.decode(rawEncoded, StandardCharsets.UTF_8.name()) }.getOrDefault(rawEncoded)
                }
                return PathSanitizer.sanitizeFileName(decoded)
            }
            val basic = basicRegex.find(header)
            if (basic != null) {
                val candidate = basic.groupValues[1].ifEmpty { basic.groupValues[2] }.trim()
                if (candidate.isNotEmpty()) {
                    return PathSanitizer.sanitizeFileName(candidate)
                }
            }
        }
        val path = runCatching { URI(fallbackUrl).path }.getOrNull().orEmpty()
        val last = path.substringAfterLast('/')
        val decodedLast = runCatching { URLDecoder.decode(last, StandardCharsets.UTF_8.name()) }.getOrDefault(last)
        return PathSanitizer.sanitizeFileName(decodedLast, fallback = "download.bin")
    }
}

class TokenBucketLimiter(private val bytesPerSecond: Long) {
    private val mutex = Mutex()
    private var tokens: Double = bytesPerSecond.toDouble()
    private var lastRefillNs: Long = System.nanoTime()

    suspend fun acquire(bytes: Int) {
        if (bytesPerSecond <= 0L || bytes <= 0) return
        val waitMs = mutex.withLock {
            val now = System.nanoTime()
            val elapsedSec = (now - lastRefillNs).coerceAtLeast(0L) / 1_000_000_000.0
            lastRefillNs = now
            tokens = minOf(bytesPerSecond.toDouble(), tokens + elapsedSec * bytesPerSecond.toDouble())
            tokens -= bytes
            if (tokens >= 0.0) 0L else ((-tokens / bytesPerSecond.toDouble()) * 1000.0).toLong().coerceAtLeast(1L)
        }
        if (waitMs > 0L) delay(waitMs)
    }
}

object SegmentWorkPlanner {
    const val MIN_STEAL_SPLIT_BYTES: Long = 2L * 1024L * 1024L

    fun planInitialSegments(taskId: String, totalBytes: Long, connections: Int, supportsRanges: Boolean): List<DownloadSegmentRecord> {
        if (totalBytes <= 0L) {
            return listOf(DownloadSegmentRecord(taskId, 0, 0L, -1L, 0L, completed = false))
        }
        val segCount = if (!supportsRanges || totalBytes < 512L * 1024L) 1 else connections.coerceIn(1, 16)
        val baseSize = totalBytes / segCount
        val out = ArrayList<DownloadSegmentRecord>(segCount)
        var cursor = 0L
        for (i in 0 until segCount) {
            val end = if (i == segCount - 1) totalBytes - 1L else cursor + baseSize - 1L
            out.add(
                DownloadSegmentRecord(
                    taskId = taskId,
                    segmentIndex = i,
                    startOffset = cursor,
                    endInclusive = end,
                    downloadedOffset = cursor,
                    completed = false,
                ),
            )
            cursor = end + 1L
        }
        return out
    }

    /**
     * Dynamic work-stealing: splits the longest remaining segment if > 2 MiB and returns the new stolen segment.
     */
    fun stealWork(taskId: String, segments: MutableList<DownloadSegmentRecord>): DownloadSegmentRecord? {
        var bestIdx = -1
        var bestRemain = 0L
        for (i in segments.indices) {
            val seg = segments[i]
            if (seg.completed || seg.endInclusive < 0L) continue
            val remain = seg.endInclusive - seg.downloadedOffset + 1L
            if (remain > bestRemain) {
                bestRemain = remain
                bestIdx = i
            }
        }
        if (bestIdx < 0 || bestRemain <= MIN_STEAL_SPLIT_BYTES) return null
        val target = segments[bestIdx]
        val splitOffset = target.downloadedOffset + (bestRemain / 2L)
        if (splitOffset <= target.downloadedOffset || splitOffset > target.endInclusive) return null
        val oldEnd = target.endInclusive
        segments[bestIdx] = target.copy(endInclusive = splitOffset - 1L)
        val nextIndex = (segments.maxOfOrNull { it.segmentIndex } ?: -1) + 1
        val stolen = DownloadSegmentRecord(
            taskId = taskId,
            segmentIndex = nextIndex,
            startOffset = splitOffset,
            endInclusive = oldEnd,
            downloadedOffset = splitOffset,
            completed = false,
        )
        segments.add(stolen)
        return stolen
    }
}

class HttpSegmentDownloader(
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    suspend fun probe(
        rawUrl: String,
        allowLan: Boolean = false,
        proxy: Proxy? = null,
        maxRedirects: Int = 8,
        connectTimeoutMs: Int = 15_000,
        readTimeoutMs: Int = 20_000,
    ): HttpProbeResult = withContext(Dispatchers.IO) {
        val (conn, finalUrl) = openWithSafeRedirects(rawUrl, "HEAD", allowLan, proxy, maxRedirects, connectTimeoutMs, readTimeoutMs)
        try {
            val code = conn.responseCode
            if (code == 400 || code == 403 || code == 405 || code == 501) {
                conn.disconnect()
                return@withContext probeViaGetRangeZero(finalUrl, allowLan, proxy, maxRedirects, connectTimeoutMs, readTimeoutMs)
            }
            if (code !in 200..299) {
                error("HTTP probe failed with status $code for $finalUrl")
            }
            val length = conn.contentLengthLong
            val acceptRanges = conn.getHeaderField("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true
            val etag = conn.getHeaderField("ETag")?.trim()
            val lastMod = conn.getHeaderField("Last-Modified")?.trim()
            val disp = conn.getHeaderField("Content-Disposition")
            val name = ContentDispositionParser.extractFileName(disp, finalUrl)
            HttpProbeResult(
                finalUrl = finalUrl,
                contentLength = length,
                supportsRanges = acceptRanges && length > 0L,
                etag = etag,
                lastModified = lastMod,
                suggestedFileName = name,
                contentType = conn.contentType,
            )
        } finally {
            conn.disconnect()
        }
    }

    private fun probeViaGetRangeZero(
        rawUrl: String,
        allowLan: Boolean,
        proxy: Proxy?,
        maxRedirects: Int,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
    ): HttpProbeResult {
        val (conn, finalUrl) = openWithSafeRedirects(
            rawUrl,
            "GET",
            allowLan,
            proxy,
            maxRedirects,
            connectTimeoutMs,
            readTimeoutMs,
            extraHeaders = mapOf("Range" to "bytes=0-0"),
        )
        try {
            val code = conn.responseCode
            if (code != 206 && code !in 200..299) {
                error("HTTP GET probe failed with status $code for $finalUrl")
            }
            val contentRange = conn.getHeaderField("Content-Range")
            val totalFromRange = contentRange?.substringAfter('/')?.trim()?.toLongOrNull()
            val length = totalFromRange ?: conn.contentLengthLong
            val supportsRanges = code == 206 && length > 0L
            val name = ContentDispositionParser.extractFileName(conn.getHeaderField("Content-Disposition"), finalUrl)
            return HttpProbeResult(
                finalUrl = finalUrl,
                contentLength = length,
                supportsRanges = supportsRanges,
                etag = conn.getHeaderField("ETag")?.trim(),
                lastModified = conn.getHeaderField("Last-Modified")?.trim(),
                suggestedFileName = name,
                contentType = conn.contentType,
            )
        } finally {
            conn.disconnect()
        }
    }

    suspend fun download(
        request: HttpDownloadRequest,
        onProgress: suspend (doneBytes: Long, totalBytes: Long, segments: List<DownloadSegmentRecord>) -> Unit = { _, _, _ -> },
        isPaused: () -> Boolean = { false },
    ): HttpDownloadResult = withContext(Dispatchers.IO) {
        val probe = probe(
            rawUrl = request.url,
            allowLan = request.allowLan,
            proxy = request.proxy,
            maxRedirects = request.maxRedirects,
            connectTimeoutMs = request.connectTimeoutMs,
            readTimeoutMs = request.readTimeoutMs,
        )
        val remoteChanged = (request.existingEtag != null && probe.etag != null && request.existingEtag != probe.etag) ||
            (request.existingLastModified != null && probe.lastModified != null && request.existingLastModified != probe.lastModified)

        val partFile = File(request.targetFile.parentFile, "${request.targetFile.name}.tdpart")
        partFile.parentFile?.mkdirs()

        val segMutex = Mutex()
        val segments = ArrayList<DownloadSegmentRecord>()
        if (remoteChanged || request.existingSegments.isEmpty() || !partFile.exists()) {
            if (partFile.exists()) partFile.delete()
            segments.addAll(SegmentWorkPlanner.planInitialSegments(request.taskId, probe.contentLength, request.connections, probe.supportsRanges))
        } else {
            segments.addAll(request.existingSegments)
        }

        if (probe.contentLength > 0L) {
            RandomAccessFile(partFile, "rw").use { raf ->
                if (raf.length() != probe.contentLength) raf.setLength(probe.contentLength)
            }
        }

        val limiter = TokenBucketLimiter(request.speedLimitBps)
        val workers = if (probe.supportsRanges && probe.contentLength > 0L) request.connections.coerceIn(1, 16) else 1
        var lastPersistMs = 0L

        RandomAccessFile(partFile, "rw").use { raf ->
            val channel = raf.channel
            val writeMutex = Mutex()

            coroutineScope {
                val jobs = (0 until workers).map {
                    async(Dispatchers.IO) {
                        val claimed = HashSet<Int>()
                        while (!isPaused()) {
                            val seg = segMutex.withLock {
                                val next = segments.firstOrNull { !it.completed && it.segmentIndex !in claimed }
                                    ?: SegmentWorkPlanner.stealWork(request.taskId, segments)
                                next?.also { claimed.add(it.segmentIndex) }
                            } ?: break

                            downloadSingleSegmentWithRetry(
                                url = probe.finalUrl,
                                seg = seg,
                                request = request,
                                supportsRanges = probe.supportsRanges,
                                channel = channel,
                                writeMutex = writeMutex,
                                limiter = limiter,
                                isPaused = isPaused,
                                onAdvance = { newOffset, done ->
                                    val snapshot = segMutex.withLock {
                                        val idx = segments.indexOfFirst { it.segmentIndex == seg.segmentIndex }
                                        if (idx >= 0) {
                                            segments[idx] = segments[idx].copy(downloadedOffset = newOffset, completed = done)
                                        }
                                        val now = clockMs()
                                        if (done || now - lastPersistMs >= 300L) {
                                            lastPersistMs = now
                                            val totalDone = segments.sumOf { (it.downloadedOffset - it.startOffset).coerceAtLeast(0L) }
                                            totalDone to segments.toList()
                                        } else {
                                            null
                                        }
                                    }
                                    if (snapshot != null) {
                                        onProgress(snapshot.first, probe.contentLength, snapshot.second)
                                    }
                                },
                            )
                            segMutex.withLock {
                                claimed.remove(seg.segmentIndex)
                            }
                        }
                    }
                }
                jobs.awaitAll()
            }
        }

        if (isPaused()) {
            throw CancellationException("Download paused by user")
        }

        val shaHex = computeSha256(partFile)
        val expected = request.expectedChecksum?.trim()?.lowercase(Locale.ROOT)
        if (!expected.isNullOrEmpty() && (request.checksumAlg.isNullOrEmpty() || request.checksumAlg.equals("sha-256", ignoreCase = true) || request.checksumAlg.equals("sha256", ignoreCase = true))) {
            if (!MessageDigest.isEqual(shaHex.toByteArray(), expected.toByteArray())) {
                error("Checksum mismatch: expected $expected, got $shaHex")
            }
        }

        if (request.targetFile.exists()) request.targetFile.delete()
        if (!partFile.renameTo(request.targetFile)) {
            partFile.copyTo(request.targetFile, overwrite = true)
            partFile.delete()
        }
        val finalSize = request.targetFile.length()
        HttpDownloadResult(
            finalUrl = probe.finalUrl,
            fileName = probe.suggestedFileName,
            totalBytes = if (probe.contentLength > 0L) probe.contentLength else finalSize,
            etag = probe.etag,
            lastModified = probe.lastModified,
            sha256Hex = shaHex,
            resetDueToRemoteChange = remoteChanged,
        )
    }

    /**
     * Direct Pipe Stream-Upload: streams incoming HTTP bytes directly into a consumer (512 KiB slices)
     * without writing the entire file to local phone storage.
     */
    suspend fun streamDirectToSink(
        rawUrl: String,
        allowLan: Boolean = false,
        proxy: Proxy? = null,
        speedLimitBps: Long = 0L,
        chunkSize: Int = 512 * 1024,
        onChunk: suspend (sliceIndex: Int, bytes: ByteArray, totalRead: Long) -> Unit,
    ): Long = withContext(Dispatchers.IO) {
        val (conn, _) = openWithSafeRedirects(rawUrl, "GET", allowLan, proxy, 8, 15_000, 30_000)
        try {
            val code = conn.responseCode
            if (code !in 200..299) error("Direct pipe HTTP error: $code")
            val limiter = TokenBucketLimiter(speedLimitBps)
            val buffer = ByteArray(chunkSize.coerceIn(64 * 1024, 512 * 1024))
            var sliceIdx = 0
            var total = 0L
            conn.inputStream.use { input ->
                var filled = 0
                while (true) {
                    val read = input.read(buffer, filled, buffer.size - filled)
                    if (read < 0) break
                    filled += read
                    total += read
                    limiter.acquire(read)
                    if (filled == buffer.size) {
                        onChunk(sliceIdx++, buffer.copyOf(), total)
                        filled = 0
                    }
                }
                if (filled > 0) {
                    onChunk(sliceIdx, buffer.copyOf(filled), total)
                }
            }
            total
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun downloadSingleSegmentWithRetry(
        url: String,
        seg: DownloadSegmentRecord,
        request: HttpDownloadRequest,
        supportsRanges: Boolean,
        channel: java.nio.channels.FileChannel,
        writeMutex: Mutex,
        limiter: TokenBucketLimiter,
        isPaused: () -> Boolean,
        onAdvance: suspend (newOffset: Long, completed: Boolean) -> Unit,
    ) {
        var attempt = 0
        var offset = seg.downloadedOffset
        while (!isPaused()) {
            try {
                val headers = if (supportsRanges && seg.endInclusive >= 0L) {
                    mapOf("Range" to "bytes=$offset-${seg.endInclusive}")
                } else {
                    emptyMap()
                }
                val (conn, _) = openWithSafeRedirects(
                    url,
                    "GET",
                    request.allowLan,
                    request.proxy,
                    request.maxRedirects,
                    request.connectTimeoutMs,
                    request.readTimeoutMs,
                    headers,
                )
                try {
                    val code = conn.responseCode
                    if (code == 429 || code == 502 || code == 503 || code == 504) {
                        val retryAfterSec = conn.getHeaderField("Retry-After")?.trim()?.toLongOrNull()
                        val backoffMs = if (retryAfterSec != null) {
                            retryAfterSec.coerceIn(1L, 60L) * 1000L
                        } else {
                            (500L shl attempt.coerceAtMost(5)) + Random.nextLong(0L, 400L)
                        }
                        if (++attempt > 5) error("HTTP $code after $attempt retries")
                        delay(backoffMs)
                        continue
                    }
                    if (supportsRanges && seg.endInclusive >= 0L && code != 206 && code != 200) {
                        error("Unexpected HTTP status $code for range download")
                    }
                    if (!supportsRanges && code !in 200..299) {
                        error("Unexpected HTTP status $code")
                    }
                    val buf = ByteArray(64 * 1024)
                    conn.inputStream.use { input ->
                        while (!isPaused()) {
                            val remaining = if (seg.endInclusive >= 0L) {
                                (seg.endInclusive - offset + 1L).coerceAtLeast(0L)
                            } else {
                                Long.MAX_VALUE
                            }
                            if (remaining == 0L) break
                            val maxRead = minOf(buf.size.toLong(), remaining).toInt()
                            val n = input.read(buf, 0, maxRead)
                            if (n < 0) break
                            limiter.acquire(n)
                            writeMutex.withLock {
                                val bb = ByteBuffer.wrap(buf, 0, n)
                                var pos = offset
                                while (bb.hasRemaining()) {
                                    pos += channel.write(bb, pos)
                                }
                            }
                            offset += n
                            onAdvance(offset, false)
                        }
                    }
                    if (!isPaused()) {
                        onAdvance(offset, true)
                    }
                    return
                } finally {
                    conn.disconnect()
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (sec: SsrfBlockedException) {
                throw sec
            } catch (t: Throwable) {
                if (++attempt > 5) throw t
                val waitMs = (400L shl attempt.coerceAtMost(5)) + Random.nextLong(0L, 350L)
                delay(waitMs)
            }
        }
    }

    private fun openWithSafeRedirects(
        startUrl: String,
        method: String,
        allowLan: Boolean,
        proxy: Proxy?,
        maxRedirects: Int,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
        extraHeaders: Map<String, String> = emptyMap(),
    ): Pair<HttpURLConnection, String> {
        var current = startUrl
        repeat(maxRedirects + 1) { hop ->
            val validated = SsrfGuard.validateAndResolveUrl(current, allowLan)
            val url = URL(validated.toASCIIString())
            val conn = (if (proxy != null) url.openConnection(proxy) else url.openConnection()) as HttpURLConnection
            conn.instanceFollowRedirects = false
            conn.requestMethod = method
            conn.connectTimeout = connectTimeoutMs
            conn.readTimeout = readTimeoutMs
            conn.setRequestProperty("User-Agent", "Vaultline/1.0")
            for ((k, v) in extraHeaders) conn.setRequestProperty(k, v)
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) error("HTTP redirect missing Location header")
                if (hop >= maxRedirects) error("Too many HTTP redirects (> $maxRedirects)")
                val nextUri = validated.resolve(loc.trim()).toASCIIString()
                // Validate redirect target immediately before making the next request (anti-SSRF).
                SsrfGuard.validateAndResolveUrl(nextUri, allowLan)
                current = nextUri
            } else {
                return conn to current
            }
        }
        error("Too many HTTP redirects")
    }

    private fun computeSha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(64 * 1024)
        file.inputStream().use { input ->
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun buildJavaProxy(kind: String, host: String, port: Int): Proxy = when (kind.lowercase(Locale.ROOT)) {
        "socks5" -> Proxy(Proxy.Type.SOCKS, InetSocketAddress(host, port))
        "http" -> Proxy(Proxy.Type.HTTP, InetSocketAddress(host, port))
        else -> Proxy.NO_PROXY
    }
}
