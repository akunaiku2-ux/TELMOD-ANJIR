/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.client

/**
 * Test end-to-end pake LoopbackMtprotoServer lokal buat nyimulasikan migrasi DC2 ke DC5 (PHONE_MIGRATE_5) pas auth.sendCode
 * tanpa deadlock atau export auth, sekalian cek WriteGate skip 6 string di InitConnection & isolasi test/prod DC.
 */

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.mtproto.AuthKeyRecord
import vaultline.mtproto.MtprotoCrypto
import vaultline.mtproto.ObfuscatedTransport
import vaultline.tl.ApiFunctions
import vaultline.tl.AuthAuthorizationResult
import vaultline.tl.AuthLoginTokenResult
import vaultline.tl.AuthSentCodeResult
import vaultline.tl.TL_AUTH_AUTHORIZATION
import vaultline.tl.TL_AUTH_EXPORT_AUTH
import vaultline.tl.TL_AUTH_EXPORT_LOGIN_TOKEN
import vaultline.tl.TL_AUTH_IMPORT_LOGIN_TOKEN
import vaultline.tl.TL_AUTH_LOGIN_TOKEN_MIGRATE_TO
import vaultline.tl.TL_AUTH_LOGIN_TOKEN_SUCCESS
import vaultline.tl.TL_AUTH_SEND_CODE
import vaultline.tl.TL_AUTH_SENT_CODE
import vaultline.tl.TL_AUTH_SENT_CODE_TYPE_APP
import vaultline.tl.TL_BAD_MSG_NOTIFICATION
import vaultline.tl.TL_INVOKE_WITH_LAYER
import vaultline.tl.TL_RPC_ERROR
import vaultline.tl.TL_RPC_RESULT
import vaultline.tl.TL_USER
import vaultline.tl.TlReader
import vaultline.tl.TlWriter
import java.io.InputStream
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.concurrent.thread

class MtprotoDcConnectionTest {
    private class InMemorySessionStore(private val preseededKey: AuthKeyRecord) : SessionStore {
        var deleteCount: Int = 0
        var lastTimeOffsetMs: Long? = null
        override suspend fun load(ownerKind: String, ownerId: Long, dcId: Int, isTestDc: Boolean): AuthKeyRecord = preseededKey
        override suspend fun save(ownerKind: String, ownerId: Long, dcId: Int, record: AuthKeyRecord, isTestDc: Boolean) = Unit
        override suspend fun updateSalt(ownerKind: String, ownerId: Long, dcId: Int, salt: Long, isTestDc: Boolean) = Unit
        override suspend fun updateTimeOffset(ownerKind: String, ownerId: Long, dcId: Int, timeOffsetMs: Long, isTestDc: Boolean) {
            lastTimeOffsetMs = timeOffsetMs
        }
        override suspend fun delete(ownerKind: String, ownerId: Long, dcId: Int, isTestDc: Boolean) {
            deleteCount++
        }
    }

    private data class ServerReply(
        val body: ByteArray,
        val wrapInRpcResult: Boolean = true,
        val serverMsgIdOverride: Long? = null,
    )

    private class LoopbackMtprotoServer(
        private val authKey: ByteArray,
        private val authKeyId: ByteArray,
        private val rawResponder: ((rawBody: ByteArray, callIndex: Int, clientMsgId: Long, seqNo: Int) -> ServerReply)? = null,
        private val responder: (rawBody: ByteArray, callIndex: Int) -> ByteArray = { _, _ -> ByteArray(0) },
    ) : AutoCloseable {
        val server = ServerSocket(0)
        val port: Int get() = server.localPort
        val receivedCtors = CopyOnWriteArrayList<Int>()
        val receivedMsgIds = CopyOnWriteArrayList<Long>()
        val receivedSendCodeMsgIds = CopyOnWriteArrayList<Long>()
        @Volatile
        var capturedInitHeader: ByteArray? = null
        private val closed = AtomicBoolean(false)
        private val worker: Thread

        init {
            worker = thread(isDaemon = true) {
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
            capturedInitHeader = header.copyOf()
            // From client's perspective:
            // txKey = header[8..40], txIv = header[40..56] -> server decrypts incoming with txKey/txIv
            // rxKey = reversed(header[8..56])[0..32], rxIv = reversed(header[8..56])[32..48] -> server encrypts outgoing
            val rev = header.copyOfRange(8, 56).reversedArray()
            val decCipher = Cipher.getInstance("AES/CTR/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, SecretKeySpec(header.copyOfRange(8, 40), "AES"), IvParameterSpec(header.copyOfRange(40, 56)))
            }
            val encCipher = Cipher.getInstance("AES/CTR/NoPadding").apply {
                init(Cipher.ENCRYPT_MODE, SecretKeySpec(rev.copyOfRange(0, 32), "AES"), IvParameterSpec(rev.copyOfRange(32, 48)))
            }
            // Advance decCipher past 64-byte init header.
            decCipher.update(ByteArray(64))

            var callIndex = 0
            var serverMsgSeq = 1L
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
                val encPayload = readFully(inp, packetLen)
                val packet = decCipher.update(encPayload)
                val msgKey = packet.copyOfRange(8, 24)
                val keyIv = MtprotoCrypto.deriveKdf2(authKey, msgKey, fromServer = false)
                val plain = MtprotoCrypto.aes256IgeDecrypt(keyIv.key, keyIv.iv, packet.copyOfRange(24, packet.size))
                val r = TlReader(plain)
                val salt = r.readLong()
                val sessionId = r.readLong()
                val clientMsgId = r.readLong()
                val seqNo = r.readInt()
                val bodyLen = r.readInt()
                val body = r.readRaw(bodyLen)
                val ctor = TlReader(body).readInt()
                receivedCtors.add(ctor)
                receivedMsgIds.add(clientMsgId)
                if (ctor == TL_AUTH_SEND_CODE) {
                    receivedSendCodeMsgIds.add(clientMsgId)
                }

                val reply = rawResponder?.invoke(body, callIndex++, clientMsgId, seqNo)
                    ?: ServerReply(responder(body, callIndex++))
                val rpcResult = if (reply.wrapInRpcResult) {
                    TlWriter(reply.body.size + 16).apply {
                        writeInt(TL_RPC_RESULT)
                        writeLong(clientMsgId)
                        writeRaw(reply.body)
                    }.toByteArray()
                } else {
                    reply.body
                }

                val serverNowSec = System.currentTimeMillis() / 1000L
                val serverMsgId = reply.serverMsgIdOverride
                    ?: ((serverNowSec shl 32) or ((serverMsgSeq++ * 4L + 1L) and 0xFFFFFFFFL))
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
                val outEnc = MtprotoCrypto.aes256IgeEncrypt(outKeyIv.key, outKeyIv.iv, inner)
                val wirePayload = authKeyId + outMsgKey + outEnc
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
    fun `pre-auth phone migration completes initConnection and auth sendCode without deadlocking or exporting auth`() =
        runBlocking {
            val authKey = ByteArray(256).also { SecureRandom().nextBytes(it) }
            val authKeyId = MtprotoCrypto.sha1(authKey).copyOfRange(12, 20)
            val record = AuthKeyRecord(authKey, authKeyId, 42L, 0L)

            val dc2Server = LoopbackMtprotoServer(authKey, authKeyId) { body, _ ->
                val ctor = TlReader(body).readInt()
                when (ctor) {
                    TL_INVOKE_WITH_LAYER -> TlWriter().apply { writeInt(0x11223344) }.toByteArray()
                    TL_AUTH_SEND_CODE -> TlWriter().apply {
                        writeInt(TL_RPC_ERROR)
                        writeInt(303)
                        writeString("PHONE_MIGRATE_5")
                    }.toByteArray()
                    else -> TlWriter().apply {
                        writeInt(TL_RPC_ERROR)
                        writeInt(400)
                        writeString("UNEXPECTED_CTOR")
                    }.toByteArray()
                }
            }

            val dc5Server = LoopbackMtprotoServer(authKey, authKeyId) { body, _ ->
                val ctor = TlReader(body).readInt()
                when (ctor) {
                    TL_INVOKE_WITH_LAYER -> TlWriter().apply { writeInt(0x11223344) }.toByteArray()
                    TL_AUTH_SEND_CODE -> TlWriter().apply {
                        writeInt(TL_AUTH_SENT_CODE)
                        writeInt(0)
                        writeInt(TL_AUTH_SENT_CODE_TYPE_APP)
                        writeInt(5)
                        writeString("real_hash_dc5")
                    }.toByteArray()
                    else -> TlWriter().apply {
                        writeInt(TL_RPC_ERROR)
                        writeInt(400)
                        writeString("UNEXPECTED_CTOR")
                    }.toByteArray()
                }
            }

            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val connector = object : TransportConnector {
                override suspend fun connect(dc: DcEndpoint, proxy: ProxyConfig?): Socket {
                    val port = if (dc.id == 5) dc5Server.port else dc2Server.port
                    return Socket("127.0.0.1", port)
                }
            }

            val pool = MtprotoClientPool(
                apiIdProvider = { 12345 },
                useTestDcProvider = { false },
                readOnlyProvider = { true },
                sessionStore = InMemorySessionStore(record),
                proxyProvider = { null },
                scope = scope,
                connector = connector,
            )

            try {
                val migrated = withTimeout(10_000L) {
                    pool.invokeWithMigrationDetailed(
                        ownerKind = "user",
                        ownerId = 0L,
                        homeDc = 2,
                        function = ApiFunctions.authSendCode("+628123456789", 12345, "0123456789abcdef0123456789abcdef"),
                        methodFamily = "auth",
                        allowExportAuth = false,
                    )
                }
                assertEquals(5, migrated.dcId)
                val sent = AuthSentCodeResult.decode(migrated.value) as AuthSentCodeResult.Sent
                assertEquals("APP", sent.typeName)
                assertEquals(5, sent.codeLength)
                assertEquals("real_hash_dc5", sent.phoneCodeHash)
                assertTrue(dc2Server.receivedCtors.contains(TL_INVOKE_WITH_LAYER))
                assertTrue(dc2Server.receivedCtors.contains(TL_AUTH_SEND_CODE))
                assertFalse(dc2Server.receivedCtors.contains(TL_AUTH_EXPORT_AUTH))
                assertTrue(dc5Server.receivedCtors.contains(TL_INVOKE_WITH_LAYER))
                assertTrue(dc5Server.receivedCtors.contains(TL_AUTH_SEND_CODE))
            } finally {
                pool.shutdown()
                scope.cancel()
                dc2Server.close()
                dc5Server.close()
            }
        }

    @Test
    fun `WriteGate accurately skips all 6 strings inside InitConnection`() {
        val readWrapped = vaultline.tl.InvokeWithLayer(
            query = vaultline.tl.InitConnection(
                apiId = 12345,
                deviceModel = "Pixel",
                systemVersion = "Android 15",
                appVersion = "1.0",
                systemLangCode = "id",
                langPack = "android",
                langCode = "id",
                query = ApiFunctions.helpGetConfig(),
            ),
        )
        val wRead = TlWriter().also { readWrapped.serialize(it) }.toByteArray()
        assertEquals(MethodClass.READ, WriteGate.classify(wRead))
        assertTrue(WriteGate.isAllowed(wRead, readOnlyMode = true))

        val writeWrapped = vaultline.tl.InvokeWithLayer(
            query = vaultline.tl.InitConnection(
                apiId = 12345,
                deviceModel = "Pixel",
                systemVersion = "Android 15",
                appVersion = "1.0",
                systemLangCode = "id",
                langPack = "android",
                langCode = "id",
                query = ApiFunctions.channelsCreateChannel("Vault", "desc"),
            ),
        )
        val wWrite = TlWriter().also { writeWrapped.serialize(it) }.toByteArray()
        assertEquals(MethodClass.WRITE, WriteGate.classify(wWrite))
        assertFalse(WriteGate.isAllowed(wWrite, readOnlyMode = true))
    }

    @Test
    fun `client pool isolates test and production DC connections`() {
        var useTest = false
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val authKey = ByteArray(256)
        val authKeyId = MtprotoCrypto.sha1(authKey).copyOfRange(12, 20)
        val pool = MtprotoClientPool(
            apiIdProvider = { 12345 },
            useTestDcProvider = { useTest },
            readOnlyProvider = { true },
            sessionStore = InMemorySessionStore(AuthKeyRecord(authKey, authKeyId, 1L, 0L)),
            proxyProvider = { null },
            scope = scope,
        )
        try {
            val prodConn = pool.connection("user", 0L, 2, "ctrl")
            useTest = true
            val testConn = pool.connection("user", 0L, 2, "ctrl")
            assertEquals("149.154.167.51", prodConn.dcEndpoint.host)
            assertEquals("149.154.167.40", testConn.dcEndpoint.host)
            assertTrue(prodConn !== testConn)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `qr loginTokenMigrateTo opens dc5 runs initConnection and calls importLoginToken on dc5 only`() =
        runBlocking {
            val authKey = ByteArray(256).also { SecureRandom().nextBytes(it) }
            val authKeyId = MtprotoCrypto.sha1(authKey).copyOfRange(12, 20)
            val record = AuthKeyRecord(authKey, authKeyId, 42L, 0L)
            val tokenBytes = byteArrayOf(10, 20, 30, 40, 50, 60)

            val dc2Server = LoopbackMtprotoServer(authKey, authKeyId) { body, _ ->
                when (TlReader(body).readInt()) {
                    TL_INVOKE_WITH_LAYER -> TlWriter().apply { writeInt(0x11223344) }.toByteArray()
                    TL_AUTH_EXPORT_LOGIN_TOKEN -> TlWriter().apply {
                        writeInt(TL_AUTH_LOGIN_TOKEN_MIGRATE_TO)
                        writeInt(5)
                        writeBytes(tokenBytes)
                    }.toByteArray()
                    else -> TlWriter().apply {
                        writeInt(TL_RPC_ERROR)
                        writeInt(400)
                        writeString("UNEXPECTED_DC2_CALL")
                    }.toByteArray()
                }
            }
            val dc5Server = LoopbackMtprotoServer(authKey, authKeyId) { body, _ ->
                when (TlReader(body).readInt()) {
                    TL_INVOKE_WITH_LAYER -> TlWriter().apply { writeInt(0x11223344) }.toByteArray()
                    TL_AUTH_IMPORT_LOGIN_TOKEN -> TlWriter().apply {
                        writeInt(TL_AUTH_LOGIN_TOKEN_SUCCESS)
                        writeInt(TL_AUTH_AUTHORIZATION)
                        writeInt(0)
                        writeInt(TL_USER)
                        writeInt((1 shl 1) or (1 shl 3))
                        writeInt(0)
                        writeLong(777888999L)
                        writeString("Siti")
                        writeString("sitivault")
                    }.toByteArray()
                    else -> TlWriter().apply {
                        writeInt(TL_RPC_ERROR)
                        writeInt(400)
                        writeString("UNEXPECTED_DC5_CALL")
                    }.toByteArray()
                }
            }

            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val pool = MtprotoClientPool(
                apiIdProvider = { 12345 },
                useTestDcProvider = { false },
                readOnlyProvider = { true },
                sessionStore = InMemorySessionStore(record),
                proxyProvider = { null },
                scope = scope,
                connector = object : TransportConnector {
                    override suspend fun connect(dc: DcEndpoint, proxy: ProxyConfig?): Socket =
                        Socket("127.0.0.1", if (dc.id == 5) dc5Server.port else dc2Server.port)
                },
            )
            try {
                val exportedRaw = withTimeout(10_000L) {
                    pool.connection("user", 0L, 2, "ctrl")
                        .invoke(ApiFunctions.authExportLoginToken(12345, "0123456789abcdef0123456789abcdef", emptyList()), "auth")
                }
                val migrate = AuthLoginTokenResult.decode(exportedRaw) as AuthLoginTokenResult.MigrateTo
                assertEquals(5, migrate.dcId)

                val importedRaw = withTimeout(10_000L) {
                    pool.connection("user", 0L, migrate.dcId, "ctrl")
                        .invoke(ApiFunctions.authImportLoginToken(migrate.token), "auth")
                }
                val success = AuthLoginTokenResult.decode(importedRaw) as AuthLoginTokenResult.Success
                val auth = success.authorization as AuthAuthorizationResult.Authorized
                assertEquals(777888999L, auth.user.id)
                assertFalse(dc2Server.receivedCtors.contains(TL_AUTH_IMPORT_LOGIN_TOKEN))
                assertTrue(dc5Server.receivedCtors.contains(TL_INVOKE_WITH_LAYER))
                assertTrue(dc5Server.receivedCtors.contains(TL_AUTH_IMPORT_LOGIN_TOKEN))
            } finally {
                pool.shutdown()
                scope.cancel()
                dc2Server.close()
                dc5Server.close()
            }
        }

    @Test
    fun `bad_msg_notification 16 updates timeOffset and resends auth sendCode with new msg_id`() =
        runBlocking {
            val authKey = ByteArray(256).also { SecureRandom().nextBytes(it) }
            val authKeyId = MtprotoCrypto.sha1(authKey).copyOfRange(12, 20)
            val record = AuthKeyRecord(authKey, authKeyId, 42L, 0L)
            val store = InMemorySessionStore(record)
            val shiftedFutureSec = (System.currentTimeMillis() / 1000L) + 600L
            val futureServerMsgId = (shiftedFutureSec shl 32) or 1L
            var sendCodeAttempts = 0

            val dc2Server = LoopbackMtprotoServer(
                authKey = authKey,
                authKeyId = authKeyId,
                rawResponder = { body, _, clientMsgId, seqNo ->
                    when (TlReader(body).readInt()) {
                        TL_INVOKE_WITH_LAYER -> ServerReply(TlWriter().apply { writeInt(0x11223344) }.toByteArray())
                        TL_AUTH_SEND_CODE -> {
                            sendCodeAttempts++
                            if (sendCodeAttempts == 1) {
                                ServerReply(
                                    body = TlWriter().apply {
                                        writeInt(TL_BAD_MSG_NOTIFICATION)
                                        writeLong(clientMsgId)
                                        writeInt(seqNo)
                                        writeInt(16)
                                    }.toByteArray(),
                                    wrapInRpcResult = false,
                                    serverMsgIdOverride = futureServerMsgId,
                                )
                            } else {
                                ServerReply(
                                    body = TlWriter().apply {
                                        writeInt(TL_AUTH_SENT_CODE)
                                        writeInt(0)
                                        writeInt(TL_AUTH_SENT_CODE_TYPE_APP)
                                        writeInt(5)
                                        writeString("hash_after_clock_fix")
                                    }.toByteArray(),
                                    serverMsgIdOverride = ((shiftedFutureSec + 1L) shl 32) or 5L,
                                )
                            }
                        }
                        else -> ServerReply(
                            TlWriter().apply {
                                writeInt(TL_RPC_ERROR)
                                writeInt(400)
                                writeString("UNEXPECTED_CTOR")
                            }.toByteArray(),
                        )
                    }
                },
            )

            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val pool = MtprotoClientPool(
                apiIdProvider = { 12345 },
                useTestDcProvider = { false },
                readOnlyProvider = { true },
                sessionStore = store,
                proxyProvider = { null },
                scope = scope,
                connector = object : TransportConnector {
                    override suspend fun connect(dc: DcEndpoint, proxy: ProxyConfig?): Socket =
                        Socket("127.0.0.1", dc2Server.port)
                },
            )
            try {
                val raw = withTimeout(10_000L) {
                    pool.connection("user", 0L, 2, "ctrl")
                        .invoke(ApiFunctions.authSendCode("+628123456789", 12345, "0123456789abcdef0123456789abcdef"), "auth")
                }
                val sent = AuthSentCodeResult.decode(raw) as AuthSentCodeResult.Sent
                assertEquals("hash_after_clock_fix", sent.phoneCodeHash)
                assertEquals(2, sendCodeAttempts)
                assertEquals(2, dc2Server.receivedSendCodeMsgIds.size)
                assertTrue(dc2Server.receivedSendCodeMsgIds[0] != dc2Server.receivedSendCodeMsgIds[1])
                val updatedOffset = store.lastTimeOffsetMs ?: 0L
                assertTrue("Expected positive timeOffset after future bad_msg_notification(16), got $updatedOffset", updatedOffset > 300_000L)
            } finally {
                pool.shutdown()
                scope.cancel()
                dc2Server.close()
            }
        }

    @Test
    fun `initConnection RPC error is surfaced and not swallowed`() =
        runBlocking {
            val authKey = ByteArray(256).also { SecureRandom().nextBytes(it) }
            val authKeyId = MtprotoCrypto.sha1(authKey).copyOfRange(12, 20)
            val record = AuthKeyRecord(authKey, authKeyId, 42L, 0L)

            val dc2Server = LoopbackMtprotoServer(authKey, authKeyId) { body, _ ->
                if (TlReader(body).readInt() == TL_INVOKE_WITH_LAYER) {
                    TlWriter().apply {
                        writeInt(TL_RPC_ERROR)
                        writeInt(400)
                        writeString("CONNECTION_LAYER_INVALID")
                    }.toByteArray()
                } else {
                    TlWriter().apply { writeInt(0x11223344) }.toByteArray()
                }
            }

            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val pool = MtprotoClientPool(
                apiIdProvider = { 12345 },
                useTestDcProvider = { false },
                readOnlyProvider = { true },
                sessionStore = InMemorySessionStore(record),
                proxyProvider = { null },
                scope = scope,
                connector = object : TransportConnector {
                    override suspend fun connect(dc: DcEndpoint, proxy: ProxyConfig?): Socket =
                        Socket("127.0.0.1", dc2Server.port)
                },
            )
            try {
                var thrown: MtprotoRpcException? = null
                try {
                    withTimeout(10_000L) {
                        pool.connection("user", 0L, 2, "ctrl")
                            .invoke(ApiFunctions.helpGetConfig(), "help")
                    }
                } catch (e: MtprotoRpcException) {
                    thrown = e
                }
                assertEquals("CONNECTION_LAYER_INVALID", thrown?.rpcMessage)
            } finally {
                pool.shutdown()
                scope.cancel()
                dc2Server.close()
            }
        }

    @Test
    fun `obfuscated transport writes dcId little endian in header bytes 60 to 62`() {
        val transport = ObfuscatedTransport(dcId = 5)
        val header = transport.createInitHeader()
        val decCipher = Cipher.getInstance("AES/CTR/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, SecretKeySpec(header.copyOfRange(8, 40), "AES"), IvParameterSpec(header.copyOfRange(40, 56)))
        }
        val plain = decCipher.update(header)
        assertEquals(0xef.toByte(), plain[56])
        assertEquals(0xef.toByte(), plain[57])
        assertEquals(0xef.toByte(), plain[58])
        assertEquals(0xef.toByte(), plain[59])
        assertEquals(0x05.toByte(), plain[60])
        assertEquals(0x00.toByte(), plain[61])
    }
}
