/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.viewers

/**
 * Pembaca teks, kode, Markdown (.md Edit/Preview), dan CSV (mode tabel) berbasis chunk 512 KiB via RangeReader + LazyColumn biar file teks ratusan MB nggak bikin OOM; lengkap sama A-/A+, word-wrap, pencarian dalam dokumen, Copy, simpan lokal, dan opsi eksternal di menu ⋮.
 */

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.WrapText
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TextDecrease
import androidx.compose.material.icons.outlined.TextIncrease
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.outlined.Info
import com.example.R
import com.example.platform.MediaMimeHelper
import com.example.ui.Formatters
import com.example.ui.components.ExtraFileProperty
import com.example.ui.components.FilePropertiesSheet
import com.example.ui.components.VaultlineLoadingIndicator
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.VaultlineMotion
import com.example.ui.theme.rememberReducedMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import vaultline.engine.DriveEngine
import vaultline.model.FileItem

private const val TEXT_CHUNK_BYTES = 512 * 1024

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InAppTextViewer(
    file: FileItem,
    engine: DriveEngine,
    onBack: () -> Unit,
    onSaveNote: (FileItem, String) -> Unit,
    onSaveLocal: (String, String) -> Unit,
    onOpenExternal: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val copiedMsg = stringResource(R.string.msg_copied)

    val isMarkdown = remember(file.name) { MediaMimeHelper.isMarkdown(file.name) }
    val isCsv = remember(file.name) { MediaMimeHelper.isCsv(file.name) }

    var loadedBytes by remember(file.id) { mutableLongStateOf(0L) }
    var textBuffer by remember(file.id) { mutableStateOf("") }
    var pendingUtf8Tail by remember(file.id) { mutableStateOf(ByteArray(0)) }
    var isLoading by remember(file.id) { mutableStateOf(true) }
    var errorMsg by remember(file.id) { mutableStateOf<String?>(null) }

    var fontSizeSp by remember { mutableFloatStateOf(14f) }
    var wordWrap by remember { mutableStateOf(true) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var editMode by remember { mutableStateOf(false) }
    var editBaseline by remember { mutableStateOf("") }
    var showDiscardEditConfirm by remember { mutableStateOf(false) }
    var csvTableMode by remember { mutableStateOf(isCsv) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showPropertiesSheet by remember { mutableStateOf(false) }

    fun loadNextChunk() {
        val total = file.sizeBytes
        if (loadedBytes >= total && total > 0L) return
        scope.launch {
            isLoading = true
            runCatching {
                val readLen = if (total > 0L) minOf(TEXT_CHUNK_BYTES.toLong(), total - loadedBytes).toInt() else TEXT_CHUNK_BYTES
                val chunk = engine.readFileRange(file.id, loadedBytes, readLen)
                if (chunk.isNotEmpty()) {
                    val combined = if (pendingUtf8Tail.isEmpty()) chunk else pendingUtf8Tail + chunk
                    val nextLoaded = loadedBytes + chunk.size
                    val isEof = total > 0L && nextLoaded >= total
                    val (completeBytes, nextTail) = splitCompleteUtf8(combined, isEof)
                    pendingUtf8Tail = nextTail
                    if (completeBytes.isNotEmpty()) {
                        textBuffer += String(completeBytes, Charsets.UTF_8)
                    }
                    loadedBytes = nextLoaded
                } else {
                    if (pendingUtf8Tail.isNotEmpty()) {
                        textBuffer += String(pendingUtf8Tail, Charsets.UTF_8)
                        pendingUtf8Tail = ByteArray(0)
                    }
                    loadedBytes = total.coerceAtLeast(loadedBytes)
                }
            }.onFailure { err ->
                errorMsg = err.message ?: "Failed to read text chunk"
            }
            isLoading = false
        }
    }

    LaunchedEffect(file.id) {
        loadNextChunk()
    }

    val lines by remember(textBuffer, searchQuery) {
        derivedStateOf {
            val all = textBuffer.lines()
            if (searchQuery.isBlank()) all else all.filter { it.contains(searchQuery, ignoreCase = true) }
        }
    }
    val hasMoreChunks = file.sizeBytes > loadedBytes && file.sizeBytes > 0L

    val backProgress = remember { Animatable(0f) }
    val reducedMotion = rememberReducedMotion()

    PredictiveBackHandler(enabled = true) { events ->
        try {
            events.collect { event -> backProgress.snapTo(event.progress) }
            onBack()
        } catch (e: CancellationException) {
            scope.launch {
                if (reducedMotion) {
                    backProgress.snapTo(0f)
                } else {
                    backProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = VaultlineMotion.snappySpring(),
                        initialVelocity = backProgress.velocity,
                    )
                }
            }
            throw e
        }
    }

    Scaffold(
        modifier = Modifier
            .graphicsLayer {
                val p = backProgress.value.coerceIn(0f, 1f)
                if (p > 0f && !reducedMotion) {
                    scaleX = 1f - 0.05f * p
                    scaleY = 1f - 0.05f * p
                    alpha = 1f - 0.22f * p
                }
            }
            .testTag("in_app_text_viewer"),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                title = {
                    Column {
                        Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${Formatters.formatBytes(loadedBytes)} / ${Formatters.formatBytes(file.sizeBytes)}",
                            style = MonoNumericStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("text_viewer_back")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    IconButton(onClick = { showSearch = !showSearch }, modifier = Modifier.testTag("text_viewer_search")) {
                        Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.cd_search))
                    }
                    if (isCsv) {
                        IconButton(onClick = { csvTableMode = !csvTableMode }) {
                            Icon(Icons.Outlined.TableChart, contentDescription = stringResource(R.string.text_toggle_table))
                        }
                    }
                    if (isMarkdown) {
                        val editLargeDisabledMsg = stringResource(R.string.text_edit_large_disabled)
                        IconButton(
                            onClick = {
                                if (hasMoreChunks) {
                                    onNotify(editLargeDisabledMsg)
                                } else {
                                    if (!editMode) editBaseline = textBuffer
                                    editMode = !editMode
                                }
                            },
                            modifier = Modifier.testTag("text_viewer_edit_toggle"),
                        ) {
                            Icon(
                                Icons.Outlined.Edit,
                                contentDescription = stringResource(R.string.action_edit_note),
                                tint = if (hasMoreChunks) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f) else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.cd_more_options))
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.text_font_smaller)) },
                                leadingIcon = { Icon(Icons.Outlined.TextDecrease, contentDescription = null) },
                                onClick = {
                                    fontSizeSp = (fontSizeSp - 2f).coerceAtLeast(10f)
                                    menuExpanded = false
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.text_font_larger)) },
                                leadingIcon = { Icon(Icons.Outlined.TextIncrease, contentDescription = null) },
                                onClick = {
                                    fontSizeSp = (fontSizeSp + 2f).coerceAtMost(28f)
                                    menuExpanded = false
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.text_word_wrap)) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.WrapText, contentDescription = null) },
                                onClick = {
                                    wordWrap = !wordWrap
                                    menuExpanded = false
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_copy)) },
                                leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                                onClick = {
                                    clipboard.setText(AnnotatedString(textBuffer))
                                    onNotify(copiedMsg)
                                    menuExpanded = false
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_save_downloads)) },
                                leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null) },
                                onClick = {
                                    onSaveLocal(file.name, textBuffer)
                                    menuExpanded = false
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_info)) },
                                leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    showPropertiesSheet = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.player_open_with_other)) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onOpenExternal()
                                },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding(),
        ) {
            if (showSearch) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.text_search_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            when {
                errorMsg != null && textBuffer.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(errorMsg.orEmpty(), color = MaterialTheme.colorScheme.error)
                            TextButton(onClick = onOpenExternal) { Text(stringResource(R.string.player_open_with_other)) }
                        }
                    }
                }
                isLoading && textBuffer.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        VaultlineLoadingIndicator()
                    }
                }
                editMode && isMarkdown && !hasMoreChunks -> {
                    Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = textBuffer,
                            onValueChange = { textBuffer = it },
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = fontSizeSp.sp, fontFamily = FontFamily.Monospace),
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = {
                                if (textBuffer == editBaseline) editMode = false else showDiscardEditConfirm = true
                            }) { Text(stringResource(R.string.action_cancel)) }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(onClick = {
                                if (!hasMoreChunks) {
                                    onSaveNote(file, textBuffer)
                                    editMode = false
                                }
                            }) {
                                Text(stringResource(R.string.action_save))
                            }
                        }
                        if (showDiscardEditConfirm) {
                            AlertDialog(
                                onDismissRequest = { showDiscardEditConfirm = false },
                                title = { Text(stringResource(R.string.text_edit_discard_title)) },
                                text = { Text(stringResource(R.string.text_edit_discard_body)) },
                                confirmButton = {
                                    TextButton(onClick = {
                                        showDiscardEditConfirm = false
                                        editMode = false
                                    }) { Text(stringResource(R.string.note_discard_confirm)) }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showDiscardEditConfirm = false }) {
                                        Text(stringResource(R.string.note_keep_editing))
                                    }
                                },
                            )
                        }
                    }
                }
                csvTableMode && isCsv -> {
                    val delim = if (file.name.endsWith(".tsv", ignoreCase = true)) '\t' else ','
                    val rows = remember(lines, delim) { lines.take(400).map { parseDelimitedLine(it, delim) } }
                    val hScroll = rememberScrollState()
                    LazyColumn(modifier = Modifier.fillMaxSize().horizontalScroll(hScroll)) {
                        itemsIndexed(rows, key = { rIdx, _ -> "csv_$rIdx" }) { rIdx, cols ->
                            Row(
                                modifier = Modifier
                                    .background(
                                        if (rIdx == 0) MaterialTheme.colorScheme.surfaceContainerHigh
                                        else if (rIdx % 2 == 0) MaterialTheme.colorScheme.surfaceContainerLow
                                        else MaterialTheme.colorScheme.surface,
                                    )
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                cols.forEach { cell ->
                                    Text(
                                        text = cell,
                                        fontSize = fontSizeSp.sp,
                                        fontWeight = if (rIdx == 0) FontWeight.SemiBold else FontWeight.Normal,
                                        modifier = Modifier.width(140.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp)
                        }
                    }
                }
                else -> {
                    val contentMod = if (wordWrap) Modifier.fillMaxSize() else Modifier.fillMaxSize().horizontalScroll(rememberScrollState())
                    SelectionContainer(modifier = Modifier.weight(1f)) {
                        LazyColumn(modifier = contentMod.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            itemsIndexed(lines, key = { idx, _ -> idx }) { _, line ->
                                val isHeading = isMarkdown && line.trimStart().startsWith("#")
                                Text(
                                    text = if (isHeading) line.trimStart('#', ' ') else line,
                                    fontSize = if (isHeading) (fontSizeSp + 4f).sp else fontSizeSp.sp,
                                    fontWeight = if (isHeading) FontWeight.Bold else FontWeight.Normal,
                                    fontFamily = if (isMarkdown && !line.startsWith("```")) FontFamily.Default else FontFamily.Monospace,
                                    softWrap = wordWrap,
                                    modifier = Modifier.padding(vertical = 1.dp),
                                )
                            }
                            if (hasMoreChunks) {
                                item(key = "load_more") {
                                    Surface(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                                        Button(
                                            onClick = { loadNextChunk() },
                                            enabled = !isLoading,
                                            modifier = Modifier.fillMaxWidth().testTag("text_load_more_chunk"),
                                        ) {
                                            if (isLoading) {
                                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                            } else {
                                                Text(stringResource(R.string.text_load_more_512k))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPropertiesSheet) {
        val extras = listOf(
            ExtraFileProperty(stringResource(R.string.properties_loaded_bytes), Formatters.formatBytes(loadedBytes)),
            ExtraFileProperty(stringResource(R.string.properties_encoding), "UTF-8"),
        )
        FilePropertiesSheet(
            file = file,
            engine = engine,
            extraProperties = extras,
            onDismiss = { showPropertiesSheet = false },
        )
    }
}

internal fun splitCompleteUtf8(bytes: ByteArray, isEof: Boolean): Pair<ByteArray, ByteArray> {
    if (isEof || bytes.isEmpty()) return bytes to ByteArray(0)
    val searchStart = (bytes.size - 4).coerceAtLeast(0)
    var leadIndex = -1
    for (i in bytes.lastIndex downTo searchStart) {
        val b = bytes[i].toInt() and 0xFF
        if ((b and 0xC0) != 0x80) {
            leadIndex = i
            break
        }
    }
    if (leadIndex < 0) return bytes to ByteArray(0)
    val lead = bytes[leadIndex].toInt() and 0xFF
    val expectedLen = when {
        (lead and 0x80) == 0 -> 1
        (lead and 0xE0) == 0xC0 -> 2
        (lead and 0xF0) == 0xE0 -> 3
        (lead and 0xF8) == 0xF0 -> 4
        else -> 1
    }
    val available = bytes.size - leadIndex
    return if (available < expectedLen) {
        bytes.copyOfRange(0, leadIndex) to bytes.copyOfRange(leadIndex, bytes.size)
    } else {
        bytes to ByteArray(0)
    }
}

internal fun parseDelimitedLine(line: String, delimiter: Char): List<String> {
    val result = mutableListOf<String>()
    val current = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < line.length) {
        val ch = line[i]
        when {
            ch == '"' && inQuotes -> {
                if (i + 1 < line.length && line[i + 1] == '"') {
                    current.append('"')
                    i++
                } else {
                    inQuotes = false
                }
            }
            ch == '"' && current.isEmpty() && !inQuotes -> {
                inQuotes = true
            }
            ch == delimiter && !inQuotes -> {
                result.add(current.toString().trim())
                current.setLength(0)
            }
            else -> current.append(ch)
        }
        i++
    }
    result.add(current.toString().trim())
    return result
}
