/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package com.example.ui

/**
 * Pusat kendali MVVM yang nyambungin event DriveEngine ke StateFlow MainUiState dan SharedFlow UiEffect, lengkap dengan backstack manual, debounce search 180ms, aksi transfer/bot/channel/sync, plus logika pull-to-refresh per tab biar indikatornya nggak kedip kecepetan.
 */

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.example.platform.MediaMimeHelper
import com.example.platform.ThumbnailPipeline
import com.example.platform.ViewerKind
import vaultline.engine.AuthErrorFormatter
import vaultline.engine.DriveEngine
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
}

enum class FilesQuickMode {
    FOLDER,
    BOOKMARKS,
    OFFLINE,
}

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
    val breadcrumbs: List<FolderCrumb> = listOf(FolderCrumb(null, "")),
    val files: List<FileItem> = emptyList(),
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
    val galleryTotalCount: Long = 0L,
    val galleryFilter: FileCategory? = null,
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
    data class Error(val text: String) : UiEffect
    data class OpenStream(val url: String, val mimeType: String) : UiEffect
    data class ShareLogFile(val file: File) : UiEffect
    data class PreviewFeedback(val loaded: Boolean) : UiEffect
}

class VaultlineViewModel(
    val engine: DriveEngine,
) : ViewModel() {
    private val _state = MutableStateFlow(MainUiState())
    val state: StateFlow<MainUiState> = _state.asStateFlow()

    private val _effects = MutableSharedFlow<UiEffect>(extraBufferCapacity = 32)
    val effects: SharedFlow<UiEffect> = _effects.asSharedFlow()

    private val backstack = ArrayDeque<AppDestination>()
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            engine.authState.collect { auth ->
                _state.update { it.copy(authState = auth) }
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
                    is DriveEvent.BotStatusChanged -> refreshBots()
                    is DriveEvent.SyncStatusChanged -> _state.update { it.copy(syncStatus = event.status) }
                    is DriveEvent.AuthStateChanged -> {
                        val hasCreds = engine.hasApiCredentials()
                        _state.update { it.copy(authState = event.state, hasApiCredentials = hasCreds) }
                    }
                    is DriveEvent.ConnectionStateChanged -> _state.update { it.copy(connectionState = event.state) }
                    is DriveEvent.AllWorkersCooldown -> _effects.tryEmit(UiEffect.Message("Workers cooling down (${event.retryInSeconds}s)"))
                    is DriveEvent.ClockSkewWarning -> _effects.tryEmit(UiEffect.Error("Clock skew ${event.skewSeconds}s"))
                    is DriveEvent.LowDiskSpace -> _effects.tryEmit(UiEffect.Error("Low disk space"))
                    is DriveEvent.UpdateRequired -> _effects.tryEmit(UiEffect.Error(event.reason))
                }
            }
        }
        refreshAll()
    }

    fun emitMessage(text: String) {
        _effects.tryEmit(UiEffect.Message(text))
    }

    fun navigateTo(destination: AppDestination, rootTab: Boolean = false) {
        if (rootTab) {
            backstack.clear()
        } else if (_state.value.destination != destination) {
            backstack.addLast(_state.value.destination)
        }
        _state.update { it.copy(destination = destination, selectedDetail = null) }
        when (destination) {
            AppDestination.HOME -> refreshHome()
            AppDestination.FILES -> refreshFiles()
            AppDestination.GALLERY -> refreshGallery()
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
        if (_state.value.selectedDetail != null) {
            _state.update { it.copy(selectedDetail = null) }
            return true
        }
        if (_state.value.selectedIds.isNotEmpty() && _state.value.destination == AppDestination.FILES) {
            _state.update { it.copy(selectedIds = emptySet()) }
            return true
        }
        if (_state.value.destination == AppDestination.FILES && _state.value.breadcrumbs.size > 1) {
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
        runSafe { _state.update { it.copy(hasApiCredentials = engine.hasApiCredentials()) } }
    }

    fun refreshHome() = runSafe {
        val summary = engine.storageSummary()
        val recent = engine.recent()
        val watching = engine.continueWatching()
        _state.update { it.copy(summary = summary, recentFiles = recent, continueWatching = watching) }
    }

    fun pullRefreshHome() = runPullRefresh(AppDestination.HOME) {
        val summary = engine.storageSummary()
        val recent = engine.recent()
        val watching = engine.continueWatching()
        val sync = engine.syncStatus()
        _state.update {
            it.copy(summary = summary, recentFiles = recent, continueWatching = watching, syncStatus = sync)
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

    fun createFolder(name: String) = runSafe("Folder created") {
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

    fun saveActiveNote() = runSafe("Note saved") {
        val s = _state.value
        engine.saveNote(s.activeNoteParentId, s.activeNoteName, s.activeNoteContent, s.activeNoteFileId)
        navigateBack()
        refreshFiles()
    }

    fun renameFile(fileId: String, newName: String) = runSafe("Renamed") {
        engine.rename(fileId, newName)
        _state.update { it.copy(selectedDetail = null, selectedIds = emptySet()) }
        refreshFiles()
    }

    fun moveItems(ids: List<String>, targetParentId: String?) = runSafe("Moved") {
        engine.moveItems(ids, targetParentId)
        _state.update { it.copy(selectedIds = emptySet(), selectedDetail = null) }
        refreshFiles()
    }

    fun copyItems(ids: List<String>, targetParentId: String?) = runSafe("Copied") {
        engine.copyItems(ids, targetParentId)
        _state.update { it.copy(selectedIds = emptySet(), selectedDetail = null) }
        refreshFiles()
    }

    fun trashSelected() = runSafe("Moved to trash") {
        val ids = _state.value.selectedIds.toList()
        if (ids.isEmpty()) return@runSafe
        engine.trash(ids)
        _state.update { it.copy(selectedIds = emptySet()) }
        refreshFiles()
    }

    fun trashItem(fileId: String) = runSafe("Moved to trash") {
        engine.trash(listOf(fileId))
        _state.update { it.copy(selectedDetail = null) }
        refreshFiles()
    }

    fun restoreItem(fileId: String) = runSafe("Restored") {
        engine.restore(listOf(fileId))
        refreshTrash()
        refreshFiles()
    }

    fun purgeItem(fileId: String) = runSafe("Queued for purge") {
        engine.purge(listOf(fileId))
        refreshTrash()
    }

    fun cancelPurge(channelId: Long, messageId: Int) = runSafe("Purge cancelled") {
        engine.cancelPurge(channelId, messageId)
        refreshTrash()
    }

    fun toggleBookmark(item: FileItem) = runSafe {
        engine.setBookmark(item.id, !item.bookmarked)
        refreshFiles()
        _state.value.selectedDetail?.let { if (it.item.id == item.id) showFileDetail(item.id) }
    }

    fun toggleOfflinePin(item: FileItem) = runSafe {
        engine.setOfflinePin(item.id, !item.offline)
        refreshFiles()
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
        _state.update { it.copy(activeViewer = viewer, pendingOpenChooser = null, selectedDetail = null) }
    }

    fun closeActiveViewer() {
        val current = _state.value.activeViewer ?: return
        _state.update { it.copy(activeViewer = null) }
        if (current is ActiveViewer.Media) {
            runSafe {
                engine.revokeStreamUrl(current.streamUrl)
                if (_state.value.settings.clearStreamCacheOnClose) {
                    engine.clearStreamCacheForFile(current.file.id)
                }
            }
        }
        refreshHome()
    }

    fun saveViewPosition(fileId: String, positionMs: Long, durationMs: Long) = runSafe {
        engine.setViewState(fileId, positionMs, durationMs)
    }

    fun saveEditedTextDirect(item: FileItem, content: String) = runSafe("Note saved") {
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

    fun setCoverThumbnail(item: FileItem, sourceFile: File) = runSafe("Cover updated") {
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

    fun enqueueUpload(uri: String, name: String, sizeBytes: Long) = runSafe("Upload queued") {
        val parentId = _state.value.breadcrumbs.lastOrNull()?.id
        engine.enqueueUpload(uri, name, sizeBytes, parentId)
        refreshTransfers()
    }

    fun enqueueDownload(item: FileItem, targetUri: String) = runSafe("Download queued") {
        engine.enqueueDownload(item.id, targetUri)
        refreshTransfers()
    }

    fun pauseJob(jobId: String) = runSafe { engine.pauseJob(jobId, PauseReason.USER); refreshTransfers() }
    fun resumeJob(jobId: String) = runSafe { engine.resumeJob(jobId); refreshTransfers() }
    fun cancelJob(jobId: String) = runSafe { engine.cancelJob(jobId); refreshTransfers() }
    fun retryJob(jobId: String) = runSafe { engine.retryJob(jobId); refreshTransfers() }

    fun refreshGallery() = runSafe {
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
                val offset = s.galleryItems.size
                val page = engine.gallery(offset = offset, limit = GALLERY_PAGE_SIZE, categoryFilter = s.galleryFilter)
                _state.update { cur ->
                    if (cur.galleryFilter != s.galleryFilter) {
                        cur.copy(galleryLoadingMore = false)
                    } else {
                        val existing = cur.galleryItems.mapTo(HashSet(cur.galleryItems.size)) { it.id }
                        val appended = page.items.filter { it.id !in existing }
                        cur.copy(
                            galleryItems = cur.galleryItems + appended,
                            galleryHasMore = page.nextCursor != null && appended.isNotEmpty(),
                            galleryLoadingMore = false,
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

    fun saveApiCredentials(apiIdText: String, apiHash: String, useTestDc: Boolean) = runSafe("API credentials sealed") {
        val parsed = apiIdText.trim().toIntOrNull()
            ?: throw IllegalArgumentException("API ID must be numeric")
        engine.saveApiCredentials(parsed, apiHash, useTestDc)
        _state.update { it.copy(hasApiCredentials = true) }
    }

    fun setTestDcEnabled(enabled: Boolean) = runSafe(
        if (enabled) "Switched to Telegram Test DC" else "Switched to Telegram Production DC",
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
    fun logout() = runSafe("Signed out") { engine.logout() }

    fun importDump(sourceFile: File) = runSafe {
        _state.update { it.copy(isLoading = true, progressMessage = "Importing dump file…") }
        try {
            val report = engine.importDump(sourceFile)
            _state.update { it.copy(importReport = report) }
            refreshHome()
            refreshFiles()
            val verdictText = when (report.verdict) {
                vaultline.model.ImportVerdict.PASSED -> "Selesai"
                vaultline.model.ImportVerdict.PASSED_WITH_WARNINGS -> "Ada peringatan"
                vaultline.model.ImportVerdict.FAILED -> "Gagal"
            }
            _effects.tryEmit(UiEffect.Message("$verdictText (${report.filesImported} berkas)"))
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
            val verdictText = when (report.verdict) {
                vaultline.model.ImportVerdict.PASSED -> "Selesai"
                vaultline.model.ImportVerdict.PASSED_WITH_WARNINGS -> "Ada peringatan"
                vaultline.model.ImportVerdict.FAILED -> "Gagal"
            }
            _effects.tryEmit(UiEffect.Message("$verdictText (${report.filesImported} berkas)"))
        } finally {
            _state.update { it.copy(isLoading = false, progressMessage = null) }
        }
    }

    fun verifySamples() = runSafe {
        _state.update { it.copy(isLoading = true, progressMessage = "Verifying samples…") }
        try {
            val report = engine.verifySample(sampleCount = 10)
            _state.update { it.copy(verificationReport = report) }
            _effects.tryEmit(UiEffect.Message(if (report.passed) "Sample verification passed" else "Sample verification reported issues"))
        } finally {
            _state.update { it.copy(isLoading = false, progressMessage = null) }
        }
    }

    fun backfillPartSizes() = runSafe {
        val count = engine.backfillPartSizes()
        _effects.tryEmit(UiEffect.Message("Backfilled $count part(s)"))
    }

    fun unlockWriteMode(phrase: String) = runSafe("Write mode unlocked") {
        engine.setReadOnlyMode(enabled = false, confirmationPhrase = phrase)
    }

    fun lockReadOnlyMode() = runSafe("Read-only mode enabled") {
        engine.setReadOnlyMode(enabled = true)
    }

    fun refreshBots() = runSafe { _state.update { it.copy(bots = engine.bots()) } }
    fun addBot(token: String, preset: BotPreset) = runSafe("Bot added") {
        engine.addBot(token, preset)
        refreshBots()
    }
    fun removeBot(botId: Long) = runSafe("Bot removed; auto-demote queued") {
        engine.removeBot(botId)
        refreshBots()
    }
    fun applyBotPreset(preset: BotPreset) = runSafe("Preset applied") {
        engine.setBotPreset(preset)
        refreshBots()
    }
    fun updateBotRate(intervalMs: Long, burst: Int, maxParallel: Int) = runSafe("Rate updated") {
        engine.updateBotRate(null, intervalMs, burst, maxParallel)
        refreshBots()
    }
    fun botHealthCheck() = runSafe("Health check complete") {
        _state.update { it.copy(bots = engine.botHealthCheck()) }
    }

    fun refreshChannels() = runSafe { _state.update { it.copy(channels = engine.channels()) } }
    fun createChannel(title: String, prefix: String, asIndex: Boolean) = runSafe("Channel created") {
        require(title.isNotBlank()) { "Channel title cannot be empty" }
        engine.createChannel(title, prefix, asIndex)
        refreshChannels()
    }
    fun selectChannel(channelId: Long) = runSafe { engine.selectChannel(channelId); refreshChannels() }
    fun toggleRollover(channel: ChannelItem, enabled: Boolean, threshold: Int = channel.partLimitThreshold) = runSafe {
        engine.setAutoRollover(channel.channelId, enabled, threshold)
        refreshChannels()
    }

    fun refreshShares() = runSafe { _state.update { it.copy(shares = engine.shares()) } }
    fun revokeShare(shareId: String) = runSafe("Share revoked") {
        engine.revokeShare(shareId)
        refreshShares()
    }

    fun refreshSync() = runSafe {
        _state.update { it.copy(syncStatus = engine.syncStatus(), syncOutbox = engine.syncOutbox()) }
    }
    fun syncNow() = runSafe("Sync status refreshed") {
        val status = engine.syncNow()
        _state.update { it.copy(syncStatus = status, syncOutbox = engine.syncOutbox()) }
    }
    fun exportSnapshotToFile(targetFile: File, onReady: (File) -> Unit) = runSafe("Snapshot exported") {
        engine.exportSnapshot(targetFile)
        onReady(targetFile)
    }
    fun importSnapshot(sourceFile: File) = runSafe {
        val ops = engine.importSnapshot(sourceFile)
        _effects.tryEmit(UiEffect.Message("Loaded $ops op(s) from snapshot"))
        refreshSync()
    }

    fun refreshBackup() = runSafe { _state.update { it.copy(backupRules = engine.backupRules()) } }
    fun addBackupRule(folderUri: String, exclusionsCsv: String, wifiOnly: Boolean, chargingOnly: Boolean) = runSafe("Backup rule saved") {
        val globs = exclusionsCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        engine.upsertBackupRule(
            BackupRule(
                id = Uuids.randomString(),
                folderUri = folderUri.trim(),
                targetParentId = null,
                wifiOnly = wifiOnly,
                chargingOnly = chargingOnly,
                exclusions = globs,
            ),
        )
        refreshBackup()
    }
    fun toggleBackupRule(rule: BackupRule) = runSafe {
        engine.upsertBackupRule(rule.copy(enabled = !rule.enabled))
        refreshBackup()
    }
    fun deleteBackupRule(ruleId: String) = runSafe("Backup rule deleted") {
        engine.deleteBackupRule(ruleId)
        refreshBackup()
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
    fun clearCache(categories: Set<CacheCategory>, includePinned: Boolean = false) = runSafe("Cache cleared") {
        engine.clearCache(categories, includePinned)
        _state.update { it.copy(thumbnailVersion = it.thumbnailVersion + 1) }
        refreshCleaner()
    }
    fun clearAllCache(includePinned: Boolean = false) = runSafe("Cache cleared") {
        engine.clearCache(CacheCategory.entries.toSet(), includePinned)
        _state.update { it.copy(thumbnailVersion = it.thumbnailVersion + 1) }
        refreshCleaner()
    }

    fun refreshProxies() = runSafe { _state.update { it.copy(proxies = engine.proxies()) } }
    fun upsertProxy(proxy: ProxyItem, secret: String? = null) = runSafe("Proxy saved") {
        engine.upsertProxy(proxy, secret)
        refreshProxies()
    }
    fun deleteProxy(proxyId: String) = runSafe("Proxy deleted") {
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
        _effects.tryEmit(UiEffect.Message("Logs cleared"))
    }

    fun exportRedactedLogs(targetDir: File) = runSafe {
        targetDir.mkdirs()
        val file = File(targetDir, "vaultline-diagnostics-${System.currentTimeMillis()}.log")
        file.writeText(engine.logger.exportText())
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
                destination = AppDestination.TRANSFERS,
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
                destination = AppDestination.TRANSFERS,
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
    ) = runSafe("HTTP download queued") {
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
    ) = runSafe("Magnet added") {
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
    ) = runSafe("Torrent started") {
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

    fun scanNextChannelPage(channelId: Long) {
        if (channelId == ALL_CHANNELS_SCAN_ID || _state.value.isScanningChannel) return
        viewModelScope.launch {
            _state.update { it.copy(isScanningChannel = true, scanError = null) }
            try {
                val (groups, cursor) = engine.scanChannel(channelId, maxPages = 3, pageSize = 50)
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

    fun importSelectedScannedGroups() = runSafe {
        val selected = _state.value.scanCandidates.filter { it.selected }
        val count = engine.importScannedGroups(selected, parentId = null)
        _state.update { it.copy(scanCandidates = it.scanCandidates.filterNot { g -> g.selected }) }
        _effects.tryEmit(UiEffect.Message("Imported $count items from channel"))
        refreshHome()
        refreshFiles()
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
    ) = runSafe("TDE1 key created") {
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
        _effects.tryEmit(UiEffect.Message("Imported $count config entries"))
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

    class Factory(private val engine: DriveEngine) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return VaultlineViewModel(engine) as T
        }
    }
}
