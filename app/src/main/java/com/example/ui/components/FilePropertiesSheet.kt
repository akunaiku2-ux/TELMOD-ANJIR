/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.components

/**
 * Sheet properti file serbaguna yang bisa dibuka langsung di atas viewer mana pun (video, audio, foto, PDF, teks, arsip) tanpa keluar dari layar atau balik ke daftar file. Nampilin metadata lengkap, nama channel penyimpanan, hash, enkripsi, info teknis media/resolusi, plus tombol salin & pin offline.
 */

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.platform.MediaMimeHelper
import com.example.ui.Formatters
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.VaultlineExpressiveShapes
import com.example.ui.theme.ExpressiveRadii
import com.example.ui.components.fluidCardShape
import com.example.ui.components.fluidControlShape
import com.example.ui.components.fluidGroupedShape
import com.example.ui.components.fluidSheetShape
import com.example.ui.components.fluidTagShape
import vaultline.engine.DriveEngine
import vaultline.model.ChannelItem
import vaultline.model.FileDetail
import vaultline.model.FileItem

data class ExtraFileProperty(
    val label: String,
    val value: String,
    val monospace: Boolean = true,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilePropertiesSheet(
    file: FileItem,
    engine: DriveEngine,
    extraProperties: List<ExtraFileProperty> = emptyList(),
    onToggleBookmark: ((FileItem) -> Unit)? = null,
    onToggleOfflinePin: ((FileItem) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var detail by remember(file.id) { mutableStateOf<FileDetail?>(null) }
    var channels by remember(file.id) { mutableStateOf<List<ChannelItem>>(emptyList()) }
    var loading by remember(file.id) { mutableStateOf(true) }

    LaunchedEffect(file.id, engine) {
        loading = true
        detail = runCatching { engine.getDetail(file.id) }.getOrNull()
        channels = runCatching { engine.channels() }.getOrDefault(emptyList())
        loading = false
    }

    val activeItem = detail?.item ?: file
    val ext = remember(activeItem.name) { MediaMimeHelper.extOf(activeItem.name).uppercase() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = Dp.Unspecified,
        shape = RoundedCornerShape(
            topStart = fluidExpressiveRadius(VaultlineExpressiveShapes.sheetTop),
            topEnd = fluidExpressiveRadius(VaultlineExpressiveShapes.sheetTop),
        ),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("in_place_properties_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = stringResource(R.string.properties_sheet_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = activeItem.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onToggleBookmark != null) {
                        IconButton(
                            onClick = { onToggleBookmark(activeItem) },
                            modifier = Modifier.testTag("props_bookmark_button"),
                        ) {
                            Icon(
                                imageVector = if (activeItem.bookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = stringResource(R.string.action_bookmark),
                                tint = if (activeItem.bookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (onToggleOfflinePin != null) {
                        IconButton(
                            onClick = { onToggleOfflinePin(activeItem) },
                            modifier = Modifier.testTag("props_pin_button"),
                        ) {
                            Icon(
                                imageVector = if (activeItem.offline) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                contentDescription = stringResource(R.string.action_pin_offline),
                                tint = if (activeItem.offline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("props_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.action_close),
                        )
                    }
                }
            }

            // General metadata card
            Surface(
                shape = fluidCardShape(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PropertyRow(
                        label = stringResource(R.string.properties_size),
                        value = "${Formatters.formatBytes(activeItem.sizeBytes)} (${activeItem.sizeBytes} B)",
                        monospace = true,
                    )
                    PropertyRow(
                        label = stringResource(R.string.properties_type),
                        value = listOfNotNull(
                            activeItem.mimeType.takeIf { it.isNotBlank() },
                            ext.takeIf { it.isNotBlank() },
                            activeItem.category.name,
                        ).joinToString(" · "),
                        monospace = true,
                    )
                    if (activeItem.modifiedMs > 0L) {
                        PropertyRow(
                            label = stringResource(R.string.properties_modified),
                            value = Formatters.formatDateTime(activeItem.modifiedMs),
                            monospace = true,
                        )
                    }
                    if (activeItem.viewDurationMs > 0L) {
                        val dur = com.example.ui.viewers.MediaPlayerLogic.formatDurationMs(activeItem.viewDurationMs)
                        PropertyRow(
                            label = stringResource(R.string.properties_duration),
                            value = dur,
                            monospace = true,
                        )
                    }
                    if (activeItem.isEncrypted || (activeItem.encryptionFormat.isNotBlank() && activeItem.encryptionFormat != "none")) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "${stringResource(R.string.properties_encryption)}: ${activeItem.encryptionFormat.uppercase()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            // Viewer-supplied live technical specs (resolution, codec, HDR, pages, etc.)
            if (extraProperties.isNotEmpty()) {
                Surface(
                    shape = fluidCardShape(),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.properties_technical_section),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                        extraProperties.forEach { prop ->
                            PropertyRow(label = prop.label, value = prop.value, monospace = prop.monospace)
                        }
                    }
                }
            }

            // Storage & Integrity card
            Surface(
                shape = fluidCardShape(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.properties_storage_section),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (loading && detail == null) {
                        Text(
                            text = stringResource(R.string.properties_loading),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else if (detail != null) {
                        val d = detail!!
                        PropertyRow(
                            label = stringResource(R.string.files_detail_parts),
                            value = d.parts.size.toString(),
                            monospace = true,
                        )
                        val channelIds = remember(d.parts) { d.parts.map { it.channelId }.distinct() }
                        if (channelIds.isNotEmpty()) {
                            val summary = remember(channelIds, channels, d.channelTitles) {
                                val lookup = channels.associateBy { it.channelId }
                                channelIds.joinToString(", ") { id ->
                                    val title = d.channelTitles[id]?.takeIf { it.isNotBlank() }
                                        ?: lookup[id]?.title?.takeIf { it.isNotBlank() }
                                    if (title != null) "$title ($id)" else id.toString()
                                }
                            }
                            PropertyRow(
                                label = stringResource(R.string.files_detail_channels),
                                value = summary,
                                monospace = false,
                            )
                        }
                        if (d.parts.any { it.plainSize == null }) {
                            Text(
                                text = stringResource(R.string.files_missing_part_size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        if (!d.hashValue.isNullOrBlank()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            PropertyRow(
                                label = stringResource(R.string.files_detail_hash),
                                value = d.hashValue!!,
                                monospace = true,
                                codeStyle = true,
                            )
                        }
                        if (activeItem.offline) {
                            Text(
                                text = stringResource(R.string.properties_pinned_offline),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.properties_unavailable),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun PropertyRow(
    label: String,
    value: String,
    monospace: Boolean = false,
    codeStyle: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = when {
                codeStyle -> MonoCodeStyle
                monospace -> MonoNumericStyle
                else -> MaterialTheme.typography.bodySmall
            },
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
