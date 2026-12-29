/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.mtproto

/**
 * Tes tambahan hasil audit MTProto 2.0 buat mastiin pesan layanan nggak bocor jadi Update,
 * validasi batas pq > 2^63-1, resend request lama pas new_session_created, penolakan secret MTProxy invalid,
 * sama ketahanan window replay waktu paket dateng nggak berurutan.
 */

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.tl.ResPq
import vaultline.tl.TL_DESTROY_SESSION_NONE
import vaultline.tl.TL_DESTROY_SESSION_OK
import vaultline.tl.TL_FUTURE_SALTS
import vaultline.tl.TL_MSGS_ACK
import vaultline.tl.TL_MSG_CONTAINER
import vaultline.tl.TL_MSG_DETAILED_INFO
import vaultline.tl.TL_MSG_NEW_DETAILED_INFO
import vaultline.tl.TL_MSG_RESEND_REQ
import vaultline.tl.TL_NEW_SESSION_CREATED
import vaultline.tl.TL_PING
import vaultline.tl.TL_RPC_ANSWER_DROPPED
import vaultline.tl.TL_RPC_ANSWER_DROPPED_RUNNING
import vaultline.tl.TL_RPC_ANSWER_UNKNOWN
import vaultline.tl.TlReader
import vaultline.tl.TlWriter
import java.math.BigInteger
import java.security.SecureRandom

class MtprotoAuditExtrasTest {

    @Test
    fun `service messages are consumed internally instead of emitted as updates`() {
        val key = ByteArray(256) { (it * 17 + 1).toByte() }
        val keyId = MtprotoCrypto.sha1(key).copyOfRange(12, 20)
        val salt = 0x1111222233334444L
        val nowMs = 1_750_000_000_000L
        val session = MtprotoSession(
            dcId = 2,
            rsaKeys = OfficialTelegramKeys.productionKeys,
            existingAuthKey = AuthKeyRecord(key, keyId, salt, timeOffsetMs = 0L),
            clockMs = { nowMs },
        )
        val sessionId = probeSessionId(session, key)
        val serverSec = nowMs / 1000L

        val serviceBodies = listOf(
            TlWriter(16).apply { writeInt(TL_MSGS_ACK); writeVector(listOf(1L, 2L)) { w, v -> w.writeLong(v) } }.toByteArray(),
            TlWriter(16).apply { writeInt(TL_FUTURE_SALTS); writeLong(1L); writeInt(100); writeInt(0) }.toByteArray(),
            TlWriter(24).apply { writeInt(TL_MSG_DETAILED_INFO); writeLong(1L); writeLong(2L); writeInt(4); writeInt(0) }.toByteArray(),
            TlWriter(20).apply { writeInt(TL_MSG_NEW_DETAILED_INFO); writeLong(2L); writeInt(4); writeInt(0) }.toByteArray(),
            TlWriter(8).apply { writeInt(TL_RPC_ANSWER_UNKNOWN) }.toByteArray(),
            TlWriter(8).apply { writeInt(TL_RPC_ANSWER_DROPPED_RUNNING) }.toByteArray(),
            TlWriter(20).apply { writeInt(TL_RPC_ANSWER_DROPPED); writeLong(1L); writeInt(1); writeInt(4) }.toByteArray(),
            TlWriter(12).apply { writeInt(TL_DESTROY_SESSION_OK); writeLong(sessionId) }.toByteArray(),
            TlWriter(12).apply { writeInt(TL_DESTROY_SESSION_NONE); writeLong(sessionId) }.toByteArray(),
        )

        serviceBodies.forEachIndexed { idx, body ->
            val msgId = (serverSec shl 32) or (idx * 4L + 1L)
            val outs = session.handle(Input.Bytes(encryptServerPacket(key, keyId, salt, sessionId, msgId, 0, body)))
            assertTrue("Service ctor #${idx} must not leak as Update", outs.none { it is Output.Update })
            assertTrue("Service ctor #${idx} must not trigger Fatal", outs.none { it is Output.Fatal })
        }
    }

    @Test
    fun `resPQ rejects pq above 2^63-1`() {
        val session = MtprotoSession(dcId = 2, rsaKeys = OfficialTelegramKeys.productionKeys)
        val startWrite = (session.handle(Input.Send(OutgoingRequest(1L, byteArrayOf(0, 0, 0, 0)))).let {
            session.startHandshake()
        }.single() as Output.Write).data
        val reqReader = TlReader(startWrite)
        reqReader.readLong() // key_id = 0
        reqReader.readLong() // msg_id
        reqReader.readInt() // len
        reqReader.readInt() // req_pq_multi ctor
        val nonce = reqReader.readInt128()

        val tooLargePq = MtprotoCrypto.toMinimalUnsignedBytes(BigInteger.ONE.shiftLeft(63))
        val resPqBody = TlWriter(128).apply {
            ResPq(
                nonce = nonce,
                serverNonce = ByteArray(16) { 0x22 },
                pq = tooLargePq,
                serverPublicKeyFingerprints = listOf(OfficialTelegramKeys.productionKeys.first().fingerprint),
            ).serialize(this)
        }.toByteArray()
        val packet = TlWriter(resPqBody.size + 24).apply {
            writeLong(0L)
            writeLong(((System.currentTimeMillis() / 1000L) shl 32) or 1L)
            writeInt(resPqBody.size)
            writeRaw(resPqBody)
        }.toByteArray()

        val outs = session.handle(Input.Bytes(packet))
        assertTrue(outs.any { it is Output.Fatal && it.error.code == ProtocolErrorCode.HANDSHAKE_FAILED })
    }

    @Test
    fun `new_session_created updates salt and resends inflight requests older than first_msg_id`() {
        val key = ByteArray(256) { (it * 23 + 9).toByte() }
        val keyId = MtprotoCrypto.sha1(key).copyOfRange(12, 20)
        val oldSalt = 0x0101010101010101L
        val newSalt = 0x0909090909090909L
        val nowMs = 1_750_000_000_000L
        val session = MtprotoSession(
            dcId = 2,
            rsaKeys = OfficialTelegramKeys.productionKeys,
            existingAuthKey = AuthKeyRecord(key, keyId, oldSalt, timeOffsetMs = 0L),
            clockMs = { nowMs },
        )

        val pingBody = TlWriter(16).apply { writeInt(TL_PING); writeLong(123L) }.toByteArray()
        val sentWire = (session.handle(Input.Send(OutgoingRequest(10L, pingBody, contentRelated = true))).single() as Output.Write).data
        val (sessionId, sentMsgId, _) = decryptClientPacket(key, sentWire)

        val createdBody = TlWriter(32).apply {
            writeInt(TL_NEW_SESSION_CREATED)
            writeLong(sentMsgId + 4L) // first_msg_id newer than our inflight request
            writeLong(0x55AA55AAL)
            writeLong(newSalt)
        }.toByteArray()
        val outs = session.handle(
            Input.Bytes(encryptServerPacket(key, keyId, oldSalt, sessionId, ((nowMs / 1000L) shl 32) or 1L, 0, createdBody)),
        )
        assertTrue(outs.any { it is Output.SaltChanged && it.salt == newSalt })
        val resentWrites = outs.filterIsInstance<Output.Write>()
        assertEquals("Expected stale inflight request to be resent", 1, resentWrites.size)
        val (_, resentMsgId, _) = decryptClientPacket(key, resentWrites.single().data)
        assertTrue(resentMsgId > sentMsgId)
    }

    @Test
    fun `obfuscated transport rejects invalid mtproxy secret sizes and ee faketls`() {
        val badSecrets = listOf(
            ByteArray(8) { 0x11 }, // too short (<16)
            byteArrayOf(0xdd.toByte()) + ByteArray(15) { 0x22 }, // dd wrong length (16 instead of 17)
            byteArrayOf(0xee.toByte()) + ByteArray(16) { 0x33 }, // unsupported FakeTLS ee
        )
        for (secret in badSecrets) {
            val err = runCatching {
                ObfuscatedTransport(dcId = 2, mtProxySecret = secret, rng = SecureRandom()).createInitHeader()
            }.exceptionOrNull()
            assertTrue("Expected IllegalArgumentException for secret len=${secret.size}", err is IllegalArgumentException)
        }
    }

    @Test
    fun `replay window rejects duplicate even after more than max ids with out of order arrivals`() {
        val key = ByteArray(256) { (it * 31 + 4).toByte() }
        val keyId = MtprotoCrypto.sha1(key).copyOfRange(12, 20)
        val salt = 0x5566778899AABBCCL
        val nowMs = 1_750_000_000_000L
        val session = MtprotoSession(
            dcId = 2,
            rsaKeys = OfficialTelegramKeys.productionKeys,
            existingAuthKey = AuthKeyRecord(key, keyId, salt, timeOffsetMs = 0L),
            clockMs = { nowMs },
        )
        val sessionId = probeSessionId(session, key)
        val baseSec = nowMs / 1000L
        val body = TlWriter(8).apply { writeInt(0x11223344) }.toByteArray()

        // First packet has a HIGHER msg_id than the next MAX_REPLAY_IDS packets
        val highMsgId = ((baseSec + 10L) shl 32) or 1L
        val firstOuts = session.handle(Input.Bytes(encryptServerPacket(key, keyId, salt, sessionId, highMsgId, 0, body)))
        assertEquals(1, firstOuts.count { it is Output.Update })

        // Fill window with MAX_REPLAY_IDS strictly lower msg_ids
        for (i in 0 until MtprotoSession.MAX_REPLAY_IDS) {
            val lowerMsgId = ((baseSec - 100L) shl 32) or (i * 4L + 1L)
            val outs = session.handle(Input.Bytes(encryptServerPacket(key, keyId, salt, sessionId, lowerMsgId, 0, body)))
            assertEquals(1, outs.count { it is Output.Update })
        }

        // Now an even older msg_id below true minimum must still be rejected
        val tooOldMsgId = ((baseSec - 105L) shl 32) or 1L
        val rejected = session.handle(Input.Bytes(encryptServerPacket(key, keyId, salt, sessionId, tooOldMsgId, 0, body)))
        assertFalse(rejected.any { it is Output.Update })
        assertTrue(rejected.any { it is Output.Fatal && it.error.code == ProtocolErrorCode.REPLAY_OR_TIME_WINDOW })
    }

    @Test
    fun `padded intermediate detects negative transport errors with 0 to 15 bytes random padding`() {
        val secret = byteArrayOf(0xdd.toByte()) + ByteArray(16) { (it + 5).toByte() }
        val rng = SecureRandom()
        for (padLen in listOf(0, 1, 7, 15)) {
            val client = ObfuscatedTransport(dcId = 2, paddedIntermediate = true, mtProxySecret = secret, rng = rng)
            val init = client.createInitHeader()
            // Build matching server TX cipher (same key/iv as client RX)
            val rev = init.copyOfRange(8, 56).reversedArray()
            val txKey = MtprotoCrypto.sha256(rev.copyOfRange(0, 32), secret.copyOfRange(1, 17))
            val txIv = rev.copyOfRange(32, 48)
            val serverTx = javax.crypto.Cipher.getInstance("AES/CTR/NoPadding").apply {
                init(javax.crypto.Cipher.ENCRYPT_MODE, javax.crypto.spec.SecretKeySpec(txKey, "AES"), javax.crypto.spec.IvParameterSpec(txIv))
            }
            val code = -404
            val totalLen = 4 + padLen
            val frame = ByteArray(4 + totalLen)
            frame[0] = (totalLen and 0xFF).toByte()
            frame[1] = ((totalLen ushr 8) and 0xFF).toByte()
            frame[2] = ((totalLen ushr 16) and 0xFF).toByte()
            frame[3] = ((totalLen ushr 24) and 0xFF).toByte()
            frame[4] = (code and 0xFF).toByte()
            frame[5] = ((code ushr 8) and 0xFF).toByte()
            frame[6] = ((code ushr 16) and 0xFF).toByte()
            frame[7] = ((code ushr 24) and 0xFF).toByte()
            for (i in 0 until padLen) frame[8 + i] = (0xA0 + i).toByte()

            val decoded = client.feed(serverTx.update(frame))
            assertEquals("Expected TransportError for padLen=$padLen", listOf(TransportFrame.TransportError(-404)), decoded)
        }
    }

    @Test
    fun `msg_container rejects inner msg_id equal or greater than container msg_id`() {
        val key = ByteArray(256) { (it * 19 + 3).toByte() }
        val keyId = MtprotoCrypto.sha1(key).copyOfRange(12, 20)
        val salt = 0x123456789ABCDEF0L
        val nowMs = 1_750_000_000_000L
        val session = MtprotoSession(
            dcId = 2,
            rsaKeys = OfficialTelegramKeys.productionKeys,
            existingAuthKey = AuthKeyRecord(key, keyId, salt, timeOffsetMs = 0L),
            clockMs = { nowMs },
        )
        val sessionId = probeSessionId(session, key)
        val serverSec = nowMs / 1000L
        val containerMsgId = (serverSec shl 32) or 5L
        val innerMsgId = containerMsgId // invalid: MUST be strictly less than containerMsgId
        val innerBody = TlWriter(8).apply { writeInt(0x11223344) }.toByteArray()
        val containerBody = TlWriter(64).apply {
            writeInt(TL_MSG_CONTAINER)
            writeInt(1)
            writeLong(innerMsgId)
            writeInt(0)
            writeInt(innerBody.size)
            writeRaw(innerBody)
        }.toByteArray()

        val outs = session.handle(Input.Bytes(encryptServerPacket(key, keyId, salt, sessionId, containerMsgId, 0, containerBody)))
        assertTrue(outs.any { it is Output.Fatal && it.error.code == ProtocolErrorCode.INVALID_RECORD })
        assertFalse(outs.any { it is Output.Update })
    }

    @Test
    fun `new_session_created with even seq_no is still explicitly acknowledged`() {
        val key = ByteArray(256) { (it * 13 + 7).toByte() }
        val keyId = MtprotoCrypto.sha1(key).copyOfRange(12, 20)
        val oldSalt = 0x0102030405060708L
        val newSalt = 0x0807060504030201L
        val nowMs = 1_750_000_000_000L
        val session = MtprotoSession(
            dcId = 2,
            rsaKeys = OfficialTelegramKeys.productionKeys,
            existingAuthKey = AuthKeyRecord(key, keyId, oldSalt, timeOffsetMs = 0L),
            clockMs = { nowMs },
        )
        val sessionId = probeSessionId(session, key)
        val serverMsgId = ((nowMs / 1000L) shl 32) or 1L
        val createdBody = TlWriter(32).apply {
            writeInt(TL_NEW_SESSION_CREATED)
            writeLong(serverMsgId)
            writeLong(0x99887766L)
            writeLong(newSalt)
        }.toByteArray()

        val outs = session.handle(Input.Bytes(encryptServerPacket(key, keyId, oldSalt, sessionId, serverMsgId, 0, createdBody)))
        assertTrue(outs.any { it is Output.SaltChanged && it.salt == newSalt })
        val tickOuts = session.handle(Input.Tick(nowMs + MtprotoSession.ACK_MAX_AGE_MS))
        val ackWire = tickOuts.filterIsInstance<Output.Write>()
        assertEquals("Expected msgs_ack write on tick for new_session_created", 1, ackWire.size)
        val (_, _, ackBody) = decryptClientPacket(key, ackWire.single().data)
        val reader = TlReader(ackBody)
        assertEquals(TL_MSGS_ACK, reader.readInt())
        val ackedIds = reader.readVector { it.readLong() }
        assertTrue("Expected new_session_created msg_id to be acknowledged", serverMsgId in ackedIds)
    }

    @Test
    fun `msg_resend_req resends matching inflight request without leaking update`() {
        val key = ByteArray(256) { (it * 29 + 11).toByte() }
        val keyId = MtprotoCrypto.sha1(key).copyOfRange(12, 20)
        val salt = 0x2233445566778899L
        val nowMs = 1_750_000_000_000L
        val session = MtprotoSession(
            dcId = 2,
            rsaKeys = OfficialTelegramKeys.productionKeys,
            existingAuthKey = AuthKeyRecord(key, keyId, salt, timeOffsetMs = 0L),
            clockMs = { nowMs },
        )
        val pingBody = TlWriter(16).apply { writeInt(TL_PING); writeLong(777L) }.toByteArray()
        val firstWire = (session.handle(Input.Send(OutgoingRequest(42L, pingBody, contentRelated = true))).single() as Output.Write).data
        val (sessionId, sentMsgId, _) = decryptClientPacket(key, firstWire)

        val resendReqBody = TlWriter(32).apply {
            writeInt(TL_MSG_RESEND_REQ)
            writeVector(listOf(sentMsgId)) { w, id -> w.writeLong(id) }
        }.toByteArray()
        val serverMsgId = ((nowMs / 1000L) shl 32) or 1L
        val outs = session.handle(Input.Bytes(encryptServerPacket(key, keyId, salt, sessionId, serverMsgId, 0, resendReqBody)))
        assertFalse("msg_resend_req must not leak as Update", outs.any { it is Output.Update })
        assertFalse("msg_resend_req must not fail session", outs.any { it is Output.Fatal })
        val writes = outs.filterIsInstance<Output.Write>()
        assertEquals("Expected resent wire packet", 1, writes.size)
        val (_, resentMsgId, resentBody) = decryptClientPacket(key, writes.single().data)
        assertTrue(resentMsgId > sentMsgId)
        assertTrue(resentBody.contentEquals(pingBody))
    }

    private fun probeSessionId(session: MtprotoSession, key: ByteArray): Long {
        val ping = TlWriter(16).apply { writeInt(TL_PING); writeLong(1L) }.toByteArray()
        val wire = (session.handle(Input.Send(OutgoingRequest(999L, ping, contentRelated = false))).single() as Output.Write).data
        return decryptClientPacket(key, wire).first
    }

    private fun decryptClientPacket(authKey: ByteArray, wire: ByteArray): Triple<Long, Long, ByteArray> {
        val msgKey = wire.copyOfRange(8, 24)
        val kv = MtprotoCrypto.deriveKdf2(authKey, msgKey, fromServer = false)
        val plain = MtprotoCrypto.aes256IgeDecrypt(kv.key, kv.iv, wire.copyOfRange(24, wire.size))
        val r = TlReader(plain)
        r.readLong() // salt
        val sid = r.readLong()
        val mid = r.readLong()
        r.readInt() // seqNo
        val len = r.readInt()
        return Triple(sid, mid, r.readRaw(len))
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
        val inner = TlWriter(32 + body.size + 16).apply {
            writeLong(salt)
            writeLong(sessionId)
            writeLong(msgId)
            writeInt(seqNo)
            writeInt(body.size)
            writeRaw(body)
        }.toByteArray()
        val rem = (inner.size + 12) % 16
        val pad = 12 + if (rem == 0) 0 else (16 - rem)
        val padded = inner + ByteArray(pad) { 0x33 }
        val msgKey = MtprotoCrypto.computeMsgKey2(authKey, padded, fromServer = true)
        val kv = MtprotoCrypto.deriveKdf2(authKey, msgKey, fromServer = true)
        val enc = MtprotoCrypto.aes256IgeEncrypt(kv.key, kv.iv, padded)
        return authKeyId + msgKey + enc
    }
}
