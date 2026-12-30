/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.screens

/**
 * Pool multi-bot, channel penyimpanan + auto-rollover, sama daftar tautan berbagi yang sekarang tampil lebih tenang tanpa border berisik. Tombol preset bot pake connected button group, slider kecepatan ngumpet rapi di accordion lanjutan, input token aman dari keyboard clipping, dan semua status udah terlokalisasi penuh.
 */

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.Formatters
import com.example.ui.MainUiState
import com.example.ui.components.ConnectedOption
import com.example.ui.components.ExpressiveIconBadge
import com.example.ui.components.FilterPillItem
import com.example.ui.components.StatusPill
import com.example.ui.components.VaultlineConnectedButtonGroup
import com.example.ui.components.VaultlineEmptyState
import com.example.ui.components.VaultlineExpandableSection
import com.example.ui.components.VaultlineFilterChipRow
import com.example.ui.components.VaultlineSegmentedItem
import com.example.ui.components.VaultlineTonalBadge
import com.example.ui.components.VaultlineWavyLinearProgressIndicator
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.VaultlineExpressiveShapes
import vaultline.model.BotItem
import vaultline.model.BotPreset
import vaultline.model.BotStatus
import vaultline.model.ChannelItem
import vaultline.model.SelfCheckStatus

@Composable
fun BotsScreen(
    state: MainUiState,
    onAddBot: (String, BotPreset) -> Unit,
    onRemoveBot: (Long) -> Unit,
    onApplyPreset: (BotPreset) -> Unit,
    onUpdateRate: (Long, Int, Int) -> Unit,
    onHealthCheck: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var token by remember { mutableStateOf("") }
    var preset by remember { mutableStateOf(BotPreset.BALANCED) }
    var savedIntervalMs by remember { mutableLongStateOf(preset.rateIntervalMs) }
    var savedBurst by remember { mutableIntStateOf(preset.rateBurst) }
    var savedMaxParallel by remember { mutableIntStateOf(preset.maxParallel) }
    var intervalMs by remember { mutableFloatStateOf(preset.rateIntervalMs.toFloat()) }
    var burst by remember { mutableFloatStateOf(preset.rateBurst.toFloat()) }
    var maxParallel by remember { mutableFloatStateOf(preset.maxParallel.toFloat()) }
    var showAdvancedRate by remember { mutableStateOf(false) }
    var pendingRemove by remember { mutableStateOf<BotItem?>(null) }

    val primaryBot = state.bots.firstOrNull()
    LaunchedEffect(primaryBot?.botId, primaryBot?.rateIntervalMs, primaryBot?.rateBurst, primaryBot?.maxParallel) {
        if (primaryBot != null) {
            savedIntervalMs = primaryBot.rateIntervalMs
            savedBurst = primaryBot.rateBurst
            savedMaxParallel = primaryBot.maxParallel
            intervalMs = primaryBot.rateIntervalMs.toFloat()
            burst = primaryBot.rateBurst.toFloat()
            maxParallel = primaryBot.maxParallel.toFloat()
            BotPreset.entries.firstOrNull {
                it.rateIntervalMs == primaryBot.rateIntervalMs &&
                    it.rateBurst == primaryBot.rateBurst &&
                    it.maxParallel == primaryBot.maxParallel
            }?.let { preset = it }
        }
    }

    val activeAdmins = state.channels.firstOrNull { it.isSelected }?.adminCountEst ?: state.bots.size
    val isCustom = intervalMs.toLong() != preset.rateIntervalMs ||
        burst.toInt() != preset.rateBurst ||
        maxParallel.toInt() != preset.maxParallel
    val isRateDirty = intervalMs.toLong() != savedIntervalMs ||
        burst.toInt() != savedBurst ||
        maxParallel.toInt() != savedMaxParallel

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1000.dp)
                .imePadding(),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(VaultlineExpressiveShapes.cardHero),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.bots_admin_meter, activeAdmins),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (isCustom) {
                                VaultlineTonalBadge(
                                    text = stringResource(R.string.bots_preset_custom),
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                        }
                        VaultlineWavyLinearProgressIndicator(
                            progress = (activeAdmins / 50f).coerceIn(0f, 1f),
                            animateWave = false,
                        )
                        if (activeAdmins >= 48) {
                            Text(
                                stringResource(R.string.bots_admin_warning),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        if (state.bots.size > 10) {
                            Text(
                                stringResource(R.string.bots_soft_limit_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                        Text(
                            stringResource(R.string.bots_remove_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                VaultlineConnectedButtonGroup(
                    options = listOf(
                        ConnectedOption(BotPreset.GENTLE, stringResource(R.string.bots_preset_gentle)),
                        ConnectedOption(BotPreset.BALANCED, stringResource(R.string.bots_preset_balanced)),
                        ConnectedOption(BotPreset.FAST, stringResource(R.string.bots_preset_fast)),
                    ),
                    selected = preset,
                    onSelect = { p ->
                        preset = p
                        intervalMs = p.rateIntervalMs.toFloat()
                        burst = p.rateBurst.toFloat()
                        maxParallel = p.maxParallel.toFloat()
                        savedIntervalMs = p.rateIntervalMs
                        savedBurst = p.rateBurst
                        savedMaxParallel = p.maxParallel
                        onApplyPreset(p)
                    },
                )
            }

            item {
                VaultlineExpandableSection(
                    title = stringResource(R.string.bots_advanced_rate_title),
                    subtitle = stringResource(R.string.bots_advanced_rate_subtitle),
                    icon = Icons.Outlined.Tune,
                    expanded = showAdvancedRate,
                    onToggle = { showAdvancedRate = !showAdvancedRate },
                    testTag = "bots_advanced_rate_toggle",
                ) {
                    Text(
                        "${stringResource(R.string.bots_interval_label)}: ${intervalMs.toLong()} ms",
                        style = MonoNumericStyle,
                    )
                    Slider(value = intervalMs, onValueChange = { intervalMs = it }, valueRange = 10f..1000f)
                    Text(
                        "${stringResource(R.string.bots_burst_label)}: ${burst.toInt()}",
                        style = MonoNumericStyle,
                    )
                    Slider(value = burst, onValueChange = { burst = it }, valueRange = 1f..50f)
                    Text(
                        "${stringResource(R.string.bots_parallel_label)}: ${maxParallel.toInt()}",
                        style = MonoNumericStyle,
                    )
                    Slider(value = maxParallel, onValueChange = { maxParallel = it }, valueRange = 1f..16f)
                    Button(
                        onClick = {
                            val iv = intervalMs.toLong()
                            val br = burst.toInt()
                            val mp = maxParallel.toInt()
                            savedIntervalMs = iv
                            savedBurst = br
                            savedMaxParallel = mp
                            onUpdateRate(iv, br, mp)
                        },
                        enabled = isRateDirty,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(VaultlineExpressiveShapes.cardStandard),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedTextField(
                            value = token,
                            onValueChange = { token = it },
                            label = { Text(stringResource(R.string.bots_token_label)) },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                autoCorrectEnabled = false,
                            ),
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bot_token_input"),
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Button(
                                onClick = {
                                    if (token.isNotBlank()) {
                                        onAddBot(token, preset)
                                        token = ""
                                    }
                                },
                                enabled = token.isNotBlank(),
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("bot_add_button"),
                            ) {
                                Text(
                                    stringResource(R.string.action_add_bot),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            FilledTonalButton(
                                onClick = onHealthCheck,
                                shape = CircleShape,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                            ) {
                                Text(
                                    stringResource(R.string.action_health_check),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            if (state.bots.isEmpty()) {
                item {
                    VaultlineEmptyState(
                        icon = Icons.Outlined.SmartToy,
                        title = stringResource(R.string.bots_empty_title),
                        body = stringResource(R.string.bots_empty_body),
                    )
                }
            } else {
                itemsIndexed(state.bots, key = { _, it -> it.botId }) { idx, bot ->
                    val pillStatus = when (bot.status) {
                        BotStatus.HEALTHY -> SelfCheckStatus.OK
                        BotStatus.COOLDOWN -> SelfCheckStatus.WARN
                        else -> SelfCheckStatus.FAIL
                    }
                    val statusLabel = when (bot.status) {
                        BotStatus.HEALTHY -> stringResource(R.string.bots_status_active)
                        BotStatus.COOLDOWN -> stringResource(R.string.bots_status_cooldown)
                        BotStatus.DISABLED -> stringResource(R.string.bots_status_disabled)
                        BotStatus.REVOKED -> stringResource(R.string.bots_status_revoked)
                        else -> stringResource(R.string.bots_status_error)
                    }
                    VaultlineSegmentedItem(index = idx, count = state.bots.size) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    bot.username?.let { "@$it" } ?: "bot_${bot.botId}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${bot.rateIntervalMs} ms · burst ${bot.rateBurst} · par ${bot.maxParallel}",
                                    style = MonoNumericStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusPill(statusLabel, pillStatus)
                            IconButton(onClick = { pendingRemove = bot }) {
                                Icon(
                                    Icons.Outlined.Delete,
                                    contentDescription = stringResource(R.string.action_delete),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingRemove?.let { bot ->
        AlertDialog(
            onDismissRequest = { pendingRemove = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            shape = RoundedCornerShape(VaultlineExpressiveShapes.dialog),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.dialog_remove_bot_title)) },
            text = { Text(stringResource(R.string.dialog_remove_bot_body, bot.username ?: "bot_${bot.botId}")) },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveBot(bot.botId)
                        pendingRemove = null
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemove = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

private enum class ChannelFilter { ALL, LINKED_DB, CREATOR, BROADCAST, SUPERGROUP }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelsScreen(
    state: MainUiState,
    onCreateChannel: (String, String, Boolean, Boolean) -> Unit,
    onSelectChannel: (Long) -> Unit,
    onSetIndexChannel: (Long) -> Unit = {},
    onToggleRollover: (ChannelItem, Boolean, Int) -> Unit,
    onOpenScanner: (Long) -> Unit = {},
    onSyncChannels: () -> Unit = {},
    onScanAllChannels: () -> Unit = {},
    onDismissAllReport: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showCreateSheet by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var prefix by remember { mutableStateOf("vaultline") }
    var asIndex by remember { mutableStateOf(false) }
    var makePrimary by remember { mutableStateOf(true) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(ChannelFilter.ALL) }
    var pendingIndexAsPrimary by remember { mutableStateOf<ChannelItem?>(null) }

    val filteredChannels = remember(state.channels, state.channelMeta, filter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        state.channels.filter { ch ->
            val meta = state.channelMeta[ch.channelId]
            val matchesFilter = when (filter) {
                ChannelFilter.ALL -> true
                ChannelFilter.LINKED_DB -> ch.indexedPartCount > 0L || ch.indexedFileCount > 0L
                ChannelFilter.CREATOR -> meta?.isCreator == true
                ChannelFilter.BROADCAST -> meta?.isBroadcast == true
                ChannelFilter.SUPERGROUP -> meta?.isMegagroup == true
            }
            val matchesQuery = q.isEmpty() ||
                ch.title.lowercase().contains(q) ||
                ch.channelId.toString().contains(q) ||
                (meta?.username?.lowercase()?.contains(q) == true)
            matchesFilter && matchesQuery
        }
    }
    val isBusy = state.isSyncingChannels || state.isScanningAllChannels

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 1000.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(VaultlineExpressiveShapes.cardHero),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ExpressiveIconBadge(
                                icon = Icons.Outlined.Radar,
                                tint = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                sizeDp = 42,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    stringResource(R.string.channels_discover_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    stringResource(R.string.channels_discover_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (isBusy) {
                            VaultlineWavyLinearProgressIndicator(progress = 0.55f)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = onSyncChannels,
                                enabled = !isBusy,
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("sync_account_channels_button"),
                            ) {
                                Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (state.isSyncingChannels) stringResource(R.string.channels_syncing)
                                    else stringResource(R.string.channels_sync_action),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            FilledTonalButton(
                                onClick = onScanAllChannels,
                                enabled = !isBusy,
                                shape = CircleShape,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("scan_all_channels_button"),
                            ) {
                                Icon(Icons.Outlined.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (state.isScanningAllChannels) stringResource(R.string.channels_scanning_all)
                                    else stringResource(R.string.channels_scan_all_action),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        FilledTonalButton(
                            onClick = { showCreateSheet = true },
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("channels_open_create_sheet"),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_add_channel))
                        }
                        state.channelSyncStatus?.let { status ->
                            Text(
                                text = status,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        state.channelDiscoveryError?.let { err ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }
                }
            }

            state.lastAllChannelsReport?.let { report ->
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(VaultlineExpressiveShapes.cardStandard),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    stringResource(
                                        R.string.channels_scan_report_title,
                                        report.channelsScanned,
                                        report.channelsDiscovered,
                                        report.totalGroupsFound,
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = onDismissAllReport) {
                                    Icon(
                                        Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.action_cancel),
                                    )
                                }
                            }
                            report.summaries.forEach { summary ->
                                val lineText = if (summary.error != null) {
                                    "${summary.channelTitle}: ${summary.error}"
                                } else {
                                    stringResource(
                                        R.string.channels_scan_report_row,
                                        summary.channelTitle,
                                        summary.groupsFound,
                                        summary.scannedCount,
                                    )
                                }
                                Text(
                                    text = lineText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (summary.error != null) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (state.channels.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(stringResource(R.string.channels_search_hint)) },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_cancel))
                                    }
                                }
                            },
                            singleLine = true,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp)
                                .testTag("channels_search_input"),
                        )
                        val filterItems = buildList {
                            add(FilterPillItem(ChannelFilter.ALL, stringResource(R.string.channels_filter_all, state.channels.size)))
                            add(FilterPillItem(ChannelFilter.LINKED_DB, stringResource(R.string.channels_filter_linked)))
                            if (state.channelMeta.isNotEmpty()) {
                                add(FilterPillItem(ChannelFilter.CREATOR, stringResource(R.string.channels_filter_creator)))
                                add(FilterPillItem(ChannelFilter.BROADCAST, stringResource(R.string.channels_filter_broadcast)))
                                add(FilterPillItem(ChannelFilter.SUPERGROUP, stringResource(R.string.channels_filter_supergroup)))
                            }
                        }
                        VaultlineFilterChipRow(
                            items = filterItems,
                            selected = filter,
                            onSelect = { filter = it },
                        )
                    }
                }
            }

            if (state.channels.isEmpty()) {
                item {
                    VaultlineEmptyState(
                        icon = Icons.Outlined.Dns,
                        title = stringResource(R.string.channels_empty_title),
                        body = stringResource(R.string.channels_empty_body),
                        actionLabel = stringResource(R.string.channels_sync_action),
                        actionIcon = Icons.Outlined.Sync,
                        actionTestTag = "empty_sync_channels_button",
                        onAction = onSyncChannels,
                    )
                }
            } else if (filteredChannels.isEmpty()) {
                item {
                    VaultlineEmptyState(
                        icon = Icons.Outlined.Dns,
                        title = stringResource(R.string.channels_filter_empty_title),
                        body = stringResource(R.string.channels_filter_empty_body),
                    )
                }
            } else {
                itemsIndexed(filteredChannels, key = { _, it -> it.channelId }) { idx, ch ->
                    var threshold by remember(ch.channelId, ch.partLimitThreshold) {
                        mutableFloatStateOf(ch.partLimitThreshold.toFloat())
                    }
                    var rolloverExpanded by remember(ch.channelId) { mutableStateOf(false) }
                    val meta = state.channelMeta[ch.channelId]
                    val accessReady = ch.accessHash != null
                    VaultlineSegmentedItem(
                        index = idx,
                        count = filteredChannels.size,
                        containerColor = if (ch.isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        modifier = Modifier.padding(horizontal = 4.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        ch.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val subMeta = buildString {
                                        append(stringResource(R.string.channels_id_label, ch.channelId))
                                        meta?.username?.takeIf { it.isNotBlank() }?.let { append(" · @$it") }
                                    }
                                    Text(
                                        text = subMeta,
                                        style = MonoNumericStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (ch.isSelected) {
                                    StatusPill(stringResource(R.string.channels_role_primary), SelfCheckStatus.OK)
                                }
                                if (ch.isIndexChannel) {
                                    StatusPill(stringResource(R.string.channels_role_index), SelfCheckStatus.WARN)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                StatusPill(
                                    text = stringResource(if (accessReady) R.string.channels_access_ready else R.string.channels_access_missing),
                                    status = if (accessReady) SelfCheckStatus.OK else SelfCheckStatus.WARN,
                                )
                                if (meta != null) {
                                    if (meta.isCreator) VaultlineTonalBadge(stringResource(R.string.channels_badge_creator))
                                    if (meta.isBroadcast) VaultlineTonalBadge(stringResource(R.string.channels_badge_broadcast))
                                    if (meta.isMegagroup) VaultlineTonalBadge(stringResource(R.string.channels_badge_supergroup))
                                    if (meta.isArchived) VaultlineTonalBadge(stringResource(R.string.channels_badge_archived))
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.channels_indexed_stats,
                                        ch.indexedFileCount,
                                        maxOf(ch.indexedPartCount, ch.partCountEst.toLong()),
                                        Formatters.formatBytes(ch.indexedBytes),
                                    ),
                                    style = MonoNumericStyle,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (!ch.isSelected) {
                                    FilledTonalButton(
                                        onClick = {
                                            if (ch.isIndexChannel) {
                                                pendingIndexAsPrimary = ch
                                            } else {
                                                onSelectChannel(ch.channelId)
                                            }
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("set_primary_channel_${ch.channelId}"),
                                    ) {
                                        Text(
                                            stringResource(R.string.channels_action_set_primary),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (!ch.isIndexChannel) {
                                    FilledTonalButton(
                                        onClick = { onSetIndexChannel(ch.channelId) },
                                        shape = CircleShape,
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            contentColor = MaterialTheme.colorScheme.onSurface,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("set_index_channel_${ch.channelId}"),
                                    ) {
                                        Text(
                                            stringResource(R.string.channels_action_set_index),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Button(
                                    onClick = { onOpenScanner(ch.channelId) },
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("scan_channel_${ch.channelId}"),
                                ) {
                                    Icon(Icons.Outlined.Radar, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        stringResource(R.string.channels_action_open_scanner),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            VaultlineExpandableSection(
                                title = stringResource(R.string.channels_rollover_options),
                                icon = Icons.Outlined.Tune,
                                expanded = rolloverExpanded,
                                onToggle = { rolloverExpanded = !rolloverExpanded },
                                testTag = "channel_rollover_toggle_${ch.channelId}",
                            ) {
                                Text(
                                    "${stringResource(R.string.channels_estimate_label)}: ${ch.partCountEst} / ${threshold.toInt()}",
                                    style = MonoNumericStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        stringResource(R.string.channels_rollover_label),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Switch(
                                        checked = ch.autoRollover,
                                        onCheckedChange = { onToggleRollover(ch, it, threshold.toInt()) },
                                    )
                                }
                                Slider(
                                    value = threshold,
                                    onValueChange = { threshold = it },
                                    onValueChangeFinished = { onToggleRollover(ch, ch.autoRollover, threshold.toInt()) },
                                    valueRange = 10_000f..1_000_000f,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingIndexAsPrimary?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingIndexAsPrimary = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            shape = RoundedCornerShape(VaultlineExpressiveShapes.dialog),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.channels_confirm_index_as_primary_title)) },
            text = { Text(stringResource(R.string.channels_confirm_index_as_primary_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        onSelectChannel(target.channelId)
                        pendingIndexAsPrimary = null
                    },
                ) {
                    Text(stringResource(R.string.channels_confirm_continue))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingIndexAsPrimary = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showCreateSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCreateSheet = false },
            sheetState = sheetState,
            sheetMaxWidth = Dp.Unspecified,
            shape = RoundedCornerShape(
                topStart = VaultlineExpressiveShapes.sheetTop,
                topEnd = VaultlineExpressiveShapes.sheetTop,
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
                    text = stringResource(R.string.channels_create_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.channels_title_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = prefix,
                    onValueChange = { prefix = it },
                    label = { Text(stringResource(R.string.channels_prefix_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.channels_create_role_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                VaultlineConnectedButtonGroup(
                    options = listOf(
                        ConnectedOption(false, stringResource(R.string.channels_create_role_storage), testTag = "create_role_storage"),
                        ConnectedOption(true, stringResource(R.string.channels_create_role_index), testTag = "create_role_index"),
                    ),
                    selected = asIndex,
                    onSelect = { asIndex = it },
                )
                if (!asIndex) {
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.channels_create_make_primary),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        Switch(checked = makePrimary, onCheckedChange = { makePrimary = it })
                    }
                }
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            onCreateChannel(title, prefix, asIndex, !asIndex && makePrimary)
                            title = ""
                            showCreateSheet = false
                        }
                    },
                    enabled = title.isNotBlank(),
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                ) {
                    Text(stringResource(R.string.action_add_channel))
                }
            }
        }
    }
}

@Composable
fun SharesScreen(
    state: MainUiState,
    onRevoke: (String) -> Unit,
    onCopyNotice: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 1000.dp),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Text(
                        stringResource(R.string.shares_v1_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            if (state.shares.isEmpty()) {
                item {
                    VaultlineEmptyState(
                        icon = Icons.Outlined.Link,
                        title = stringResource(R.string.shares_empty_title),
                        body = stringResource(R.string.shares_empty_body),
                    )
                }
            } else {
                itemsIndexed(state.shares, key = { _, it -> it.id }) { idx, share ->
                    VaultlineSegmentedItem(index = idx, count = state.shares.size) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    share.fileName ?: share.fileId,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    share.tokenPreview,
                                    style = MonoCodeStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(share.tokenPreview))
                                    onCopyNotice()
                                },
                            ) {
                                Icon(
                                    Icons.Outlined.ContentCopy,
                                    contentDescription = stringResource(R.string.shares_copy_hash_cd),
                                )
                            }
                            TextButton(
                                onClick = { onRevoke(share.id) },
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.action_revoke))
                            }
                        }
                    }
                }
            }
        }
    }
}
