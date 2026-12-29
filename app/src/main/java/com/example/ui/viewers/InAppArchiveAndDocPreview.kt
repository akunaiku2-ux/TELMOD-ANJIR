/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.viewers

/**
 * Preview arsip & dokumen Office/ODF/EPUB tanpa aplikasi luar: ngekstrak cover tertanam via CoverExtractor, baca daftar isi ZIP anti zip-bomb, ekstrak ringkasan teks .docx/.epub, plus tombol unduh dan opsi aplikasi eksternal di menu ⋮.
 */

import android.graphics.BitmapFactory
import android.util.Xml
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.platform.CoverExtractor
import com.example.platform.MediaMimeHelper
import com.example.platform.ThumbnailPipeline
import com.example.ui.Formatters
import com.example.ui.components.VaultlineLoadingIndicator
import com.example.ui.theme.MonoNumericStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import vaultline.engine.DriveEngine
import vaultline.model.CacheCategory
import vaultline.model.FileItem
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipInputStream

data class ZipPreviewEntry(val name: String, val sizeBytes: Long)

private const val MAX_PREVIEW_ENTRIES = 250
private const val MAX_TEXT_SNIPPET_BYTES = 128 * 1024

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InAppArchiveAndDocPreview(
    file: FileItem,
    engine: DriveEngine,
    onBack: () -> Unit,
    onDownload: (FileItem) -> Unit,
    onOpenExternal: (FileItem, File?) -> Unit,
) {
    val ext = remember(file.name) { MediaMimeHelper.extOf(file.name) }
    val isExternalOnly = remember(file.name) { MediaMimeHelper.isExternalOnlyArchive(file.name) }
    var localFile by remember(file.id) { mutableStateOf<File?>(null) }
    var coverBytes by remember(file.id) { mutableStateOf<ByteArray?>(null) }
    var entries by remember(file.id) { mutableStateOf<List<ZipPreviewEntry>>(emptyList()) }
    var textSnippet by remember(file.id) { mutableStateOf<String?>(null) }
    var loading by remember(file.id) { mutableStateOf(!isExternalOnly && file.sizeBytes <= 64L * 1024L * 1024L) }
    var menuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(file.id) {
        if (isExternalOnly || file.sizeBytes > 64L * 1024L * 1024L) {
            loading = false
            return@LaunchedEffect
        }
        runCatching {
            val cached = engine.downloadFileToCache(file.id, CacheCategory.DOCS, file.name)
            localFile = cached
            withContext(Dispatchers.IO) {
                val cover = CoverExtractor.extractCoverBytes(file.name) { cached.inputStream() }
                if (cover != null) {
                    coverBytes = cover
                    ThumbnailPipeline.saveThumbBytes(engine, file.id, cover)
                }
                entries = listZipSafely(cached)
                if (ext == "docx") {
                    textSnippet = extractDocxTextSnippet(cached)
                } else if (ext == "epub") {
                    textSnippet = extractEpubTextSnippet(cached)
                }
            }
        }
        loading = false
    }

    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("archive_preview_back")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.cd_more_options))
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_download)) },
                                leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onDownload(file)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.player_open_with_other)) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onOpenExternal(file, localFile)
                                },
                            )
                        }
                    }
                },
            )
        },
        modifier = Modifier.testTag("in_app_archive_preview"),
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (coverBytes != null) {
                val bmp = remember(coverBytes) {
                    BitmapFactory.decodeByteArray(coverBytes, 0, coverBytes!!.size)
                }
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = file.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clip(RoundedCornerShape(16.dp)),
                    )
                }
            }
            if (isExternalOnly || file.sizeBytes > 64L * 1024L * 1024L) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Outlined.FolderZip, contentDescription = null, modifier = Modifier.size(48.dp))
                        Text(
                            text = stringResource(R.string.archive_large_safe_notice),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { onDownload(file) }) { Text(stringResource(R.string.action_download)) }
                            Button(onClick = { onOpenExternal(file, localFile) }) { Text(stringResource(R.string.player_open_with_other)) }
                        }
                    }
                }
            } else if (loading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    VaultlineLoadingIndicator()
                }
            } else {
                if (!textSnippet.isNullOrBlank()) {
                    Text(stringResource(R.string.archive_text_preview), style = MaterialTheme.typography.labelLarge)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = textSnippet.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 10,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
                if (entries.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.archive_contents_count, entries.size),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(entries, key = { it.name }) { entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(entry.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(modifier = Modifier.padding(horizontal = 6.dp))
                                Text(Formatters.formatBytes(entry.sizeBytes), style = MonoNumericStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

private fun listZipSafely(file: File): List<ZipPreviewEntry> {
    val out = ArrayList<ZipPreviewEntry>()
    runCatching {
        file.inputStream().use { raw ->
            ZipInputStream(raw).use { zis ->
                while (out.size < MAX_PREVIEW_ENTRIES) {
                    val e = zis.nextEntry ?: break
                    val norm = CoverExtractor.normalizeSafeZipEntryName(e.name) ?: continue
                    if (!e.isDirectory) {
                        out.add(ZipPreviewEntry(norm, e.size.coerceAtLeast(0L)))
                    }
                }
            }
        }
    }
    return out
}

private fun extractDocxTextSnippet(file: File): String? = runCatching {
    file.inputStream().use { raw ->
        ZipInputStream(raw).use { zis ->
            while (true) {
                val e = zis.nextEntry ?: break
                val norm = CoverExtractor.normalizeSafeZipEntryName(e.name) ?: continue
                if (norm.equals("word/document.xml", ignoreCase = true)) {
                    val bytes = readCapped(zis, MAX_TEXT_SNIPPET_BYTES)
                    return@runCatching stripXmlText(bytes)
                }
            }
        }
    }
    null
}.getOrNull()

private fun extractEpubTextSnippet(file: File): String? = runCatching {
    file.inputStream().use { raw ->
        ZipInputStream(raw).use { zis ->
            while (true) {
                val e = zis.nextEntry ?: break
                val norm = CoverExtractor.normalizeSafeZipEntryName(e.name) ?: continue
                if (norm.endsWith(".xhtml", ignoreCase = true) || norm.endsWith(".html", ignoreCase = true)) {
                    val bytes = readCapped(zis, MAX_TEXT_SNIPPET_BYTES)
                    val text = stripXmlText(bytes)
                    if (text.isNotBlank()) return@runCatching text
                }
            }
        }
    }
    null
}.getOrNull()

private fun readCapped(zis: ZipInputStream, maxBytes: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buf = ByteArray(4096)
    var total = 0
    while (total < maxBytes) {
        val n = zis.read(buf, 0, minOf(buf.size, maxBytes - total))
        if (n < 0) break
        out.write(buf, 0, n)
        total += n
    }
    return out.toByteArray()
}

private fun stripXmlText(bytes: ByteArray): String = runCatching {
    val parser = Xml.newPullParser()
    parser.setInput(bytes.inputStream(), "UTF-8")
    val sb = StringBuilder()
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT && sb.length < 2000) {
        if (event == XmlPullParser.TEXT) {
            val t = parser.text?.trim()
            if (!t.isNullOrEmpty()) sb.append(t).append(' ')
        }
        event = parser.next()
    }
    sb.toString().trim()
}.getOrDefault("")
