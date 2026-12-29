/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.downloader.http

/**
 * Tes HTTP multi-segmen pakai loopback HttpServer asli: range assembly, work-stealing, verifikasi SHA-256, parser nama RFC 5987, reset pas ETag berubah, sampai guard anti-SSRF yang nolak redirect ke 127.0.0.1 kalau allowLan=false.
 */

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicReference

class HttpSegmentDownloaderTest {
    @Test
    fun contentDispositionRfc5987AndAntiTraversal() {
        val name1 = ContentDispositionParser.extractFileName("""attachment; filename*=UTF-8''hello%20world%2Epdf""", "http://example.com/a")
        assertEquals("hello world.pdf", name1)

        val name2 = ContentDispositionParser.extractFileName("""attachment; filename="../../etc/passwd"""", "http://example.com/a")
        assertEquals("passwd", name2)
    }

    @Test
    fun loopbackMultiSegmentDownloadAndSha256AndEtagReset() = runTest {
        val payload = ByteArray(1_500_000) { (it * 31 + 7).toByte() }
        val expectedSha = MessageDigest.getInstance("SHA-256").digest(payload).joinToString("") { "%02x".format(it) }
        val etagRef = AtomicReference("\"v1\"")
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val port = server.address.port
        server.createContext("/file.bin") { ex ->
            val range = ex.requestHeaders.getFirst("Range")
            ex.responseHeaders.add("Accept-Ranges", "bytes")
            ex.responseHeaders.add("ETag", etagRef.get())
            if (ex.requestMethod == "HEAD") {
                ex.responseHeaders.add("Content-Length", payload.size.toString())
                ex.sendResponseHeaders(200, -1)
                ex.close()
                return@createContext
            }
            if (range != null && range.startsWith("bytes=")) {
                val spec = range.removePrefix("bytes=")
                val start = spec.substringBefore('-').toInt()
                val end = spec.substringAfter('-').toIntOrNull()?.coerceAtMost(payload.lastIndex) ?: payload.lastIndex
                val slice = payload.copyOfRange(start, end + 1)
                ex.responseHeaders.add("Content-Range", "bytes $start-$end/${payload.size}")
                ex.sendResponseHeaders(206, slice.size.toLong())
                ex.responseBody.use { it.write(slice) }
            } else {
                ex.sendResponseHeaders(200, payload.size.toLong())
                ex.responseBody.use { it.write(payload) }
            }
        }
        server.createContext("/redirect-to-loopback") { ex ->
            ex.responseHeaders.add("Location", "http://127.0.0.1:$port/file.bin")
            ex.sendResponseHeaders(302, -1)
            ex.close()
        }
        server.start()
        val dir = Files.createTempDirectory("vl_http_").toFile()
        try {
            val dl = HttpSegmentDownloader()
            val outFile = File(dir, "out.bin")
            val res = dl.download(
                HttpDownloadRequest(
                    taskId = "t1",
                    url = "http://127.0.0.1:$port/file.bin",
                    targetFile = outFile,
                    connections = 4,
                    allowLan = true,
                    expectedChecksum = expectedSha,
                    checksumAlg = "SHA-256",
                ),
            )
            assertEquals(expectedSha, res.sha256Hex)
            assertArrayEquals(payload, outFile.readBytes())

            // ETag changed -> resetDueToRemoteChange == true
            etagRef.set("\"v2\"")
            val res2 = dl.download(
                HttpDownloadRequest(
                    taskId = "t2",
                    url = "http://127.0.0.1:$port/file.bin",
                    targetFile = File(dir, "out2.bin"),
                    connections = 2,
                    allowLan = true,
                    existingEtag = "\"v1\"",
                ),
            )
            assertTrue(res2.resetDueToRemoteChange)

            // Anti-SSRF MUST block loopback when allowLan = false
            var blocked = false
            try {
                dl.probe("http://127.0.0.1:$port/redirect-to-loopback", allowLan = false)
            } catch (_: SsrfBlockedException) {
                blocked = true
            }
            assertTrue("Expected SsrfBlockedException when allowLan=false", blocked)
        } finally {
            server.stop(0)
            dir.deleteRecursively()
        }
    }
}
