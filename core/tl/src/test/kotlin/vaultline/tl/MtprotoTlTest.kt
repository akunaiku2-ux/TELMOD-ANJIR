/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.tl

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MtprotoTlTest {

    @Test
    fun resPqRoundtrip() {
        val nonce = ByteArray(16) { it.toByte() }
        val serverNonce = ByteArray(16) { (100 + it).toByte() }
        val pq = byteArrayOf(0x12, 0x34, 0x56, 0x78, 0x0A, 0x0B, 0x0C, 0x0D)
        val res = ResPq(nonce, serverNonce, pq, listOf(0x1111111111111111L, -1L))
        val w = TlWriter(128); res.serialize(w)
        val decoded = ResPq.decode(TlReader(w.toByteArray()))
        assertArrayEquals(nonce, decoded.nonce)
        assertArrayEquals(serverNonce, decoded.serverNonce)
        assertArrayEquals(pq, decoded.pq)
        assertEquals(listOf(0x1111111111111111L, -1L), decoded.serverPublicKeyFingerprints)
    }

    @Test
    fun pqInnerDataDcLayout() {
        val inner = PqInnerDataDc(
            pq = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8),
            p = byteArrayOf(9, 9),
            q = byteArrayOf(7, 7, 7),
            nonce = ByteArray(16) { 1 },
            serverNonce = ByteArray(16) { 2 },
            newNonce = ByteArray(32) { 3 },
            dc = 4,
        )
        val w = TlWriter(256); inner.serialize(w)
        val r = TlReader(w.toByteArray())
        assertEquals(TL_PQ_INNER_DATA_DC, r.readInt())
        assertArrayEquals(byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8), r.readBytes())
        assertArrayEquals(byteArrayOf(9, 9), r.readBytes())
        assertArrayEquals(byteArrayOf(7, 7, 7), r.readBytes())
        assertEquals(16, r.readInt128().size)
        assertEquals(16, r.readInt128().size)
        assertEquals(32, r.readInt256().size)
        assertEquals(4, r.readInt())
        r.ensureConsumed()
    }

    @Test
    fun containerRoundtripAndLimits() {
        val entries = listOf(
            MtContainerEntry(0x101L, 1, byteArrayOf(1, 2, 3, 4)),
            MtContainerEntry(0x105L, 3, byteArrayOf(5, 6, 7, 8, 9, 10, 11, 12)),
        )
        val bytes = MtContainer.serialize(entries)
        val r = TlReader(bytes)
        assertEquals(TL_MSG_CONTAINER, r.readInt())
        val decoded = MtContainer.decodeBody(r)
        assertEquals(2, decoded.size)
        assertEquals(0x101L, decoded[0].msgId)
        assertEquals(1, decoded[0].seqNo)
        assertArrayEquals(entries[1].body, decoded[1].body)

        // count 1021 -> ditolak sebelum alokasi besar.
        val bad = TlWriter(16); bad.writeInt(1021)
        assertThrows(TlException.LengthOutOfRange::class.java) { MtContainer.decodeBody(TlReader(bad.toByteArray())) }
        // entry len bukan kelipatan 4 -> ditolak.
        val badLen = TlWriter(64)
        badLen.writeInt(1); badLen.writeLong(1L); badLen.writeInt(1); badLen.writeInt(5); badLen.writeRaw(ByteArray(8))
        assertThrows(TlException.LengthOutOfRange::class.java) { MtContainer.decodeBody(TlReader(badLen.toByteArray())) }
    }

    @Test
    fun msgsAckUsesBoxedVectorPerSchema237() {
        val w = TlWriter(64); MtMsgsAck(listOf(11L, 22L)).serialize(w)
        val r = TlReader(w.toByteArray())
        assertEquals(TL_MSGS_ACK, r.readInt())
        // Skema resmi: msgs_ack msg_ids:Vector<long> (boxed, ada ctor #1cb5c415).
        assertEquals(TL_VECTOR, r.readInt())
        assertEquals(2, r.readInt())
        assertEquals(11L, r.readLong()); assertEquals(22L, r.readLong())
        r.ensureConsumed()
    }

    @Test
    fun futureSaltsBareVectorLayout() {
        val w = TlWriter(128)
        w.writeLong(777L); w.writeInt(1_700_000_000)
        // salts:vector<future_salt> BARE (tanpa ctor Vector) sesuai schemas/mtproto.tl.
        w.writeInt(2)
        w.writeInt(100); w.writeInt(200); w.writeLong(-12345L)
        w.writeInt(200); w.writeInt(300); w.writeLong(999L)
        val parsed = MtFutureSalts.decodeBody(TlReader(w.toByteArray()))
        assertEquals(777L, parsed.reqMsgId)
        assertEquals(1_700_000_000, parsed.now)
        assertEquals(2, parsed.salts.size)
        assertEquals(100, parsed.salts[0].validSince)
        assertEquals(200, parsed.salts[0].validUntil)
        assertEquals(-12345L, parsed.salts[0].salt)
        assertEquals(999L, parsed.salts[1].salt)

        val huge = TlWriter(32); huge.writeLong(1L); huge.writeInt(1); huge.writeInt(65)
        assertThrows(TlException.LengthOutOfRange::class.java) {
            MtFutureSalts.decodeBody(TlReader(huge.toByteArray()))
        }
    }

    @Test
    fun badMsgSaltSessionBodies() {
        val badW = TlWriter(32); badW.writeLong(0xABCDEFL); badW.writeInt(7); badW.writeInt(16)
        val bad = MtBadMsgNotification.decodeBody(TlReader(badW.toByteArray()))
        assertEquals(0xABCDEFL, bad.badMsgId); assertEquals(7, bad.badMsgSeqno); assertEquals(16, bad.errorCode)

        val saltW = TlWriter(40)
        saltW.writeLong(55L); saltW.writeInt(3); saltW.writeInt(48); saltW.writeLong(-987654321L)
        val salt = MtBadServerSalt.decodeBody(TlReader(saltW.toByteArray()))
        assertEquals(55L, salt.badMsgId); assertEquals(48, salt.errorCode); assertEquals(-987654321L, salt.newServerSalt)

        val sessW = TlWriter(40)
        sessW.writeLong(1000L); sessW.writeLong(2000L); sessW.writeLong(3000L)
        val created = MtNewSessionCreated.decodeBody(TlReader(sessW.toByteArray()))
        assertEquals(1000L, created.firstMsgId); assertEquals(2000L, created.uniqueId); assertEquals(3000L, created.serverSalt)
    }

    @Test
    fun serverDhParamsDecodeBothVariants() {
        val okW = TlWriter(128)
        okW.writeInt(TL_SERVER_DH_PARAMS_OK)
        okW.writeInt128(ByteArray(16) { 1 }); okW.writeInt128(ByteArray(16) { 2 })
        okW.writeBytes(ByteArray(32) { 3 })
        val ok = ServerDhParams.decode(TlReader(okW.toByteArray()))
        assertEquals(true, ok is ServerDhParams.Ok)
        assertEquals(32, (ok as ServerDhParams.Ok).encryptedAnswer.size)

        val failW = TlWriter(128)
        failW.writeInt(TL_SERVER_DH_PARAMS_FAIL)
        failW.writeInt128(ByteArray(16) { 4 }); failW.writeInt128(ByteArray(16) { 5 }); failW.writeInt128(ByteArray(16) { 6 })
        val fail = ServerDhParams.decode(TlReader(failW.toByteArray()))
        assertEquals(true, fail is ServerDhParams.Fail)
    }

    @Test
    fun setClientDhParamsAnswerDecode() {
        for ((ctor, kind) in listOf(TL_DH_GEN_OK to "ok", TL_DH_GEN_RETRY to "retry", TL_DH_GEN_FAIL to "fail")) {
            val w = TlWriter(128)
            w.writeInt(ctor)
            repeat(3) { w.writeInt128(ByteArray(16) { it.toByte() }) }
            val answer = SetClientDhParamsAnswer.decode(TlReader(w.toByteArray()))
            val name = when (answer) {
                is SetClientDhParamsAnswer.Ok -> "ok"
                is SetClientDhParamsAnswer.Retry -> "retry"
                is SetClientDhParamsAnswer.Fail -> "fail"
            }
            assertEquals(kind, name)
        }
    }

    @Test
    fun msgsStateInfoRoundtrip() {
        val info = byteArrayOf(1, 2, 4, 12)
        val w = TlWriter(64); MtMsgsStateInfo(4242L, info).serialize(w)
        val r = TlReader(w.toByteArray())
        assertEquals(TL_MSGS_STATE_INFO, r.readInt())
        val decoded = MtMsgsStateInfo.decodeBody(r)
        assertEquals(4242L, decoded.reqMsgId)
        assertArrayEquals(info, decoded.info)
    }

    @Test
    fun gzipCodecRoundtripAndBound() {
        val raw = ByteArray(100_000) { (it % 97).toByte() }
        val packed = GzipCodec.gzip(raw)
        assertArrayEquals(raw, GzipCodec.gunzipBounded(packed))
        assertThrows(TlException.LengthOutOfRange::class.java) {
            GzipCodec.gunzipBounded(packed, maxBytes = 1024)
        }
        assertArrayEquals(ByteArray(0), GzipCodec.gunzipBounded(GzipCodec.gzip(ByteArray(0))))
    }
}
