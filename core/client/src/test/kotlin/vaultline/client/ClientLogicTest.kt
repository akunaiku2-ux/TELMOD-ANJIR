/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.client

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.model.EngineError
import vaultline.tl.TL_AUTH_SIGN_IN
import vaultline.tl.TL_HELP_GET_CONFIG
import vaultline.tl.TL_INIT_CONNECTION
import vaultline.tl.TL_INVOKE_WITH_LAYER
import vaultline.tl.TL_MESSAGES_SEND_MEDIA
import vaultline.tl.TlWriter

class ClientLogicTest {

    @Test
    fun classifierFloodAndMigrate() {
        assertEquals(RpcAction.FloodWait(17), RpcErrorClassifier.classify(420, "FLOOD_WAIT_17"))
        assertEquals(RpcAction.FloodWait(9), RpcErrorClassifier.classify(420, "FLOOD_PREMIUM_WAIT_9"))
        assertEquals(RpcAction.FloodWait(5, isSlowmode = true), RpcErrorClassifier.classify(420, "SLOWMODE_WAIT_5"))
        assertEquals(RpcAction.FloodWait(3), RpcErrorClassifier.classify(420, "  FLOOD_WAIT_3 "))
        assertEquals(RpcAction.MigrateDc(3, "FILE"), RpcErrorClassifier.classify(303, "FILE_MIGRATE_3"))
        assertEquals(RpcAction.MigrateDc(2, "PHONE"), RpcErrorClassifier.classify(303, "PHONE_MIGRATE_2"))
        assertEquals(RpcAction.MigrateDc(4, "USER"), RpcErrorClassifier.classify(303, "USER_MIGRATE_4"))
        assertEquals(RpcAction.MigrateDc(1, "NETWORK"), RpcErrorClassifier.classify(303, "NETWORK_MIGRATE_1"))
        assertEquals(RpcAction.MigrateDc(5, "STATS"), RpcErrorClassifier.classify(303, "STATS_MIGRATE_5"))
        assertEquals(RpcAction.RetryMissingPart(12), RpcErrorClassifier.classify(400, "FILE_PART_12_MISSING"))
    }

    @Test
    fun classifierSessionAndFileReference() {
        for (msg in listOf("AUTH_KEY_UNREGISTERED", "AUTH_KEY_INVALID", "AUTH_KEY_PERM_EMPTY", "SESSION_REVOKED", "SESSION_EXPIRED", "USER_DEACTIVATED")) {
            assertEquals(msg, RpcAction.SessionDead, RpcErrorClassifier.classify(401, msg))
        }
        assertEquals(RpcAction.AuthKeyDuplicated, RpcErrorClassifier.classify(401, "AUTH_KEY_DUPLICATED"))
        assertEquals(RpcAction.ConnectionNotInited, RpcErrorClassifier.classify(500, "CONNECTION_NOT_INITED"))
        assertEquals(RpcAction.ConnectionNotInited, RpcErrorClassifier.classify(500, "CONNECTION_LAYER_INVALID"))
        assertEquals(RpcAction.RefreshFileReference, RpcErrorClassifier.classify(400, "FILE_REFERENCE_EXPIRED"))
        assertEquals(RpcAction.RefreshFileReference, RpcErrorClassifier.classify(400, "FILE_REFERENCE_INVALID"))
        assertEquals(RpcAction.ResetUploadPart, RpcErrorClassifier.classify(400, "FILE_PARTS_INVALID"))
        assertEquals(RpcAction.BugInvalidRange, RpcErrorClassifier.classify(400, "OFFSET_INVALID"))
        assertEquals(RpcAction.ChannelPermissionOrResolve, RpcErrorClassifier.classify(403, "CHANNEL_PRIVATE"))
        assertEquals(RpcAction.WorkerWriteForbidden, RpcErrorClassifier.classify(403, "CHAT_ADMIN_REQUIRED"))
        assertEquals(RpcAction.PartMessageMissing, RpcErrorClassifier.classify(400, "MESSAGE_ID_INVALID"))
        assertEquals(RpcAction.PeerFlood, RpcErrorClassifier.classify(420, "PEER_FLOOD"))
        assertEquals(RpcAction.AccountFrozen, RpcErrorClassifier.classify(400, "FROZEN_METHOD_INVALID"))
        assertEquals(RpcAction.RetryTransient, RpcErrorClassifier.classify(500, "TIMEOUT"))
        assertEquals(RpcAction.RetryTransient, RpcErrorClassifier.classify(500, "RPC_CALL_FAIL"))
        assertEquals(RpcAction.RetryTransient, RpcErrorClassifier.classify(500, "WHATEVER"))
        val fatal = RpcErrorClassifier.classify(400, "SOMETHING_UNKNOWN")
        assertTrue(fatal is RpcAction.FatalUnhandled)
        assertEquals(400, (fatal as RpcAction.FatalUnhandled).code)
    }

    @Test
    fun floodWaitControllerClockBehavior() {
        var now = 1_000_000L
        val controller = FloodWaitController { now }
        assertEquals(0, controller.remainingSeconds("u:1", "upload", 2))
        controller.record("u:1", "upload", 2, 30)
        val rem = controller.remainingSeconds("u:1", "upload", 2)
        assertTrue("remaining=$rem harus 30 + jitter 1..4", rem in 31..34)
        // Kunci berbeda tidak terpengaruh.
        assertEquals(0, controller.remainingSeconds("u:1", "download", 2))
        assertEquals(0, controller.remainingSeconds("u:2", "upload", 2))
        // Record lebih pendek tidak memperpendek cooldown yang ada.
        controller.record("u:1", "upload", 2, 5)
        assertTrue(controller.remainingSeconds("u:1", "upload", 2) >= rem - 0)
        now += 40_000L
        assertEquals(0, controller.remainingSeconds("u:1", "upload", 2))
    }

    @Test
    fun floodWaitLongThrowsWithoutWaiting() {
        var now = 5_000_000L
        val controller = FloodWaitController { now }
        controller.record("bot:7", "messages", 4, 120)
        assertThrows(EngineError.FloodWait::class.java) {
            runBlocking { controller.awaitOrThrow("bot:7", "messages", 4) }
        }
        // Setelah cooldown lewat, awaitOrThrow langsung lolos.
        now += 200_000L
        runBlocking { controller.awaitOrThrow("bot:7", "messages", 4) }
    }

    private fun ctorBytes(vararg parts: ByteArray): ByteArray {
        val w = TlWriter(256)
        for (p in parts) w.writeRaw(p)
        return w.toByteArray()
    }

    private fun intBytes(ctor: Int): ByteArray {
        val w = TlWriter(8); w.writeInt(ctor); return w.toByteArray()
    }

    @Test
    fun writeGateClassificationMatrix() {
        assertEquals(MethodClass.READ, WriteGate.classify(intBytes(TL_HELP_GET_CONFIG)))
        assertEquals(MethodClass.WRITE, WriteGate.classify(intBytes(TL_MESSAGES_SEND_MEDIA)))
        assertEquals(MethodClass.AUTH, WriteGate.classify(intBytes(TL_AUTH_SIGN_IN)))
        assertEquals(MethodClass.WRITE, WriteGate.classify(intBytes(0x12345678)))
        assertEquals(MethodClass.WRITE, WriteGate.classify(byteArrayOf(1, 2)))

        assertTrue(WriteGate.isAllowed(intBytes(TL_HELP_GET_CONFIG), readOnlyMode = true))
        assertTrue(WriteGate.isAllowed(intBytes(TL_AUTH_SIGN_IN), readOnlyMode = true))
        assertFalse(WriteGate.isAllowed(intBytes(TL_MESSAGES_SEND_MEDIA), readOnlyMode = true))
        assertTrue(WriteGate.isAllowed(intBytes(TL_MESSAGES_SEND_MEDIA), readOnlyMode = false))
    }

    @Test
    fun writeGateUnwrapsInvokeWithLayerAndInitConnection() {
        val layerW = TlWriter(32); layerW.writeInt(TL_INVOKE_WITH_LAYER); layerW.writeInt(237)
        val wrapped = ctorBytes(layerW.toByteArray(), intBytes(TL_HELP_GET_CONFIG))
        assertEquals(MethodClass.READ, WriteGate.classify(wrapped))

        val initW = TlWriter(256)
        initW.writeInt(TL_INIT_CONNECTION)
        initW.writeInt(0)
        initW.writeInt(2040)
        repeat(6) { initW.writeString("x") }
        val wrappedInit = ctorBytes(layerW.toByteArray(), initW.toByteArray(), intBytes(TL_HELP_GET_CONFIG))
        assertEquals(MethodClass.READ, WriteGate.classify(wrappedInit))

        // flags bit0 (proxy) ter-set pada initConnection -> unwrap gagal -> fail-closed WRITE.
        val initProxyW = TlWriter(256)
        initProxyW.writeInt(TL_INIT_CONNECTION)
        initProxyW.writeInt(1)
        initProxyW.writeInt(2040)
        repeat(6) { initProxyW.writeString("x") }
        val wrappedProxy = ctorBytes(layerW.toByteArray(), initProxyW.toByteArray(), intBytes(TL_HELP_GET_CONFIG))
        assertEquals(MethodClass.WRITE, WriteGate.classify(wrappedProxy))
    }

    private fun sntpResponse(byte0: Int, stratum: Int, transmitSec: Long, transmitFrac: Long): ByteArray {
        val resp = ByteArray(48)
        resp[0] = byte0.toByte()
        resp[1] = stratum.toByte()
        for (i in 0..7) resp[40 + i] = ((transmitSec ushr (56 - 8 * i)) and 0xFF).toByte()
        val fracAndSec = (transmitSec shl 32) or transmitFrac
        for (i in 0..7) resp[40 + i] = ((fracAndSec ushr (56 - 8 * i)) and 0xFF).toByte()
        return resp
    }

    @Test
    fun sntpParseOffsetAndRejections() {
        val epochOffset = 2_208_988_800L
        // LI=0, VN=4, Mode=4 -> byte0 = (4 shl 3) or 4 = 36; fraksi 0.5 detik.
        val sec = epochOffset + 1_700_000_000L
        val resp = sntpResponse(byte0 = 36, stratum = 2, transmitSec = sec, transmitFrac = 0x80000000L)
        val offset = SntpClock.parseOffsetMs(resp, resp.size, t1Ms = 1_700_000_000_000L, t4Ms = 1_700_000_000_200L)
        assertEquals(400L, offset)

        // Kiss-o'-Death stratum 0.
        assertEquals(null, SntpClock.parseOffsetMs(sntpResponse(36, 0, sec, 0), 48, 0L, 0L))
        // LI=3 tidak tersinkron.
        assertEquals(null, SntpClock.parseOffsetMs(sntpResponse(0xE4, 2, sec, 0), 48, 0L, 0L))
        // Mode client (3) bukan server.
        assertEquals(null, SntpClock.parseOffsetMs(sntpResponse(35, 2, sec, 0), 48, 0L, 0L))
        // Paket pendek.
        assertEquals(null, SntpClock.parseOffsetMs(ByteArray(10), 10, 0L, 0L))
        // Timestamp sebelum epoch NTP.
        assertEquals(null, SntpClock.parseOffsetMs(sntpResponse(36, 2, 1000L, 0), 48, 0L, 0L))
    }

    @Test
    fun protocolDcIdAndBackoffShape() {
        assertEquals(2, MtprotoDcConnection.computeProtocolDcId(2, useTestDc = false, isMediaDc = false))
        assertEquals(10002, MtprotoDcConnection.computeProtocolDcId(2, useTestDc = true, isMediaDc = false))
        assertEquals(-2, MtprotoDcConnection.computeProtocolDcId(2, useTestDc = false, isMediaDc = true))
        assertEquals(-10005, MtprotoDcConnection.computeProtocolDcId(5, useTestDc = true, isMediaDc = true))
        assertEquals(3, MtprotoDcConnection.computeProtocolDcId(-3, useTestDc = false, isMediaDc = false))

        for (attempt in listOf(0, 1, 3)) {
            val ms = MtprotoDcConnection.computeBackoffMs(attempt)
            val base = 500L shl attempt
            assertTrue("attempt=$attempt ms=$ms", ms in (base * 4 / 5)..(base * 6 / 5 + 1))
        }
        val capped = MtprotoDcConnection.computeBackoffMs(30)
        assertTrue(capped in 20_000L..37_000L)
    }

    @Test
    fun proxyConfigToStringDoesNotLeakSecrets() {
        val cfg = ProxyConfig(
            kind = vaultline.model.ProxyKind.MTPROTO,
            host = "proxy.example.com", port = 443,
            password = "supersecretpassword",
            mtProxySecret = byteArrayOf(1, 2, 3, 4),
        )
        val s = cfg.toString()
        assertFalse(s.contains("supersecretpassword"))
        assertTrue(s.contains("proxy.example.com"))
    }
}
