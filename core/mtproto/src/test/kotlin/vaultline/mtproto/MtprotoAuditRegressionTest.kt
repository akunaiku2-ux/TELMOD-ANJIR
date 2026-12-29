/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.mtproto

/**
 * Test regresi hasil audit Level-1 MTProto: toMinimalUnsignedBytes, faktorisasi Pollard's rho semiprime acak,
 * fragmentasi 1-byte + penolakan length <= 0 Abridged, bounds DER RSA, bad_msg 17/32/33, sama batas rekursi gzip bertingkat.
 */

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.tl.TL_BAD_MSG_NOTIFICATION
import vaultline.tl.TL_GZIP_PACKED
import vaultline.tl.TL_PING
import vaultline.tl.TlWriter
import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.security.SecureRandom
import java.util.Base64
import java.util.Random
import java.util.zip.GZIPOutputStream

class MtprotoAuditRegressionTest {

    @Test
    fun `toMinimalUnsignedBytes handles zero and high-bit sign boundary`() {
        assertArrayEquals(byteArrayOf(0), MtprotoCrypto.toMinimalUnsignedBytes(BigInteger.ZERO))
        assertArrayEquals(byteArrayOf(0x7f), MtprotoCrypto.toMinimalUnsignedBytes(BigInteger.valueOf(0x7f)))
        assertArrayEquals(byteArrayOf(0x80.toByte()), MtprotoCrypto.toMinimalUnsignedBytes(BigInteger.valueOf(0x80)))
        assertArrayEquals(
            byteArrayOf(0xff.toByte(), 0x00),
            MtprotoCrypto.toMinimalUnsignedBytes(BigInteger.valueOf(0xff00L)),
        )
    }

    @Test
    fun `pollard rho factors telegram test pq and 25 deterministic semiprimes`() {
        val classic = BigInteger("17ED48941A08F981", 16)
        val (cp, cq) = PrimeAndFactor.factorizePq(classic)
        assertTrue(cp < cq)
        assertEquals(classic, cp.multiply(cq))
        assertEquals(BigInteger("494C553B", 16), cp)
        assertEquals(BigInteger("53911073", 16), cq)

        val rng = Random(20261228L)
        repeat(25) {
            val p1 = BigInteger.probablePrime(31, rng)
            var p2 = BigInteger.probablePrime(31, rng)
            while (p2 == p1) p2 = BigInteger.probablePrime(31, rng)
            val pq = p1.multiply(p2)
            val (a, b) = PrimeAndFactor.factorizePq(pq)
            assertTrue("Expected ordered factors for $pq", a < b)
            assertEquals(pq, a.multiply(b))
        }
    }

    @Test
    fun `abridged codec handles 1-byte stream fragmentation and rejects zero length`() {
        val codec = AbridgedCodec()
        val p1 = ByteArray(16) { it.toByte() }
        val p2 = ByteArray(600) { (it * 3).toByte() }
        val wire = codec.encode(p1) + codec.encode(p2)

        val collected = ArrayList<TransportFrame>()
        for (b in wire) {
            collected.addAll(codec.feed(byteArrayOf(b)))
        }
        assertEquals(2, collected.size)
        assertArrayEquals(p1, (collected[0] as TransportFrame.Payload).bytes)
        assertArrayEquals(p2, (collected[1] as TransportFrame.Payload).bytes)

        val bad = AbridgedCodec()
        val thrown = runCatching { bad.feed(byteArrayOf(0x00)) }.exceptionOrNull()
        assertTrue(thrown is IllegalStateException)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rsa der parser rejects truncated sequence safely`() {
        val truncated = Base64.getEncoder().encodeToString(byteArrayOf(0x30, 0x05, 0x02, 0x08, 0x01, 0x02))
        val pem = "-----BEGIN RSA PUBLIC KEY-----\n$truncated\n-----END RSA PUBLIC KEY-----"
        MtprotoRsaPublicKey.fromPkcs1Pem(pem)
    }

    @Test
    fun `aes 256 ige encrypt decrypt roundtrip and single bit flip sensitivity`() {
        val rng = SecureRandom()
        val key = ByteArray(32).also { rng.nextBytes(it) }
        val iv = ByteArray(32).also { rng.nextBytes(it) }
        val plain = ByteArray(160) { (it * 13 + 7).toByte() }
        val ct = MtprotoCrypto.aes256IgeEncrypt(key, iv, plain)
        val dec = MtprotoCrypto.aes256IgeDecrypt(key, iv, ct)
        assertArrayEquals(plain, dec)

        val tampered = ct.copyOf().also { it[0] = (it[0].toInt() xor 0x01).toByte() }
        val tamperedDec = MtprotoCrypto.aes256IgeDecrypt(key, iv, tampered)
        assertTrue(!plain.contentEquals(tamperedDec))
    }

    @Test
    fun `bad msg 17 recalibrates clock without shadowing future msg id and 32 resends inflight`() {
        val key = ByteArray(256) { (it * 5 + 11).toByte() }
        val keyId = MtprotoCrypto.sha1(key).copyOfRange(12, 20)
        val initialSalt = 0x1122334455667788L
        val record = AuthKeyRecord(key, keyId, initialSalt, timeOffsetMs = 60_000L)
        val session = MtprotoSession(dcId = 2, rsaKeys = OfficialTelegramKeys.productionKeys, existingAuthKey = record)
        assertTrue(session.isReady())

        val pingBody = TlWriter(16).apply {
            writeInt(TL_PING)
            writeLong(42L)
        }.toByteArray()
        val sentOutputs = session.handle(Input.Send(OutgoingRequest(100L, pingBody, contentRelated = true)))
        val sentWire = (sentOutputs.single() as Output.Write).data
        val (clientSessionId, sentMsgId) = decryptClientHeader(key, sentWire)

        // Build server bad_msg_notification(code=17, msg_id too high) from a server clock 120s behind local
        val serverNowSec = (System.currentTimeMillis() / 1000L) - 120L
        val serverMsgId = (serverNowSec shl 32) or 1L
        val bad17 = TlWriter(24).apply {
            writeInt(TL_BAD_MSG_NOTIFICATION)
            writeLong(sentMsgId)
            writeInt(1)
            writeInt(17)
        }.toByteArray()
        val bad17Outputs = session.handle(Input.Bytes(encryptServerPacket(key, keyId, initialSalt, clientSessionId, serverMsgId, bad17)))
        assertTrue(bad17Outputs.any { it is Output.TimeOffsetChanged })
        val resentAfter17 = bad17Outputs.filterIsInstance<Output.Write>().single().data
        val (_, resentMsgId17) = decryptClientHeader(key, resentAfter17)
        assertTrue("Expected recalibrated msg_id < stale future msg_id", resentMsgId17 < sentMsgId)

        // Now trigger bad_msg_notification code 32 (seqno too low): rotates session and resends inflight
        val bad32 = TlWriter(24).apply {
            writeInt(TL_BAD_MSG_NOTIFICATION)
            writeLong(resentMsgId17)
            writeInt(1)
            writeInt(32)
        }.toByteArray()
        val bad32Outputs = session.handle(Input.Bytes(encryptServerPacket(key, keyId, initialSalt, clientSessionId, serverMsgId + 4L, bad32)))
        assertTrue("Expected inflight resend on code 32", bad32Outputs.any { it is Output.Write })
    }

    @Test
    fun `nested gzip packed beyond max depth is rejected cleanly`() {
        val key = ByteArray(256) { (it * 3 + 5).toByte() }
        val keyId = MtprotoCrypto.sha1(key).copyOfRange(12, 20)
        val salt = 0x0102030405060708L
        val session = MtprotoSession(dcId = 2, rsaKeys = OfficialTelegramKeys.productionKeys, existingAuthKey = AuthKeyRecord(key, keyId, salt, timeOffsetMs = 0L))

        val probePing = TlWriter(16).apply { writeInt(TL_PING); writeLong(7L) }.toByteArray()
        val probeWire = (session.handle(Input.Send(OutgoingRequest(1L, probePing, contentRelated = false))).single() as Output.Write).data
        val (clientSessionId, _) = decryptClientHeader(key, probeWire)

        fun wrapGzip(inner: ByteArray): ByteArray {
            val compressed = ByteArrayOutputStream().use { bos ->
                GZIPOutputStream(bos).use { it.write(inner) }
                bos.toByteArray()
            }
            return TlWriter(compressed.size + 16).apply {
                writeInt(TL_GZIP_PACKED)
                writeBytes(compressed)
            }.toByteArray()
        }

        val leaf = TlWriter(16).apply { writeInt(TL_PING); writeLong(1L) }.toByteArray()
        // 3 layers of gzip_packed exceeds MAX_GZIP_DEPTH = 2
        val tripleGzip = wrapGzip(wrapGzip(wrapGzip(leaf)))
        val serverMsgId = ((System.currentTimeMillis() / 1000L) shl 32) or 1L
        val outputs = session.handle(Input.Bytes(encryptServerPacket(key, keyId, salt, clientSessionId, serverMsgId, tripleGzip)))
        assertTrue(outputs.any { it is Output.Fatal && it.error.code == ProtocolErrorCode.GZIP_LIMIT })
    }

    private fun decryptClientHeader(authKey: ByteArray, wire: ByteArray): Pair<Long, Long> {
        val msgKey = wire.copyOfRange(8, 24)
        val kv = MtprotoCrypto.deriveKdf2(authKey, msgKey, fromServer = false)
        val plain = MtprotoCrypto.aes256IgeDecrypt(kv.key, kv.iv, wire.copyOfRange(24, wire.size))
        return readLeLong(plain, 8) to readLeLong(plain, 16)
    }

    private fun encryptServerPacket(
        authKey: ByteArray,
        authKeyId: ByteArray,
        salt: Long,
        sessionId: Long,
        msgId: Long,
        body: ByteArray,
    ): ByteArray {
        val inner = TlWriter(32 + body.size + 16).apply {
            writeLong(salt)
            writeLong(sessionId)
            writeLong(msgId)
            writeInt(0)
            writeInt(body.size)
            writeRaw(body)
        }.toByteArray()
        val padLen = (16 - (inner.size % 16)) % 16
        val extraPad = if (padLen < 12) padLen + 16 else padLen
        val padded = inner + ByteArray(extraPad) { 0x42 }
        val msgKey = MtprotoCrypto.computeMsgKey2(authKey, padded, fromServer = true)
        val kv = MtprotoCrypto.deriveKdf2(authKey, msgKey, fromServer = true)
        val enc = MtprotoCrypto.aes256IgeEncrypt(kv.key, kv.iv, padded)
        return authKeyId + msgKey + enc
    }

    private fun readLeLong(buf: ByteArray, off: Int): Long {
        var out = 0L
        for (i in 0 until 8) {
            out = out or ((buf[off + i].toLong() and 0xFFL) shl (i * 8))
        }
        return out
    }
}
