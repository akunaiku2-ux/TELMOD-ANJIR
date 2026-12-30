/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.client

/**
 * Tes regresi audit putaran 5 buat MtprotoClient & ProxySupport: pastiin migrasi FILE_MIGRATE gak export DC4 ke DC4,
 * semua coroutine waiter awaitReady sama-sama nerima initRpcFailure, dan validasi versi SOCKS5 RFC 1929 / CRLF HTTP proxy jalan ketat.
 */

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.model.ProxyKind
import vaultline.mtproto.AuthKeyRecord
import vaultline.mtproto.MtprotoCrypto
import vaultline.tl.TL_AUTH_EXPORT_AUTH
import vaultline.tl.TL_INVOKE_WITH_LAYER
import vaultline.tl.TL_RPC_ERROR
import vaultline.tl.TL_RPC_RESULT
import vaultline.tl.TlFunction
import vaultline.tl.TlReader
import vaultline.tl.TlWriter
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.concurrent.CopyOnWriteArrayList
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.concurrent.thread

class ClientRound5AuditTest {
    private class StubSessionStore(private val key: AuthKeyRecord) : SessionStore {
        override suspend fun load(ownerKind: String, ownerId: Long, dcId: Int, isTestDc: Boolean): AuthKeyRecord = key
        override suspend fun save(ownerKind: String, ownerId: Long, dcId: Int, record: AuthKeyRecord, isTestDc: Boolean) = Unit
        override suspend fun updateSalt(ownerKind: String, ownerId: Long, dcId: Int, salt: Long, isTestDc: Boolean) = Unit
    }

    private class FakeSocket(responseBytes: ByteArray) : Socket() {
        private val input = ByteArrayInputStream(responseBytes)
        private val output = ByteArrayOutputStream()
        override fun getInputStream(): InputStream = input
        override fun getOutputStream(): OutputStream = output
    }

    private fun newKeyRecord(): AuthKeyRecord {
        val key = ByteArray(256).also { SecureRandom().nextBytes(it) }
        val keyId = MtprotoCrypto.sha1(key).copyOfRange(12, 20)
        return AuthKeyRecord(key, keyId, 111L, 0L)
    }

    private class SimpleServer(
        private val key: AuthKeyRecord,
        private val reply: (ctor: Int, callIdx: Int) -> Pair<Int, String>?,
    ) : AutoCloseable {
        val server = ServerSocket(0)
        val port: Int get() = server.localPort
        val seenCtors = CopyOnWriteArrayList<Int>()
        private val worker: Thread

        init {
            worker = thread(isDaemon = true) {
                try {
                    server.accept().use { sock ->
                        val inp = sock.getInputStream()
                        val out = sock.getOutputStream()
                        val header = ByteArray(64)
                        readExact(inp, header)
                        val rev = header.copyOfRange(8, 56).reversedArray()
                        val dec = Cipher.getInstance("AES/CTR/NoPadding").apply {
                            init(Cipher.DECRYPT_MODE, SecretKeySpec(header.copyOfRange(8, 40), "AES"), IvParameterSpec(header.copyOfRange(40, 56)))
                        }
                        val enc = Cipher.getInstance("AES/CTR/NoPadding").apply {
                            init(Cipher.ENCRYPT_MODE, SecretKeySpec(rev.copyOfRange(0, 32), "AES"), IvParameterSpec(rev.copyOfRange(32, 48)))
                        }
                        dec.update(ByteArray(64))
                        var idx = 0
                        while (!server.isClosed) {
                            val b0 = inp.read()
                            if (b0 < 0) break
                            val l0 = dec.update(byteArrayOf(b0.toByte()))[0].toInt() and 0xFF
                            val words = if (l0 < 127) l0 else {
                                val rem = ByteArray(3)
                                readExact(inp, rem)
                                val d = dec.update(rem)
                                (d[0].toInt() and 0xFF) or ((d[1].toInt() and 0xFF) shl 8) or ((d[2].toInt() and 0xFF) shl 16)
                            }
                            val cipherPkt = ByteArray(words * 4)
                            readExact(inp, cipherPkt)
                            val pkt = dec.update(cipherPkt)
                            val mk = pkt.copyOfRange(8, 24)
                            val kv = MtprotoCrypto.deriveKdf2(key.authKey, mk, fromServer = false)
                            val plain = MtprotoCrypto.aes256IgeDecrypt(kv.key, kv.iv, pkt.copyOfRange(24, pkt.size))
                            val r = TlReader(plain)
                            r.readLong()
                            val sessId = r.readLong()
                            val msgId = r.readLong()
                            r.readInt()
                            val body = r.readRaw(r.readInt())
                            val ctor = TlReader(body).readInt()
                            seenCtors.add(ctor)
                            val err = reply(ctor, idx++)
                            val resBody = if (err != null) {
                                TlWriter(32).apply {
                                    writeInt(TL_RPC_RESULT)
                                    writeLong(msgId)
                                    writeInt(TL_RPC_ERROR)
                                    writeInt(err.first)
                                    writeString(err.second)
                                }.toByteArray()
                            } else {
                                TlWriter(24).apply {
                                    writeInt(TL_RPC_RESULT)
                                    writeLong(msgId)
                                    writeInt(0x11223344)
                                }.toByteArray()
                            }
                            val inner = TlWriter(64 + resBody.size).apply {
                                writeLong(key.serverSalt)
                                writeLong(sessId)
                                writeLong(((System.currentTimeMillis() / 1000L) shl 32) or (idx * 4L + 1L))
                                writeInt(0)
                                writeInt(resBody.size)
                                writeRaw(resBody)
                                val rem = (size + 12) % 16
                                writeRaw(ByteArray(12 + if (rem == 0) 0 else (16 - rem)))
                            }.toByteArray()
                            val outMk = MtprotoCrypto.computeMsgKey2(key.authKey, inner, fromServer = true)
                            val outKv = MtprotoCrypto.deriveKdf2(key.authKey, outMk, fromServer = true)
                            val outPkt = key.authKeyId + outMk + MtprotoCrypto.aes256IgeEncrypt(outKv.key, outKv.iv, inner)
                            val w = outPkt.size / 4
                            val prefix = if (w < 127) byteArrayOf(w.toByte()) else byteArrayOf(0x7F, (w and 0xFF).toByte(), ((w ushr 8) and 0xFF).toByte(), ((w ushr 16) and 0xFF).toByte())
                            out.write(enc.update(prefix + outPkt))
                            out.flush()
                        }
                    }
                } catch (_: Exception) {
                }
            }
        }

        private fun readExact(inp: InputStream, dst: ByteArray) {
            var off = 0
            while (off < dst.size) {
                val n = inp.read(dst, off, dst.size - off)
                if (n < 0) throw IOException("EOF")
                off += n
            }
        }

        override fun close() {
            runCatching { server.close() }
            worker.join(500)
        }
    }

    @Test
    fun `invokeWithMigrationDetailed skips auth export when sourceDc equals targetDc`() = runBlocking {
        val key = newKeyRecord()
        val dc2 = SimpleServer(key) { ctor, _ ->
            if (ctor == TL_INVOKE_WITH_LAYER) null else (303 to "FILE_MIGRATE_4")
        }
        val dc4 = SimpleServer(key) { _, _ -> null }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val pool = MtprotoClientPool(
                apiIdProvider = { 12345 },
                useTestDcProvider = { false },
                readOnlyProvider = { false },
                sessionStore = StubSessionStore(key),
                proxyProvider = { null },
                scope = scope,
                connector = object : TransportConnector {
                    override suspend fun connect(dc: DcEndpoint, proxy: ProxyConfig?): Socket =
                        Socket("127.0.0.1", if (dc.id == 4) dc4.port else dc2.port)
                },
            )
            val dummyFn = object : TlFunction<Int> {
                override val constructorId: Int = 0x55667788
                override fun serialize(writer: TlWriter) { writer.writeInt(constructorId) }
                override val responseDecoder = vaultline.tl.TlDecoder { it.readInt() }
            }
            val result = withTimeout(5_000L) {
                pool.invokeWithMigrationDetailed(
                    ownerKind = "user",
                    ownerId = 77L,
                    homeDc = 2,
                    function = dummyFn,
                    methodFamily = "download",
                    authHomeDc = 4, // same as FILE_MIGRATE_4 target!
                )
            }
            assertEquals(4, result.dcId)
            assertEquals(0x11223344, result.value)
            assertFalse("Must never call auth.exportAuthorization when sourceDc == targetDc", dc4.seenCtors.contains(TL_AUTH_EXPORT_AUTH))
            assertFalse(dc2.seenCtors.contains(TL_AUTH_EXPORT_AUTH))
            pool.shutdown()
        } finally {
            scope.cancel()
            dc2.close()
            dc4.close()
        }
    }

    @Test
    fun `awaitReady delivers initRpcFailure to multiple concurrent waiters`() = runBlocking {
        val key = newKeyRecord()
        val server = SimpleServer(key) { ctor, _ ->
            if (ctor == TL_INVOKE_WITH_LAYER) (400 to "API_ID_INVALID") else null
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val conn = MtprotoDcConnection(
                dcEndpoint = DcEndpoint(2, "127.0.0.1", server.port),
                ownerKind = "user",
                ownerId = 1L,
                apiIdProvider = { 12345 },
                useTestDc = false,
                readOnlyProvider = { false },
                sessionStore = StubSessionStore(key),
                floodWait = FloodWaitController(),
                proxyProvider = { null },
                parentScope = scope,
            )
            val dummyFn = object : TlFunction<Int> {
                override val constructorId: Int = 0x55667788
                override fun serialize(writer: TlWriter) { writer.writeInt(constructorId) }
                override val responseDecoder = vaultline.tl.TlDecoder { it.readInt() }
            }
            val w1 = async { runCatching { withTimeout(4_000L) { conn.invoke(dummyFn) } }.exceptionOrNull() }
            val w2 = async { runCatching { withTimeout(4_000L) { conn.invoke(dummyFn) } }.exceptionOrNull() }
            val e1 = w1.await()
            val e2 = w2.await()
            assertTrue("Waiter 1 expected MtprotoRpcException, got $e1", e1 is MtprotoRpcException)
            assertTrue("Waiter 2 expected MtprotoRpcException, got $e2", e2 is MtprotoRpcException)
            assertEquals("API_ID_INVALID", (e1 as MtprotoRpcException).rpcMessage)
            assertEquals("API_ID_INVALID", (e2 as MtprotoRpcException).rpcMessage)
            conn.stop()
        } finally {
            scope.cancel()
            server.close()
        }
    }

    @Test
    fun `performSocks5Handshake rejects invalid RFC 1929 auth version and reply version`() {
        val proxy = ProxyConfig(ProxyKind.SOCKS5, "127.0.0.1", 1080, username = "u", password = "p")
        // Method select OK (0x05, 0x02), auth subnegotiation version WRONG (0x02, 0x00)
        val badAuthVerSock = FakeSocket(byteArrayOf(0x05, 0x02, 0x02, 0x00))
        val err1 = runCatching {
            SocketConnector.performSocks5Handshake(badAuthVerSock, "149.154.167.51", 443, proxy)
        }.exceptionOrNull()
        assertTrue("Expected auth version error, got $err1", err1 is IOException && err1.message?.contains("subnegotiation version") == true)

        // Method select OK no-auth (0x05, 0x00), connect reply version WRONG (0x04, 0x00, 0x00, 0x01)
        val noAuthProxy = ProxyConfig(ProxyKind.SOCKS5, "127.0.0.1", 1080)
        val badReplyVerSock = FakeSocket(byteArrayOf(0x05, 0x00, 0x04, 0x00, 0x00, 0x01))
        val err2 = runCatching {
            SocketConnector.performSocks5Handshake(badReplyVerSock, "149.154.167.51", 443, noAuthProxy)
        }.exceptionOrNull()
        assertTrue("Expected reply version error, got $err2", err2 is IOException && err2.message?.contains("reply version") == true)
    }

    @Test
    fun `performHttpConnect rejects CRLF and colon in proxy credentials`() {
        val okResp = "HTTP/1.1 200 Connection established\r\n\r\n".toByteArray()
        val badUserColon = ProxyConfig(ProxyKind.HTTP, "127.0.0.1", 8080, username = "a:b", password = "pw")
        assertTrue(runCatching { SocketConnector.performHttpConnect(FakeSocket(okResp), "1.2.3.4", 443, badUserColon) }.exceptionOrNull() is IllegalArgumentException)

        val badUserCrlf = ProxyConfig(ProxyKind.HTTP, "127.0.0.1", 8080, username = "a\r\nb", password = "pw")
        assertTrue(runCatching { SocketConnector.performHttpConnect(FakeSocket(okResp), "1.2.3.4", 443, badUserCrlf) }.exceptionOrNull() is IllegalArgumentException)

        val badPassCrlf = ProxyConfig(ProxyKind.HTTP, "127.0.0.1", 8080, username = "a", password = "p\r\nw")
        assertTrue(runCatching { SocketConnector.performHttpConnect(FakeSocket(okResp), "1.2.3.4", 443, badPassCrlf) }.exceptionOrNull() is IllegalArgumentException)
    }
}
