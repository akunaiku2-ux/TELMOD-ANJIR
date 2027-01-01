/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.client

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.model.ProxyKind
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Base64
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

class ClientProxyLoopbackTest {

    private fun readN(input: InputStream, n: Int): ByteArray {
        val buf = ByteArray(n)
        var read = 0
        while (read < n) {
            val r = input.read(buf, read, n - read)
            if (r < 0) throw IOException("EOF setelah $read/$n byte")
            read += r
        }
        return buf
    }

    private fun echoLoop(socket: Socket) {
        val input = socket.getInputStream()
        val out = socket.getOutputStream()
        val buf = ByteArray(1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            out.flush()
        }
    }

    private fun assertEcho(socket: Socket) {
        // Server palsu meng-echo byte apa adanya: "ping" kembali utuh
        // membuktikan data mengalir dua arah lewat tunnel proxy.
        socket.getOutputStream().write("ping".toByteArray(Charsets.UTF_8))
        socket.getOutputStream().flush()
        val resp = readN(socket.getInputStream(), 4)
        assertEquals("ping", String(resp, Charsets.UTF_8))
    }

    private class FakeProxyServer(private val handler: (Socket) -> Unit) {
        val serverSocket = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val port: Int = serverSocket.localPort
        val error = AtomicReference<Throwable?>()
        val thread: Thread = thread(start = true, isDaemon = true, name = "fake-proxy") {
            try {
                serverSocket.soTimeout = 10_000
                val client = serverSocket.accept()
                client.soTimeout = 10_000
                try {
                    handler(client)
                } finally {
                    runCatching { client.close() }
                }
            } catch (t: Throwable) {
                error.set(t)
            } finally {
                runCatching { serverSocket.close() }
            }
        }

        fun awaitDone() {
            thread.join(12_000)
            assertNull("server palsu gagal: ${error.get()}", error.get())
        }
    }

    private fun fakeSocks5(
        expectAuth: Boolean,
        connectStatus: Byte = 0x00,
        captured: MutableMap<String, String> = HashMap(),
    ): FakeProxyServer = FakeProxyServer { socket ->
        val input = socket.getInputStream()
        val out = socket.getOutputStream()
        val greeting = readN(input, 2)
        assertEquals(0x05.toByte(), greeting[0])
        val methods = readN(input, greeting[1].toInt())
        if (expectAuth) {
            assertTrue("metode auth user/pass (02) harus ditawarkan", methods.any { it == 0x02.toByte() })
            out.write(byteArrayOf(0x05, 0x02))
            out.flush()
            val authHead = readN(input, 2)
            assertEquals(0x01.toByte(), authHead[0])
            val user = String(readN(input, authHead[1].toInt()), Charsets.UTF_8)
            val plen = input.read()
            val pass = String(readN(input, plen), Charsets.UTF_8)
            captured["user"] = user
            captured["pass"] = pass
            out.write(byteArrayOf(0x01, 0x00))
            out.flush()
        } else {
            assertTrue("tanpa kredensial hanya metode 00", methods.contentEquals(byteArrayOf(0x00)))
            out.write(byteArrayOf(0x05, 0x00))
            out.flush()
        }
        val head = readN(input, 4)
        assertEquals(0x05.toByte(), head[0])
        assertEquals(0x01.toByte(), head[1]) // CONNECT
        val addr: String = when (head[3].toInt() and 0xFF) {
            0x01 -> readN(input, 4).joinToString(".") { (it.toInt() and 0xFF).toString() }
            0x03 -> {
                val len = input.read()
                String(readN(input, len), Charsets.UTF_8)
            }
            else -> throw IOException("atyp tak dikenal di server palsu")
        }
        val portBytes = readN(input, 2)
        captured["host"] = addr
        captured["port"] = ((portBytes[0].toInt() and 0xFF) shl 8 or (portBytes[1].toInt() and 0xFF)).toString()
        out.write(byteArrayOf(0x05, connectStatus, 0x00, 0x01, 127, 0, 0, 1, 0x1F, 0x90.toByte()))
        out.flush()
        if (connectStatus == 0x00.toByte()) echoLoop(socket)
    }

    @Test
    fun socks5NoAuthLoopbackEcho() {
        val captured = HashMap<String, String>()
        val server = fakeSocks5(expectAuth = false, captured = captured)
        val proxy = ProxyConfig(
            kind = ProxyKind.SOCKS5,
            host = "127.0.0.1",
            port = server.port,
        )
        val socket = SocketConnector.openConnected("127.0.0.1", 4433, proxy, connectTimeoutMs = 5_000)
        socket.use { assertEcho(it) }
        server.awaitDone()
        assertEquals("127.0.0.1", captured["host"])
        assertEquals("4433", captured["port"])
    }

    @Test
    fun socks5WithAuthLoopbackEcho() {
        val captured = HashMap<String, String>()
        val server = fakeSocks5(expectAuth = true, captured = captured)
        val proxy = ProxyConfig(
            kind = ProxyKind.SOCKS5,
            host = "127.0.0.1",
            port = server.port,
            username = "alice",
            password = "rahasia-123",
        )
        val socket = SocketConnector.openConnected("dc.telegram.org", 443, proxy, connectTimeoutMs = 5_000)
        socket.use { assertEcho(it) }
        server.awaitDone()
        assertEquals("alice", captured["user"])
        assertEquals("rahasia-123", captured["pass"])
        assertEquals("dc.telegram.org", captured["host"])
        assertEquals("443", captured["port"])
    }

    @Test
    fun socks5ConnectFailureSurfaces() {
        val server = fakeSocks5(expectAuth = false, connectStatus = 0x01)
        val proxy = ProxyConfig(kind = ProxyKind.SOCKS5, host = "127.0.0.1", port = server.port)
        val err = assertThrows(IOException::class.java) {
            SocketConnector.openConnected("127.0.0.1", 4433, proxy, connectTimeoutMs = 5_000)
        }
        assertTrue(err.message!!.contains("SOCKS5 connect failed"))
        server.awaitDone()
    }

    @Test
    fun httpConnectLoopbackEcho() {
        val captured = HashMap<String, String>()
        val server = FakeProxyServer { socket ->
            val input = socket.getInputStream()
            val out = socket.getOutputStream()
            val head = StringBuilder()
            val tail = ArrayDeque<Byte>()
            while (true) {
                val b = input.read()
                if (b < 0) throw IOException("EOF membaca request CONNECT")
                head.append(b.toChar())
                tail.addLast(b.toByte())
                if (tail.size > 4) tail.removeFirst()
                if (tail.toList() == listOf(13.toByte(), 10.toByte(), 13.toByte(), 10.toByte())) break
            }
            captured["head"] = head.toString()
            out.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray(Charsets.US_ASCII))
            out.flush()
            echoLoop(socket)
        }
        val proxy = ProxyConfig(
            kind = ProxyKind.HTTP,
            host = "127.0.0.1",
            port = server.port,
            username = "bob",
            password = "pw-bob",
        )
        val socket = SocketConnector.openConnected("dc2.telegram.org", 80, proxy, connectTimeoutMs = 5_000)
        socket.use { assertEcho(it) }
        server.awaitDone()
        val expectedAuth = "Proxy-Authorization: Basic " +
            Base64.getEncoder().encodeToString("bob:pw-bob".toByteArray(Charsets.UTF_8))
        assertTrue(captured["head"]!!.contains("CONNECT dc2.telegram.org:80 HTTP/1.1"))
        assertTrue(captured["head"]!!.contains(expectedAuth))
    }

    @Test
    fun directConnectionLoopbackEcho() {
        val server = FakeProxyServer { socket -> echoLoop(socket) }
        val socket = SocketConnector.openConnected("127.0.0.1", server.port, proxy = null, connectTimeoutMs = 5_000)
        socket.use { assertEcho(it) }
        server.awaitDone()
    }

    @Test
    fun fakeTlsMtProxySecretRejectedBeforeConnect() {
        val proxy = ProxyConfig(
            kind = ProxyKind.MTPROTO,
            host = "127.0.0.1",
            port = 443,
            mtProxySecret = byteArrayOf(0xEE.toByte(), 0x01, 0x02),
        )
        val err = assertThrows(IllegalArgumentException::class.java) {
            SocketConnector.openConnected("127.0.0.1", 4433, proxy, connectTimeoutMs = 1_000)
        }
        assertTrue(err.message!!.contains("FakeTLS"))
    }
}
