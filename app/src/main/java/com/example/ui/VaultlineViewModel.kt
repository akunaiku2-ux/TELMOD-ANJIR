/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui

/**
 * Pusat kendali MVVM yang nyambungin event DriveEngine ke StateFlow MainUiState dan SharedFlow UiEffect berbasis resource string biar bahasa EN/ID konsisten, lengkap sama kontrol torrent pause-resume-cancel, eksekutor backup manual, dan deep-link Safe Mode.
 */

import android.content.Context
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.example.R
import com.example.platform.BackupExecutor
import com.example.platform.MediaMimeHelper
import com.example.platform.ThumbnailPipeline
import com.example.platform.ViewerKind
import vaultline.engine.AuthErrorFormatter
import vaultline.chat.ChatAutoSaveRule
import vaultline.chat.ChatBridge
import vaultline.chat.ChatCdnFetchResult
import vaultline.chat.ChatMediaDownloadService
import vaultline.chat.ChatMediaEngine
import vaultline.chat.ChatDownloadOutcome
import vaultline.chat.ChatFetcherOutcome
import vaultline.chat.ChatMediaFetcher
import vaultline.chat.ChatMetaKv
import vaultline.chat.ChatPushService
import vaultline.chat.ChatMediaPayload
import vaultline.chat.ChatSavedGifRow
import vaultline.chat.ChatStickerSetRow
import org.unifiedpush.android.connector.UnifiedPush
import vaultline.tl.ChatMediaFunctions
import vaultline.tl.TgDocumentInfo
import vaultline.chat.ChatDialogSnapshot
import vaultline.chat.ChatMessageRow
import vaultline.chat.ChatRpcException
import vaultline.chat.ChatSaveException
import vaultline.chat.ChatSaveMode
import vaultline.chat.ChatSaveService
import vaultline.chat.ChatSavedRef
import vaultline.chat.ChatStore
import vaultline.chat.ChatSyncEngine
import vaultline.chat.ChatDiagnostics
import vaultline.chat.ChatSyncState
import vaultline.chat.ChatSyncStep
import vaultline.chat.ChatOutboxEntry
import vaultline.chat.ChatWriteResult
import vaultline.chat.ChatWriteService
import vaultline.chat.ChatDraft
import vaultline.tl.ChatEntityInfo
import vaultline.chat.ChatTabKind
import vaultline.chat.ChatTopicRow
import vaultline.chat.ChatDialogRow
import vaultline.client.MtprotoRpcException
import vaultline.engine.DriveEngine
import vaultline.model.ImportVerdict
import vaultline.model.AllChannelsScanReport
import vaultline.model.AppSettingsSnapshot
import vaultline.model.AuthState
import vaultline.model.FileOpenMode
import vaultline.model.BackupRule
import vaultline.model.BotItem
import vaultline.model.BotPreset
import vaultline.model.CacheCategory
import vaultline.model.CacheStats
import vaultline.model.ChannelItem
import vaultline.model.ChannelScanCursorState
import vaultline.model.ConnectionState
import vaultline.model.DiscoveredChannelMeta
import vaultline.model.DownloadTaskItem
import vaultline.model.DriveEncryptionKeyItem
import vaultline.model.DriveEvent
import vaultline.model.FileCategory
import vaultline.model.FileDetail
import vaultline.model.FileItem
import vaultline.model.ImportReport
import vaultline.model.PauseReason
import vaultline.model.PendingDeleteItem
import vaultline.model.ProxyItem
import vaultline.model.ProxyProbeResult
import vaultline.model.ScanCandidateGroup
import vaultline.model.SearchFilter
import vaultline.model.SelfCheckItem
import vaultline.model.ShareItem
import vaultline.model.SortSpec
import vaultline.model.StorageSummary
import vaultline.model.SyncOutboxItem
import vaultline.model.SyncStatus
import vaultline.model.TorrentFilePriority
import vaultline.model.TorrentItem
import vaultline.model.TransferJob
import vaultline.model.Uuids
import vaultline.model.VerificationReport
import java.io.File

data class FolderCrumb(
    val id: String?,
    val label: String,
)

enum class AppDestination {
    HOME,
    FILES,
    GALLERY,
    CHAT,
    MUSIC,
    TRANSFERS,
    TOOLS,
    AUTH,
    IMPORTER,
    BOTS,
    CHANNELS,
    SHARES,
    SYNC,
    BACKUP,
    TRASH,
    CLEANER,
    PROXIES,
    SETTINGS,
    DIAGNOSTICS,
    NOTE_EDITOR,
    ACCOUNTS,
    ENCRYPTION,
    MUSIC_TOOLS,
}

enum class FilesQuickMode {
    FOLDER,
    BOOKMARKS,
    OFFLINE,
}

/** Pane aktif di dalam tab Berkas terpadu (Stage 1). */
enum class BerkasMode {
    FOLDER,
    GALERI,
}

/** Sub-tab filter shell Chat Stage 1 (urutan strip mengikuti kategori Plus Messenger). */
enum class ChatFilter {
    ALL,
    DM,
    GROUPS,
    SUPERGROUPS,
    CHANNELS,
    BOTS,
    UNREAD,
    FAVORITES,
}

/** Urutan tab root Stage 1 — satu sumber untuk dock melayang, rail, dan test. */
val ROOT_TAB_DESTINATIONS: List<AppDestination> = listOf(
    AppDestination.HOME,
    AppDestination.CHAT,
    AppDestination.FILES,
    AppDestination.MUSIC,
    AppDestination.TOOLS,
)

enum class BerkasBackAction {
    SWITCH_TO_FOLDER,
    RETURN_TO_ORIGIN,
    FALL_THROUGH,
}

/**
 * Kebijakan back Berkas (murni, teruji): di luar mode GALERI tidak ada aksi
 * khusus; GALERI yang dibuka via shortcut kembali ke tab asal; GALERI biasa
 * turun satu lapis ke Folder pane.
 */
fun berkasBackAction(
    mode: BerkasMode,
    viaShortcut: Boolean,
    origin: AppDestination?,
): BerkasBackAction = when {
    mode != BerkasMode.GALERI -> BerkasBackAction.FALL_THROUGH
    viaShortcut && origin != null && origin != AppDestination.FILES -> BerkasBackAction.RETURN_TO_ORIGIN
    else -> BerkasBackAction.SWITCH_TO_FOLDER
}

/** Back di Chat mengonsumsi satu tekanan hanya untuk kembali ke filter Semua. */
fun chatBackConsumes(filter: ChatFilter): Boolean = filter != ChatFilter.ALL

private const val GALLERY_PAGE_SIZE = 120

data class MainUiState(
    val destination: AppDestination = AppDestination.HOME,
    val isLoading: Boolean = false,
    val refreshingTab: AppDestination? = null,
    val progressMessage: String? = null,
    val hasApiCredentials: Boolean = false,
    val authState: AuthState = AuthState(),
    val connectionState: ConnectionState = ConnectionState.DISCONNECTED,
    val settings: AppSettingsSnapshot = AppSettingsSnapshot(),
    val summary: StorageSummary = StorageSummary(0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, null, null),
    val recentFiles: List<FileItem> = emptyList(),
    val continueWatching: List<FileItem> = emptyList(),
    val homeInitialLoading: Boolean = false,
    val breadcrumbs: List<FolderCrumb> = listOf(FolderCrumb(null, "")),
    val files: List<FileItem> = emptyList(),
    val filesInitialLoading: Boolean = false,
    val availableFolders: List<FileItem> = emptyList(),
    val filesCursor: String? = null,
    val searchQuery: String = "",
    val categoryFilter: FileCategory? = null,
    val filesQuickMode: FilesQuickMode = FilesQuickMode.FOLDER,
    val sortSpec: SortSpec = SortSpec(),
    val isGridView: Boolean = false,
    val selectedIds: Set<String> = emptySet(),
    val selectedDetail: FileDetail? = null,
    val galleryItems: List<FileItem> = emptyList(),
    val galleryHasMore: Boolean = false,
    val galleryLoadingMore: Boolean = false,
    val galleryInitialLoading: Boolean = false,
    val galleryFetchedCount: Int = 0,
    val galleryTotalCount: Long = 0L,
    val galleryFilter: FileCategory? = null,
    val berkasMode: BerkasMode = BerkasMode.FOLDER,
    val berkasViaShortcut: Boolean = false,
    val berkasShortcutOrigin: AppDestination? = null,
    val chatFilter: ChatFilter = ChatFilter.ALL,
    val chatDialogs: List<ChatDialogSnapshot> = emptyList(),
    val chatSync: ChatSyncState = ChatSyncState(),
    val chatDiagnostics: ChatDiagnostics? = null,
    val chatOpenPeerKey: String? = null,
    val chatOpenPeer: ChatStore.PeerRow? = null,
    val chatOpenTopicId: Int = 0,
    val chatMessages: List<ChatMessageRow> = emptyList(),
    val chatTopics: List<ChatTopicRow> = emptyList(),
    val chatLoadingHistory: Boolean = false,
    val chatHighlightedMsgId: Int? = null,
    val chatSearchResults: List<ChatMessageRow> = emptyList(),
    val chatAutoSaveRule: ChatAutoSaveRule? = null,
    /** Baris outbox aktif untuk pesan optimis di ruang chat (Stage 3). */
    val chatOutbox: List<ChatOutboxEntry> = emptyList(),
    /** Command bot tercache untuk popup saran `/` (Stage 3). */
    val chatBotCommands: List<Pair<String, String>> = emptyList(),
    /** Pesan toast/alert dari callback bot (Stage 3). */
    val chatBotAnswer: ChatWriteResult.Answered? = null,
    /** Terakhir gagal tulis — ditampilkan jujur di ruang chat (Stage 3). */
    val chatWriteError: String? = null,
    /** Path file media terunduh per pesan (Stage 4): kunci "peerKey\u0001msgId". */
    val chatMediaFiles: Map<String, String> = emptyMap(),
    /** Progress unduhan media per pesan (Stage 4), 0f..1f. */
    val chatMediaProgress: Map<String, Float> = emptyMap(),
    /** Error media terakhir (Stage 4) — jujur, tidak pernah palsu-sukses. */
    val chatMediaError: String? = null,
    /** Paket stiker tercache lokal (Stage 4). */
    val chatStickerSets: List<ChatStickerSetRow> = emptyList(),
    /** GIF tersimpan tercache lokal (Stage 4, maks 200). */
    val chatPushEnabled: Boolean = false,
    val chatPushError: String? = null,
    val chatPushEndpointPreview: String? = null,
    val chatSavedGifs: List<ChatSavedGifRow> = emptyList(),
    /** Dokumen dalam satu paket stiker yang sedang dibuka drawer (Stage 4). */
    val chatStickerDocs: Map<Long, List<TgDocumentInfo>> = emptyMap(),
    val transferJobs: List<TransferJob> = emptyList(),
    val bots: List<BotItem> = emptyList(),
    val channels: List<ChannelItem> = emptyList(),
    val shares: List<ShareItem> = emptyList(),
    val syncStatus: SyncStatus? = null,
    val syncOutbox: List<SyncOutboxItem> = emptyList(),
    val backupRules: List<BackupRule> = emptyList(),
    val trashItems: List<FileItem> = emptyList(),
    val pendingDeletes: List<PendingDeleteItem> = emptyList(),
    val offlinePins: List<FileItem> = emptyList(),
    val cacheStats: CacheStats? = null,
    val proxies: List<ProxyItem> = emptyList(),
    val lastProbeResult: ProxyProbeResult? = null,
    val importReport: ImportReport? = null,
    val verificationReport: VerificationReport? = null,
    val selfChecks: List<SelfCheckItem> = emptyList(),
    val logLines: List<String> = emptyList(),
    val activeNoteFileId: String? = null,
    val activeNoteParentId: String? = null,
    val activeNoteName: String = "notes.md",
    val activeNoteContent: String = "",
    val noteOriginalName: String = "",
    val noteOriginalContent: String = "",
    val noteDiscardConfirmPending: Boolean = false,
    val isNotePreviewMode: Boolean = false,
    val downloadTasks: List<DownloadTaskItem> = emptyList(),
    val torrents: List<TorrentItem> = emptyList(),
    val encryptionKeys: List<DriveEncryptionKeyItem> = emptyList(),
    val scanChannelId: Long? = null,
    val scanChannelTitle: String? = null,
    val scanCandidates: List<ScanCandidateGroup> = emptyList(),
    val scanCursor: ChannelScanCursorState? = null,
    val scanError: String? = null,
    val isScanningChannel: Boolean = false,
    val channelMeta: Map<Long, DiscoveredChannelMeta> = emptyMap(),
    val isSyncingChannels: Boolean = false,
    val isScanningAllChannels: Boolean = false,
    val channelSyncStatus: String? = null,
    val channelDiscoveryError: String? = null,
    val lastAllChannelsReport: AllChannelsScanReport? = null,
    val pendingIncomingMagnet: String? = null,
    val pendingIncomingTorrentBytes: ByteArray? = null,
    val pendingIncomingTorrentName: String? = null,
    val showAddDownloadDialog: Boolean = false,
    val activeViewer: ActiveViewer? = null,
    val pendingOpenChooser: Pair<FileItem, List<FileItem>>? = null,
    val thumbnailVersion: Int = 0,
)

sealed interface ActiveViewer {
    data class Media(
        val file: FileItem,
        val streamUrl: String,
        val isAudioOnly: Boolean,
    ) : ActiveViewer

    data class ImageGallery(
        val images: List<FileItem>,
        val initialIndex: Int,
    ) : ActiveViewer

    data class Pdf(val file: FileItem) : ActiveViewer
    data class Text(val file: FileItem) : ActiveViewer
    data class ArchiveDoc(val file: FileItem) : ActiveViewer
}

sealed interface UiEffect {
    data class Message(val text: String) : UiEffect
    data class MessageRes(@StringRes val resId: Int, val args: List<Any> = emptyList()) : UiEffect
    data class Error(val text: String) : UiEffect
    data class ErrorRes(@StringRes val resId: Int, val args: List<Any> = emptyList()) : UiEffect
    data class ImportVerdictFeedback(val verdict: ImportVerdict, val filesImported: Long) : UiEffect
    data class OpenStream(val url: String, val mimeType: String) : UiEffect
    data class ShareLogFile(val file: File) : UiEffect
    data class PreviewFeedback(val loaded: Boolean) : UiEffect
}

/** Gabung window chat tanpa menabrakkan msgId lintas topik forum (audit A3). */
internal fun mergeChatWindow(
    existing: List<ChatMessageRow>,
    page: List<ChatMessageRow>,
): List<ChatMessageRow> =
    (existing + page)
        .distinctBy { it.topicId to it.msgId }
        .sortedWith(compareBy({ it.topicId }, { it.msgId }))

class VaultlineViewModel(
    val engine: DriveEngine,
    private val chatDbFile: File? = null,
) : ViewModel() {
    private val _state = MutableStateFlow(MainUiState())
    val state: StateFlow<MainUiState> = _state.asStateFlow()

    private val _effects = MutableSharedFlow<UiEffect>(extraBufferCapacity = 32)
    val effects: SharedFlow<UiEffect> = _effects.asSharedFlow()

    private val backstack = ArrayDeque<AppDestination>()
    private var searchJob: Job? = null

    private var chatStore: ChatStore? = null
    private var chatEngine: ChatSyncEngine? = null
    private var chatSaveService: ChatSaveService? = null
    private var chatWriteService: ChatWriteService? = null
    private var chatMediaEngine: ChatMediaEngine? = null
    private var chatMediaDownloadService: ChatMediaDownloadService? = null
    private var chatMediaFetcher: ChatMediaFetcher? = null
    private var chatPushService: ChatPushService? = null
    @Volatile private var chatAppContext: android.content.Context? = null
    @Volatile private var _navigateChatDeepLink: ((peerKey: String, topicId: Int) -> Unit)? = null
    @Volatile private var pendingChatDeepLink: Pair<String, Int>? = null

    fun bindChatAppContext(context: android.content.Context) {
        chatAppContext = context.applicationContext
    }

    fun bindChatDeepLinkNavigator(navigator: (peerKey: String, topicId: Int) -> Unit) {
        _navigateChatDeepLink = navigator
        pendingChatDeepLink?.let { (peer, topic) ->
            pendingChatDeepLink = null
            navigator(peer, topic)
        }
    }
    private var chatWriteCollectJob: Job? = null
    private var chatAccountId: String? = null
    private var chatLifecycleJob: Job? = null
    private var chatStateCollectJob: Job? = null
    private var chatLastRevision: Long = -1L

    init {
        viewModelScope.launch {
            engine.authState.collect { auth ->
                _state.update { it.copy(authState = auth) }
                syncChatAccount(auth.userId?.toString())
            }
        }
        viewModelScope.launch {
            engine.connectionState.collect { conn ->
                _state.update { it.copy(connectionState = conn) }
            }
        }
        viewModelScope.launch {
            engine.settings.collect { s ->
                _state.update { it.copy(settings = s) }
            }
        }
        viewModelScope.launch {
            engine.events.collect { event ->
                when (event) {
                    is DriveEvent.CatalogChanged -> {
                        refreshHome()
                        refreshFiles()
                    }
                    is DriveEvent.JobStateChanged -> refreshTransfers()
                    is DriveEvent.JobProgress -> _state.update { it.copy(transferJobs = event.jobs) }
                    is DriveEvent.DownloadsChanged -> refreshDownloads()
                    is DriveEvent.BotStatusChanged -> refreshBots()
                    is DriveEvent.SyncStatusChanged -> _state.update { it.copy(syncStatus = event.status) }
                    is DriveEvent.AuthStateChanged -> {
                        val hasCreds = engine.hasApiCredentials()
                        _state.update { it.copy(authState = event.state, hasApiCredentials = hasCreds) }
                    }
                    is DriveEvent.ConnectionStateChanged -> _state.update { it.copy(connectionState = event.state) }
                    is DriveEvent.AllWorkersCooldown -> _effects.tryEmit(UiEffect.MessageRes(R.string.msg_workers_cooldown, listOf(event.retryInSeconds)))
                    is DriveEvent.ClockSkewWarning -> _effects.tryEmit(UiEffect.ErrorRes(R.string.msg_clock_skew, listOf(event.skewSeconds)))
                    is DriveEvent.LowDiskSpace -> _effects.tryEmit(UiEffect.ErrorRes(R.string.msg_low_disk_space))
                    is DriveEvent.UpdateRequired -> _effects.tryEmit(UiEffect.Error(event.reason))
                }
            }
        }
        refreshAll()
    }

    fun emitMessage(text: String) {
        _effects.tryEmit(UiEffect.Message(text))
    }

    fun emitMessageRes(@StringRes resId: Int, vararg args: Any) {
        _effects.tryEmit(UiEffect.MessageRes(resId, args.toList()))
    }

    fun navigateToFilesCategory(category: FileCategory?) {
        backstack.clear()
        _state.update {
            it.copy(
                destination = AppDestination.FILES,
                berkasMode = BerkasMode.FOLDER,
                berkasViaShortcut = false,
                berkasShortcutOrigin = null,
                filesQuickMode = FilesQuickMode.FOLDER,
                categoryFilter = category,
                selectedDetail = null,
                selectedIds = emptySet(),
            )
        }
        refreshFiles()
    }

    /**
     * Buka tab Berkas pada [mode] tertentu. Dipakai alias rute Galeri lama:
     * bila datang dari tab lain, asal dicatat agar back pulang ke sana;
     * bila sudah di Berkas, hanya pane yang berganti.
     */
    private fun openBerkasMode(mode: BerkasMode, viaShortcut: Boolean) {
        val current = _state.value.destination
        if (viaShortcut && current != AppDestination.FILES) {
            backstack.clear()
            _state.update {
                it.copy(
                    destination = AppDestination.FILES,
                    berkasMode = mode,
                    berkasViaShortcut = true,
                    berkasShortcutOrigin = current,
                    selectedDetail = null,
                )
            }
        } else {
            _state.update {
                it.copy(
                    destination = AppDestination.FILES,
                    berkasMode = mode,
                    selectedDetail = null,
                )
            }
        }
        when (mode) {
            BerkasMode.FOLDER -> refreshFiles()
            BerkasMode.GALERI -> refreshGallery()
        }
    }

    /** Ganti pane Berkas dari segmented switcher (selalu aksi manual user). */
    fun setBerkasMode(mode: BerkasMode) {
        if (_state.value.destination == AppDestination.FILES && _state.value.berkasMode == mode) return
        _state.update {
            it.copy(
                berkasMode = mode,
                berkasViaShortcut = false,
                berkasShortcutOrigin = null,
            )
        }
        when (mode) {
            BerkasMode.FOLDER -> refreshFiles()
            BerkasMode.GALERI -> refreshGallery()
        }
    }

    fun setChatFilter(filter: ChatFilter) {
        _state.update { it.copy(chatFilter = filter) }
    }

    fun navigateTo(destination: AppDestination, rootTab: Boolean = false) {
        // Rute Galeri lama (tab/deep-link/saved state) dialihkan ke pane
        // GALERI di dalam tab Berkas terpadu (Stage 1).
        if (destination == AppDestination.GALLERY) {
            openBerkasMode(
                mode = BerkasMode.GALERI,
                viaShortcut = _state.value.destination != AppDestination.FILES,
            )
            return
        }
        val resolved = if (destination == AppDestination.TRANSFERS) AppDestination.HOME else destination
        if (rootTab) {
            backstack.clear()
        } else if (_state.value.destination != resolved) {
            backstack.addLast(_state.value.destination)
        }
        _state.update { it.copy(destination = resolved, selectedDetail = null) }
        when (resolved) {
            AppDestination.HOME -> {
                refreshHome()
                refreshTransfers()
                refreshDownloads()
            }
            AppDestination.FILES -> {
                refreshFiles()
                if (_state.value.berkasMode == BerkasMode.GALERI) refreshGallery()
            }
            AppDestination.CHAT -> {
                refreshChannels()
                ensureChatStarted()
            }
            AppDestination.MUSIC -> Unit
            AppDestination.TRANSFERS -> {
                refreshTransfers()
                refreshDownloads()
            }
            AppDestination.ENCRYPTION -> refreshEncryptionKeys()
            AppDestination.AUTH -> runSafe {
                _state.update { it.copy(hasApiCredentials = engine.hasApiCredentials()) }
            }
            AppDestination.IMPORTER -> runSafe {
                _state.update { it.copy(verificationReport = engine.latestVerificationReport()) }
            }
            AppDestination.BOTS -> refreshBots()
            AppDestination.CHANNELS -> refreshChannels()
            AppDestination.SHARES -> refreshShares()
            AppDestination.SYNC -> refreshSync()
            AppDestination.BACKUP -> refreshBackup()
            AppDestination.TRASH -> refreshTrash()
            AppDestination.CLEANER -> refreshCleaner()
            AppDestination.PROXIES -> refreshProxies()
            AppDestination.DIAGNOSTICS -> refreshDiagnostics()
            else -> Unit
        }
    }

    fun navigateBack(): Boolean {
        if (_state.value.activeViewer != null) {
            closeActiveViewer()
            return true
        }
        if (_state.value.pendingOpenChooser != null) {
            dismissOpenChooser()
            return true
        }
        val noteDirty = _state.value.destination == AppDestination.NOTE_EDITOR &&
            (_state.value.activeNoteName != _state.value.noteOriginalName ||
                _state.value.activeNoteContent != _state.value.noteOriginalContent)
        if (noteDirty) {
            _state.update { it.copy(noteDiscardConfirmPending = true) }
            return true
        }
        if (_state.value.selectedDetail != null) {
            _state.update { it.copy(selectedDetail = null) }
            return true
        }
        if (_state.value.selectedIds.isNotEmpty() && _state.value.destination == AppDestination.FILES) {
            _state.update { it.copy(selectedIds = emptySet()) }
            return true
        }
        if (_state.value.destination == AppDestination.FILES &&
            _state.value.berkasMode == BerkasMode.FOLDER &&
            _state.value.searchQuery.isNotBlank()
        ) {
            _state.update { it.copy(searchQuery = "") }
            refreshFiles()
            return true
        }
        if (_state.value.destination == AppDestination.FILES &&
            _state.value.berkasMode == BerkasMode.FOLDER &&
            _state.value.breadcrumbs.size > 1
        ) {
            _state.update {
                it.copy(
                    breadcrumbs = it.breadcrumbs.dropLast(1),
                    searchQuery = "",
                    filesQuickMode = FilesQuickMode.FOLDER,
                    selectedIds = emptySet(),
                )
            }
            refreshFiles()
            return true
        }
        if (_state.value.destination == AppDestination.FILES) {
            when (
                berkasBackAction(
                    mode = _state.value.berkasMode,
                    viaShortcut = _state.value.berkasViaShortcut,
                    origin = _state.value.berkasShortcutOrigin,
                )
            ) {
                BerkasBackAction.SWITCH_TO_FOLDER -> {
                    _state.update {
                        it.copy(
                            berkasMode = BerkasMode.FOLDER,
                            berkasViaShortcut = false,
                            berkasShortcutOrigin = null,
                        )
                    }
                    refreshFiles()
                    return true
                }
                BerkasBackAction.RETURN_TO_ORIGIN -> {
                    val origin = _state.value.berkasShortcutOrigin ?: AppDestination.HOME
                    _state.update {
                        it.copy(
                            destination = origin,
                            berkasViaShortcut = false,
                            berkasShortcutOrigin = null,
                            selectedDetail = null,
                        )
                    }
                    return true
                }
                BerkasBackAction.FALL_THROUGH -> Unit
            }
        }
        if (_state.value.destination == AppDestination.CHAT &&
            chatBackConsumes(_state.value.chatFilter)
        ) {
            _state.update { it.copy(chatFilter = ChatFilter.ALL) }
            return true
        }
        if (backstack.isNotEmpty()) {
            val prev = backstack.removeLast()
            _state.update { it.copy(destination = prev) }
            return true
        }
        if (_state.value.destination != AppDestination.HOME) {
            _state.update { it.copy(destination = AppDestination.HOME) }
            return true
        }
        return false
    }

    fun refreshAll() {
        refreshHome()
        refreshFiles()
        refreshGallery()
        refreshTransfers()
        refreshChannels()
        refreshBots()
        refreshShares()
        refreshSync()
        refreshTrash()
        refreshCleaner()
        refreshProxies()
        refreshEncryptionKeys()
        runSafe { _state.update { it.copy(hasApiCredentials = engine.hasApiCredentials()) } }
    }

    fun refreshHome() = runSafe {
        if (_state.value.recentFiles.isEmpty()) {
            _state.update { it.copy(homeInitialLoading = true) }
        }
        try {
            val summary = engine.storageSummary()
            val recent = engine.recent()
            val watching = engine.continueWatching()
            _state.update { it.copy(summary = summary, recentFiles = recent, continueWatching = watching) }
        } finally {
            _state.update { it.copy(homeInitialLoading = false) }
        }
    }

    fun pullRefreshHome() = runPullRefresh(AppDestination.HOME) {
        val summary = engine.storageSummary()
        val recent = engine.recent()
        val watching = engine.continueWatching()
        val sync = engine.syncStatus()
        val jobs = engine.jobs()
        val tasks = engine.downloadTasks()
        val torrents = engine.torrents()
        _state.update {
            it.copy(
                summary = summary,
                recentFiles = recent,
                continueWatching = watching,
                syncStatus = sync,
                transferJobs = jobs,
                downloadTasks = tasks,
                torrents = torrents,
            )
        }
    }

    fun pullRefreshFiles() = runPullRefresh(AppDestination.FILES) {
        refreshFilesSuspend()
    }

    fun pullRefreshGallery() = runPullRefresh(AppDestination.GALLERY) {
        val filter = _state.value.galleryFilter
        val page = engine.gallery(offset = 0, limit = GALLERY_PAGE_SIZE, categoryFilter = filter)
        val total = engine.galleryCount(filter)
        _state.update {
            it.copy(
                galleryItems = page.items,
                galleryHasMore = page.nextCursor != null,
                galleryLoadingMore = false,
                galleryTotalCount = total,
            )
        }
    }

    fun pullRefreshTransfers() = runPullRefresh(AppDestination.TRANSFERS) {
        val jobs = engine.jobs()
        val tasks = engine.downloadTasks()
        val torrents = engine.torrents()
        _state.update { it.copy(transferJobs = jobs, downloadTasks = tasks, torrents = torrents) }
    }

    private suspend fun refreshFilesSuspend() {
        val s = _state.value
        if (s.files.isEmpty()) _state.update { it.copy(filesInitialLoading = true) }
        try {
        val parentId = s.breadcrumbs.lastOrNull()?.id
        val (items, cursor) = when {
            s.searchQuery.isNotBlank() -> {
                val p = engine.search(s.searchQuery.trim(), SearchFilter(category = s.categoryFilter, parentId = null))
                p.items to p.nextCursor
            }
            s.filesQuickMode == FilesQuickMode.BOOKMARKS -> {
                val b = engine.bookmarks().filter { s.categoryFilter == null || it.category == s.categoryFilter }
                b to null
            }
            s.filesQuickMode == FilesQuickMode.OFFLINE -> {
                val o = engine.offlinePins().filter { s.categoryFilter == null || it.category == s.categoryFilter }
                o to null
            }
            else -> {
                val p = engine.list(parentId, sort = s.sortSpec, categoryFilter = s.categoryFilter)
                p.items to p.nextCursor
            }
        }
        val folders = engine.list(null, limit = 200).items.filter { it.isFolder }
        _state.update { it.copy(files = items, filesCursor = cursor, availableFolders = folders) }
        } finally {
            _state.update { it.copy(filesInitialLoading = false) }
        }
    }

    fun refreshFiles() = runSafe {
        refreshFilesSuspend()
    }

    fun onSearchQueryChanged(query: String) {
        _state.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(180L)
            refreshFiles()
        }
    }

    fun onQuickModeChanged(mode: FilesQuickMode) {
        _state.update { it.copy(filesQuickMode = mode, selectedIds = emptySet()) }
        refreshFiles()
    }

    fun onCategoryFilter(category: FileCategory?) {
        _state.update { it.copy(categoryFilter = category) }
        refreshFiles()
    }

    fun onSortChanged(sortSpec: SortSpec) {
        _state.update { it.copy(sortSpec = sortSpec) }
        refreshFiles()
    }

    fun toggleGridView() {
        _state.update { it.copy(isGridView = !it.isGridView) }
    }

    fun openFolder(folder: FileItem) {
        _state.update {
            it.copy(
                breadcrumbs = it.breadcrumbs + FolderCrumb(folder.id, folder.name),
                searchQuery = "",
                filesQuickMode = FilesQuickMode.FOLDER,
                selectedIds = emptySet(),
            )
        }
        refreshFiles()
    }

    fun jumpToCrumb(index: Int) {
        val current = _state.value.breadcrumbs
        if (index !in current.indices) return
        _state.update {
            it.copy(
                breadcrumbs = current.take(index + 1),
                searchQuery = "",
                filesQuickMode = FilesQuickMode.FOLDER,
                selectedIds = emptySet(),
            )
        }
        refreshFiles()
    }

    fun toggleSelection(fileId: String) {
        _state.update {
            val next = if (fileId in it.selectedIds) it.selectedIds - fileId else it.selectedIds + fileId
            it.copy(selectedIds = next)
        }
    }

    fun clearSelection() {
        _state.update { it.copy(selectedIds = emptySet()) }
    }

    fun showFileDetail(fileId: String) = runSafe {
        val detail = engine.getDetail(fileId)
        _state.update { it.copy(selectedDetail = detail) }
    }

    fun dismissFileDetail() {
        _state.update { it.copy(selectedDetail = null) }
    }

    fun createFolder(name: String) = runSafeRes(R.string.msg_folder_created) {
        val parentId = _state.value.breadcrumbs.lastOrNull()?.id
        engine.createFolder(parentId, name)
        refreshFiles()
    }

    fun openNewNoteEditor() {
        val parentId = _state.value.breadcrumbs.lastOrNull()?.id
        _state.update {
            it.copy(
                activeNoteFileId = null,
                activeNoteParentId = parentId,
                activeNoteName = "note.md",
                activeNoteContent = "# New Note\n\n",
                noteOriginalName = "note.md",
                noteOriginalContent = "# New Note\n\n",
                noteDiscardConfirmPending = false,
                isNotePreviewMode = false,
            )
        }
        navigateTo(AppDestination.NOTE_EDITOR)
    }

    fun openExistingNote(item: FileItem) = runSafe {
        val content = engine.readNoteContent(item.id) ?: ""
        _state.update {
            it.copy(
                activeNoteFileId = item.id,
                activeNoteParentId = item.parentId,
                activeNoteName = item.name,
                activeNoteContent = content,
                noteOriginalName = item.name,
                noteOriginalContent = content,
                noteDiscardConfirmPending = false,
                isNotePreviewMode = false,
                selectedDetail = null,
            )
        }
        navigateTo(AppDestination.NOTE_EDITOR)
    }

    fun updateNoteDraft(name: String, content: String) {
        _state.update { it.copy(activeNoteName = name, activeNoteContent = content) }
    }

    fun toggleNotePreview() {
        _state.update { it.copy(isNotePreviewMode = !it.isNotePreviewMode) }
    }

    fun saveActiveNote() = runSafeRes(R.string.msg_note_saved) {
        val s = _state.value
        engine.saveNote(s.activeNoteParentId, s.activeNoteName, s.activeNoteContent, s.activeNoteFileId)
        _state.update {
            it.copy(
                noteOriginalName = s.activeNoteName,
                noteOriginalContent = s.activeNoteContent,
                noteDiscardConfirmPending = false,
            )
        }
        navigateBack()
        refreshFiles()
    }

    fun dismissNoteDiscardConfirm() {
        _state.update { it.copy(noteDiscardConfirmPending = false) }
    }

    fun confirmDiscardNoteAndBack() {
        _state.update {
            it.copy(
                noteDiscardConfirmPending = false,
                noteOriginalName = it.activeNoteName,
                noteOriginalContent = it.activeNoteContent,
            )
        }
        navigateBack()
    }

    fun renameFile(fileId: String, newName: String) = runSafeRes(R.string.msg_renamed) {
        engine.rename(fileId, newName)
        _state.update { it.copy(selectedDetail = null, selectedIds = emptySet()) }
        refreshFiles()
    }

    fun moveItems(ids: List<String>, targetParentId: String?) = runSafeRes(R.string.msg_moved) {
        engine.moveItems(ids, targetParentId)
        _state.update { it.copy(selectedIds = emptySet(), selectedDetail = null) }
        refreshFiles()
    }

    fun copyItems(ids: List<String>, targetParentId: String?) = runSafeRes(R.string.msg_copied_items) {
        engine.copyItems(ids, targetParentId)
        _state.update { it.copy(selectedIds = emptySet(), selectedDetail = null) }
        refreshFiles()
    }

    fun trashSelected() = runSafeRes(R.string.msg_moved_trash) {
        val ids = _state.value.selectedIds.toList()
        if (ids.isEmpty()) return@runSafeRes
        engine.trash(ids)
        _state.update { it.copy(selectedIds = emptySet()) }
        refreshFiles()
    }

    fun trashItem(fileId: String) = runSafeRes(R.string.msg_moved_trash) {
        engine.trash(listOf(fileId))
        _state.update { it.copy(selectedDetail = null) }
        refreshFiles()
    }

    fun restoreItem(fileId: String) = runSafeRes(R.string.msg_restored) {
        engine.restore(listOf(fileId))
        refreshTrash()
        refreshFiles()
        refreshHome()
    }

    fun purgeItem(fileId: String) = runSafeRes(R.string.msg_queued_purge) {
        engine.purge(listOf(fileId))
        refreshTrash()
    }

    fun cancelPurge(channelId: Long, messageId: Int) = runSafeRes(R.string.msg_purge_cancelled) {
        engine.cancelPurge(channelId, messageId)
        refreshTrash()
    }

    fun toggleBookmark(item: FileItem) = runSafe {
        engine.setBookmark(item.id, !item.bookmarked)
        refreshFiles()
        refreshGallery()
        refreshHome()
        _state.value.selectedDetail?.let { if (it.item.id == item.id) showFileDetail(item.id) }
    }

    fun toggleOfflinePin(item: FileItem) = runSafe {
        engine.setOfflinePin(item.id, !item.offline)
        refreshFiles()
        refreshGallery()
        refreshHome()
        refreshTrash()
        _state.value.selectedDetail?.let { if (it.item.id == item.id) showFileDetail(item.id) }
    }

    fun openExternalStream(item: FileItem) = runSafe {
        val url = engine.createStreamUrl(item.id, _state.value.settings.streamTokenTtlSeconds)
        _effects.tryEmit(UiEffect.OpenStream(url, MediaMimeHelper.resolveMime(item.name, item.mimeType)))
    }

    fun thumbsDir(): File = engine.thumbsCacheDir()

    fun dismissOpenChooser() {
        _state.update { it.copy(pendingOpenChooser = null) }
    }

    fun openFileSmart(item: FileItem, contextImages: List<FileItem> = emptyList()) {
        if (item.isFolder) {
            openFolder(item)
            navigateTo(AppDestination.FILES, rootTab = true)
            return
        }
        if (_state.value.settings.fileOpenMode == FileOpenMode.ASK) {
            _state.update { it.copy(pendingOpenChooser = item to contextImages, selectedDetail = null) }
        } else {
            openFileInApp(item, contextImages)
        }
    }

    fun openFileInApp(item: FileItem, contextImages: List<FileItem> = emptyList()) = runSafe {
        if (item.isFolder) return@runSafe
        val kind = MediaMimeHelper.viewerKindFor(item)
        val viewer = when (kind) {
            ViewerKind.VIDEO -> {
                val url = engine.createStreamUrl(item.id, _state.value.settings.streamTokenTtlSeconds)
                ActiveViewer.Media(item, url, isAudioOnly = false)
            }
            ViewerKind.AUDIO -> {
                val url = engine.createStreamUrl(item.id, _state.value.settings.streamTokenTtlSeconds)
                ActiveViewer.Media(item, url, isAudioOnly = true)
            }
            ViewerKind.IMAGE -> {
                val gallery = contextImages.filter {
                    !it.isFolder && MediaMimeHelper.viewerKindFor(it) == ViewerKind.IMAGE
                }.ifEmpty { listOf(item) }
                val idx = gallery.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                ActiveViewer.ImageGallery(gallery, idx)
            }
            ViewerKind.PDF -> ActiveViewer.Pdf(item)
            ViewerKind.TEXT -> ActiveViewer.Text(item)
            ViewerKind.ARCHIVE_DOC, ViewerKind.OTHER -> ActiveViewer.ArchiveDoc(item)
        }
        val previous = _state.value.activeViewer
        if (previous is ActiveViewer.Media && previous.streamUrl != (viewer as? ActiveViewer.Media)?.streamUrl) {
            engine.revokeStreamUrl(previous.streamUrl)
        }
        _state.update { it.copy(activeViewer = viewer, pendingOpenChooser = null, selectedDetail = null) }
    }

    fun closeActiveViewer() {
        val current = _state.value.activeViewer ?: return
        _state.update { it.copy(activeViewer = null, thumbnailVersion = it.thumbnailVersion + 1) }
        if (current is ActiveViewer.Media) {
            runSafe {
                engine.revokeStreamUrl(current.streamUrl)
                if (_state.value.settings.clearStreamCacheOnClose) {
                    engine.clearStreamCacheForFile(current.file.id)
                }
            }
        }
        refreshHome()
        refreshGallery()
    }

    fun saveViewPosition(fileId: String, positionMs: Long, durationMs: Long) = runSafe {
        engine.setViewState(fileId, positionMs, durationMs)
    }

    fun saveEditedTextDirect(item: FileItem, content: String) = runSafeRes(R.string.msg_note_saved) {
        engine.saveNote(item.parentId, item.name, content, item.id)
        refreshFiles()
    }

    fun fetchPreview(item: FileItem) = runSafe {
        val file = ThumbnailPipeline.fetchExplicitPreview(engine, item.id)
        if (file != null) {
            _state.update { it.copy(thumbnailVersion = it.thumbnailVersion + 1) }
            _effects.tryEmit(UiEffect.PreviewFeedback(true))
            refreshCleaner()
        } else {
            _effects.tryEmit(UiEffect.PreviewFeedback(false))
        }
    }

    fun setCoverThumbnail(item: FileItem, sourceFile: File) = runSafeRes(R.string.msg_cover_updated) {
        val generated = ThumbnailPipeline.generateFromLocalFile(sourceFile, item.name, item.mimeType)
        if (generated != null) {
            ThumbnailPipeline.saveThumbBytes(engine, item.id, generated.jpegBytes)
            _state.update { it.copy(thumbnailVersion = it.thumbnailVersion + 1) }
            refreshCleaner()
        }
    }

    fun onThumbnailSaved() {
        _state.update { it.copy(thumbnailVersion = it.thumbnailVersion + 1) }
        refreshCleaner()
    }

    fun enqueueUpload(uri: String, name: String, sizeBytes: Long) = runSafeRes(R.string.msg_upload_queued) {
        val parentId = _state.value.breadcrumbs.lastOrNull()?.id
        engine.enqueueUpload(uri, name, sizeBytes, parentId)
        refreshTransfers()
    }

    fun enqueueDownload(item: FileItem, targetUri: String) = runSafeRes(R.string.msg_download_queued) {
        engine.enqueueDownload(item.id, targetUri)
        refreshTransfers()
    }

    fun pauseJob(jobId: String) = runSafe { engine.pauseJob(jobId, PauseReason.USER); refreshTransfers() }
    fun resumeJob(jobId: String) = runSafe { engine.resumeJob(jobId); refreshTransfers() }
    fun cancelJob(jobId: String) = runSafe { engine.cancelJob(jobId); refreshTransfers() }
    fun retryJob(jobId: String) = runSafe { engine.retryJob(jobId); refreshTransfers() }

    fun refreshGallery() = runSafe {
        val filter = _state.value.galleryFilter
        if (_state.value.galleryItems.isEmpty()) {
            _state.update { it.copy(galleryInitialLoading = true) }
        }
        try {
            val page = engine.gallery(offset = 0, limit = GALLERY_PAGE_SIZE, categoryFilter = filter)
            val total = engine.galleryCount(filter)
            _state.update {
                it.copy(
                    galleryItems = page.items,
                    galleryHasMore = page.nextCursor != null,
                    galleryLoadingMore = false,
                    galleryFetchedCount = page.items.size,
                    galleryTotalCount = total,
                )
            }
        } finally {
            _state.update { it.copy(galleryInitialLoading = false) }
        }
    }

    fun setGalleryFilter(category: FileCategory?) {
        val normalized = if (category == FileCategory.IMAGE || category == FileCategory.VIDEO) category else null
        if (_state.value.galleryFilter == normalized) return
        _state.update { it.copy(galleryFilter = normalized) }
        refreshGallery()
    }

    fun loadMoreGallery() {
        val s = _state.value
        if (s.galleryLoadingMore || !s.galleryHasMore) return
        _state.update { it.copy(galleryLoadingMore = true) }
        viewModelScope.launch {
            runCatching {
                val offset = s.galleryFetchedCount
                val page = engine.gallery(offset = offset, limit = GALLERY_PAGE_SIZE, categoryFilter = s.galleryFilter)
                _state.update { cur ->
                    if (cur.galleryFilter != s.galleryFilter) {
                        cur.copy(galleryLoadingMore = false)
                    } else {
                        val existing = cur.galleryItems.mapTo(HashSet(cur.galleryItems.size)) { it.id }
                        val appended = page.items.filter { it.id !in existing }
                        cur.copy(
                            galleryItems = cur.galleryItems + appended,
                            galleryHasMore = page.items.isNotEmpty() && page.nextCursor != null,
                            galleryLoadingMore = false,
                            galleryFetchedCount = cur.galleryFetchedCount + page.items.size,
                        )
                    }
                }
            }.onFailure {
                _state.update { it.copy(galleryLoadingMore = false) }
            }
        }
    }

    fun refreshTransfers() = runSafe {
        val jobs = engine.jobs()
        val tasks = engine.downloadTasks()
        val torrents = engine.torrents()
        _state.update { it.copy(transferJobs = jobs, downloadTasks = tasks, torrents = torrents) }
    }

    fun saveApiCredentials(apiIdText: String, apiHash: String, useTestDc: Boolean) = runSafeRes(R.string.msg_api_creds_sealed) {
        val parsed = apiIdText.trim().toIntOrNull()
            ?: throw IllegalArgumentException("API ID must be numeric")
        engine.saveApiCredentials(parsed, apiHash, useTestDc)
        _state.update { it.copy(hasApiCredentials = true) }
    }

    fun setTestDcEnabled(enabled: Boolean) = runSafeRes(
        if (enabled) R.string.msg_switched_test_dc else R.string.msg_switched_prod_dc,
    ) {
        engine.setTestDcEnabled(enabled)
        if (_state.value.destination == AppDestination.DIAGNOSTICS) {
            refreshDiagnostics()
        }
    }

    fun startQrLogin() = runSafe { engine.startQrLogin() }
    fun cancelQrLogin() = runSafe { engine.cancelQrLogin() }
    fun sendLoginCode(phone: String) = runSafe { engine.sendCode(phone) }
    fun resendLoginCode() = runSafe { engine.resendCode() }
    fun submitOtp(code: String) = runSafe { engine.submitCode(code) }
    fun submit2fa(password: String) = runSafe { engine.submitPassword(password.toCharArray()) }
    fun finishAuthSetup() = runSafe { engine.completeChannelSetup() }
    fun logout() = runSafeRes(R.string.msg_signed_out) { engine.logout() }

    fun importDump(sourceFile: File) = runSafe {
        _state.update { it.copy(isLoading = true, progressMessage = "Importing dump file…") }
        try {
            val report = engine.importDump(sourceFile)
            _state.update { it.copy(importReport = report) }
            refreshHome()
            refreshFiles()
            refreshChannels()
            _effects.tryEmit(UiEffect.ImportVerdictFeedback(report.verdict, report.filesImported))
        } finally {
            _state.update { it.copy(isLoading = false, progressMessage = null) }
        }
    }

    fun importFromPostgres(connectionUri: String, userIdFilterText: String) = runSafe {
        val uid = userIdFilterText.trim().takeIf { it.isNotEmpty() }?.toLongOrNull()
        _state.update { it.copy(isLoading = true, progressMessage = "Connecting to PostgreSQL…") }
        try {
            val report = engine.importFromPostgres(
                connectionUri = connectionUri,
                selectedUserId = uid,
                onProgress = { msg -> _state.update { it.copy(progressMessage = msg) } },
            )
            _state.update { it.copy(importReport = report) }
            refreshHome()
            refreshFiles()
            refreshChannels()
            _effects.tryEmit(UiEffect.ImportVerdictFeedback(report.verdict, report.filesImported))
        } finally {
            _state.update { it.copy(isLoading = false, progressMessage = null) }
        }
    }

    fun verifySamples() = runSafe {
        _state.update { it.copy(isLoading = true, progressMessage = "Verifying samples…") }
        try {
            val report = engine.verifySample(sampleCount = 10)
            _state.update { it.copy(verificationReport = report) }
            _effects.tryEmit(UiEffect.MessageRes(if (report.passed) R.string.msg_samples_passed else R.string.msg_samples_issues))
        } finally {
            _state.update { it.copy(isLoading = false, progressMessage = null) }
        }
    }

    fun backfillPartSizes() = runSafe {
        val count = engine.backfillPartSizes()
        _effects.tryEmit(UiEffect.MessageRes(R.string.msg_backfilled_parts, listOf(count)))
    }

    fun refreshBots() = runSafe { _state.update { it.copy(bots = engine.bots()) } }
    fun addBot(token: String, preset: BotPreset) = runSafeRes(R.string.msg_bot_added) {
        engine.addBot(token, preset)
        refreshBots()
    }
    fun removeBot(botId: Long) = runSafeRes(R.string.msg_bot_removed) {
        engine.removeBot(botId)
        refreshBots()
    }
    fun applyBotPreset(preset: BotPreset) = runSafeRes(R.string.msg_preset_applied) {
        engine.setBotPreset(preset)
        refreshBots()
    }
    fun updateBotRate(intervalMs: Long, burst: Int, maxParallel: Int) = runSafeRes(R.string.msg_rate_updated) {
        engine.updateBotRate(null, intervalMs, burst, maxParallel)
        refreshBots()
    }
    fun botHealthCheck() = runSafeRes(R.string.msg_health_check_done) {
        _state.update { it.copy(bots = engine.botHealthCheck()) }
    }

    fun refreshChannels() = runSafe { _state.update { it.copy(channels = engine.channels()) } }
    fun createChannel(title: String, prefix: String, asIndex: Boolean, makePrimary: Boolean = false) = runSafeRes(R.string.msg_channel_created) {
        require(title.isNotBlank()) { "Channel title cannot be empty" }
        engine.createChannel(title, prefix, asIndex, makePrimary)
        refreshChannels()
        refreshHome()
        refreshSync()
    }
    fun selectChannel(channelId: Long) = runSafeRes(R.string.msg_channel_selected) {
        engine.selectChannel(channelId)
        refreshChannels()
        refreshHome()
    }
    fun setIndexChannel(channelId: Long) = runSafeRes(R.string.msg_index_channel_updated) {
        engine.setIndexChannel(channelId)
        refreshChannels()
        refreshSync()
    }
    fun toggleRollover(channel: ChannelItem, enabled: Boolean, threshold: Int = channel.partLimitThreshold) = runSafe {
        engine.setAutoRollover(channel.channelId, enabled, threshold)
        refreshChannels()
    }

    fun refreshShares() = runSafe { _state.update { it.copy(shares = engine.shares()) } }
    fun revokeShare(shareId: String) = runSafeRes(R.string.msg_share_revoked) {
        engine.revokeShare(shareId)
        refreshShares()
    }

    fun refreshSync() = runSafe {
        _state.update { it.copy(syncStatus = engine.syncStatus(), syncOutbox = engine.syncOutbox()) }
    }
    fun syncNow() = runSafeRes(R.string.msg_sync_refreshed) {
        val status = engine.syncNow()
        _state.update { it.copy(syncStatus = status, syncOutbox = engine.syncOutbox()) }
    }
    fun exportSnapshotToFile(targetFile: File, onReady: (File) -> Unit) = runSafe {
        engine.exportSnapshot(targetFile)
        onReady(targetFile)
    }
    fun importSnapshot(sourceFile: File) = runSafe {
        try {
            val ops = engine.importSnapshot(sourceFile)
            _effects.tryEmit(UiEffect.MessageRes(R.string.msg_snapshot_loaded, listOf(ops)))
            refreshSync()
            refreshHome()
            refreshFiles()
            refreshChannels()
        } finally {
            runCatching { sourceFile.delete() }
        }
    }

    fun refreshBackup() = runSafe { _state.update { it.copy(backupRules = engine.backupRules()) } }
    fun addBackupRule(
        folderUri: String,
        exclusionsCsv: String,
        wifiOnly: Boolean,
        chargingOnly: Boolean,
        folderTemplate: String = "Backups/{device}/{yyyy}/{mm}",
        sortByMime: Boolean = false,
    ) = runSafeRes(R.string.msg_backup_rule_saved) {
        val globs = exclusionsCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val safeTemplate = folderTemplate.trim().ifBlank { "Backups/{device}/{yyyy}/{mm}" }
        engine.upsertBackupRule(
            BackupRule(
                id = Uuids.randomString(),
                folderUri = folderUri.trim(),
                targetParentId = null,
                wifiOnly = wifiOnly,
                chargingOnly = chargingOnly,
                exclusions = globs,
                folderTemplate = safeTemplate,
                sortByMime = sortByMime,
            ),
        )
        refreshBackup()
    }
    fun toggleBackupRule(rule: BackupRule) = runSafe {
        engine.upsertBackupRule(rule.copy(enabled = !rule.enabled))
        refreshBackup()
    }
    fun deleteBackupRule(ruleId: String) = runSafeRes(R.string.msg_backup_rule_deleted) {
        engine.deleteBackupRule(ruleId)
        refreshBackup()
    }
    fun runBackupNow(context: Context) = runSafe {
        val summary = BackupExecutor.runRules(context, engine, force = true)
        refreshBackup()
        refreshTransfers()
        refreshHome()
        when {
            summary.skippedUnauthenticated -> _effects.tryEmit(UiEffect.MessageRes(R.string.backup_auth_required))
            else -> _effects.tryEmit(
                UiEffect.MessageRes(
                    R.string.backup_ran_result,
                    listOf(summary.queuedUploads, summary.skippedDuplicates),
                ),
            )
        }
    }

    fun refreshTrash() = runSafe {
        _state.update {
            it.copy(
                trashItems = engine.trashList(),
                pendingDeletes = engine.pendingDeletes(),
                offlinePins = engine.offlinePins(),
            )
        }
    }

    fun refreshCleaner() = runSafe {
        _state.update { it.copy(cacheStats = engine.cacheStats()) }
    }
    fun clearCache(categories: Set<CacheCategory>, includePinned: Boolean = false) = runSafeRes(R.string.msg_cache_cleared) {
        engine.clearCache(categories, includePinned)
        if (CacheCategory.THUMBNAIL in categories) {
            ThumbnailPipeline.clearMemoryCache()
        }
        _state.update { it.copy(thumbnailVersion = it.thumbnailVersion + 1) }
        refreshCleaner()
    }
    fun clearAllCache(includePinned: Boolean = false) = runSafeRes(R.string.msg_cache_cleared) {
        engine.clearCache(CacheCategory.entries.toSet(), includePinned)
        ThumbnailPipeline.clearMemoryCache()
        _state.update { it.copy(thumbnailVersion = it.thumbnailVersion + 1) }
        refreshCleaner()
    }

    fun refreshProxies() = runSafe { _state.update { it.copy(proxies = engine.proxies()) } }
    fun upsertProxy(proxy: ProxyItem, secret: String? = null) = runSafeRes(R.string.msg_proxy_saved) {
        engine.upsertProxy(proxy, secret)
        refreshProxies()
    }
    fun deleteProxy(proxyId: String) = runSafeRes(R.string.msg_proxy_deleted) {
        engine.deleteProxy(proxyId)
        refreshProxies()
    }
    fun probeProxy(proxy: ProxyItem) = runSafe {
        val res = engine.probeProxy(proxy)
        _state.update { it.copy(lastProbeResult = res) }
        refreshProxies()
    }

    fun updateSettings(transform: (AppSettingsSnapshot) -> AppSettingsSnapshot) = runSafe {
        engine.updateSettings(transform)
    }

    fun refreshDiagnostics() = runSafe {
        val checks = engine.selfCheck()
        _state.update { it.copy(selfChecks = checks, logLines = engine.logger.snapshot().takeLast(200)) }
    }

    fun clearLogs() {
        engine.logger.clear()
        _state.update { it.copy(logLines = emptyList()) }
        _effects.tryEmit(UiEffect.MessageRes(R.string.msg_logs_cleared))
    }

    fun exportRedactedLogs(targetDir: File) = runSafe {
        val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            targetDir.mkdirs()
            val out = File(targetDir, "vaultline-diagnostics-${System.currentTimeMillis()}.log")
            out.writeText(engine.logger.exportText())
            out
        }
        _effects.tryEmit(UiEffect.ShareLogFile(file))
    }

    fun refreshDownloads() = runSafe {
        val tasks = engine.downloadTasks()
        val list = engine.torrents()
        _state.update { it.copy(downloadTasks = tasks, torrents = list) }
    }

    fun setAddDownloadDialogVisible(visible: Boolean) {
        _state.update {
            it.copy(
                showAddDownloadDialog = visible,
                pendingIncomingMagnet = if (!visible) null else it.pendingIncomingMagnet,
                pendingIncomingTorrentBytes = if (!visible) null else it.pendingIncomingTorrentBytes,
                pendingIncomingTorrentName = if (!visible) null else it.pendingIncomingTorrentName,
            )
        }
    }

    fun stageIncomingMagnet(magnetUri: String) {
        _state.update {
            it.copy(
                pendingIncomingMagnet = magnetUri,
                pendingIncomingTorrentBytes = null,
                pendingIncomingTorrentName = null,
                showAddDownloadDialog = true,
                destination = AppDestination.HOME,
            )
        }
        refreshDownloads()
    }

    fun stageIncomingTorrent(name: String, bytes: ByteArray) {
        _state.update {
            it.copy(
                pendingIncomingMagnet = null,
                pendingIncomingTorrentBytes = bytes,
                pendingIncomingTorrentName = name,
                showAddDownloadDialog = true,
                destination = AppDestination.HOME,
            )
        }
        refreshDownloads()
    }

    fun enqueueHttpDownload(
        url: String,
        connections: Int,
        allowLan: Boolean,
        expectedChecksum: String?,
        autoUpload: Boolean,
        deleteLocalAfterUpload: Boolean,
        directPipe: Boolean,
        folderTemplate: String,
        sortByMime: Boolean,
    ) = runSafeRes(R.string.msg_http_queued) {
        val activeKeyId = _state.value.encryptionKeys.firstOrNull { it.isActiveForNewUploads }?.keyId
        engine.enqueueHttpDownload(
            url = url,
            connections = connections,
            allowLan = allowLan,
            expectedChecksum = expectedChecksum,
            checksumAlg = if (expectedChecksum.isNullOrBlank()) null else "SHA-256",
            autoUpload = autoUpload,
            deleteLocalAfterUpload = deleteLocalAfterUpload,
            directPipe = directPipe,
            encryptTde1KeyId = activeKeyId,
            folderTemplate = folderTemplate,
            sortByMime = sortByMime,
        )
        setAddDownloadDialogVisible(false)
        refreshDownloads()
    }

    fun pauseDownloadTask(taskId: String) = runSafe {
        engine.pauseDownloadTask(taskId)
        refreshDownloads()
    }

    fun resumeDownloadTask(taskId: String) = runSafe {
        engine.resumeDownloadTask(taskId)
        refreshDownloads()
    }

    fun cancelDownloadTask(taskId: String) = runSafe {
        engine.cancelDownloadTask(taskId)
        refreshDownloads()
    }

    fun enqueueMagnet(
        magnetUri: String,
        sequential: Boolean,
        autoStopSeeding: Boolean,
        autoUpload: Boolean,
        deleteLocalAfterUpload: Boolean,
        folderTemplate: String,
        sortByMime: Boolean,
    ) = runSafeRes(R.string.msg_magnet_added) {
        val activeKeyId = _state.value.encryptionKeys.firstOrNull { it.isActiveForNewUploads }?.keyId
        engine.enqueueMagnet(
            magnetUri = magnetUri,
            sequential = sequential,
            autoStopSeeding = autoStopSeeding,
            autoUpload = autoUpload,
            deleteLocalAfterUpload = deleteLocalAfterUpload,
            encryptTde1KeyId = activeKeyId,
            folderTemplate = folderTemplate,
            sortByMime = sortByMime,
        )
        setAddDownloadDialogVisible(false)
        refreshDownloads()
    }

    fun enqueueTorrentBytes(
        bytes: ByteArray,
        sequential: Boolean,
        autoStopSeeding: Boolean,
        autoUpload: Boolean,
        deleteLocalAfterUpload: Boolean,
        folderTemplate: String,
        sortByMime: Boolean,
    ) = runSafeRes(R.string.msg_torrent_started) {
        val activeKeyId = _state.value.encryptionKeys.firstOrNull { it.isActiveForNewUploads }?.keyId
        engine.enqueueTorrentBytes(
            bytes = bytes,
            sequential = sequential,
            autoStopSeeding = autoStopSeeding,
            autoUpload = autoUpload,
            deleteLocalAfterUpload = deleteLocalAfterUpload,
            encryptTde1KeyId = activeKeyId,
            folderTemplate = folderTemplate,
            sortByMime = sortByMime,
        )
        setAddDownloadDialogVisible(false)
        refreshDownloads()
    }

    fun setTorrentFilePriority(torrentId: String, fileIndex: Int, priority: TorrentFilePriority) = runSafe {
        engine.setTorrentFilePriority(torrentId, fileIndex, priority)
        refreshDownloads()
    }

    fun pauseTorrent(torrentId: String) = runSafeRes(R.string.msg_torrent_paused) {
        engine.pauseTorrent(torrentId)
        refreshDownloads()
    }

    fun resumeTorrent(torrentId: String) = runSafe {
        val ok = engine.resumeTorrent(torrentId)
        _effects.tryEmit(UiEffect.MessageRes(if (ok) R.string.msg_torrent_resumed else R.string.msg_torrent_resume_unavailable))
        refreshDownloads()
    }

    fun cancelTorrent(torrentId: String) = runSafeRes(R.string.msg_torrent_cancelled) {
        engine.cancelTorrent(torrentId)
        refreshDownloads()
    }

    fun syncAccountChannels() {
        if (_state.value.isSyncingChannels || _state.value.isScanningAllChannels) return
        viewModelScope.launch {
            _state.update { it.copy(isSyncingChannels = true, channelDiscoveryError = null, channelSyncStatus = null) }
            try {
                val result = engine.syncAccountChannels(includeArchived = true)
                val statusMsg = "Found ${result.discoveredCount} channel(s) (${result.addedCount} new, ${result.creatorCount} created)"
                _state.update {
                    it.copy(
                        channels = result.channels,
                        channelMeta = it.channelMeta + result.metadata,
                        isSyncingChannels = false,
                        channelSyncStatus = statusMsg,
                        channelDiscoveryError = null,
                    )
                }
                _effects.tryEmit(UiEffect.Message(statusMsg))
            } catch (t: Throwable) {
                val formatted = AuthErrorFormatter.format(t, "Sync account channels")
                _state.update { it.copy(isSyncingChannels = false, channelDiscoveryError = formatted) }
                _effects.tryEmit(UiEffect.Error(formatted))
            }
        }
    }

    fun scanAllChannels() {
        if (_state.value.isScanningAllChannels || _state.value.isSyncingChannels) return
        viewModelScope.launch {
            _state.update { it.copy(isScanningAllChannels = true, channelDiscoveryError = null, channelSyncStatus = null) }
            try {
                val discovery = engine.syncAccountChannels(includeArchived = true)
                _state.update {
                    it.copy(
                        channels = discovery.channels,
                        channelMeta = it.channelMeta + discovery.metadata,
                    )
                }
                val report = engine.scanAllChannels(
                    maxPagesPerChannel = 3,
                    pageSize = 50,
                    syncFirst = false,
                    includeArchived = true,
                )
                val statusMsg = "Scanned ${report.channelsScanned}/${report.channelsDiscovered} channel(s) · ${report.totalGroupsFound} unindexed item(s) found"
                _state.update {
                    it.copy(
                        isScanningAllChannels = false,
                        lastAllChannelsReport = report,
                        channelSyncStatus = statusMsg,
                        channelDiscoveryError = null,
                        scanChannelId = if (report.candidates.isNotEmpty()) ALL_CHANNELS_SCAN_ID else it.scanChannelId,
                        scanChannelTitle = if (report.candidates.isNotEmpty()) "All Channels (${report.channelsScanned})" else it.scanChannelTitle,
                        scanCandidates = if (report.candidates.isNotEmpty()) report.candidates else it.scanCandidates,
                        scanCursor = null,
                        scanError = null,
                    )
                }
                _effects.tryEmit(UiEffect.Message(statusMsg))
            } catch (t: Throwable) {
                val formatted = AuthErrorFormatter.format(t, "Scan all channels")
                _state.update { it.copy(isScanningAllChannels = false, channelDiscoveryError = formatted) }
                _effects.tryEmit(UiEffect.Error(formatted))
            }
        }
    }

    fun dismissAllChannelsReport() {
        _state.update { it.copy(lastAllChannelsReport = null) }
    }

    fun openChannelScanner(channelId: Long) {
        val title = _state.value.channels.firstOrNull { it.channelId == channelId }?.title
        _state.update {
            it.copy(
                scanChannelId = channelId,
                scanChannelTitle = title,
                scanCandidates = emptyList(),
                scanCursor = null,
                scanError = null,
                isScanningChannel = false,
            )
        }
        runSafe {
            val cursor = engine.channelScanCursor(channelId)
            _state.update { it.copy(scanCursor = cursor) }
        }
    }

    fun closeChannelScanner() {
        _state.update { it.copy(scanChannelId = null, scanChannelTitle = null, scanError = null, isScanningChannel = false) }
    }

    fun scanNextChannelPage(channelId: Long, scanFromNewest: Boolean = false) {
        if (channelId == ALL_CHANNELS_SCAN_ID || _state.value.isScanningChannel) return
        viewModelScope.launch {
            _state.update { it.copy(isScanningChannel = true, scanError = null) }
            try {
                val (groups, cursor) = engine.scanChannel(
                    channelId = channelId,
                    maxPages = 3,
                    pageSize = 50,
                    scanFromNewest = scanFromNewest,
                )
                _state.update { current ->
                    val merged = LinkedHashMap<String, ScanCandidateGroup>()
                    for (g in current.scanCandidates) merged[g.groupId] = g
                    for (g in groups) merged[g.groupId] = g
                    current.copy(
                        scanCandidates = merged.values.toList(),
                        scanCursor = cursor,
                        scanError = null,
                        isScanningChannel = false,
                    )
                }
            } catch (t: Throwable) {
                val formatted = AuthErrorFormatter.format(t, "Scan channel")
                _state.update { it.copy(isScanningChannel = false, scanError = formatted) }
                _effects.tryEmit(UiEffect.Error(formatted))
            }
        }
    }

    companion object {
        const val ALL_CHANNELS_SCAN_ID: Long = -1L
    }

    fun toggleScanCandidate(groupId: String) {
        _state.update { st ->
            st.copy(scanCandidates = st.scanCandidates.map { if (it.groupId == groupId) it.copy(selected = !it.selected) else it })
        }
    }

    fun setAllScanCandidatesSelected(selected: Boolean) {
        _state.update { st ->
            st.copy(scanCandidates = st.scanCandidates.map { it.copy(selected = selected) })
        }
    }

    fun importSelectedScannedGroups() = runSafe {
        val selected = _state.value.scanCandidates.filter { it.selected }
        val count = engine.importScannedGroups(selected, parentId = null)
        _state.update { it.copy(scanCandidates = it.scanCandidates.filterNot { g -> g.selected }) }
        _effects.tryEmit(UiEffect.MessageRes(R.string.msg_imported_channel_items, listOf(count)))
        refreshHome()
        refreshFiles()
        refreshChannels()
    }

    fun refreshEncryptionKeys() = runSafe {
        _state.update { it.copy(encryptionKeys = engine.encryptionKeys()) }
    }

    fun createEncryptionKey(
        label: String,
        hint: String,
        passphrase: CharArray,
        iterations: Int,
        onBackupReady: (String, ByteArray) -> Unit,
    ) = runSafeRes(R.string.msg_tde1_created) {
        val (item, blob) = engine.createEncryptionKey(label, hint, passphrase, iterations)
        refreshEncryptionKeys()
        onBackupReady("${item.label}.tdkb", blob)
    }

    fun setActiveEncryptionKey(keyId: String?) = runSafe {
        engine.setActiveEncryptionKey(keyId)
        refreshEncryptionKeys()
    }

    fun exportEncryptedConfig(passphrase: CharArray, includeProxies: Boolean, onReady: (ByteArray) -> Unit) = runSafe {
        val blob = engine.exportEncryptedConfig(passphrase, includeProxies)
        onReady(blob)
    }

    fun importEncryptedConfig(blob: ByteArray, passphrase: CharArray) = runSafe {
        val count = engine.importEncryptedConfig(blob, passphrase)
        refreshAll()
        _effects.tryEmit(UiEffect.MessageRes(R.string.msg_imported_config_entries, listOf(count)))
    }

    private fun runPullRefresh(tab: AppDestination, block: suspend () -> Unit) {
        if (_state.value.refreshingTab == tab) return
        viewModelScope.launch {
            val started = System.currentTimeMillis()
            _state.update { it.copy(refreshingTab = tab) }
            try {
                block()
            } catch (t: Throwable) {
                _effects.tryEmit(UiEffect.Error(t.message ?: t::class.simpleName.orEmpty()))
            } finally {
                val elapsed = System.currentTimeMillis() - started
                val minSettleMs = 420L
                if (elapsed < minSettleMs) {
                    delay(minSettleMs - elapsed)
                }
                _state.update { if (it.refreshingTab == tab) it.copy(refreshingTab = null) else it }
            }
        }
    }

    private fun runSafe(successMessage: String? = null, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                if (successMessage != null) {
                    _effects.tryEmit(UiEffect.Message(successMessage))
                }
            } catch (t: Throwable) {
                _effects.tryEmit(UiEffect.Error(t.message ?: t::class.simpleName.orEmpty()))
            }
        }
    }

    private fun runSafeRes(@StringRes successResId: Int, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                _effects.tryEmit(UiEffect.MessageRes(successResId))
            } catch (t: Throwable) {
                _effects.tryEmit(UiEffect.Error(t.message ?: t::class.simpleName.orEmpty()))
            }
        }
    }

    // ---- Stage 2: Chat controller backed by core/chat ----

    private fun syncChatAccount(accountId: String?) {
        if (accountId == chatAccountId && (accountId == null || chatEngine != null)) return
        chatLifecycleJob?.cancel()
        chatLifecycleJob = viewModelScope.launch(Dispatchers.IO) {
            transitionChatAccount(accountId)
        }
    }

    private suspend fun transitionChatAccount(accountId: String?) {
        val oldAccountId = chatAccountId
        val oldEngine = chatEngine
        val oldStore = chatStore
        chatStateCollectJob?.cancel()
        chatStateCollectJob = null
        if (oldAccountId != null && oldAccountId != accountId) {
            runCatching { oldEngine?.logoutAndWipe(oldAccountId) }
        }
        runCatching { oldEngine?.close() }
        runCatching { oldStore?.close() }
        chatEngine = null
        chatSaveService = null
        chatStore = null
        chatAccountId = accountId
        _state.update { current ->
            current.copy(
                chatDialogs = emptyList(),
                chatSync = ChatSyncState(accountId = accountId, signedIn = accountId != null),
                chatDiagnostics = null,
                chatOpenPeerKey = null,
                chatOpenPeer = null,
                chatOpenTopicId = 0,
                chatMessages = emptyList(),
                chatTopics = emptyList(),
                chatLoadingHistory = false,
                chatHighlightedMsgId = null,
                chatSearchResults = emptyList(),
                chatAutoSaveRule = null,
                chatOutbox = emptyList(),
                chatBotCommands = emptyList(),
                chatBotAnswer = null,
                chatWriteError = null,
            )
        }
        val file = chatDbFile
        if (accountId == null || file == null) return
        try {
        file.parentFile?.mkdirs()
        val store = ChatStore(file, BundledSQLiteDriver())
        val bridge = EngineChatBridge()
        val saveService = ChatSaveService(store, bridge, { engine.authState.value.userId?.toString() })
        val mediaCacheRoot = chatDbFile?.parentFile?.let { dbDir -> java.io.File(dbDir, "chat-media") }
        val mediaEngine = mediaCacheRoot?.let { root ->
            ChatMediaEngine(
                store = store,
                bridge = bridge,
                accountIdProvider = { engine.authState.value.userId?.toString() },
                isWriteUnlocked = { !engine.settings.value.chatWriteLocked && !engine.settings.value.readOnlyMode },
                cacheRootProvider = { root },
            )
        }
        val writeService = ChatWriteService(
            store = store,
            bridge = bridge,
            accountIdProvider = { engine.authState.value.userId?.toString() },
            isWriteUnlocked = { !engine.settings.value.chatWriteLocked && !engine.settings.value.readOnlyMode },
            mediaEngine = mediaEngine,
        )
        val mediaDownloadService = mediaEngine?.let { eng -> ChatMediaDownloadService(store, eng) }
        val mediaFetcher = ChatMediaFetcher(
            store = store,
            bridge = bridge,
            accountIdProvider = { engine.authState.value.userId?.toString() },
        )
        val pushService = ChatPushService(store)
        val syncEngine = ChatSyncEngine(
            store = store,
            bridge = bridge,
            accountIdProvider = { engine.authState.value.userId?.toString() },
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
            autoSaveHook = { activeAccountId -> runCatching { saveService.runAutoSave(activeAccountId) } },
        )
        chatStore = store
        chatSaveService = saveService
        chatWriteService = writeService
        chatMediaEngine = mediaEngine
        chatMediaDownloadService = mediaDownloadService
        chatMediaFetcher = mediaFetcher
        chatPushService = pushService
        chatEngine = syncEngine
        chatLastRevision = -1L
        chatStateCollectJob = viewModelScope.launch {
            syncEngine.state.collect { syncState ->
                _state.update { it.copy(chatSync = syncState) }
                if (syncState.revision != chatLastRevision) {
                    chatLastRevision = syncState.revision
                    refreshChatSnapshots()
                }
            }
        }
        chatWriteCollectJob = viewModelScope.launch {
            writeService.outboxSnapshot.collect { entries ->
                _state.update { it.copy(chatOutbox = entries) }
                refreshChatSnapshots()
            }
        }
        syncEngine.start()
        refreshChatSnapshots()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            // Kegagalan setup (DB/bridge/engine) wajib terlihat sebagai error
            // jujur di UI — tidak boleh mati diam-diam meninggalkan spinner.
            val message = Regex("\\d{7,}").replace(e.message ?: e.javaClass.simpleName, "***")
                .take(180).ifBlank { "Chat gagal dimulai" }
            _state.update { current ->
                current.copy(
                    chatSync = ChatSyncState(
                        accountId = accountId,
                        signedIn = true,
                        online = false,
                        lastError = message,
                        syncStep = ChatSyncStep.ERROR,
                        lastAttemptMs = System.currentTimeMillis(),
                    ),
                )
            }
        }
    }

    fun ensureChatStarted() {
        val accountId = engine.authState.value.userId?.toString()
        if (accountId == null) {
            syncChatAccount(null)
            return
        }
        if (chatEngine == null) {
            syncChatAccount(accountId)
        } else {
            chatEngine?.start()
            refreshChatSnapshots()
        }
    }

    fun refreshChatDialogs() {
        val syncEngine = chatEngine ?: run {
            ensureChatStarted()
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { syncEngine.refreshDialogs() }
            refreshChatSnapshots()
        }
    }

    fun refreshChatSnapshots() {
        val syncEngine = chatEngine ?: return
        val accountId = chatAccountId ?: return
        viewModelScope.launch(Dispatchers.IO) {
            if (chatEngine !== syncEngine || chatAccountId != accountId) return@launch
            val dialogs = runCatching { syncEngine.dialogSnapshots(ChatTabKind.ALL) }.getOrDefault(emptyList())
            val openPeerKey = _state.value.chatOpenPeerKey
            val openTopicId = _state.value.chatOpenTopicId
            val messages = if (openPeerKey != null) {
                runCatching { syncEngine.localHistory(openPeerKey, 0, 500, openTopicId) }
                    .getOrDefault(emptyList())
            } else {
                emptyList()
            }
            val topics = if (openPeerKey != null) {
                runCatching { syncEngine.topics(openPeerKey) }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            if (chatEngine !== syncEngine || chatAccountId != accountId) return@launch
            _state.update { current ->
                val sameOpenChat = current.chatOpenPeerKey == openPeerKey &&
                    current.chatOpenTopicId == openTopicId
                current.copy(
                    chatDialogs = dialogs,
                    chatSync = syncEngine.state.value,
                    chatDiagnostics = runCatching { syncEngine.diagnosticsSnapshot() }.getOrNull(),
                    chatMessages = if (sameOpenChat) messages else current.chatMessages,
                    chatTopics = if (current.chatOpenPeerKey == openPeerKey) topics else current.chatTopics,
                )
            }
        }
    }


    // ------------------------------------------------------------------
    // Stage 3: penulisan chat interaktif (semua lewat ChatWriteService
    // yang gated). Hasil gagal ditulis jujur ke chatWriteError.
    // ------------------------------------------------------------------

    private fun chatWriteServiceOrNull(): ChatWriteService? = chatWriteService

    fun sendChatText(
        text: String,
        topicId: Int = 0,
        replyToMsgId: Int = 0,
        replyToTopId: Int = 0,
        entities: List<ChatEntityInfo> = emptyList(),
    ) {
        val peerKey = _state.value.chatOpenPeerKey ?: return
        val service = chatWriteServiceOrNull() ?: return
        val result = service.enqueueText(peerKey, text, topicId, replyToMsgId, replyToTopId, entities)
        when (result) {
            is ChatWriteResult.Queued -> _state.update { it.copy(chatWriteError = null) }
            is ChatWriteResult.Locked -> _state.update { it.copy(chatWriteError = "locked") }
            is ChatWriteResult.Failed -> _state.update { it.copy(chatWriteError = result.reason) }
            else -> Unit
        }
        if (result is ChatWriteResult.Queued) {
            val store = chatStore
            val accountId = chatAccountId
            if (store != null && accountId != null) {
                viewModelScope.launch(Dispatchers.IO) {
                    runCatching { store.clearDraft(accountId, peerKey, topicId) }
                }
            }
        }
    }

    fun retryChatOutbox(localId: Long) {
        chatWriteServiceOrNull()?.retryOutbox(localId)
    }

    fun discardChatOutbox(localId: Long) {
        chatWriteServiceOrNull()?.discardOutbox(localId)
    }

    // ------------------------------------------------------------------
    // Stage 4: media chat (unduh per pesan, kirim lampiran/voice/stiker,
    // kirim dari Vaultline). Semua hasil jujur lewat state.
    // ------------------------------------------------------------------

    private fun chatMediaKey(peerKey: String, msgId: Int): String = peerKey + "\u0001" + msgId

    fun chatMediaKeyFor(msgId: Int): String? {
        val peerKey = _state.value.chatOpenPeerKey ?: return null
        return chatMediaKey(peerKey, msgId)
    }

    fun ensureChatMediaDownload(msgId: Int, thumbSizeOverride: String? = null) {
        val peerKey = _state.value.chatOpenPeerKey ?: return
        val service = chatMediaDownloadService ?: return
        val accountId = chatAccountId ?: return
        val key = chatMediaKey(peerKey, msgId)
        if (_state.value.chatMediaFiles.containsKey(key)) return
        val row = _state.value.chatMessages.firstOrNull { it.msgId == msgId && it.peerKey == peerKey } ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val cached = runCatching { service.cachedFor(accountId, row, thumbSizeOverride) }.getOrNull()
            if (cached != null) {
                _state.update { it.copy(chatMediaFiles = it.chatMediaFiles + (key to cached.absolutePath)) }
                return@launch
            }
            val outcome = service.downloadForMessage(accountId, row, thumbSizeOverride) { fraction ->
                _state.update { st -> st.copy(chatMediaProgress = st.chatMediaProgress + (key to fraction)) }
            }
            when (outcome) {
                is ChatDownloadOutcome.Done -> _state.update { st ->
                    st.copy(
                        chatMediaFiles = st.chatMediaFiles + (key to outcome.file.absolutePath),
                        chatMediaProgress = st.chatMediaProgress - key,
                        chatMediaError = null,
                    )
                }
                is ChatDownloadOutcome.Failed -> _state.update { st ->
                    st.copy(
                        chatMediaProgress = st.chatMediaProgress - key,
                        chatMediaError = outcome.reason,
                    )
                }
            }
        }
    }

    fun clearChatMediaError() {
        _state.update { it.copy(chatMediaError = null) }
    }

    fun sendChatMediaUploads(
        payloads: List<ChatMediaPayload.UploadSingle>,
        caption: String = "",
        entities: List<ChatEntityInfo> = emptyList(),
        topicId: Int = 0,
        replyToMsgId: Int = 0,
        replyToTopId: Int = 0,
    ) {
        val peerKey = _state.value.chatOpenPeerKey ?: return
        val service = chatWriteServiceOrNull() ?: return
        if (payloads.isEmpty()) return
        val result = if (payloads.size == 1) {
            service.enqueueMediaUpload(peerKey, payloads[0], caption, entities, topicId, replyToMsgId, replyToTopId)
        } else {
            service.enqueueMediaAlbum(peerKey, payloads, caption, entities, topicId, replyToMsgId, replyToTopId)
        }
        reportChatWrite(result)
        if (result is ChatWriteResult.Queued) {
            val store = chatStore
            val accountId = chatAccountId
            if (store != null && accountId != null) {
                viewModelScope.launch(Dispatchers.IO) {
                    runCatching { store.clearDraft(accountId, peerKey, topicId) }
                }
            }
        }
    }

    fun sendChatExistingMedia(payload: ChatMediaPayload.Existing, caption: String = "") {
        val peerKey = _state.value.chatOpenPeerKey ?: return
        val service = chatWriteServiceOrNull() ?: return
        val result = service.enqueueExistingMedia(peerKey, payload, caption)
        reportChatWrite(result)
    }

    fun sendChatExistingDocument(doc: TgDocumentInfo, isPhoto: Boolean = false) {
        val payload = ChatMediaPayload.Existing(
            isPhoto = isPhoto,
            id = doc.id,
            accessHash = doc.accessHash,
            fileRefB64 = java.util.Base64.getEncoder().encodeToString(doc.fileReference),
        )
        sendChatExistingMedia(payload)
    }

    fun sendChatVaultlineFile(item: FileItem) {
        val peerKey = _state.value.chatOpenPeerKey ?: return
        val service = chatWriteServiceOrNull() ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val ref = runCatching { engine.chatExistingDocumentRef(item.id) }.getOrNull()
            val result = if (ref != null) {
                // Nol byte: dokumen Telegram yang sama dikirim ulang sebagai referensi.
                service.enqueueExistingMedia(
                    peerKey,
                    ChatMediaPayload.Existing(
                        isPhoto = false,
                        id = ref.docId,
                        accessHash = ref.accessHash,
                        fileRefB64 = java.util.Base64.getEncoder().encodeToString(ref.fileReference),
                    ),
                )
            } else {
                val local = runCatching { engine.chatDownloadCatalogFile(item.id, item.name) }.getOrNull()
                if (local == null) {
                    _state.update { it.copy(chatMediaError = "VAULTLINE_DOWNLOAD_FAILED") }
                    return@launch
                }
                service.enqueueMediaUpload(
                    peerKey,
                    ChatMediaPayload.UploadSingle(
                        localPath = local.absolutePath,
                        displayName = item.name,
                        mimeType = item.mimeType,
                        isPhoto = item.mimeType.startsWith("image/"),
                    ),
                )
            }
            reportChatWrite(result)
        }
    }

    fun refreshChatStickers() {
        val fetcher = chatMediaFetcher ?: return
        val store = chatStore ?: return
        val accountId = chatAccountId ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val outcome = fetcher.refreshStickerSetsAndSavedGifs()
            when (outcome) {
                is ChatFetcherOutcome.Done -> {
                    val sets = runCatching { store.stickerSets(accountId) }.getOrDefault(emptyList())
                    val gifs = runCatching { store.savedGifs(accountId) }.getOrDefault(emptyList())
                    _state.update {
                        it.copy(
                            chatStickerSets = sets,
                            chatSavedGifs = gifs,
                            chatMediaError = null,
                        )
                    }
                }
                is ChatFetcherOutcome.Failed -> _state.update { it.copy(chatMediaError = outcome.reason) }
            }
        }
    }

    fun loadChatStickerSetDocuments(setId: Long, accessHash: Long) {
        val fetcher = chatMediaFetcher ?: return
        if (_state.value.chatStickerDocs.containsKey(setId)) return
        viewModelScope.launch(Dispatchers.IO) {
            val docs = fetcher.stickerSetDocuments(setId, accessHash)
            _state.update { it.copy(chatStickerDocs = it.chatStickerDocs + (setId to docs)) }
        }
    }

    fun saveChatGif(doc: TgDocumentInfo, unsave: Boolean) {
        val fetcher = chatMediaFetcher ?: return
        viewModelScope.launch(Dispatchers.IO) {
            fetcher.saveOrUnsaveGif(doc, unsave)
            refreshChatStickers()
        }
    }

    // Stage 4 (opsional): UnifiedPush Firebase-Free.
    fun refreshChatPushState() {
        val service = chatPushService ?: return
        val accountId = chatAccountId ?: return
        val enabled = runCatching { service.isEnabled(accountId) }.getOrDefault(false)
        val endpoint = runCatching { service.savedEndpoint(accountId) }.getOrNull()
        _state.update {
            it.copy(
                chatPushEnabled = enabled,
                chatPushEndpointPreview = endpoint?.take(48),
            )
        }
    }

    fun setChatPushEnabled(context: android.content.Context, enabled: Boolean) {
        val service = chatPushService ?: return
        val accountId = chatAccountId ?: return
        if (enabled) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { service.setEnabled(accountId, true) }
                UnifiedPush.register(
                    context,
                    instance = ChatPushService.KEY_ENDPOINT,
                    messageForDistributor = null,
                    vapid = null,
                )
                _state.update {
                    it.copy(
                        chatPushEnabled = true,
                        chatPushError = null,
                        chatPushEndpointPreview = it.chatPushEndpointPreview,
                    )
                }
            }
        } else {
            UnifiedPush.unregister(context, instance = ChatPushService.KEY_ENDPOINT)
            viewModelScope.launch(Dispatchers.IO) {
                val endpoint = runCatching { service.savedEndpoint(accountId) }.getOrNull()
                if (!endpoint.isNullOrBlank()) {
                    runCatching {
                        engine.chatRpcTyped(
                            function = ChatMediaFunctions.accountUnregisterDevice(
                                tokenType = ChatPushService.TOKEN_TYPE_WEBPUSH,
                                token = endpoint,
                            ),
                            methodFamily = "account.unregisterDevice",
                            mediaDc = false,
                            dcId = null,
                        )
                    }
                }
                service.setEnabled(accountId, false)
                service.clearEndpoint(accountId)
            }
            _state.update { it.copy(chatPushEnabled = false, chatPushEndpointPreview = null) }
        }
    }

    /** Dipanggil VaultlinePushReceiver saat endpoint UnifiedPush tiba. */
    fun onChatPushEndpoint(endpoint: String, pubKeyBase64: String, authBase64: String) {
        val service = chatPushService ?: return
        val accountId = chatAccountId ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val error = service.registerWithTelegram(
                accountId = accountId,
                endpoint = endpoint,
                p256dh = pubKeyBase64,
                auth = authBase64,
                rpc = { token, secret ->
                    runCatching {
                        engine.chatRpcTyped(
                            function = ChatMediaFunctions.accountRegisterDevice(
                                tokenType = ChatPushService.TOKEN_TYPE_WEBPUSH,
                                token = token,
                                secret = secret.toByteArray(),
                            ),
                            methodFamily = "account.registerDevice",
                            mediaDc = false,
                            dcId = null,
                        )
                        null
                    }.exceptionOrNull()?.let { e ->
                        // Pesan error Telegram diteruskan apa adanya ke UI
                        // (mis. WEBPUSH_KEY_INVALID); token TIDAK pernah di-log.
                        e.message ?: "register failed"
                    }
                },
            )
            _state.update {
                it.copy(
                    chatPushEnabled = error == null,
                    chatPushError = error,
                    chatPushEndpointPreview = endpoint.take(48),
                )
            }
        }
    }

    fun onChatPushRegistrationFailed(reason: String) {
        _state.update { it.copy(chatPushEnabled = false, chatPushError = reason) }
    }

    fun onChatPushUnregistered() {
        val service = chatPushService ?: return
        val accountId = chatAccountId ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { service.setEnabled(accountId, false) }
            runCatching { service.clearEndpoint(accountId) }
        }
        _state.update { it.copy(chatPushEnabled = false, chatPushEndpointPreview = null) }
    }

    fun openChatPeerByKey(peerKey: String, topicId: Int = 0) {
        openChat(peerKey, topicId)
    }

    fun openChatDeepLink(peerKey: String, topicId: Int) {
        val navigate = _navigateChatDeepLink
        if (navigate != null) {
            navigate(peerKey, topicId)
        } else {
            // Fallback: buka peer langsung bila navigator belum terpasang.
            pendingChatDeepLink = peerKey to topicId
        }
    }

    /**
     * Dipanggil ChatSyncWorker (push/periodic). Mengembalikan true bila
     * ada pesan baru untuk dialog yang belum dibaca; efek sampingnya
     * notifikasi MessagingStyle (kecuali bila chat itu sedang terbuka).
     */
    suspend fun runChatBackgroundSync(): Boolean {
        val engineSync = chatEngine ?: return false
        val store = chatStore ?: return false
        val accountId = chatAccountId ?: return false
        runCatching { engineSync.syncDifference() }
        val openPeer = _state.value.chatOpenPeerKey
        val dialogs = runCatching { store.loadDialogs(accountId) }.getOrDefault(emptyList())
        var anyNew = false
        dialogs.filter { it.unreadCount > 0 && !it.isLocalMuted && it.peerKey != openPeer }
            .forEach { dialog ->
                anyNew = true
                val peer = engineSync.peerSnapshot(dialog.peerKey)
                val title = peer?.displayName ?: dialog.peerKey
                val text = dialog.lastMessageText.ifBlank { "Pesan baru" }
                val notifyContext = chatAppContext ?: return false
                com.example.chat.ChatNotify.showMessage(
                    context = notifyContext,
                    peerKey = dialog.peerKey,
                    topicId = 0,
                    senderName = title,
                    messageText = text,
                    unreadCount = dialog.unreadCount,
                    lockscreenPrivate = true,
                )
            }
        return anyNew
    }

    private fun androidContextForChatNotify(): android.content.Context =
        chatAppContext ?: error("chat context not bound")

    fun chatCacheStats(): Pair<Long, Int> {
        val store = chatStore ?: return 0L to 0
        val accountId = chatAccountId ?: return 0L to 0
        val root = chatDbFile?.parentFile?.let { dbDir -> java.io.File(dbDir, "chat-media") }
            ?: return 0L to 0
        var total = 0L
        var count = 0
        root.walkTopDown().forEach { f ->
            if (f.isFile) {
                total += f.length()
                count++
            }
        }
        val indexedBytes = runCatching {
            store.mediaCacheTotalBytes(accountId)
        }.getOrDefault(total)
        return indexedBytes to count
    }

    fun clearChatMediaCache() {
        val service = chatMediaDownloadService ?: return
        val accountId = chatAccountId ?: return
        viewModelScope.launch(Dispatchers.IO) {
            // Eviksi LRU sampai kosong di dalam root cache chat saja
            // (protected tidak pernah disentuh oleh engine).
            runCatching { service.evictToCap(accountId, 0L) }
            _state.update { it.copy(chatMediaProgress = emptyMap(), chatMediaFiles = emptyMap()) }
        }
    }

    fun editChatMessage(msgId: Int, newText: String, entities: List<ChatEntityInfo> = emptyList()) {
        val peerKey = _state.value.chatOpenPeerKey ?: return
        val service = chatWriteServiceOrNull() ?: return
        viewModelScope.launch {
            val result = service.editMessage(peerKey, msgId, newText, entities)
            reportChatWrite(result)
            refreshChatSnapshots()
        }
    }

    fun deleteChatMessages(ids: List<Int>) {
        val peerKey = _state.value.chatOpenPeerKey ?: return
        val service = chatWriteServiceOrNull() ?: return
        viewModelScope.launch {
            val result = service.deleteMessages(peerKey, ids)
            reportChatWrite(result)
            refreshChatSnapshots()
        }
    }

    fun pinChatMessage(msgId: Int, pinned: Boolean) {
        val peerKey = _state.value.chatOpenPeerKey ?: return
        val service = chatWriteServiceOrNull() ?: return
        viewModelScope.launch {
            val result = service.setPinnedMessage(peerKey, msgId, pinned)
            reportChatWrite(result)
            refreshChatSnapshots()
        }
    }

    fun toggleChatDialogPin(peerKey: String, pinned: Boolean) {
        val service = chatWriteServiceOrNull() ?: return
        viewModelScope.launch {
            val result = service.toggleDialogPin(peerKey, pinned)
            reportChatWrite(result)
            refreshChatSnapshots()
        }
    }

    fun forwardChatMessages(
        fromPeerKey: String,
        ids: List<Int>,
        toPeerKey: String,
        dropAuthor: Boolean = true,
        dropMediaCaptions: Boolean = false,
        topMsgId: Int? = null,
    ) {
        val service = chatWriteServiceOrNull() ?: return
        viewModelScope.launch {
            val result = service.forwardMessages(
                fromPeerKey, ids, toPeerKey, dropAuthor, dropMediaCaptions, topMsgId,
            )
            reportChatWrite(result)
            refreshChatSnapshots()
        }
    }

    fun sendChatReaction(msgId: Int, emoticons: List<String>) {
        val peerKey = _state.value.chatOpenPeerKey ?: return
        val service = chatWriteServiceOrNull() ?: return
        viewModelScope.launch {
            val result = service.sendReaction(peerKey, msgId, emoticons)
            reportChatWrite(result)
            refreshChatSnapshots()
        }
    }

    fun sendChatVote(msgId: Int, optionsB64: List<String>) {
        val peerKey = _state.value.chatOpenPeerKey ?: return
        val service = chatWriteServiceOrNull() ?: return
        viewModelScope.launch {
            val result = service.sendVote(peerKey, msgId, optionsB64)
            reportChatWrite(result)
            refreshChatSnapshots()
        }
    }

    fun refreshChatPollResults(msgId: Int, pollHash: Long) {
        val peerKey = _state.value.chatOpenPeerKey ?: return
        val service = chatWriteServiceOrNull() ?: return
        viewModelScope.launch {
            val result = service.refreshPollResults(peerKey, msgId, pollHash)
            reportChatWrite(result)
            refreshChatSnapshots()
        }
    }

    fun tapChatBotCallback(msgId: Int, dataB64: String) {
        val peerKey = _state.value.chatOpenPeerKey ?: return
        val service = chatWriteServiceOrNull() ?: return
        viewModelScope.launch {
            val result = service.getBotCallbackAnswer(peerKey, msgId, dataB64)
            when (result) {
                is ChatWriteResult.Answered -> _state.update { it.copy(chatBotAnswer = result) }
                is ChatWriteResult.Failed -> _state.update { it.copy(chatWriteError = result.reason) }
                is ChatWriteResult.Locked -> _state.update { it.copy(chatWriteError = "locked") }
                else -> Unit
            }
        }
    }

    fun loadChatBotCommands(peerKey: String) {
        val service = chatWriteServiceOrNull() ?: return
        viewModelScope.launch {
            val result = service.loadBotCommands(peerKey)
            reportChatWrite(result)
            val cached = service.cachedBotCommands(peerKey)
            _state.update { it.copy(chatBotCommands = cached) }
        }
    }

    fun markChatReadHistory(maxId: Int, topMsgId: Int = 0) {
        val peerKey = _state.value.chatOpenPeerKey ?: return
        val service = chatWriteServiceOrNull() ?: return
        viewModelScope.launch {
            service.markReadHistory(peerKey, maxId, topMsgId)
        }
    }

    fun markChatReadMentions(topMsgId: Int = 0) {
        val peerKey = _state.value.chatOpenPeerKey ?: return
        val service = chatWriteServiceOrNull() ?: return
        viewModelScope.launch { service.markReadMentions(peerKey, topMsgId) }
    }

    fun markChatReadReactions(topMsgId: Int = 0) {
        val peerKey = _state.value.chatOpenPeerKey ?: return
        val service = chatWriteServiceOrNull() ?: return
        viewModelScope.launch { service.markReadReactions(peerKey, topMsgId) }
    }

    fun notifyChatTyping(topMsgId: Int = 0) {
        val peerKey = _state.value.chatOpenPeerKey ?: return
        chatWriteServiceOrNull()?.notifyTyping(peerKey, topMsgId)
    }

    fun saveChatDraft(text: String, topicId: Int = 0, replyToMsgId: Int = 0) {
        val peerKey = _state.value.chatOpenPeerKey ?: return
        val store = chatStore ?: return
        val accountId = chatAccountId ?: return
        viewModelScope.launch(Dispatchers.IO) {
            if (text.isBlank()) {
                runCatching { store.clearDraft(accountId, peerKey, topicId) }
            } else {
                runCatching { store.saveDraft(accountId, peerKey, topicId, text, replyToMsgId) }
            }
        }
    }

    fun loadChatDraft(peerKey: String, topicId: Int = 0): ChatDraft? {
        val store = chatStore ?: return null
        val accountId = chatAccountId ?: return null
        return runCatching { store.loadDraft(accountId, peerKey, topicId) }.getOrNull()
    }

    /** Markup keyboard aktif terakhir untuk peer (Stage 3 tray composer). */
    fun loadActiveReplyKeyboard(peerKey: String): Pair<String, String>? {
        val store = chatStore ?: return null
        val accountId = chatAccountId ?: return null
        return runCatching { store.loadActiveReplyKeyboard(accountId, peerKey) }.getOrNull()
    }

    fun consumeChatBotAnswer() {
        _state.update { it.copy(chatBotAnswer = null) }
    }

    fun consumeChatWriteError() {
        _state.update { it.copy(chatWriteError = null) }
    }

    private fun reportChatWrite(result: ChatWriteResult) {
        when (result) {
            is ChatWriteResult.Failed -> _state.update { it.copy(chatWriteError = result.reason) }
            is ChatWriteResult.Locked -> _state.update { it.copy(chatWriteError = "locked") }
            is ChatWriteResult.Done -> _state.update { it.copy(chatWriteError = null) }
            else -> Unit
        }
    }

    fun openChat(peerKey: String, topicId: Int = 0, highlightMsgId: Int? = null) {
        _state.update { current ->
            current.copy(
                chatOpenPeerKey = peerKey,
                chatOpenTopicId = topicId,
                chatHighlightedMsgId = highlightMsgId,
                chatLoadingHistory = true,
                chatMessages = if (current.chatOpenPeerKey == peerKey) current.chatMessages else emptyList(),
                chatTopics = if (current.chatOpenPeerKey == peerKey) current.chatTopics else emptyList(),
                chatOpenPeer = if (current.chatOpenPeerKey == peerKey) current.chatOpenPeer else null,
            )
        }
        val syncEngine = chatEngine ?: run {
            ensureChatStarted()
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            if (peerKey.startsWith("ch")) runCatching { syncEngine.syncChannel(peerKey) }
            val messages = runCatching { syncEngine.loadHistory(peerKey, 0, 100, topicId, false) }
                .getOrDefault(emptyList())
            val peer = runCatching { syncEngine.peerSnapshot(peerKey) }.getOrNull()
            val cachedTopics = runCatching { syncEngine.topics(peerKey) }.getOrDefault(emptyList())
            val topics = if (peer?.isForum == true) {
                runCatching { syncEngine.refreshTopics(peerKey) }.getOrDefault(cachedTopics)
            } else {
                cachedTopics
            }
            if (_state.value.chatOpenPeerKey == peerKey && _state.value.chatOpenTopicId == topicId) {
                _state.update { current ->
                    current.copy(
                        chatMessages = messages,
                        chatTopics = topics,
                        chatOpenPeer = peer,
                        chatLoadingHistory = false,
                    )
                }
            }
            refreshChatSnapshots()
        }
    }

    fun closeChatViewer() {
        _state.update { current ->
            current.copy(
                chatOpenPeerKey = null,
                chatOpenPeer = null,
                chatOpenTopicId = 0,
                chatMessages = emptyList(),
                chatTopics = emptyList(),
                chatLoadingHistory = false,
                chatHighlightedMsgId = null,
                chatAutoSaveRule = null,
            )
        }
    }

    fun setChatOpenTopic(topicId: Int) {
        _state.update {
            it.copy(chatOpenTopicId = topicId, chatHighlightedMsgId = null, chatLoadingHistory = true)
        }
        val syncEngine = chatEngine ?: return
        val peerKey = _state.value.chatOpenPeerKey ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val messages = runCatching { syncEngine.loadHistory(peerKey, 0, 100, topicId, false) }
                .getOrDefault(emptyList())
            if (_state.value.chatOpenPeerKey == peerKey && _state.value.chatOpenTopicId == topicId) {
                _state.update { current ->
                    if (current.chatOpenPeerKey == peerKey && current.chatOpenTopicId == topicId) {
                        current.copy(chatMessages = messages, chatLoadingHistory = false)
                    } else {
                        current
                    }
                }
            }
        }
    }

    fun setChatHighlightedMsgId(msgId: Int?) {
        _state.update { it.copy(chatHighlightedMsgId = msgId) }
    }

    fun loadOlderChatHistory() {
        val syncEngine = chatEngine ?: return
        val peerKey = _state.value.chatOpenPeerKey ?: return
        val topicId = _state.value.chatOpenTopicId
        val beforeId = _state.value.chatMessages.minOfOrNull { it.msgId } ?: return
        if (_state.value.chatLoadingHistory) return
        _state.update { it.copy(chatLoadingHistory = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val page = runCatching { syncEngine.loadHistory(peerKey, beforeId, 100, topicId, false) }
                .getOrDefault(emptyList())
            _state.update { current ->
                val merged = mergeChatWindow(current.chatMessages, page)
                current.copy(chatMessages = merged, chatLoadingHistory = false)
            }
        }
    }

    fun jumpToChatMessage(msgId: Int) {
        val peerKey = _state.value.chatOpenPeerKey ?: return
        _state.update { it.copy(chatHighlightedMsgId = msgId, chatOpenTopicId = 0) }
        if (_state.value.chatMessages.any { it.msgId == msgId }) return
        val syncEngine = chatEngine ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val page = runCatching { syncEngine.loadHistory(peerKey, msgId + 1, 100, 0, false) }
                .getOrDefault(emptyList())
            _state.update { current ->
                val merged = mergeChatWindow(current.chatMessages, page)
                current.copy(chatMessages = merged, chatHighlightedMsgId = msgId)
            }
        }
    }

    fun refreshChatTopics() {
        val syncEngine = chatEngine ?: return
        val peerKey = _state.value.chatOpenPeerKey ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val topics = runCatching { syncEngine.refreshTopics(peerKey) }.getOrDefault(emptyList())
            _state.update { it.copy(chatTopics = topics) }
        }
    }

    fun openChatDiscussion(sourcePeerKey: String, msgId: Int) {
        val syncEngine = chatEngine ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val messages = runCatching { syncEngine.loadDiscussion(sourcePeerKey, msgId) }
                .getOrDefault(emptyList())
            val targetPeer = messages.firstOrNull()?.peerKey ?: sourcePeerKey
            openChat(targetPeer, highlightMsgId = messages.firstOrNull()?.msgId)
        }
    }

    fun searchChat(query: String, peerKey: String? = null, online: Boolean = false) {
        if (query.trim().length < 2) {
            _state.update { it.copy(chatSearchResults = emptyList()) }
            return
        }
        val syncEngine = chatEngine ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val results = if (online) {
                runCatching { syncEngine.searchOnline(query, peerKey) }.getOrDefault(emptyList())
            } else {
                runCatching { syncEngine.searchLocal(query, peerKey) }.getOrDefault(emptyList())
            }
            _state.update { it.copy(chatSearchResults = results) }
            if (online) refreshChatSnapshots()
        }
    }

    fun setChatDialogFavorite(peerKey: String, favorite: Boolean) {
        val syncEngine = chatEngine ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { syncEngine.setDialogFavorite(peerKey, favorite) }
            refreshChatSnapshots()
        }
    }

    fun setChatDialogPinned(peerKey: String, pinned: Boolean) {
        val syncEngine = chatEngine ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { syncEngine.setDialogPinned(peerKey, pinned) }
            refreshChatSnapshots()
        }
    }

    fun setChatDialogMuted(peerKey: String, muted: Boolean) {
        val syncEngine = chatEngine ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { syncEngine.setDialogMuted(peerKey, muted) }
            refreshChatSnapshots()
        }
    }

    fun saveChatMessage(ref: ChatSavedRef, mode: ChatSaveMode) {
        val service = chatSaveService ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val result = service.save(ref.peerKey, ref.msgId, mode)
                _effects.tryEmit(
                    UiEffect.MessageRes(
                        if (result.forwarded) R.string.chat_save_forwarded else R.string.chat_save_saved,
                    ),
                )
                refreshChatSnapshots()
                refreshFiles()
                refreshGallery()
                refreshHome()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ChatSaveException.DriveLocked) {
                _effects.tryEmit(UiEffect.ErrorRes(R.string.chat_save_drive_gate_required))
            } catch (e: ChatSaveException.NoStorageChannel) {
                _effects.tryEmit(UiEffect.ErrorRes(R.string.chat_save_no_storage_channel))
            } catch (e: ChatSaveException.FloodWait) {
                _effects.tryEmit(UiEffect.ErrorRes(R.string.chat_flood_wait, listOf(e.seconds)))
            } catch (e: ChatSaveException.NotMedia) {
                _effects.tryEmit(UiEffect.ErrorRes(R.string.chat_save_not_media))
            } catch (e: ChatSaveException.MissingAccessHash) {
                _effects.tryEmit(UiEffect.ErrorRes(R.string.chat_save_open_unavailable))
            } catch (e: ChatSaveException) {
                _effects.tryEmit(UiEffect.Error(e.message ?: ""))
            } catch (e: Throwable) {
                _effects.tryEmit(UiEffect.Error(e.message ?: e.javaClass.simpleName))
            }
        }
    }

    fun saveChatBatch(refs: List<ChatSavedRef>, mode: ChatSaveMode) {
        if (refs.isEmpty()) return
        val service = chatSaveService ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val result = service.saveBatch(refs, mode)
                if (result.saved.isNotEmpty()) {
                    _effects.tryEmit(
                        UiEffect.MessageRes(R.string.chat_save_batch_done, listOf(result.saved.size)),
                    )
                }
                if (result.failures.isNotEmpty()) {
                    val first = result.failures.values.firstOrNull().orEmpty()
                    _effects.tryEmit(UiEffect.Error(first))
                }
                refreshChatSnapshots()
                refreshFiles()
                refreshGallery()
                refreshHome()
                val openPeer = _state.value.chatOpenPeerKey
                val openTopic = _state.value.chatOpenTopicId
                if (openPeer != null) {
                    val syncEngine = chatEngine
                    if (syncEngine != null) {
                        val messages = runCatching { syncEngine.localHistory(openPeer, 0, 500, openTopic) }
                            .getOrDefault(emptyList())
                        _state.update { current ->
                            if (current.chatOpenPeerKey == openPeer && current.chatOpenTopicId == openTopic) {
                                current.copy(chatMessages = messages)
                            } else {
                                current
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _effects.tryEmit(UiEffect.Error(e.message ?: e.javaClass.simpleName))
            }
        }
    }

    fun openSavedChatFile(itemId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val item = runCatching { engine.getDetail(itemId)?.item }.getOrNull()
            if (item == null) {
                _effects.tryEmit(UiEffect.ErrorRes(R.string.chat_save_open_unavailable))
            } else {
                openFileSmart(item, listOf(item))
            }
        }
    }

    fun loadChatAutoSaveRule(peerKey: String, topicId: Int = 0) {
        val syncEngine = chatEngine ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val rule = runCatching { syncEngine.autoSaveRule(peerKey, topicId) }.getOrNull()
            _state.update { it.copy(chatAutoSaveRule = rule) }
        }
    }

    fun saveChatAutoSaveRule(rule: ChatAutoSaveRule) {
        val syncEngine = chatEngine ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { syncEngine.saveAutoSaveRule(rule) }
            _state.update { it.copy(chatAutoSaveRule = rule) }
            _effects.tryEmit(UiEffect.MessageRes(R.string.msg_saved))
        }
    }

    override fun onCleared() {
        chatLifecycleJob?.cancel()
        chatStateCollectJob?.cancel()
        chatWriteCollectJob?.cancel()
        runCatching { chatWriteService?.close() }
        runCatching { chatEngine?.close() }
        runCatching { chatStore?.close() }
        super.onCleared()
    }

    private inner class EngineChatBridge : ChatBridge {
        override suspend fun rpc(function: vaultline.tl.TlFunction<ByteArray>, methodFamily: String): ByteArray {
            return try {
                engine.chatRpc(function, methodFamily)
            } catch (e: MtprotoRpcException) {
                val flood = Regex("FLOOD_(?:PREMIUM_)?WAIT_(\\d+)").find(e.rpcMessage)
                    ?.groupValues?.getOrNull(1)?.toIntOrNull()
                throw ChatRpcException(e.rpcMessage, e.code, flood)
            }
        }

        override suspend fun <R> rpcTyped(
            function: vaultline.tl.TlFunction<R>,
            methodFamily: String,
            mediaDc: Boolean,
            dcId: Int?,
        ): R {
            return try {
                engine.chatRpcTyped(function, methodFamily, mediaDc, dcId)
            } catch (e: MtprotoRpcException) {
                val wait = Regex("FLOOD_(?:PREMIUM_)?WAIT_(\\d+)").find(e.rpcMessage)
                    ?.groupValues?.getOrNull(1)?.toIntOrNull()
                throw ChatRpcException(e.rpcMessage, e.code, wait)
            }
        }

        override suspend fun cdnFetch(
            fileToken: ByteArray,
            offset: Long,
            limit: Int,
            dcId: Int,
        ): ChatCdnFetchResult {
            return try {
                when (val res = engine.chatCdnFetch(fileToken, offset, limit, dcId)) {
                    is vaultline.tl.CdnFileResult.Data -> ChatCdnFetchResult.Data(res.bytes)
                    is vaultline.tl.CdnFileResult.ReuploadNeeded ->
                        ChatCdnFetchResult.ReuploadNeeded(res.requestToken)
                }
            } catch (e: MtprotoRpcException) {
                val wait = Regex("FLOOD_(?:PREMIUM_)?WAIT_(\\d+)").find(e.rpcMessage)
                    ?.groupValues?.getOrNull(1)?.toIntOrNull()
                throw ChatRpcException(e.rpcMessage, e.code, wait)
            }
        }

        override fun addUpdateListener(listener: (ByteArray) -> Unit) {
            engine.addChatUpdateListener(listener)
        }

        override fun removeUpdateListener(listener: (ByteArray) -> Unit) {
            engine.removeChatUpdateListener(listener)
        }

        override fun floodWaitRemainingSeconds(): Int = engine.chatFloodWaitRemainingSeconds()

        override fun isOnline(): Boolean = engine.isChatSessionOnline()

        // Forward Mode-2 adalah penulisan lintas-batas: DriveWriteGate DAN
        // ChatWriteGate harus terbuka (audit B1). Transport tetap jadi backstop.
        override fun isDriveWriteUnlocked(): Boolean =
            !engine.settings.value.readOnlyMode && !engine.settings.value.chatWriteLocked

        override fun isChatWriteUnlocked(): Boolean =
            !engine.settings.value.readOnlyMode && !engine.settings.value.chatWriteLocked

        override suspend fun forwardTargetPeer(): vaultline.tl.InputPeer? = engine.chatForwardTargetPeer()

        override suspend fun indexDocument(
            item: FileItem,
            part: vaultline.model.FilePartRecord,
            fileRef: ByteArray?,
        ): String = engine.indexChatReference(item, part, fileRef)

        override suspend fun indexPhoto(item: FileItem): String = engine.indexChatPhoto(item)
    }

    class Factory(
        private val engine: DriveEngine,
        private val chatDbFile: File? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return VaultlineViewModel(engine, chatDbFile) as T
        }
    }
}
