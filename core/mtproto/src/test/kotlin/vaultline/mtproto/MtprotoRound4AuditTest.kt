/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.mtproto

/**
 * Tes regresi ronde 4 buat transport framing & zeroization handshake: mastiin secret MTProxy 0xdd 17-byte
 * otomatis nyalain padded intermediate biar sinkron sama header, secret ngaco (>17/<16 byte) ditolak,
 * dan buffer serverNonce langsung dinolin pas handshake gagal.
 */

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.tl.TL_DH_GEN_FAIL
import vaultline.tl.TlWriter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class MtprotoRound4AuditTest {
    @Test
    fun `dd secret automatically enforces padded intermediate header and wire framing`() {
        val rawSecret = ByteArray(16) { (it + 0x11).toByte() }
        val ddSecret = byteArrayOf(0xdd.toByte()) + rawSecret
        val transport = ObfuscatedTransport(dcId = 2, paddedIntermediate = false, mtProxySecret = ddSecret)
        val init = transport.createInitHeader()
        assertEquals(64, init.size)

        // Verify obfuscation tag at [56..60) equals 0xDDDDDDDD using the tx AES-CTR keystream.
        val txKey = MtprotoCrypto.sha256(init.copyOfRange(8, 40), rawSecret)
        val txIv = init.copyOfRange(40, 56)
        val tagDec = Cipher.getInstance("AES/CTR/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(txKey, "AES"), IvParameterSpec(txIv))
        }
        val keystream = tagDec.update(ByteArray(64))
        val tag = ByteArray(4) { i -> (init[56 + i].toInt() xor keystream[56 + i].toInt()).toByte() }
        assertArrayEquals(byteArrayOf(0xdd.toByte(), 0xdd.toByte(), 0xdd.toByte(), 0xdd.toByte()), tag)

        // Verify outgoing frame length uses 4-byte LE padded-intermediate header (not 1-byte abridged).
        val wire = transport.encodeFrame(byteArrayOf(1, 2, 3, 4))
        val wireCheck = Cipher.getInstance("AES/CTR/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(txKey, "AES"), IvParameterSpec(txIv))
        }
        wireCheck.update(ByteArray(64))
        val plain = wireCheck.update(wire)
        val frameLen = ByteBuffer.wrap(plain, 0, 4).order(ByteOrder.LITTLE_ENDIAN).int
        assertEquals(plain.size - 4, frameLen)
        assertTrue("Expected 0..15 bytes of padding, got frameLen=$frameLen", frameLen in 4..19)

        // Feed a matching padded-intermediate server response byte-by-byte to confirm rx framing matches.
        val rxRev = init.copyOfRange(8, 56).reversedArray()
        val rxKey = MtprotoCrypto.sha256(rxRev.copyOfRange(0, 32), rawSecret)
        val rxIv = rxRev.copyOfRange(32, 48)
        val serverTx = Cipher.getInstance("AES/CTR/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(rxKey, "AES"), IvParameterSpec(rxIv))
        }
        val payload = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            .putLong(0L) // auth_key_id = 0 (unencrypted)
            .putLong(1L) // msg_id
            .putInt(4) // body_len
            .put(byteArrayOf(0x0A, 0x0B, 0x0C, 0x0D))
            .array()
        val pad = byteArrayOf(0x7F, 0x7E, 0x7D)
        val respPlain = ByteBuffer.allocate(4 + payload.size + pad.size).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(payload.size + pad.size)
            .put(payload)
            .put(pad)
            .array()
        val encResp = serverTx.update(respPlain)
        val frames = ArrayList<TransportFrame>()
        for (b in encResp) {
            frames.addAll(transport.feed(byteArrayOf(b)))
        }
        assertEquals(1, frames.size)
        val dataFrame = frames.single() as TransportFrame.Payload
        assertArrayEquals(payload, dataFrame.bytes)
    }

    @Test
    fun `obfuscated transport rejects malformed mtproxy secrets`() {
        val badSecrets = listOf(
            ByteArray(10) { 0x11 },
            ByteArray(17) { 0x22 }, // 17 bytes without 0xdd prefix
            byteArrayOf(0xdd.toByte()) + ByteArray(17) { 0x33 }, // 18 bytes
            ByteArray(24) { 0x44 },
        )
        for (secret in badSecrets) {
            val err = runCatching {
                ObfuscatedTransport(dcId = 2, mtProxySecret = secret).createInitHeader()
            }.exceptionOrNull()
            assertTrue("Expected IllegalArgumentException for secret len=${secret.size}, got $err", err is IllegalArgumentException)
        }
    }

    @Test
    fun `failHandshake zeroizes serverNonce`() {
        val session = MtprotoSession(dcId = 2, rsaKeys = OfficialTelegramKeys.productionKeys)
        val serverNonceField = MtprotoSession::class.java.getDeclaredField("serverNonce").apply { isAccessible = true }
        val buf = serverNonceField.get(session) as ByteArray
        for (i in buf.indices) buf[i] = (i + 1).toByte()

        val failMethod = MtprotoSession::class.java.getDeclaredMethod(
            "failHandshake",
            ProtocolErrorCode::class.java,
            String::class.java,
            MutableList::class.java,
        ).apply { isAccessible = true }
        val outs = mutableListOf<Output>()
        failMethod.invoke(session, ProtocolErrorCode.HANDSHAKE_FAILED, "forced fail", outs)

        assertTrue(outs.any { it is Output.Fatal && it.error.code == ProtocolErrorCode.HANDSHAKE_FAILED })
        assertArrayEquals(ByteArray(16), buf)
        assertEquals(TL_DH_GEN_FAIL, TlWriter(4).apply { writeInt(TL_DH_GEN_FAIL) }.toByteArray().let {
            ByteBuffer.wrap(it).order(ByteOrder.LITTLE_ENDIAN).int
        })
    }
}
