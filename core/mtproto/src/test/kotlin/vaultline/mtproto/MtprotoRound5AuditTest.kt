/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.mtproto

/**
 * Tes regresi audit putaran 5 buat MtprotoSession: pastiin salt basi di cache langsung disapu pas new_session_created,
 * bad_server_salt ada batas retry biar gak muter tanpa akhir, decode TL rusak balikin Fatal (bukan crash),
 * resendAllInflight fail-clean ke semua request sisa, eviction replay ngejaga minSeenIncomingMsgId, dan server_DH_params_fail diverifikasi.
 */

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.tl.MtFutureSalt
import vaultline.tl.MtMsgsStateInfo
import vaultline.tl.TL_BAD_MSG_NOTIFICATION
import vaultline.tl.TL_BAD_SERVER_SALT
import vaultline.tl.TL_FUTURE_SALTS
import vaultline.tl.TL_GET_FUTURE_SALTS
import vaultline.tl.TL_GZIP_PACKED
import vaultline.tl.TL_MSGS_STATE_INFO
import vaultline.tl.TL_MSGS_STATE_REQ
import vaultline.tl.TL_NEW_SESSION_CREATED
import vaultline.tl.TL_PING
import vaultline.tl.TL_RPC_ERROR
import vaultline.tl.TL_RPC_RESULT
import vaultline.tl.TL_SERVER_DH_PARAMS_FAIL
import vaultline.tl.TlReader
import vaultline.tl.TlWriter
import java.math.BigInteger
import java.security.SecureRandom

class MtprotoRound5AuditTest {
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

    private fun decryptClientPacket(authKey: ByteArray, pkt: ByteArray): Triple<Long, Long, Long> {
        val msgKey = pkt.copyOfRange(8, 24)
        val keyIv = MtprotoCrypto.deriveKdf2(authKey, msgKey, fromServer = false)
        val plain = MtprotoCrypto.aes256IgeDecrypt(keyIv.key, keyIv.iv, pkt.copyOfRange(24, pkt.size))
        val r = TlReader(plain)
        val salt = r.readLong()
        val sessionId = r.readLong()
        val msgId = r.readLong()
        return Triple(salt, sessionId, msgId)
    }

    private fun decryptClientBody(authKey: ByteArray, pkt: ByteArray): ByteArray {
        val msgKey = pkt.copyOfRange(8, 24)
        val keyIv = MtprotoCrypto.deriveKdf2(authKey, msgKey, fromServer = false)
        val plain = MtprotoCrypto.aes256IgeDecrypt(keyIv.key, keyIv.iv, pkt.copyOfRange(24, pkt.size))
        val r = TlReader(plain)
        r.readLong()
        r.readLong()
        r.readLong()
        r.readInt()
        val len = r.readInt()
        return r.readRaw(len)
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

    @Test
    fun `new_session_created clears stale futureSalts so encryptMessage keeps fresh salt`() {
        val nowMs = 1_750_000_000_000L
        val nowSec = (nowMs / 1000L).toInt()
        val (session, key, keyId) = newReadySession(nowMs = nowMs, salt = 100L)

        // Seed future_salts cache via get_future_salts -> future_salts
        val reqOut = session.requestFutureSalts(num = 2, nowMs = nowMs)
        val reqPkt = (reqOut.single { it is Output.Write } as Output.Write).data
        val (_, sessionId, reqMsgId) = decryptClientPacket(key, reqPkt)

        val staleSalt = 0x1111_2222_3333_4444L
        val futureSaltsBody = TlWriter(64).apply {
            writeInt(TL_FUTURE_SALTS)
            writeLong(reqMsgId)
            writeInt(nowSec)
            writeInt(1) // bare vector count
            writeInt(nowSec - 10)
            writeInt(nowSec + 3600)
            writeLong(staleSalt)
        }.toByteArray()
        session.handle(Input.Bytes(encryptServerPacket(key, keyId, 100L, sessionId, (nowSec.toLong() shl 32) or 1L, 0, futureSaltsBody)))

        // Now server sends new_session_created with fresh salt
        val freshSalt = 0x5555_6666_7777_8888L
        val createdBody = TlWriter(32).apply {
            writeInt(TL_NEW_SESSION_CREATED)
            writeLong((nowSec.toLong() shl 32) or 4L)
            writeLong(999_001L)
            writeLong(freshSalt)
        }.toByteArray()
        val createdOut = session.handle(
            Input.Bytes(encryptServerPacket(key, keyId, freshSalt, sessionId, (nowSec.toLong() shl 32) or 5L, 1, createdBody)),
        )
        assertTrue(createdOut.any { it is Output.SaltChanged && it.salt == freshSalt })

        // Next encrypted message must still use freshSalt (not overwritten by staleSalt!)
        val ping = TlWriter(16).apply { writeInt(TL_PING); writeLong(1L) }.toByteArray()
        val nextOut = session.handle(Input.Send(OutgoingRequest(10L, ping, contentRelated = true)))
        val nextPkt = (nextOut.single { it is Output.Write } as Output.Write).data
        val (usedSalt, _, _) = decryptClientPacket(key, nextPkt)
        assertEquals(freshSalt, usedSalt)
    }

    @Test
    fun `repeated bad_server_salt for same request stops after MAX_BAD_MSG_RETRIES`() {
        val nowMs = 1_750_000_000_000L
        val nowSec = nowMs / 1000L
        val (session, key, keyId) = newReadySession(nowMs = nowMs, salt = 10L)

        val ping = TlWriter(16).apply { writeInt(TL_PING); writeLong(55L) }.toByteArray()
        val firstPkt = (session.handle(Input.Send(OutgoingRequest(1L, ping, contentRelated = true))).single() as Output.Write).data
        val (_, sessionId, firstMsgId) = decryptClientPacket(key, firstPkt)

        var badMsgId = firstMsgId
        for (attempt in 1..MtprotoSession.MAX_BAD_MSG_RETRIES) {
            val badSalt = TlWriter(32).apply {
                writeInt(TL_BAD_SERVER_SALT)
                writeLong(badMsgId)
                writeInt(1)
                writeInt(48)
                writeLong(10L + attempt)
            }.toByteArray()
            val out = session.handle(
                Input.Bytes(encryptServerPacket(key, keyId, 10L + attempt, sessionId, (nowSec shl 32) or (attempt * 4L + 1L), 0, badSalt)),
            )
            assertFalse("Attempt $attempt must not emit Fatal yet", out.any { it is Output.Fatal })
            val resent = (out.single { it is Output.Write } as Output.Write).data
            badMsgId = decryptClientPacket(key, resent).third
        }

        val finalBadSalt = TlWriter(32).apply {
            writeInt(TL_BAD_SERVER_SALT)
            writeLong(badMsgId)
            writeInt(1)
            writeInt(48)
            writeLong(999L)
        }.toByteArray()
        val finalOut = session.handle(
            Input.Bytes(encryptServerPacket(key, keyId, 999L, sessionId, (nowSec shl 32) or 41L, 0, finalBadSalt)),
        )
        assertTrue("Expected Fatal after exceeding MAX_BAD_MSG_RETRIES on bad_server_salt", finalOut.any { it is Output.Fatal })
        assertFalse("Must not resend again after retry cap hit", finalOut.any { it is Output.Write })
    }

    @Test
    fun `malformed gzip_packed and rpc_result return Fatal instead of throwing`() {
        val nowMs = 1_750_000_000_000L
        val nowSec = nowMs / 1000L
        val (session, key, keyId) = newReadySession(nowMs = nowMs, salt = 7L)
        val ping = TlWriter(16).apply { writeInt(TL_PING); writeLong(1L) }.toByteArray()
        val sentPkt = (session.handle(Input.Send(OutgoingRequest(1L, ping, contentRelated = true))).single() as Output.Write).data
        val (_, sessionId, reqMsgId) = decryptClientPacket(key, sentPkt)

        // Malformed gzip_packed: claims 250 bytes length with only 4 bytes following (multiple of 4 body)
        val badGzip = TlWriter(8).apply {
            writeInt(TL_GZIP_PACKED)
            writeInt(250)
        }.toByteArray()
        val gzipOut = session.handle(
            Input.Bytes(encryptServerPacket(key, keyId, 7L, sessionId, (nowSec shl 32) or 1L, 0, badGzip)),
        )
        assertTrue(gzipOut.any { it is Output.Fatal && it.error.code == ProtocolErrorCode.INVALID_RECORD })

        // Malformed rpc_result containing truncated rpc_error
        val badRpcErr = TlWriter(20).apply {
            writeInt(TL_RPC_RESULT)
            writeLong(reqMsgId)
            writeInt(TL_RPC_ERROR)
            writeInt(400) // missing error_message string
        }.toByteArray()
        val rpcErrOut = session.handle(
            Input.Bytes(encryptServerPacket(key, keyId, 7L, sessionId, (nowSec shl 32) or 5L, 0, badRpcErr)),
        )
        assertTrue(rpcErrOut.any { it is Output.Fatal && it.error.code == ProtocolErrorCode.INVALID_RECORD })

        // Malformed rpc_result containing truncated gzip_packed
        val badRpcGzip = TlWriter(24).apply {
            writeInt(TL_RPC_RESULT)
            writeLong(reqMsgId)
            writeInt(TL_GZIP_PACKED)
            writeInt(100)
        }.toByteArray()
        val rpcGzipOut = session.handle(
            Input.Bytes(encryptServerPacket(key, keyId, 7L, sessionId, (nowSec shl 32) or 9L, 0, badRpcGzip)),
        )
        assertTrue(rpcGzipOut.any { it is Output.Fatal && it.error.code == ProtocolErrorCode.INVALID_RECORD })
    }

    @Test
    fun `resendAllInflight emits RpcFailure for rejected and remaining unretried requests`() {
        val nowMs = 1_750_000_000_000L
        val nowSec = nowMs / 1000L
        val (session, key, keyId) = newReadySession(nowMs = nowMs, salt = 7L)

        val ping = TlWriter(16).apply { writeInt(TL_PING); writeLong(1L) }.toByteArray()
        val p1 = (session.handle(Input.Send(OutgoingRequest(101L, ping, contentRelated = true))).single() as Output.Write).data
        val p2 = (session.handle(Input.Send(OutgoingRequest(102L, ping, contentRelated = true))).single() as Output.Write).data
        var (_, sessionId, msgId1) = decryptClientPacket(key, p1)
        decryptClientPacket(key, p2)

        // Exhaust retries on both via code 32 (seqno too low, rotates sessionId each time)
        for (attempt in 1..MtprotoSession.MAX_BAD_MSG_RETRIES) {
            val bad32 = TlWriter(24).apply {
                writeInt(TL_BAD_MSG_NOTIFICATION)
                writeLong(msgId1)
                writeInt(1)
                writeInt(32)
            }.toByteArray()
            val out = session.handle(
                Input.Bytes(encryptServerPacket(key, keyId, 7L, sessionId, (nowSec shl 32) or (attempt * 4L + 1L), 0, bad32)),
            )
            val writes = out.filterIsInstance<Output.Write>()
            assertEquals(2, writes.size)
            val meta = decryptClientPacket(key, writes[0].data)
            sessionId = meta.second
            msgId1 = meta.third
        }

        val finalBad32 = TlWriter(24).apply {
            writeInt(TL_BAD_MSG_NOTIFICATION)
            writeLong(msgId1)
            writeInt(1)
            writeInt(32)
        }.toByteArray()
        val finalOut = session.handle(
            Input.Bytes(encryptServerPacket(key, keyId, 7L, sessionId, (nowSec shl 32) or 41L, 0, finalBad32)),
        )
        assertTrue(finalOut.any { it is Output.Fatal })
        val failedIds = finalOut.filterIsInstance<Output.RpcFailure>().map { it.requestId }.toSet()
        assertEquals("Both unretried requests must fail cleanly", setOf(101L, 102L), failedIds)
    }

    @Test
    fun `recordIncomingMsgId eviction updates minSeenIncomingMsgId for msgs_state_req`() {
        val nowMs = 1_750_000_000_000L
        val nowSec = nowMs / 1000L
        val (session, key, keyId) = newReadySession(nowMs = nowMs, salt = 7L)
        val ping = TlWriter(16).apply { writeInt(TL_PING); writeLong(1L) }.toByteArray()
        val p1 = (session.handle(Input.Send(OutgoingRequest(1L, ping, contentRelated = true))).single() as Output.Write).data
        val (_, sessionId, _) = decryptClientPacket(key, p1)

        // Feed MAX_REPLAY_IDS + 20 distinct server msg_ids so oldest ones are evicted.
        val firstEvictedId = ((nowSec - 10L) shl 32) or 1L
        val total = MtprotoSession.MAX_REPLAY_IDS + 20
        for (i in 0 until total) {
            val srvMsgId = firstEvictedId + (i.toLong() * 4L)
            val pong = TlWriter(24).apply {
                writeInt(TL_PING)
                writeLong(i.toLong())
            }.toByteArray()
            session.handle(Input.Bytes(encryptServerPacket(key, keyId, 7L, sessionId, srvMsgId, 0, pong)))
        }

        // Ask msgs_state_req about the evicted firstEvictedId
        val stateReqMsgId = firstEvictedId + (total.toLong() * 4L) + 4L
        val stateReq = TlWriter(24).apply {
            writeInt(TL_MSGS_STATE_REQ)
            writeVector(listOf(firstEvictedId)) { w, id -> w.writeLong(id) }
        }.toByteArray()
        val stateOut = session.handle(
            Input.Bytes(encryptServerPacket(key, keyId, 7L, sessionId, stateReqMsgId, 0, stateReq)),
        )
        val write = stateOut.single { it is Output.Write } as Output.Write
        val replyBody = decryptClientBody(key, write.data)
        val r = TlReader(replyBody)
        assertEquals(TL_MSGS_STATE_INFO, r.readInt())
        val info = MtMsgsStateInfo.decodeBody(r)
        assertEquals("Evicted msg_id must be reported as 1 (too low / forgotten)", 1, info.info[0].toInt() and 0xFF)
    }

    @Test
    fun `server_DH_params_fail reports nonce and new_nonce_hash mismatches`() {
        val fakeKey = MtprotoRsaPublicKey(
            modulus = BigInteger.ONE.shiftLeft(2047).add(BigInteger.valueOf(3)),
            exponent = BigInteger.valueOf(65537),
        )
        val session = MtprotoSession(dcId = 2, rsaKeys = listOf(fakeKey))
        val step1 = (session.startHandshake().single() as Output.Write).data
        val clientNonce = step1.copyOfRange(24, 40)
        val serverNonce = ByteArray(16) { 0x22 }
        val resPq = TlWriter(80).apply {
            writeInt(vaultline.tl.TL_RES_PQ)
            writeInt128(clientNonce)
            writeInt128(serverNonce)
            writeBytes(byteArrayOf(0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x0F)) // 15 = 3 * 5
            writeVector(listOf(fakeKey.fingerprint)) { w, fp -> w.writeLong(fp) }
        }.toByteArray()
        val resPqPkt = TlWriter(20 + resPq.size).apply {
            writeLong(0L)
            writeLong((1_750_000_000L shl 32) or 1L)
            writeInt(resPq.size)
            writeRaw(resPq)
        }.toByteArray()
        session.handle(Input.Bytes(resPqPkt))

        val failBody = TlWriter(64).apply {
            writeInt(TL_SERVER_DH_PARAMS_FAIL)
            writeInt128(clientNonce)
            writeInt128(serverNonce)
            writeInt128(ByteArray(16) { 0x7F }) // wrong new_nonce_hash
        }.toByteArray()
        val failPkt = TlWriter(20 + failBody.size).apply {
            writeLong(0L)
            writeLong((1_750_000_000L shl 32) or 5L)
            writeInt(failBody.size)
            writeRaw(failBody)
        }.toByteArray()
        val failOut = session.handle(Input.Bytes(failPkt))
        val fatal = failOut.single { it is Output.Fatal } as Output.Fatal
        assertTrue("Expected new_nonce_hash mismatch detail, got: ${fatal.error.detail}", fatal.error.detail.contains("new_nonce_hash mismatch"))
    }
}
