/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.client

/**
 * Test regresi client hasil audit: mastiin seluruh constructor WRITE (termasuk yang dibungkus InvokeWithLayer/InitConnection)
 * dan payload InitConnection kepotong wajib ketahan 0-byte pas mode read-only aktif, plus validasi CRLF di proxy HTTP.
 */

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.model.ProxyItem
import vaultline.model.ProxyKind
import vaultline.mtproto.MtprotoCrypto
import vaultline.tl.InitConnection
import vaultline.tl.InvokeWithLayer
import vaultline.tl.RawTlFunction
import vaultline.tl.TL_CHANNELS_CREATE_CHANNEL
import vaultline.tl.TL_CHANNELS_DELETE_MESSAGES
import vaultline.tl.TL_CHANNELS_EDIT_ADMIN
import vaultline.tl.TL_CHANNELS_INVITE_TO_CHANNEL
import vaultline.tl.TL_HELP_GET_APP_CONFIG
import vaultline.tl.TL_INIT_CONNECTION
import vaultline.tl.TL_MESSAGES_DELETE_MESSAGES
import vaultline.tl.TL_MESSAGES_FORWARD_MESSAGES
import vaultline.tl.TL_MESSAGES_SEND_MEDIA
import vaultline.tl.TL_RES_PQ
import vaultline.tl.TL_UPDATES_GET_CHANNEL_DIFFERENCE
import vaultline.tl.TL_UPLOAD_SAVE_BIG_FILE_PART
import vaultline.tl.TL_UPLOAD_SAVE_FILE_PART
import vaultline.tl.TlWriter
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class ClientAuditRegressionTest {

    @Test
    fun `write gate blocks all write constructors both raw and wrapped in invokeWithLayer initConnection`() {
        val writeCtors = listOf(
            TL_UPLOAD_SAVE_FILE_PART,
            TL_UPLOAD_SAVE_BIG_FILE_PART,
            TL_CHANNELS_CREATE_CHANNEL,
            TL_CHANNELS_EDIT_ADMIN,
            TL_CHANNELS_DELETE_MESSAGES,
            TL_CHANNELS_INVITE_TO_CHANNEL,
            TL_MESSAGES_SEND_MEDIA,
            TL_MESSAGES_FORWARD_MESSAGES,
            TL_MESSAGES_DELETE_MESSAGES,
        )
        for (ctor in writeCtors) {
            val rawBytes = TlWriter(16).apply { writeInt(ctor) }.toByteArray()
            assertEquals("Expected WRITE for raw 0x${ctor.toUInt().toString(16)}", MethodClass.WRITE, WriteGate.classify(rawBytes))
            assertFalse(WriteGate.isAllowed(rawBytes, readOnlyMode = true))
            assertTrue(WriteGate.isAllowed(rawBytes, readOnlyMode = false))

            val wrapped = InvokeWithLayer(
                query = InitConnection(
                    apiId = 12345,
                    deviceModel = "Android",
                    systemVersion = "16",
                    appVersion = "1.0",
                    systemLangCode = "en",
                    langPack = "",
                    langCode = "en",
                    query = RawTlFunction(ctor) {},
                ),
            )
            val wrappedBytes = TlWriter(128).apply { wrapped.serialize(this) }.toByteArray()
            assertEquals("Expected WRITE for wrapped 0x${ctor.toUInt().toString(16)}", MethodClass.WRITE, WriteGate.classify(wrappedBytes))
            assertFalse(WriteGate.isAllowed(wrappedBytes, readOnlyMode = true))
        }
    }

    @Test
    fun `write gate fails closed on truncated initConnection and empty payload`() {
        assertEquals(MethodClass.WRITE, WriteGate.classify(byteArrayOf()))
        val truncatedInit = TlWriter(16).apply {
            writeInt(TL_INIT_CONNECTION)
            writeInt(0)
            writeInt(12345)
            writeString("Android")
            // Missing remaining 5 strings intentionally
        }.toByteArray()
        assertEquals(MethodClass.WRITE, WriteGate.classify(truncatedInit))
        assertFalse(WriteGate.isAllowed(truncatedInit, readOnlyMode = true))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `http connect proxy rejects crlf injection in target host`() {
        java.net.ServerSocket(0).use { server ->
            SocketConnector.openConnected(
                targetHost = "evil.com\r\nX-Injected: 1",
                targetPort = 443,
                proxy = ProxyConfig(ProxyKind.HTTP, "127.0.0.1", server.localPort),
                connectTimeoutMs = 2_000,
            )
        }
    }

    @Test
    fun `http connect proxy rejects oversized unterminated headers and false 200 substring`() {
        val oversized = ("HTTP/1.1 200 OK\r\nX-Pad: " + "A".repeat(4200)).toByteArray(Charsets.US_ASCII)
        val oversizedErr = runCatching { runHttpConnectAgainstMockProxy(oversized) }.exceptionOrNull()
        assertTrue("Expected IOException for unterminated header, got $oversizedErr", oversizedErr is java.io.IOException)

        val spoofed = "HTTP/1.1 403 Forbidden 200\r\n\r\n".toByteArray(Charsets.US_ASCII)
        val spoofedErr = runCatching { runHttpConnectAgainstMockProxy(spoofed) }.exceptionOrNull()
        assertTrue("Expected IOException for non-200 status line, got $spoofedErr", spoofedErr is java.io.IOException)

        val valid = "HTTP/1.1 200 Connection established\r\n\r\n".toByteArray(Charsets.US_ASCII)
        runHttpConnectAgainstMockProxy(valid).close()
    }

    private fun runHttpConnectAgainstMockProxy(responseBytes: ByteArray): java.net.Socket {
        java.net.ServerSocket(0).use { server ->
            val thread = Thread {
                runCatching {
                    server.accept().use { client ->
                        val inp = client.getInputStream()
                        val reqBuf = ByteArray(1024)
                        inp.read(reqBuf)
                        client.getOutputStream().write(responseBytes)
                        client.getOutputStream().flush()
                    }
                }
            }.apply { isDaemon = true; start() }
            val sock = SocketConnector.openConnected(
                targetHost = "149.154.167.51",
                targetPort = 443,
                proxy = ProxyConfig(ProxyKind.HTTP, "127.0.0.1", server.localPort),
                connectTimeoutMs = 2_000,
            )
            thread.join(1_000)
            return sock
        }
    }

    @Test
    fun `write gate classifies appConfig and getChannelDifference as READ`() {
        for (ctor in listOf(TL_HELP_GET_APP_CONFIG, TL_UPDATES_GET_CHANNEL_DIFFERENCE)) {
            val bytes = TlWriter(8).apply { writeInt(ctor) }.toByteArray()
            assertEquals(MethodClass.READ, WriteGate.classify(bytes))
            assertTrue(WriteGate.isAllowed(bytes, readOnlyMode = true))
        }
    }

    @Test
    fun `proxy probe performs real HTTP CONNECT and SOCKS5 handshakes`() = runBlocking {
        // HTTP CONNECT 200 OK
        java.net.ServerSocket(0).use { server ->
            val t = Thread {
                runCatching {
                    server.accept().use { c ->
                        c.getInputStream().read(ByteArray(1024))
                        c.getOutputStream().write("HTTP/1.1 200 Connection established\r\n\r\n".toByteArray(Charsets.US_ASCII))
                        c.getOutputStream().flush()
                    }
                }
            }.apply { isDaemon = true; start() }
            val item = ProxyItem(id = "http-ok", label = "HTTP", kind = ProxyKind.HTTP, host = "127.0.0.1", port = server.localPort)
            val res = ProxyProbe.probe(item, timeoutMs = 2_000)
            t.join(1_000)
            assertTrue("Expected HTTP 200 probe reachable, got ${res.errorMessage}", res.reachable)
        }

        // HTTP CONNECT 403 rejected
        java.net.ServerSocket(0).use { server ->
            val t = Thread {
                runCatching {
                    server.accept().use { c ->
                        c.getInputStream().read(ByteArray(1024))
                        c.getOutputStream().write("HTTP/1.1 403 Forbidden\r\n\r\n".toByteArray(Charsets.US_ASCII))
                        c.getOutputStream().flush()
                    }
                }
            }.apply { isDaemon = true; start() }
            val item = ProxyItem(id = "http-403", label = "HTTP", kind = ProxyKind.HTTP, host = "127.0.0.1", port = server.localPort)
            val res = ProxyProbe.probe(item, timeoutMs = 2_000)
            t.join(1_000)
            assertFalse("Expected HTTP 403 probe rejected", res.reachable)
        }

        // SOCKS5 no-auth OK
        java.net.ServerSocket(0).use { server ->
            val t = Thread {
                runCatching {
                    server.accept().use { c ->
                        val inp = c.getInputStream()
                        val out = c.getOutputStream()
                        val greet = ByteArray(3)
                        inp.read(greet)
                        out.write(byteArrayOf(0x05, 0x00))
                        out.flush()
                        val req = ByteArray(64)
                        inp.read(req)
                        out.write(byteArrayOf(0x05, 0x00, 0x00, 0x01, 127, 0, 0, 1, 0, 80))
                        out.flush()
                    }
                }
            }.apply { isDaemon = true; start() }
            val item = ProxyItem(id = "socks-ok", label = "SOCKS", kind = ProxyKind.SOCKS5, host = "127.0.0.1", port = server.localPort)
            val res = ProxyProbe.probe(item, timeoutMs = 2_000)
            t.join(1_000)
            assertTrue("Expected SOCKS5 probe reachable, got ${res.errorMessage}", res.reachable)
        }

        // SOCKS5 bad version rejected
        java.net.ServerSocket(0).use { server ->
            val t = Thread {
                runCatching {
                    server.accept().use { c ->
                        c.getInputStream().read(ByteArray(3))
                        c.getOutputStream().write(byteArrayOf(0x04, 0x00))
                        c.getOutputStream().flush()
                    }
                }
            }.apply { isDaemon = true; start() }
            val item = ProxyItem(id = "socks-bad", label = "SOCKS", kind = ProxyKind.SOCKS5, host = "127.0.0.1", port = server.localPort)
            val res = ProxyProbe.probe(item, timeoutMs = 2_000)
            t.join(1_000)
            assertFalse("Expected bad SOCKS5 version rejected", res.reachable)
        }
    }

    @Test
    fun `proxy probe validates mtproxy secrets and verifies resPQ handshake`() = runBlocking {
        val fakeTls = byteArrayOf(0xee.toByte()) + ByteArray(16) { 0x11 }
        val shortSecret = ByteArray(10) { 0x22 }
        for ((id, badSecret) in listOf("ee" to fakeTls, "short" to shortSecret)) {
            val item = ProxyItem(id = id, label = "MT", kind = ProxyKind.MTPROTO, host = "127.0.0.1", port = 1)
            val res = ProxyProbe.probe(
                item,
                timeoutMs = 1_000,
                proxyConfig = ProxyConfig(ProxyKind.MTPROTO, "127.0.0.1", 1, mtProxySecret = badSecret),
            )
            assertFalse("Expected bad MTProxy secret '$id' rejected", res.reachable)
        }

        val validSecret = ByteArray(16) { (it + 1).toByte() }
        java.net.ServerSocket(0).use { server ->
            val t = Thread {
                runCatching {
                    server.accept().use { c ->
                        val inp = c.getInputStream()
                        val init = ByteArray(64)
                        var off = 0
                        while (off < 64) {
                            val n = inp.read(init, off, 64 - off)
                            if (n < 0) return@use
                            off += n
                        }
                        val rev = init.copyOfRange(8, 56).reversedArray()
                        val txKey = MtprotoCrypto.sha256(rev.copyOfRange(0, 32), validSecret)
                        val txIv = rev.copyOfRange(32, 48)
                        val txCipher = Cipher.getInstance("AES/CTR/NoPadding").apply {
                            init(Cipher.ENCRYPT_MODE, SecretKeySpec(txKey, "AES"), IvParameterSpec(txIv))
                        }
                        // Build minimal abridged unencrypted resPQ response (24 bytes, 6 words)
                        val payload = TlWriter(24).apply {
                            writeLong(0L)
                            writeLong(1L)
                            writeInt(4)
                            writeInt(TL_RES_PQ)
                        }.toByteArray()
                        val framed = byteArrayOf((payload.size / 4).toByte()) + payload
                        c.getOutputStream().write(txCipher.update(framed))
                        c.getOutputStream().flush()
                    }
                }
            }.apply { isDaemon = true; start() }
            val item = ProxyItem(id = "mt-ok", label = "MT", kind = ProxyKind.MTPROTO, host = "127.0.0.1", port = server.localPort)
            val res = ProxyProbe.probe(
                item,
                timeoutMs = 2_000,
                proxyConfig = ProxyConfig(ProxyKind.MTPROTO, "127.0.0.1", server.localPort, mtProxySecret = validSecret),
            )
            t.join(1_000)
            assertTrue("Expected MTProxy resPQ probe reachable, got ${res.errorMessage}", res.reachable)
        }
    }
}
