/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.stream

/**
 * Unit test buat ngecek aturan alignment upload.getFile, bacaan lintas batas part pake RangeReader, sampe respons HTTP 206, 403, dan 416 di LoopbackRangeServer.
 */

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.model.FilePartRecord
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Socket

class RangeStreamingTest {
    @Test
    fun `upload get file alignment enforces 4kib and 1mib block boundaries`() {
        assertTrue(UploadGetFileAlignment.isValid(0L, 4096, precise = false))
        assertFalse(UploadGetFileAlignment.isValid(1024L, 4096, precise = false))
        assertTrue(UploadGetFileAlignment.isValid(1024L, 2048, precise = true))
        val (aligned, skip) = UploadGetFileAlignment.alignBlockRequest(1_048_576L + 500L)
        assertEquals(1_048_576L, aligned)
        assertEquals(500, skip)
    }

    @Test
    fun `range reader seamlessly reads across non uniform parts`() {
        val p1 = "hello_".toByteArray(Charsets.UTF_8)
        val p2 = "vaultline_".toByteArray(Charsets.UTF_8)
        val p3 = "archive!".toByteArray(Charsets.UTF_8)
        val dataMap = mapOf(1 to p1, 2 to p2, 3 to p3)
        val parts = listOf(
            FilePartRecord("f1", 1, 100L, 1, plainSize = p1.size.toLong()),
            FilePartRecord("f1", 2, 100L, 2, plainSize = p2.size.toLong()),
            FilePartRecord("f1", 3, 100L, 3, plainSize = p3.size.toLong()),
        )
        val reader = RangeReader(
            parts = parts,
            fetcher = object : PartChunkFetcher {
                override fun fetchChunk(part: FilePartRecord, alignedOffset: Long, limit: Int): ByteArray =
                    dataMap.getValue(part.partNo)
            },
        )
        val slice = reader.readRange(4L, 14)
        assertArrayEquals("o_vaultline_ar".toByteArray(Charsets.UTF_8), slice)
    }

    @Test
    fun `loopback range server enforces token and returns 206 and 403 and 416`() {
        val payload = "0123456789abcdef".toByteArray(Charsets.UTF_8)
        val reader = RangeReader(
            parts = listOf(FilePartRecord("f1", 1, 1L, 1, plainSize = payload.size.toLong())),
            fetcher = object : PartChunkFetcher {
                override fun fetchChunk(part: FilePartRecord, alignedOffset: Long, limit: Int): ByteArray = payload
            },
        )
        val server = LoopbackRangeServer(readerProvider = { id -> if (id == "f1") "test.bin" to reader else null })
        try {
            val url = server.createStreamUrl("f1", "test.bin", 300)
            val path = url.substringAfter("127.0.0.1:${server.port}")

            val resp206 = rawHttpGet(server.port, path, "bytes=2-5")
            assertTrue(resp206.startsWith("HTTP/1.1 206"))
            assertTrue(resp206.endsWith("2345"))

            val resp416 = rawHttpGet(server.port, path, "bytes=100-200")
            assertTrue(resp416.startsWith("HTTP/1.1 416"))

            val resp403 = rawHttpGet(server.port, "/invalidtoken/test.bin", null)
            assertTrue(resp403.startsWith("HTTP/1.1 403"))
        } finally {
            server.stop()
        }
    }

    @Test
    fun `loopback range server handles throwing readerProvider and fetcher without crashing`() {
        val failingReader = RangeReader(
            parts = listOf(FilePartRecord("bad", 1, 1L, 1, plainSize = 1024L)),
            fetcher = object : PartChunkFetcher {
                override fun fetchChunk(part: FilePartRecord, alignedOffset: Long, limit: Int): ByteArray {
                    throw IllegalStateException("tg_doc_id kosong untuk file impor")
                }
            },
        )
        val okPayload = "ok".toByteArray(Charsets.UTF_8)
        val okReader = RangeReader(
            parts = listOf(FilePartRecord("good", 1, 1L, 2, plainSize = okPayload.size.toLong())),
            fetcher = object : PartChunkFetcher {
                override fun fetchChunk(part: FilePartRecord, alignedOffset: Long, limit: Int): ByteArray = okPayload
            },
        )
        val server = LoopbackRangeServer(
            readerProvider = { id ->
                when (id) {
                    "throw" -> throw IllegalStateException("reader provider boom")
                    "bad" -> "bad.mp4" to failingReader
                    "good" -> "good.mp4" to okReader
                    else -> null
                }
            },
        )
        try {
            val throwUrl = server.createStreamUrl("throw", "throw.mp4", 60)
            val throwResp = rawHttpGet(server.port, throwUrl.substringAfter("127.0.0.1:${server.port}"), "bytes=0-10")
            assertTrue("Expected 503 for throwing readerProvider, got: $throwResp", throwResp.startsWith("HTTP/1.1 503"))

            val badUrl = server.createStreamUrl("bad", "bad.mp4", 60)
            runCatching { rawHttpGet(server.port, badUrl.substringAfter("127.0.0.1:${server.port}"), "bytes=0-10") }

            val goodUrl = server.createStreamUrl("good", "good.mp4", 60)
            val goodResp = rawHttpGet(server.port, goodUrl.substringAfter("127.0.0.1:${server.port}"), "bytes=0-1")
            assertTrue("Server must stay healthy after worker errors, got: $goodResp", goodResp.startsWith("HTTP/1.1 206") && goodResp.endsWith("ok"))
        } finally {
            server.stop()
        }
    }

    @Test
    fun `loopback range server handles ranges larger than 2gib without integer overflow`() {
        val threeGiB = 3L * 1024L * 1024L * 1024L
        val reader = RangeReader(
            parts = listOf(FilePartRecord("big", 1, 1L, 1, plainSize = threeGiB)),
            fetcher = object : PartChunkFetcher {
                override fun fetchChunk(part: FilePartRecord, alignedOffset: Long, limit: Int): ByteArray = ByteArray(0)
            },
        )
        val server = LoopbackRangeServer(readerProvider = { id -> if (id == "big") "movie.mkv" to reader else null })
        try {
            val url = server.createStreamUrl("big", "movie.mkv", 60)
            val path = url.substringAfter("127.0.0.1:${server.port}")
            val resp = rawHttpRequest(server.port, "HEAD", path, "bytes=0-")
            assertTrue("Expected 206, got: $resp", resp.startsWith("HTTP/1.1 206"))
            assertTrue("Expected 64-bit Content-Length $threeGiB, got: $resp", resp.contains("Content-Length: $threeGiB\r\n"))
            assertTrue("Expected Content-Range up to ${threeGiB - 1}, got: $resp", resp.contains("Content-Range: bytes 0-${threeGiB - 1}/$threeGiB\r\n"))
        } finally {
            server.stop()
        }
    }

    @Test
    fun `loopback range server emits etag and honors if range header`() {
        val payload = "0123456789abcdef".toByteArray(Charsets.UTF_8)
        val reader = RangeReader(
            parts = listOf(FilePartRecord("etag1", 1, 1L, 1, plainSize = payload.size.toLong())),
            fetcher = object : PartChunkFetcher {
                override fun fetchChunk(part: FilePartRecord, alignedOffset: Long, limit: Int): ByteArray = payload
            },
        )
        val server = LoopbackRangeServer(readerProvider = { id -> if (id == "etag1") "video.mp4" to reader else null })
        try {
            val url = server.createStreamUrl("etag1", "video.mp4", 60)
            val path = url.substringAfter("127.0.0.1:${server.port}")
            val head = rawHttpRequest(server.port, "HEAD", path, null)
            val etagLine = head.lineSequence().firstOrNull { it.startsWith("ETag:", ignoreCase = true) }
                ?: error("Missing ETag header in: $head")
            val etag = etagLine.substringAfter(':').trim()

            val match = rawHttpRequest(server.port, "GET", path, "bytes=0-3", extraHeaders = mapOf("If-Range" to etag))
            assertTrue("Expected 206 on matching If-Range, got: $match", match.startsWith("HTTP/1.1 206") && match.endsWith("0123"))

            val mismatch = rawHttpRequest(server.port, "GET", path, "bytes=0-3", extraHeaders = mapOf("If-Range" to "\"stale\""))
            assertTrue("Expected 200 on mismatched If-Range, got: $mismatch", mismatch.startsWith("HTTP/1.1 200") && mismatch.endsWith("0123456789abcdef"))
        } finally {
            server.stop()
        }
    }

    private fun rawHttpGet(port: Int, path: String, range: String?): String =
        rawHttpRequest(port, "GET", path, range)

    private fun rawHttpRequest(
        port: Int,
        method: String,
        path: String,
        range: String?,
        extraHeaders: Map<String, String> = emptyMap(),
    ): String {
        Socket("127.0.0.1", port).use { s ->
            val req = buildString {
                append("$method $path HTTP/1.1\r\n")
                append("Host: 127.0.0.1:$port\r\n")
                if (range != null) append("Range: $range\r\n")
                extraHeaders.forEach { (k, v) -> append("$k: $v\r\n") }
                append("Connection: close\r\n\r\n")
            }
            s.getOutputStream().write(req.toByteArray(Charsets.US_ASCII))
            s.getOutputStream().flush()
            return BufferedReader(InputStreamReader(s.getInputStream(), Charsets.UTF_8)).readText()
        }
    }
}
