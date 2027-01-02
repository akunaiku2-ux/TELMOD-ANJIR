/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.screens

/**
 * Layar pembersih cache & izin, konfigurasi proxy, pengaturan tema/keamanan/transfer lengkap sama `LiveThemePreviewCard`, diagnostik self-check (log mentah sekarang ngumpet rapi di accordion), sama editor catatan Markdown dengan floating toolbar bawah. Semuanya udah lepas dari border kaku & label enum mentah biar kerasa tenang dan final.
 */

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import android.widget.Toast
import com.example.deviceBiometricAvailable
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.ui.Formatters
import com.example.ui.MainUiState
import com.example.ui.components.ExpressiveSegmentedBar
import com.example.ui.components.ConnectedOption
import com.example.ui.components.ExpressiveIconBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StorageSegment
import com.example.ui.components.ToolbarActionChip
import com.example.ui.components.VaultlineConnectedButtonGroup
import com.example.ui.components.DesignStylePreviewCard
import com.example.ui.components.FluidSegmentedControl
import com.example.ui.components.isAppleFluid
import com.example.ui.theme.DesignStyle
import com.example.ui.theme.DesignStyleStore
import com.example.ui.theme.LocalDesignStyle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.VaultlineEmptyState
import com.example.ui.components.ExpressiveWriteGateCard
import com.example.ui.components.VaultIcons
import com.example.ui.components.WriteGateConfirmDialog
import com.example.ui.components.WriteGateScopeRow
import com.example.ui.components.VaultlineExpandableSection
import com.example.ui.components.VaultlineHorizontalFloatingToolbar
import com.example.ui.components.VaultlineSegmentedItem
import com.example.ui.components.ExpressiveTonalButton
import com.example.ui.components.ExpressiveStatusPill
import com.example.ui.components.ExpressiveBadgeTone
import com.example.ui.theme.ExpressiveRadii
import com.example.ui.components.fluidCardShape
import com.example.ui.components.fluidControlShape
import com.example.ui.components.fluidGroupedShape
import com.example.ui.components.fluidSheetShape
import com.example.ui.components.fluidTagShape
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.StatusWarnColor
import com.example.ui.theme.VaultlineExpressiveShapes
import com.example.ui.components.fluidDialogRadius
import com.example.ui.components.fluidExpressiveRadius
import com.example.ui.theme.swatchesFor
import vaultline.model.AccentPalette
import vaultline.model.AppSettingsSnapshot
import vaultline.client.WriteScope
import vaultline.model.CacheCategory
import vaultline.model.ColorStyle
import vaultline.model.FileOpenMode
import vaultline.model.ProxyItem
import vaultline.model.ProxyKind
import vaultline.model.SelfCheckStatus
import vaultline.model.ThemeMode
import vaultline.model.Uuids
import vaultline.tl.TL_LAYER

@Composable
fun CleanerPermissionsScreen(
    state: MainUiState,
    onClearCache: (Set<CacheCategory>) -> Unit,
    onClearAllCache: () -> Unit = { onClearCache(CacheCategory.entries.toSet()) },
    onUpdateSettings: ((AppSettingsSnapshot) -> AppSettingsSnapshot) -> Unit = {},
    onPushToggle: (Boolean) -> Unit = {},
    onClearChatMediaCache: () -> Unit = {},
    onChatCacheStats: () -> Pair<Long, Int> = { 0L to 0 },
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val stats = state.cacheStats
    val s = state.settings
    var showClearAllConfirm by remember { mutableStateOf(false) }
    var customMibText by remember(s.cacheMaxMib) { mutableStateOf(s.cacheMaxMib.toString()) }

    fun readNotifEnabled() = NotificationManagerCompat.from(context).areNotificationsEnabled()
    fun readIgnoringBattery(): Boolean {
        val pm = context.getSystemService(PowerManager::class.java)
        return pm?.isIgnoringBatteryOptimizations(context.packageName) ?: false
    }

    var notifEnabled by remember { mutableStateOf(readNotifEnabled()) }
    var batteryUnrestricted by remember { mutableStateOf(readIgnoringBattery()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifEnabled = readNotifEnabled()
                batteryUnrestricted = readIgnoringBattery()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val mediaBytes = stats?.categoryBytes?.get(CacheCategory.MEDIA) ?: 0L
    val thumbBytes = stats?.categoryBytes?.get(CacheCategory.THUMBNAIL) ?: 0L
    val docsBytes = stats?.categoryBytes?.get(CacheCategory.DOCS) ?: 0L
    val partialBytes = (stats?.categoryBytes?.get(CacheCategory.PARTIAL) ?: 0L) + (stats?.orphanSpoolBytes ?: 0L)
    val logBytes = stats?.categoryBytes?.get(CacheCategory.LOG) ?: 0L
    val pinnedBytes = stats?.pinnedBytes ?: 0L
    val totalReclaimable = stats?.totalReclaimableBytes ?: (mediaBytes + thumbBytes + docsBytes + partialBytes + logBytes)
    val barTotal = (totalReclaimable + pinnedBytes).coerceAtLeast(1L).toFloat()

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 1000.dp).imePadding(),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { SectionHeader(stringResource(R.string.cache_section_title)) }
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(fluidExpressiveRadius(VaultlineExpressiveShapes.cardHero)),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ExpressiveIconBadge(
                                icon = Icons.Outlined.CleaningServices,
                                tint = MaterialTheme.colorScheme.primary,
                                                                sizeDp = 42,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${stringResource(R.string.cleaner_reclaimable)}: ${Formatters.formatBytes(totalReclaimable)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    stringResource(R.string.cache_free_storage, Formatters.formatBytes(stats?.freeStorageBytes ?: 0L)),
                                    style = MonoNumericStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        ExpressiveSegmentedBar(
                            segments = listOf(
                                StorageSegment(mediaBytes.toFloat() / barTotal, MaterialTheme.colorScheme.primary),
                                StorageSegment(thumbBytes.toFloat() / barTotal, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)),
                                StorageSegment(docsBytes.toFloat() / barTotal, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)),
                                StorageSegment(partialBytes.toFloat() / barTotal, StatusWarnColor),
                                StorageSegment(logBytes.toFloat() / barTotal, MaterialTheme.colorScheme.outline),
                            ),
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        )

                        Text(
                            stringResource(R.string.cache_db_never_deleted),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                        CacheCategoryRow(
                            label = stringResource(R.string.cache_cat_media),
                            bytes = mediaBytes,
                            color = MaterialTheme.colorScheme.primary,
                            onClear = { onClearCache(setOf(CacheCategory.MEDIA)) },
                            testTag = "cache_clear_media",
                        )
                        CacheCategoryRow(
                            label = stringResource(R.string.cache_cat_thumb),
                            bytes = thumbBytes,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            onClear = { onClearCache(setOf(CacheCategory.THUMBNAIL)) },
                            testTag = "cache_clear_thumb",
                        )
                        CacheCategoryRow(
                            label = stringResource(R.string.cache_cat_docs),
                            bytes = docsBytes,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            onClear = { onClearCache(setOf(CacheCategory.DOCS)) },
                            testTag = "cache_clear_docs",
                        )
                        CacheCategoryRow(
                            label = stringResource(R.string.cache_cat_partial),
                            bytes = partialBytes,
                            color = StatusWarnColor,
                            onClear = { onClearCache(setOf(CacheCategory.PARTIAL)) },
                            testTag = "cache_clear_partial",
                        )
                        CacheCategoryRow(
                            label = stringResource(R.string.cache_cat_logs),
                            bytes = logBytes,
                            color = MaterialTheme.colorScheme.outline,
                            onClear = { onClearCache(setOf(CacheCategory.LOG)) },
                            testTag = "cache_clear_logs",
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.cache_cat_pinned),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                Formatters.formatBytes(pinnedBytes),
                                style = MonoNumericStyle,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        Button(
                            onClick = { showClearAllConfirm = true },
                            shape = fluidControlShape(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("cleaner_clear_button"),
                        ) {
                            Text(stringResource(R.string.cache_clear_all))
                        }
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(fluidExpressiveRadius(VaultlineExpressiveShapes.cardStandard)),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            stringResource(R.string.cache_total_limit),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        val presets = listOf(256, 512, 1024, 2048, 4096, 8192, 16384)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(presets) { mib ->
                                val label = if (mib >= 1024) "${mib / 1024} GiB" else "$mib MiB"
                                FilterChip(
                                    selected = !s.cacheUnlimited && s.cacheMaxMib == mib,
                                    onClick = {
                                        onUpdateSettings { it.copy(cacheUnlimited = false, cacheMaxMib = mib) }
                                    },
                                    label = { Text(label) },
                                )
                            }
                            item {
                                FilterChip(
                                    selected = s.cacheUnlimited,
                                    onClick = { onUpdateSettings { it.copy(cacheUnlimited = true) } },
                                    label = { Text(stringResource(R.string.cache_unlimited)) },
                                    modifier = Modifier.testTag("cache_unlimited_chip"),
                                )
                            }
                        }
                        if (!s.cacheUnlimited) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = customMibText,
                                    onValueChange = { raw ->
                                        val digits = raw.filter { it.isDigit() }
                                        customMibText = digits
                                        val parsed = digits.toIntOrNull()
                                        if (parsed != null && parsed >= 64) {
                                            onUpdateSettings { it.copy(cacheMaxMib = parsed.coerceAtMost(65536)) }
                                        }
                                    },
                                    label = { Text(stringResource(R.string.cache_custom_mib)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = fluidControlShape(),
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    "${s.cacheMaxMib} MiB",
                                    style = MonoNumericStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                        Text("${stringResource(R.string.cache_media_limit)}: ${s.cacheMediaMaxMib} MiB", style = MonoNumericStyle)
                        Slider(
                            value = s.cacheMediaMaxMib.toFloat().coerceIn(128f, 8192f),
                            onValueChange = { v -> onUpdateSettings { it.copy(cacheMediaMaxMib = v.toInt()) } },
                            valueRange = 128f..8192f,
                        )
                        Text("${stringResource(R.string.cache_thumb_limit)}: ${s.cacheThumbMaxMib} MiB", style = MonoNumericStyle)
                        Slider(
                            value = s.cacheThumbMaxMib.toFloat().coerceIn(64f, 2048f),
                            onValueChange = { v -> onUpdateSettings { it.copy(cacheThumbMaxMib = v.toInt()) } },
                            valueRange = 64f..2048f,
                        )
                        Text("${stringResource(R.string.cache_doc_limit)}: ${s.cacheDocMaxMib} MiB", style = MonoNumericStyle)
                        Slider(
                            value = s.cacheDocMaxMib.toFloat().coerceIn(64f, 2048f),
                            onValueChange = { v -> onUpdateSettings { it.copy(cacheDocMaxMib = v.toInt()) } },
                            valueRange = 64f..2048f,
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                        SettingToggle(stringResource(R.string.cache_auto_clear_stream), s.clearStreamCacheOnClose) { v ->
                            onUpdateSettings { it.copy(clearStreamCacheOnClose = v) }
                        }
                        SettingToggle(stringResource(R.string.cache_keep_thumbs), s.keepThumbnailsWhenFull) { v ->
                            onUpdateSettings { it.copy(keepThumbnailsWhenFull = v) }
                        }
                        SettingToggle(stringResource(R.string.cache_auto_clear_switch), s.autoClearCacheOnAccountSwitch) { v ->
                            onUpdateSettings { it.copy(autoClearCacheOnAccountSwitch = v) }
                        }
                        SettingToggle(stringResource(R.string.cache_auto_clear_pins_switch), s.autoClearPinsOnAccountSwitch) { v ->
                            onUpdateSettings { it.copy(autoClearPinsOnAccountSwitch = v) }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                        // Stage 4: notifikasi push opsional (Firebase-Free) + cache media chat.
                        Text(
                            stringResource(R.string.chat_s4_push_title),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            stringResource(R.string.chat_s4_push_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        SettingToggle(
                            label = if (state.chatPushEnabled) {
                                stringResource(R.string.chat_s4_push_disable)
                            } else {
                                stringResource(R.string.chat_s4_push_enable)
                            },
                            checked = state.chatPushEnabled,
                        ) { v -> onPushToggle(v) }
                        state.chatPushError?.let { errorText ->
                            Text(
                                text = stringResource(R.string.chat_s4_push_failed) + ": " + errorText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        state.chatPushEndpointPreview?.let { preview ->
                            Text(
                                text = stringResource(R.string.chat_s4_push_endpoint) +
                                    ": " + preview + "…",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                        Text(
                            stringResource(R.string.chat_s4_cache_title),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            stringResource(R.string.chat_s4_cache_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        var chatCacheInfo by remember { mutableStateOf<Pair<Long, Int>?>(null) }
                        LaunchedEffect(Unit) {
                            chatCacheInfo = runCatching { onChatCacheStats() }.getOrNull()
                        }
                        if (chatCacheInfo != null) {
                            Text(
                                text = stringResource(R.string.chat_s4_cache_size) + ": " +
                                    Formatters.formatBytes(chatCacheInfo!!.first) +
                                    " (" + chatCacheInfo!!.second.toString() + ")",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = {
                                onClearChatMediaCache()
                                chatCacheInfo = null
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.chat_s4_cache_clear))
                        }

                    }
                }
            }

            item { SectionHeader(stringResource(R.string.permissions_title)) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    VaultlineSegmentedItem(index = 0, count = 2) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ExpressiveIconBadge(
                                icon = Icons.Outlined.NotificationsActive,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                sizeDp = 38,
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    stringResource(R.string.perm_notifications),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                StatusPill(
                                    text = stringResource(if (notifEnabled) R.string.perm_granted else R.string.perm_restricted),
                                    status = if (notifEnabled) SelfCheckStatus.OK else SelfCheckStatus.WARN,
                                )
                            }
                            FilledTonalButton(
                                onClick = {
                                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    }
                                    runCatching { context.startActivity(intent) }
                                        .onFailure {
                                            val fallback = Intent(
                                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                Uri.fromParts("package", context.packageName, null),
                                            )
                                            runCatching { context.startActivity(fallback) }
                                        }
                                },
                                shape = fluidControlShape(),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.perm_open_settings))
                            }
                        }
                    }
                    VaultlineSegmentedItem(index = 1, count = 2) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                ExpressiveIconBadge(
                                    icon = Icons.Outlined.BatteryAlert,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    sizeDp = 38,
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        stringResource(R.string.perm_battery),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    StatusPill(
                                        text = stringResource(if (batteryUnrestricted) R.string.perm_granted else R.string.perm_restricted),
                                        status = if (batteryUnrestricted) SelfCheckStatus.OK else SelfCheckStatus.WARN,
                                    )
                                }
                                FilledTonalButton(
                                    onClick = {
                                        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                        runCatching { context.startActivity(intent) }
                                            .onFailure {
                                                val fallback = Intent(
                                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                    Uri.fromParts("package", context.packageName, null),
                                                )
                                                runCatching { context.startActivity(fallback) }
                                            }
                                    },
                                    shape = fluidControlShape(),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(stringResource(R.string.perm_open_settings))
                                }
                            }
                            Text(
                                stringResource(R.string.permissions_oem_guide),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showClearAllConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAllConfirm = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            shape = RoundedCornerShape(fluidDialogRadius()),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.cache_clear_all_title)) },
            text = { Text(stringResource(R.string.cache_clear_all_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showClearAllConfirm = false
                        onClearAllCache()
                    },
                    shape = fluidControlShape(),
                    modifier = Modifier.testTag("cache_clear_all_confirm"),
                ) {
                    Text(stringResource(R.string.cache_clear_all))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun CacheCategoryRow(
    label: String,
    bytes: Long,
    color: Color,
    onClear: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                Formatters.formatBytes(bytes),
                style = MonoNumericStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ExpressiveTonalButton(
            text = stringResource(R.string.cache_clear_one),
            onClick = onClear,
            enabled = bytes > 0L,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
fun ProxiesScreen(
    state: MainUiState,
    onUpsert: (ProxyItem, String?) -> Unit,
    onDelete: (String) -> Unit,
    onProbe: (ProxyItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    var label by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("1080") }
    var username by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var showSecret by remember { mutableStateOf(false) }
    var setActive by remember { mutableStateOf(true) }
    var kind by remember { mutableStateOf(ProxyKind.SOCKS5) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 1000.dp).imePadding(),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(fluidExpressiveRadius(VaultlineExpressiveShapes.cardHero)),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ExpressiveIconBadge(
                                icon = Icons.Outlined.VpnKey,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                sizeDp = 40,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                stringResource(R.string.tool_proxies),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        VaultlineConnectedButtonGroup(
                            options = ProxyKind.entries.map { k ->
                                ConnectedOption(k, k.name)
                            },
                            selected = kind,
                            onSelect = { kind = it },
                        )
                        OutlinedTextField(
                            value = label,
                            onValueChange = { label = it },
                            label = { Text(stringResource(R.string.proxy_label_field)) },
                            singleLine = true,
                            shape = fluidControlShape(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = host,
                                onValueChange = { host = it },
                                label = { Text(stringResource(R.string.proxy_host_field)) },
                                singleLine = true,
                                shape = fluidControlShape(),
                                modifier = Modifier.weight(2f).testTag("proxy_host_input"),
                            )
                            OutlinedTextField(
                                value = port,
                                onValueChange = { port = it },
                                label = { Text(stringResource(R.string.proxy_port_field)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = fluidControlShape(),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            label = { Text(stringResource(R.string.proxy_username_label)) },
                            singleLine = true,
                            shape = fluidControlShape(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = secret,
                            onValueChange = { secret = it },
                            label = { Text(stringResource(R.string.proxy_secret_label)) },
                            singleLine = true,
                            shape = fluidControlShape(),
                            visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = if (showSecret) KeyboardType.Text else KeyboardType.Password,
                                autoCorrectEnabled = false,
                            ),
                            trailingIcon = {
                                IconButton(onClick = { showSecret = !showSecret }) {
                                    Icon(
                                        imageVector = if (showSecret) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = stringResource(R.string.proxy_secret_label),
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SettingToggle(stringResource(R.string.proxy_set_active), setActive) { setActive = it }
                        Button(
                            onClick = {
                                val p = port.toIntOrNull()?.coerceIn(1, 65535) ?: 1080
                                if (host.isNotBlank()) {
                                    onUpsert(
                                        ProxyItem(
                                            id = Uuids.randomString(),
                                            label = label.ifBlank { host.trim() },
                                            kind = kind,
                                            host = host.trim(),
                                            port = p,
                                            username = username.trim().ifBlank { null },
                                            isActive = setActive,
                                        ),
                                        secret.trim().ifBlank { null },
                                    )
                                    label = ""
                                    host = ""
                                    username = ""
                                    secret = ""
                                }
                            },
                            enabled = host.isNotBlank(),
                            shape = fluidControlShape(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("proxy_add_button"),
                        ) {
                            Text(stringResource(R.string.action_add_proxy))
                        }
                    }
                }
            }

            state.lastProbeResult?.let { probe ->
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = fluidCardShape(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (probe.reachable) {
                                    stringResource(R.string.proxy_reachable, probe.latencyMs ?: 0L)
                                } else {
                                    "${stringResource(R.string.proxy_unreachable)}${probe.errorMessage?.let { " · $it" } ?: ""}"
                                },
                                style = MonoNumericStyle,
                                modifier = Modifier.weight(1f),
                            )
                            StatusPill(
                                text = if (probe.reachable) stringResource(R.string.status_ok) else stringResource(R.string.status_fail),
                                status = if (probe.reachable) SelfCheckStatus.OK else SelfCheckStatus.FAIL,
                            )
                        }
                    }
                }
            }

            if (state.proxies.isEmpty()) {
                item {
                    VaultlineEmptyState(
                        icon = Icons.Outlined.VpnKey,
                        title = stringResource(R.string.proxies_empty_title),
                        body = stringResource(R.string.proxies_empty_body),
                    )
                }
            } else {
                itemsIndexed(state.proxies, key = { _, p -> p.id }) { idx, proxy ->
                    VaultlineSegmentedItem(index = idx, count = state.proxies.size) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(proxy.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    if (proxy.isActive) {
                                        StatusPill(stringResource(R.string.status_ok), SelfCheckStatus.OK)
                                    }
                                }
                                Text(
                                    "${proxy.kind.name} · ${proxy.host}:${proxy.port}" +
                                        (proxy.username?.let { " · $it" } ?: "") +
                                        (proxy.lastLatencyMs?.let { " · ${it}ms" } ?: ""),
                                    style = MonoCodeStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            FilledTonalButton(
                                onClick = { onProbe(proxy) },
                                shape = fluidControlShape(),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.action_probe))
                            }
                            IconButton(onClick = { onDelete(proxy.id) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.action_delete))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    state: MainUiState,
    onUpdate: ((AppSettingsSnapshot) -> AppSettingsSnapshot) -> Unit,
    onExportConfig: (passphrase: CharArray, includeProxies: Boolean, onReady: (ByteArray) -> Unit) -> Unit = { _, _, _ -> },
    onImportConfig: (blob: ByteArray, passphrase: CharArray) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val s = state.settings
    val context = LocalContext.current
    val resources = LocalResources.current
    val haptic = LocalHapticFeedback.current
    val designStyle by DesignStyleStore.style.collectAsStateWithLifecycle()
    var pendingUnlockScope by remember { mutableStateOf<WriteScope?>(null) }

    fun applyScopeLocked(scope: WriteScope, locked: Boolean) {
        onUpdate { cur ->
            when (scope) {
                WriteScope.DRIVE -> cur.copy(readOnlyMode = locked)
                WriteScope.CHAT -> cur.copy(chatWriteLocked = locked)
            }
        }
    }

    // Pola gerbang bersama dengan tab Chat: terkunci -> dialog konfirmasi
    // eksplisit; terbuka -> kunci langsung + haptic. Satu sumber kebenaran.
    fun toggleScope(scope: WriteScope) {
        val locked = when (scope) {
            WriteScope.DRIVE -> s.readOnlyMode
            WriteScope.CHAT -> s.chatWriteLocked
        }
        if (locked) {
            pendingUnlockScope = scope
        } else {
            applyScopeLocked(scope, locked = true)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 1000.dp).imePadding(),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { SectionHeader(stringResource(R.string.settings_appearance_section)) }
            item { LiveThemePreviewCard(s = s) }
            // Theme Studio: dua kartu pratinjau skematik berdampingan supaya
            // beda struktural kedua gaya kelihatan sebelum dipilih.
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DesignStylePreviewCard(
                        style = DesignStyle.MATERIAL_EXPRESSIVE,
                        selected = designStyle == DesignStyle.MATERIAL_EXPRESSIVE,
                        onSelect = { DesignStyleStore.set(context, DesignStyle.MATERIAL_EXPRESSIVE) },
                        label = stringResource(R.string.settings_design_material_expressive),
                        testTag = "design_preview_material",
                        modifier = Modifier.weight(1f),
                    )
                    DesignStylePreviewCard(
                        style = DesignStyle.APPLE_FLUID,
                        selected = designStyle == DesignStyle.APPLE_FLUID,
                        onSelect = { DesignStyleStore.set(context, DesignStyle.APPLE_FLUID) },
                        label = stringResource(R.string.settings_design_apple_fluid),
                        testTag = "design_preview_apple_fluid",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(fluidExpressiveRadius(VaultlineExpressiveShapes.cardHero)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                stringResource(R.string.settings_design_style),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (isAppleFluid()) {
                                FluidSegmentedControl(
                                    labels = listOf(
                                        stringResource(R.string.settings_design_material_expressive),
                                        stringResource(R.string.settings_design_apple_fluid),
                                    ),
                                    selectedIndex = if (designStyle == DesignStyle.APPLE_FLUID) 1 else 0,
                                    onSelect = { idx ->
                                        DesignStyleStore.set(
                                            context,
                                            if (idx == 1) DesignStyle.APPLE_FLUID else DesignStyle.MATERIAL_EXPRESSIVE,
                                        )
                                    },
                                    modifier = Modifier.testTag("design_style_fluid_segmented"),
                                )
                            } else {
                                VaultlineConnectedButtonGroup(
                                    options = listOf(
                                        ConnectedOption(DesignStyle.MATERIAL_EXPRESSIVE, stringResource(R.string.settings_design_material_expressive), testTag = "design_style_material"),
                                        ConnectedOption(DesignStyle.APPLE_FLUID, stringResource(R.string.settings_design_apple_fluid), testTag = "design_style_apple"),
                                    ),
                                    selected = designStyle,
                                    onSelect = { style -> DesignStyleStore.set(context, style) },
                                )
                            }
                            Text(
                                text = stringResource(R.string.settings_design_style_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ExpressiveIconBadge(
                                icon = Icons.Outlined.Palette,
                                tint = MaterialTheme.colorScheme.primary,
                                                                sizeDp = 40,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                stringResource(R.string.settings_theme),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        VaultlineConnectedButtonGroup(
                            options = listOf(
                                ConnectedOption(ThemeMode.SYSTEM, stringResource(R.string.settings_theme_system), testTag = "theme_mode_system"),
                                ConnectedOption(ThemeMode.LIGHT, stringResource(R.string.settings_theme_light), testTag = "theme_mode_light"),
                                ConnectedOption(ThemeMode.DARK, stringResource(R.string.settings_theme_dark), testTag = "theme_mode_dark"),
                                ConnectedOption(ThemeMode.AMOLED, stringResource(R.string.settings_theme_amoled), testTag = "theme_mode_amoled"),
                            ),
                            selected = s.themeMode,
                            onSelect = { mode -> onUpdate { it.copy(themeMode = mode) } },
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.settings_accent_palette),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                stringResource(R.string.settings_palette_count, AccentPalette.entries.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AccentPalette.entries.chunked(2).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    rowItems.forEach { palette ->
                                        val sw = swatchesFor(palette)
                                        val selected = !s.dynamicColor && s.accentPalette == palette
                                        val label = stringResource(paletteLabelRes(palette))
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .clip(fluidCardShape())
                                                .clickable { onUpdate { it.copy(accentPalette = palette, dynamicColor = false) } }
                                                .semantics { contentDescription = label }
                                                .testTag("accent_${palette.name.lowercase()}"),
                                            shape = fluidCardShape(),
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(sw.previewSwatch),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.BottomEnd)
                                                            .padding(2.dp)
                                                            .size(7.dp)
                                                            .clip(CircleShape)
                                                            .background(sw.previewSecondary),
                                                    )
                                                    if (selected) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.Check,
                                                            contentDescription = null,
                                                            tint = Color.White,
                                                            modifier = Modifier.size(13.dp),
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                    if (rowItems.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                stringResource(R.string.settings_color_style),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            VaultlineConnectedButtonGroup(
                                options = ColorStyle.entries.map { style ->
                                    ConnectedOption(
                                        value = style,
                                        label = stringResource(colorStyleLabelRes(style)),
                                        testTag = "color_style_${style.name.lowercase()}",
                                    )
                                },
                                selected = s.colorStyle,
                                onSelect = { style -> onUpdate { it.copy(colorStyle = style, dynamicColor = false) } },
                            )
                            Text(
                                text = stringResource(colorStyleDescRes(s.colorStyle)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            SettingToggle(stringResource(R.string.settings_dynamic_color), s.dynamicColor) { v ->
                                onUpdate { it.copy(dynamicColor = v) }
                            }
                            Text(
                                text = stringResource(R.string.settings_dynamic_color_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Text(
                            stringResource(R.string.settings_language),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        VaultlineConnectedButtonGroup(
                            options = listOf(
                                ConnectedOption("in", "Bahasa Indonesia", testTag = "lang_id"),
                                ConnectedOption("en", "English", testTag = "lang_en"),
                            ),
                            selected = s.languageTag,
                            onSelect = { tag -> onUpdate { it.copy(languageTag = tag) } },
                        )
                    }
                }
            }

            item { SectionHeader(stringResource(R.string.settings_security_section)) }
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(fluidExpressiveRadius(VaultlineExpressiveShapes.cardStandard)),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
                            ExpressiveIconBadge(
                                icon = Icons.Outlined.Security,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                sizeDp = 38,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                stringResource(R.string.settings_security_section),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        SettingToggle(stringResource(R.string.settings_biometric), s.biometricLockEnabled) { v ->
                            if (v && !deviceBiometricAvailable(context)) {
                                Toast.makeText(context, resources.getString(R.string.msg_biometric_unavailable), Toast.LENGTH_LONG).show()
                            } else {
                                onUpdate { it.copy(biometricLockEnabled = v) }
                            }
                        }
                        SettingToggle(stringResource(R.string.settings_flag_secure), s.flagSecureEnabled) { v -> onUpdate { it.copy(flagSecureEnabled = v) } }
                        SettingToggle(stringResource(R.string.settings_doc_provider), s.driveProviderEnabled) { v -> onUpdate { it.copy(driveProviderEnabled = v) } }
                        SettingToggle(stringResource(R.string.settings_randomize_names), s.randomizeNames) { v -> onUpdate { it.copy(randomizeNames = v) } }
                        SettingToggle(stringResource(R.string.settings_sntp), s.sntpEnabled) { v -> onUpdate { it.copy(sntpEnabled = v) } }
                        SettingToggle(stringResource(R.string.settings_allow_user_worker), s.allowUserAsWorker) { v -> onUpdate { it.copy(allowUserAsWorker = v) } }
                        WriteGateScopeRow(
                            title = stringResource(R.string.settings_drive_write_title),
                            description = stringResource(R.string.settings_drive_write_desc),
                            icon = Icons.Outlined.CloudUpload,
                            locked = s.readOnlyMode,
                            onToggle = { toggleScope(WriteScope.DRIVE) },
                            testTag = "settings_drive_gate_row",
                        )
                        WriteGateScopeRow(
                            title = stringResource(R.string.settings_chat_write_title),
                            description = stringResource(R.string.settings_chat_write_desc),
                            icon = VaultIcons.Chat,
                            locked = s.chatWriteLocked,
                            onToggle = { toggleScope(WriteScope.CHAT) },
                            testTag = "settings_chat_gate_row",
                        )
                    }
                }
            }

            item {
                // Banner kontekstual di zona keamanan: state gerbang tulis dibaca langsung
                // dari AppSettingsSnapshot.readOnlyMode — setting yang sama dengan yang
                // dibaca DriveEngine.readOnlyProvider untuk memblokir pemanggilan tulis.
                ExpressiveWriteGateCard(
                    readOnly = s.readOnlyMode,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item { SectionHeader(stringResource(R.string.settings_transfers_section)) }
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(fluidExpressiveRadius(VaultlineExpressiveShapes.cardStandard)),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
                            ExpressiveIconBadge(
                                icon = Icons.Outlined.Speed,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                sizeDp = 38,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                stringResource(R.string.settings_transfers_section),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text("${stringResource(R.string.settings_part_size)}: ${s.partSizeMib} MiB", style = MonoNumericStyle)
                        Slider(value = s.partSizeMib.toFloat(), onValueChange = { v -> onUpdate { it.copy(partSizeMib = v.toInt()) } }, valueRange = 64f..2000f)
                        Text("${stringResource(R.string.settings_upload_threads)}: ${s.uploadThreads}", style = MonoNumericStyle)
                        Slider(value = s.uploadThreads.toFloat(), onValueChange = { v -> onUpdate { it.copy(uploadThreads = v.toInt()) } }, valueRange = 1f..16f)
                        Text("${stringResource(R.string.settings_parallel_files)}: ${s.parallelFiles}", style = MonoNumericStyle)
                        Slider(value = s.parallelFiles.toFloat(), onValueChange = { v -> onUpdate { it.copy(parallelFiles = v.toInt()) } }, valueRange = 1f..6f)
                        Text("${stringResource(R.string.settings_cache_max)}: ${if (s.cacheUnlimited) stringResource(R.string.cache_unlimited) else "${s.cacheMaxMib} MiB"}", style = MonoNumericStyle)
                        Slider(value = s.cacheMaxMib.toFloat().coerceIn(256f, 8192f), onValueChange = { v -> onUpdate { it.copy(cacheUnlimited = false, cacheMaxMib = v.toInt()) } }, valueRange = 256f..8192f)
                        Text("${stringResource(R.string.settings_purge_grace)}: ${s.purgeGraceHours}h", style = MonoNumericStyle)
                        Slider(value = s.purgeGraceHours.toFloat(), onValueChange = { v -> onUpdate { it.copy(purgeGraceHours = v.toInt()) } }, valueRange = 1f..168f)

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                        Text(
                            stringResource(R.string.open_mode_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        VaultlineConnectedButtonGroup(
                            options = listOf(
                                ConnectedOption(FileOpenMode.IN_APP, stringResource(R.string.open_mode_in_app), testTag = "open_mode_in_app"),
                                ConnectedOption(FileOpenMode.ASK, stringResource(R.string.open_mode_ask), testTag = "open_mode_ask"),
                            ),
                            selected = s.fileOpenMode,
                            onSelect = { mode -> onUpdate { it.copy(fileOpenMode = mode) } },
                        )
                        SettingToggle(stringResource(R.string.cache_auto_clear_switch), s.autoClearCacheOnAccountSwitch) { v ->
                            onUpdate { it.copy(autoClearCacheOnAccountSwitch = v) }
                        }
                    }
                }
            }
            item {
                EncryptedConfigCard(
                    onExportConfig = onExportConfig,
                    onImportConfig = onImportConfig,
                )
            }
        }
    }

    pendingUnlockScope?.let { scope ->
        WriteGateConfirmDialog(
            scope = scope,
            driveLocked = s.readOnlyMode,
            chatLocked = s.chatWriteLocked,
            onConfirmUnlock = {
                applyScopeLocked(scope, locked = false)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                pendingUnlockScope = null
            },
            onDismiss = { pendingUnlockScope = null },
        )
    }
}

@Composable
private fun SettingToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        )
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun DiagnosticsAboutScreen(
    state: MainUiState,
    onRunSelfCheck: () -> Unit,
    onExportLogs: () -> Unit,
    onClearLogs: () -> Unit,
    onCopyNotice: () -> Unit,
    onToggleTestDc: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    var showRawLogs by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 1000.dp),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(fluidExpressiveRadius(VaultlineExpressiveShapes.cardHero)),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.diag_summary_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Button(
                                onClick = onRunSelfCheck,
                                shape = fluidControlShape(),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("diag_self_check_button"),
                            ) {
                                Text(
                                    stringResource(R.string.action_run_self_check),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            FilledTonalButton(
                                onClick = onExportLogs,
                                shape = fluidControlShape(),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("diag_export_logs_button"),
                            ) {
                                Text(
                                    stringResource(R.string.action_export_logs),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            itemsIndexed(state.selfChecks, key = { _, item -> item.key }) { idx, item ->
                VaultlineSegmentedItem(index = idx, count = state.selfChecks.size) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.key, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(item.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val statusText = when (item.status) {
                            SelfCheckStatus.OK -> stringResource(R.string.status_ok)
                            SelfCheckStatus.WARN -> stringResource(R.string.importer_verdict_warnings)
                            SelfCheckStatus.FAIL -> stringResource(R.string.status_fail)
                        }
                        StatusPill(statusText, item.status)
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(fluidExpressiveRadius(VaultlineExpressiveShapes.cardStandard)),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            stringResource(R.string.diag_env_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.auth_use_test_dc),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f).padding(end = 12.dp),
                            )
                            Switch(
                                checked = state.authState.useTestDc,
                                onCheckedChange = onToggleTestDc,
                                modifier = Modifier.testTag("diag_test_dc_switch"),
                            )
                        }
                        Text(
                            stringResource(R.string.diag_env_test_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(fluidExpressiveRadius(VaultlineExpressiveShapes.cardStandard)),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ExpressiveIconBadge(
                                icon = Icons.Outlined.Info,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                sizeDp = 38,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                stringResource(R.string.about_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(
                            "TL Layer $TL_LAYER · ABI ${Build.SUPPORTED_ABIS.joinToString()} · Apache-2.0",
                            style = MonoCodeStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            stringResource(R.string.about_clean_room),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            stringResource(R.string.about_disclaimer),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            }

            item {
                VaultlineExpandableSection(
                    title = stringResource(R.string.diag_logs_title),
                    subtitle = stringResource(R.string.diag_logs_subtitle),
                    icon = Icons.Outlined.Terminal,
                    expanded = showRawLogs,
                    onToggle = { showRawLogs = !showRawLogs },
                    testTag = "diag_raw_logs_toggle",
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        FilledTonalButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(state.logLines.joinToString("\n")))
                                onCopyNotice()
                            },
                            enabled = state.logLines.isNotEmpty(),
                            shape = fluidControlShape(),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("diag_copy_logs_button"),
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_copy_logs))
                        }
                        FilledTonalButton(
                            onClick = onClearLogs,
                            enabled = state.logLines.isNotEmpty(),
                            shape = fluidControlShape(),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("diag_clear_logs_button"),
                        ) {
                            Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_clear_logs))
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            state.logLines.takeLast(60).forEach { line ->
                                Text(
                                    line,
                                    style = MonoCodeStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NoteEditorScreen(
    state: MainUiState,
    onDraftChange: (String, String) -> Unit,
    onTogglePreview: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    onConfirmDiscard: () -> Unit = {},
    onDismissDiscard: () -> Unit = {},
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp)
                .padding(top = 12.dp, bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = state.activeNoteName,
                onValueChange = { onDraftChange(it, state.activeNoteContent) },
                label = { Text(stringResource(R.string.note_filename_label)) },
                singleLine = true,
                shape = fluidControlShape(),
                modifier = Modifier.fillMaxWidth().testTag("note_filename_input"),
            )
            if (state.isNotePreviewMode) {
                Surface(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = fluidSheetShape(),
                ) {
                    Text(
                        state.activeNoteContent,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.verticalScroll(rememberScrollState()).padding(18.dp),
                    )
                }
            } else {
                OutlinedTextField(
                    value = state.activeNoteContent,
                    onValueChange = { onDraftChange(state.activeNoteName, it) },
                    label = { Text(stringResource(R.string.note_content_label)) },
                    shape = fluidSheetShape(),
                    modifier = Modifier.fillMaxWidth().weight(1f).testTag("note_content_input"),
                )
            }
        }

        VaultlineHorizontalFloatingToolbar(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp),
        ) {
            ToolbarActionChip(
                icon = if (state.isNotePreviewMode) Icons.Outlined.Edit else Icons.Outlined.Visibility,
                label = stringResource(if (state.isNotePreviewMode) R.string.note_edit_mode else R.string.note_preview_mode),
                onClick = onTogglePreview,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.width(4.dp))
            Button(
                onClick = onSave,
                enabled = state.activeNoteName.isNotBlank(),
                shape = fluidControlShape(),
                modifier = Modifier.heightIn(min = 48.dp).testTag("note_save_button"),
            ) {
                Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_save))
            }
        }

        if (state.noteDiscardConfirmPending) {
            AlertDialog(
                onDismissRequest = onDismissDiscard,
                title = { Text(stringResource(R.string.note_discard_title)) },
                text = { Text(stringResource(R.string.note_discard_body)) },
                confirmButton = {
                    TextButton(onClick = onConfirmDiscard) {
                        Text(stringResource(R.string.note_discard_confirm))
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismissDiscard) {
                        Text(stringResource(R.string.note_keep_editing))
                    }
                },
            )
        }
    }
}

private fun paletteLabelRes(palette: AccentPalette): Int = when (palette) {
    AccentPalette.BLUE -> R.string.palette_blue
    AccentPalette.TEAL -> R.string.palette_teal
    AccentPalette.INDIGO -> R.string.palette_indigo
    AccentPalette.VIOLET -> R.string.palette_violet
    AccentPalette.EMERALD -> R.string.palette_emerald
    AccentPalette.AMBER -> R.string.palette_amber
    AccentPalette.CORAL -> R.string.palette_coral
    AccentPalette.TROPICAL_DUSK -> R.string.palette_tropical_dusk
    AccentPalette.CYAN -> R.string.palette_cyan
    AccentPalette.CRIMSON -> R.string.palette_crimson
    AccentPalette.SAGE -> R.string.palette_sage
    AccentPalette.SLATE -> R.string.palette_slate
}

private fun colorStyleLabelRes(style: ColorStyle): Int = when (style) {
    ColorStyle.TONAL_SPOT -> R.string.style_tonal
    ColorStyle.VIBRANT -> R.string.style_vibrant
    ColorStyle.EXPRESSIVE -> R.string.style_expressive
}

private fun colorStyleDescRes(style: ColorStyle): Int = when (style) {
    ColorStyle.TONAL_SPOT -> R.string.style_desc_tonal
    ColorStyle.VIBRANT -> R.string.style_desc_vibrant
    ColorStyle.EXPRESSIVE -> R.string.style_desc_expressive
}

private fun themeModeLabelRes(mode: ThemeMode): Int = when (mode) {
    ThemeMode.SYSTEM -> R.string.settings_theme_auto
    ThemeMode.LIGHT -> R.string.settings_theme_light
    ThemeMode.DARK -> R.string.settings_theme_dark
    ThemeMode.AMOLED -> R.string.settings_theme_amoled
}

@Composable
private fun LiveThemePreviewCard(s: AppSettingsSnapshot) {
    val sw = swatchesFor(s.accentPalette)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(fluidExpressiveRadius(VaultlineExpressiveShapes.cardHero)),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.fillMaxWidth().height(4.dp)) {
                Box(modifier = Modifier.weight(1f).height(4.dp).background(sw.previewSwatch))
                Box(modifier = Modifier.weight(1f).height(4.dp).background(sw.previewSecondary))
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    ExpressiveStatusPill(
                        // MATERIAL_EXPRESSIVE: label lama dua bagian persis seperti sebelum
                        // gaya kedua ada. Segmen gaya hanya muncul di APPLE_FLUID.
                        text = if (LocalDesignStyle.current == DesignStyle.APPLE_FLUID) {
                            stringResource(
                                R.string.theme_summary_design_label,
                                stringResource(paletteLabelRes(s.accentPalette)),
                                stringResource(themeModeLabelRes(s.themeMode)),
                                stringResource(R.string.settings_design_apple_fluid),
                            )
                        } else {
                            stringResource(
                                R.string.theme_summary_label,
                                stringResource(paletteLabelRes(s.accentPalette)),
                                stringResource(themeModeLabelRes(s.themeMode)),
                            )
                        },
                        toneKind = ExpressiveBadgeTone.INFO,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(modifier = Modifier.size(18.dp).clip(CircleShape).background(sw.previewSwatch))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.7f)
                                    .height(6.dp)
                                    .clip(fluidTagShape())
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.45f)
                                    .height(5.dp)
                                    .clip(fluidTagShape())
                                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(44.dp)
                                .height(16.dp)
                                .clip(fluidTagShape())
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.secondary,
                        MaterialTheme.colorScheme.tertiary,
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                    ).forEach { chipColor ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(10.dp)
                                .clip(fluidTagShape())
                                .background(chipColor),
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(14.dp)
                        .clip(fluidTagShape())
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant),
                    )
                }
                repeat(4) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)),
                    )
                }
            }
        }
    }
}
