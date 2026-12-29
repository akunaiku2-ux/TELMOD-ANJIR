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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.model.ProxyKind
import vaultline.tl.InitConnection
import vaultline.tl.InvokeWithLayer
import vaultline.tl.RawTlFunction
import vaultline.tl.TL_CHANNELS_CREATE_CHANNEL
import vaultline.tl.TL_CHANNELS_DELETE_MESSAGES
import vaultline.tl.TL_CHANNELS_EDIT_ADMIN
import vaultline.tl.TL_CHANNELS_INVITE_TO_CHANNEL
import vaultline.tl.TL_INIT_CONNECTION
import vaultline.tl.TL_MESSAGES_DELETE_MESSAGES
import vaultline.tl.TL_MESSAGES_FORWARD_MESSAGES
import vaultline.tl.TL_MESSAGES_SEND_MEDIA
import vaultline.tl.TL_UPLOAD_SAVE_BIG_FILE_PART
import vaultline.tl.TL_UPLOAD_SAVE_FILE_PART
import vaultline.tl.TlWriter
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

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
}
