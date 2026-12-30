/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.stream

/**
 * Pembaca byte lintas part sesuai alignment 4 KiB/1 MiB MTProto plus server HTTP loopback 127.0.0.1 ber-token constant-time; sudah ngirim Content-Type akurat dan santuy nangani putus koneksi pas user seek cepat.
 */

import vaultline.model.EngineError
import vaultline.model.FilePartRecord
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.Semaphore
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

object UploadGetFileAlignment {
    const val ONE_MIB: Int = 1024 * 1024
    const val NORMAL_ALIGN: Int = 4096
    const val PRECISE_ALIGN: Int = 1024

    fun alignBlockRequest(inPartOffset: Long): Pair<Long, Int> {
        val aligned = inPartOffset - (inPartOffset % ONE_MIB.toLong())
        val skip = (inPartOffset - aligned).toInt()
        return aligned to skip
    }

    fun isValid(offset: Long, limit: Int, precise: Boolean): Boolean {
        if (offset < 0L || limit <= 0 || limit > ONE_MIB) return false
        val blockStart = offset / ONE_MIB.toLong()
        val blockEnd = (offset + limit - 1L) / ONE_MIB.toLong()
        if (blockStart != blockEnd) return false
        return if (precise) {
            offset % PRECISE_ALIGN == 0L && limit % PRECISE_ALIGN == 0
        } else {
            offset % NORMAL_ALIGN == 0L && limit % NORMAL_ALIGN == 0 && (ONE_MIB % limit == 0)
        }
    }
}

interface PartChunkFetcher {
    fun fetchChunk(part: FilePartRecord, alignedOffset: Long, limit: Int): ByteArray
}

interface PlainRangeInterceptor {
    val plainTotalSize: Long
    fun readPlain(startInclusive: Long, length: Int, rawReader: (Long, Int) -> ByteArray): ByteArray
}

class RangeReader(
    private val parts: List<FilePartRecord>,
    private val fetcher: PartChunkFetcher,
    private val interceptor: PlainRangeInterceptor? = null,
) {
    private val sortedParts: List<FilePartRecord> = parts.sortedBy { it.partNo }
    private val prefix: LongArray
    val rawTotalSize: Long
    val totalSize: Long

    init {
        prefix = LongArray(sortedParts.size + 1)
        for (i in sortedParts.indices) {
            val size = sortedParts[i].plainSize ?: throw EngineError.MissingPartSize()
            require(size >= 0L) { "Part size cannot be negative" }
            prefix[i + 1] = Math.addExact(prefix[i], size)
        }
        rawTotalSize = prefix[sortedParts.size]
        totalSize = interceptor?.plainTotalSize ?: rawTotalSize
    }

    fun locatePart(position: Long): Int {
        require(position in 0 until rawTotalSize) { "Position $position out of bounds [0, $rawTotalSize)" }
        var lo = 0
        var hi = sortedParts.size - 1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (prefix[mid + 1] <= position) {
                lo = mid + 1
            } else if (prefix[mid] > position) {
                hi = mid - 1
            } else {
                return mid
            }
        }
        return lo.coerceIn(0, sortedParts.lastIndex)
    }

    fun readRange(startInclusive: Long, length: Int): ByteArray {
        val activeInterceptor = interceptor
        if (activeInterceptor != null) {
            return activeInterceptor.readPlain(startInclusive, length) { rawOff, rawLen ->
                readRawRange(rawOff, rawLen)
            }
        }
        return readRawRange(startInclusive, length)
    }

    private fun readRawRange(startInclusive: Long, length: Int): ByteArray {
        if (length <= 0 || startInclusive >= rawTotalSize) return ByteArray(0)
        val clampedLen = minOf(length.toLong(), rawTotalSize - startInclusive).toInt()
        val out = ByteArray(clampedLen)
        var written = 0
        var pos = startInclusive
        while (written < clampedLen) {
            val partIdx = locatePart(pos)
            val part = sortedParts[partIdx]
            val partStart = prefix[partIdx]
            val inPart = Math.subtractExact(pos, partStart)
            val partRemain = Math.subtractExact(prefix[partIdx + 1], pos)
            val (reqOff, skip) = UploadGetFileAlignment.alignBlockRequest(inPart)
            val chunk = fetcher.fetchChunk(part, reqOff, UploadGetFileAlignment.ONE_MIB)
            val avail = (chunk.size - skip).coerceAtLeast(0)
            if (avail == 0) break
            val take = minOf(avail.toLong(), partRemain, (clampedLen - written).toLong()).toInt()
            System.arraycopy(chunk, skip, out, written, take)
            written += take
            pos += take
        }
        return if (written == out.size) out else out.copyOf(written)
    }
}

class LoopbackRangeServer(
    private val readerProvider: (String) -> Pair<String, RangeReader>?,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    private data class TokenEntry(val fileId: String, val fileName: String, @Volatile var expiresAtMs: Long, val ttlMs: Long)

    private val rng = SecureRandom()
    private val tokens = ConcurrentHashMap<String, TokenEntry>()
    private val connectionSlots = Semaphore(MAX_CONNECTIONS)
    private val activeRequests = AtomicInteger(0)
    private val lastActivityAtMs = AtomicLong(clockMs())
    private val executor = Executors.newCachedThreadPool()
    private var serverSocket: ServerSocket? = null

    @Volatile
    var port: Int = 0
        private set

    fun isServing(): Boolean = serverSocket != null && serverSocket?.isClosed == false && tokens.isNotEmpty()
    fun isBusy(): Boolean = activeRequests.get() > 0
    fun lastActivityMs(): Long = lastActivityAtMs.get()

    @Synchronized
    fun ensureStarted(): Int {
        if (serverSocket != null && serverSocket?.isClosed == false) return port
        val ss = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        serverSocket = ss
        port = ss.localPort
        lastActivityAtMs.set(clockMs())
        executor.execute { acceptLoop(ss) }
        return port
    }

    fun createStreamUrl(fileId: String, fileName: String, ttlSeconds: Int = 21_600): String {
        val clampedTtlMs = ttlSeconds.coerceIn(60, 86_400) * 1000L
        val boundPort = ensureStarted()
        val raw = ByteArray(16)
        rng.nextBytes(raw)
        val token = raw.joinToString("") { "%02x".format(it) }
        val now = clockMs()
        tokens[token] = TokenEntry(fileId, fileName, now + clampedTtlMs, clampedTtlMs)
        lastActivityAtMs.set(now)
        val encodedName = URLEncoder.encode(fileName, StandardCharsets.UTF_8.name()).replace("+", "%20")
        return "http://127.0.0.1:$boundPort/$token/$encodedName"
    }

    fun revokeAll() = tokens.clear()

    fun revokeUrl(url: String) {
        val path = runCatching { java.net.URI(url).path }.getOrNull() ?: return
        val token = path.trimStart('/').substringBefore('/')
        if (token.isNotEmpty()) tokens.remove(token)
    }

    fun activeTokenCount(): Int = tokens.size

    @Synchronized
    fun stop() {
        tokens.clear()
        runCatching { serverSocket?.close() }
        serverSocket = null
        port = 0
    }

    private fun acceptLoop(ss: ServerSocket) {
        while (!ss.isClosed) {
            val client = try {
                ss.accept()
            } catch (_: Exception) {
                break
            }
            if (!connectionSlots.tryAcquire()) {
                runCatching { client.close() }
                continue
            }
            executor.execute {
                activeRequests.incrementAndGet()
                lastActivityAtMs.set(clockMs())
                try {
                    client.soTimeout = 15_000
                    runCatching {
                        client.tcpNoDelay = true
                        client.sendBufferSize = 256 * 1024
                    }
                    handleClient(client)
                } catch (_: Throwable) {
                    // Never allow a socket/stream failure to escape onto a pool thread and kill the app process.
                } finally {
                    lastActivityAtMs.set(clockMs())
                    activeRequests.decrementAndGet()
                    runCatching { client.close() }
                    connectionSlots.release()
                }
            }
        }
    }

    private fun handleClient(socket: Socket) {
        val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII), 8192)
        val out = BufferedOutputStream(socket.getOutputStream(), 16 * 1024)
        val requestLine = reader.readLine() ?: return
        val parts = requestLine.split(' ')
        if (parts.size < 2) {
            writeStatus(out, 400, "Bad Request")
            return
        }
        val method = parts[0].uppercase()
        if (method != "GET" && method != "HEAD") {
            writeStatus(out, 405, "Method Not Allowed")
            return
        }
        val headers = HashMap<String, String>()
        var headerBytes = 0
        while (true) {
            val line = reader.readLine() ?: break
            if (line.isEmpty()) break
            headerBytes += line.length
            if (headerBytes > 16 * 1024) {
                writeStatus(out, 431, "Request Header Fields Too Large")
                return
            }
            val colon = line.indexOf(':')
            if (colon > 0) headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
        }
        val host = headers["host"].orEmpty()
        if (!isAllowedLoopbackHostHeader(host)) {
            writeStatus(out, 403, "Forbidden")
            return
        }
        val segs = parts[1].trimStart('/').split('/')
        if (segs.size < 2) {
            writeStatus(out, 404, "Not Found")
            return
        }
        val presentedToken = segs[0]
        val entry = matchTokenConstantTime(presentedToken) ?: run {
            writeStatus(out, 403, "Forbidden")
            return
        }
        val nowMs = clockMs()
        if (nowMs > entry.expiresAtMs) {
            writeStatus(out, 403, "Forbidden")
            return
        }
        // Extend lease while actively read so long external playback never hits a hard cutoff.
        entry.expiresAtMs = nowMs + entry.ttlMs
        lastActivityAtMs.set(nowMs)
        val (resolvedName, rangeReader) = try {
            readerProvider(entry.fileId)
        } catch (_: Throwable) {
            runCatching { writeStatus(out, 503, "Service Unavailable") }
            return
        } ?: run {
            runCatching { writeStatus(out, 404, "Not Found") }
            return
        }
        val contentType = resolveMimeType(resolvedName.ifBlank { entry.fileName })
        val total = rangeReader.totalSize
        val etag = computeEtag(entry.fileId, total)
        val ifRange = headers["if-range"]?.trim()
        val ifRangeAllowsPartial = ifRange == null || ifRange == etag
        val rangeHeader = headers["range"]
        if (ifRangeAllowsPartial && rangeHeader != null && !rangeHeader.contains(",")) {
            val parsed = parseSingleRange(rangeHeader, total)
            if (parsed == null) {
                runCatching {
                    out.write(
                        (
                            "HTTP/1.1 416 Range Not Satisfiable\r\n" +
                                "ETag: $etag\r\n" +
                                "Content-Range: bytes */$total\r\n" +
                                "Accept-Ranges: bytes\r\n" +
                                "Cache-Control: no-store\r\n" +
                                "X-Content-Type-Options: nosniff\r\n" +
                                "Content-Length: 0\r\nConnection: close\r\n\r\n"
                            ).toByteArray(StandardCharsets.US_ASCII),
                    )
                    out.flush()
                }
                return
            }
            val len = parsed.last - parsed.first + 1L
            runCatching {
                out.write(
                    (
                        "HTTP/1.1 206 Partial Content\r\n" +
                            "Content-Type: $contentType\r\n" +
                            "ETag: $etag\r\n" +
                            "Accept-Ranges: bytes\r\n" +
                            "Content-Range: bytes ${parsed.first}-${parsed.last}/$total\r\n" +
                            "Content-Length: $len\r\n" +
                            "Cache-Control: no-store\r\n" +
                            "X-Content-Type-Options: nosniff\r\n" +
                            "Connection: close\r\n\r\n"
                        ).toByteArray(StandardCharsets.US_ASCII),
                )
                out.flush()
            }.onFailure { return }
            if (method == "GET") {
                streamBytes(out, rangeReader, parsed.first, len)
            }
            runCatching { out.flush() }
            return
        }
        runCatching {
            out.write(
                (
                    "HTTP/1.1 200 OK\r\n" +
                        "Content-Type: $contentType\r\n" +
                        "ETag: $etag\r\n" +
                        "Accept-Ranges: bytes\r\n" +
                        "Content-Length: $total\r\n" +
                        "Cache-Control: no-store\r\n" +
                        "X-Content-Type-Options: nosniff\r\n" +
                        "Connection: close\r\n\r\n"
                    ).toByteArray(StandardCharsets.US_ASCII),
            )
            out.flush()
        }.onFailure { return }
        if (method == "GET") streamBytes(out, rangeReader, 0L, total)
        runCatching { out.flush() }
    }

    private fun computeEtag(fileId: String, total: Long): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$fileId:$total".toByteArray(StandardCharsets.UTF_8))
        val hex = digest.copyOf(8).joinToString("") { "%02x".format(it) }
        return "\"$hex\""
    }

    private fun streamBytes(out: BufferedOutputStream, reader: RangeReader, start: Long, length: Long) {
        var pos = start
        var remaining = length
        while (remaining > 0L) {
            val chunkLen = minOf(remaining, 256L * 1024L).toInt()
            val bytes = try {
                reader.readRange(pos, chunkLen)
            } catch (_: InterruptedException) {
                break
            } catch (_: SocketException) {
                break
            } catch (_: IOException) {
                break
            } catch (_: Exception) {
                // Upstream MTProto/DB/metadata failure must abort the HTTP stream cleanly, not crash the app.
                break
            }
            if (bytes.isEmpty()) break
            try {
                out.write(bytes)
                out.flush()
            } catch (_: IOException) {
                // Client closed socket (e.g. Media3 seek or cancel) — abort quietly without error noise.
                break
            }
            pos += bytes.size
            remaining -= bytes.size
        }
    }

    fun resolveMimeType(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "mov" -> "video/quicktime"
            "avi" -> "video/x-msvideo"
            "ts", "m2ts" -> "video/mp2t"
            "3gp" -> "video/3gpp"
            "3g2" -> "video/3gpp2"
            "mpg", "mpeg", "m2v" -> "video/mpeg"
            "ogv" -> "video/ogg"
            "flv" -> "video/x-flv"
            "wmv" -> "video/x-ms-wmv"
            "mp3" -> "audio/mpeg"
            "m4a", "aac" -> "audio/mp4"
            "flac" -> "audio/flac"
            "mka" -> "audio/x-matroska"
            "ogg", "opus" -> "audio/ogg"
            "wav" -> "audio/wav"
            "wma" -> "audio/x-ms-wma"
            "amr" -> "audio/amr"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "bmp" -> "image/bmp"
            "heic", "heif", "heix" -> "image/heic"
            "avif" -> "image/avif"
            "jxl" -> "image/jxl"
            "pdf" -> "application/pdf"
            "txt", "log", "ini", "cfg" -> "text/plain; charset=utf-8"
            "md", "markdown" -> "text/markdown; charset=utf-8"
            "csv" -> "text/csv; charset=utf-8"
            "json" -> "application/json; charset=utf-8"
            "xml" -> "application/xml; charset=utf-8"
            "zip" -> "application/zip"
            "epub" -> "application/epub+zip"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "srt" -> "application/x-subrip"
            "vtt" -> "text/vtt"
            "ass", "ssa" -> "text/x-ssa"
            else -> "application/octet-stream"
        }
    }

    private fun matchTokenConstantTime(presented: String): TokenEntry? {
        val target = presented.toByteArray(StandardCharsets.UTF_8)
        var found: TokenEntry? = null
        for ((k, v) in tokens) {
            if (MessageDigest.isEqual(k.toByteArray(StandardCharsets.UTF_8), target)) found = v
        }
        return found
    }

    private fun parseSingleRange(header: String, total: Long): LongRange? {
        if (!header.startsWith("bytes=") || total <= 0L) return null
        val spec = header.removePrefix("bytes=").trim()
        val dash = spec.indexOf('-')
        if (dash < 0) return null
        val left = spec.substring(0, dash).trim()
        val right = spec.substring(dash + 1).trim()
        return when {
            left.isEmpty() && right.isNotEmpty() -> {
                val suffix = right.toLongOrNull() ?: return null
                if (suffix <= 0L) return null
                val start = (total - suffix).coerceAtLeast(0L)
                start..(total - 1L)
            }
            left.isNotEmpty() && right.isEmpty() -> {
                val start = left.toLongOrNull() ?: return null
                if (start < 0L || start >= total) return null
                start..(total - 1L)
            }
            left.isNotEmpty() && right.isNotEmpty() -> {
                val start = left.toLongOrNull() ?: return null
                val end = right.toLongOrNull() ?: return null
                if (start < 0L || end < start || start >= total) return null
                start..minOf(end, total - 1L)
            }
            else -> null
        }
    }

    private fun writeStatus(out: BufferedOutputStream, code: Int, reason: String) {
        out.write(
            ("HTTP/1.1 $code $reason\r\nContent-Length: 0\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n")
                .toByteArray(StandardCharsets.US_ASCII),
        )
        out.flush()
    }

    companion object {
        const val MAX_CONNECTIONS: Int = 16

        internal fun isAllowedLoopbackHostHeader(rawHost: String): Boolean {
            val host = rawHost.trim().lowercase()
            if (host.isEmpty()) return false
            val (name, portStr) = if (host.startsWith("[")) {
                val close = host.indexOf(']')
                if (close < 0) return false
                val bracketed = host.substring(0, close + 1)
                val rest = host.substring(close + 1)
                if (rest.isEmpty()) bracketed to null
                else if (rest.startsWith(":")) bracketed to rest.substring(1)
                else return false
            } else {
                val colon = host.indexOf(':')
                if (colon < 0) host to null
                else if (host.indexOf(':', colon + 1) >= 0) return false
                else host.substring(0, colon) to host.substring(colon + 1)
            }
            if (name != "127.0.0.1" && name != "localhost" && name != "[::1]") return false
            if (portStr != null) {
                val p = portStr.toIntOrNull() ?: return false
                if (p !in 1..65535 || portStr != p.toString()) return false
            }
            return true
        }
    }
}
