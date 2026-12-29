/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.mtproto

/**
 * Vektor protokol MTProto: cocokin fingerprint RSA Telegram resmi, error transport negatif, strip trailer padded intermediate, tolak paket polos saat READY, gzip rusak, plus resync jam sekali anti-replay.
 */

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.tl.TL_RPC_RESULT
import vaultline.tl.TlWriter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class MtprotoProtocolVectorsTest {

    @Test
    fun `official telegram production RSA key fingerprint matches specification`() {
        val keys = OfficialTelegramKeys.productionKeys
        assertTrue(keys.isNotEmpty())
        val expected = 0xd09d1d85de64fd85UL.toLong()
        assertEquals(expected, keys.first().fingerprint)
    }

    @Test
    fun `obfuscated transport abridged handles negative transport errors`() {
        val codes = listOf(-404, -403, -401, -429, -444)
        for (code in codes) {
            val client = ObfuscatedTransport(dcId = 2, paddedIntermediate = false)
            val initHeader = client.createInitHeader()
            val rev = initHeader.copyOfRange(8, 56).reversedArray()
            val serverEnc = Cipher.getInstance("AES/CTR/NoPadding").apply {
                init(Cipher.ENCRYPT_MODE, SecretKeySpec(rev.copyOfRange(0, 32), "AES"), IvParameterSpec(rev.copyOfRange(32, 48)))
            }
            val payload = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(code).array()
            val wire = serverEnc.update(byteArrayOf(0x01) + payload)
            val frames = client.feed(wire)
            assertEquals(1, frames.size)
            val err = frames.first() as TransportFrame.TransportError
            assertEquals(code, err.code)
        }
    }

    @Test
    fun `obfuscated transport padded intermediate strips random trailer on encrypted packets`() {
        val client = ObfuscatedTransport(dcId = 2, paddedIntermediate = true)
        val initHeader = client.createInitHeader()
        val rev = initHeader.copyOfRange(8, 56).reversedArray()
        val serverEnc = Cipher.getInstance("AES/CTR/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(rev.copyOfRange(0, 32), "AES"), IvParameterSpec(rev.copyOfRange(32, 48)))
        }
        val body = ByteArray(24 + 32) { (it * 7).toByte() }
        for (padLen in 0..15) {
            val padded = body + ByteArray(padLen) { 0x5A }
            val lenBytes = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(padded.size).array()
            val wire = serverEnc.update(lenBytes + padded)
            val frames = client.feed(wire)
            assertEquals("Failed for padLen=$padLen", 1, frames.size)
            val frame = frames.first() as TransportFrame.Payload
            assertArrayEquals("Mismatch for padLen=$padLen", body, frame.bytes)
        }
    }

    @Test
    fun `session rejects unencrypted packets once ready`() {
        val authKey = ByteArray(256).also { SecureRandom().nextBytes(it) }
        val authKeyId = MtprotoCrypto.sha1(authKey).copyOfRange(12, 20)
        val session = MtprotoSession(
            dcId = 2,
            rsaKeys = OfficialTelegramKeys.productionKeys,
            existingAuthKey = AuthKeyRecord(authKey, authKeyId, 99L, 0L),
        )
        val forgedPlain = TlWriter(32).apply {
            writeLong(0L) // unencrypted auth_key_id
            writeLong(123456L)
            writeInt(4)
            writeInt(0x11223344)
        }.toByteArray()
        val outputs = session.handle(Input.Bytes(forgedPlain))
        assertTrue(outputs.any { it is Output.Fatal && it.error.code == ProtocolErrorCode.INVALID_RECORD })
    }

    @Test
    fun `session emits fatal gzip limit on corrupt gzip inside rpc_result`() {
        val authKey = ByteArray(256).also { SecureRandom().nextBytes(it) }
        val authKeyId = MtprotoCrypto.sha1(authKey).copyOfRange(12, 20)
        val nowMs = 1_750_000_000_000L
        val session = MtprotoSession(
            dcId = 2,
            rsaKeys = OfficialTelegramKeys.productionKeys,
            existingAuthKey = AuthKeyRecord(authKey, authKeyId, 42L, 0L),
            clockMs = { nowMs },
        )
        val sendOuts = session.handle(Input.Send(OutgoingRequest(1L, byteArrayOf(0x01, 0x02, 0x03, 0x04))))
        val writeData = (sendOuts.first { it is Output.Write } as Output.Write).data
        val clientMsgKey = writeData.copyOfRange(8, 24)
        val clientKeyIv = MtprotoCrypto.deriveKdf2(authKey, clientMsgKey, fromServer = false)
        val clientPlain = MtprotoCrypto.aes256IgeDecrypt(clientKeyIv.key, clientKeyIv.iv, writeData.copyOfRange(24, writeData.size))
        val sessionId = ByteBuffer.wrap(clientPlain, 8, 8).order(ByteOrder.LITTLE_ENDIAN).long
        val clientMsgId = ByteBuffer.wrap(clientPlain, 16, 8).order(ByteOrder.LITTLE_ENDIAN).long

        val corruptGzipRpc = TlWriter(64).apply {
            writeInt(TL_RPC_RESULT)
            writeLong(clientMsgId)
            writeInt(vaultline.tl.TL_GZIP_PACKED)
            writeBytes(byteArrayOf(0x1f, 0x8b.toByte(), 0x08, 0x00, 0xDE.toByte(), 0xAD.toByte()))
        }.toByteArray()

        val serverPacket = buildEncryptedServerPacket(authKey, authKeyId, 42L, sessionId, (nowMs / 1000L) shl 32 or 5L, corruptGzipRpc)
        val outs = session.handle(Input.Bytes(serverPacket))
        assertTrue(outs.any { it is Output.Fatal && it.error.code == ProtocolErrorCode.GZIP_LIMIT })
    }

    @Test
    fun `resumed session recalibrates stale clock offset once then rejects replay`() {
        val authKey = ByteArray(256).also { SecureRandom().nextBytes(it) }
        val authKeyId = MtprotoCrypto.sha1(authKey).copyOfRange(12, 20)
        val localNowMs = 1_750_000_000_000L
        val staleOffsetMs = -600_000L // 10 minutes behind
        val session = MtprotoSession(
            dcId = 2,
            rsaKeys = OfficialTelegramKeys.productionKeys,
            existingAuthKey = AuthKeyRecord(authKey, authKeyId, 42L, staleOffsetMs),
            clockMs = { localNowMs },
        )
        val sendOuts = session.handle(Input.Send(OutgoingRequest(7L, byteArrayOf(0x01, 0x02, 0x03, 0x04))))
        val writeData = (sendOuts.first { it is Output.Write } as Output.Write).data
        val clientMsgKey = writeData.copyOfRange(8, 24)
        val clientKeyIv = MtprotoCrypto.deriveKdf2(authKey, clientMsgKey, fromServer = false)
        val clientPlain = MtprotoCrypto.aes256IgeDecrypt(clientKeyIv.key, clientKeyIv.iv, writeData.copyOfRange(24, writeData.size))
        val sessionId = ByteBuffer.wrap(clientPlain, 8, 8).order(ByteOrder.LITTLE_ENDIAN).long
        val clientMsgId = ByteBuffer.wrap(clientPlain, 16, 8).order(ByteOrder.LITTLE_ENDIAN).long

        val serverMsgId = ((localNowMs / 1000L) shl 32) or 5L
        val reply = TlWriter(32).apply {
            writeInt(TL_RPC_RESULT)
            writeLong(clientMsgId)
            writeInt(0x11223344)
        }.toByteArray()
        val packet = buildEncryptedServerPacket(authKey, authKeyId, 42L, sessionId, serverMsgId, reply)
        val firstOuts = session.handle(Input.Bytes(packet))
        assertTrue(firstOuts.any { it is Output.TimeOffsetChanged })
        assertTrue(firstOuts.any { it is Output.Response && it.requestId == 7L })

        // Replaying the exact same server packet must now be rejected.
        val replayOuts = session.handle(Input.Bytes(packet))
        assertTrue(replayOuts.none { it is Output.Response })
    }

    private fun buildEncryptedServerPacket(
        authKey: ByteArray,
        authKeyId: ByteArray,
        salt: Long,
        sessionId: Long,
        serverMsgId: Long,
        body: ByteArray,
    ): ByteArray {
        val inner = TlWriter(32 + body.size + 32).apply {
            writeLong(salt)
            writeLong(sessionId)
            writeLong(serverMsgId)
            writeInt(1)
            writeInt(body.size)
            writeRaw(body)
            val rem = (size + 12) % 16
            val pad = 12 + if (rem == 0) 0 else (16 - rem)
            writeRaw(ByteArray(pad))
        }.toByteArray()
        val msgKey = MtprotoCrypto.computeMsgKey2(authKey, inner, fromServer = true)
        val keyIv = MtprotoCrypto.deriveKdf2(authKey, msgKey, fromServer = true)
        val enc = MtprotoCrypto.aes256IgeEncrypt(keyIv.key, keyIv.iv, inner)
        return authKeyId + msgKey + enc
    }
}
