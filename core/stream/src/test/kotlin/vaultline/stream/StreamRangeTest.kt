/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.model.EngineError
import vaultline.model.FilePartRecord
import java.net.HttpURLConnection
import java.net.URL

class StreamRangeTest {

    @Test
    fun alignmentValidMatrix() {
        val mib = UploadGetFileAlignment.ONE_MIB
        // Normal (4096): offset & limit kelipatan 4096, limit membagi 1 MiB, tidak lintas blok.
        assertTrue(UploadGetFileAlignment.isValid(0L, 4096, precise = false))
        assertTrue(UploadGetFileAlignment.isValid(4096L, 4096, precise = false))
        assertTrue(UploadGetFileAlignment.isValid(0L, mib, precise = false))
        assertTrue(UploadGetFileAlignment.isValid(5L * mib, 64 * 1024, precise = false))
        assertFalse(UploadGetFileAlignment.isValid(4095L, 4096, precise = false))
        assertFalse(UploadGetFileAlignment.isValid(0L, 4095, precise = false))
        // 1000000 tidak membagi 1 MiB persis.
        assertFalse(UploadGetFileAlignment.isValid(0L, 1_000_000, precise = false))
        // Lintas batas 1 MiB.
        assertFalse(UploadGetFileAlignment.isValid(mib - 4096L, 8192, precise = false))
        // Batas umum.
        assertFalse(UploadGetFileAlignment.isValid(-4096L, 4096, precise = false))
        assertFalse(UploadGetFileAlignment.isValid(0L, 0, precise = false))
        assertFalse(UploadGetFileAlignment.isValid(0L, mib + 4096, precise = false))
    }

    @Test
    fun alignmentPreciseMatrix() {
        val mib = UploadGetFileAlignment.ONE_MIB
        // Precise (1024): cukup kelipatan 1024, tidak harus membagi 1 MiB.
        assertTrue(UploadGetFileAlignment.isValid(1024L, 1024, precise = true))
        assertTrue(UploadGetFileAlignment.isValid(0L, 3072, precise = true))
        assertTrue(UploadGetFileAlignment.isValid(2L * mib + 1024L, 2048, precise = true))
        assertFalse(UploadGetFileAlignment.isValid(512L, 1024, precise = true))
        assertFalse(UploadGetFileAlignment.isValid(1024L, 512, precise = true))
        assertFalse(UploadGetFileAlignment.isValid(1023L * 1024L, 2048, precise = true))
        assertFalse(UploadGetFileAlignment.isValid(0L, mib + 1024, precise = true))
    }

    @Test
    fun alignBlockRequestFloorsToMib() {
        val mib = UploadGetFileAlignment.ONE_MIB.toLong()
        assertEquals(0L to 0, UploadGetFileAlignment.alignBlockRequest(0L))
        assertEquals(0L to 95, UploadGetFileAlignment.alignBlockRequest(95L))
        assertEquals(mib to 0, UploadGetFileAlignment.alignBlockRequest(mib))
        assertEquals(mib to 451424, UploadGetFileAlignment.alignBlockRequest(1_500_000L))
        assertEquals(2 * mib to 1, UploadGetFileAlignment.alignBlockRequest(2 * mib + 1L))
    }

    // ---------- RangeReader ----------

    private fun part(partNo: Int, size: Long?): FilePartRecord = FilePartRecord(
        fileId = "file-1",
        partNo = partNo,
        channelId = -100111222333L,
        messageId = 100 + partNo,
        plainSize = size,
    )

    private class FakeFetcher(private val contents: Map<Int, ByteArray>) : PartChunkFetcher {
        override fun fetchChunk(part: FilePartRecord, alignedOffset: Long, limit: Int): ByteArray {
            val content = contents[part.partNo] ?: return ByteArray(0)
            val from = alignedOffset.toInt().coerceIn(0, content.size)
            val to = minOf(content.size, from + limit)
            return content.copyOfRange(from, to)
        }
    }

    private fun twoPartReader(): Pair<RangeReader, Pair<ByteArray, ByteArray>> {
        val p0 = ByteArray(100) { it.toByte() }
        val p1 = ByteArray(50) { (100 + it).toByte() }
        val reader = RangeReader(
            parts = listOf(part(1, 50L), part(0, 100L)), // sengaja tidak urut
            fetcher = FakeFetcher(mapOf(0 to p0, 1 to p1)),
        )
        return reader to (p0 to p1)
    }

    @Test
    fun rangeReaderTotalsAndLocate() {
        val (reader, _) = twoPartReader()
        assertEquals(150L, reader.rawTotalSize)
        assertEquals(150L, reader.totalSize)
        assertEquals(0, reader.locatePart(0L))
        assertEquals(0, reader.locatePart(99L))
        assertEquals(1, reader.locatePart(100L))
        assertEquals(1, reader.locatePart(149L))
        assertThrows(IllegalArgumentException::class.java) { reader.locatePart(150L) }
        assertThrows(IllegalArgumentException::class.java) { reader.locatePart(-1L) }
    }

    @Test
    fun rangeReaderCrossPartReads() {
        val (reader, contents) = twoPartReader()
        val (p0, p1) = contents
        assertTrue(reader.readRange(0L, 10).contentEquals(p0.copyOfRange(0, 10)))
        assertTrue(reader.readRange(95L, 10).contentEquals(p0.copyOfRange(95, 100) + p1.copyOfRange(0, 5)))
        assertTrue(reader.readRange(100L, 50).contentEquals(p1))
        // Clamp di EOF.
        val tail = reader.readRange(140L, 1000)
        assertEquals(10, tail.size)
        assertTrue(tail.contentEquals(p1.copyOfRange(40, 50)))
        // Baca penuh identik dengan gabungan part.
        assertTrue(reader.readRange(0L, 150).contentEquals(p0 + p1))
    }

    @Test
    fun rangeReaderEmptyReads() {
        val (reader, _) = twoPartReader()
        assertEquals(0, reader.readRange(150L, 10).size)
        assertEquals(0, reader.readRange(0L, 0).size)
        assertEquals(0, reader.readRange(10L, -5).size)
    }

    @Test
    fun rangeReaderRejectsMissingPartSize() {
        assertThrows(EngineError.MissingPartSize::class.java) {
            RangeReader(
                parts = listOf(part(0, null)),
                fetcher = FakeFetcher(emptyMap()),
            )
        }
    }

    // ---------- LoopbackRangeServer ----------

    private fun httpGet(url: String, range: String? = null): Pair<Int, ByteArray> {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5_000
            readTimeout = 5_000
            instanceFollowRedirects = false
            if (range != null) setRequestProperty("Range", range)
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.readBytes() ?: ByteArray(0)
        conn.disconnect()
        return code to body
    }

    @Test
    fun loopbackServerServesFullAndRange() {
        val content = "hello-stream-world".toByteArray(Charsets.UTF_8)
        val reader = RangeReader(
            parts = listOf(part(0, content.size.toLong())),
            fetcher = FakeFetcher(mapOf(0 to content)),
        )
        val server = LoopbackRangeServer(readerProvider = { fileId ->
            if (fileId == "fid-1") "movie.mp4" to reader else null
        })
        try {
            val url = server.createStreamUrl("fid-1", "movie.mp4")
            assertTrue(url.startsWith("http://127.0.0.1:"))
            assertTrue(url.endsWith("/movie.mp4"))
            assertEquals(1, server.activeTokenCount())
            assertTrue(server.isServing())

            val (code200, body200) = httpGet(url)
            assertEquals(200, code200)
            assertTrue(content.contentEquals(body200))

            val (code206, body206) = httpGet(url, range = "bytes=6-11")
            assertEquals(206, code206)
            assertEquals("stream", String(body206, Charsets.UTF_8))

            // Range di luar file -> 416.
            val (code416, _) = httpGet(url, range = "bytes=9999-10000")
            assertEquals(416, code416)

            // Token salah -> 403.
            val badUrl = url.replace(Regex("""/[0-9a-f]{32}/"""), "/${"0".repeat(32)}/")
            val (code403, _) = httpGet(badUrl)
            assertEquals(403, code403)

            // Revoke per-URL mematikan akses.
            server.revokeUrl(url)
            assertEquals(0, server.activeTokenCount())
            val (codeAfterRevoke, _) = httpGet(url)
            assertEquals(403, codeAfterRevoke)
        } finally {
            server.stop()
        }
        assertFalse(server.isServing())
    }

    @Test
    fun loopbackHostHeaderGuardMatrix() {
        fun allowed(host: String): Boolean = LoopbackRangeServer.isAllowedLoopbackHostHeader(host)
        assertTrue(allowed("127.0.0.1"))
        assertTrue(allowed("127.0.0.1:8080"))
        assertTrue(allowed("localhost"))
        assertTrue(allowed("LOCALHOST:3000"))
        assertTrue(allowed("[::1]"))
        assertTrue(allowed("[::1]:9000"))
        assertFalse(allowed(""))
        assertFalse(allowed("evil.example.com"))
        assertFalse(allowed("127.0.0.1.evil.com"))
        assertFalse(allowed("192.168.1.5:8080"))
        assertFalse(allowed("10.0.0.2"))
        assertFalse(allowed("127.0.0.1:0"))
        assertFalse(allowed("127.0.0.1:99999"))
        assertFalse(allowed("127.0.0.1:080")) // leading zero -> portStr != port.toString()
        assertFalse(allowed("localhost:abc"))
        assertFalse(allowed("127.0.0.1:80:90"))
        assertFalse(allowed("[::1"))
        assertFalse(allowed("[::1]x"))
        assertFalse(allowed("127.0.0.1:-1"))
    }

    @Test
    fun loopbackContentTypeByExtension() {
        val content = "isi berkas".toByteArray(Charsets.UTF_8)
        val reader = RangeReader(
            parts = listOf(part(0, content.size.toLong())),
            fetcher = FakeFetcher(mapOf(0 to content)),
        )
        val server = LoopbackRangeServer(readerProvider = { fileId ->
            when (fileId) {
                "vid" -> "movie.mp4" to reader
                "bin" -> "data.zzzqq" to reader
                "snd" -> "lagu.mp3" to reader
                else -> null
            }
        })
        try {
            fun contentTypeOf(url: String): String {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5_000
                    readTimeout = 5_000
                }
                val ct = conn.getHeaderField("Content-Type")
                conn.inputStream.readBytes()
                conn.disconnect()
                return ct ?: ""
            }
            val vidUrl = server.createStreamUrl("vid", "movie.mp4")
            assertEquals("video/mp4", contentTypeOf(vidUrl))
            val binUrl = server.createStreamUrl("bin", "data.zzzqq")
            assertEquals("application/octet-stream", contentTypeOf(binUrl))
            val sndUrl = server.createStreamUrl("snd", "lagu.mp3")
            assertEquals("audio/mpeg", contentTypeOf(sndUrl))
        } finally {
            server.stop()
        }
    }
}
