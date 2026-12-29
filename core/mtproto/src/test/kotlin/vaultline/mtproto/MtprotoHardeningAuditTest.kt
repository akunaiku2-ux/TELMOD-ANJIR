/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.mtproto

/**
 * Test regresi hardening MTProto 2.0 hasil audit forensik lawan grammers & gotd/td:
 * ACK & anti-replay di dalam msg_container, unwrap bad_msg_notification (16/17) dari container,
 * Input.DropRequest pake msg_id 64-bit asli, bad_msg 34/35, padding acak 12..1024B, cap rxBuffer,
 * plus uji vektor Obfuscated2 deterministik.
 */

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.tl.TL_BAD_MSG_NOTIFICATION
import vaultline.tl.TL_MSGS_ACK
import vaultline.tl.TL_MSG_CONTAINER
import vaultline.tl.TL_PING
import vaultline.tl.TL_PONG
import vaultline.tl.TL_RPC_DROP_ANSWER
import vaultline.tl.TlReader
import vaultline.tl.TlWriter
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import java.util.zip.GZIPOutputStream

class MtprotoHardeningAuditTest {

    @Test
    fun `msg_container queues ACK for odd inner seqNo and deduplicates replayed inner msgId while still ACKing`() {
        val key = ByteArray(256) { (it * 7 + 3).toByte() }
        val keyId = MtprotoCrypto.sha1(key).copyOfRange(12, 20)
        val salt = 0x1020304050607080L
        val nowMs = 1_750_000_000_000L
        val session = MtprotoSession(
            dcId = 2,
            rsaKeys = OfficialTelegramKeys.productionKeys,
            existingAuthKey = AuthKeyRecord(key, keyId, salt, timeOffsetMs = 0L),
            clockMs = { nowMs },
        )

        val (sessionId, _) = probeSessionAndMsgId(session, key)
        val serverSec = nowMs / 1000L
        val innerMsgId1 = (serverSec shl 32) or 1L
        val innerMsgId2 = (serverSec shl 32) or 5L
        val containerMsgId = (serverSec shl 32) or 9L
        val updateBody = TlWriter(16).apply {
            writeInt(0x11223344)
            writeLong(99L)
        }.toByteArray()

        val container = buildContainer(
            Triple(innerMsgId1, 1, updateBody), // odd seqNo -> must ACK & dispatch
            Triple(innerMsgId2, 2, updateBody), // even seqNo -> no ACK, still dispatch
        )
        val outs1 = session.handle(
            Input.Bytes(encryptServerPacket(key, keyId, salt, sessionId, containerMsgId, seqNo = 0, body = container)),
        )
        assertEquals(2, outs1.count { it is Output.Update })

        // Replay innerMsgId1 inside a new container with a fresh containerMsgId
        val container2 = buildContainer(
            Triple(innerMsgId1, 1, updateBody),
        )
        val outs2 = session.handle(
            Input.Bytes(encryptServerPacket(key, keyId, salt, sessionId, containerMsgId + 4L, seqNo = 0, body = container2)),
        )
        assertEquals("Duplicate inner message must not be dispatched twice", 0, outs2.count { it is Output.Update })

        // Tick past ACK_MAX_AGE_MS to flush msgs_ack
        val tickOuts = session.handle(Input.Tick(nowMs + MtprotoSession.ACK_MAX_AGE_MS + 100L))
        val ackWrites = tickOuts.filterIsInstance<Output.Write>()
        assertEquals(1, ackWrites.size)
        val (_, _, ackBody) = decryptClientPacket(key, ackWrites.single().data)
        val ar = TlReader(ackBody)
        assertEquals(TL_MSGS_ACK, ar.readInt())
        val ackedIds = ar.readVector { it.readLong() }
        // innerMsgId1 ACKed twice (once per delivery, matching gotd/tdesktop), innerMsgId2 NOT ACKed (even seqNo)
        assertEquals(listOf(innerMsgId1, innerMsgId1), ackedIds)
    }

    @Test
    fun `msg_container rejects invalid server parity on inner entry`() {
        val key = ByteArray(256) { (it * 9 + 1).toByte() }
        val keyId = MtprotoCrypto.sha1(key).copyOfRange(12, 20)
        val salt = 0x05060708090a0b0cL
        val nowMs = 1_750_000_000_000L
        val session = MtprotoSession(
            dcId = 2,
            rsaKeys = OfficialTelegramKeys.productionKeys,
            existingAuthKey = AuthKeyRecord(key, keyId, salt, timeOffsetMs = 0L),
            clockMs = { nowMs },
        )
        val (sessionId, _) = probeSessionAndMsgId(session, key)
        val serverSec = nowMs / 1000L
        val clientParityInnerMsgId = (serverSec shl 32) or 0L // invalid server parity!
        val body = TlWriter(8).apply { writeInt(0x11223344) }.toByteArray()
        val container = buildContainer(Triple(clientParityInnerMsgId, 1, body))
        val outs = session.handle(
            Input.Bytes(encryptServerPacket(key, keyId, salt, sessionId, (serverSec shl 32) or 9L, seqNo = 0, body = container)),
        )
        assertTrue(outs.any { it is Output.Fatal && it.error.code == ProtocolErrorCode.REPLAY_OR_TIME_WINDOW })
    }

    @Test
    fun `bad_msg_notification 16 and 17 inside msg_container bypass clock window and recalibrate`() {
        val key = ByteArray(256) { (it * 13 + 5).toByte() }
        val keyId = MtprotoCrypto.sha1(key).copyOfRange(12, 20)
        val salt = 0x0102030405060708L
        val localNowMs = 1_750_000_000_000L
        val session = MtprotoSession(
            dcId = 2,
            rsaKeys = OfficialTelegramKeys.productionKeys,
            existingAuthKey = AuthKeyRecord(key, keyId, salt, timeOffsetMs = 0L),
            clockMs = { localNowMs },
        )
        val pingBody = TlWriter(16).apply { writeInt(TL_PING); writeLong(11L) }.toByteArray()
        val sentWire = (session.handle(Input.Send(OutgoingRequest(55L, pingBody, contentRelated = true))).single() as Output.Write).data
        val (sessionId, sentMsgId, _) = decryptClientPacket(key, sentWire)

        // Server clock is 600s behind local -> normally rejected by [-300s, +30s] window
        val serverSec = (localNowMs / 1000L) - 600L
        val bad17 = TlWriter(24).apply {
            writeInt(TL_BAD_MSG_NOTIFICATION)
            writeLong(sentMsgId)
            writeInt(1)
            writeInt(17)
        }.toByteArray()
        val container = buildContainer(Triple((serverSec shl 32) or 1L, 0, bad17))
        val outs = session.handle(
            Input.Bytes(encryptServerPacket(key, keyId, salt, sessionId, (serverSec shl 32) or 5L, seqNo = 0, body = container)),
        )
        assertFalse("Clock-skew bad_msg inside container must not trigger fatal replay error", outs.any { it is Output.Fatal })
        assertTrue(outs.any { it is Output.TimeOffsetChanged })
        assertTrue(outs.any { it is Output.Write })

        // Verify gzip-wrapped bad_msg 16 inside container also bypasses window
        val (_, resentMsgId, _) = decryptClientPacket(key, outs.filterIsInstance<Output.Write>().single().data)
        val bad16 = TlWriter(24).apply {
            writeInt(TL_BAD_MSG_NOTIFICATION)
            writeLong(resentMsgId)
            writeInt(1)
            writeInt(16)
        }.toByteArray()
        val gzipBad16 = wrapGzip(bad16)
        val serverSec2 = (localNowMs / 1000L) + 600L
        val container2 = buildContainer(Triple((serverSec2 shl 32) or 1L, 0, gzipBad16))
        val outs2 = session.handle(
            Input.Bytes(encryptServerPacket(key, keyId, salt, sessionId, (serverSec2 shl 32) or 5L, seqNo = 0, body = container2)),
        )
        assertFalse(outs2.any { it is Output.Fatal })
        assertTrue(outs2.any { it is Output.TimeOffsetChanged })
        assertTrue(outs2.any { it is Output.Write })
    }

    @Test
    fun `drop request sends real 64-bit mtproto msg_id and clears inflight entry`() {
        val key = ByteArray(256) { (it * 3 + 17).toByte() }
        val keyId = MtprotoCrypto.sha1(key).copyOfRange(12, 20)
        val salt = 0x2233445566778899L
        val nowMs = 1_750_000_000_000L
        val session = MtprotoSession(
            dcId = 2,
            rsaKeys = OfficialTelegramKeys.productionKeys,
            existingAuthKey = AuthKeyRecord(key, keyId, salt, timeOffsetMs = 0L),
            clockMs = { nowMs },
        )
        val reqId = 42L
        val pingBody = TlWriter(16).apply { writeInt(TL_PING); writeLong(77L) }.toByteArray()
        val sentWire = (session.handle(Input.Send(OutgoingRequest(reqId, pingBody, contentRelated = true))).single() as Output.Write).data
        val (sessionId, sentMsgId, _) = decryptClientPacket(key, sentWire)

        val dropOuts = session.handle(Input.DropRequest(reqId))
        val dropWrite = dropOuts.filterIsInstance<Output.Write>().single()
        val (_, _, dropBody) = decryptClientPacket(key, dropWrite.data)
        val dr = TlReader(dropBody)
        assertEquals(TL_RPC_DROP_ANSWER, dr.readInt())
        val droppedMsgId = dr.readLong()
        assertEquals("rpc_drop_answer must carry the real 64-bit msg_id, not local requestId", sentMsgId, droppedMsgId)
        assertTrue(droppedMsgId != reqId)

        // Late pong for the dropped request must be ignored (no leaked inflight map entry)
        val pongBody = TlWriter(24).apply {
            writeInt(TL_PONG)
            writeLong(sentMsgId)
            writeLong(77L)
        }.toByteArray()
        val lateOuts = session.handle(
            Input.Bytes(encryptServerPacket(key, keyId, salt, sessionId, ((nowMs / 1000L) shl 32) or 1L, seqNo = 0, body = pongBody)),
        )
        assertTrue(lateOuts.none { it is Output.Response })

        // Calling DropRequest again is a safe no-op
        assertTrue(session.handle(Input.DropRequest(reqId)).isEmpty())
    }

    @Test
    fun `bad_msg_notification codes 34 and 35 fail closed without retry loop`() {
        for (code in listOf(34, 35)) {
            val key = ByteArray(256) { (it * 5 + code).toByte() }
            val keyId = MtprotoCrypto.sha1(key).copyOfRange(12, 20)
            val salt = 0x3344556677889900L
            val nowMs = 1_750_000_000_000L
            val session = MtprotoSession(
                dcId = 2,
                rsaKeys = OfficialTelegramKeys.productionKeys,
                existingAuthKey = AuthKeyRecord(key, keyId, salt, timeOffsetMs = 0L),
                clockMs = { nowMs },
            )
            val pingBody = TlWriter(16).apply { writeInt(TL_PING); writeLong(5L) }.toByteArray()
            val sentWire = (session.handle(Input.Send(OutgoingRequest(1L, pingBody, contentRelated = true))).single() as Output.Write).data
            val (sessionId, sentMsgId, _) = decryptClientPacket(key, sentWire)

            val badBody = TlWriter(24).apply {
                writeInt(TL_BAD_MSG_NOTIFICATION)
                writeLong(sentMsgId)
                writeInt(1)
                writeInt(code)
            }.toByteArray()
            val outs = session.handle(
                Input.Bytes(encryptServerPacket(key, keyId, salt, sessionId, ((nowMs / 1000L) shl 32) or 1L, seqNo = 0, body = badBody)),
            )
            assertTrue("Expected no retry Write for bad_msg $code", outs.none { it is Output.Write })
            assertTrue(outs.any { it is Output.BadMsgNotification && it.errorCode == code && !it.retrying })
            assertTrue(outs.any { it is Output.Fatal && it.error.code == ProtocolErrorCode.INVALID_RECORD })
        }
    }

    @Test
    fun `outgoing message padding includes random extra blocks within 12 to 1024 bytes`() {
        val key = ByteArray(256) { (it * 11 + 2).toByte() }
        val keyId = MtprotoCrypto.sha1(key).copyOfRange(12, 20)
        val salt = 0x4455667788990011L
        val session = MtprotoSession(
            dcId = 2,
            rsaKeys = OfficialTelegramKeys.productionKeys,
            existingAuthKey = AuthKeyRecord(key, keyId, salt, timeOffsetMs = 0L),
            rng = SecureRandom(),
        )
        val pingBody = TlWriter(16).apply { writeInt(TL_PING); writeLong(1L) }.toByteArray()
        val sizes = HashSet<Int>()
        repeat(24) { idx ->
            val wire = (session.handle(Input.Send(OutgoingRequest(idx + 1L, pingBody, contentRelated = false))).single() as Output.Write).data
            val encSize = wire.size - 24
            assertEquals("Encrypted payload must be 16-byte aligned", 0, encSize % 16)
            val padLen = encSize - (32 + pingBody.size)
            assertTrue("Padding $padLen out of MTProto 2.0 bounds", padLen in 12..1024)
            sizes.add(padLen)
        }
        assertTrue("Expected randomized padding lengths, saw only $sizes", sizes.size > 1)
    }

    @Test
    fun `obfuscated transport and abridged codec reject oversized unframed rx buffer`() {
        val abridged = AbridgedCodec()
        val hugeChunk = ByteArray(ObfuscatedTransport.MAX_RX_BUFFER_BYTES + 1)
        hugeChunk[0] = 0x7f.toByte()
        val thrownAbridged = runCatching { abridged.feed(hugeChunk) }.exceptionOrNull()
        assertTrue(thrownAbridged is IllegalStateException)

        val obf = ObfuscatedTransport(dcId = 2)
        obf.createInitHeader()
        val thrownObf = runCatching { obf.feed(hugeChunk) }.exceptionOrNull()
        assertTrue(thrownObf is IllegalStateException)
    }

    @Test
    fun `obfuscated2 init header matches deterministic reference vector for padded intermediate secret`() {
        val secret = hexToBytes("8a96ef6e42a18c21837580cd1c91c5a8")
        val initBytes = intArrayOf(
            245, 118, 143, 80, 183, 49, 38, 10, 70, 190, 16, 39, 194, 238, 170,
            57, 53, 6, 36, 240, 182, 218, 89, 235, 165, 108, 129, 254, 69, 16,
            194, 224, 182, 29, 61, 211, 35, 238, 2, 56, 134, 51, 227, 131, 122,
            12, 28, 36, 250, 111, 41, 204, 215, 36, 190, 111, 65, 111, 247, 176,
            38, 246, 204, 230,
        ).map { it.toByte() }.toByteArray()
        val expectedTail = intArrayOf(190, 162, 221, 225, 109, 197, 157, 210).map { it.toByte() }.toByteArray()
        val fixedRng = object : SecureRandom() {
            override fun nextBytes(bytes: ByteArray) {
                System.arraycopy(initBytes, 0, bytes, 0, bytes.size)
            }
        }
        val transport = ObfuscatedTransport(
            dcId = 2,
            paddedIntermediate = true,
            mtProxySecret = byteArrayOf(0xdd.toByte()) + secret,
            rng = fixedRng,
        )
        val header = transport.createInitHeader()
        assertEquals(64, header.size)
        assertArrayEquals(initBytes.copyOfRange(0, 56), header.copyOfRange(0, 56))
        assertArrayEquals(expectedTail, header.copyOfRange(56, 64))
    }

    private fun probeSessionAndMsgId(session: MtprotoSession, key: ByteArray): Pair<Long, Long> {
        val ping = TlWriter(16).apply { writeInt(TL_PING); writeLong(1L) }.toByteArray()
        val wire = (session.handle(Input.Send(OutgoingRequest(999L, ping, contentRelated = false))).single() as Output.Write).data
        val (sid, mid, _) = decryptClientPacket(key, wire)
        return sid to mid
    }

    private fun buildContainer(vararg entries: Triple<Long, Int, ByteArray>): ByteArray {
        val w = TlWriter(128)
        w.writeInt(TL_MSG_CONTAINER)
        w.writeInt(entries.size)
        for ((msgId, seqNo, body) in entries) {
            w.writeLong(msgId)
            w.writeInt(seqNo)
            w.writeInt(body.size)
            w.writeRaw(body)
        }
        return w.toByteArray()
    }

    private fun wrapGzip(inner: ByteArray): ByteArray {
        val compressed = ByteArrayOutputStream().use { bos ->
            GZIPOutputStream(bos).use { it.write(inner) }
            bos.toByteArray()
        }
        return TlWriter(compressed.size + 16).apply {
            writeInt(vaultline.tl.TL_GZIP_PACKED)
            writeBytes(compressed)
        }.toByteArray()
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
        val body = r.readRaw(len)
        return Triple(sid, mid, body)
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

    private fun hexToBytes(hex: String): ByteArray =
        ByteArray(hex.length / 2) { i -> hex.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
}
