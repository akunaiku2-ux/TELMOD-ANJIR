/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.client

/**
 * Aktor koneksi MTProto per DC + pool multi-DC yang ngurusin handshake DH, initConnection, rotasi future_salts,
 * auto-reset auth key pas dapet -404/AUTH_KEY_INVALID, backoff khusus transport -429/-444/-403, ping keepalive 60 detik, sama migrasi DC antar session.
 */

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ClosedSendChannelException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import vaultline.model.ConnectionState
import vaultline.model.EngineError
import vaultline.model.Redactor
import vaultline.mtproto.AuthKeyRecord
import vaultline.mtproto.Input
import vaultline.mtproto.MtprotoRsaPublicKey
import vaultline.mtproto.MtprotoSession
import vaultline.mtproto.ObfuscatedTransport
import vaultline.mtproto.OfficialTelegramKeys
import vaultline.mtproto.OutgoingRequest
import vaultline.mtproto.Output
import vaultline.mtproto.TransportFrame
import vaultline.tl.ApiFunctions
import vaultline.tl.InitConnection
import vaultline.tl.InvokeWithLayer
import vaultline.tl.MtPingDelayDisconnect
import vaultline.tl.TL_LAYER
import vaultline.tl.TgAuthExportedResult
import vaultline.tl.TgDcConfig
import vaultline.tl.TlFunction
import vaultline.tl.TlReader
import vaultline.tl.TlWriter
import java.io.IOException
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

interface SessionStore {
    suspend fun load(ownerKind: String, ownerId: Long, dcId: Int, isTestDc: Boolean = false): AuthKeyRecord?
    suspend fun save(ownerKind: String, ownerId: Long, dcId: Int, record: AuthKeyRecord, isTestDc: Boolean = false)
    suspend fun updateSalt(ownerKind: String, ownerId: Long, dcId: Int, salt: Long, isTestDc: Boolean = false)
    suspend fun updateTimeOffset(ownerKind: String, ownerId: Long, dcId: Int, timeOffsetMs: Long, isTestDc: Boolean = false) {}
    suspend fun delete(ownerKind: String, ownerId: Long, dcId: Int, isTestDc: Boolean = false) {}
}

interface TransportConnector {
    suspend fun connect(dc: DcEndpoint, proxy: ProxyConfig?): Socket
}

object DefaultTransportConnector : TransportConnector {
    override suspend fun connect(dc: DcEndpoint, proxy: ProxyConfig?): Socket =
        withContext(Dispatchers.IO) {
            SocketConnector.openConnected(dc.host, dc.port, proxy)
        }
}

class MtprotoRpcException(val code: Int, val rpcMessage: String) : Exception("RPC $code: $rpcMessage") {
    val action: RpcAction get() = RpcErrorClassifier.classify(code, rpcMessage)
}

data class MigratedResult<R>(
    val dcId: Int,
    val value: R,
)

data class MtprotoClientMetadata(
    val deviceModel: String = "Android",
    val systemVersion: String = "Android",
    val appVersion: String = "1.0.0",
    val systemLangCode: String = "en",
    val langCode: String = "en",
    val langPack: String = "",
) {
    fun normalized(): MtprotoClientMetadata = MtprotoClientMetadata(
        deviceModel = deviceModel.trim().ifEmpty { "Android" },
        systemVersion = systemVersion.trim().ifEmpty { "Android" },
        appVersion = appVersion.trim().ifEmpty { "1.0.0" },
        systemLangCode = systemLangCode.trim().ifEmpty { "en" },
        langCode = langCode.trim().ifEmpty { "en" },
        langPack = langPack.trim(),
    )
}

class MtprotoDcConnection(
    val dcEndpoint: DcEndpoint,
    val ownerKind: String,
    val ownerId: Long,
    private val apiIdProvider: () -> Int,
    private val useTestDc: Boolean,
    private val writeGateStateProvider: () -> ScopedWriteGateState,
    private val sessionStore: SessionStore,
    private val floodWait: FloodWaitController,
    private val proxyProvider: () -> ProxyConfig?,
    private val parentScope: CoroutineScope,
    private val connector: TransportConnector = DefaultTransportConnector,
    private val rsaKeys: List<MtprotoRsaPublicKey> =
        if (useTestDc) OfficialTelegramKeys.testKeys else OfficialTelegramKeys.productionKeys,
    private val clientMetadata: MtprotoClientMetadata = MtprotoClientMetadata(),
    private val onConfigReceived: (TgDcConfig) -> Unit = {},
    private val onUpdate: (ByteArray) -> Unit = {},
    private val onLog: (level: String, tag: String, message: String) -> Unit = { _, _, _ -> },
    private val initTimeoutMs: Long = INIT_TIMEOUT_MS,
    val isMediaDc: Boolean = false,
    val laneTag: String = "ctrl",
    private val sntpSeedProvider: (suspend () -> Long?)? = null,
) {
    private sealed interface ActorEvent {
        data class SessionInput(val gen: Int, val input: Input) : ActorEvent
        data class Outgoing(val request: OutgoingRequest) : ActorEvent
    }

    private val _state = MutableStateFlow(ConnectionState.DISCONNECTED)
    val state: StateFlow<ConnectionState> = _state.asStateFlow()

    @Volatile
    private var lastFailure: String? = null

    @Volatile
    private var initRpcFailure: MtprotoRpcException? = null
    private val initRpcFailureGen = AtomicInteger(0)

    private val failureCount = AtomicInteger(0)
    private val authKeyResetCount = AtomicInteger(0)
    private val transportBackoffFloorMs = AtomicLong(0L)
    private val connectionGen = AtomicInteger(0)
    private val requestIdGen = AtomicLong(1L)
    private val pendingRpcs = ConcurrentHashMap<Long, CompletableDeferred<ByteArray>>()
    private val actorInbox = Channel<ActorEvent>(capacity = ACTOR_CHANNEL_CAPACITY)

    @Volatile
    private var actorJob: Job? = null

    @Volatile
    private var readerJob: Job? = null

    @Volatile
    private var tickerJob: Job? = null

    @Volatile
    private var socket: Socket? = null

    /** Last application activity (invoke entry); ping/tick traffic does not count. */
    @Volatile
    var lastActivityMs: Long = System.currentTimeMillis()
        internal set

    internal fun hasPendingRequests(): Boolean = pendingRpcs.isNotEmpty()

    private val pendingPingSentAtMs = AtomicLong(0L)
    private val pendingPingId = AtomicLong(0L)

    @Volatile
    private var apiIdMissingWarned = false

    @Volatile
    private var sntpSeedQueried = false

    @Volatile
    private var sntpSeedOffsetMs: Long? = null

    @Volatile
    private var stopped = false

    fun start() {
        synchronized(this) {
            if (stopped || actorJob?.isActive == true) return
            actorJob = parentScope.launch(Dispatchers.IO) { runActor() }
        }
    }

    suspend fun stop() {
        stopped = true
        _state.value = ConnectionState.DRAINING
        tickerJob?.cancel()
        readerJob?.cancel()
        runCatching { socket?.close() }
        actorJob?.cancel()
        actorInbox.close()
        failAllPending(EngineError.NetworkUnavailable("Connection closed"))
        _state.value = ConnectionState.DISCONNECTED
    }

    suspend fun <R> invoke(
        function: TlFunction<R>,
        methodFamily: String = "rpc",
        timeoutMs: Long = 30_000L,
    ): R {
        lastActivityMs = System.currentTimeMillis()
        val writer = TlWriter(256)
        function.serialize(writer)
        val payload = writer.toByteArray()
        if (!ScopedWriteGate.isAllowed(writeGateStateProvider(), payload)) {
            throw EngineError.ReadOnly()
        }
        val ownerKey = "$ownerKind:$ownerId"
        floodWait.awaitOrThrow(ownerKey, methodFamily, dcEndpoint.id)
        if (_state.value != ConnectionState.READY) {
            start()
            awaitReady(timeoutMs.coerceAtMost(25_000L))
        }
        val reqId = requestIdGen.getAndIncrement()
        val deferred = CompletableDeferred<ByteArray>()
        pendingRpcs[reqId] = deferred
        try {
            actorInbox.send(ActorEvent.Outgoing(OutgoingRequest(reqId, payload, contentRelated = true)))
        } catch (e: ClosedSendChannelException) {
            pendingRpcs.remove(reqId)
            throw EngineError.NetworkUnavailable("Connection to DC${dcEndpoint.id} was closed")
        }
        return try {
            val raw = withTimeout(timeoutMs) { deferred.await() }
            function.responseDecoder.decode(TlReader(raw))
        } catch (e: CancellationException) {
            pendingRpcs.remove(reqId)
            actorInbox.trySend(
                ActorEvent.SessionInput(connectionGen.get(), Input.DropRequest(reqId)),
            )
            throw e
        } catch (e: MtprotoRpcException) {
            pendingRpcs.remove(reqId)
            when (val action = e.action) {
                is RpcAction.FloodWait -> {
                    floodWait.record(ownerKey, methodFamily, dcEndpoint.id, action.seconds)
                    throw EngineError.FloodWait(action.seconds)
                }
                RpcAction.AuthKeyDuplicated -> {
                    onLog(
                        "ERROR",
                        "MTProto",
                        "AUTH_KEY_DUPLICATED on DC${dcEndpoint.id} ($ownerKind:$ownerId, test=$useTestDc); deleting key and closing connection",
                    )
                    runCatching { sessionStore.delete(ownerKind, ownerId, dcEndpoint.id, useTestDc) }
                    runCatching { socket?.close() }
                    actorInbox.trySend(ActorEvent.SessionInput(connectionGen.get(), Input.TransportClosed))
                    throw e
                }
                RpcAction.SessionDead -> {
                    if (e.rpcMessage.trim() in setOf("AUTH_KEY_INVALID", "AUTH_KEY_PERM_EMPTY")) {
                        onLog(
                            "WARN",
                            "MTProto",
                            "${e.rpcMessage} on DC${dcEndpoint.id} ($ownerKind:$ownerId, test=$useTestDc); deleting key and reconnecting",
                        )
                        runCatching { sessionStore.delete(ownerKind, ownerId, dcEndpoint.id, useTestDc) }
                        runCatching { socket?.close() }
                        actorInbox.trySend(ActorEvent.SessionInput(connectionGen.get(), Input.TransportClosed))
                    }
                    throw e
                }
                RpcAction.ConnectionNotInited -> {
                    onLog(
                        "WARN",
                        "MTProto",
                        "${e.rpcMessage} on DC${dcEndpoint.id}; closing socket to re-run invokeWithLayer/initConnection",
                    )
                    runCatching { socket?.close() }
                    actorInbox.trySend(ActorEvent.SessionInput(connectionGen.get(), Input.TransportClosed))
                    throw e
                }
                else -> throw e
            }
        } finally {
            pendingRpcs.remove(reqId)
        }
    }

    private suspend fun awaitReady(timeoutMs: Long) {
        val startFailures = failureCount.get()
        val startInitErrGen = initRpcFailureGen.get()
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (stopped) throw EngineError.NetworkUnavailable("Connection to DC${dcEndpoint.id} was closed")
            if (initRpcFailureGen.get() != startInitErrGen) {
                initRpcFailure?.let { throw it }
            }
            if (_state.value == ConnectionState.READY) return
            val seenFailures = failureCount.get()
            if (seenFailures - startFailures >= FAST_FAIL_ATTEMPTS) {
                val detail = lastFailure?.let { ": $it" }.orEmpty()
                throw EngineError.NetworkUnavailable("Failed to connect to DC${dcEndpoint.id}$detail")
            }
            delay(40L)
        }
        if (initRpcFailureGen.get() != startInitErrGen) {
            initRpcFailure?.let { throw it }
        }
        val detail = lastFailure?.let { " ($it)" }.orEmpty()
        throw EngineError.NetworkUnavailable("Timed out connecting to DC${dcEndpoint.id}$detail")
    }

    private suspend fun runActor() {
        var reconnectAttempt = 0
        while (parentScope.isActive && !stopped) {
            val gen = connectionGen.incrementAndGet()
            var sock: Socket? = null
            var initRequestId: Long? = null
            var initStartedAtMs = 0L
            try {
                initRpcFailure = null
                _state.value = ConnectionState.CONNECTING
                val proxy = proxyProvider()
                onLog(
                    "INFO",
                    "MTProto",
                    "Connecting DC${dcEndpoint.id} (${dcEndpoint.host}:${dcEndpoint.port}, test=$useTestDc, proxy=${proxy?.kind ?: "direct"})",
                )
                sock = connector.connect(dcEndpoint, proxy)
                socket = sock

                val protocolDcId = computeProtocolDcId(dcEndpoint.id, useTestDc = useTestDc, isMediaDc = isMediaDc)
                val framing = ObfuscatedTransport(
                    dcId = protocolDcId,
                    paddedIntermediate = proxy?.mtProxySecret?.let { it.size == 17 && it[0] == 0xdd.toByte() } == true,
                    mtProxySecret = proxy?.mtProxySecret,
                )
                val initHeader = framing.createInitHeader()
                sock.getOutputStream().write(initHeader)
                sock.getOutputStream().flush()

                val existing = sessionStore.load(ownerKind, ownerId, dcEndpoint.id, useTestDc)
                val seedOffsetMs = if (existing == null) {
                    if (!sntpSeedQueried) {
                        sntpSeedQueried = true
                        sntpSeedOffsetMs = runCatching { sntpSeedProvider?.invoke() }.getOrNull()
                    }
                    sntpSeedOffsetMs ?: 0L
                } else {
                    0L
                }
                val proto = MtprotoSession(
                    dcId = protocolDcId,
                    rsaKeys = rsaKeys,
                    existingAuthKey = existing,
                    initialTimeOffsetMs = seedOffsetMs,
                )

                pendingPingSentAtMs.set(0L)
                pendingPingId.set(0L)
                apiIdMissingWarned = false
                readerJob = parentScope.launch(Dispatchers.IO) { readLoop(gen, sock, framing) }
                tickerJob = parentScope.launch(Dispatchers.IO) { tickLoop(gen, sock) }

                var handshakeDone = existing != null
                var transportClosed = false
                var fatalReason: String? = null

                val pendingInitOutputs = ArrayList<Output>()

                fun beginInitIfNeeded() {
                    if (initRequestId != null || _state.value == ConnectionState.READY) return
                    val apiId = apiIdProvider()
                    if (apiId <= 0) {
                        _state.value = ConnectionState.INITIALIZING
                        if (!apiIdMissingWarned) {
                            apiIdMissingWarned = true
                            onLog("WARN", "MTProto", "DC${dcEndpoint.id} apiId belum tersedia (<=0); initConnection ditunda sampai apiId valid")
                        }
                        return
                    }
                    apiIdMissingWarned = false
                    _state.value = ConnectionState.INITIALIZING
                    val reqId = requestIdGen.getAndIncrement()
                    initRequestId = reqId
                    initStartedAtMs = System.currentTimeMillis()
                    val wrapped = buildInitConnectionPayload(apiId)
                    val outputs = proto.handle(Input.Send(OutgoingRequest(reqId, wrapped, contentRelated = true)))
                    // Applied immediately below via suspending helper.
                    pendingInitOutputs.addAll(outputs)
                }

                if (!handshakeDone) {
                    _state.value = ConnectionState.HANDSHAKING
                    onLog("INFO", "MTProto", "Starting DH handshake with DC${dcEndpoint.id}")
                    applyOutputs(proto.startHandshake(), sock, framing) { output ->
                        when (output) {
                            is Output.AuthKeyCreated -> {
                                handshakeDone = true
                                authKeyResetCount.set(0)
                                sessionStore.save(ownerKind, ownerId, dcEndpoint.id, output.record, useTestDc)
                                onLog("INFO", "MTProto", "Auth key created for DC${dcEndpoint.id} (test=$useTestDc)")
                                beginInitIfNeeded()
                            }
                            is Output.Fatal -> {
                                fatalReason = output.error.detail
                                transportClosed = true
                            }
                            else -> Unit
                        }
                    }
                } else {
                    beginInitIfNeeded()
                }

                if (pendingInitOutputs.isNotEmpty()) {
                    val toFlush = pendingInitOutputs.toList()
                    pendingInitOutputs.clear()
                    applyOutputs(toFlush, sock, framing) { output ->
                        if (output is Output.Fatal) {
                            fatalReason = output.error.detail
                            transportClosed = true
                        }
                    }
                }

                // Single non-blocking actor loop: ALWAYS drains actorInbox so readLoop() never deadlocks
                // during DH handshake or initConnection!
                while (parentScope.isActive && !stopped && !transportClosed) {
                    val event = actorInbox.receive()
                    when (event) {
                        is ActorEvent.SessionInput -> {
                            if (event.gen != gen) continue
                            if (event.input is Input.TransportClosed) {
                                transportClosed = true
                                proto.handle(Input.TransportClosed)
                                break
                            }
                            if (event.input is Input.Tick && initRequestId != null &&
                                (event.input.nowMs - initStartedAtMs) >= initTimeoutMs
                            ) {
                                val msg = "initConnection timed out on DC${dcEndpoint.id} after ${initTimeoutMs / 1000}s"
                                onLog("ERROR", "MTProto", msg)
                                initRequestId = null
                                lastFailure = msg
                                failureCount.incrementAndGet()
                                fatalReason = msg
                                transportClosed = true
                                break
                            }
                            if (event.input is Input.Tick && handshakeDone && initRequestId == null &&
                                _state.value == ConnectionState.INITIALIZING
                            ) {
                                beginInitIfNeeded()
                            }
                            val outputs = proto.handle(event.input)
                            val saltRefreshOutputs = if (event.input is Input.Tick &&
                                _state.value == ConnectionState.READY &&
                                proto.needsFutureSalts()
                            ) {
                                proto.requestFutureSalts(num = 64, nowMs = event.input.nowMs)
                            } else {
                                emptyList()
                            }
                            applyOutputs(outputs + saltRefreshOutputs, sock, framing) { output ->
                                when (output) {
                                    is Output.AuthKeyCreated -> {
                                        handshakeDone = true
                                        authKeyResetCount.set(0)
                                        sessionStore.save(ownerKind, ownerId, dcEndpoint.id, output.record, useTestDc)
                                        onLog("INFO", "MTProto", "Auth key created for DC${dcEndpoint.id} (test=$useTestDc)")
                                        beginInitIfNeeded()
                                    }
                                    is Output.SaltChanged -> {
                                        sessionStore.updateSalt(ownerKind, ownerId, dcEndpoint.id, output.salt, useTestDc)
                                    }
                                    is Output.TimeOffsetChanged -> {
                                        sessionStore.updateTimeOffset(ownerKind, ownerId, dcEndpoint.id, output.timeOffsetMs, useTestDc)
                                        onLog("INFO", "MTProto", "Clock offset recalibrated for DC${dcEndpoint.id}: ${output.timeOffsetMs}ms")
                                    }
                                    is Output.BadMsgNotification -> {
                                        onLog(
                                            "WARN",
                                            "MTProto",
                                            "DC${dcEndpoint.id} bad_msg_notification code=${output.errorCode} badMsgId=${output.badMsgId} retrying=${output.retrying}",
                                        )
                                    }
                                    is Output.Response -> {
                                        if (output.requestId == initRequestId) {
                                            initRequestId = null
                                            initRpcFailure = null
                                            _state.value = ConnectionState.READY
                                            reconnectAttempt = 0
                                            lastFailure = null
                                            runCatching { TgDcConfig.decode(output.body) }.onSuccess { cfg ->
                                                if (cfg.testMode != useTestDc) {
                                                    onLog(
                                                        "WARN",
                                                        "MTProto",
                                                        "DC${dcEndpoint.id} env mismatch: expected testMode=$useTestDc but server reported testMode=${cfg.testMode}",
                                                    )
                                                }
                                                onConfigReceived(cfg)
                                                onLog(
                                                    "INFO",
                                                    "MTProto",
                                                    "DC${dcEndpoint.id} initialized and READY (TL_LAYER=$TL_LAYER, thisDc=${cfg.thisDc}, testMode=${cfg.testMode})",
                                                )
                                            }.onFailure {
                                                onLog("INFO", "MTProto", "DC${dcEndpoint.id} initialized and READY (TL_LAYER=$TL_LAYER)")
                                            }
                                        } else {
                                            pendingRpcs.remove(output.requestId)?.complete(output.body)
                                        }
                                    }
                                    is Output.RpcFailure -> {
                                        if (output.requestId == initRequestId) {
                                            val safeMsg = Redactor.redact(output.message)
                                            onLog(
                                                "ERROR",
                                                "MTProto",
                                                "initConnection RPC error on DC${dcEndpoint.id}: ${output.code} $safeMsg",
                                            )
                                            initRequestId = null
                                            lastFailure = "initConnection RPC ${output.code}: $safeMsg"
                                            initRpcFailure = MtprotoRpcException(output.code, output.message)
                                            initRpcFailureGen.incrementAndGet()
                                            failureCount.incrementAndGet()
                                            transportClosed = true
                                        } else {
                                            pendingRpcs.remove(output.requestId)
                                                ?.completeExceptionally(MtprotoRpcException(output.code, output.message))
                                        }
                                    }
                                    is Output.PongReceived -> {
                                        val pending = pendingPingId.get()
                                        if (pending != 0L && output.pingId == pending) {
                                            pendingPingSentAtMs.set(0L)
                                            pendingPingId.set(0L)
                                        }
                                    }
                                    is Output.Update -> {
                                        runCatching { onUpdate(output.body) }.onFailure { err ->
                                            onLog("WARN", "MTProto", "Update listener error: ${Redactor.redact(err.message ?: err::class.simpleName.orEmpty())}")
                                        }
                                    }
                                    is Output.Fatal -> {
                                        fatalReason = output.error.detail
                                        transportClosed = true
                                    }
                                    is Output.Write -> Unit
                                }
                            }
                            if (pendingInitOutputs.isNotEmpty()) {
                                val toFlush = pendingInitOutputs.toList()
                                pendingInitOutputs.clear()
                                applyOutputs(toFlush, sock, framing) { output ->
                                    if (output is Output.Fatal) {
                                        fatalReason = output.error.detail
                                        transportClosed = true
                                    }
                                }
                            }
                        }
                        is ActorEvent.Outgoing -> {
                            if (_state.value != ConnectionState.READY) {
                                pendingRpcs.remove(event.request.requestId)?.completeExceptionally(
                                    EngineError.NetworkUnavailable("DC${dcEndpoint.id} not ready"),
                                )
                                continue
                            }
                            val outputs = proto.handle(Input.Send(event.request))
                            applyOutputs(outputs, sock, framing) { output ->
                                when (output) {
                                    is Output.RpcFailure -> pendingRpcs.remove(output.requestId)
                                        ?.completeExceptionally(MtprotoRpcException(output.code, output.message))
                                    is Output.Fatal -> {
                                        fatalReason = output.error.detail
                                        transportClosed = true
                                    }
                                    else -> Unit
                                }
                            }
                        }
                    }
                }

                val currentFatal = fatalReason
                if (currentFatal != null) {
                    val safe = Redactor.redact(currentFatal)
                    lastFailure = safe
                    failureCount.incrementAndGet()
                    onLog("ERROR", "MTProto", "DC${dcEndpoint.id} protocol error: $safe")
                    failAllPending(EngineError.NetworkUnavailable(safe))
                } else if (transportClosed && !stopped) {
                    val reason = lastFailure ?: "Transport closed by DC${dcEndpoint.id}"
                    onLog("WARN", "MTProto", "DC${dcEndpoint.id} disconnected: $reason")
                    failAllPending(EngineError.NetworkUnavailable(reason))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val safe = Redactor.redact(e.message ?: e::class.simpleName ?: "Connection error")
                lastFailure = safe
                failureCount.incrementAndGet()
                onLog("ERROR", "MTProto", "DC${dcEndpoint.id} connect/loop failed: $safe")
                failAllPending(EngineError.NetworkUnavailable(safe, e))
            } finally {
                tickerJob?.cancel()
                readerJob?.cancel()
                runCatching { sock?.close() }
                if (socket === sock) socket = null
                if (!stopped) _state.value = ConnectionState.DISCONNECTED
            }
            if (!parentScope.isActive || stopped) break
            val floorMs = transportBackoffFloorMs.getAndSet(0L)
            val backoffMs = maxOf(computeBackoffMs(reconnectAttempt++), floorMs)
            delay(backoffMs)
        }
    }

    private fun buildInitConnectionPayload(apiId: Int): ByteArray {
        val meta = clientMetadata.normalized()
        val wrapped = InvokeWithLayer(
            layer = TL_LAYER,
            query = InitConnection(
                apiId = apiId,
                deviceModel = meta.deviceModel,
                systemVersion = meta.systemVersion,
                appVersion = meta.appVersion,
                systemLangCode = meta.systemLangCode,
                langPack = meta.langPack,
                langCode = meta.langCode,
                query = ApiFunctions.helpGetConfig(),
            ),
        )
        val w = TlWriter(256)
        wrapped.serialize(w)
        return w.toByteArray()
    }

    private suspend fun readLoop(gen: Int, sock: Socket, framing: ObfuscatedTransport) {
        val input = sock.getInputStream()
        val buf = ByteArray(16 * 1024)
        try {
            while (parentScope.isActive && !stopped) {
                val n = input.read(buf)
                if (n < 0) break
                val frames = framing.feed(buf.copyOf(n))
                for (frame in frames) {
                    when (frame) {
                        is TransportFrame.Payload -> {
                            try {
                                actorInbox.send(ActorEvent.SessionInput(gen, Input.Bytes(frame.bytes)))
                            } catch (e: ClosedSendChannelException) {
                                return
                            }
                        }
                        is TransportFrame.TransportError -> {
                            val msg = "Telegram transport error ${frame.code}"
                            lastFailure = msg
                            failureCount.incrementAndGet()
                            onLog("ERROR", "MTProto", "DC${dcEndpoint.id} $msg")
                            when (frame.code) {
                                -404 -> if (authKeyResetCount.compareAndSet(0, 1)) {
                                    onLog("WARN", "MTProto", "Clearing rejected auth key (-404) for $ownerKind:$ownerId DC${dcEndpoint.id} (test=$useTestDc)")
                                    runCatching { sessionStore.delete(ownerKind, ownerId, dcEndpoint.id, useTestDc) }
                                }
                                -429 -> {
                                    transportBackoffFloorMs.set(5_000L)
                                    onLog("WARN", "MTProto", "Transport flood (-429) on DC${dcEndpoint.id}; backing off >=5s")
                                }
                                -444 -> {
                                    transportBackoffFloorMs.set(10_000L)
                                    onLog("ERROR", "MTProto", "Invalid DC (-444) reported by DC${dcEndpoint.id}; backing off >=10s")
                                }
                                -403 -> {
                                    transportBackoffFloorMs.set(10_000L)
                                    onLog("ERROR", "MTProto", "Transport forbidden (-403) on DC${dcEndpoint.id}; check proxy/secret; backing off >=10s")
                                }
                            }
                            actorInbox.trySend(ActorEvent.SessionInput(gen, Input.TransportClosed))
                            return
                        }
                    }
                }
            }
        } catch (e: IOException) {
            if (!stopped && connectionGen.get() == gen) {
                val safe = Redactor.redact(e.message ?: "Socket read error")
                lastFailure = safe
                onLog("WARN", "MTProto", "DC${dcEndpoint.id} read ended: $safe")
            }
        } catch (e: Exception) {
            if (!stopped && connectionGen.get() == gen) {
                val safe = Redactor.redact(e.message ?: e::class.simpleName ?: "Framing error")
                lastFailure = safe
                failureCount.incrementAndGet()
                onLog("ERROR", "MTProto", "DC${dcEndpoint.id} framing failed: $safe")
            }
        } finally {
            actorInbox.trySend(ActorEvent.SessionInput(gen, Input.TransportClosed))
        }
    }

    private suspend fun tickLoop(gen: Int, sock: Socket) {
        var lastPing = System.currentTimeMillis()
        while (parentScope.isActive && !stopped && connectionGen.get() == gen) {
            delay(1_000L)
            val now = System.currentTimeMillis()
            actorInbox.trySend(ActorEvent.SessionInput(gen, Input.Tick(now)))
            if (_state.value != ConnectionState.READY) {
                pendingPingSentAtMs.set(0L)
                pendingPingId.set(0L)
                continue
            }
            val pingSentAt = pendingPingSentAtMs.get()
            if (pingSentAt > 0L) {
                // Liveness hanya dikonfirmasi pong dengan ping_id cocok
                // (Output.PongReceived di actor loop), bukan frame server apa pun.
                if (now - pingSentAt >= PING_TIMEOUT_MS) {
                    pendingPingSentAtMs.set(0L)
                    pendingPingId.set(0L)
                    lastFailure = "Ping timeout after ${PING_TIMEOUT_MS / 1000}s"
                    onLog("WARN", "MTProto", "DC${dcEndpoint.id} ping timeout (>=${PING_TIMEOUT_MS / 1000}s without server response); reconnecting")
                    runCatching { sock.close() }
                    actorInbox.trySend(ActorEvent.SessionInput(gen, Input.TransportClosed))
                    return
                }
            } else if (now - lastPing >= PING_INTERVAL_MS) {
                val pingId = Random.nextLong()
                val ping = TlWriter(16).apply {
                    MtPingDelayDisconnect(pingId, 75).serialize(this)
                }.toByteArray()
                val queued = actorInbox.trySend(
                    ActorEvent.Outgoing(OutgoingRequest(requestIdGen.getAndIncrement(), ping, contentRelated = false)),
                )
                if (queued.isSuccess) {
                    // L-6: lastPing hanya maju bila ping benar-benar masuk antrian.
                    lastPing = now
                    pendingPingId.set(pingId)
                    pendingPingSentAtMs.set(now)
                }
            }
        }
    }

    private suspend fun applyOutputs(
        outputs: List<Output>,
        sock: Socket,
        framing: ObfuscatedTransport,
        onEvent: suspend (Output) -> Unit,
    ) {
        val out = sock.getOutputStream()
        for (item in outputs) {
            if (item is Output.Write) {
                val wire = framing.encodeFrame(item.data)
                out.write(wire)
                out.flush()
            } else {
                onEvent(item)
            }
        }
    }

    private fun failAllPending(error: Throwable) {
        val iter = pendingRpcs.entries.iterator()
        while (iter.hasNext()) {
            val e = iter.next()
            e.value.completeExceptionally(error)
            iter.remove()
        }
    }

    companion object {
        private const val ACTOR_CHANNEL_CAPACITY = 128
        private const val INIT_TIMEOUT_MS = 10_000L
        private const val PING_INTERVAL_MS = 60_000L
        private const val PING_TIMEOUT_MS = 15_000L
        private const val FAST_FAIL_ATTEMPTS = 2

        fun computeProtocolDcId(dcId: Int, useTestDc: Boolean, isMediaDc: Boolean): Int {
            val abs = kotlin.math.abs(dcId)
            val envId = if (useTestDc) abs + 10_000 else abs
            return if (isMediaDc) -envId else envId
        }

        fun computeBackoffMs(attempt: Int): Long {
            val base = 500L shl attempt.coerceAtMost(6)
            val capped = base.coerceAtMost(30_000L)
            val jitter = (capped * Random.nextLong(-20, 21)) / 100L
            return (capped + jitter).coerceAtLeast(250L)
        }
    }
}

class MtprotoClientPool(
    private val apiIdProvider: () -> Int,
    private val useTestDcProvider: () -> Boolean,
    private val writeGateStateProvider: () -> ScopedWriteGateState,
    private val sessionStore: SessionStore,
    private val proxyProvider: () -> ProxyConfig?,
    private val scope: CoroutineScope,
    private val connector: TransportConnector = DefaultTransportConnector,
    val floodWait: FloodWaitController = FloodWaitController(),
    private val rsaKeysProvider: () -> List<MtprotoRsaPublicKey> = {
        if (useTestDcProvider()) OfficialTelegramKeys.testKeys else OfficialTelegramKeys.productionKeys
    },
    private val clientMetadata: MtprotoClientMetadata = MtprotoClientMetadata(),
    private val onUpdate: (ByteArray) -> Unit = {},
    private val onLog: (level: String, tag: String, message: String) -> Unit = { _, _, _ -> },
    private val sntpSeedProvider: (suspend () -> Long?)? = null,
) {
    private val connections = ConcurrentHashMap<String, MtprotoDcConnection>()
    private val learnedProdDcs = ConcurrentHashMap<Int, DcEndpoint>()
    private val learnedTestDcs = ConcurrentHashMap<Int, DcEndpoint>()
    private val learnedProdMediaDcs = ConcurrentHashMap<Int, DcEndpoint>()
    private val learnedTestMediaDcs = ConcurrentHashMap<Int, DcEndpoint>()
    private val learnedProdCdnDcs = ConcurrentHashMap<Int, DcEndpoint>()
    private val learnedTestCdnDcs = ConcurrentHashMap<Int, DcEndpoint>()

    companion object {
        /** Non-ctrl lanes idle longer than this are closed by the pool reaper (BAB 9.1). */
        const val LANE_IDLE_CLOSE_MS: Long = 120_000L
        const val LANE_REAP_INTERVAL_MS: Long = 30_000L

        fun isIdleExpired(lastActivityMs: Long, nowMs: Long, idleLimitMs: Long = LANE_IDLE_CLOSE_MS): Boolean =
            nowMs - lastActivityMs >= idleLimitMs
    }

    init {
        scope.launch {
            while (isActive) {
                delay(LANE_REAP_INTERVAL_MS)
                reapIdleConnections()
            }
        }
    }

    internal fun reapIdleConnections(nowMs: Long = System.currentTimeMillis()) {
        for ((key, conn) in connections) {
            if (conn.laneTag == "ctrl") continue
            if (conn.hasPendingRequests()) continue
            if (isIdleExpired(conn.lastActivityMs, nowMs)) {
                if (connections.remove(key, conn)) {
                    onLog("INFO", "MTProto", "Closing idle ${conn.laneTag} lane to DC${conn.dcEndpoint.id}")
                    scope.launch { runCatching { conn.stop() } }
                }
            }
        }
    }

    fun endpointFor(dcId: Int): DcEndpoint {
        val isTest = useTestDcProvider()
        val learned = if (isTest) learnedTestDcs else learnedProdDcs
        learned[dcId]?.let { return it }
        val list = if (isTest) BuiltInDcs.test else BuiltInDcs.production
        return list.firstOrNull { it.id == dcId } ?: list.first()
    }

    fun mediaEndpointFor(dcId: Int): DcEndpoint? {
        val isTest = useTestDcProvider()
        val learnedMedia = if (isTest) learnedTestMediaDcs else learnedProdMediaDcs
        return learnedMedia[dcId]
    }

    /** Learned CDN endpoint (dcOption cdn=true) for [dcId], or null when never learned. */
    fun cdnEndpointFor(dcId: Int): DcEndpoint? {
        val learnedCdn = if (useTestDcProvider()) learnedTestCdnDcs else learnedProdCdnDcs
        return learnedCdn[dcId]
    }

    internal fun updateLearnedEndpoints(cfg: TgDcConfig) {
        val target = if (cfg.testMode) learnedTestDcs else learnedProdDcs
        val mediaTarget = if (cfg.testMode) learnedTestMediaDcs else learnedProdMediaDcs
        val cdnTarget = if (cfg.testMode) learnedTestCdnDcs else learnedProdCdnDcs
        for (opt in cfg.dcOptions) {
            if (opt.id !in 1..5 || opt.port !in 1..65535 || opt.ipAddress.isBlank()) continue
            val ep = DcEndpoint(opt.id, opt.ipAddress, opt.port)
            when {
                opt.cdn -> {
                    // Stage 4 (M-4): CDN endpoints are learned separately (cdn=true options).
                    if (opt.isStatic) cdnTarget[opt.id] = ep else cdnTarget.putIfAbsent(opt.id, ep)
                }
                !opt.ipv6 && !opt.tcpoOnly -> {
                    val dest = if (opt.mediaOnly) mediaTarget else target
                    if (opt.isStatic) dest[opt.id] = ep else dest.putIfAbsent(opt.id, ep)
                }
            }
        }
    }

    fun connection(
        ownerKind: String,
        ownerId: Long,
        dcId: Int,
        lane: String = "ctrl",
        cdn: Boolean = false,
        media: Boolean = false,
    ): MtprotoDcConnection {
        val isTest = useTestDcProvider()
        // Stage 6 (M-6): media connections use the learned mediaOnly endpoint (when
        // present) and carry isMediaDc=true so the obfuscated header uses the negative
        // protocol dc id. Without a learned media endpoint, fall back to the regular
        // endpoint and identity.
        val mediaEndpoint = if (media && !cdn) mediaEndpointFor(dcId) else null
        val useMedia = mediaEndpoint != null
        val kindSuffix = when {
            cdn -> ":cdn"
            useMedia -> ":media"
            else -> ""
        }
        val key = "$ownerKind:$ownerId:$dcId:$lane:${if (isTest) "test" else "prod"}$kindSuffix"
        return connections.computeIfAbsent(key) {
            MtprotoDcConnection(
                dcEndpoint = when {
                    cdn -> cdnEndpointFor(dcId) ?: endpointFor(dcId)
                    useMedia -> mediaEndpoint!!
                    else -> endpointFor(dcId)
                },
                ownerKind = ownerKind,
                ownerId = ownerId,
                apiIdProvider = apiIdProvider,
                useTestDc = isTest,
                writeGateStateProvider = writeGateStateProvider,
                sessionStore = sessionStore,
                floodWait = floodWait,
                proxyProvider = proxyProvider,
                parentScope = scope,
                connector = connector,
                rsaKeys = rsaKeysProvider(),
                clientMetadata = clientMetadata,
                onConfigReceived = { cfg -> updateLearnedEndpoints(cfg) },
                onUpdate = onUpdate,
                onLog = onLog,
                isMediaDc = useMedia,
                laneTag = lane,
                sntpSeedProvider = sntpSeedProvider,
            )
        }
    }

    suspend fun <R> invokeWithMigration(
        ownerKind: String,
        ownerId: Long,
        homeDc: Int,
        function: TlFunction<R>,
        methodFamily: String = "rpc",
        lane: String = "ctrl",
        allowExportAuth: Boolean = true,
        authHomeDc: Int? = null,
        mediaDc: Boolean = false,
    ): R = invokeWithMigrationDetailed(
        ownerKind = ownerKind,
        ownerId = ownerId,
        homeDc = homeDc,
        function = function,
        methodFamily = methodFamily,
        lane = lane,
        allowExportAuth = allowExportAuth,
        authHomeDc = authHomeDc,
        mediaDc = mediaDc,
    ).value

    suspend fun <R> invokeWithMigrationDetailed(
        ownerKind: String,
        ownerId: Long,
        homeDc: Int,
        function: TlFunction<R>,
        methodFamily: String = "rpc",
        lane: String = "ctrl",
        allowExportAuth: Boolean = true,
        maxHops: Int = 3,
        authHomeDc: Int? = null,
        mediaDc: Boolean = false,
    ): MigratedResult<R> {
        var currentDc = homeDc
        val importedDcs = HashSet<Int>()
        val exportableMigrateKinds = setOf("FILE", "USER", "STATS")
        repeat(maxHops + 1) { hop ->
            try {
                val res = connection(ownerKind, ownerId, currentDc, lane, media = mediaDc).invoke(function, methodFamily)
                return MigratedResult(dcId = currentDc, value = res)
            } catch (e: MtprotoRpcException) {
                val action = e.action
                when {
                    action is RpcAction.MigrateDc && action.dcId != currentDc && hop < maxHops -> {
                        val targetDc = action.dcId
                        onLog("INFO", "MTProto", "Migrating $methodFamily (${action.kind}_MIGRATE) from DC$currentDc to DC$targetDc")
                        val sourceDc = authHomeDc ?: currentDc
                        if (allowExportAuth &&
                            ownerKind == "user" &&
                            ownerId != 0L &&
                            action.kind in exportableMigrateKinds &&
                            sourceDc != targetDc &&
                            importedDcs.add(targetDc)
                        ) {
                            val exportedRaw = connection("user", ownerId, sourceDc, "ctrl")
                                .invoke(ApiFunctions.authExportAuthorization(targetDc), "auth")
                            val exported = TgAuthExportedResult.decode(exportedRaw)
                            connection("user", ownerId, targetDc, "ctrl")
                                .invoke(ApiFunctions.authImportAuthorization(exported.id, exported.bytes), "auth")
                        }
                        currentDc = targetDc
                    }
                    action is RpcAction.SessionDead &&
                        e.rpcMessage.equals("AUTH_KEY_UNREGISTERED", ignoreCase = true) &&
                        allowExportAuth &&
                        ownerKind == "user" &&
                        ownerId != 0L &&
                        authHomeDc != null &&
                        authHomeDc != currentDc &&
                        hop < maxHops &&
                        importedDcs.add(currentDc) -> {
                        onLog("INFO", "MTProto", "Exporting auth from DC$authHomeDc to DC$currentDc after AUTH_KEY_UNREGISTERED")
                        val exportedRaw = connection("user", ownerId, authHomeDc, "ctrl")
                            .invoke(ApiFunctions.authExportAuthorization(currentDc), "auth")
                        val exported = TgAuthExportedResult.decode(exportedRaw)
                        connection("user", ownerId, currentDc, "ctrl")
                            .invoke(ApiFunctions.authImportAuthorization(exported.id, exported.bytes), "auth")
                    }
                    else -> throw e
                }
            }
        }
        error("Unreachable migration state")
    }

    suspend fun stopAllForOwner(ownerKind: String, ownerId: Long) {
        val prefix = "$ownerKind:$ownerId:"
        val matching = connections.entries.filter { it.key.startsWith(prefix) }
        for ((k, conn) in matching) {
            connections.remove(k)
            runCatching { conn.stop() }
        }
    }

    suspend fun resetConnections() {
        val snapshot = connections.values.toList()
        connections.clear()
        for (conn in snapshot) {
            runCatching { conn.stop() }
        }
    }

    suspend fun shutdown() {
        resetConnections()
    }
}
