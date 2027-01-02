/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.screens

/**
 * Layar sinkronisasi, pusat backup folder otomatis, sama sampah & sematan offline: udah dirombak total pake gaya borderless tonal Sovereign Expressive biar info teknis nggak numpuk di depan. Form tambah aturan backup pindah ke bottom sheet 28dp biar halaman utama lega dan keyboard nggak nutupin input.
 */

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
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
import com.example.ui.Formatters
import com.example.ui.MainUiState
import com.example.ui.components.ExpressiveIconBadge
import com.example.ui.components.ExpressiveConfirmDialog
import com.example.ui.components.SectionHeader
import com.example.ui.components.VaultlineEmptyState
import com.example.ui.components.VaultlineExpandableSection
import com.example.ui.components.VaultlineSegmentedItem
import com.example.ui.components.VaultlineTonalBadge
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.components.vaultCardShape
import com.example.ui.components.vaultControlShape
import com.example.ui.components.vaultTagShape
import com.example.ui.theme.expressiveWriteEnabledTone
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.StatusFailColor
import com.example.ui.theme.StatusOkColor
import com.example.ui.theme.VaultlineExpressiveShapes
import com.example.ui.components.vaultSheetTopRadius
import com.example.ui.components.vaultExpressiveRadius
import com.example.ui.theme.statusFailForeground
import com.example.ui.theme.statusOkForeground
import vaultline.model.BackupRule
import vaultline.model.FileItem

@Composable
fun SyncInspectorScreen(
    state: MainUiState,
    onSyncNow: () -> Unit,
    onExportSnapshot: () -> Unit,
    onImportSnapshot: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val status = state.syncStatus
    var showTechDetails by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 1000.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(vaultExpressiveRadius(VaultlineExpressiveShapes.cardHero)),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ExpressiveIconBadge(
                                icon = Icons.Outlined.Sync,
                                tint = MaterialTheme.colorScheme.primary,
                                                                sizeDp = 44,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.sync_summary_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = stringResource(R.string.sync_summary_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            VaultlineTonalBadge(
                                text = "${stringResource(R.string.sync_pending_ops)}: ${status?.pendingOutboxCount ?: 0}",
                                containerColor = if ((status?.pendingOutboxCount ?: 0) > 0) {
                                    expressiveWriteEnabledTone().container
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if ((status?.pendingOutboxCount ?: 0) > 0) {
                                    expressiveWriteEnabledTone().foreground
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            VaultlineTonalBadge(
                                text = "${stringResource(R.string.sync_ops_since_snap)}: ${status?.opsSinceSnapshot ?: 0}",
                            )
                        }
                        Button(
                            onClick = onSyncNow,
                            shape = vaultControlShape(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("sync_now_button"),
                        ) {
                            Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.action_sync_now))
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            FilledTonalButton(
                                onClick = onExportSnapshot,
                                shape = vaultControlShape(),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("sync_export_snapshot_button"),
                            ) {
                                Text(
                                    stringResource(R.string.action_export_snapshot),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            FilledTonalButton(
                                onClick = onImportSnapshot,
                                shape = vaultControlShape(),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("sync_import_snapshot_button"),
                            ) {
                                Text(
                                    stringResource(R.string.action_import_snapshot),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            item {
                VaultlineExpandableSection(
                    title = stringResource(R.string.sync_tech_details_title),
                    subtitle = stringResource(R.string.sync_tech_details_subtitle),
                    icon = Icons.Outlined.Tune,
                    expanded = showTechDetails,
                    onToggle = { showTechDetails = !showTechDetails },
                    testTag = "sync_tech_details_toggle",
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = vaultCardShape(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TechMetricRow(stringResource(R.string.sync_device_id), status?.deviceId ?: "-")
                            TechMetricRow(stringResource(R.string.sync_lamport), "${status?.lamportClock ?: 0L}")
                            TechMetricRow(stringResource(R.string.sync_pending_ops), "${status?.pendingOutboxCount ?: 0}")
                            TechMetricRow(stringResource(R.string.sync_ops_since_snap), "${status?.opsSinceSnapshot ?: 0}")
                        }
                    }
                    if (state.syncOutbox.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        state.syncOutbox.forEachIndexed { idx, op ->
                            VaultlineSegmentedItem(
                                index = idx,
                                count = state.syncOutbox.size,
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(op.opKind, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                                    Text("L=${op.lamportTs}", style = MonoNumericStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TechMetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MonoCodeStyle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BackupHubScreen(
    state: MainUiState,
    pickedFolderUri: String?,
    onConsumePickedFolder: () -> Unit,
    onPickFolder: () -> Unit,
    onAddRule: (String, String, Boolean, Boolean, String, Boolean) -> Unit,
    onToggleRule: (BackupRule) -> Unit,
    onDeleteRule: (String) -> Unit,
    onRunNow: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showAddSheet by remember { mutableStateOf(false) }
    var uri by remember { mutableStateOf("") }
    var exclusions by remember { mutableStateOf("*.tmp,*.nomedia") }
    var folderTemplate by remember { mutableStateOf("Backups/{device}/{yyyy}/{mm}") }
    var sortByMime by remember { mutableStateOf(false) }
    var wifiOnly by remember { mutableStateOf(true) }
    var chargingOnly by remember { mutableStateOf(false) }

    LaunchedEffect(pickedFolderUri) {
        if (!pickedFolderUri.isNullOrBlank()) {
            uri = pickedFolderUri
            showAddSheet = true
            onConsumePickedFolder()
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 1000.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.backup_manage_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                    )
                    Button(
                        onClick = { showAddSheet = true },
                        shape = vaultControlShape(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("backup_open_sheet_button"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.backup_empty_cta))
                    }
                }
            }

            if (state.backupRules.isEmpty()) {
                item {
                    VaultlineEmptyState(
                        icon = Icons.Outlined.Backup,
                        title = stringResource(R.string.backup_no_rules),
                        body = stringResource(R.string.tool_backup_desc),
                        actionLabel = stringResource(R.string.backup_empty_cta),
                        actionIcon = Icons.Outlined.Add,
                        actionTestTag = "backup_empty_cta_button",
                        onAction = { showAddSheet = true },
                    )
                }
            } else {
                item {
                    FilledTonalButton(
                        onClick = onRunNow,
                        shape = vaultControlShape(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("backup_run_now_button"),
                    ) {
                        Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.backup_run_now))
                    }
                }
                itemsIndexed(state.backupRules, key = { _, r -> r.id }) { idx, rule ->
                    VaultlineSegmentedItem(
                        index = idx,
                        count = state.backupRules.size,
                        modifier = Modifier.animateItem(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = rule.folderUri.substringAfterLast('/').ifBlank { rule.folderUri },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val flags = buildList {
                                    if (rule.wifiOnly) add(stringResource(R.string.backup_wifi_only))
                                    if (rule.chargingOnly) add(stringResource(R.string.backup_charging_only))
                                }.joinToString(" · ")
                                if (flags.isNotBlank()) {
                                    Text(
                                        text = flags,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (rule.exclusions.isNotEmpty()) {
                                    Text(
                                        text = rule.exclusions.joinToString(", "),
                                        style = MonoCodeStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = buildString {
                                        append(rule.folderTemplate)
                                        if (rule.sortByMime) append(" · MIME")
                                    },
                                    style = MonoCodeStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(checked = rule.enabled, onCheckedChange = { onToggleRule(rule) })
                            IconButton(onClick = { onDeleteRule(rule.id) }) {
                                Icon(
                                    Icons.Outlined.Delete,
                                    contentDescription = stringResource(R.string.backup_delete_rule_cd),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val templateValid = vaultline.model.AutoFolderTemplate.validate(folderTemplate)
        val expandedPreview = remember(folderTemplate, sortByMime, templateValid) {
            if (!templateValid) null
            else {
                val cal = java.util.Calendar.getInstance()
                vaultline.model.AutoFolderTemplate.expand(
                    template = folderTemplate,
                    deviceName = android.os.Build.MODEL.ifBlank { "android" },
                    year = cal.get(java.util.Calendar.YEAR),
                    month = cal.get(java.util.Calendar.MONTH) + 1,
                    day = cal.get(java.util.Calendar.DAY_OF_MONTH),
                    itemName = "photo.jpg",
                    mimeType = "image/jpeg",
                    sortByMime = sortByMime,
                ).joinToString("/")
            }
        }
        val exclusionPatterns = remember(exclusions) {
            exclusions.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        }
        val sampleFiles = remember {
            listOf("photo.jpg", "clip.mp4", "cache.tmp", ".nomedia", "notes.md")
        }

        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            sheetState = sheetState,
            sheetMaxWidth = Dp.Unspecified,
            shape = RoundedCornerShape(
                topStart = vaultSheetTopRadius(),
                topEnd = vaultSheetTopRadius(),
            ),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.backup_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                OutlinedTextField(
                    value = uri,
                    onValueChange = { uri = it },
                    label = { Text(stringResource(R.string.cd_folder)) },
                    singleLine = true,
                    shape = vaultControlShape(),
                    trailingIcon = {
                        IconButton(
                            onClick = onPickFolder,
                            modifier = Modifier.testTag("backup_pick_folder_button"),
                        ) {
                            Icon(
                                Icons.Outlined.FolderOpen,
                                contentDescription = stringResource(R.string.backup_pick_folder),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("backup_uri_input"),
                )
                OutlinedTextField(
                    value = exclusions,
                    onValueChange = { exclusions = it },
                    label = { Text(stringResource(R.string.backup_exclusions_hint)) },
                    singleLine = true,
                    shape = vaultControlShape(),
                    modifier = Modifier.fillMaxWidth().testTag("backup_exclusions_input"),
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.testTag("backup_glob_preview"),
                ) {
                    Text(
                        text = stringResource(R.string.backup_glob_preview_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        sampleFiles.forEach { name ->
                            val skipped = exclusionPatterns.any { matchesSimpleGlob(it, name) }
                            val bg = if (skipped) {
                                StatusFailColor.copy(alpha = 0.14f)
                            } else {
                                StatusOkColor.copy(alpha = 0.14f)
                            }
                            val fg = if (skipped) statusFailForeground() else statusOkForeground()
                            Surface(color = bg, shape = vaultTagShape()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Icon(
                                        imageVector = if (skipped) Icons.Outlined.Block else Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = fg,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = name,
                                        style = MonoCodeStyle,
                                        color = fg,
                                    )
                                }
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = folderTemplate,
                    onValueChange = { folderTemplate = it },
                    label = { Text(stringResource(R.string.backup_template_title)) },
                    supportingText = {
                        Text(
                            text = if (templateValid && expandedPreview != null) {
                                "→ $expandedPreview"
                            } else {
                                stringResource(R.string.backup_template_invalid)
                            },
                            style = MonoCodeStyle,
                        )
                    },
                    isError = !templateValid,
                    singleLine = true,
                    shape = vaultControlShape(),
                    modifier = Modifier.fillMaxWidth().testTag("backup_template_input"),
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = vaultCardShape(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        SheetSwitchRow(
                            label = stringResource(R.string.backup_sort_mime),
                            checked = sortByMime,
                            onCheckedChange = { sortByMime = it },
                        )
                        SheetSwitchRow(
                            label = stringResource(R.string.backup_wifi_only),
                            checked = wifiOnly,
                            onCheckedChange = { wifiOnly = it },
                        )
                        SheetSwitchRow(
                            label = stringResource(R.string.backup_charging_only),
                            checked = chargingOnly,
                            onCheckedChange = { chargingOnly = it },
                        )
                    }
                }
                Button(
                    onClick = {
                        if (uri.isNotBlank() && templateValid) {
                            onAddRule(uri, exclusions, wifiOnly, chargingOnly, folderTemplate, sortByMime)
                            uri = ""
                            showAddSheet = false
                        }
                    },
                    enabled = uri.isNotBlank() && templateValid,
                    shape = vaultControlShape(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("backup_add_rule_button"),
                ) {
                    Text(stringResource(R.string.backup_add_rule))
                }
            }
        }
    }
}

@Composable
private fun SheetSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun TrashAndPinsScreen(
    state: MainUiState,
    onRestore: (String) -> Unit,
    onPurge: (String) -> Unit,
    onCancelPurge: (Long, Int) -> Unit,
    onUnpin: (FileItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingPurgeItem by remember { mutableStateOf<FileItem?>(null) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 1000.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { SectionHeader(stringResource(R.string.tool_trash), trailing = state.trashItems.size.toString()) }
            if (state.trashItems.isEmpty()) {
                item {
                    VaultlineEmptyState(
                        icon = Icons.Outlined.DeleteOutline,
                        title = stringResource(R.string.trash_empty),
                        body = stringResource(R.string.trash_empty_body),
                    )
                }
            } else {
                itemsIndexed(state.trashItems, key = { _, item -> item.id }) { idx, item ->
                    VaultlineSegmentedItem(index = idx, count = state.trashItems.size, modifier = Modifier.animateItem()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ExpressiveIconBadge(
                                icon = Icons.Outlined.DeleteOutline,
                                tint = MaterialTheme.colorScheme.error,
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                sizeDp = 38,
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    item.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    buildString {
                                        append(Formatters.formatBytes(item.sizeBytes))
                                        item.trashedAtMs?.takeIf { it > 0L }?.let {
                                            append(" · ")
                                            append(Formatters.formatDateTime(it))
                                        }
                                    },
                                    style = MonoNumericStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            FilledTonalButton(
                                onClick = { onRestore(item.id) },
                                shape = vaultControlShape(),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.action_restore))
                            }
                            TextButton(
                                onClick = { pendingPurgeItem = item },
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.action_purge))
                            }
                        }
                    }
                }
            }

            if (state.pendingDeletes.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    SectionHeader(stringResource(R.string.trash_purge_queue), trailing = state.pendingDeletes.size.toString())
                }
                itemsIndexed(state.pendingDeletes, key = { _, it -> "${it.channelId}_${it.messageId}" }) { idx, pending ->
                    VaultlineSegmentedItem(index = idx, count = state.pendingDeletes.size, modifier = Modifier.animateItem()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    Formatters.formatDateTime(pending.executeAfterMs),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    "ch ${pending.channelId} · msg ${pending.messageId}",
                                    style = MonoCodeStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            FilledTonalButton(
                                onClick = { onCancelPurge(pending.channelId, pending.messageId) },
                                shape = vaultControlShape(),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.action_cancel))
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                SectionHeader(stringResource(R.string.pins_title), trailing = state.offlinePins.size.toString())
            }
            if (state.offlinePins.isEmpty()) {
                item {
                    VaultlineEmptyState(
                        icon = Icons.Outlined.PushPin,
                        title = stringResource(R.string.pins_empty),
                        body = stringResource(R.string.pins_empty_body),
                    )
                }
            } else {
                itemsIndexed(state.offlinePins, key = { _, it -> "pin_${it.id}" }) { idx, item ->
                    VaultlineSegmentedItem(index = idx, count = state.offlinePins.size, modifier = Modifier.animateItem()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                item.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                            )
                            FilledTonalButton(
                                onClick = { onUnpin(item) },
                                shape = vaultControlShape(),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.action_remove_pin))
                            }
                        }
                    }
                }
            }
        }
    }

    pendingPurgeItem?.let { item ->
        val isImportedChannel = item.sourceOrigin == "imported_channel"
        ExpressiveConfirmDialog(
            title = if (isImportedChannel) stringResource(R.string.scanner_imported_warning_title)
            else stringResource(R.string.dialog_purge_title),
            body = stringResource(R.string.dialog_purge_single_body, item.name),
            confirmLabel = stringResource(R.string.action_purge),
            cancelLabel = stringResource(R.string.action_cancel),
            destructive = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            onConfirm = {
                onPurge(item.id)
                pendingPurgeItem = null
            },
            onDismiss = { pendingPurgeItem = null },
            bodyContent = {
                if (isImportedChannel) {
                    Text(
                        text = stringResource(R.string.scanner_imported_warning_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
        )
    }
}

private fun matchesSimpleGlob(pattern: String, name: String): Boolean {
    val p = pattern.lowercase()
    val s = name.lowercase()
    var pi = 0
    var si = 0
    var starIdx = -1
    var matchIdx = 0
    while (si < s.length) {
        when {
            pi < p.length && (p[pi] == '?' || p[pi] == s[si]) -> { pi++; si++ }
            pi < p.length && p[pi] == '*' -> { starIdx = pi++; matchIdx = si }
            starIdx != -1 -> { pi = starIdx + 1; si = ++matchIdx }
            else -> return false
        }
    }
    while (pi < p.length && p[pi] == '*') pi++
    return pi == p.length
}
