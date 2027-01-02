/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.screens

/**
 * Viewer riwayat read-only Stage 2. Urutan item dibalik (reverse layout)
 * supaya memuat pesan lama tidak menggeser anchor layar; semua tulisan
 * Telegram terlarang di sini — tidak ada composer kirim, tidak ada reaksi
 * kirim, tidak ada callback tombol. Satu-satunya tulisan adalah Save.
 */

import com.example.ui.components.fluidBubbleShape
import com.example.ui.components.isAppleFluid
import com.example.ui.theme.LocalAppleFluidColors
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.core.content.ContextCompat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.AddReaction
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Forward
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Reply
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.List
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import vaultline.chat.ChatOutboxEntry
import vaultline.chat.ChatWriteResult
import vaultline.chat.ChatWriteService
import vaultline.chat.ChatDialogSnapshot
import vaultline.tl.ChatKeyboardButton
import vaultline.tl.ChatPollInfo
import vaultline.tl.ChatPollOption
import vaultline.tl.ChatReactionCount
import vaultline.tl.ChatPeerRef
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.chat.VoiceRecorder
import com.example.chat.YtmVoiceFocus
import com.example.music.MusicViewModel
import com.example.ui.Formatters
import vaultline.chat.ChatMediaPayload
import vaultline.tl.ChatWaveform
import vaultline.tl.TgDocumentInfo
import com.example.ui.MainUiState
import com.example.ui.VaultlineViewModel
import com.example.ui.components.VaultlineLoadingIndicator
import com.example.ui.theme.ExpressiveRadii
import com.example.ui.components.fluidCardShape
import com.example.ui.components.VaultlineStyleDivider
import com.example.ui.components.fluidControlShape
import com.example.ui.components.fluidGroupedShape
import com.example.ui.components.fluidSheetShape
import com.example.ui.components.fluidTagShape
import kotlinx.coroutines.delay
import vaultline.chat.ChatAutoSaveRule
import vaultline.chat.ChatJson
import vaultline.chat.ChatMessageRow
import vaultline.chat.ChatSaveMode
import vaultline.chat.ChatSavedRef
import vaultline.chat.ChatTopicRow
import vaultline.tl.ChatEntityInfo
import java.io.File
import java.util.Calendar
import java.util.Locale

private sealed interface ChatDisplayItem {
    val key: String

    data class Divider(val dayStartSeconds: Int) : ChatDisplayItem {
        override val key: String get() = "divider:$dayStartSeconds"
    }

    data class Album(val messages: List<ChatMessageRow>) : ChatDisplayItem {
        override val key: String get() = "album:${messages.firstOrNull()?.groupedId ?: 0L}:${messages.firstOrNull()?.msgId ?: 0}"
    }

    data class Single(val message: ChatMessageRow) : ChatDisplayItem {
        override val key: String get() = "msg:${message.peerKey}:${message.msgId}"
    }
}

private fun ChatMessageRow.hasMedia(): Boolean =
    docId != null || docAccessHash != null || photoId != null || mediaKind != "none"

private fun ChatMessageRow.isAlbumMedia(): Boolean =
    mediaKind == "photo" || mediaKind == "gif" || mediaKind == "sticker" ||
        docMime?.startsWith("image/") == true

private fun dayStartSeconds(epochSeconds: Int, locale: Locale): Int {
    if (epochSeconds <= 0) return 0
    val calendar = Calendar.getInstance(locale)
    calendar.timeInMillis = epochSeconds * 1000L
    calendar.set(Calendar.HOUR_OF_DAY, 0)
    calendar.set(Calendar.MINUTE, 0)
    calendar.set(Calendar.SECOND, 0)
    calendar.set(Calendar.MILLISECOND, 0)
    return (calendar.timeInMillis / 1000L).toInt()
}

private fun buildDisplayItems(
    messagesAscending: List<ChatMessageRow>,
    topicId: Int,
    locale: Locale,
): List<ChatDisplayItem> {
    val filtered = if (topicId > 0) {
        messagesAscending.filter { it.topicId == topicId || it.msgId == topicId }
    } else {
        messagesAscending
    }
    // Urutan menurun untuk reverseLayout: item pertama menempel di bawah
    // (pesan terbaru). Divider hari ditambahkan di AKHIR blok harinya dalam
    // urutan ini supaya visualnya muncul di ATAS pesan pertama hari itu.
    val desc = filtered.asReversed()
    val out = ArrayList<ChatDisplayItem>()
    var index = 0
    while (index < desc.size) {
        val day = dayStartSeconds(desc[index].date, locale)
        while (index < desc.size && dayStartSeconds(desc[index].date, locale) == day) {
            val message = desc[index]
            if (message.groupedId != 0L && message.isAlbumMedia()) {
                val album = ArrayList<ChatMessageRow>()
                var cursor = index
                while (cursor < desc.size &&
                    desc[cursor].groupedId == message.groupedId &&
                    desc[cursor].isAlbumMedia() &&
                    dayStartSeconds(desc[cursor].date, locale) == day
                ) {
                    album.add(desc[cursor])
                    cursor++
                }
                if (album.size >= 2) {
                    out.add(ChatDisplayItem.Album(album))
                    index = cursor
                    continue
                }
            }
            out.add(ChatDisplayItem.Single(message))
            index++
        }
        if (day > 0) out.add(ChatDisplayItem.Divider(day))
    }
    return out
}

internal fun safeEntityRange(text: String, entity: ChatEntityInfo): IntRange? {
    if (entity.length <= 0 || text.isEmpty()) return null
    var start = entity.offset.toLong().coerceIn(0L, text.length.toLong()).toInt()
    var end = (entity.offset.toLong() + entity.length.toLong())
        .coerceIn(start.toLong(), text.length.toLong()).toInt()
    if (start > 0 && start < text.length && text[start - 1].isHighSurrogate() && text[start].isLowSurrogate()) {
        start--
    }
    if (end > start && end < text.length && text[end - 1].isHighSurrogate() && text[end].isLowSurrogate()) {
        end++
    }
    return if (end > start) start until end else null
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatViewerScreen(
    state: MainUiState,
    vm: VaultlineViewModel,
    onBack: () -> Unit,
    onOpenTopics: () -> Unit,
    onOpenBerkas: () -> Unit,
    onOpenGateSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val peerKey = state.chatOpenPeerKey ?: return
    key(peerKey, state.chatOpenTopicId) {
        ChatViewerContent(
            state = state,
            vm = vm,
            peerKey = peerKey,
            topicId = state.chatOpenTopicId,
            onBack = onBack,
            onOpenTopics = onOpenTopics,
            onOpenBerkas = onOpenBerkas,
            onOpenGateSettings = onOpenGateSettings,
            modifier = modifier,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatViewerContent(
    state: MainUiState,
    vm: VaultlineViewModel,
    peerKey: String,
    topicId: Int,
    onBack: () -> Unit,
    onOpenTopics: () -> Unit,
    onOpenBerkas: () -> Unit,
    onOpenGateSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appLocale = LocalConfiguration.current.locales.get(0)
    val peer = state.chatOpenPeer
    val viewerContext = LocalContext.current
    val isForum = peer?.isForum == true
    val title = peer?.displayName ?: peerKey
    var searchActive by rememberSaveable(peerKey) { mutableStateOf(false) }
    var searchQuery by rememberSaveable(peerKey) { mutableStateOf("") }
    var onlineSearch by rememberSaveable(peerKey) { mutableStateOf(false) }
    var selectionMode by remember(peerKey) { mutableStateOf(false) }
    var selectedRefs by remember(peerKey) { mutableStateOf<Set<ChatSavedRef>>(emptySet()) }
    var showAutoSave by remember(peerKey, topicId) { mutableStateOf(false) }
    var menuOpen by remember(peerKey) { mutableStateOf(false) }
    // Stage 3: composer interaktif.
    val chatLocked = state.settings.chatWriteLocked || state.settings.readOnlyMode
    val isBotPeer = peer?.isBot == true
    var composerText by remember(peerKey, topicId) {
        mutableStateOf(
            runCatching { vm.loadChatDraft(peerKey, topicId)?.text }
                .getOrNull()
                ?.let { TextFieldValue(it, TextRange(it.length)) }
                ?: TextFieldValue("")
        )
    }
    var replyTarget by remember(peerKey, topicId) { mutableStateOf<ChatMessageRow?>(null) }
    var editTarget by remember(peerKey, topicId) { mutableStateOf<ChatMessageRow?>(null) }
    var pickerForMsgId by remember(peerKey, topicId) { mutableStateOf<Int?>(null) }
    var forwardIds by remember(peerKey, topicId) { mutableStateOf<List<Int>>(emptyList()) }
    var showForwardPicker by remember(peerKey, topicId) { mutableStateOf(false) }
    var replyKeyboardHidden by remember(peerKey, topicId) { mutableStateOf(false) }
    var showScrollFab by remember(peerKey, topicId) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // Stage 4: lampiran, catatan suara, drawer GIF/stiker, viewer media.
    val s4Context = LocalContext.current
    var showAttachSheet by remember(peerKey) { mutableStateOf(false) }
    var showVaultlinePicker by remember(peerKey) { mutableStateOf(false) }
    var showGifDrawer by remember(peerKey) { mutableStateOf(false) }
    var showStickerDrawer by remember(peerKey) { mutableStateOf(false) }
    var pendingAttachments by remember(peerKey) { mutableStateOf<List<PendingAttachment>>(emptyList()) }
    var viewerTarget by remember(peerKey) { mutableStateOf<Triple<File, String, String>?>(null) }
    var selectedStickerSetId by remember(peerKey) { mutableStateOf<Long?>(null) }
    var s4ErrorText by remember(peerKey) { mutableStateOf<String?>(null) }
    val voiceRecorder = remember { VoiceRecorder(s4Context) }
    var voiceRecording by remember(peerKey) { mutableStateOf(false) }
    var voicePaused by remember(peerKey) { mutableStateOf(false) }
    var voiceElapsedMs by remember(peerKey) { mutableLongStateOf(0L) }
    var voicePeaks by remember(peerKey) { mutableStateOf<List<Float>>(emptyList()) }
    var voiceWasPlaying by remember(peerKey) { mutableStateOf(false) }
    var showVoicePermissionRationale by remember(peerKey) { mutableStateOf(false) }
    val s4ViewModelOwner = androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner.current
    val s4MusicVm: MusicViewModel? = if (s4ViewModelOwner != null) {
        androidx.lifecycle.viewmodel.compose.viewModel<MusicViewModel>(
            viewModelStoreOwner = s4ViewModelOwner,
        )
    } else {
        null
    }
    LaunchedEffect(s4MusicVm) { YtmVoiceFocus.attach(s4MusicVm) }

    fun startVoiceRecording() {
        val granted = ContextCompat.checkSelfPermission(
            s4Context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return
        voiceWasPlaying = YtmVoiceFocus.pauseForVoiceNote()
        val started = runCatching { voiceRecorder.start() }
        started.onSuccess {
            voicePeaks = emptyList()
            voiceElapsedMs = 0L
            voicePaused = false
            voiceRecording = true
        }.onFailure {
            if (voiceWasPlaying) {
                YtmVoiceFocus.restoreAfterVoiceNote(true)
                voiceWasPlaying = false
            }
            s4ErrorText = it.message ?: "RECORD_FAILED"
        }
    }

    fun stopVoiceAndSend() {
        val recording = voiceRecorder.stop(voicePeaks.toFloatArray())
        voiceRecording = false
        voicePaused = false
        voicePeaks = emptyList()
        if (voiceWasPlaying) {
            YtmVoiceFocus.restoreAfterVoiceNote(true)
            voiceWasPlaying = false
        }
        if (recording == null || recording.durationMs < 500L) {
            recording?.file?.delete()
            return
        }
        val waveformBytes = ChatWaveform.fromPeakAmplitudes(recording.peaks)
        val rt = replyTarget
        val replyId = rt?.msgId ?: 0
        val topId = if (topicId > 0 && rt != null) {
            if (rt.replyToTopId > 0) rt.replyToTopId else topicId
        } else if (topicId > 0) {
            topicId
        } else {
            rt?.replyToTopId ?: 0
        }
        vm.sendChatMediaUploads(
            payloads = listOf(
                ChatMediaPayload.UploadSingle(
                    localPath = recording.file.absolutePath,
                    displayName = recording.file.name,
                    mimeType = recording.mimeType,
                    isPhoto = false,
                    durationSec = recording.durationMs / 1000.0,
                    voice = true,
                    waveformB64 = java.util.Base64.getEncoder().encodeToString(waveformBytes),
                ),
            ),
            caption = "",
            topicId = topicId,
            replyToMsgId = replyId,
            replyToTopId = topId,
        )
        replyTarget = null
    }

    fun cancelVoiceRecording() {
        voiceRecorder.cancel()
        voiceRecording = false
        voicePaused = false
        voicePeaks = emptyList()
        voiceElapsedMs = 0L
        if (voiceWasPlaying) {
            YtmVoiceFocus.restoreAfterVoiceNote(true)
            voiceWasPlaying = false
        }
    }

    LaunchedEffect(voiceRecording) {
        while (voiceRecording) {
            if (!voicePaused) {
                voicePeaks = voicePeaks + voiceRecorder.peakNow()
                voiceElapsedMs = voiceRecorder.elapsedMs()
            }
            kotlinx.coroutines.delay(120L)
        }
    }

    val voicePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            startVoiceRecording()
        } else {
            showVoicePermissionRationale = true
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch(Dispatchers.IO) {
                val imported = uris.mapNotNull { uri -> importUriToCacheFile(s4Context, uri) }
                withContext(Dispatchers.Main) {
                    pendingAttachments = pendingAttachments + imported
                }
            }
        }
    }

    val documentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch(Dispatchers.IO) {
                val imported = uris.mapNotNull { uri -> importUriToCacheFile(s4Context, uri) }
                withContext(Dispatchers.Main) {
                    pendingAttachments = pendingAttachments + imported
                }
            }
        }
    }

    val replyKeyboard = remember(peerKey, state.chatMessages) {
        if (replyKeyboardHidden) null
        else {
            val store = runCatching { vm.loadActiveReplyKeyboard(peerKey) }.getOrNull()
            store
        }
    }

    LaunchedEffect(composerText.text, peerKey, topicId) {
        if (composerText.text.isBlank()) return@LaunchedEffect
        delay(600L)
        vm.saveChatDraft(composerText.text, topicId, replyTarget?.msgId ?: 0)
    }

    LaunchedEffect(composerText.text, peerKey) {
        if (composerText.text.isNotBlank()) {
            vm.notifyChatTyping(topicId)
        }
    }

    LaunchedEffect(state.chatBotAnswer) {
        val answer = state.chatBotAnswer ?: return@LaunchedEffect
        scope.launch { vm.consumeChatBotAnswer() }
        val answerUrl = answer.url
        val answerMessage = answer.message
        when {
            !answerUrl.isNullOrBlank() -> openSafeUrl(viewerContext, answerUrl)
            !answerMessage.isNullOrBlank() -> vm.emitMessage(answerMessage)
        }
    }

    LaunchedEffect(state.chatWriteError) {
        val err = state.chatWriteError ?: return@LaunchedEffect
        if (err == "locked") {
            vm.emitMessageRes(R.string.chat_write_error_locked)
        } else {
            vm.emitMessage(err)
        }
        vm.consumeChatWriteError()
    }

    LaunchedEffect(searchActive, searchQuery, onlineSearch, peerKey) {
        if (!searchActive) return@LaunchedEffect
        if (searchQuery.trim().length < 2) {
            vm.searchChat("", peerKey, false)
        } else {
            delay(300L)
            vm.searchChat(searchQuery, peerKey, onlineSearch)
        }
    }

    LaunchedEffect(showAutoSave, peerKey, topicId) {
        if (showAutoSave) vm.loadChatAutoSaveRule(peerKey, topicId)
    }

    BackHandler(enabled = searchActive || selectionMode) {
        when {
            searchActive -> {
                searchActive = false
                searchQuery = ""
                onlineSearch = false
                vm.searchChat("", peerKey, false)
            }
            selectionMode -> {
                selectionMode = false
                selectedRefs = emptySet()
            }
        }
    }

    fun toggleSelection(row: ChatMessageRow) {
        if (!row.hasMedia()) return
        selectionMode = true
        val ref = ChatSavedRef(row.peerKey, row.msgId)
        selectedRefs = if (ref in selectedRefs) selectedRefs - ref else selectedRefs + ref
    }

    val allMessages = state.chatMessages
    val displayItems = remember(allMessages, topicId, appLocale) {
        buildDisplayItems(allMessages, topicId, appLocale)
    }
    val listState = rememberSaveable(peerKey, topicId, saver = LazyListState.Saver) {
        LazyListState()
    }
    val pinned = remember(allMessages) { allMessages.lastOrNull { it.isPinned } }
    val highlightId = state.chatHighlightedMsgId
    var lastHandledHighlight by remember(peerKey) { mutableStateOf<Int?>(null) }

    LaunchedEffect(peerKey, topicId, allMessages.lastOrNull()?.msgId) {
        val lastId = allMessages.lastOrNull()?.msgId ?: 0
        if (lastId > 0 && !chatLocked) {
            vm.markChatReadHistory(lastId, topicId)
        }
    }

    LaunchedEffect(highlightId, displayItems) {
        val target = highlightId ?: return@LaunchedEffect
        if (lastHandledHighlight == target) return@LaunchedEffect
        val index = displayItems.indexOfFirst { item ->
            when (item) {
                is ChatDisplayItem.Single -> item.message.msgId == target
                is ChatDisplayItem.Album -> item.messages.any { it.msgId == target }
                is ChatDisplayItem.Divider -> false
            }
        }
        if (index >= 0) {
            lastHandledHighlight = target
            listState.animateScrollToItem(index)
            delay(2600L)
            vm.setChatHighlightedMsgId(null)
        }
    }

    LaunchedEffect(listState, displayItems.size) {
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            displayItems.isNotEmpty() && lastVisible >= displayItems.lastIndex - 3
        }.collect { shouldLoad ->
            if (shouldLoad) vm.loadOlderChatHistory()
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val firstVisible = info.visibleItemsInfo.firstOrNull()?.index ?: 0
            firstVisible > 2
        }.collect { showScrollFab = it }
    }

    Column(modifier = modifier.fillMaxSize().widthIn(max = 1000.dp)) {
        if (selectionMode) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        selectionMode = false
                        selectedRefs = emptySet()
                    },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.chat_clear_selection_cd),
                    )
                }
                Text(
                    text = stringResource(R.string.chat_selected_count, selectedRefs.size),
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        vm.saveChatBatch(selectedRefs.toList(), ChatSaveMode.LOCAL_INDEX_ONLY)
                        selectionMode = false
                        selectedRefs = emptySet()
                    },
                    enabled = selectedRefs.isNotEmpty(),
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = stringResource(R.string.chat_save_to_vaultline),
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.cd_more_options),
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.chat_save_local_only)) },
                            onClick = {
                                menuOpen = false
                                vm.saveChatBatch(selectedRefs.toList(), ChatSaveMode.LOCAL_INDEX_ONLY)
                                selectionMode = false
                                selectedRefs = emptySet()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.chat_save_forward_storage)) },
                            onClick = {
                                menuOpen = false
                                vm.saveChatBatch(selectedRefs.toList(), ChatSaveMode.FORWARD_TO_STORAGE)
                                selectionMode = false
                                selectedRefs = emptySet()
                            },
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = title.take(1).uppercase(appLocale),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (peer?.isVerified == true) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = stringResource(R.string.chat_badge_verified_cd),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        if (peer?.isBot == true) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.chat_badge_bot),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (peer?.isForum == true) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.chat_badge_forum),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    val subtitle = peer?.username?.let { "@$it" }
                        ?: if (peer != null && peer.title.isBlank()) {
                            peer.displayName
                        } else {
                            stringResource(R.string.chat_viewer_readonly)
                        }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (isForum) {
                    IconButton(onClick = onOpenTopics, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.List,
                            contentDescription = stringResource(R.string.chat_topics_title),
                        )
                    }
                }
                IconButton(onClick = { searchActive = !searchActive }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = stringResource(R.string.chat_viewer_search_hint),
                    )
                }
                IconButton(onClick = { showAutoSave = true }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.FolderOpen,
                        contentDescription = stringResource(R.string.chat_autosave_title),
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.cd_more_options),
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.chat_save_select)) },
                            onClick = {
                                menuOpen = false
                                selectionMode = true
                            },
                        )
                        if (isForum) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.chat_topics_title)) },
                                onClick = {
                                    menuOpen = false
                                    onOpenTopics()
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.chat_autosave_title)) },
                            onClick = {
                                menuOpen = false
                                showAutoSave = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.chat_action_berkas)) },
                            onClick = {
                                menuOpen = false
                                onOpenBerkas()
                            },
                        )
                    }
                }
            }
        }

        val sync = state.chatSync
        val pillText = when {
            sync.floodWaitSeconds > 0 -> stringResource(R.string.chat_cooldown, sync.floodWaitSeconds)
            sync.syncing -> stringResource(R.string.chat_syncing)
            !sync.online -> stringResource(R.string.chat_offline)
            else -> null
        }
        if (pillText != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                Surface(shape = fluidTagShape(), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Text(
                        text = pillText,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }

        if (searchActive) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        onlineSearch = false
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.chat_viewer_search_hint), maxLines = 1) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = stringResource(R.string.chat_viewer_search_hint),
                        )
                    },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                        unfocusedIndicatorColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                )
                TextButton(
                    onClick = { onlineSearch = true },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.chat_search_online))
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (searchActive) {
                val results = state.chatSearchResults.filter { it.peerKey == peerKey }
                if (results.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(R.string.chat_search_no_results),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(results, key = { "search:${it.msgId}" }) { row ->
                            Surface(
                                shape = fluidCardShape(),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        searchActive = false
                                        searchQuery = ""
                                        onlineSearch = false
                                        vm.jumpToChatMessage(row.msgId)
                                    },
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = row.text.ifBlank { row.docName ?: row.photoName ?: "" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = chatDateLabel(row.date, appLocale),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (displayItems.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (state.chatLoadingHistory) {
                        VaultlineLoadingIndicator()
                    } else {
                        Text(
                            text = stringResource(R.string.chat_no_dialogs_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    reverseLayout = true,
                    modifier = Modifier.fillMaxSize().testTag("chat_viewer_list:$peerKey"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (state.chatLoadingHistory) {
                        item(key = "loading-older") {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                VaultlineLoadingIndicator()
                            }
                        }
                    }
                    items(displayItems, key = { it.key }) { item ->
                        when (item) {
                            is ChatDisplayItem.Divider -> {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Surface(
                                        shape = fluidTagShape(),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ) {
                                        Text(
                                            text = chatDateLabel(item.dayStartSeconds, appLocale),
                                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                            is ChatDisplayItem.Album -> {
                                ChatAlbumBubble(
                                    messages = item.messages,
                                    allMessages = allMessages,
                                    highlighted = highlightId != null && item.messages.any { it.msgId == highlightId },
                                    selectionMode = selectionMode,
                                    selectedRefs = selectedRefs,
                                    onToggleSelection = { toggleSelection(it) },
                                    onSave = { row ->
                                        vm.saveChatMessage(
                                            ChatSavedRef(row.peerKey, row.msgId),
                                            ChatSaveMode.LOCAL_INDEX_ONLY,
                                        )
                                    },
                                    onOpenSaved = { vm.openSavedChatFile(it) },
                                    mediaFiles = state.chatMediaFiles,
                                    onEnsureMediaDownload = { msgId, thumb ->
                                        vm.ensureChatMediaDownload(msgId, thumb)
                                    },
                                )
                            }
                            is ChatDisplayItem.Single -> {
                                val msgIndex = allMessages.indexOfFirst { it.msgId == item.message.msgId }
                                val prevMsg = if (msgIndex > 0) allMessages[msgIndex - 1] else null
                                val grouped = msgIndex >= 0 && isGroupedWithPrev(allMessages, msgIndex)
                                val isGroupHead = !grouped
                                val isGroupTail = msgIndex >= 0 &&
                                    (msgIndex == allMessages.lastIndex ||
                                        !isGroupedWithPrev(allMessages, msgIndex + 1))
                                val peerKind = ChatPeerRef.of(peerKey)?.kind?.name?.lowercase() ?: ""
                                ChatMessageBubble(
                                    row = item.message,
                                    allMessages = allMessages,
                                    peerTitle = title,
                                    ownDisplayName = state.authState.displayName
                                        ?: state.authState.username
                                        ?: title,
                                    highlighted = highlightId == item.message.msgId,
                                    selectionMode = selectionMode,
                                    selected = ChatSavedRef(item.message.peerKey, item.message.msgId) in selectedRefs,
                                    showSenderName = shouldShowSenderName(item.message, peerKind, isGroupHead),
                                    isGroupTail = isGroupTail,
                                    isGroupHead = isGroupHead,
                                    chatLocked = chatLocked,
                                    onToggleSelection = { toggleSelection(item.message) },
                                    onJumpToMessage = { vm.jumpToChatMessage(it) },
                                    onSaveLocal = {
                                        vm.saveChatMessage(
                                            ChatSavedRef(item.message.peerKey, item.message.msgId),
                                            ChatSaveMode.LOCAL_INDEX_ONLY,
                                        )
                                    },
                                    onSaveForward = {
                                        vm.saveChatMessage(
                                            ChatSavedRef(item.message.peerKey, item.message.msgId),
                                            ChatSaveMode.FORWARD_TO_STORAGE,
                                        )
                                    },
                                    onOpenSaved = { vm.openSavedChatFile(it) },
                                    mediaFiles = state.chatMediaFiles,
                                    mediaProgress = state.chatMediaProgress,
                                    onEnsureMediaDownload = { msgId, thumb ->
                                        vm.ensureChatMediaDownload(msgId, thumb)
                                    },
                                    onOpenMedia = { file, kind, name ->
                                        viewerTarget = Triple(file, kind, name)
                                    },
                                    onOpenDiscussion = {
                                        vm.openChatDiscussion(item.message.peerKey, item.message.msgId)
                                    },
                                    onSearchTag = { tag ->
                                        searchActive = true
                                        searchQuery = tag.trim().trimStart('@', '#')
                                        onlineSearch = false
                                    },
                                    onReply = {
                                        replyTarget = item.message
                                        editTarget = null
                                    },
                                    onEdit = {
                                        editTarget = item.message
                                        replyTarget = null
                                        composerText = TextFieldValue(
                                            item.message.text,
                                            TextRange(item.message.text.length),
                                        )
                                    },
                                    onDelete = { vm.deleteChatMessages(listOf(item.message.msgId)) },
                                    onPinToggle = { pinned ->
                                        vm.pinChatMessage(item.message.msgId, pinned)
                                    },
                                    onForward = {
                                        forwardIds = listOf(item.message.msgId)
                                        showForwardPicker = true
                                    },
                                    onReact = { payload ->
                                        when {
                                            payload.startsWith("vote:") -> vm.sendChatVote(
                                                item.message.msgId,
                                                listOf(payload.removePrefix("vote:")),
                                            )
                                            payload.startsWith("callback:") -> vm.tapChatBotCallback(
                                                item.message.msgId,
                                                payload.removePrefix("callback:"),
                                            )
                                            payload == "unsupported" -> vm.emitMessageRes(
                                                R.string.chat_bot_unsupported_button,
                                            )
                                            else -> vm.sendChatReaction(
                                                item.message.msgId,
                                                listOf(payload),
                                            )
                                        }
                                    },
                                    onPickReaction = { pickerForMsgId = item.message.msgId },
                                )
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(28.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.background.copy(alpha = 0f),
                                    MaterialTheme.colorScheme.background,
                                ),
                            ),
                        ),
                )
            }

            pinned?.let { pinnedRow ->
                Surface(
                    shape = fluidCardShape(),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .fillMaxWidth()
                        .clickable { vm.jumpToChatMessage(pinnedRow.msgId) }
                        .testTag("chat_pinned_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PushPin,
                            contentDescription = stringResource(R.string.chat_badge_pinned),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.chat_pinned_message),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                            )
                            Text(
                                text = pinnedRow.text.ifBlank {
                                    pinnedRow.docName ?: pinnedRow.photoName ?: ""
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            if (showScrollFab && !searchActive) {
                FloatingActionButton(
                    onClick = {
                        scope.launch {
                            listState.animateScrollToItem(0)
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp)
                        .testTag("chat_scroll_bottom_fab"),
                    // APPLE_FLUID: FAB kotak satin klasik; M3E tetap default
                    // tema (`shapes.large`) persis seperti sebelumnya.
                    shape = if (isAppleFluid()) fluidCardShape() else MaterialTheme.shapes.large,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.chat_scroll_bottom_cd),
                    )
                }
            }
        }

        if (pickerForMsgId != null) {
            val available: List<String> = ChatWriteService.FALLBACK_REACTIONS
            ReactionPickerSheet(
                reactions = available,
                onPick = { emoji ->
                    val targetId = pickerForMsgId
                    pickerForMsgId = null
                    if (targetId != null) vm.sendChatReaction(targetId, listOf(emoji))
                },
                onDismiss = { pickerForMsgId = null },
            )
        }
        if (showForwardPicker) {
            ForwardPickerSheet(
                dialogs = state.chatDialogs,
                onPick = { destKey ->
                    showForwardPicker = false
                    vm.forwardChatMessages(
                        fromPeerKey = peerKey,
                        ids = forwardIds,
                        toPeerKey = destKey,
                        dropAuthor = true,
                        dropMediaCaptions = false,
                        topMsgId = null,
                    )
                },
                onDismiss = { showForwardPicker = false },
            )
        }

        val peerOutbox = state.chatOutbox.filter { it.peerKey == peerKey }
        if (peerOutbox.isNotEmpty()) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    peerOutbox.takeLast(5).forEach { entry ->
                        OutboxRow(
                            entry = entry,
                            onRetry = { vm.retryChatOutbox(entry.localId) },
                            onDiscard = { vm.discardChatOutbox(entry.localId) },
                        )
                    }
                }
            }
        }
        ChatComposerBar(
            locked = chatLocked,
            draftText = composerText,
            onDraftChange = { value ->
                val next = value.copy(text = value.text.take(MAX_COMPOSER_CHARS))
                composerText = next
                if (next.text.isNotBlank()) vm.notifyChatTyping(topicId)
            },
            canSend = composerText.text.isNotBlank() && !chatLocked,
            replyPreview = replyTarget,
            editTarget = editTarget,
            onCancelReplyEdit = {
                replyTarget = null
                editTarget = null
                composerText = TextFieldValue("")
            },
            onUnlockTap = { onOpenGateSettings() },
            onSend = { _silent ->
                val text = composerText.text
                val editing = editTarget
                if (editing != null) {
                    val (plain, ents) = extractComposerEntities(text, editing.entitiesJson)
                    vm.editChatMessage(editing.msgId, plain, ents)
                    editTarget = null
                } else {
                    val rt = replyTarget
                    val (plain, ents) = extractComposerEntities(text, null)
                    val replyId = rt?.msgId ?: 0
                    val topId = if (topicId > 0 && rt != null) {
                        if (rt.replyToTopId > 0) rt.replyToTopId else topicId
                    } else if (topicId > 0) {
                        topicId
                    } else {
                        rt?.replyToTopId ?: 0
                    }
                    vm.sendChatText(
                        text = plain,
                        topicId = topicId,
                        replyToMsgId = replyId,
                        replyToTopId = topId,
                        entities = ents,
                    )
                    replyTarget = null
                }
                composerText = TextFieldValue("")
            },
            onFormatBold = {
                composerText = wrapSelection(composerText, "**", "**", "bold")
            },
            onFormatItalic = {
                composerText = wrapSelection(composerText, "_", "_", "italic")
            },
            onFormatCode = {
                composerText = wrapSelection(composerText, "`", "`", "code")
            },
            onBotCommands = { vm.loadChatBotCommands(peerKey) },
            botCommands = state.chatBotCommands,
            isBotPeer = isBotPeer,
            replyKeyboard = if (replyKeyboardHidden) null else replyKeyboard,
            onReplyKeyboardButton = { label ->
                composerText = TextFieldValue(label, TextRange(label.length))
            },
            onHideReplyKeyboard = { replyKeyboardHidden = true },
            onAttachClick = { showAttachSheet = true },
            voiceRecording = voiceRecording,
            voicePeaks = voicePeaks,
            voiceElapsedMs = voiceElapsedMs,
            voicePaused = voicePaused,
            voiceIsOpus = voiceRecorder.usesOpusOgg(),
            onVoiceStart = {
                val granted = ContextCompat.checkSelfPermission(
                    s4Context,
                    Manifest.permission.RECORD_AUDIO,
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    startVoiceRecording()
                } else {
                    voicePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            onVoiceSend = { stopVoiceAndSend() },
            onVoiceCancel = { cancelVoiceRecording() },
            onVoicePauseToggle = {
                if (voicePaused) {
                    voiceRecorder.resume()
                    voicePaused = false
                } else {
                    voiceRecorder.pause()
                    voicePaused = true
                }
            },
        )
    }

    // Stage 4: error media jujur + sheet lampiran/drawer/viewer.
    val s4Error = s4ErrorText ?: state.chatMediaError
    if (s4Error != null) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = fluidCardShape(),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Text(
                    text = if (s4Error == "VAULTLINE_DOWNLOAD_FAILED") {
                        stringResource(R.string.chat_s4_media_failed)
                    } else {
                        s4Error
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        s4ErrorText = null
                        vm.clearChatMediaError()
                    },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.chat_s4_attach_close),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }

    if (showVoicePermissionRationale) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showVoicePermissionRationale = false },
            title = { Text(stringResource(R.string.chat_s4_voice_permission_title)) },
            text = { Text(stringResource(R.string.chat_s4_voice_permission_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showVoicePermissionRationale = false
                        voicePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showVoicePermissionRationale = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    if (showAttachSheet) {
        AttachmentPickerSheet(
            onPhotoVideo = {
                showAttachSheet = false
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                )
            },
            onDocument = {
                showAttachSheet = false
                documentLauncher.launch(arrayOf("*/*"))
            },
            onVaultline = {
                showAttachSheet = false
                showVaultlinePicker = true
            },
            onGifs = {
                showAttachSheet = false
                vm.refreshChatStickers()
                showGifDrawer = true
            },
            onStickers = {
                showAttachSheet = false
                vm.refreshChatStickers()
                showStickerDrawer = true
            },
            onDismiss = { showAttachSheet = false },
        )
    }

    if (pendingAttachments.isNotEmpty()) {
        AttachmentPreviewSheet(
            items = pendingAttachments,
            onDismiss = { pendingAttachments = emptyList() },
            onRemove = { att ->
                pendingAttachments = pendingAttachments.filterNot { it.localPath == att.localPath }
            },
            onSend = { items, caption, compress, spoiler, forceFile ->
                val rt = replyTarget
                val replyId = rt?.msgId ?: 0
                val topId = if (topicId > 0 && rt != null) {
                    if (rt.replyToTopId > 0) rt.replyToTopId else topicId
                } else if (topicId > 0) {
                    topicId
                } else {
                    rt?.replyToTopId ?: 0
                }
                scope.launch(Dispatchers.IO) {
                    val prepared = items.map { att ->
                        val base = if (compress) compressImageAttachment(s4Context, att) else att
                        ChatMediaPayload.UploadSingle(
                            localPath = base.localPath,
                            displayName = base.displayName,
                            mimeType = base.mimeType,
                            isPhoto = base.isPhoto,
                            forceFile = forceFile,
                            spoiler = spoiler,
                            width = base.width,
                            height = base.height,
                            durationSec = base.durationSec,
                        )
                    }
                    withContext(Dispatchers.Main) {
                        pendingAttachments = emptyList()
                        vm.sendChatMediaUploads(
                            payloads = prepared,
                            caption = caption,
                            topicId = topicId,
                            replyToMsgId = replyId,
                            replyToTopId = topId,
                        )
                        replyTarget = null
                    }
                }
            },
        )
    }

    if (showVaultlinePicker) {
        val vaultlineFiles = (state.files.filterNot { it.isFolder } +
            state.recentFiles.filterNot { it.isFolder })
            .distinctBy { it.id }
            .take(40)
        VaultlinePickerSheet(
            files = vaultlineFiles,
            onPick = { item ->
                showVaultlinePicker = false
                vm.sendChatVaultlineFile(item)
            },
            onDismiss = { showVaultlinePicker = false },
        )
    }

    if (showGifDrawer) {
        GifDrawerSheet(
            gifs = state.chatSavedGifs,
            onSend = { gif ->
                showGifDrawer = false
                vm.sendChatExistingMedia(
                    ChatMediaPayload.Existing(
                        isPhoto = false,
                        id = gif.docId,
                        accessHash = gif.accessHash,
                        fileRefB64 = gif.fileRefB64,
                    ),
                )
            },
            onToggleSave = { gif ->
                val doc = TgDocumentInfo(
                    id = gif.docId,
                    accessHash = gif.accessHash,
                    fileReference = runCatching {
                        java.util.Base64.getDecoder().decode(gif.fileRefB64)
                    }.getOrDefault(ByteArray(0)),
                    date = gif.date,
                    mimeType = gif.mimeType,
                    size = gif.sizeBytes,
                    dcId = gif.dcId,
                )
                vm.saveChatGif(doc, unsave = true)
            },
            onDismiss = { showGifDrawer = false },
        )
    }

    if (showStickerDrawer) {
        StickerDrawerSheet(
            sets = state.chatStickerSets,
            docsBySet = state.chatStickerDocs,
            selectedSetId = selectedStickerSetId,
            onSelectSet = { set ->
                selectedStickerSetId = set.setId
                vm.loadChatStickerSetDocuments(set.setId, set.accessHash)
            },
            onSendDoc = { doc ->
                showStickerDrawer = false
                vm.sendChatExistingDocument(doc)
            },
            onDismiss = { showStickerDrawer = false },
        )
    }

    viewerTarget?.let { (file, kind, name) ->
        ChatMediaViewerDialog(
            file = file,
            kind = kind,
            displayName = name,
            onDismiss = { viewerTarget = null },
        )
    }

    if (showAutoSave) {
        ChatAutoSaveDialog(
            state = state,
            peerKey = peerKey,
            topicId = topicId,
            onDismiss = { showAutoSave = false },
            onApply = { rule ->
                vm.saveChatAutoSaveRule(rule)
                showAutoSave = false
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatMessageBubble(
    row: ChatMessageRow,
    allMessages: List<ChatMessageRow>,
    peerTitle: String,
    ownDisplayName: String,
    highlighted: Boolean,
    selectionMode: Boolean,
    selected: Boolean,
    showSenderName: Boolean,
    isGroupTail: Boolean,
    isGroupHead: Boolean,
    chatLocked: Boolean,
    onToggleSelection: () -> Unit,
    onJumpToMessage: (Int) -> Unit,
    onSaveLocal: () -> Unit,
    onSaveForward: () -> Unit,
    onOpenSaved: (String) -> Unit,
    onOpenDiscussion: () -> Unit,
    onSearchTag: (String) -> Unit,
    onReply: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPinToggle: (pinned: Boolean) -> Unit,
    onForward: () -> Unit,
    onReact: (emoticon: String) -> Unit,
    onPickReaction: () -> Unit,
    mediaFiles: Map<String, String> = emptyMap(),
    mediaProgress: Map<String, Float> = emptyMap(),
    onEnsureMediaDownload: (Int, String?) -> Unit = { _, _ -> },
    onOpenMedia: (File, String, String) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier,
) {
    val appLocale = LocalConfiguration.current.locales.get(0)
    if (row.serviceKind != null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .testTag("chat_service_message_${row.msgId}"),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = fluidTagShape(),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Text(
                    text = stringResource(R.string.chat_service_message),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        return
    }
    val entities = remember(row.entitiesJson) { ChatJson.entitiesFromJson(row.entitiesJson) }
    val reactions = remember(row.reactionsJson) { ChatJson.reactionsFromJson(row.reactionsJson) }
    val keyboardRows = remember(row.keyboardJson) { ChatJson.keyboardFromJson(row.keyboardJson) }
    val poll = remember(row.pollJson) { ChatJson.pollFromJson(row.pollJson) }
    val context = LocalContext.current
    val senderName = when {
        row.isOutgoing -> ownDisplayName
        !row.fromName.isNullOrBlank() -> row.fromName
        else -> peerTitle
    }
    val quoted = remember(allMessages, row.replyToMsgId, row.replyPeerKey) {
        if (row.replyToMsgId > 0) {
            allMessages.firstOrNull { it.msgId == row.replyToMsgId }
        } else {
            null
        }
    }
    val options = remember(row, chatLocked) {
        buildMessageOptions(
            outgoing = row.isOutgoing,
            hasMedia = row.hasMedia(),
            isPinned = row.isPinned,
            locked = chatLocked,
        )
    }
    var menuOpen by remember(row.msgId) { mutableStateOf(false) }
    val chatIsFluid = isAppleFluid()
    val bubbleColor = when {
        chatIsFluid && row.isOutgoing && !highlighted -> MaterialTheme.colorScheme.primary
        chatIsFluid && !row.isOutgoing && !highlighted -> LocalAppleFluidColors.current.secondaryWell
        highlighted -> MaterialTheme.colorScheme.primaryContainer
        row.isOutgoing -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val bubbleOnColor = when {
        chatIsFluid && row.isOutgoing && !highlighted -> MaterialTheme.colorScheme.onPrimary
        chatIsFluid && !row.isOutgoing && !highlighted -> LocalAppleFluidColors.current.onCanvas
        row.isOutgoing || highlighted -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val tailShape = if (chatIsFluid) {
        fluidBubbleShape(outgoing = row.isOutgoing, isTail = isGroupTail)
    } else {
        BubbleShapes.tail(
            outgoing = row.isOutgoing,
            isTail = isGroupTail,
            isHead = isGroupHead,
        )
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = if (isGroupTail) 0.dp else 1.dp),
        horizontalArrangement = if (row.isOutgoing) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (selectionMode && row.hasMedia()) {
            Checkbox(
                checked = selected,
                onCheckedChange = { onToggleSelection() },
                modifier = Modifier.size(48.dp),
            )
        }
        if (!row.isOutgoing && isGroupTail) {
            SenderAvatar(
                name = senderName.orEmpty(),
                size = 28.dp,
                modifier = Modifier.padding(end = 6.dp, bottom = 2.dp),
            )
        } else if (!row.isOutgoing) {
            Spacer(modifier = Modifier.width(34.dp))
        }
        Box {
            Column(
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .clip(tailShape)
                    .background(bubbleColor)
                    .combinedClickable(
                        onClick = { if (selectionMode) onToggleSelection() },
                        onLongClick = { menuOpen = true },
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("chat_message_${row.msgId}"),
            ) {
                if (showSenderName) {
                    Text(
                        text = senderName.orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (row.isOutgoing) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }
                val fwdLabel = row.fwdName?.takeIf { it.isNotBlank() } ?: row.fwdPeerKey
                if (!fwdLabel.isNullOrBlank()) {
                    Text(
                        text = stringResource(R.string.chat_forwarded_from, fwdLabel),
                        style = MaterialTheme.typography.labelSmall,
                        color = bubbleOnColor.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }
                if (row.replyToMsgId > 0) {
                    Surface(
                        shape = fluidTagShape(),
                        color = bubbleColor.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (quoted != null) {
                                    onJumpToMessage(row.replyToMsgId)
                                }
                            },
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                            Text(
                                text = quoted?.fromName ?: quoted?.peerKey ?: "#${row.replyToMsgId}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (row.isOutgoing) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = quoted?.text?.ifBlank { quoted.docName ?: quoted.photoName ?: "" }
                                    ?: "#${row.replyToMsgId}",
                                style = MaterialTheme.typography.bodySmall,
                                color = bubbleOnColor.copy(alpha = 0.75f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
                if (row.text.isNotBlank()) {
                    ChatEntityText(
                        text = row.text,
                        entities = entities,
                        tint = bubbleOnColor,
                        onSearchTag = onSearchTag,
                    )
                }
                val preEntity = entities.firstOrNull { it.type == "pre" }
                if (preEntity != null) {
                    val range = safeEntityRange(row.text, preEntity)
                    if (range != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = preEntity.extra ?: "pre",
                                style = MaterialTheme.typography.labelSmall,
                                color = bubbleOnColor.copy(alpha = 0.7f),
                                maxLines = 1,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(
                                        ClipData.newPlainText("code", row.text.substring(range)),
                                    )
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = stringResource(R.string.chat_copy),
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.chat_copy))
                            }
                        }
                    }
                }
                if (row.hasMedia()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    ChatMediaCard(
                        row = row,
                        onSaveLocal = onSaveLocal,
                        onSaveForward = onSaveForward,
                        onOpenSaved = onOpenSaved,
                        mediaFiles = mediaFiles,
                        mediaProgress = mediaProgress,
                        onEnsureMediaDownload = onEnsureMediaDownload,
                        onOpenMedia = onOpenMedia,
                    )
                }
                if (poll != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    ChatPollBlock(
                        poll = poll,
                        outgoing = row.isOutgoing,
                        onVote = { option ->
                            onReact("vote:${option.optionB64}")
                        },
                    )
                }
                if (reactions.isNotEmpty() || !chatLocked) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .align(Alignment.End)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        reactions.forEach { reaction ->
                            Surface(
                                shape = fluidTagShape(),
                                color = if (reaction.chosen) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                modifier = Modifier.clickable(enabled = !chatLocked) {
                                    onReact(reaction.label)
                                },
                            ) {
                                Text(
                                    text = "${reaction.label} " +
                                        Formatters.formatCount(reaction.count, appLocale),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = if (reaction.chosen) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        if (!chatLocked) {
                            Surface(
                                shape = fluidTagShape(),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.clickable { onPickReaction() },
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AddReaction,
                                    contentDescription = stringResource(R.string.chat_reactions_add),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .padding(2.dp),
                                )
                            }
                        }
                    }
                }
                if (keyboardRows.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    ChatInlineKeyboard(
                        rows = keyboardRows,
                        onCallback = { button ->
                            onReact("callback:${button.dataB64.orEmpty()}")
                        },
                        onUrl = { url -> openSafeUrl(context, url) },
                        onUnsupported = {
                            onReact("unsupported")
                        },
                    )
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (row.discussionCount > 0) {
                        TextButton(
                            onClick = onOpenDiscussion,
                            modifier = Modifier.heightIn(min = if (isAppleFluid()) 48.dp else 36.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.chat_discussion_open),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            )
                        }
                    }
                    if (row.editDate > 0) {
                        Text(
                            text = stringResource(R.string.chat_message_edited_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = bubbleOnColor.copy(alpha = 0.65f),
                            maxLines = 1,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    if (row.views > 0) {
                        Icon(
                            imageVector = Icons.Outlined.Visibility,
                            contentDescription = null,
                            tint = bubbleOnColor.copy(alpha = 0.65f),
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = Formatters.formatCount(row.views, appLocale),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = bubbleOnColor.copy(alpha = 0.65f),
                            maxLines = 1,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = formatBubbleTime(row.date, appLocale),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = bubbleOnColor.copy(alpha = 0.65f),
                        maxLines = 1,
                    )
                    if (row.isOutgoing) {
                        Spacer(modifier = Modifier.width(3.dp))
                        OutgoingStatusIcon(
                            read = row.msgId > 0,
                            tint = bubbleOnColor.copy(alpha = 0.8f),
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
            if (menuOpen) {
                ChatMessageContextMenu(
                    options = options,
                    reactions = reactions,
                    isPinned = row.isPinned,
                    onDismiss = { menuOpen = false },
                    onReply = { menuOpen = false; onReply() },
                    onEdit = { menuOpen = false; onEdit() },
                    onDelete = { menuOpen = false; onDelete() },
                    onPin = { menuOpen = false; onPinToggle(!row.isPinned) },
                    onForward = { menuOpen = false; onForward() },
                    onSaveLocal = { menuOpen = false; onSaveLocal() },
                    onCopy = {
                        menuOpen = false
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("message", row.text))
                    },
                    onSelect = { menuOpen = false; onToggleSelection() },
                    onReact = { emoji -> menuOpen = false; onReact(emoji) },
                    onPickReaction = { menuOpen = false; onPickReaction() },
                )
            }
        }
    }
}

@Composable
private fun SenderAvatar(name: String, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    val appLocale = LocalConfiguration.current.locales.get(0)
    val initial = avatarInitial(name, appLocale)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (initial.isEmpty()) {
            Icon(
                imageVector = Icons.Outlined.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(size * 0.62f),
            )
        } else {
            Text(
                text = initial,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
            )
        }
    }
}

/** Status terkirim/dibaca untuk bubble keluar: centang dua biru bila terbaca. */
@Composable
private fun OutgoingStatusIcon(read: Boolean, tint: Color, modifier: Modifier = Modifier) {
    Icon(
        imageVector = if (read) Icons.Outlined.DoneAll else Icons.Outlined.Done,
        contentDescription = null,
        tint = tint,
        modifier = modifier,
    )
}

@Composable
private fun ChatPollBlock(poll: ChatPollInfo, outgoing: Boolean, onVote: (ChatPollOption) -> Unit) {
    val appLocale = LocalConfiguration.current.locales.get(0)
    val total = poll.totalVoters
    val barColor = if (outgoing) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.35f)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = poll.question.ifBlank { stringResource(R.string.chat_poll_question) },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (outgoing) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
        poll.options.forEach { option ->
            val fraction = if (total > 0) option.voters.toFloat() / total.toFloat() else 0f
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(fluidControlShape())
                        .clickable(enabled = !poll.closed) { onVote(option) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (option.chosen) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = option.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (outgoing) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (total > 0) {
                        Text(
                            text = Formatters.formatCount(option.voters, appLocale),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(barColor),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction.coerceIn(0f, 1f))
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
            }
        }
        Text(
            text = if (poll.closed) {
                stringResource(R.string.chat_poll_closed)
            } else {
                stringResource(R.string.chat_poll_total_voters, Formatters.formatCount(total, appLocale))
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ChatInlineKeyboard(
    rows: List<List<ChatKeyboardButton>>,
    onCallback: (ChatKeyboardButton) -> Unit,
    onUrl: (String) -> Unit,
    onUnsupported: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { btnRow ->
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                btnRow.forEach { button ->
                    AssistChip(
                        onClick = {
                            when (button.kind) {
                                "callback" -> onCallback(button)
                                "url", "webview" -> button.url?.let(onUrl) ?: onUnsupported()
                                else -> onUnsupported()
                            }
                        },
                        label = {
                            Text(
                                text = button.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatMessageContextMenu(
    options: MessageOptions,
    reactions: List<ChatReactionCount>,
    isPinned: Boolean,
    onDismiss: () -> Unit,
    onReply: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPin: () -> Unit,
    onForward: () -> Unit,
    onSaveLocal: () -> Unit,
    onCopy: () -> Unit,
    onSelect: () -> Unit,
    onReact: (String) -> Unit,
    onPickReaction: () -> Unit,
) {
    androidx.compose.ui.window.Popup(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.PopupProperties(focusable = true),
    ) {
        Surface(
            shape = fluidCardShape(),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 6.dp,
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                if (reactions.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        reactions.forEach { reaction ->
                            Surface(
                                shape = fluidTagShape(),
                                color = if (reaction.chosen) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                modifier = Modifier.clickable { onReact(reaction.label) },
                            ) {
                                Text(
                                    text = reaction.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
                if (options.canReply) {
                    MenuEntry(Icons.Outlined.Reply, stringResource(R.string.chat_action_reply), onReply)
                }
                if (options.canEdit) {
                    MenuEntry(Icons.Outlined.Edit, stringResource(R.string.chat_action_edit), onEdit)
                }
                if (options.canPin) {
                    MenuEntry(
                        Icons.Outlined.PushPin,
                        stringResource(if (isPinned) R.string.chat_action_unpin_short else R.string.chat_action_pin),
                        onPin,
                    )
                }
                if (options.canForward) {
                    MenuEntry(Icons.Outlined.Forward, stringResource(R.string.chat_action_forward), onForward)
                }
                if (options.canSaveLocal) {
                    MenuEntry(
                        Icons.Outlined.Download,
                        stringResource(R.string.chat_action_save_media),
                        onSaveLocal,
                    )
                }
                MenuEntry(Icons.Outlined.ContentCopy, stringResource(R.string.chat_action_copy), onCopy)
                if (options.canSelect) {
                    MenuEntry(Icons.Outlined.CheckCircle, stringResource(R.string.chat_action_select), onSelect)
                }
                if (options.canReact || options.canReply) {
                    MenuEntry(
                        Icons.Outlined.AddReaction,
                        stringResource(R.string.chat_reactions_picker_title),
                        onPickReaction,
                    )
                }
                if (options.canDelete) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onDelete)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.chat_action_delete),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuEntry(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ChatEntityText(
    text: String,
    entities: List<ChatEntityInfo>,
    onSearchTag: (String) -> Unit,
    tint: Color = Color.Unspecified,
) {
    val context = LocalContext.current
    var layoutResult by remember(text, entities) { mutableStateOf<TextLayoutResult?>(null) }
    var revealedSpoilers by remember(text) { mutableStateOf<Set<Int>>(emptySet()) }
    val onSurfaceColor = if (tint == Color.Unspecified) MaterialTheme.colorScheme.onSurface else tint
    val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val annotated = remember(text, entities, revealedSpoilers) {
        buildAnnotatedString {
            data class Cover(val entity: ChatEntityInfo, val index: Int, val range: IntRange)
            val covers = entities.mapIndexedNotNull { entityIndex, entity ->
                safeEntityRange(text, entity)?.let { range -> Cover(entity, entityIndex, range) }
            }
            val points = sortedSetOf(0, text.length)
            covers.forEach { cover ->
                points.add(cover.range.first)
                points.add(cover.range.last + 1)
            }
            val sortedPoints = points.toList()
            withStyle(SpanStyle(color = onSurfaceColor)) {
                for (pointIndex in 0 until sortedPoints.lastIndex) {
                    val segStart = sortedPoints[pointIndex]
                    val segEnd = sortedPoints[pointIndex + 1]
                    if (segEnd <= segStart) continue
                    val covering = covers.filter { segStart >= it.range.first && segEnd <= it.range.last + 1 }
                    val annotationTags = ArrayList<Pair<String, String>>()
                    for (cover in covering) {
                        val substring = text.substring(cover.range)
                        val url = when (cover.entity.type) {
                            "textUrl" -> cover.entity.extra
                            "url" -> substring.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                            else -> null
                        }
                        val tag = when (cover.entity.type) {
                            "textUrl", "url" -> "chat_url"
                            "mention", "hashtag", "botCommand", "mentionName" -> "chat_search"
                            else -> null
                        }
                        val value = when (cover.entity.type) {
                            "textUrl", "url" -> url
                            "mentionName" -> substring
                            "mention", "hashtag", "botCommand" -> substring
                            else -> null
                        }
                        if (tag != null && value != null) annotationTags.add(tag to value)
                        if (cover.entity.type == "spoiler" && cover.index !in revealedSpoilers) {
                            annotationTags.add("chat_spoiler" to cover.index.toString())
                        }
                    }
                    var annotationCount = 0
                    for ((tag, value) in annotationTags) {
                        pushStringAnnotation(tag, value)
                        annotationCount++
                    }
                    val styleIndices = ArrayList<Int>()
                    for (cover in covering) {
                        val style = when (cover.entity.type) {
                            "bold" -> SpanStyle(fontWeight = FontWeight.Bold)
                            "italic" -> SpanStyle(fontStyle = FontStyle.Italic)
                            "underline" -> SpanStyle(textDecoration = TextDecoration.Underline)
                            "strike" -> SpanStyle(textDecoration = TextDecoration.LineThrough)
                            "code", "pre" -> SpanStyle(
                                fontFamily = FontFamily.Monospace,
                                background = surfaceVariantColor,
                            )
                            "spoiler" -> if (cover.index in revealedSpoilers) {
                                SpanStyle(background = surfaceVariantColor)
                            } else {
                                SpanStyle(
                                    color = surfaceVariantColor,
                                    background = primaryColor,
                                )
                            }
                            "blockquote" -> SpanStyle(
                                fontStyle = FontStyle.Italic,
                                background = surfaceVariantColor,
                            )
                            "textUrl", "url" -> SpanStyle(
                                color = primaryColor,
                                textDecoration = TextDecoration.Underline,
                            )
                            "mention", "mentionName", "hashtag", "botCommand" -> SpanStyle(
                                color = primaryColor,
                            )
                            "customEmoji" -> SpanStyle(background = surfaceVariantColor)
                            else -> SpanStyle()
                        }
                        styleIndices.add(pushStyle(style))
                    }
                    append(text.substring(segStart, segEnd))
                    for (styleIndex in styleIndices.asReversed()) pop(styleIndex)
                    repeat(annotationCount) { pop() }
                }
                if (sortedPoints.isEmpty() || text.isEmpty()) append(text)
            }
        }
    }
    Text(
        text = annotated,
        style = MaterialTheme.typography.bodyLarge,
        color = onSurfaceColor,
        modifier = Modifier.pointerInput(text, entities, revealedSpoilers) {
            detectTapGestures { offset ->
                val position = layoutResult?.getOffsetForPosition(offset) ?: return@detectTapGestures
                val spoiler = annotated.getStringAnnotations("chat_spoiler", position, position)
                    .firstOrNull()
                if (spoiler != null) {
                    val idx = spoiler.item.toIntOrNull()
                    if (idx != null) revealedSpoilers = revealedSpoilers + idx
                    return@detectTapGestures
                }
                val url = annotated.getStringAnnotations("chat_url", position, position).firstOrNull()
                if (url != null) {
                    openSafeUrl(context, url.item)
                    return@detectTapGestures
                }
                val search = annotated.getStringAnnotations("chat_search", position, position).firstOrNull()
                if (search != null) onSearchTag(search.item)
            }
        },
        onTextLayout = { layoutResult = it },
    )
}

private fun openSafeUrl(context: Context, raw: String) {
    val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return
    val scheme = uri.scheme?.lowercase()
    if (scheme != "http" && scheme != "https") return
    val intent = Intent(Intent.ACTION_VIEW, uri)
    runCatching { context.startActivity(intent) }
}

@Composable
private fun ChatMediaCard(
    row: ChatMessageRow,
    onSaveLocal: () -> Unit,
    onSaveForward: () -> Unit,
    onOpenSaved: (String) -> Unit,
    mediaFiles: Map<String, String> = emptyMap(),
    mediaProgress: Map<String, Float> = emptyMap(),
    onEnsureMediaDownload: (Int, String?) -> Unit = { _, _ -> },
    onOpenMedia: (File, String, String) -> Unit = { _, _, _ -> },
) {
    val appLocale = LocalConfiguration.current.locales.get(0)
    val kindLabel = stringResource(mediaLabelRes(row.mediaKind))
    val fileName = row.docName ?: row.photoName ?: kindLabel
    val size = if (row.docId != null) row.docSize else row.photoSize
    // Stage 4: media kaya (voice/video-note/foto/gif/stiker) dirender penuh,
    // bukan kartu ikon. Unduhan foto/gif/stiker otomatis; sisanya atas ketukan.
    val s4Kind = row.mediaKind.lowercase()
    val s4Key = row.peerKey + "\u0001" + row.msgId
    val s4Path = mediaFiles[s4Key]
    val s4Progress = mediaProgress[s4Key]
    if (s4Kind == "voice" || s4Kind == "video_note" || s4Kind == "photo" ||
        s4Kind == "gif" || s4Kind == "sticker"
    ) {
        LaunchedEffect(row.msgId, s4Kind) {
            if (s4Kind == "photo" || s4Kind == "gif" || s4Kind == "sticker") {
                onEnsureMediaDownload(row.msgId, null)
            }
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            when (s4Kind) {
                "voice" -> VoiceNoteBubble(
                    row = row,
                    localPath = s4Path,
                    downloadProgress = s4Progress,
                    onEnsureDownload = { onEnsureMediaDownload(row.msgId, null) },
                )
                "video_note" -> VideoNoteBubble(
                    row = row,
                    localPath = s4Path,
                    downloadProgress = s4Progress,
                    onEnsureDownload = { onEnsureMediaDownload(row.msgId, null) },
                    onOpenViewer = { file -> onOpenMedia(file, s4Kind, fileName) },
                )
                else -> ImageMediaBubble(
                    row = row,
                    localPath = s4Path,
                    downloadProgress = s4Progress,
                    isSticker = s4Kind == "sticker",
                    isGif = s4Kind == "gif",
                    onEnsureDownload = { onEnsureMediaDownload(row.msgId, null) },
                    onOpenViewer = { file -> onOpenMedia(file, s4Kind, fileName) },
                )
            }
            val savedRefEarly = row.savedToVaultlineRef
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (savedRefEarly != null) {
                    TextButton(
                        onClick = { onOpenSaved(savedRefEarly) },
                        modifier = Modifier.heightIn(min = if (isAppleFluid()) 48.dp else 36.dp),
                    ) {
                        Text(stringResource(R.string.chat_open_media))
                    }
                } else {
                    TextButton(
                        onClick = onSaveLocal,
                        modifier = Modifier.heightIn(min = if (isAppleFluid()) 48.dp else 36.dp),
                    ) {
                        Text(stringResource(R.string.chat_save_to_vaultline))
                    }
                }
            }
        }
        return
    }
    Surface(
        shape = fluidCardShape(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(fluidCardShape())
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = mediaIcon(row.mediaKind),
                        contentDescription = kindLabel,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = fileName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append(kindLabel)
                            if (size > 0) {
                                append(" · ")
                                append(Formatters.formatBytes(size, appLocale))
                            }
                            if (row.photoWidth > 0 && row.photoHeight > 0) {
                                append(" · ")
                                append(Formatters.formatCount(row.photoWidth, appLocale))
                                append("×")
                                append(Formatters.formatCount(row.photoHeight, appLocale))
                            }
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val savedRef = row.savedToVaultlineRef
                if (savedRef != null) {
                    Surface(
                        shape = fluidTagShape(),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = stringResource(R.string.chat_saved_badge),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    if (row.docId != null) {
                        TextButton(
                            onClick = { onOpenSaved(savedRef) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.chat_open_media))
                        }
                    }
                } else {
                    TextButton(
                        onClick = onSaveLocal,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.chat_save_to_vaultline))
                    }
                    TextButton(
                        onClick = onSaveForward,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.chat_save_forward_storage))
                    }
                }
                // Stage 4: buka media terunduh di viewer in-app / unduh atas ketuk.
                val s4LocalFile = s4Path?.let { File(it) }
                if (s4LocalFile != null && s4LocalFile.isFile) {
                    TextButton(
                        onClick = { onOpenMedia(s4LocalFile, s4Kind, fileName) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.chat_s4_open))
                    }
                } else if (s4Progress != null) {
                    Text(
                        text = stringResource(R.string.chat_s4_downloading) + " " +
                            (s4Progress * 100).toInt().toString() + "%",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                } else if (s4Kind == "video" || s4Kind == "audio" || s4Kind == "document") {
                    TextButton(
                        onClick = { onEnsureMediaDownload(row.msgId, null) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.chat_s4_download))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatAlbumBubble(
    messages: List<ChatMessageRow>,
    allMessages: List<ChatMessageRow>,
    highlighted: Boolean,
    selectionMode: Boolean,
    selectedRefs: Set<ChatSavedRef>,
    onToggleSelection: (ChatMessageRow) -> Unit,
    onSave: (ChatMessageRow) -> Unit,
    onOpenSaved: (String) -> Unit,
    mediaFiles: Map<String, String> = emptyMap(),
    onEnsureMediaDownload: (Int, String?) -> Unit = { _, _ -> },
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(fluidCardShape())
            .background(
                if (highlighted) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
            )
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        messages.chunked(2).forEach { chunk ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                chunk.forEach { row ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(132.dp)
                            .clip(fluidCardShape())
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .combinedClickable(
                                onClick = {
                                    val refId = row.savedToVaultlineRef
                                    if (selectionMode) {
                                        onToggleSelection(row)
                                    } else if (refId != null && row.docId != null) {
                                        onOpenSaved(refId)
                                    }
                                },
                                onLongClick = { if (row.hasMedia()) onToggleSelection(row) },
                            )
                            .testTag("chat_album_${row.msgId}"),
                    ) {
                        // Stage 4: thumbnail terunduh mengisi sel album.
                        val albumPath = mediaFiles[row.peerKey + "\u0001" + row.msgId]
                        val albumFile = albumPath?.let { File(it) }
                        LaunchedEffect(row.msgId) {
                            if (albumFile == null) onEnsureMediaDownload(row.msgId, null)
                        }
                        if (albumFile != null && albumFile.isFile) {
                            coil3.compose.AsyncImage(
                                model = albumFile,
                                contentDescription = null,
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Column(
                            modifier = Modifier.fillMaxSize().padding(10.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(
                                    imageVector = mediaIcon(row.mediaKind),
                                    contentDescription = stringResource(mediaLabelRes(row.mediaKind)),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp),
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                if (selectionMode && ChatSavedRef(row.peerKey, row.msgId) in selectedRefs) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = row.docName ?: row.photoName ?: stringResource(mediaLabelRes(row.mediaKind)),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (row.savedToVaultlineRef != null) {
                                        Text(
                                            text = stringResource(R.string.chat_saved_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    } else if (!selectionMode) {
                                        TextButton(
                                            onClick = { onSave(row) },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Text(stringResource(R.string.chat_save_to_vaultline))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (chunk.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
        val first = messages.firstOrNull()
        if (first != null) {
            Text(
                text = chatDateLabel(first.date, LocalConfiguration.current.locales.get(0)),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.End),
            )
        }
    }
}

internal fun mediaLabelRes(mediaKind: String): Int = when (mediaKind.lowercase()) {
    "photo" -> R.string.chat_media_photo
    "video" -> R.string.chat_media_video
    "video_note" -> R.string.chat_media_video_note
    "audio" -> R.string.chat_media_audio
    "voice" -> R.string.chat_media_voice
    "gif" -> R.string.chat_media_gif
    "sticker" -> R.string.chat_media_sticker
    "document" -> R.string.chat_media_document
    else -> R.string.chat_media_other
}

internal fun mediaIcon(mediaKind: String): ImageVector = when (mediaKind.lowercase()) {
    "photo", "gif", "sticker" -> Icons.Outlined.Image
    "video", "video_note" -> Icons.Outlined.Videocam
    "audio" -> Icons.Outlined.MusicNote
    "voice" -> Icons.Outlined.Mic
    else -> Icons.Outlined.InsertDriveFile
}

@Composable
fun ChatTopicsScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onTopicSelected: (Int) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val peerKey = state.chatOpenPeerKey ?: return
    val listState = rememberSaveable(peerKey, saver = LazyListState.Saver) { LazyListState() }
    BackHandler { onBack() }
    Column(modifier = modifier.fillMaxSize().widthIn(max = 1000.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                )
            }
            Text(
                text = stringResource(R.string.chat_topics_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            IconButton(onClick = onRefresh, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = stringResource(R.string.chat_refresh_cd),
                )
            }
        }
        VaultlineStyleDivider(alpha = 0.45f)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 116.dp),
        ) {
            item(key = "topic-all") {
                ChatTopicRowItem(
                    title = stringResource(R.string.chat_topic_all),
                    unreadCount = 0,
                    selected = state.chatOpenTopicId == 0,
                    pinned = false,
                    closed = false,
                    onClick = { onTopicSelected(0) },
                )
            }
            items(state.chatTopics, key = { "topic:${it.topicId}" }) { topic ->
                ChatTopicRowItem(
                    title = topic.title.ifBlank { "#${topic.topicId}" },
                    unreadCount = topic.unreadCount,
                    selected = state.chatOpenTopicId == topic.topicId,
                    pinned = topic.isPinned,
                    closed = topic.isClosed,
                    onClick = { onTopicSelected(topic.topicId) },
                )
            }
        }
    }
}

@Composable
private fun ChatTopicRowItem(
    title: String,
    unreadCount: Int,
    selected: Boolean,
    pinned: Boolean,
    closed: Boolean,
    onClick: () -> Unit,
) {
    val appLocale = LocalConfiguration.current.locales.get(0)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.surface
                },
            )
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.List,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (pinned) {
            Icon(
                imageVector = Icons.Outlined.PushPin,
                contentDescription = stringResource(R.string.chat_badge_pinned),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        if (closed) {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        if (unreadCount > 0) {
            Surface(shape = fluidTagShape(), color = MaterialTheme.colorScheme.primary) {
                Text(
                    text = Formatters.formatCount(unreadCount, appLocale),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                )
            }
        }
    }
}


@Composable
private fun ChatAutoSaveDialog(
    state: MainUiState,
    peerKey: String,
    topicId: Int,
    onDismiss: () -> Unit,
    onApply: (ChatAutoSaveRule) -> Unit,
) {
    val rule = state.chatAutoSaveRule?.takeIf { it.peerKey == peerKey && it.topicId == topicId }
    var enabled by remember(peerKey, topicId, rule?.enabled, rule?.mode) {
        mutableStateOf(rule?.enabled ?: false)
    }
    var mode by remember(peerKey, topicId, rule?.enabled, rule?.mode) {
        mutableStateOf(rule?.mode ?: "LOCAL_INDEX_ONLY")
    }
    var mediaTypes by remember(peerKey, topicId, rule?.mediaTypes) {
        mutableStateOf(
            (rule?.mediaTypes ?: "photo,document,video,audio,voice,video_note,gif,sticker")
                .split(',', ' ', ';')
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .toSet(),
        )
    }
    var targetFolderId by remember(peerKey, topicId, rule?.targetFolderId) {
        mutableStateOf(rule?.targetFolderId)
    }
    val driveLocked = state.settings.readOnlyMode
    val mediaOptions = remember {
        listOf("photo", "document", "video", "audio", "voice", "video_note", "gif", "sticker")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    onApply(
                        ChatAutoSaveRule(
                            peerKey = peerKey,
                            topicId = topicId,
                            enabled = enabled,
                            mediaTypes = mediaOptions.filter { it in mediaTypes }.joinToString(","),
                            targetFolderId = targetFolderId,
                            mode = mode,
                            lastIndexedMsgId = rule?.lastIndexedMsgId ?: 0,
                            savedCount = rule?.savedCount ?: 0,
                        ),
                    )
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.chat_autosave_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        title = { Text(stringResource(R.string.chat_autosave_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.chat_autosave_enable),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if ((rule?.savedCount ?: 0) > 0) {
                            Text(
                                text = stringResource(R.string.chat_autosave_saved_count, rule?.savedCount ?: 0),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                VaultlineStyleDivider()
                ChatAutoSaveModeRow(
                    label = stringResource(R.string.chat_autosave_mode_local),
                    selected = mode != "FORWARD_IF_DRIVE_UNLOCKED",
                    onClick = { mode = "LOCAL_INDEX_ONLY" },
                )
                ChatAutoSaveModeRow(
                    label = stringResource(R.string.chat_autosave_mode_forward),
                    selected = mode == "FORWARD_IF_DRIVE_UNLOCKED",
                    onClick = { mode = "FORWARD_IF_DRIVE_UNLOCKED" },
                )
                if (driveLocked) {
                    Text(
                        text = stringResource(R.string.chat_save_drive_gate_required),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Text(
                    text = stringResource(R.string.chat_autosave_media),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                mediaOptions.chunked(3).forEach { chunk ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        chunk.forEach { option ->
                            val selectedOption = option in mediaTypes
                            FilterChip(
                                selected = selectedOption,
                                onClick = {
                                    mediaTypes = if (selectedOption) {
                                        mediaTypes - option
                                    } else {
                                        mediaTypes + option
                                    }
                                },
                                label = { Text(stringResource(mediaLabelRes(option))) },
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.chat_autosave_target),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ChatAutoSaveModeRow(
                    label = stringResource(R.string.chat_autosave_root),
                    selected = targetFolderId == null,
                    onClick = { targetFolderId = null },
                )
                state.availableFolders.filter { it.isFolder }.take(20).forEach { folder ->
                    ChatAutoSaveModeRow(
                        label = folder.name,
                        selected = targetFolderId == folder.id,
                        onClick = { targetFolderId = folder.id },
                    )
                }
            }
        },
    )
}

@Composable
private fun ChatAutoSaveModeRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ChatComposerBar(
    locked: Boolean,
    draftText: TextFieldValue,
    onDraftChange: (TextFieldValue) -> Unit,
    canSend: Boolean,
    replyPreview: ChatMessageRow?,
    editTarget: ChatMessageRow?,
    onCancelReplyEdit: () -> Unit,
    onUnlockTap: () -> Unit,
    onSend: (silent: Boolean) -> Unit,
    onFormatBold: () -> Unit,
    onFormatItalic: () -> Unit,
    onFormatCode: () -> Unit,
    onBotCommands: () -> Unit,
    botCommands: List<Pair<String, String>>,
    isBotPeer: Boolean,
    replyKeyboard: Pair<String, String>?,
    onReplyKeyboardButton: (String) -> Unit,
    onHideReplyKeyboard: () -> Unit,
    onAttachClick: () -> Unit = {},
    voiceRecording: Boolean = false,
    voicePeaks: List<Float> = emptyList(),
    voiceElapsedMs: Long = 0L,
    voicePaused: Boolean = false,
    voiceIsOpus: Boolean = true,
    onVoiceStart: () -> Unit = {},
    onVoiceSend: () -> Unit = {},
    onVoiceCancel: () -> Unit = {},
    onVoicePauseToggle: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showFormat by remember { mutableStateOf(false) }
    var showCommands by remember { mutableStateOf(false) }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column {
            if (editTarget != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.chat_editing_message),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TextButton(onClick = onCancelReplyEdit, modifier = Modifier.heightIn(min = if (isAppleFluid()) 48.dp else 36.dp)) {
                        Text(stringResource(R.string.chat_cancel_edit))
                    }
                }
            } else if (replyPreview != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Reply,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            R.string.chat_replying_to,
                            replyPreview.fromName ?: replyPreview.text.ifBlank {
                                replyPreview.docName ?: replyPreview.photoName ?: ""
                            },
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TextButton(onClick = onCancelReplyEdit, modifier = Modifier.heightIn(min = if (isAppleFluid()) 48.dp else 36.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.chat_clear_selection_cd),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            if (locked) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(onClick = onUnlockTap)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("chat_composer_locked"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.chat_composer_locked_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else if (voiceRecording) {
                VoiceRecordingBar(
                    peaks = voicePeaks,
                    elapsedMs = voiceElapsedMs,
                    paused = voicePaused,
                    isOpus = voiceIsOpus,
                    onCancel = onVoiceCancel,
                    onPauseToggle = onVoicePauseToggle,
                    onSend = onVoiceSend,
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Column {
                        IconButton(
                            onClick = { showFormat = !showFormat },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Text(
                                text = "Aa",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (isBotPeer) {
                            IconButton(
                                onClick = { showCommands = true },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Text(
                                    text = "/",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onAttachClick,
                        enabled = !locked,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AttachFile,
                            contentDescription = stringResource(R.string.chat_s4_attach_title),
                            tint = if (locked) {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    TextField(
                        value = draftText,
                        onValueChange = onDraftChange,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp, max = 168.dp)
                            .testTag("chat_composer_input"),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.chat_composer_hint_message),
                                maxLines = 1,
                            )
                        },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent,
                        ),
                        shape = fluidControlShape(),
                        maxLines = 6,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = { if (canSend) onSend(false) },
                        ),
                    )
                    Box {
                        if (draftText.text.isBlank() && !locked && !voiceRecording) {
                            // Stage 4: mic catatan suara menggantikan send saat teks kosong.
                            IconButton(
                                onClick = onVoiceStart,
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Mic,
                                    contentDescription = stringResource(R.string.chat_s4_voice_send),
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { if (canSend) onSend(false) },
                                enabled = canSend,
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(
                                        if (canSend) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            Color.Transparent
                                        },
                                        CircleShape,
                                    ),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Send,
                                    contentDescription = stringResource(R.string.chat_action_forward),
                                    tint = if (canSend) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
                if (showFormat) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AssistChip(
                            onClick = onFormatBold,
                            label = {
                                Icon(
                                    imageVector = Icons.Outlined.FormatBold,
                                    contentDescription = stringResource(R.string.chat_composer_format_bold),
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                        )
                        AssistChip(
                            onClick = onFormatItalic,
                            label = {
                                Icon(
                                    imageVector = Icons.Outlined.FormatItalic,
                                    contentDescription = stringResource(R.string.chat_composer_format_italic),
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                        )
                        AssistChip(
                            onClick = onFormatCode,
                            label = {
                                Icon(
                                    imageVector = Icons.Outlined.Code,
                                    contentDescription = stringResource(R.string.chat_composer_format_code),
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                        )
                    }
                }
                if (showCommands) {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = stringResource(R.string.chat_bot_commands_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            if (botCommands.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.chat_bot_no_commands),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                botCommands.take(20).forEach { (cmd, desc) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                showCommands = false
                                                onDraftChange(
                                                    draftText.copy(
                                                        text = "/$cmd ",
                                                        selection = TextRange("/$cmd ".length),
                                                    ),
                                                )
                                            }
                                            .padding(vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "/$cmd",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                        )
                                        Text(
                                            text = desc,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            TextButton(
                                onClick = onBotCommands,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.chat_bot_commands_title))
                            }
                        }
                    }
                }
                replyKeyboard?.let { (kind, json) ->
                    if (kind == "reply" && json.isNotBlank()) {
                        ReplyKeyboardTray(
                            keyboardJson = json,
                            onButton = onReplyKeyboardButton,
                            onHide = onHideReplyKeyboard,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplyKeyboardTray(
    keyboardJson: String,
    onButton: (String) -> Unit,
    onHide: () -> Unit,
) {
    val rows = remember(keyboardJson) { ChatJson.keyboardFromJson(keyboardJson) }
    if (rows.isEmpty()) return
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    row.forEach { button ->
                        AssistChip(
                            onClick = { onButton(button.text) },
                            label = { Text(button.text, maxLines = 1) },
                        )
                    }
                }
            }
            TextButton(onClick = onHide, modifier = Modifier.heightIn(min = if (isAppleFluid()) 48.dp else 36.dp)) {
                Text(stringResource(R.string.chat_bot_keyboard_hide))
            }
        }
    }
}

@Composable
private fun OutboxRow(entry: ChatOutboxEntry, onRetry: () -> Unit, onDiscard: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clickable(enabled = entry.isTerminalFailed, onClick = onRetry)
            .testTag("chat_outbox_${entry.localId}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (entry.state == "FAILED") Icons.Outlined.ErrorOutline else Icons.Outlined.Schedule,
            contentDescription = null,
            tint = if (entry.state == "FAILED") {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = when (entry.state) {
                    "FAILED" -> entry.failReason.ifBlank {
                        stringResource(R.string.chat_composer_failed_retry)
                    }
                    "SENDING" -> stringResource(R.string.chat_composer_sending)
                    else -> stringResource(R.string.chat_composer_sending)
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        if (entry.isTerminalFailed) {
            TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = stringResource(R.string.chat_composer_failed_retry),
                    modifier = Modifier.size(18.dp),
                )
            }
            TextButton(onClick = onDiscard, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.chat_action_delete),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun ReactionPickerSheet(
    reactions: List<String>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.chat_reactions_picker_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                reactions.chunked(6).forEach { chunk ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        chunk.forEach { emoji ->
                            Surface(
                                shape = fluidControlShape(),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable { onPick(emoji) },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = emoji,
                                        style = MaterialTheme.typography.titleLarge,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.cd_close))
            }
        },
    )
}

@Composable
private fun ForwardPickerSheet(
    dialogs: List<ChatDialogSnapshot>,
    onPick: (peerKey: String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.chat_forward_picker_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = stringResource(R.string.chat_forward_no_quote_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                if (dialogs.isEmpty()) {
                    Text(
                        text = stringResource(R.string.chat_no_dialogs_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    dialogs.take(30).forEach { snapshot ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(snapshot.dialog.peerKey) }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SenderAvatar(
                                name = snapshot.peer?.displayName ?: snapshot.dialog.peerKey,
                                size = 40.dp,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = snapshot.peer?.displayName ?: snapshot.dialog.peerKey,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = snapshot.dialog.lastMessageText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.cd_close))
            }
        },
    )
}

internal const val MAX_COMPOSER_CHARS: Int = 4096

/**
 * Ekstrak teks polos + entities untuk pengiriman: markup `**bold**`,
 * `_italic_`, dan `` `code` `` dipetakan ke offset UTF-16 entities;
 * untuk edit, entities lama dipertahankan bila teks tidak berubah bentuknya.
 */
internal fun extractComposerEntities(
    raw: String,
    seedEntitiesJson: String?,
): Pair<String, List<ChatEntityInfo>> {
    val seed = seedEntitiesJson?.let { ChatJson.entitiesFromJson(it) }.orEmpty()
    if (raw.contains("**") || raw.contains('`') || raw.count { it == '_' } >= 2) {
        val plain = StringBuilder(raw.length)
        val entities = ArrayList<ChatEntityInfo>()
        var i = 0
        while (i < raw.length) {
            val boldEnd = if (raw.startsWith("**", i)) raw.indexOf("**", i + 2) else -1
            val codeEnd = if (raw[i] == '`') raw.indexOf('`', i + 1) else -1
            val italicEnd = if (raw[i] == '_' && !raw.getOrNull(i + 1).let { it == null || it.isWhitespace() }) {
                raw.indexOf('_', i + 1)
            } else -1
            when {
                boldEnd > i + 2 -> {
                    val startUtf16 = plain.length
                    plain.append(raw.substring(i + 2, boldEnd))
                    entities.add(ChatEntityInfo("bold", startUtf16, plain.length - startUtf16, null))
                    i = boldEnd + 2
                }
                codeEnd > i + 1 -> {
                    val startUtf16 = plain.length
                    plain.append(raw.substring(i + 1, codeEnd))
                    entities.add(ChatEntityInfo("code", startUtf16, plain.length - startUtf16, null))
                    i = codeEnd + 1
                }
                italicEnd > i + 1 -> {
                    val startUtf16 = plain.length
                    plain.append(raw.substring(i + 1, italicEnd))
                    entities.add(ChatEntityInfo("italic", startUtf16, plain.length - startUtf16, null))
                    i = italicEnd + 1
                }
                else -> {
                    plain.append(raw[i])
                    i++
                }
            }
        }
        return plain.toString() to entities
    }
    return raw to seed
}

/** Bungkus seleksi (atau sisipkan pasangan penutup) untuk strip Aa. */
internal fun wrapSelection(
    value: TextFieldValue,
    open: String,
    close: String,
    @Suppress("unused") kind: String,
): TextFieldValue {
    val text = value.text
    val sel = value.selection
    val start = sel.min.coerceIn(0, text.length)
    val end = sel.max.coerceIn(start, text.length)
    val newText = text.substring(0, start) + open + text.substring(start, end) + close + text.substring(end)
    val cursor = if (end > start) end + open.length + close.length else start + open.length
    return value.copy(text = newText, selection = TextRange(cursor))
}

