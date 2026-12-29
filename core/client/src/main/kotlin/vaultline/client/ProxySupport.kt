/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.client

/**
 * Simpen daftar IP bawaan DC produksi & test Telegram, plus handshake socket manual buat SOCKS5 (auth/no-auth) dan HTTP CONNECT.
 * Ada ProxyProbe juga buat ngetes apakah host:port proxy masih nyala dan ngitung latensi TCP-nya.
 */

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vaultline.model.ProxyItem
import vaultline.model.ProxyKind
import vaultline.model.ProxyProbeResult
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.Base64

data class DcEndpoint(val id: Int, val host: String, val port: Int = 443)

object BuiltInDcs {
    val production: List<DcEndpoint> = listOf(
        DcEndpoint(1, "149.154.175.50", 443),
        DcEndpoint(2, "149.154.167.51", 443),
        DcEndpoint(3, "149.154.175.100", 443),
        DcEndpoint(4, "149.154.167.91", 443),
        DcEndpoint(5, "149.154.171.5", 443),
    )

    val test: List<DcEndpoint> = listOf(
        DcEndpoint(1, "149.154.175.10", 443),
        DcEndpoint(2, "149.154.167.40", 443),
        DcEndpoint(3, "149.154.175.117", 443),
    )
}

data class ProxyConfig(
    val kind: ProxyKind,
    val host: String,
    val port: Int,
    val username: String? = null,
    val password: String? = null,
    val mtProxySecret: ByteArray? = null,
) {
    override fun toString(): String = "ProxyConfig(kind=$kind, host=$host, port=$port, secret=[REDACTED])"
}

object SocketConnector {
    private val HTTP_CONNECT_OK_REGEX = Regex("^HTTP/1\\.[01] 200(?:\\s|$)")

    fun openConnected(
        targetHost: String,
        targetPort: Int,
        proxy: ProxyConfig? = null,
        connectTimeoutMs: Int = 10_000,
    ): Socket {
        val socket = Socket()
        socket.tcpNoDelay = true
        if (proxy == null || proxy.kind == ProxyKind.MTPROTO) {
            val destHost = proxy?.host ?: targetHost
            val destPort = proxy?.port ?: targetPort
            socket.connect(InetSocketAddress(destHost, destPort), connectTimeoutMs)
            return socket
        }
        socket.connect(InetSocketAddress(proxy.host, proxy.port), connectTimeoutMs)
        socket.soTimeout = connectTimeoutMs
        try {
            when (proxy.kind) {
                ProxyKind.SOCKS5 -> performSocks5Handshake(socket, targetHost, targetPort, proxy)
                ProxyKind.HTTP -> performHttpConnect(socket, targetHost, targetPort, proxy)
                ProxyKind.MTPROTO -> Unit
            }
            socket.soTimeout = 0
            return socket
        } catch (t: Throwable) {
            socket.close()
            throw t
        }
    }

    private fun performSocks5Handshake(socket: Socket, host: String, port: Int, proxy: ProxyConfig) {
        val out = socket.getOutputStream()
        val input = socket.getInputStream()
        val hasAuth = !proxy.username.isNullOrEmpty()
        if (hasAuth) {
            out.write(byteArrayOf(0x05, 0x02, 0x00, 0x02))
        } else {
            out.write(byteArrayOf(0x05, 0x01, 0x00))
        }
        out.flush()
        val methodResp = ByteArray(2)
        readFully(input, methodResp)
        if (methodResp[0].toInt() != 0x05) throw IOException("Invalid SOCKS5 version")
        if (methodResp[1].toInt() == 0x02) {
            val u = proxy.username.orEmpty().toByteArray(StandardCharsets.UTF_8)
            val p = proxy.password.orEmpty().toByteArray(StandardCharsets.UTF_8)
            require(u.size <= 255 && p.size <= 255) { "SOCKS5 credentials exceed 255 bytes" }
            out.write(byteArrayOf(0x01, u.size.toByte()) + u + byteArrayOf(p.size.toByte()) + p)
            out.flush()
            val authResp = ByteArray(2)
            readFully(input, authResp)
            if (authResp[1].toInt() != 0x00) throw IOException("SOCKS5 authentication failed")
        } else if (methodResp[1].toInt() != 0x00) {
            throw IOException("SOCKS5 auth method rejected")
        }
        val hostBytes = host.toByteArray(StandardCharsets.UTF_8)
        require(hostBytes.size in 1..255) { "SOCKS5 host length out of range" }
        out.write(
            byteArrayOf(0x05, 0x01, 0x00, 0x03, hostBytes.size.toByte()) +
                hostBytes +
                byteArrayOf(((port ushr 8) and 0xFF).toByte(), (port and 0xFF).toByte()),
        )
        out.flush()
        val hdr = ByteArray(4)
        readFully(input, hdr)
        if (hdr[1].toInt() != 0x00) throw IOException("SOCKS5 connect failed: code=${hdr[1]}")
        val skip = when (hdr[3].toInt() and 0xFF) {
            0x01 -> 4
            0x04 -> 16
            0x03 -> input.read().also { if (it < 0) throw IOException("Unexpected EOF reading SOCKS5 domain length") }
            else -> throw IOException("Unknown SOCKS5 atyp")
        }
        if (skip > 0) readFully(input, ByteArray(skip))
        readFully(input, ByteArray(2))
    }

    private fun performHttpConnect(socket: Socket, host: String, port: Int, proxy: ProxyConfig) {
        require(!host.contains('\r') && !host.contains('\n')) { "Invalid proxy target host" }
        val out = socket.getOutputStream()
        val req = StringBuilder("CONNECT $host:$port HTTP/1.1\r\nHost: $host:$port\r\n")
        if (!proxy.username.isNullOrEmpty()) {
            val raw = "${proxy.username}:${proxy.password.orEmpty()}"
            val encoded = Base64.getEncoder().encodeToString(raw.toByteArray(StandardCharsets.UTF_8))
            req.append("Proxy-Authorization: Basic $encoded\r\n")
        }
        req.append("\r\n")
        out.write(req.toString().toByteArray(StandardCharsets.US_ASCII))
        out.flush()
        val input = socket.getInputStream()
        val buf = StringBuilder()
        var count = 0
        while (count < 4096) {
            val b = input.read()
            if (b < 0) throw IOException("Unexpected EOF during HTTP CONNECT")
            buf.append(b.toChar())
            count++
            if (buf.endsWith("\r\n\r\n")) break
        }
        val firstLine = buf.lineSequence().firstOrNull().orEmpty()
        if (!firstLine.contains(" 200")) throw IOException("HTTP CONNECT rejected: $firstLine")
    }

    private fun readFully(input: java.io.InputStream, dest: ByteArray) {
        var read = 0
        while (read < dest.size) {
            val n = input.read(dest, read, dest.size - read)
            if (n < 0) throw IOException("Unexpected EOF")
            read += n
        }
    }
}

object ProxyProbe {
    suspend fun probe(proxy: ProxyItem, timeoutMs: Int = 8_000): ProxyProbeResult =
        withContext(Dispatchers.IO) {
            val start = System.currentTimeMillis()
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(proxy.host, proxy.port), timeoutMs)
                }
                ProxyProbeResult(
                    proxyId = proxy.id,
                    reachable = true,
                    latencyMs = (System.currentTimeMillis() - start).coerceAtLeast(1L),
                )
            } catch (e: IOException) {
                ProxyProbeResult(
                    proxyId = proxy.id,
                    reachable = false,
                    latencyMs = null,
                    errorMessage = e.message ?: "Unreachable",
                )
            }
        }
}
