/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.client

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.ClosedSendChannelException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import vaultline.model.ConnectionState
import vaultline.model.EngineError
import vaultline.mtproto.AuthKeyRecord
import vaultline.tl.TlDecoder
import vaultline.tl.TlFunction
import vaultline.tl.TlWriter
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

/**
 * Stage 8 (L-4, L-7): apiId<=0 must not fake READY without initConnection, and
 * invoke() after stop() must surface EngineError.NetworkUnavailable instead of
 * a raw ClosedSendChannelException from the closed actor inbox.
 */
class Stage8ClientTest {

    private class MemorySessionStore(var record: AuthKeyRecord?) : SessionStore {
        override suspend fun load(ownerKind: String, ownerId: Long, dcId: Int, isTestDc: Boolean): AuthKeyRecord? = record
        override suspend fun save(ownerKind: String, ownerId: Long, dcId: Int, record: AuthKeyRecord, isTestDc: Boolean) {
            this.record = record
        }
        override suspend fun updateSalt(ownerKind: String, ownerId: Long, dcId: Int, salt: Long, isTestDc: Boolean) = Unit
    }

    private class LoopbackConnector(private val port: Int) : TransportConnector {
        override suspend fun connect(dc: DcEndpoint, proxy: ProxyConfig?): Socket = Socket("127.0.0.1", port)
    }

    private fun newConnection(
        port: Int,
        apiId: Int,
        store: MemorySessionStore,
        scope: CoroutineScope,
    ): MtprotoDcConnection = MtprotoDcConnection(
        dcEndpoint = DcEndpoint(2, "127.0.0.1", port),
        ownerKind = "user",
        ownerId = 1L,
        apiIdProvider = { apiId },
        useTestDc = false,
        writeGateStateProvider = { ScopedWriteGateState(driveLocked = false) },
        sessionStore = store,
        floodWait = FloodWaitController(),
        proxyProvider = { null },
        parentScope = scope,
        connector = LoopbackConnector(port),
    )

    @Test
    fun apiIdMissingDoesNotFakeReady() = runBlocking {
        val server = ServerSocket(0)
        val holder = arrayOfNulls<Socket>(1)
        val t = thread(isDaemon = true) {
            runCatching { holder[0] = server.accept() }
            runCatching { Thread.sleep(30_000) }
        }
        val record = AuthKeyRecord(ByteArray(256) { 7 }, ByteArray(8) { 3 }, 1L, 0L)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val conn = newConnection(server.localPort, apiId = 0, MemorySessionStore(record), scope)
        try {
            conn.start()
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline && conn.state.value != ConnectionState.INITIALIZING) {
                delay(50)
            }
            delay(400)
            assertEquals(ConnectionState.INITIALIZING, conn.state.value)
        } finally {
            conn.stop()
            runCatching { holder[0]?.close() }
            runCatching { server.close() }
            t.isInterrupted
        }
    }

    @Test
    fun invokeAfterStopThrowsNetworkUnavailableNotChannelClosed() = runBlocking {
        val server = ServerSocket(0)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val conn = newConnection(server.localPort, apiId = 0, MemorySessionStore(null), scope)
        try {
            conn.stop()
            val fn = object : TlFunction<Unit> {
                override val constructorId: Int = 0x11111111
                override val responseDecoder: TlDecoder<Unit> = TlDecoder { }
                override fun serialize(writer: TlWriter) {
                    writer.writeInt(constructorId)
                }
            }
            try {
                conn.invoke(fn, timeoutMs = 2_000)
                fail("invoke after stop must throw")
            } catch (e: EngineError.NetworkUnavailable) {
                // Expected contract: typed engine error, not a raw channel exception.
            } catch (e: ClosedSendChannelException) {
                fail("ClosedSendChannelException leaked from invoke()")
            }
        } finally {
            runCatching { server.close() }
        }
    }
}
