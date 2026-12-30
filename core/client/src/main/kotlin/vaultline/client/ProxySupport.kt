/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.client

/**
 * Daftar IP bawaan DC produksi & test Telegram plus handshake socket manual buat SOCKS5 (ATYP IPv4/IPv6/domain, auth/no-auth) dan HTTP CONNECT.
 * ProxyProbe ikut ngetes MTProxy/SOCKS5/HTTP sampe dapet resPQ biar ketahuan nyala atau cuma numpang lewat.
 */

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vaultline.model.ProxyItem
import vaultline.model.ProxyKind
import vaultline.model.ProxyProbeResult
import vaultline.model.Redactor
import vaultline.mtproto.ObfuscatedTransport
import vaultline.mtproto.TransportFrame
import vaultline.tl.ReqPqMulti
import vaultline.tl.TL_RES_PQ
import vaultline.tl.TlWriter
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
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
            if (proxy?.kind == ProxyKind.MTPROTO) {
                val secret = proxy.mtProxySecret
                if (secret != null && secret.isNotEmpty() && secret[0] == 0xee.toByte()) {
                    throw IllegalArgumentException("FakeTLS (ee) MTProxy secrets are not supported in v1.0")
                }
            }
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

    internal fun performSocks5Handshake(socket: Socket, host: String, port: Int, proxy: ProxyConfig) {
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
            if (authResp[0].toInt() != 0x01) throw IOException("Invalid SOCKS5 auth subnegotiation version")
            if (authResp[1].toInt() != 0x00) throw IOException("SOCKS5 authentication failed")
        } else if (methodResp[1].toInt() != 0x00) {
            throw IOException("SOCKS5 auth method rejected")
        }
        val addrPacket = encodeSocks5TargetAddress(host)
        out.write(
            byteArrayOf(0x05, 0x01, 0x00) +
                addrPacket +
                byteArrayOf(((port ushr 8) and 0xFF).toByte(), (port and 0xFF).toByte()),
        )
        out.flush()
        val hdr = ByteArray(4)
        readFully(input, hdr)
        if (hdr[0].toInt() != 0x05) throw IOException("Invalid SOCKS5 reply version")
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

    internal fun performHttpConnect(socket: Socket, host: String, port: Int, proxy: ProxyConfig) {
        require(!host.contains('\r') && !host.contains('\n')) { "Invalid proxy target host" }
        val out = socket.getOutputStream()
        val req = StringBuilder("CONNECT $host:$port HTTP/1.1\r\nHost: $host:$port\r\n")
        if (!proxy.username.isNullOrEmpty()) {
            val user = proxy.username
            val pass = proxy.password.orEmpty()
            require(!user.contains('\r') && !user.contains('\n') && !user.contains(':')) { "Invalid HTTP proxy username" }
            require(!pass.contains('\r') && !pass.contains('\n')) { "Invalid HTTP proxy password" }
            val raw = "$user:$pass"
            val encoded = Base64.getEncoder().encodeToString(raw.toByteArray(StandardCharsets.UTF_8))
            req.append("Proxy-Authorization: Basic $encoded\r\n")
        }
        req.append("\r\n")
        out.write(req.toString().toByteArray(StandardCharsets.US_ASCII))
        out.flush()
        val input = socket.getInputStream()
        val buf = StringBuilder()
        var count = 0
        var terminated = false
        while (count < 4096) {
            val b = input.read()
            if (b < 0) throw IOException("Unexpected EOF during HTTP CONNECT")
            buf.append(b.toChar())
            count++
            if (buf.endsWith("\r\n\r\n")) {
                terminated = true
                break
            }
        }
        if (!terminated) throw IOException("HTTP CONNECT response header exceeded 4096 bytes or was unterminated")
        val firstLine = buf.lineSequence().firstOrNull().orEmpty()
        if (!HTTP_CONNECT_OK_REGEX.containsMatchIn(firstLine)) throw IOException("HTTP CONNECT rejected: $firstLine")
    }

    internal fun encodeSocks5TargetAddress(host: String): ByteArray {
        val clean = host.trim().removePrefix("[").removeSuffix("]")
        val ipv4 = parseIpv4Literal(clean)
        if (ipv4 != null) return byteArrayOf(0x01) + ipv4
        if (clean.contains(':')) {
            val ipv6 = runCatching { java.net.InetAddress.getByName(clean).address }.getOrNull()
            if (ipv6 != null && ipv6.size == 16) return byteArrayOf(0x04) + ipv6
        }
        val hostBytes = clean.toByteArray(StandardCharsets.UTF_8)
        require(hostBytes.size in 1..255) { "SOCKS5 host length out of range" }
        return byteArrayOf(0x03, hostBytes.size.toByte()) + hostBytes
    }

    private fun parseIpv4Literal(host: String): ByteArray? {
        val parts = host.split('.')
        if (parts.size != 4) return null
        val out = ByteArray(4)
        for (i in 0..3) {
            val v = parts[i].toIntOrNull() ?: return null
            if (v !in 0..255) return null
            out[i] = v.toByte()
        }
        return out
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
    private val rng = SecureRandom()

    suspend fun probe(
        proxy: ProxyItem,
        timeoutMs: Int = 8_000,
        proxyConfig: ProxyConfig? = null,
        targetHost: String = BuiltInDcs.production[1].host,
        targetPort: Int = BuiltInDcs.production[1].port,
    ): ProxyProbeResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val effectiveConfig = proxyConfig ?: ProxyConfig(
            kind = proxy.kind,
            host = proxy.host,
            port = proxy.port,
            username = proxy.username,
        )
        try {
            if (proxy.kind == ProxyKind.MTPROTO) {
                validateMtProxySecret(effectiveConfig.mtProxySecret)
            }
            Socket().use { socket ->
                socket.tcpNoDelay = true
                socket.connect(InetSocketAddress(proxy.host, proxy.port), timeoutMs)
                socket.soTimeout = timeoutMs
                when (proxy.kind) {
                    ProxyKind.SOCKS5 -> SocketConnector.performSocks5Handshake(socket, targetHost, targetPort, effectiveConfig)
                    ProxyKind.HTTP -> SocketConnector.performHttpConnect(socket, targetHost, targetPort, effectiveConfig)
                    ProxyKind.MTPROTO -> performMtProxyHandshake(socket, effectiveConfig.mtProxySecret, dcId = 2)
                }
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
                errorMessage = Redactor.redact(e.message ?: "Unreachable"),
            )
        } catch (e: IllegalArgumentException) {
            ProxyProbeResult(
                proxyId = proxy.id,
                reachable = false,
                latencyMs = null,
                errorMessage = Redactor.redact(e.message ?: "Invalid proxy configuration"),
            )
        } catch (e: IllegalStateException) {
            ProxyProbeResult(
                proxyId = proxy.id,
                reachable = false,
                latencyMs = null,
                errorMessage = Redactor.redact(e.message ?: "Invalid proxy response"),
            )
        }
    }

    internal fun validateMtProxySecret(secret: ByteArray?) {
        if (secret == null || secret.isEmpty()) return
        when {
            secret[0] == 0xee.toByte() ->
                throw IllegalArgumentException("FakeTLS (ee) MTProxy secrets are not supported in v1.0")
            secret[0] == 0xdd.toByte() && secret.size != 17 ->
                throw IllegalArgumentException("Invalid dd MTProxy secret size: ${secret.size}")
            secret[0] == 0xdd.toByte() -> Unit
            secret.size != 16 ->
                throw IllegalArgumentException("Invalid MTProxy secret size: ${secret.size} (expected 16 or 17 bytes)")
        }
    }

    private fun performMtProxyHandshake(socket: Socket, secret: ByteArray?, dcId: Int) {
        val padded = secret != null && secret.size == 17 && secret[0] == 0xdd.toByte()
        val transport = ObfuscatedTransport(
            dcId = dcId,
            paddedIntermediate = padded,
            mtProxySecret = secret,
            rng = rng,
        )
        val out = socket.getOutputStream()
        val input = socket.getInputStream()
        out.write(transport.createInitHeader())
        val nonce = ByteArray(16).also { rng.nextBytes(it) }
        val body = TlWriter(24).apply { ReqPqMulti(nonce).serialize(this) }.toByteArray()
        val nowMs = System.currentTimeMillis().coerceAtLeast(1L)
        val msgId = ((nowMs / 1000L) shl 32) or (((nowMs % 1000L) shl 22) and -4L)
        val packet = TlWriter(20 + body.size).apply {
            writeLong(0L)
            writeLong(msgId)
            writeInt(body.size)
            writeRaw(body)
        }.toByteArray()
        out.write(transport.encodeFrame(packet))
        out.flush()

        val buf = ByteArray(4096)
        var totalRead = 0
        while (totalRead < 16_384) {
            val n = input.read(buf)
            if (n < 0) throw IOException("MTProxy closed connection before resPQ response")
            val frames = transport.feed(buf.copyOf(n))
            for (frame in frames) {
                when (frame) {
                    is TransportFrame.TransportError ->
                        throw IOException("MTProxy returned transport error ${frame.code}")
                    is TransportFrame.Payload -> {
                        val p = frame.bytes
                        if (p.size < 24) throw IOException("MTProxy returned truncated unencrypted packet (${p.size}B)")
                        val isZeroAuthKey = (0..7).all { p[it] == 0.toByte() }
                        if (!isZeroAuthKey) throw IOException("MTProxy returned unexpected non-zero auth_key_id")
                        val ctor = (p[20].toInt() and 0xFF) or
                            ((p[21].toInt() and 0xFF) shl 8) or
                            ((p[22].toInt() and 0xFF) shl 16) or
                            ((p[23].toInt() and 0xFF) shl 24)
                        if (ctor != TL_RES_PQ) {
                            throw IOException("MTProxy returned unexpected constructor 0x${ctor.toUInt().toString(16)}")
                        }
                        return
                    }
                }
            }
            totalRead += n
        }
        throw IOException("MTProxy did not reply with resPQ within 16 KiB")
    }
}
