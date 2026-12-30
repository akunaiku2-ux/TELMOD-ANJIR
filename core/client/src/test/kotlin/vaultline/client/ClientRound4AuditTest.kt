/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.client

/**
 * Tes regresi ronde 4 buat layer client: encoding ATYP SOCKS5 (IPv4/IPv6/domain),
 * larangan export/import auth pas PHONE_MIGRATE/NETWORK_MIGRATE walau allowExportAuth=true,
 * dan auto export/import satu kali dari authHomeDc pas DC sekunder ngembaliin AUTH_KEY_UNREGISTERED.
 */

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.mtproto.AuthKeyRecord
import vaultline.mtproto.MtprotoCrypto
import vaultline.tl.ApiFunctions
import vaultline.tl.TL_AUTH_EXPORT_AUTH
import vaultline.tl.TL_AUTH_EXPORTED_AUTHORIZATION
import vaultline.tl.TL_AUTH_IMPORT_AUTH
import vaultline.tl.TL_AUTH_SEND_CODE
import vaultline.tl.TL_AUTH_SENT_CODE
import vaultline.tl.TL_AUTH_SENT_CODE_TYPE_APP
import vaultline.tl.TL_INVOKE_WITH_LAYER
import vaultline.tl.TL_RPC_ERROR
import vaultline.tl.TL_RPC_RESULT
import vaultline.tl.TL_UPLOAD_GET_FILE
import vaultline.tl.TlReader
import vaultline.tl.TlWriter
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.concurrent.thread

class ClientRound4AuditTest {
    private class MemoryStore(private val record: AuthKeyRecord) : SessionStore {
        override suspend fun load(ownerKind: String, ownerId: Long, dcId: Int, isTestDc: Boolean): AuthKeyRecord = record
        override suspend fun save(ownerKind: String, ownerId: Long, dcId: Int, record: AuthKeyRecord, isTestDc: Boolean) = Unit
        override suspend fun updateSalt(ownerKind: String, ownerId: Long, dcId: Int, salt: Long, isTestDc: Boolean) = Unit
        override suspend fun updateTimeOffset(ownerKind: String, ownerId: Long, dcId: Int, timeOffsetMs: Long, isTestDc: Boolean) = Unit
        override suspend fun delete(ownerKind: String, ownerId: Long, dcId: Int, isTestDc: Boolean) = Unit
    }

    private class MockDcServer(
        private val authKey: ByteArray,
        private val authKeyId: ByteArray,
        private val responder: (rawBody: ByteArray, ctor: Int) -> ByteArray,
    ) : AutoCloseable {
        val server = ServerSocket(0)
        val port: Int get() = server.localPort
        val receivedCtors = CopyOnWriteArrayList<Int>()
        private val closed = AtomicBoolean(false)

        init {
            thread(isDaemon = true) {
                try {
                    val sock = server.accept()
                    sock.use { handleClient(it) }
                } catch (_: Exception) {
                }
            }
        }

        private fun handleClient(sock: Socket) {
            val inp = sock.getInputStream()
            val out = sock.getOutputStream()
            val header = readFully(inp, 64)
            val rev = header.copyOfRange(8, 56).reversedArray()
            val decCipher = Cipher.getInstance("AES/CTR/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, SecretKeySpec(header.copyOfRange(8, 40), "AES"), IvParameterSpec(header.copyOfRange(40, 56)))
            }
            val encCipher = Cipher.getInstance("AES/CTR/NoPadding").apply {
                init(Cipher.ENCRYPT_MODE, SecretKeySpec(rev.copyOfRange(0, 32), "AES"), IvParameterSpec(rev.copyOfRange(32, 48)))
            }
            decCipher.update(ByteArray(64))

            var seq = 1L
            while (!closed.get()) {
                val lenByteEnc = readFullyOrNull(inp, 1) ?: break
                val lenFirst = decCipher.update(lenByteEnc)[0].toInt() and 0xFF
                val packetLen = if (lenFirst < 127) {
                    lenFirst * 4
                } else {
                    val rest = decCipher.update(readFully(inp, 3))
                    val words = (rest[0].toInt() and 0xFF) or
                        ((rest[1].toInt() and 0xFF) shl 8) or
                        ((rest[2].toInt() and 0xFF) shl 16)
                    words * 4
                }
                val packet = decCipher.update(readFully(inp, packetLen))
                val msgKey = packet.copyOfRange(8, 24)
                val keyIv = MtprotoCrypto.deriveKdf2(authKey, msgKey, fromServer = false)
                val plain = MtprotoCrypto.aes256IgeDecrypt(keyIv.key, keyIv.iv, packet.copyOfRange(24, packet.size))
                val r = TlReader(plain)
                val salt = r.readLong()
                val sessionId = r.readLong()
                val clientMsgId = r.readLong()
                r.readInt() // seqNo
                val body = r.readRaw(r.readInt())
                val ctor = TlReader(body).readInt()
                receivedCtors.add(ctor)

                val replyBody = responder(body, ctor)
                val rpcResult = TlWriter(replyBody.size + 16).apply {
                    writeInt(TL_RPC_RESULT)
                    writeLong(clientMsgId)
                    writeRaw(replyBody)
                }.toByteArray()
                val serverMsgId = ((System.currentTimeMillis() / 1000L) shl 32) or ((seq++ * 4L + 1L) and 0xFFFFFFFFL)
                val inner = TlWriter(32 + rpcResult.size + 16).apply {
                    writeLong(salt)
                    writeLong(sessionId)
                    writeLong(serverMsgId)
                    writeInt(1)
                    writeInt(rpcResult.size)
                    writeRaw(rpcResult)
                    val rem = (size + 12) % 16
                    val padLen = 12 + (if (rem == 0) 0 else (16 - rem))
                    writeRaw(ByteArray(padLen))
                }.toByteArray()
                val outMsgKey = MtprotoCrypto.computeMsgKey2(authKey, inner, fromServer = true)
                val outKeyIv = MtprotoCrypto.deriveKdf2(authKey, outMsgKey, fromServer = true)
                val wirePayload = authKeyId + outMsgKey + MtprotoCrypto.aes256IgeEncrypt(outKeyIv.key, outKeyIv.iv, inner)
                val words = wirePayload.size / 4
                val framed = if (words < 127) {
                    byteArrayOf(words.toByte()) + wirePayload
                } else {
                    byteArrayOf(
                        0x7f.toByte(),
                        (words and 0xFF).toByte(),
                        ((words ushr 8) and 0xFF).toByte(),
                        ((words ushr 16) and 0xFF).toByte(),
                    ) + wirePayload
                }
                out.write(encCipher.update(framed))
                out.flush()
            }
        }

        private fun readFully(inp: InputStream, count: Int): ByteArray {
            val buf = ByteArray(count)
            var off = 0
            while (off < count) {
                val n = inp.read(buf, off, count - off)
                if (n < 0) throw IllegalStateException("EOF")
                off += n
            }
            return buf
        }

        private fun readFullyOrNull(inp: InputStream, count: Int): ByteArray? {
            val buf = ByteArray(count)
            val first = inp.read(buf, 0, count)
            if (first < 0) return null
            var off = first
            while (off < count) {
                val n = inp.read(buf, off, count - off)
                if (n < 0) return null
                off += n
            }
            return buf
        }

        override fun close() {
            closed.set(true)
            runCatching { server.close() }
        }
    }

    @Test
    fun `encodeSocks5TargetAddress uses ATYP 0x01 for IPv4 0x04 for IPv6 and 0x03 for domains`() {
        val ipv4 = SocketConnector.encodeSocks5TargetAddress("149.154.167.51")
        assertArrayEquals(byteArrayOf(0x01, 149.toByte(), 154.toByte(), 167.toByte(), 51), ipv4)

        val expectedIpv6 = byteArrayOf(0x04) + InetAddress.getByName("2001:b28:f23d:f001::a").address
        assertArrayEquals(expectedIpv6, SocketConnector.encodeSocks5TargetAddress("2001:b28:f23d:f001::a"))
        assertArrayEquals(expectedIpv6, SocketConnector.encodeSocks5TargetAddress("[2001:b28:f23d:f001::a]"))

        val domain = SocketConnector.encodeSocks5TargetAddress("core.telegram.org")
        assertEquals(0x03.toByte(), domain[0])
        assertEquals("core.telegram.org".length.toByte(), domain[1])
        assertEquals("core.telegram.org", String(domain, 2, domain.size - 2, Charsets.UTF_8))
    }

    @Test
    fun `invokeWithMigrationDetailed skips auth export on PHONE_MIGRATE and NETWORK_MIGRATE`() = runBlocking {
        val authKey = ByteArray(256).also { SecureRandom().nextBytes(it) }
        val authKeyId = MtprotoCrypto.sha1(authKey).copyOfRange(12, 20)
        val record = AuthKeyRecord(authKey, authKeyId, 42L, 0L)

        for (migrateErr in listOf("PHONE_MIGRATE_5", "NETWORK_MIGRATE_5")) {
            val dc2 = MockDcServer(authKey, authKeyId) { _, ctor ->
                when (ctor) {
                    TL_INVOKE_WITH_LAYER -> TlWriter().apply { writeInt(0x11223344) }.toByteArray()
                    TL_AUTH_SEND_CODE -> TlWriter().apply {
                        writeInt(TL_RPC_ERROR)
                        writeInt(303)
                        writeString(migrateErr)
                    }.toByteArray()
                    else -> TlWriter().apply {
                        writeInt(TL_RPC_ERROR)
                        writeInt(400)
                        writeString("UNEXPECTED_DC2_$ctor")
                    }.toByteArray()
                }
            }
            val dc5 = MockDcServer(authKey, authKeyId) { _, ctor ->
                when (ctor) {
                    TL_INVOKE_WITH_LAYER -> TlWriter().apply { writeInt(0x11223344) }.toByteArray()
                    TL_AUTH_SEND_CODE -> TlWriter().apply {
                        writeInt(TL_AUTH_SENT_CODE)
                        writeInt(0)
                        writeInt(TL_AUTH_SENT_CODE_TYPE_APP)
                        writeInt(5)
                        writeString("ok_hash")
                    }.toByteArray()
                    else -> TlWriter().apply {
                        writeInt(TL_RPC_ERROR)
                        writeInt(400)
                        writeString("UNEXPECTED_DC5_$ctor")
                    }.toByteArray()
                }
            }
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val pool = MtprotoClientPool(
                apiIdProvider = { 12345 },
                useTestDcProvider = { false },
                readOnlyProvider = { true },
                sessionStore = MemoryStore(record),
                proxyProvider = { null },
                scope = scope,
                connector = object : TransportConnector {
                    override suspend fun connect(dc: DcEndpoint, proxy: ProxyConfig?): Socket =
                        Socket("127.0.0.1", if (dc.id == 5) dc5.port else dc2.port)
                },
            )
            try {
                // Intentionally set ownerId != 0 and allowExportAuth = true to prove migration kind gates export.
                val res = withTimeout(10_000L) {
                    pool.invokeWithMigrationDetailed(
                        ownerKind = "user",
                        ownerId = 777L,
                        homeDc = 2,
                        function = ApiFunctions.authSendCode("+628111", 12345, "0123456789abcdef0123456789abcdef"),
                        methodFamily = "auth",
                        allowExportAuth = true,
                    )
                }
                assertEquals(5, res.dcId)
                assertFalse("$migrateErr must NOT call auth.exportAuthorization", dc2.receivedCtors.contains(TL_AUTH_EXPORT_AUTH))
                assertFalse("$migrateErr must NOT call auth.importAuthorization", dc5.receivedCtors.contains(TL_AUTH_IMPORT_AUTH))
            } finally {
                pool.shutdown()
                scope.cancel()
                dc2.close()
                dc5.close()
            }
        }
    }

    @Test
    fun `invokeWithMigrationDetailed exports auth once from authHomeDc on AUTH_KEY_UNREGISTERED`() = runBlocking {
        val authKey = ByteArray(256).also { SecureRandom().nextBytes(it) }
        val authKeyId = MtprotoCrypto.sha1(authKey).copyOfRange(12, 20)
        val record = AuthKeyRecord(authKey, authKeyId, 42L, 0L)
        val dc4Authorized = AtomicBoolean(false)
        val dc4Attempts = AtomicInteger(0)

        val dc2 = MockDcServer(authKey, authKeyId) { _, ctor ->
            when (ctor) {
                TL_INVOKE_WITH_LAYER -> TlWriter().apply { writeInt(0x11223344) }.toByteArray()
                TL_AUTH_EXPORT_AUTH -> TlWriter().apply {
                    writeInt(TL_AUTH_EXPORTED_AUTHORIZATION)
                    writeLong(999L)
                    writeBytes(byteArrayOf(1, 2, 3, 4))
                }.toByteArray()
                else -> TlWriter().apply {
                    writeInt(TL_RPC_ERROR)
                    writeInt(400)
                    writeString("UNEXPECTED_DC2_$ctor")
                }.toByteArray()
            }
        }
        val dc4 = MockDcServer(authKey, authKeyId) { _, ctor ->
            when (ctor) {
                TL_INVOKE_WITH_LAYER -> TlWriter().apply { writeInt(0x11223344) }.toByteArray()
                TL_AUTH_IMPORT_AUTH -> {
                    dc4Authorized.set(true)
                    TlWriter().apply { writeInt(0x11223344) }.toByteArray()
                }
                TL_UPLOAD_GET_FILE -> {
                    dc4Attempts.incrementAndGet()
                    if (!dc4Authorized.get()) {
                        TlWriter().apply {
                            writeInt(TL_RPC_ERROR)
                            writeInt(401)
                            writeString("AUTH_KEY_UNREGISTERED")
                        }.toByteArray()
                    } else {
                        TlWriter().apply {
                            writeInt(0x096a18d5) // upload.file#96a18d5
                            writeInt(0x3fedd339) // storage.fileUnknown
                            writeInt(100)
                            writeBytes(byteArrayOf(9, 8, 7, 6))
                        }.toByteArray()
                    }
                }
                else -> TlWriter().apply {
                    writeInt(TL_RPC_ERROR)
                    writeInt(400)
                    writeString("UNEXPECTED_DC4_$ctor")
                }.toByteArray()
            }
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val pool = MtprotoClientPool(
            apiIdProvider = { 12345 },
            useTestDcProvider = { false },
            readOnlyProvider = { true },
            sessionStore = MemoryStore(record),
            proxyProvider = { null },
            scope = scope,
            connector = object : TransportConnector {
                override suspend fun connect(dc: DcEndpoint, proxy: ProxyConfig?): Socket =
                    Socket("127.0.0.1", if (dc.id == 4) dc4.port else dc2.port)
            },
        )
        try {
            val res = withTimeout(10_000L) {
                pool.invokeWithMigrationDetailed(
                    ownerKind = "user",
                    ownerId = 777L,
                    homeDc = 4,
                    function = ApiFunctions.uploadGetFile(
                        vaultline.tl.InputDocumentFileLocation(1L, 2L, byteArrayOf(3)),
                        0L,
                        4096,
                    ),
                    methodFamily = "upload",
                    allowExportAuth = true,
                    authHomeDc = 2,
                )
            }
            assertEquals(4, res.dcId)
            assertTrue(dc4Authorized.get())
            assertEquals(2, dc4Attempts.get())
            assertTrue(dc2.receivedCtors.contains(TL_AUTH_EXPORT_AUTH))
            assertTrue(dc4.receivedCtors.contains(TL_AUTH_IMPORT_AUTH))
        } finally {
            pool.shutdown()
            scope.cancel()
            dc2.close()
            dc4.close()
        }
    }
}
