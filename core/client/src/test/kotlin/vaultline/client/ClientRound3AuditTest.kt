/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.client

/**
 * Tes regresi ronde 3 di layer client: klasifikasi error TDLib/grammers baru, izin READ buat get_future_salts,
 * hitung signed protocolDcId media DC, validasi paket SNTP anti Kiss-o'-Death, dan decoding flag lengkap dcOption Layer 237.
 */

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.tl.TL_CONFIG
import vaultline.tl.TL_DC_OPTION
import vaultline.tl.TL_GET_FUTURE_SALTS
import vaultline.tl.TgDcConfig
import vaultline.tl.TlWriter

class ClientRound3AuditTest {
    @Test
    fun `rpc error classifier maps auth_key_invalid connection_not_inited and tdlib transient errors`() {
        assertEquals(RpcAction.SessionDead, RpcErrorClassifier.classify(401, "AUTH_KEY_INVALID"))
        assertEquals(RpcAction.SessionDead, RpcErrorClassifier.classify(401, "AUTH_KEY_PERM_EMPTY"))
        assertEquals(RpcAction.ConnectionNotInited, RpcErrorClassifier.classify(400, "CONNECTION_NOT_INITED"))
        assertEquals(RpcAction.ConnectionNotInited, RpcErrorClassifier.classify(400, "CONNECTION_LAYER_INVALID"))
        for (err in listOf(
            "WORKER_BUSY_TOO_LONG_RETRY",
            "RPC_CALL_FAIL",
            "RPC_MCGET_FAIL",
            "TIMEOUT",
            "INTERDC_CALL_ERROR",
            "INTERDC_CALL_RICH_ERROR",
            "MSG_WAIT_FAILED",
            "MSG_WAIT_TIMEOUT",
            "HISTORY_GET_FAILED",
            "PERSISTENT_TIMESTAMP_OUTDATED",
        )) {
            assertEquals("Expected RetryTransient for $err", RpcAction.RetryTransient, RpcErrorClassifier.classify(500, err))
        }
    }

    @Test
    fun `write gate classifies get_future_salts as READ`() {
        val body = TlWriter(8).apply {
            writeInt(TL_GET_FUTURE_SALTS)
            writeInt(64)
        }.toByteArray()
        assertEquals(MethodClass.READ, WriteGate.classify(body))
        assertTrue(WriteGate.isAllowed(body, readOnlyMode = true))
    }

    @Test
    fun `protocolDcId encodes prod test and negative media DCs`() {
        assertEquals(2, MtprotoDcConnection.computeProtocolDcId(2, useTestDc = false, isMediaDc = false))
        assertEquals(10_002, MtprotoDcConnection.computeProtocolDcId(2, useTestDc = true, isMediaDc = false))
        assertEquals(-2, MtprotoDcConnection.computeProtocolDcId(2, useTestDc = false, isMediaDc = true))
        assertEquals(-10_002, MtprotoDcConnection.computeProtocolDcId(2, useTestDc = true, isMediaDc = true))
    }

    @Test
    fun `sntp parser rejects kiss-of-death unsynced wrong mode and adjusts midpoint plus fraction`() {
        val baseSec = 1_750_000_000L
        val ntpSec = baseSec + 2_208_988_800L
        val valid = ByteArray(48).apply {
            this[0] = ((0 shl 6) or (3 shl 3) or 4).toByte() // LI=0, VN=3, Mode=4 (server)
            this[1] = 2 // stratum 2
            this[40] = (ntpSec ushr 24).toByte()
            this[41] = (ntpSec ushr 16).toByte()
            this[42] = (ntpSec ushr 8).toByte()
            this[43] = ntpSec.toByte()
            // 0x80000000 == 0.5s
            this[44] = 0x80.toByte()
        }
        val offset = SntpClock.parseOffsetMs(valid, 48, t1Ms = baseSec * 1000L, t4Ms = baseSec * 1000L + 200L)
        assertEquals(400L, offset) // server=base+500ms, midpoint=base+100ms

        val kod = valid.copyOf().apply { this[1] = 0 }
        assertNull(SntpClock.parseOffsetMs(kod, 48, baseSec * 1000L, baseSec * 1000L))
        val unsync = valid.copyOf().apply { this[0] = ((3 shl 6) or (3 shl 3) or 4).toByte() }
        assertNull(SntpClock.parseOffsetMs(unsync, 48, baseSec * 1000L, baseSec * 1000L))
        val clientMode = valid.copyOf().apply { this[0] = ((0 shl 6) or (3 shl 3) or 3).toByte() }
        assertNull(SntpClock.parseOffsetMs(clientMode, 48, baseSec * 1000L, baseSec * 1000L))
    }

    @Test
    fun `dc config decoder preserves tcpoOnly isStatic thisPortOnly and secret flags`() {
        val secret = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
        val flags = (1 shl 1) or (1 shl 2) or (1 shl 4) or (1 shl 5) or (1 shl 10)
        val configBytes = TlWriter(128).apply {
            writeInt(TL_CONFIG)
            writeInt(0) // flags
            writeInt(100) // date
            writeInt(200) // expires
            writeBool(false) // test_mode
            writeInt(2) // this_dc
            writeInt(0x1cb5c415) // vector
            writeInt(1)
            writeInt(TL_DC_OPTION)
            writeInt(flags)
            writeInt(4)
            writeString("149.154.167.92")
            writeInt(443)
            writeBytes(secret)
        }.toByteArray()
        val cfg = TgDcConfig.decode(configBytes)
        val opt = cfg.dcOptions.single()
        assertTrue(opt.mediaOnly)
        assertTrue(opt.tcpoOnly)
        assertTrue(opt.isStatic)
        assertTrue(opt.thisPortOnly)
        assertArrayEquals(secret, opt.secret)
    }
}
