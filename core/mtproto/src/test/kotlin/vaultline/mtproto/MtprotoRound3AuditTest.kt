/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.mtproto

/**
 * Kumpulan tes regresi audit ronde 3 buat MTProto 2.0: container seq_no & gzip nested container,
 * alias msg_resend_req + msgs_state_info, rotasi future_salts bare vector, reset replay window pas bad_msg 32/33,
 * parity handshake, media DC negatif di Obfuscated2, dan batas keamanan SRP-6a.
 */

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.tl.GzipCodec
import vaultline.tl.MtContainer
import vaultline.tl.MtContainerEntry
import vaultline.tl.MtFutureSalts
import vaultline.tl.MtMsgsAck
import vaultline.tl.MtMsgsStateInfo
import vaultline.tl.TL_BAD_MSG_NOTIFICATION
import vaultline.tl.TL_FUTURE_SALTS
import vaultline.tl.TL_GET_FUTURE_SALTS
import vaultline.tl.TL_GZIP_PACKED
import vaultline.tl.TL_MSGS_ACK
import vaultline.tl.TL_MSGS_ALL_INFO
import vaultline.tl.TL_MSGS_STATE_INFO
import vaultline.tl.TL_MSGS_STATE_REQ
import vaultline.tl.TL_MSG_CONTAINER
import vaultline.tl.TL_MSG_RESEND_ANS_REQ
import vaultline.tl.TL_MSG_RESEND_REQ
import vaultline.tl.TL_NEW_SESSION_CREATED
import vaultline.tl.TL_PING
import vaultline.tl.TL_PONG
import vaultline.tl.TL_RPC_RESULT
import vaultline.tl.TlException
import vaultline.tl.TlReader
import vaultline.tl.TlWriter
import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class MtprotoRound3AuditTest {
    private fun newReadySession(nowMs: Long = 1_750_000_000_000L, salt: Long = 42L): Triple<MtprotoSession, ByteArray, ByteArray> {
        val authKey = ByteArray(256).also { SecureRandom().nextBytes(it) }
        val authKeyId = MtprotoCrypto.sha1(authKey).copyOfRange(12, 20)
        val session = MtprotoSession(
            dcId = 2,
            rsaKeys = OfficialTelegramKeys.productionKeys,
            existingAuthKey = AuthKeyRecord(authKey, authKeyId, salt, 0L),
            clockMs = { nowMs },
        )
        return Triple(session, authKey, authKeyId)
    }

    private fun decryptClientPacket(authKey: ByteArray, pkt: ByteArray): Triple<Long, Long, ByteArray> {
        val msgKey = pkt.copyOfRange(8, 24)
        val keyIv = MtprotoCrypto.deriveKdf2(authKey, msgKey, fromServer = false)
        val plain = MtprotoCrypto.aes256IgeDecrypt(keyIv.key, keyIv.iv, pkt.copyOfRange(24, pkt.size))
        val r = TlReader(plain)
        r.readLong() // salt
        val sessionId = r.readLong()
        val msgId = r.readLong()
        r.readInt() // seqNo
        val len = r.readInt()
        val body = r.readRaw(len)
        return Triple(sessionId, msgId, body)
    }

    private fun extractClientSalt(authKey: ByteArray, pkt: ByteArray): Long {
        val msgKey = pkt.copyOfRange(8, 24)
        val keyIv = MtprotoCrypto.deriveKdf2(authKey, msgKey, fromServer = false)
        val plain = MtprotoCrypto.aes256IgeDecrypt(keyIv.key, keyIv.iv, pkt.copyOfRange(24, pkt.size))
        return TlReader(plain).readLong()
    }

    private fun encryptServerPacket(
        authKey: ByteArray,
        authKeyId: ByteArray,
        salt: Long,
        sessionId: Long,
        msgId: Long,
        seqNo: Int,
        body: ByteArray,
    ): ByteArray {
        val inner = TlWriter(64 + body.size).apply {
            writeLong(salt)
            writeLong(sessionId)
            writeLong(msgId)
            writeInt(seqNo)
            writeInt(body.size)
            writeRaw(body)
            val rem = (size + 12) % 16
            val padLen = 12 + (if (rem == 0) 0 else (16 - rem))
            writeRaw(ByteArray(padLen))
        }.toByteArray()
        val msgKey = MtprotoCrypto.computeMsgKey2(authKey, inner, fromServer = true)
        val keyIv = MtprotoCrypto.deriveKdf2(authKey, msgKey, fromServer = true)
        return authKeyId + msgKey + MtprotoCrypto.aes256IgeEncrypt(keyIv.key, keyIv.iv, inner)
    }

    private fun bootstrapSessionMeta(session: MtprotoSession, authKey: ByteArray): Pair<Long, Long> {
        val ping = TlWriter(16).apply { writeInt(TL_PING); writeLong(7L) }.toByteArray()
        val out = session.handle(Input.Send(OutgoingRequest(100L, ping, contentRelated = true)))
        val pkt = (out.first { it is Output.Write } as Output.Write).data
        val (sessionId, msgId, _) = decryptClientPacket(authKey, pkt)
        return sessionId to msgId
    }

    @Test
    fun `container with even seqNo 0 accepts content-related inner message with odd seqNo`() {
        val nowMs = 1_750_000_000_000L
        val (session, key, keyId) = newReadySession(nowMs)
        val (sessionId, _) = bootstrapSessionMeta(session, key)
        val nowSec = nowMs / 1000L
        val updateBody = TlWriter(16).apply { writeInt(0x11223344); writeLong(1L) }.toByteArray()
        val innerMsgId = ((nowSec - 1) shl 32) or 1L
        val container = MtContainer.serialize(listOf(MtContainerEntry(innerMsgId, 5, updateBody)))
        val outs = session.handle(Input.Bytes(encryptServerPacket(key, keyId, 42L, sessionId, (nowSec shl 32) or 1L, 0, container)))
        assertFalse("Even container (seq_no=0) must accept odd inner messages", outs.any { it is Output.Fatal })
        assertEquals(1, outs.count { it is Output.Update })
    }

    @Test
    fun `container rejects gzip-wrapped nested msg_container`() {
        val nowMs = 1_750_000_000_000L
        val (session, key, keyId) = newReadySession(nowMs)
        val (sessionId, _) = bootstrapSessionMeta(session, key)
        val nowSec = nowMs / 1000L
        val innerPing = TlWriter(16).apply { writeInt(TL_PING); writeLong(1L) }.toByteArray()
        val nestedContainer = MtContainer.serialize(listOf(MtContainerEntry(((nowSec - 2) shl 32) or 1L, 1, innerPing)))
        val gzippedNested = TlWriter(128).apply {
            writeInt(TL_GZIP_PACKED)
            writeBytes(GzipCodec.gzip(nestedContainer))
        }.toByteArray()
        val outer = MtContainer.serialize(listOf(MtContainerEntry(((nowSec - 1) shl 32) or 1L, 1, gzippedNested)))
        val outs = session.handle(Input.Bytes(encryptServerPacket(key, keyId, 42L, sessionId, (nowSec shl 32) or 1L, 4, outer)))
        assertTrue(outs.any { it is Output.Fatal && it.error.code == ProtocolErrorCode.INVALID_RECORD })
    }

    @Test
    fun `outer container is never acknowledged even if marked with odd seqNo`() {
        val nowMs = 1_750_000_000_000L
        val (session, key, keyId) = newReadySession(nowMs)
        val (sessionId, _) = bootstrapSessionMeta(session, key)
        val nowSec = nowMs / 1000L
        val outerMsgId = (nowSec shl 32) or 5L
        val innerMsgId = ((nowSec - 1) shl 32) or 1L
        val ack = TlWriter(24).apply { MtMsgsAck(listOf(1234L)).serialize(this) }.toByteArray()
        val container = MtContainer.serialize(listOf(MtContainerEntry(innerMsgId, 0, ack)))
        session.handle(Input.Bytes(encryptServerPacket(key, keyId, 42L, sessionId, outerMsgId, 3, container)))
        val tickOuts = session.handle(Input.Tick(nowMs + MtprotoSession.ACK_MAX_AGE_MS + 100L))
        assertTrue("Outer container must never enqueue an ACK", tickOuts.none { it is Output.Write })
    }

    @Test
    fun `msg_resend_req retains original msgId alias and replies msgs_state_info for unknown IDs`() {
        val nowMs = 1_750_000_000_000L
        val (session, key, keyId) = newReadySession(nowMs)
        val (sessionId, origMsgId) = bootstrapSessionMeta(session, key)
        val unknownId = ((nowMs / 1000L - 10L) shl 32) or 4L
        val resendReq = TlWriter(32).apply {
            writeInt(TL_MSG_RESEND_REQ)
            writeVector(listOf(origMsgId, unknownId)) { w, v -> w.writeLong(v) }
        }.toByteArray()
        val serverMsgId = ((nowMs / 1000L) shl 32) or 1L
        val outs = session.handle(Input.Bytes(encryptServerPacket(key, keyId, 42L, sessionId, serverMsgId, 0, resendReq)))
        val writes = outs.filterIsInstance<Output.Write>().map { decryptClientPacket(key, it.data).third }
        assertTrue("Expected resent request write", writes.any { TlReader(it).readInt() == TL_PING })
        val stateInfoRaw = writes.firstOrNull { TlReader(it).readInt() == TL_MSGS_STATE_INFO }
        assertTrue("Expected msgs_state_info reply for unknown msg_id", stateInfoRaw != null)
        val stateReader = TlReader(stateInfoRaw!!)
        stateReader.readInt()
        val stateInfo = MtMsgsStateInfo.decodeBody(stateReader)
        assertEquals(serverMsgId, stateInfo.reqMsgId)
        assertEquals(2, stateInfo.info.size)
        assertEquals(1.toByte(), stateInfo.info[1])

        // Delayed rpc_result referencing the ORIGINAL msg_id must still resolve!
        val rpcReply = TlWriter(24).apply {
            writeInt(TL_RPC_RESULT)
            writeLong(origMsgId)
            writeInt(0x11223344)
        }.toByteArray()
        val rpcOuts = session.handle(Input.Bytes(encryptServerPacket(key, keyId, 42L, sessionId, serverMsgId + 4L, 1, rpcReply)))
        assertTrue(rpcOuts.any { it is Output.Response && it.requestId == 100L })
    }

    @Test
    fun `msg_resend_req rejects more than 8192 IDs`() {
        val nowMs = 1_750_000_000_000L
        val (session, key, keyId) = newReadySession(nowMs)
        val (sessionId, _) = bootstrapSessionMeta(session, key)
        val tooMany = (1L..8193L).map { it * 4L }
        val body = TlWriter(tooMany.size * 8 + 16).apply {
            writeInt(TL_MSG_RESEND_REQ)
            writeVector(tooMany) { w, v -> w.writeLong(v) }
        }.toByteArray()
        val outs = session.handle(Input.Bytes(encryptServerPacket(key, keyId, 42L, sessionId, ((nowMs / 1000L) shl 32) or 1L, 0, body)))
        assertTrue(outs.any { it is Output.Fatal && it.error.code == ProtocolErrorCode.INVALID_RECORD })
    }

    @Test
    fun `msgs_state_req answers with accurate received and unknown flags and service messages never leak`() {
        val nowMs = 1_750_000_000_000L
        val (session, key, keyId) = newReadySession(nowMs)
        val (sessionId, _) = bootstrapSessionMeta(session, key)
        val nowSec = nowMs / 1000L
        val seenMsgId = ((nowSec - 5) shl 32) or 1L
        val pingAck = TlWriter(24).apply { MtMsgsAck(listOf(10L)).serialize(this) }.toByteArray()
        session.handle(Input.Bytes(encryptServerPacket(key, keyId, 42L, sessionId, seenMsgId, 0, pingAck)))

        val stateReqMsgId = (nowSec shl 32) or 1L
        val tooLow = ((nowSec - 20) shl 32) or 1L
        val tooHigh = ((nowSec + 20) shl 32) or 1L
        val stateReq = TlWriter(48).apply {
            writeInt(TL_MSGS_STATE_REQ)
            writeVector(listOf(seenMsgId, tooLow, tooHigh)) { w, v -> w.writeLong(v) }
        }.toByteArray()
        val outs = session.handle(Input.Bytes(encryptServerPacket(key, keyId, 42L, sessionId, stateReqMsgId, 0, stateReq)))
        val replyBody = outs.filterIsInstance<Output.Write>().map { decryptClientPacket(key, it.data).third }
            .first { TlReader(it).readInt() == TL_MSGS_STATE_INFO }
        val r = TlReader(replyBody)
        r.readInt()
        val info = MtMsgsStateInfo.decodeBody(r)
        assertEquals(stateReqMsgId, info.reqMsgId)
        assertEquals((4 or 8).toByte(), info.info[0]) // received + acknowledged (even seqNo, not pending ack)
        assertEquals(1.toByte(), info.info[1]) // too low
        assertEquals(3.toByte(), info.info[2]) // too high

        // Verify msgs_state_info, msgs_all_info, msg_resend_ans_req do not leak as Update
        val ignored = listOf(
            TlWriter(24).apply { writeInt(TL_MSGS_STATE_INFO); writeLong(1L); writeBytes(byteArrayOf(4)) }.toByteArray(),
            TlWriter(24).apply { writeInt(TL_MSGS_ALL_INFO); writeVector(listOf(1L)) { w, v -> w.writeLong(v) }; writeBytes(byteArrayOf(4)) }.toByteArray(),
            TlWriter(24).apply { writeInt(TL_MSG_RESEND_ANS_REQ); writeVector(listOf(2L)) { w, v -> w.writeLong(v) } }.toByteArray(),
        )
        ignored.forEachIndexed { i, payload ->
            val msgOuts = session.handle(Input.Bytes(encryptServerPacket(key, keyId, 42L, sessionId, (nowSec shl 32) or (i * 4L + 5L), 0, payload)))
            assertFalse("Service message must not leak as Update", msgOuts.any { it is Output.Update })
        }
    }

    @Test
    fun `future_salts bare vector decodes rotates on clock advance and code 48 requests salts when empty`() {
        val nowSec = 1_750_000_000L
        var clockMs = nowSec * 1000L
        val authKey = ByteArray(256).also { SecureRandom().nextBytes(it) }
        val authKeyId = MtprotoCrypto.sha1(authKey).copyOfRange(12, 20)
        val session = MtprotoSession(
            dcId = 2,
            rsaKeys = OfficialTelegramKeys.productionKeys,
            existingAuthKey = AuthKeyRecord(authKey, authKeyId, 42L, 0L),
            clockMs = { clockMs },
        )
        val (sessionId, firstMsgId) = bootstrapSessionMeta(session, authKey)

        // When cache is empty, bad_msg_notification(48) should trigger get_future_salts(64)
        val bad48 = TlWriter(20).apply {
            writeInt(TL_BAD_MSG_NOTIFICATION)
            writeLong(firstMsgId)
            writeInt(1)
            writeInt(48)
        }.toByteArray()
        val bad48Outs = session.handle(Input.Bytes(encryptServerPacket(authKey, authKeyId, 42L, sessionId, (nowSec shl 32) or 1L, 0, bad48)))
        assertTrue(
            "Expected get_future_salts on code 48 with empty salt cache",
            bad48Outs.filterIsInstance<Output.Write>().any { TlReader(decryptClientPacket(authKey, it.data).third).readInt() == TL_GET_FUTURE_SALTS },
        )

        // Deliver bare vector<future_salt> out-of-order
        val saltsBody = TlWriter(64).apply {
            writeInt(TL_FUTURE_SALTS)
            writeLong(1L)
            writeInt(nowSec.toInt())
            writeInt(2) // bare vector count (no 0x1cb5c415)
            // Future salt #2 (later window)
            writeInt((nowSec + 100).toInt())
            writeInt((nowSec + 500).toInt())
            writeLong(222L)
            // Active salt #1
            writeInt((nowSec - 10).toInt())
            writeInt((nowSec + 100).toInt())
            writeLong(111L)
        }.toByteArray()
        val parsed = MtFutureSalts.decodeBody(TlReader(saltsBody, 4, saltsBody.size - 4))
        assertEquals(2, parsed.salts.size)

        val saltOuts = session.handle(Input.Bytes(encryptServerPacket(authKey, authKeyId, 42L, sessionId, (nowSec shl 32) or 5L, 0, saltsBody)))
        assertTrue(saltOuts.any { it is Output.SaltChanged && it.salt == 111L })

        // Advance clock into second salt window -> auto-rotates to 222L
        clockMs = (nowSec + 150L) * 1000L
        val tickOuts = session.handle(Input.Tick(clockMs))
        assertTrue(tickOuts.any { it is Output.SaltChanged && it.salt == 222L })
        val ping = TlWriter(16).apply { writeInt(TL_PING); writeLong(9L) }.toByteArray()
        val sendOut = session.handle(Input.Send(OutgoingRequest(101L, ping))).first { it is Output.Write } as Output.Write
        assertEquals(222L, extractClientSalt(authKey, sendOut.data))
    }

    @Test
    fun `bad_msg 32 resets replay window so reused msgId in new session is accepted`() {
        val nowMs = 1_750_000_000_000L
        val (session, key, keyId) = newReadySession(nowMs)
        val (sessionId, origMsgId) = bootstrapSessionMeta(session, key)
        val serverMsgId = ((nowMs / 1000L) shl 32) or 1L
        val bad32 = TlWriter(20).apply {
            writeInt(TL_BAD_MSG_NOTIFICATION)
            writeLong(origMsgId)
            writeInt(1)
            writeInt(32)
        }.toByteArray()
        val outs = session.handle(Input.Bytes(encryptServerPacket(key, keyId, 42L, sessionId, serverMsgId, 0, bad32)))
        val resend = outs.first { it is Output.Write } as Output.Write
        val (newSessionId, _, _) = decryptClientPacket(key, resend.data)
        assertTrue(newSessionId != sessionId)
        val ack = TlWriter(24).apply { MtMsgsAck(listOf(origMsgId)).serialize(this) }.toByteArray()
        val replayOuts = session.handle(Input.Bytes(encryptServerPacket(key, keyId, 42L, newSessionId, serverMsgId, 0, ack)))
        assertFalse("Replay window should be cleared after session reset", replayOuts.any { it is Output.Fatal })
    }

    @Test
    fun `unencrypted handshake rejects bad parity trailing bytes and non-aligned length`() {
        val cases = listOf(
            // bad parity (even msg_id)
            TlWriter(32).apply { writeLong(0L); writeLong(4L); writeInt(4); writeInt(0x12345678) }.toByteArray(),
            // non-multiple-of-4 length
            TlWriter(32).apply { writeLong(0L); writeLong(5L); writeInt(3); writeRaw(byteArrayOf(1, 2, 3)) }.toByteArray(),
            // trailing bytes
            TlWriter(32).apply { writeLong(0L); writeLong(5L); writeInt(4); writeInt(0x12345678); writeInt(0) }.toByteArray(),
        )
        for (pkt in cases) {
            val session = MtprotoSession(dcId = 2, rsaKeys = OfficialTelegramKeys.productionKeys)
            session.startHandshake()
            val outs = session.handle(Input.Bytes(pkt))
            assertTrue("Expected Fatal INVALID_RECORD", outs.any { it is Output.Fatal && it.error.code == ProtocolErrorCode.INVALID_RECORD })
        }
    }

    @Test
    fun `truncated pong and duplicate new_session_created are handled safely`() {
        val nowMs = 1_750_000_000_000L
        val (session, key, keyId) = newReadySession(nowMs)
        val (sessionId, origMsgId) = bootstrapSessionMeta(session, key)
        val nowSec = nowMs / 1000L
        val truncatedPong = TlWriter(8).apply { writeInt(TL_PONG) }.toByteArray()
        val pongOuts = session.handle(Input.Bytes(encryptServerPacket(key, keyId, 42L, sessionId, (nowSec shl 32) or 1L, 0, truncatedPong)))
        assertTrue(pongOuts.none { it is Output.Fatal })

        val created = TlWriter(28).apply {
            writeInt(TL_NEW_SESSION_CREATED)
            writeLong(origMsgId + 100L)
            writeLong(999_888_777L)
            writeLong(77L)
        }.toByteArray()
        val firstOuts = session.handle(Input.Bytes(encryptServerPacket(key, keyId, 42L, sessionId, (nowSec shl 32) or 5L, 0, created)))
        assertEquals(1, firstOuts.count { it is Output.SaltChanged && it.salt == 77L })
        val dupOuts = session.handle(Input.Bytes(encryptServerPacket(key, keyId, 77L, sessionId, (nowSec shl 32) or 9L, 0, created)))
        assertEquals(0, dupOuts.count { it is Output.SaltChanged })
    }

    @Test
    fun `obfuscated2 encodes negative media dc_id as signed int16 LE`() {
        for (dcId in listOf(-2, -10_002)) {
            val transport = ObfuscatedTransport(dcId = dcId)
            val header = transport.createInitHeader()
            val revKey = header.copyOfRange(8, 40).reversedArray()
            val revIv = header.copyOfRange(40, 56).reversedArray()
            val cipher = Cipher.getInstance("AES/CTR/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(revKey, "AES"), IvParameterSpec(revIv))
            // Decrypt bytes 56..63 using the forward key stored in header[8..40], iv in header[40..56]
            val txKey = header.copyOfRange(8, 40)
            val txIv = header.copyOfRange(40, 56)
            val dec = Cipher.getInstance("AES/CTR/NoPadding")
            dec.init(Cipher.ENCRYPT_MODE, SecretKeySpec(txKey, "AES"), IvParameterSpec(txIv))
            val keystream = dec.update(ByteArray(64))
            val tailPlain = ByteArray(8) { i -> (header[56 + i].toInt() xor keystream[56 + i].toInt()).toByte() }
            val decodedDc = ByteBuffer.wrap(tailPlain, 4, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt()
            assertEquals("Expected signed DC $dcId in obfuscated header", dcId, decodedDc)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `srp6a rejects trivial B equal to 1`() {
        val p = ByteArray(256).also { it[0] = 0xC7.toByte(); it[255] = 0xFF.toByte() }
        val one = ByteArray(256).also { it[255] = 1 }
        Srp6a.computeProof("pw".toByteArray(), byteArrayOf(1), byteArrayOf(2), 3, p, one)
    }

    @Test(expected = TlException.LengthOutOfRange::class)
    fun `container rejects non-aligned entry length`() {
        val buf = TlWriter(32).apply {
            writeInt(1)
            writeLong(1L)
            writeInt(0)
            writeInt(3)
            writeRaw(byteArrayOf(1, 2, 3))
        }.toByteArray()
        MtContainer.decodeBody(TlReader(buf))
    }

    @Test
    fun `srp6a rejects degenerate exponent yielding A equal to 1`() {
        val p = BigInteger("C71CAEB9C6B1C9048E6C522F70F13F73980D40238E3E21C14934D037563D930F" +
            "48198A0AA7C14058229493D22530F4DBFA336F6E0AC925139543AED44CCE7C37" +
            "20FD51F69458705AC68CD4FE6B6B13ABDC9746512969328454F18FAF8C595F64" +
            "2477FE96BB2A941D5BCD1D4AC8CC49880708FA9B378E3C4F3A9060BEE67CF9A4" +
            "A4A695811051907E162753B56B0F6B410DBA74D8A84B2A14B3144E0EF1284754" +
            "FD17ED950D5965B4B9DD46582DB1178D169C6BC465B0D6FF9CA3928FEF5B9AE4" +
            "E418FC15E83EBEA0F87FA9FF5EED70050DED2849F47BF959D956850CE929851F" +
            "0D8115F635B105EE2E4E15D04B2454BF6F4FADF034B10403119CD8E3B92FCC5B", 16)
        val pBytes = MtprotoCrypto.toUnsignedBytes(p, 256)
        val bBytes = MtprotoCrypto.toUnsignedBytes(BigInteger.valueOf(123456L), 256)
        val zeroExp = ByteArray(256)
        val threw = runCatching {
            Srp6a.computeProof("pw".toByteArray(), byteArrayOf(1), byteArrayOf(2), 3, pBytes, bBytes, fixedExponentA = zeroExp)
        }.isFailure
        assertTrue("SRP-6a must reject degenerate exponent a=0 (A=1)", threw)
    }
}
