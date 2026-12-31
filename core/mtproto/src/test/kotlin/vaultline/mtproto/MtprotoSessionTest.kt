/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.mtproto
import vaultline.tl.TL_PONG

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.math.BigInteger
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey
import vaultline.tl.GzipCodec
import vaultline.tl.MtPing
import vaultline.tl.ResPq
import vaultline.tl.TL_BAD_MSG_NOTIFICATION
import vaultline.tl.TL_BAD_SERVER_SALT
import vaultline.tl.TL_CLIENT_DH_INNER_DATA
import vaultline.tl.TL_DH_GEN_OK
import vaultline.tl.TL_FUTURE_SALTS
import vaultline.tl.TL_GET_FUTURE_SALTS
import vaultline.tl.TL_GZIP_PACKED
import vaultline.tl.TL_MSG_CONTAINER
import vaultline.tl.TL_MSGS_ACK
import vaultline.tl.TL_PQ_INNER_DATA_DC
import vaultline.tl.TL_REQ_DH_PARAMS
import vaultline.tl.TL_REQ_PQ_MULTI
import vaultline.tl.TL_RPC_ERROR
import vaultline.tl.TL_RPC_RESULT
import vaultline.tl.TL_SERVER_DH_INNER_DATA
import vaultline.tl.TL_SERVER_DH_PARAMS_OK
import vaultline.tl.TL_SET_CLIENT_DH_PARAMS
import vaultline.tl.TL_VECTOR
import vaultline.tl.TlReader
import vaultline.tl.TlWriter

class MtprotoSessionTest {

    private var nowMs = 1_700_000_000_123L
    private val authKey = ByteArray(256) { (it * 13 + 5).toByte() }
    private val authKeyId = MtprotoCrypto.sha1(authKey).copyOfRange(12, 20)
    private val salt0 = 0x1122334455667788L

    private var sessionId: Long = 0L
    private lateinit var session: MtprotoSession

    private fun nowSec(): Long = nowMs / 1000L

    private data class Decoded(
        val salt: Long,
        val sessionId: Long,
        val msgId: Long,
        val seqNo: Int,
        val body: ByteArray,
        val padLen: Int,
    )

    @Before
    fun setUp() {
        session = MtprotoSession(
            dcId = 2,
            rsaKeys = emptyList(),
            existingAuthKey = AuthKeyRecord(authKey.copyOf(), authKeyId.copyOf(), salt0, 0L),
            clockMs = { nowMs },
        )
    }

    private fun decryptClient(packet: ByteArray): Decoded {
        assertArrayEquals(authKeyId, packet.copyOfRange(0, 8))
        val msgKey = packet.copyOfRange(8, 24)
        val kiv = MtprotoCrypto.deriveKdf2(authKey, msgKey, fromServer = false)
        val plain = MtprotoCrypto.aes256IgeDecrypt(kiv.key, kiv.iv, packet.copyOfRange(24, packet.size))
        val r = TlReader(plain)
        val salt = r.readLong()
        val sid = r.readLong()
        val msgId = r.readLong()
        val seq = r.readInt()
        val len = r.readInt()
        val body = r.readRaw(len)
        return Decoded(salt, sid, msgId, seq, body, r.remaining)
    }

    private fun writesOf(outputs: List<Output>): List<Decoded> =
        outputs.filterIsInstance<Output.Write>().map { decryptClient(it.data) }

    private fun send(reqId: Long, body: ByteArray, contentRelated: Boolean = true): Pair<List<Output>, Decoded> {
        val outs = session.handle(Input.Send(OutgoingRequest(reqId, body, contentRelated)))
        val decoded = writesOf(outs).single()
        sessionId = decoded.sessionId
        return outs to decoded
    }

    private fun learnSession() {
        if (sessionId == 0L) send(999_999L, byteArrayOf(0, 0, 0, 0))
    }

    private fun serverMsgId(sec: Long, fracUnits: Int = 0): Long =
        (sec shl 32) or ((fracUnits shl 2) or 1).toLong()

    private fun serverPacket(msgId: Long, seqNo: Int, body: ByteArray, salt: Long = salt0): ByteArray {
        val inner = TlWriter(64 + body.size + 32)
        inner.writeLong(salt)
        inner.writeLong(sessionId)
        inner.writeLong(msgId)
        inner.writeInt(seqNo)
        inner.writeInt(body.size)
        inner.writeRaw(body)
        var padLen = 16 - ((32 + body.size) % 16)
        if (padLen < 12) padLen += 16
        inner.writeRaw(ByteArray(padLen) { 0xAB.toByte() })
        val plain = inner.toByteArray()
        val msgKey = MtprotoCrypto.computeMsgKey2(authKey, plain, fromServer = true)
        val kiv = MtprotoCrypto.deriveKdf2(authKey, msgKey, fromServer = true)
        val enc = MtprotoCrypto.aes256IgeEncrypt(kiv.key, kiv.iv, plain)
        return authKeyId + msgKey + enc
    }

    private fun rpcResultBody(reqMsgId: Long, result: ByteArray): ByteArray {
        val w = TlWriter(64 + result.size)
        w.writeInt(TL_RPC_RESULT); w.writeLong(reqMsgId); w.writeRaw(result)
        return w.toByteArray()
    }

    @Test
    fun outgoingStructureSeqParityAndMonotonicMsgId() {
        val (_, d1) = send(1L, byteArrayOf(1, 0, 0, 0, 5, 0, 0, 0))
        assertEquals(salt0, d1.salt)
        assertEquals(0L, d1.msgId and 3L)
        assertEquals(1, d1.seqNo)
        assertEquals(8, d1.body.size)
        assertTrue(d1.padLen in 12..1024)
        val (_, d2) = send(2L, byteArrayOf(2, 0, 0, 0))
        assertTrue(d2.msgId > d1.msgId)
        assertEquals(3, d2.seqNo)
    }

    @Test
    fun nonContentRelatedDoesNotConsumeContentSeq() {
        val pingW = TlWriter(16); MtPing(42L).serialize(pingW)
        val (_, dp) = send(50L, pingW.toByteArray(), contentRelated = false)
        assertEquals(0, dp.seqNo)
        val (_, dc) = send(51L, byteArrayOf(1, 0, 0, 0))
        assertEquals(1, dc.seqNo)
    }

    @Test
    fun rpcResultAndErrorRouting() {
        val (_, sent) = send(10L, ByteArray(8))
        val result = byteArrayOf(0x55, 0, 0, 0, 9, 8, 7, 4)
        val outs = session.handle(
            Input.Bytes(serverPacket(serverMsgId(nowSec()), 1, rpcResultBody(sent.msgId, result))),
        )
        val resp = outs.filterIsInstance<Output.Response>().single()
        assertEquals(10L, resp.requestId)
        assertArrayEquals(result, resp.body)

        val (_, sent2) = send(11L, ByteArray(8))
        val errW = TlWriter(64)
        errW.writeInt(TL_RPC_RESULT); errW.writeLong(sent2.msgId)
        errW.writeInt(TL_RPC_ERROR); errW.writeInt(420); errW.writeString("FLOOD_WAIT_3")
        val outs2 = session.handle(
            Input.Bytes(serverPacket(serverMsgId(nowSec(), 4), 1, errW.toByteArray())),
        )
        val failure = outs2.filterIsInstance<Output.RpcFailure>().single()
        assertEquals(11L, failure.requestId)
        assertEquals(420, failure.code)
        assertEquals("FLOOD_WAIT_3", failure.message)
    }

    @Test
    fun ackFlushesOnTickAfterTwoSeconds() {
        learnSession()
        val unknownBody = byteArrayOf(0x78, 0x56, 0x34, 0x12, 0, 0, 0, 0)
        val m1 = serverMsgId(nowSec(), 0)
        val m2 = serverMsgId(nowSec(), 4)
        val o1 = session.handle(Input.Bytes(serverPacket(m1, 1, unknownBody)))
        assertTrue(o1.filterIsInstance<Output.Write>().isEmpty())
        val o2 = session.handle(Input.Bytes(serverPacket(m2, 1, unknownBody)))
        assertTrue(o2.filterIsInstance<Output.Write>().isEmpty())
        nowMs += 2_000L
        val o3 = session.handle(Input.Tick(nowMs))
        val ackWrites = writesOf(o3)
        assertEquals(1, ackWrites.size)
        val r = TlReader(ackWrites[0].body)
        assertEquals(TL_MSGS_ACK, r.readInt())
        assertEquals(TL_VECTOR, r.readInt())
        assertEquals(2, r.readInt())
        assertEquals(m1, r.readLong())
        assertEquals(m2, r.readLong())
    }

    @Test
    fun replayedPacketIsFatal() {
        learnSession()
        val pkt = serverPacket(serverMsgId(nowSec(), 8), 1, byteArrayOf(0x78, 0x56, 0x34, 0x12, 0, 0, 0, 0))
        val first = session.handle(Input.Bytes(pkt))
        assertTrue(first.filterIsInstance<Output.Fatal>().isEmpty())
        val second = session.handle(Input.Bytes(pkt))
        val fatal = second.filterIsInstance<Output.Fatal>().singleOrNull()
        assertEquals(ProtocolErrorCode.REPLAY_OR_TIME_WINDOW, fatal?.error?.code)
    }

    @Test
    fun badServerSaltRotatesAndResendsWithNewSalt() {
        val body = byteArrayOf(3, 0, 0, 0, 1, 2, 3, 4)
        val (_, sent) = send(20L, body)
        val w = TlWriter(48)
        w.writeInt(TL_BAD_SERVER_SALT); w.writeLong(sent.msgId); w.writeInt(1); w.writeInt(48); w.writeLong(999888L)
        val outs = session.handle(Input.Bytes(serverPacket(serverMsgId(nowSec(), 8), 0, w.toByteArray())))
        assertTrue(outs.filterIsInstance<Output.SaltChanged>().any { it.salt == 999888L })
        val resent = writesOf(outs).single()
        assertEquals(999888L, resent.salt)
        assertTrue(resent.msgId != sent.msgId)
        assertArrayEquals(body, resent.body)
        // Respons ke percobaan baru tetap ter-route.
        val outs2 = session.handle(
            Input.Bytes(serverPacket(serverMsgId(nowSec(), 12), 1, rpcResultBody(resent.msgId, byteArrayOf(1, 0, 0, 0)))),
        )
        assertEquals(20L, outs2.filterIsInstance<Output.Response>().single().requestId)
    }

    @Test
    fun badMsg16RecalibratesClockAndResends() {
        val (_, sent) = send(21L, ByteArray(8))
        val w = TlWriter(40)
        w.writeInt(TL_BAD_MSG_NOTIFICATION); w.writeLong(sent.msgId); w.writeInt(1); w.writeInt(16)
        val serverFutureSec = nowSec() + 120L
        val outs = session.handle(Input.Bytes(serverPacket(serverMsgId(serverFutureSec, 0), 0, w.toByteArray())))
        assertTrue(outs.filterIsInstance<Output.TimeOffsetChanged>().isNotEmpty())
        val resent = writesOf(outs).single()
        val resentSec = resent.msgId ushr 32
        assertTrue("resend sec=$resentSec expected ~$serverFutureSec", resentSec in (serverFutureSec - 1)..(serverFutureSec + 1))
    }

    @Test
    fun futureSaltsRequestResponseAndHourlyRotation() {
        learnSession()
        val outs = session.requestFutureSalts(num = 64, nowMs = nowMs)
        val req = writesOf(outs).single()
        val bodyR = TlReader(req.body)
        assertEquals(TL_GET_FUTURE_SALTS, bodyR.readInt())
        assertEquals(64, bodyR.readInt())

        val w = TlWriter(128)
        w.writeInt(TL_FUTURE_SALTS); w.writeLong(req.msgId); w.writeInt(nowSec().toInt())
        w.writeInt(2)
        w.writeInt((nowSec() - 60).toInt()); w.writeInt((nowSec() + 3600).toInt()); w.writeLong(777L)
        w.writeInt((nowSec() + 3600).toInt()); w.writeInt((nowSec() + 7200).toInt()); w.writeLong(888L)
        session.handle(Input.Bytes(serverPacket(serverMsgId(nowSec(), 16), 0, w.toByteArray())))
        assertFalse(session.needsFutureSalts(nowSec()))

        nowMs += 3_601_000L
        val tickOuts = session.handle(Input.Tick(nowMs))
        assertTrue(tickOuts.filterIsInstance<Output.SaltChanged>().any { it.salt == 888L })
    }

    @Test
    fun gzipWrappedAndContainerRpcResultsDispatch() {
        val (_, sent) = send(30L, ByteArray(8))
        val result = byteArrayOf(7, 0, 0, 0, 1, 2, 3, 4)
        val gzW = TlWriter(256)
        gzW.writeInt(TL_GZIP_PACKED); gzW.writeBytes(GzipCodec.gzip(rpcResultBody(sent.msgId, result)))
        val outs = session.handle(Input.Bytes(serverPacket(serverMsgId(nowSec(), 20), 1, gzW.toByteArray())))
        val resp = outs.filterIsInstance<Output.Response>().single()
        assertEquals(30L, resp.requestId)
        assertArrayEquals(result, resp.body)

        val (_, sent2) = send(31L, ByteArray(8))
        val inner = rpcResultBody(sent2.msgId, byteArrayOf(9, 0, 0, 0))
        val contW = TlWriter(256)
        contW.writeInt(TL_MSG_CONTAINER); contW.writeInt(1)
        contW.writeLong(serverMsgId(nowSec(), 24)); contW.writeInt(1); contW.writeInt(inner.size); contW.writeRaw(inner)
        val outs2 = session.handle(Input.Bytes(serverPacket(serverMsgId(nowSec(), 28), 1, contW.toByteArray())))
        assertEquals(31L, outs2.filterIsInstance<Output.Response>().single().requestId)
    }

    @Test
    fun nestedContainerIsFatal() {
        learnSession()
        val innerCont = TlWriter(16); innerCont.writeInt(TL_MSG_CONTAINER); innerCont.writeInt(0)
        val contW = TlWriter(128)
        contW.writeInt(TL_MSG_CONTAINER); contW.writeInt(1)
        contW.writeLong(serverMsgId(nowSec(), 32)); contW.writeInt(1)
        contW.writeInt(innerCont.toByteArray().size); contW.writeRaw(innerCont.toByteArray())
        val outs = session.handle(Input.Bytes(serverPacket(serverMsgId(nowSec(), 36), 0, contW.toByteArray())))
        assertTrue(outs.filterIsInstance<Output.Fatal>().isNotEmpty())
    }

    // ------------------------------------------------------------------
    // Handshake DH penuh melawan server palsu (RSA asli + prima 2048-bit).
    // ------------------------------------------------------------------

    companion object {
        private const val DH_PRIME_HEX = "8a64767316519e83d3fadbb669ee919b4f99d85546accf39550a389a3104c0fd0794bddbae9cd1ff77a3c60e50952c419eaf1c7f4ae9218d9c90032290f91975f75141c385a3ecb24cd670c00a9a32a59e2ee575d74981ddcafde7cadc7b14a467211a4d581cdd727359e3f516062ab48fdecfaa1731e6cac788ce298d4569c03018d292c137af6cff9bcf35603786354be6ffd0c82e67b297785597f7615472a919cbbe1627ce771325661cabfdba72ccbb4ceb87bd59d4cd7a954629705847ea9590492b5b72d6894eae8077aec7dcb8f4b6cd2ce944ea6b2e7056c6efa3cad373a118adadcc712fcd59cb3d0fbcae5adbf185888baf91ca1d36c4af7c6057"
        private val dhPrime: BigInteger = BigInteger(DH_PRIME_HEX, 16)
        private val rsaKeyPair: KeyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        private val rsaPublic = rsaKeyPair.public as RSAPublicKey
        private val rsaPrivate = rsaKeyPair.private as RSAPrivateKey
        private val serverPublicKey = MtprotoRsaPublicKey(rsaPublic.modulus, rsaPublic.publicExponent)
    }

    private fun leLong(bytes: ByteArray, off: Int): Long {
        var v = 0L
        for (i in 0..7) v = v or ((bytes[off + i].toLong() and 0xFFL) shl (i * 8))
        return v
    }

    private fun wrapUnencrypted(body: ByteArray, msgId: Long): ByteArray {
        val w = TlWriter(32 + body.size)
        w.writeLong(0L); w.writeLong(msgId); w.writeInt(body.size); w.writeRaw(body)
        return w.toByteArray()
    }

    private fun parseUnencrypted(packet: ByteArray): Pair<Long, ByteArray> {
        val r = TlReader(packet)
        assertArrayEquals(ByteArray(8), r.readRaw(8))
        val msgId = r.readLong()
        val len = r.readInt()
        return msgId to r.readRaw(len)
    }

    private fun rsaPadDecrypt(encrypted: ByteArray): ByteArray {
        val m = BigInteger(1, encrypted).modPow(rsaPrivate.privateExponent, rsaPublic.modulus)
        val dec = MtprotoCrypto.toUnsignedBytes(m, 256)
        val tempKeyXor = dec.copyOfRange(0, 32)
        val aesEnc = dec.copyOfRange(32, 256)
        val tempKey = MtprotoCrypto.xor(tempKeyXor, MtprotoCrypto.sha256(aesEnc))
        val withHash = MtprotoCrypto.aes256IgeDecrypt(tempKey, ByteArray(32), aesEnc)
        val data = withHash.copyOfRange(0, 192).reversedArray()
        assertArrayEquals(MtprotoCrypto.sha256(tempKey, data), withHash.copyOfRange(192, 224))
        return data
    }

    private data class HandshakeOutcome(val outputs: List<Output>, val expectedAuthKey: ByteArray?, val expectedSalt: Long?)

    private fun runFakeHandshake(tamperHash: Boolean): HandshakeOutcome {
        val clock = 1_700_000_000_123L
        val hs = MtprotoSession(
            dcId = 2,
            rsaKeys = listOf(serverPublicKey),
            existingAuthKey = null,
            clockMs = { clock },
        )
        val serverMsgId = ((clock / 1000L) shl 32) or 1L

        // 1) req_pq_multi
        val startOuts = hs.startHandshake(clock)
        val startWrite = startOuts.filterIsInstance<Output.Write>().single()
        val (_, reqPqBody) = parseUnencrypted(startWrite.data)
        val rpq = TlReader(reqPqBody)
        assertEquals(TL_REQ_PQ_MULTI, rpq.readInt())
        val nonce = rpq.readInt128()

        // 2) resPQ
        val serverNonce = ByteArray(16) { (50 + it).toByte() }
        val pTest = BigInteger.valueOf(1_000_003L)
        val qTest = BigInteger.valueOf(1_000_033L)
        val pqVal = pTest.multiply(qTest)
        val pqBytes = MtprotoCrypto.toUnsignedBytes(pqVal, 8)
        val resW = TlWriter(256)
        ResPq(nonce, serverNonce, pqBytes, listOf(serverPublicKey.fingerprint)).serialize(resW)
        val stage2 = hs.handle(Input.Bytes(wrapUnencrypted(resW.toByteArray(), serverMsgId)))
        val reqDhWrite = stage2.filterIsInstance<Output.Write>().singleOrNull()
            ?: fail("Tidak ada req_DH_params setelah resPQ: $stage2").let { throw AssertionError() }
        val (_, reqDhBody) = parseUnencrypted(reqDhWrite.data)
        val rd = TlReader(reqDhBody)
        assertEquals(TL_REQ_DH_PARAMS, rd.readInt())
        assertArrayEquals(nonce, rd.readInt128())
        assertArrayEquals(serverNonce, rd.readInt128())
        val pBytes = rd.readBytes(); val qBytes = rd.readBytes()
        assertEquals(serverPublicKey.fingerprint, rd.readLong())
        val encryptedData = rd.readBytes()

        // 3) Server mendekripsi RSA_PAD, memverifikasi pq, membangun DH params.
        val innerData = rsaPadDecrypt(encryptedData)
        val ir = TlReader(innerData)
        assertEquals(TL_PQ_INNER_DATA_DC, ir.readInt())
        ir.readBytes() // pq
        val pBack = BigInteger(1, ir.readBytes()); val qBack = BigInteger(1, ir.readBytes())
        assertEquals(pqVal, pBack.multiply(qBack))
        ir.readInt128(); ir.readInt128() // nonce, server_nonce
        val newNonce = ir.readInt256()
        assertEquals(2, ir.readInt()) // dc

        val aBytes = ByteArray(32) { (it * 3 + 11).toByte() }
        val a = BigInteger(1, aBytes)
        val g = BigInteger.valueOf(2)
        val gA = g.modPow(a, dhPrime)
        val innerW = TlWriter(512)
        innerW.writeInt(TL_SERVER_DH_INNER_DATA)
        innerW.writeInt128(nonce); innerW.writeInt128(serverNonce)
        innerW.writeInt(2)
        innerW.writeBytes(MtprotoCrypto.toMinimalUnsignedBytes(dhPrime))
        innerW.writeBytes(MtprotoCrypto.toUnsignedBytes(gA, 256))
        innerW.writeInt((clock / 1000L).toInt())
        val innerBytes = innerW.toByteArray()
        var answer = MtprotoCrypto.sha1(innerBytes) + innerBytes
        val padLen = (16 - (answer.size % 16)) % 16
        if (padLen > 0) answer += ByteArray(padLen) { 0x5A }
        val tmp = MtprotoCrypto.computeTempDhKeyIv(newNonce, serverNonce)
        val encryptedAnswer = MtprotoCrypto.aes256IgeEncrypt(tmp.key, tmp.iv, answer)
        val okW = TlWriter(1024)
        okW.writeInt(TL_SERVER_DH_PARAMS_OK)
        okW.writeInt128(nonce); okW.writeInt128(serverNonce)
        okW.writeBytes(encryptedAnswer)
        val stage3 = hs.handle(Input.Bytes(wrapUnencrypted(okW.toByteArray(), serverMsgId)))
        val setParamsWrite = stage3.filterIsInstance<Output.Write>().singleOrNull()
            ?: fail("Tidak ada set_client_DH_params: $stage3").let { throw AssertionError() }

        // 4) Server membaca g_b, menghitung shared secret & dh_gen_ok.
        val (_, setBody) = parseUnencrypted(setParamsWrite.data)
        val sr = TlReader(setBody)
        assertEquals(TL_SET_CLIENT_DH_PARAMS, sr.readInt())
        sr.readInt128(); sr.readInt128()
        val clientEnc = sr.readBytes()
        val clientPlain = MtprotoCrypto.aes256IgeDecrypt(tmp.key, tmp.iv, clientEnc)
        val clientData = clientPlain.copyOfRange(20, clientPlain.size)
        val cr = TlReader(clientData)
        assertEquals(TL_CLIENT_DH_INNER_DATA, cr.readInt())
        cr.readInt128(); cr.readInt128()
        cr.readLong() // retry_id
        val gB = BigInteger(1, cr.readBytes())
        val shared = gB.modPow(a, dhPrime)
        val expectedKey = MtprotoCrypto.toUnsignedBytes(shared, 256)
        val auxHash = MtprotoCrypto.sha1(expectedKey).copyOfRange(0, 8)
        var hash1 = MtprotoCrypto.sha1(newNonce, byteArrayOf(0x01), auxHash).copyOfRange(4, 20)
        if (tamperHash) {
            hash1 = hash1.copyOf()
            hash1[0] = (hash1[0].toInt() xor 0xFF).toByte()
        }
        val genW = TlWriter(128)
        genW.writeInt(TL_DH_GEN_OK)
        genW.writeInt128(nonce); genW.writeInt128(serverNonce); genW.writeInt128(hash1)
        val outs = hs.handle(Input.Bytes(wrapUnencrypted(genW.toByteArray(), serverMsgId)))
        val expectedSalt = leLong(MtprotoCrypto.xor(newNonce.copyOfRange(0, 8), serverNonce.copyOfRange(0, 8)), 0)
        return HandshakeOutcome(outs, expectedKey, expectedSalt)
    }

    @Test
    fun handshakeFullFakeServerSucceeds() {
        val outcome = runFakeHandshake(tamperHash = false)
        val created = outcome.outputs.filterIsInstance<Output.AuthKeyCreated>().singleOrNull()
            ?: fail("AuthKeyCreated tidak ditemukan: ${outcome.outputs}").let { throw AssertionError() }
        assertArrayEquals(outcome.expectedAuthKey, created.record.authKey)
        assertEquals(outcome.expectedSalt, created.record.serverSalt)
        assertArrayEquals(
            MtprotoCrypto.sha1(outcome.expectedAuthKey!!).copyOfRange(12, 20),
            created.record.authKeyId,
        )
    }

    @Test
    fun handshakeTamperedNonceHashFails() {
        val outcome = runFakeHandshake(tamperHash = true)
        assertTrue(outcome.outputs.filterIsInstance<Output.AuthKeyCreated>().isEmpty())
        assertTrue(outcome.outputs.filterIsInstance<Output.Fatal>().any { it.error.code == ProtocolErrorCode.HANDSHAKE_FAILED })
    }

    @Test
    fun pongEmitsPongReceivedWithPingId() {
        val pingW = TlWriter(16); MtPing(0x123456789L).serialize(pingW)
        val (_, sent) = send(88L, pingW.toByteArray(), contentRelated = true)
        val pongW = TlWriter(32).apply {
            writeInt(TL_PONG); writeLong(sent.msgId); writeLong(0x123456789L)
        }
        val outs = session.handle(Input.Bytes(serverPacket(serverMsgId(nowSec()), 1, pongW.toByteArray())))
        assertEquals(0x123456789L, outs.filterIsInstance<Output.PongReceived>().single().pingId)
        assertEquals(88L, outs.filterIsInstance<Output.Response>().single().requestId)
    }

    @Test
    fun storedOffsetWinsOverInitialSeed() {
        val seeded = MtprotoSession(
            dcId = 2,
            rsaKeys = emptyList(),
            existingAuthKey = AuthKeyRecord(authKey.copyOf(), authKeyId.copyOf(), salt0, 0L),
            initialTimeOffsetMs = 120_000L,
            clockMs = { nowMs },
        )
        val outs = seeded.handle(Input.Send(OutgoingRequest(5L, byteArrayOf(1, 0, 0, 0), true)))
        val dec = writesOf(outs).single()
        assertEquals(nowSec(), dec.msgId ushr 32)
    }
}
