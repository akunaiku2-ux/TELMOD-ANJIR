/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.chat

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.Mutex
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.sync.withLock
import vaultline.tl.ApiFunctions
import vaultline.tl.ChatTlDecoder
import vaultline.tl.ChatTlFunctions
import vaultline.tl.ChatUpdate
import vaultline.tl.InputPeer
import vaultline.tl.TgPeerKind
import vaultline.tl.TlReader
import vaultline.tl.TlUpdatesState

data class ChatDialogSnapshot(
    val dialog: ChatDialogRow,
    val peer: ChatStore.PeerRow?,
)

/** Langkah sinkron terakhir — dipakai UI (status jujur) + lembar diagnostik. */
enum class ChatSyncStep {
    IDLE, GET_STATE, GET_DIFFERENCE, GET_DIALOGS, GET_FILTERS, DONE, ERROR, OFFLINE, FLOOD_WAIT,
}

/** Snapshot diagnostik bebas rahasia buat lembar diagnostik di UI. */
data class ChatDiagnostics(
    val accountId: String? = null,
    val online: Boolean = false,
    val syncing: Boolean = false,
    val syncStep: ChatSyncStep = ChatSyncStep.IDLE,
    val lastError: String? = null,
    val dialogCount: Int = 0,
    val messageCount: Int = 0,
    val totalUnread: Int = 0,
    val floodWaitSeconds: Int = 0,
    val lastSyncMs: Long = 0L,
    val lastAttemptMs: Long = 0L,
)

data class ChatSyncState(
    val accountId: String? = null,
    val signedIn: Boolean = false,
    val online: Boolean = true,
    val syncing: Boolean = false,
    val lastSyncMs: Long = 0L,
    val floodWaitSeconds: Int = 0,
    val lastError: String? = null,
    val totalUnread: Int = 0,
    val hasLocalData: Boolean = false,
    val revision: Long = 0L,
    val syncStep: ChatSyncStep = ChatSyncStep.IDLE,
    val lastAttemptMs: Long = 0L,
)

class ChatSyncException(message: String) : Exception(message)

/**
 * Mesin sinkron offline-first Stage 2.
 *
 * Kontrak urutan:
 * - state lokal hanya maju dalam transaksi yang sama dengan penerapan update;
 * - update duplikat/stale dibuang, celah di-buffer lalu ditutup dengan
 *   `updates.getDifference` (atau `getChannelDifference` per channel);
 * - `differenceSlice` di-loop sampai terminal, `differenceTooLong` me-resync
 *   dari `updates.getState` tanpa menghapus Favorit lokal/rule Auto-Save;
 * - FLOOD_WAIT menghormati detik persis dari server dan tidak pernah
 *   memutar ulang RPC.
 */
class ChatSyncEngine(
    private val store: ChatStore,
    private val bridge: ChatBridge,
    private val accountIdProvider: () -> String?,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val gapDelayMs: Long = 500L,
    private val rpcTimeoutMs: Long = 45_000L,
    private val autoSaveHook: (suspend (String) -> Unit)? = null,
) {
    private val operationMutex = Mutex()
    private val incoming = Channel<ByteArray>(Channel.BUFFERED)
    private val bufferedLock = Any()
    private val bufferedUserUpdates = ArrayList<ChatUpdate>()
    private val bufferedChannelUpdates = HashMap<Long, ArrayList<ChatUpdate>>()
    private val gapJobs = HashMap<String, Job>()

    @Volatile
    private var closed = false

    @Volatile
    private var started = false

    private val bootstrapping = AtomicBoolean(false)

    @Volatile
    private var activeAccountId: String? = null

    @Volatile
    private var cooldownUntilMs: Long = 0L

    private val _state = MutableStateFlow(ChatSyncState())
    val state: StateFlow<ChatSyncState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<ChatEngineEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<ChatEngineEvent> = _events.asSharedFlow()

    private val updateListener: (ByteArray) -> Unit = { raw ->
        if (!closed) {
            val copy = raw.copyOf()
            if (incoming.trySend(copy).isFailure) {
                scope.launch { runCatching { syncDifference() } }
            }
        }
    }

    private val processingJob: Job = scope.launch {
        for (raw in incoming) {
            try {
                operationMutex.withLock { handleFrameLocked(raw) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                recordFailure(e)
            }
        }
    }

    fun start() {
        if (closed) return
        if (!started) {
            started = true
            bridge.addUpdateListener(updateListener)
        }
        // Panggilan ulang (tab dibuka lagi / koneksi pulih) me-rekick bootstrap
        // hanya bila percobaan sebelumnya sudah tuntas — tidak pernah dobel.
        if (!bootstrapping.compareAndSet(false, true)) return
        scope.launch {
            try {
                operationMutex.withLock { bootstrapLocked() }
            } catch (e: CancellationException) {
                // TimeoutCancellationException dari lapisan MTProto sudah
                // diterjemahkan rpcLocked menjadi kegagalan biasa; yang sampai
                // sini murni pembatalan coroutine itu sendiri.
                throw e
            } catch (e: Throwable) {
                recordFailure(e)
            } finally {
                bootstrapping.set(false)
            }
        }
    }

    fun close() {
        closed = true
        runCatching { bridge.removeUpdateListener(updateListener) }
        synchronized(bufferedLock) {
            bufferedUserUpdates.clear()
            bufferedChannelUpdates.clear()
            for (job in gapJobs.values) job.cancel()
            gapJobs.clear()
        }
        processingJob.cancel()
        runCatching { incoming.close() }
    }

    suspend fun bootstrap() {
        operationMutex.withLock { bootstrapLocked() }
    }

    suspend fun syncDifference() {
        operationMutex.withLock { syncDifferenceLocked() }
    }

    suspend fun refreshDialogs() {
        operationMutex.withLock {
            val accountId = currentAccountLocked() ?: return@withLock
            try {
                refreshDialogsLocked(accountId)
                refreshFiltersLocked(accountId)
                publishLocked(accountId, success = true)
                notifyDataApplied(accountId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                recordFailure(e)
            }
        }
    }

    suspend fun refreshTopics(peerKey: String): List<ChatTopicRow> = operationMutex.withLock {
        val accountId = currentAccountLocked() ?: return emptyList()
        try {
            refreshTopicsLocked(accountId, peerKey)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            recordFailure(e)
        }
        store.loadTopics(accountId, peerKey)
    }

    suspend fun syncChannel(peerKey: String) {
        operationMutex.withLock {
            val accountId = currentAccountLocked() ?: return@withLock
            try {
                syncChannelLocked(accountId, peerKey)
                publishLocked(accountId, success = true)
                notifyDataApplied(accountId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                recordFailure(e)
            }
        }
    }

    suspend fun loadHistory(
        peerKey: String,
        beforeId: Int = 0,
        limit: Int = 50,
        topicId: Int = 0,
        forceOnline: Boolean = false,
    ): List<ChatMessageRow> = operationMutex.withLock {
        val accountId = currentAccountLocked() ?: return emptyList()
        var local = localHistoryLocked(accountId, peerKey, beforeId, limit, topicId)
        val needsOnline = bridge.isOnline() && floodRemainingSeconds() == 0 &&
            (forceOnline || local.size < limit.coerceIn(1, 200))
        if (needsOnline) {
            try {
                if (topicId > 0) {
                    // Topik forum: ctor messages.getHistory resmi tidak membawa
                    // top_msg_id; riwayat topik diambil lewat getReplies (audit A2).
                    fetchRepliesLocked(accountId, peerKey, topicId, beforeId, limit.coerceIn(1, 100))
                } else {
                    fetchHistoryLocked(accountId, peerKey, beforeId, limit.coerceIn(1, 100))
                }
                local = localHistoryLocked(accountId, peerKey, beforeId, limit, topicId)
                publishLocked(accountId, success = true)
                notifyDataApplied(accountId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                recordFailure(e)
            }
        }
        local
    }

    suspend fun localHistory(
        peerKey: String,
        beforeId: Int = 0,
        limit: Int = 200,
        topicId: Int = 0,
    ): List<ChatMessageRow> = operationMutex.withLock {
        val accountId = currentAccountLocked() ?: return emptyList()
        localHistoryLocked(accountId, peerKey, beforeId, limit, topicId)
    }

    fun peerSnapshot(peerKey: String): ChatStore.PeerRow? {
        val accountId = accountIdProvider()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return store.loadPeer(accountId, peerKey)
    }

    suspend fun autoSaveRule(peerKey: String, topicId: Int = 0): ChatAutoSaveRule? = operationMutex.withLock {
        val accountId = currentAccountLocked() ?: return null
        store.loadAutoSaveRule(accountId, peerKey, topicId)
    }

    suspend fun saveAutoSaveRule(rule: ChatAutoSaveRule) {
        operationMutex.withLock {
            val accountId = currentAccountLocked() ?: return@withLock
            store.saveAutoSaveRule(accountId, rule)
            publishLocked(accountId)
            if (rule.enabled) notifyDataApplied(accountId)
        }
    }

    suspend fun loadDiscussion(peerKey: String, msgId: Int): List<ChatMessageRow> = operationMutex.withLock {
        val accountId = currentAccountLocked() ?: return emptyList()
        if (!bridge.isOnline() || floodRemainingSeconds() > 0) return emptyList()
        try {
            val raw = rpcLocked(
                ChatTlFunctions.messagesGetDiscussionMessage(inputPeerLocked(accountId, peerKey), msgId),
                "messages",
            )
            val page = ChatTlDecoder.decodeDiscussionMessage(TlReader(raw))
            store.applyMessages(accountId, page.messages, page.users, page.groups)
            publishLocked(accountId)
            notifyDataApplied(accountId)
            page.messages.mapNotNull { msg ->
                store.loadMessage(accountId, msg.peer.key, msg.id)
            }.sortedBy { it.msgId }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            recordFailure(e)
            emptyList()
        }
    }

    suspend fun searchOnline(query: String, peerKey: String? = null): List<ChatMessageRow> = operationMutex.withLock {
        val accountId = currentAccountLocked() ?: return emptyList()
        val local = store.searchMessages(accountId, query, peerKey)
        if (query.trim().length < 2 || !bridge.isOnline() || floodRemainingSeconds() > 0) return local
        try {
            val function = if (peerKey == null) {
                ChatTlFunctions.messagesSearchGlobal(query.trim(), limit = 100)
            } else {
                ApiFunctions.messagesSearch(inputPeerLocked(accountId, peerKey), query.trim(), limit = 100)
            }
            val raw = rpcLocked(function, "messages")
            val page = ChatTlDecoder.decodeHistoryPage(TlReader(raw))
            store.applyMessages(accountId, page.messages, page.users, page.groups)
            publishLocked(accountId)
            store.searchMessages(accountId, query, peerKey)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            recordFailure(e)
            local
        }
    }

    fun searchLocal(query: String, peerKey: String? = null): List<ChatMessageRow> {
        val accountId = accountIdProvider()?.trim()?.takeIf { it.isNotEmpty() } ?: return emptyList()
        return store.searchMessages(accountId, query, peerKey)
    }

    fun dialogSnapshots(tab: ChatTabKind = ChatTabKind.ALL): List<ChatDialogSnapshot> {
        val accountId = accountIdProvider()?.trim()?.takeIf { it.isNotEmpty() } ?: return emptyList()
        val rows = store.loadDialogs(accountId)
            .sortedWith(dialogComparator)
        return rows.mapNotNull { row ->
            val peer = store.loadPeer(accountId, row.peerKey)
            val snapshot = ChatDialogSnapshot(row, peer)
            if (matchesChatTab(snapshot, tab)) snapshot else null
        }
    }

    fun topics(peerKey: String): List<ChatTopicRow> {
        val accountId = accountIdProvider()?.trim()?.takeIf { it.isNotEmpty() } ?: return emptyList()
        return store.loadTopics(accountId, peerKey)
    }

    suspend fun setDialogFavorite(peerKey: String, favorite: Boolean) = setLocalFlag(peerKey) { accountId ->
        store.setDialogLocalFlags(accountId, peerKey, favorite = favorite)
    }

    suspend fun setDialogPinned(peerKey: String, pinned: Boolean) = setLocalFlag(peerKey) { accountId ->
        store.setDialogLocalFlags(accountId, peerKey, pinned = pinned)
    }

    suspend fun setDialogMuted(peerKey: String, muted: Boolean) = setLocalFlag(peerKey) { accountId ->
        store.setDialogLocalFlags(accountId, peerKey, muted = muted)
    }

    /** Logout: batalkan sinkron akun ini saja lalu bersihkan seluruh data lokalnya. */
    suspend fun logoutAndWipe(accountId: String) {
        operationMutex.withLock {
            synchronized(bufferedLock) {
                bufferedUserUpdates.clear()
                bufferedChannelUpdates.clear()
                val jobs = gapJobs.values.toList()
                gapJobs.clear()
                jobs.forEach { it.cancel() }
            }
            store.wipeAccount(accountId)
            if (activeAccountId == accountId) activeAccountId = null
            _state.value = ChatSyncState(accountId = null, signedIn = false, online = bridge.isOnline())
            _events.tryEmit(ChatEngineEvent.Disconnected)
        }
    }

    fun refreshLocalState() {
        val accountId = accountIdProvider()?.trim()?.takeIf { it.isNotEmpty() }
        if (accountId == null) {
            _state.value = ChatSyncState(signedIn = false, online = bridge.isOnline())
            return
        }
        publish(accountId, bumpRevision = false)
    }

    // ---- internal locked operations ----

    private suspend fun bootstrapLocked() {
        val accountId = currentAccountLocked()
        if (accountId == null) {
            _state.value = ChatSyncState(signedIn = false, online = bridge.isOnline())
            return
        }
        _state.update { it.copy(lastAttemptMs = clockMs()) }
        if (!bridge.isOnline()) {
            setStepLocked(ChatSyncStep.OFFLINE)
            publishLocked(accountId)
            return
        }
        try {
            if (store.loadUpdateState(accountId) == null) {
                setStepLocked(ChatSyncStep.GET_STATE)
                val serverState = fetchServerStateLocked()
                store.saveUpdateState(accountId, serverState.toStoreState())
            }
            syncDifferenceLocked(accountId)
            refreshDialogsLocked(accountId)
            refreshFiltersLocked(accountId)
            publishLocked(accountId, success = true)
            notifyDataApplied(accountId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            recordFailure(e)
        }
    }

    private suspend fun syncDifferenceLocked(accountIdIn: String? = null) {
        val accountId = accountIdIn ?: currentAccountLocked() ?: return
        if (!bridge.isOnline() || floodRemainingSeconds() > 0) {
            setStepLocked(
                if (floodRemainingSeconds() > 0) ChatSyncStep.FLOOD_WAIT else ChatSyncStep.OFFLINE,
            )
            publishLocked(accountId)
            return
        }
        setStepLocked(ChatSyncStep.GET_DIFFERENCE)
        setSyncingLocked(accountId, true)
        try {
            var state = store.loadUpdateState(accountId)
                ?: fetchServerStateLocked().toStoreState().also { store.saveUpdateState(accountId, it) }
            var rounds = 0
            while (rounds++ < MAX_DIFFERENCE_ROUNDS) {
                val raw = rpcLocked(
                    ApiFunctions.updatesGetDifference(
                        pts = state.pts,
                        date = state.date,
                        qts = state.qts,
                        ptsLimit = 1000,
                        ptsTotalLimit = 10_000,
                        qtsLimit = 1000,
                    ),
                    "updates",
                )
                val difference = ChatTlDecoder.decodeDifference(TlReader(raw))
                when {
                    difference.isEmpty -> break
                    difference.tooLong -> {
                        resyncFromStateLocked(accountId)
                        break
                    }
                    else -> {
                        val nextState = difference.state
                        if (nextState == null && difference.isSlice) {
                            resyncFromStateLocked(accountId)
                            break
                        }
                        store.inTransaction {
                            store.applyMessagesInCurrentTransaction(
                                accountId, difference.newMessages, difference.users, difference.groups,
                            )
                            store.applyChatUpdatesInCurrentTransaction(
                                accountId, difference.updates, difference.users, difference.groups,
                            )
                            for (topic in difference.topics) {
                                val peerKey = topic.peerKey ?: continue
                                store.upsertTopic(accountId, peerKey, topic.toRow(peerKey))
                            }
                            if (nextState != null) store.saveUpdateState(accountId, nextState.toStoreState())
                        }
                        if (nextState != null) state = nextState.toStoreState()
                        if (!difference.isSlice) break
                    }
                }
            }
            drainBufferedUserLocked(accountId)
            drainBufferedChannelsLocked(accountId)
            publishLocked(accountId, success = true)
            _events.tryEmit(ChatEngineEvent.SyncCompleted)
            notifyDataApplied(accountId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            recordFailure(e)
        } finally {
            setSyncingLocked(accountId, false)
        }
    }

    private suspend fun resyncFromStateLocked(accountId: String) {
        val serverState = fetchServerStateLocked()
        store.inTransaction { store.saveUpdateState(accountId, serverState.toStoreState()) }
        refreshDialogsLocked(accountId)
        refreshFiltersLocked(accountId)
    }

    private suspend fun fetchServerStateLocked(): TlUpdatesState {
        val raw = rpcLocked(ApiFunctions.updatesGetState(), "updates")
        return TlUpdatesState.decode(TlReader(raw))
    }

    private suspend fun refreshDialogsLocked(accountId: String) {
        setStepLocked(ChatSyncStep.GET_DIALOGS)
        for (folderId in intArrayOf(0, 1)) {
            var offsetDate = 0
            var offsetId = 0
            var offsetPeer: InputPeer = InputPeer.Empty
            var pages = 0
            while (pages++ < MAX_DIALOG_PAGES) {
                val raw = rpcLocked(
                    ApiFunctions.messagesGetDialogs(
                        folderId = folderId,
                        offsetDate = offsetDate,
                        offsetId = offsetId,
                        offsetPeer = offsetPeer,
                        limit = 100,
                    ),
                    "messages",
                )
                val page = ChatTlDecoder.decodeDialogsPage(TlReader(raw))
                if (page.dialogs.isEmpty() && page.messages.isEmpty()) break
                store.inTransaction {
                    store.applyMessagesInCurrentTransaction(accountId, page.messages, page.users, page.groups)
                    for (topic in page.topics) {
                        val peerKey = topic.peerKey ?: continue
                        store.upsertTopic(accountId, peerKey, topic.toRow(peerKey))
                    }
                    for (dialog in page.dialogs) {
                        store.upsertDialog(accountId, dialog.toRow())
                        if (dialog.peer.kind == TgPeerKind.CHANNEL && dialog.pts > 0) {
                            store.saveChannelPts(accountId, dialog.peer.id, dialog.pts)
                        }
                    }
                }
                if (!page.isSlice) break
                offsetDate = page.nextOffsetDate
                offsetId = page.nextOffsetId
                offsetPeer = page.nextOffsetPeerKey?.let { key ->
                    vaultline.tl.ChatPeerRef.of(key)?.toInputPeer(store.loadAccessHash(accountId, key))
                } ?: InputPeer.Empty
                if (offsetDate == 0 && offsetId == 0 && page.nextOffsetPeerKey == null) break
            }
        }
    }

    private suspend fun refreshFiltersLocked(accountId: String) {
        setStepLocked(ChatSyncStep.GET_FILTERS)
        val raw = rpcLocked(ChatTlFunctions.messagesGetDialogFilters(), "messages")
        val filters = ChatTlDecoder.decodeDialogFilters(TlReader(raw))
        if (filters.isNotEmpty()) store.upsertDialogFilters(accountId, filters)
    }

    private suspend fun refreshTopicsLocked(accountId: String, peerKey: String): List<ChatTopicRow> {
        val peer = inputPeerLocked(accountId, peerKey)
        var offsetDate = 0
        var offsetId = 0
        var offsetTopic = 0
        var pages = 0
        while (pages++ < MAX_TOPIC_PAGES) {
            val raw = rpcLocked(
                ChatTlFunctions.messagesGetForumTopics(
                    peer = peer,
                    offsetDate = offsetDate,
                    offsetId = offsetId,
                    offsetTopic = offsetTopic,
                    limit = 100,
                ),
                "messages",
            )
            val page = ChatTlDecoder.decodeForumTopicsPage(TlReader(raw))
            if (page.topics.isEmpty()) break
            store.inTransaction {
                store.applyMessagesInCurrentTransaction(accountId, page.messages, page.users, page.groups)
                for (topic in page.topics) {
                    store.upsertTopic(accountId, peerKey, topic.toRow(peerKey))
                }
            }
            if (page.topics.size < 100) break
            val last = page.topics.last()
            offsetDate = last.date
            offsetId = last.topMessage
            offsetTopic = last.id
        }
        publishLocked(accountId)
        return store.loadTopics(accountId, peerKey)
    }

    private suspend fun syncChannelLocked(accountId: String, peerKey: String) {
        val ref = vaultline.tl.ChatPeerRef.of(peerKey)
            ?: throw ChatSyncException("Peer tidak valid")
        if (ref.kind != TgPeerKind.CHANNEL) throw ChatSyncException("Bukan channel")
        val inputChannel = ref.toInputChannel(store.loadAccessHash(accountId, peerKey))
        if (inputChannel.accessHash == 0L && store.loadPeer(accountId, peerKey)?.accessHash == null) {
            // Tetap coba dengan hash yang ada di peer row; bila kosong server akan menolak secara jujur.
        }
        var currentPts = store.loadChannelPts(accountId, ref.id) ?: 0
        var iterations = 0
        while (iterations++ < MAX_CHANNEL_ROUNDS) {
            val raw = rpcLocked(
                ApiFunctions.updatesGetChannelDifference(
                    channel = inputChannel,
                    pts = currentPts,
                    limit = 100,
                    force = currentPts <= 0,
                ),
                "updates",
            )
            val difference = ChatTlDecoder.decodeChannelDifference(TlReader(raw))
            var nextPts = difference.pts
            val dialogPts = difference.dialog?.pts ?: 0
            if (dialogPts > nextPts) nextPts = dialogPts
            store.inTransaction {
                store.applyMessagesInCurrentTransaction(accountId, difference.messages, difference.users, difference.groups)
                store.applyChatUpdatesInCurrentTransaction(accountId, difference.updates, difference.users, difference.groups)
                for (topic in difference.topics) {
                    store.upsertTopic(accountId, topic.peerKey ?: peerKey, topic.toRow(topic.peerKey ?: peerKey))
                }
                difference.dialog?.let { dialog ->
                    store.upsertDialog(accountId, dialog.toRow())
                    if (dialog.pts > 0) store.saveChannelPts(accountId, ref.id, dialog.pts)
                }
                if (nextPts > 0) store.saveChannelPts(accountId, ref.id, nextPts)
            }
            if (difference.isTooLong) {
                if (nextPts > currentPts && nextPts > 0) {
                    currentPts = nextPts
                    continue
                }
                // Payload tooLong sudah diterapkan sebagai resync konten terbaru;
                // ambil satu halaman history agar celah tidak dikejar tanpa henti.
                runCatching { fetchHistoryLocked(accountId, peerKey, 0, 100) }
                break
            }
            if (nextPts > 0) currentPts = nextPts
            if (difference.isFinal) break
            if (difference.messages.isEmpty() && difference.updates.isEmpty()) break
        }
    }

    private suspend fun fetchHistoryLocked(
        accountId: String,
        peerKey: String,
        offsetId: Int,
        limit: Int,
    ): ChatTlDecoder.HistoryPage {
        val raw = rpcLocked(
            ApiFunctions.messagesGetHistory(inputPeerLocked(accountId, peerKey), offsetId, limit),
            "messages",
        )
        val page = ChatTlDecoder.decodeHistoryPage(TlReader(raw))
        applyHistoryPageLocked(accountId, peerKey, page)
        return page
    }

    private suspend fun fetchRepliesLocked(
        accountId: String,
        peerKey: String,
        topicMsgId: Int,
        offsetId: Int,
        limit: Int,
    ): ChatTlDecoder.HistoryPage {
        val raw = rpcLocked(
            ChatTlFunctions.messagesGetReplies(
                peer = inputPeerLocked(accountId, peerKey),
                msgId = topicMsgId,
                offsetId = offsetId,
                limit = limit.coerceIn(1, 100),
            ),
            "messages",
        )
        val page = ChatTlDecoder.decodeHistoryPage(TlReader(raw))
        applyHistoryPageLocked(accountId, peerKey, page)
        return page
    }

    private fun applyHistoryPageLocked(
        accountId: String,
        peerKey: String,
        page: ChatTlDecoder.HistoryPage,
    ) {
        store.inTransaction {
            store.applyMessagesInCurrentTransaction(accountId, page.messages, page.users, page.groups)
            for (topic in page.topics) {
                store.upsertTopic(accountId, topic.peerKey ?: peerKey, topic.toRow(topic.peerKey ?: peerKey))
            }
            val ref = vaultline.tl.ChatPeerRef.of(peerKey)
            if (ref?.kind == TgPeerKind.CHANNEL && page.pts > 0) {
                store.saveChannelPts(accountId, ref.id, page.pts)
            }
        }
    }

    private fun localHistoryLocked(
        accountId: String,
        peerKey: String,
        beforeId: Int,
        limit: Int,
        topicId: Int,
    ): List<ChatMessageRow> {
        val wanted = limit.coerceIn(1, 200)
        val rows = if (topicId > 0) {
            store.loadHistoryPageDescForTopic(accountId, peerKey, beforeId, wanted, topicId)
        } else {
            store.loadHistoryPageDesc(accountId, peerKey, beforeId, wanted)
        }
        return rows.reversed()
    }

    // ---- live updates ----

    private suspend fun handleFrameLocked(raw: ByteArray) {
        val accountId = currentAccountLocked() ?: return
        if (!bridge.isOnline()) {
            setStepLocked(ChatSyncStep.OFFLINE)
            publishLocked(accountId)
            return
        }
        val envelope = ChatTlDecoder.decodeUpdatesFrame(raw)
        if (envelope.tooLong) {
            syncDifferenceLocked(accountId)
            return
        }
        if (envelope.updates.isEmpty() && envelope.users.isEmpty() && envelope.groups.isEmpty()) return

        var userState = store.loadUpdateState(accountId)
        val accepted = ArrayList<ChatUpdate>()
        val channelAdvance = HashMap<Long, Int>()
        var sawGap = false
        val channelGaps = HashSet<Long>()
        var sawChannelTooLong: Long? = null

        for (update in envelope.updates) {
            val channelId = update.channelIdOrNull()
            if (update is ChatUpdate.ChannelTooLong) {
                sawChannelTooLong = update.channelId
                continue
            }
            if (update.pts <= 0) {
                // Update tanpa pts resmi (dialogPinned/readChannelOutbox/views channel):
                // diterapkan langsung tanpa antrean gap; state pts/seq tidak disentuh.
                accepted.add(update)
                continue
            }
            if (channelId != null) {
                val current = store.loadChannelPts(accountId, channelId) ?: 0
                val last = update.pts + maxOf(update.ptsCount, 1) - 1
                when {
                    last <= current -> Unit // duplikat/stale
                    current == 0 || update.pts <= current + 1 -> {
                        accepted.add(update)
                        channelAdvance[channelId] = maxOf(channelAdvance[channelId] ?: 0, last)
                    }
                    else -> {
                        bufferChannelLocked(channelId, update)
                        sawGap = true
                        channelGaps.add(channelId)
                    }
                }
            } else {
                val state = userState
                if (state == null) {
                    bufferUserLocked(update)
                    sawGap = true
                } else {
                    val last = update.pts + maxOf(update.ptsCount, 1) - 1
                    when {
                        last <= state.pts -> Unit
                        update.pts <= state.pts + 1 -> {
                            accepted.add(update)
                            userState = state.copy(pts = last)
                        }
                        else -> {
                            bufferUserLocked(update)
                            sawGap = true
                        }
                    }
                }
            }
        }

        if (accepted.isNotEmpty() || envelope.users.isNotEmpty() || envelope.groups.isNotEmpty()) {
            store.inTransaction {
                store.applyChatUpdatesInCurrentTransaction(accountId, accepted, envelope.users, envelope.groups)
                userState?.let { store.saveUpdateState(accountId, it) }
                for ((channelId, pts) in channelAdvance) store.saveChannelPts(accountId, channelId, pts)
            }
            publishLocked(accountId)
            notifyDataApplied(accountId)
        }

        drainBufferedUserLocked(accountId)
        drainBufferedChannelsLocked(accountId)

        if (sawGap) scheduleUserGapLocked(accountId)
        for (gapChannelId in channelGaps) scheduleChannelGapLocked(accountId, gapChannelId)
        sawChannelTooLong?.let { channelId -> scheduleChannelSyncLocked(accountId, "ch$channelId", 0L) }
    }

    private fun drainBufferedUserLocked(accountId: String) {
        var progress = true
        while (progress && !closed) {
            progress = false
            val accepted = ArrayList<ChatUpdate>()
            var nextState: ChatStore.UpdateState? = null
            synchronized(bufferedLock) {
                var state = store.loadUpdateState(accountId) ?: return
                bufferedUserUpdates.sortBy { it.pts }
                val iterator = bufferedUserUpdates.iterator()
                while (iterator.hasNext()) {
                    val update = iterator.next()
                    val last = update.pts + maxOf(update.ptsCount, 1) - 1
                    when {
                        last <= state.pts -> iterator.remove()
                        update.pts <= state.pts + 1 -> {
                            accepted.add(update)
                            state = state.copy(pts = last)
                            nextState = state
                            iterator.remove()
                            progress = true
                        }
                        else -> break
                    }
                }
                if (accepted.isNotEmpty()) {
                    store.inTransaction {
                        store.applyChatUpdatesInCurrentTransaction(accountId, accepted, emptyList(), emptyList())
                        nextState?.let { store.saveUpdateState(accountId, it) }
                    }
                }
            }
            if (accepted.isNotEmpty()) {
                publishLocked(accountId)
                notifyDataApplied(accountId)
            }
        }
    }

    private fun drainBufferedChannelsLocked(accountId: String) {
        val channelIds = synchronized(bufferedLock) {
            bufferedChannelUpdates.entries.map { it.key }
        }
        for (channelId in channelIds) {
            var progress = true
            while (progress && !closed) {
                progress = false
                val accepted = ArrayList<ChatUpdate>()
                var nextPts = 0
                synchronized(bufferedLock) {
                    val buffer = bufferedChannelUpdates[channelId] ?: continue
                    buffer.sortBy { it.pts }
                    var current = store.loadChannelPts(accountId, channelId) ?: 0
                    val iterator = buffer.iterator()
                    while (iterator.hasNext()) {
                        val update = iterator.next()
                        val last = update.pts + maxOf(update.ptsCount, 1) - 1
                        when {
                            last <= current -> iterator.remove()
                            current == 0 || update.pts <= current + 1 -> {
                                accepted.add(update)
                                current = last
                                nextPts = last
                                iterator.remove()
                                progress = true
                            }
                            else -> break
                        }
                    }
                    if (buffer.isEmpty()) bufferedChannelUpdates.remove(channelId)
                    if (accepted.isNotEmpty()) {
                        store.inTransaction {
                            store.applyChatUpdatesInCurrentTransaction(accountId, accepted, emptyList(), emptyList())
                            if (nextPts > 0) store.saveChannelPts(accountId, channelId, nextPts)
                        }
                    }
                }
                if (accepted.isNotEmpty()) {
                    publishLocked(accountId)
                    notifyDataApplied(accountId)
                }
            }
        }
    }

    private fun bufferUserLocked(update: ChatUpdate) {
        synchronized(bufferedLock) {
            if (bufferedUserUpdates.size >= MAX_BUFFERED_UPDATES) {
                bufferedUserUpdates.clear()
            }
            bufferedUserUpdates.add(update)
        }
    }

    private fun bufferChannelLocked(channelId: Long, update: ChatUpdate) {
        synchronized(bufferedLock) {
            val buffer = bufferedChannelUpdates.getOrPut(channelId) { ArrayList() }
            if (buffer.size >= MAX_BUFFERED_UPDATES) buffer.clear()
            buffer.add(update)
        }
    }

    private fun hasBufferedGaps(): Boolean = synchronized(bufferedLock) {
        bufferedUserUpdates.isNotEmpty() || bufferedChannelUpdates.values.any { it.isNotEmpty() }
    }

    private fun scheduleUserGapLocked(accountId: String) {
        val key = "user:$accountId"
        val existing = synchronized(bufferedLock) { gapJobs[key] }
        if (existing?.isActive == true) return
        val job = scope.launch {
            delay(gapDelayMs)
            synchronized(bufferedLock) { gapJobs.remove(key) }
            if (!closed) runCatching { syncDifference() }
        }
        synchronized(bufferedLock) { gapJobs[key] = job }
    }

    private fun scheduleChannelSyncLocked(accountId: String, peerKey: String, delayMs: Long) {
        val key = "channel:$accountId:$peerKey"
        val existing = synchronized(bufferedLock) { gapJobs[key] }
        if (existing?.isActive == true) return
        val job = scope.launch {
            if (delayMs > 0) delay(delayMs)
            synchronized(bufferedLock) { gapJobs.remove(key) }
            if (!closed) runCatching { syncChannel(peerKey) }
        }
        synchronized(bufferedLock) { gapJobs[key] = job }
    }

    private fun scheduleChannelGapLocked(accountId: String, channelId: Long) {
        scheduleChannelSyncLocked(accountId, "ch$channelId", gapDelayMs)
    }

    // ---- helpers ----

    private suspend fun setLocalFlag(peerKey: String, block: (String) -> Unit) {
        operationMutex.withLock {
            val accountId = currentAccountLocked() ?: return@withLock
            block(accountId)
            publishLocked(accountId)
        }
    }

    private fun currentAccountLocked(): String? {
        val accountId = accountIdProvider()?.trim()?.takeIf { it.isNotEmpty() }
        val previous = activeAccountId
        if (previous != accountId) {
            synchronized(bufferedLock) {
                bufferedUserUpdates.clear()
                bufferedChannelUpdates.clear()
                val jobs = gapJobs.values.toList()
                gapJobs.clear()
                jobs.forEach { it.cancel() }
            }
            activeAccountId = accountId
        }
        return accountId
    }

    private fun inputPeerLocked(accountId: String, peerKey: String): InputPeer {
        val ref = vaultline.tl.ChatPeerRef.of(peerKey)
            ?: throw ChatSyncException("Peer tidak valid")
        val accessHash = store.loadAccessHash(accountId, peerKey)
        if (ref.kind != TgPeerKind.CHAT && accessHash == null && store.loadPeer(accountId, peerKey) != null) {
            // Peer row ada tanpa access_hash (mis. min user): biarkan server menolak secara jujur.
        }
        if (ref.kind != TgPeerKind.CHAT && accessHash == null && store.loadPeer(accountId, peerKey) == null) {
            throw ChatSyncException("Access hash belum tersedia untuk peer ini")
        }
        return ref.toInputPeer(accessHash)
    }

    private suspend fun rpcLocked(function: vaultline.tl.TlFunction<ByteArray>, family: String): ByteArray {
        if (!bridge.isOnline()) throw ChatSyncException("Offline")
        val remaining = floodRemainingSeconds()
        if (remaining > 0) {
            throw ChatRpcException("FLOOD_WAIT_$remaining", floodWaitSeconds = remaining)
        }
        try {
            return withTimeoutOrNull(rpcTimeoutMs) { bridge.rpc(function, family) }
                ?: throw ChatSyncException("RPC timeout after ${rpcTimeoutMs}ms")
        } catch (e: TimeoutCancellationException) {
            // withTimeout internal MtprotoClient (30 dtk) melempar ini — BUKAN
            // pembatalan coroutine pemanggil. Terjemahkan jadi kegagalan biasa
            // supaya recordFailure jalan dan mutex tidak terkunci abadi.
            if (!scope.isActive) throw e.cause ?: e
            throw ChatSyncException("RPC timeout after ${rpcTimeoutMs}ms")
        } catch (e: CancellationException) {
            throw e
        } catch (e: ChatRpcException) {
            val seconds = e.floodWaitSeconds ?: floodSecondsFromText(e.rpcMessage)
            if (seconds != null) throw ChatRpcException(e.rpcMessage, e.code, seconds)
            throw e
        } catch (e: Throwable) {
            val seconds = floodSecondsFromText(e.message ?: e.javaClass.simpleName)
            if (seconds != null) throw ChatRpcException("FLOOD_WAIT_$seconds", floodWaitSeconds = seconds)
            throw e
        }
    }

    private fun setStepLocked(step: ChatSyncStep) {
        _state.update { current ->
            if (current.syncStep == step) current else current.copy(syncStep = step)
        }
    }

    /** Snapshot diagnostik untuk UI: hitungan lokal + langkah/error terakhir.
     * Tidak pernah memuat phone/auth_key/access_hash/token. */
    fun diagnosticsSnapshot(): ChatDiagnostics {
        val accountId = accountIdProvider()?.trim()?.takeIf { it.isNotEmpty() }
        val current = _state.value
        if (accountId == null) {
            return ChatDiagnostics(
                accountId = null,
                online = runCatching { bridge.isOnline() }.getOrDefault(false),
                syncStep = current.syncStep,
                lastSyncMs = current.lastSyncMs,
                lastAttemptMs = current.lastAttemptMs,
            )
        }
        return ChatDiagnostics(
            accountId = accountId,
            online = runCatching { bridge.isOnline() }.getOrDefault(false),
            syncing = current.syncing,
            syncStep = current.syncStep,
            lastError = current.lastError,
            dialogCount = runCatching { store.countDialogs(accountId) }.getOrDefault(0),
            messageCount = runCatching { store.countMessages(accountId) }.getOrDefault(0),
            totalUnread = current.totalUnread,
            floodWaitSeconds = floodRemainingSeconds(),
            lastSyncMs = current.lastSyncMs,
            lastAttemptMs = current.lastAttemptMs,
        )
    }

    private fun recordFailure(e: Throwable) {
        val seconds = when (e) {
            is ChatRpcException -> e.floodWaitSeconds ?: floodSecondsFromText(e.rpcMessage)
            else -> floodSecondsFromText(e.message ?: e.javaClass.simpleName)
        }
        val accountId = accountIdProvider()?.trim()?.takeIf { it.isNotEmpty() }
        if (seconds != null && seconds > 0) {
            cooldownUntilMs = clockMs() + seconds * 1000L
            _state.update { current ->
                current.copy(
                    accountId = accountId,
                    signedIn = accountId != null,
                    floodWaitSeconds = seconds,
                    lastError = "FLOOD_WAIT_$seconds",
                    syncStep = ChatSyncStep.FLOOD_WAIT,
                    lastAttemptMs = clockMs(),
                    revision = current.revision + 1,
                )
            }
            _events.tryEmit(ChatEngineEvent.FloodWait(seconds, "messages"))
            scope.launch {
                delay(seconds * 1000L + 100L)
                if (!closed && bridge.isOnline()) runCatching { syncDifference() }
            }
        } else {
            val message = safeErrorMessage(e)
            _state.update { current ->
                current.copy(
                    accountId = accountId,
                    signedIn = accountId != null,
                    lastError = message,
                    syncStep = ChatSyncStep.ERROR,
                    lastAttemptMs = clockMs(),
                    revision = current.revision + 1,
                )
            }
            _events.tryEmit(ChatEngineEvent.Failed(message))
        }
    }

    private fun publishLocked(accountId: String, success: Boolean = false, bumpRevision: Boolean = true) {
        val unread = runCatching { store.totalUnread(accountId) }.getOrDefault(0)
        val hasData = runCatching { store.loadDialogs(accountId).isNotEmpty() }.getOrDefault(false)
        _state.update { current ->
            current.copy(
                accountId = accountId,
                signedIn = true,
                online = bridge.isOnline(),
                floodWaitSeconds = floodRemainingSeconds(),
                lastError = if (success) null else current.lastError,
                syncStep = if (success) ChatSyncStep.DONE else current.syncStep,
                lastSyncMs = if (success) clockMs() else current.lastSyncMs,
                totalUnread = unread,
                hasLocalData = hasData,
                revision = if (bumpRevision) current.revision + 1 else current.revision,
            )
        }
    }

    private fun publish(accountId: String, bumpRevision: Boolean = true) {
        publishLocked(accountId, bumpRevision = bumpRevision)
    }

    private fun setSyncingLocked(accountId: String, syncing: Boolean) {
        _state.update { current ->
            current.copy(accountId = accountId, signedIn = true, syncing = syncing)
        }
        if (syncing) _events.tryEmit(ChatEngineEvent.SyncingChanged)
    }

    private fun floodRemainingSeconds(): Int {
        val until = cooldownUntilMs
        val now = clockMs()
        if (until <= now) {
            if (until != 0L) cooldownUntilMs = 0L
            val bridgeRemaining = runCatching { bridge.floodWaitRemainingSeconds() }.getOrDefault(0)
            return bridgeRemaining.coerceAtLeast(0)
        }
        return ((until - now + 999L) / 1000L).toInt()
    }

    private fun floodSecondsFromText(text: String): Int? {
        val match = FLOOD_WAIT_REGEX.find(text) ?: return null
        return match.groupValues.getOrNull(1)?.toIntOrNull()
    }

    private fun safeErrorMessage(e: Throwable): String {
        val raw = when (e) {
            is ChatRpcException -> e.rpcMessage
            is ChatSyncException -> e.message ?: "Sync gagal"
            else -> e.message ?: e.javaClass.simpleName
        }
        // Redaksi deret digit panjang (nomor telepon/id) — kode RPC seperti
        // AUTH_KEY_UNREGISTERED/FLOOD_WAIT_30 tetap terbaca apa adanya.
        return raw.replace(Regex("\\d{7,}"), "***").take(180).ifBlank { "Sync gagal" }
    }

    private fun notifyDataApplied(accountId: String) {
        val hook = autoSaveHook ?: return
        scope.launch {
            runCatching { hook(accountId) }
        }
    }

    private fun ChatUpdate.channelIdOrNull(): Long? = when (this) {
        is ChatUpdate.NewMessage -> message.peer.takeIf { it.kind == TgPeerKind.CHANNEL }?.id
        is ChatUpdate.EditMessage -> message.peer.takeIf { it.kind == TgPeerKind.CHANNEL }?.id
        is ChatUpdate.DeleteMessages -> channelId
        is ChatUpdate.ReadHistoryInbox -> null
        is ChatUpdate.ReadHistoryOutbox -> null
        is ChatUpdate.ReadChannelInbox -> channelId
        is ChatUpdate.ReadChannelOutbox -> channelId
        is ChatUpdate.PinnedMessages -> channelId
        is ChatUpdate.WebPage -> channelId
        is ChatUpdate.DialogPinned -> null
        is ChatUpdate.ChannelTooLong -> channelId
        is ChatUpdate.ShortSentMessage -> null
        is ChatUpdate.MessageIdPair -> null
        is ChatUpdate.Other -> null
    }

    private fun vaultline.tl.ChatForumTopicFull.toRow(peerKey: String): ChatTopicRow {
        // peerKey dipakai pemanggil untuk upsert; row tidak menyimpan peerKey.
        peerKey.hashCode()
        return ChatTopicRow(
            topicId = id,
            title = title,
            unreadCount = unreadCount,
            topMessageId = topMessage,
            isPinned = isPinned,
            isClosed = isClosed,
        )
    }

    private fun TlUpdatesState.toStoreState(): ChatStore.UpdateState =
        ChatStore.UpdateState(pts = pts, qts = qts, seq = seq, date = date)

    companion object {
        private const val MAX_DIFFERENCE_ROUNDS = 25
        private const val MAX_DIALOG_PAGES = 50
        private const val MAX_TOPIC_PAGES = 25
        private const val MAX_CHANNEL_ROUNDS = 25
        private const val MAX_BUFFERED_UPDATES = 2000
        private val FLOOD_WAIT_REGEX = Regex("FLOOD_(?:PREMIUM_)?WAIT_(\\d+)")

        private val dialogComparator = compareByDescending<ChatDialogRow> { it.isLocalPinned || it.isPinnedRemote }
            .thenBy { it.folderId }
            .thenByDescending { it.lastMessageDate }
            .thenByDescending { it.topMessageId }
            .thenBy { it.peerKey }

        internal fun matchesChatTab(snapshot: ChatDialogSnapshot, tab: ChatTabKind): Boolean {
            val dialog = snapshot.dialog
            val peer = snapshot.peer
            val ref = vaultline.tl.ChatPeerRef.of(dialog.peerKey)
            return when (tab) {
                ChatTabKind.ALL -> true
                ChatTabKind.UNREAD -> dialog.unreadCount > 0
                ChatTabKind.FAVORITES -> dialog.isLocalFavorite
                ChatTabKind.DM_DIRECT -> ref?.kind == TgPeerKind.USER && peer?.isBot != true
                ChatTabKind.GROUPS -> ref?.kind == TgPeerKind.CHAT
                ChatTabKind.SUPERGROUPS -> ref?.kind == TgPeerKind.CHANNEL && peer?.isMegagroup == true
                ChatTabKind.CHANNELS -> ref?.kind == TgPeerKind.CHANNEL && peer?.isMegagroup != true
                ChatTabKind.BOTS -> peer?.isBot == true
            }
        }
    }
}
