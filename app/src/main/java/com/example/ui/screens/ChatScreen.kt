/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.screens

/**
 * Tab Chat Stage 2: daftar dialog offline-first dari core/chat dengan
 * 8 filter ala Plus Messenger, pencarian lokal/global, indikator sinkron,
 * dan gerbang tulis terpisah. Viewer dan topik forum dipusatkan di sini
 * supaya rantai back tetap satu sumber.
 */

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.AppDestination
import com.example.ui.ChatFilter
import vaultline.model.AccountSummary
import com.example.ui.Formatters
import com.example.ui.MainUiState
import com.example.ui.VaultlineViewModel
import com.example.ui.components.ExpressiveGroupCard
import com.example.ui.components.ExpressiveIconBadge
import com.example.ui.components.VaultIcons
import com.example.ui.components.VaultPullToRefreshBox
import com.example.ui.components.VaultlineEmptyState
import com.example.ui.components.VaultlineLoadingIndicator
import com.example.ui.components.WriteGateConfirmDialog
import com.example.ui.components.expressiveGroupShape
import com.example.ui.components.vaultCardShape
import com.example.ui.components.vaultControlShape
import com.example.ui.components.vaultSheetTopRadius
import com.example.ui.components.vaultTagShape
import kotlinx.coroutines.delay
import vaultline.chat.ChatDialogSnapshot
import vaultline.chat.ChatSyncStep
import vaultline.client.WriteScope
import vaultline.model.AppSettingsSnapshot
import vaultline.tl.ChatPeerRef
import vaultline.tl.TgPeerKind
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun chatFilterLabelRes(filter: ChatFilter): Int = when (filter) {
    ChatFilter.ALL -> R.string.chat_filter_all
    ChatFilter.DM -> R.string.chat_filter_dm
    ChatFilter.GROUPS -> R.string.chat_filter_groups
    ChatFilter.SUPERGROUPS -> R.string.chat_filter_supergroups
    ChatFilter.CHANNELS -> R.string.chat_filter_channels
    ChatFilter.BOTS -> R.string.chat_filter_bots
    ChatFilter.UNREAD -> R.string.chat_filter_unread
    ChatFilter.FAVORITES -> R.string.chat_filter_favorites
}

private fun matchesFilter(snapshot: ChatDialogSnapshot, filter: ChatFilter): Boolean {
    val dialog = snapshot.dialog
    val peer = snapshot.peer
    val ref = ChatPeerRef.of(dialog.peerKey)
    return when (filter) {
        ChatFilter.ALL -> true
        ChatFilter.DM -> ref?.kind == TgPeerKind.USER && peer?.isBot != true
        ChatFilter.GROUPS -> ref?.kind == TgPeerKind.CHAT
        ChatFilter.SUPERGROUPS -> ref?.kind == TgPeerKind.CHANNEL && peer?.isMegagroup == true
        ChatFilter.CHANNELS -> ref?.kind == TgPeerKind.CHANNEL && peer?.isMegagroup != true
        ChatFilter.BOTS -> peer?.isBot == true
        ChatFilter.UNREAD -> dialog.unreadCount > 0
        ChatFilter.FAVORITES -> dialog.isLocalFavorite
    }
}

internal fun chatDateLabel(epochSeconds: Int, locale: Locale): String {
    if (epochSeconds <= 0) return ""
    val date = Date(epochSeconds * 1000L)
    val now = Calendar.getInstance(locale)
    val then = Calendar.getInstance(locale).apply { time = date }
    val sameDay = now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    return if (sameDay) {
        DateFormat.getTimeInstance(DateFormat.SHORT, locale).format(date)
    } else {
        DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(date)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(
    state: MainUiState,
    vm: VaultlineViewModel,
    onChatFilterChanged: (ChatFilter) -> Unit,
    onUpdateSettings: ((AppSettingsSnapshot) -> AppSettingsSnapshot) -> Unit,
    onNavigate: (AppDestination) -> Unit,
    onOpenBerkasFolder: () -> Unit,
    accounts: List<AccountSummary> = emptyList(),
    activeAccountId: String? = null,
    onSwitchAccount: (String) -> Unit = {},
    onAddAccount: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val settings = state.settings
    val auth = state.authState
    val isSignedIn = auth.isSignedIn
    val appLocale = LocalConfiguration.current.locales.get(0)
    val haptic = LocalHapticFeedback.current
    var pendingUnlockScope by remember { mutableStateOf<WriteScope?>(null) }
    var globalSearchQuery by rememberSaveable { mutableStateOf("") }
    var globalSearchOnline by rememberSaveable { mutableStateOf(false) }
    var menuPeerKey by rememberSaveable { mutableStateOf<String?>(null) }
    var showTopics by rememberSaveable { mutableStateOf(false) }
    var showChatDiagnostics by rememberSaveable { mutableStateOf(false) }
    var showAccounts by rememberSaveable { mutableStateOf(false) }
    val openPeerKey = state.chatOpenPeerKey

    LaunchedEffect(openPeerKey) {
        showTopics = false
        if (openPeerKey == null) menuPeerKey = null
    }

    LaunchedEffect(globalSearchQuery, globalSearchOnline) {
        if (globalSearchQuery.trim().length < 2) {
            if (globalSearchQuery.isEmpty()) vm.searchChat("", null, false)
        } else {
            delay(300L)
            vm.searchChat(globalSearchQuery, null, globalSearchOnline)
        }
    }

    fun applyScopeLocked(scope: WriteScope, locked: Boolean) {
        onUpdateSettings { s ->
            when (scope) {
                WriteScope.DRIVE -> s.copy(readOnlyMode = locked)
                WriteScope.CHAT -> s.copy(chatWriteLocked = locked)
            }
        }
    }

    fun toggleScope(scope: WriteScope) {
        val locked = when (scope) {
            WriteScope.DRIVE -> settings.readOnlyMode
            WriteScope.CHAT -> settings.chatWriteLocked
        }
        if (locked) {
            pendingUnlockScope = scope
        } else {
            applyScopeLocked(scope, locked = true)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    BackHandler(
        enabled = showTopics || openPeerKey != null || globalSearchQuery.isNotBlank(),
    ) {
        when {
            showTopics -> showTopics = false
            openPeerKey != null -> vm.closeChatViewer()
            globalSearchQuery.isNotBlank() -> globalSearchQuery = ""
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        if (openPeerKey != null && showTopics) {
            ChatTopicsScreen(
                state = state,
                onBack = { showTopics = false },
                onTopicSelected = { topicId ->
                    vm.setChatOpenTopic(topicId)
                    showTopics = false
                },
                onRefresh = { vm.refreshChatTopics() },
                modifier = Modifier.fillMaxSize(),
            )
        } else if (openPeerKey != null) {
            ChatViewerScreen(
                state = state,
                vm = vm,
                onBack = { vm.closeChatViewer() },
                onOpenTopics = { showTopics = true },
                onOpenBerkas = onOpenBerkasFolder,
                onOpenGateSettings = { onNavigate(AppDestination.SETTINGS) },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1000.dp),
            ) {
                ChatHeader(
                    state = state,
                    onNavigate = onNavigate,
                    onAccountsTap = { showAccounts = true },
                )

                if (isSignedIn) {
                    ChatGlobalSearchBar(
                        query = globalSearchQuery,
                        onQueryChange = {
                            globalSearchQuery = it
                            globalSearchOnline = false
                        },
                        onlineRequested = globalSearchOnline,
                        onToggleOnline = { globalSearchOnline = it },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                    )
                }

                if (isSignedIn) {
                    val stripState = androidx.compose.foundation.lazy.rememberLazyListState()
                    LazyRow(
                        state = stripState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("chat_filter_strip"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        items(ChatFilter.entries, key = { it.name }) { filter ->
                            val selected = filter == state.chatFilter
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(vaultTagShape())
                                    .clickable { onChatFilterChanged(filter) }
                                    .padding(vertical = 4.dp)
                                    .testTag("chat_filter_${filter.name.lowercase(appLocale)}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .height(36.dp)
                                        .clip(vaultTagShape())
                                        .background(
                                            when {
                                                selected -> MaterialTheme.colorScheme.primaryContainer
                                                else -> MaterialTheme.colorScheme.surfaceContainerLow
                                            },
                                        )
                                        .padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(chatFilterLabelRes(filter)),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = when {
                                            selected -> MaterialTheme.colorScheme.onPrimaryContainer
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    ChatStatusRow(
                        state = state,
                        onRefresh = { vm.refreshChatDialogs() },
                        onToggleDriveGate = { toggleScope(WriteScope.DRIVE) },
                        onShowDiagnostics = { showChatDiagnostics = true },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                    )
                }

                Surface(
                    shape = vaultCardShape(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp)
                        .clip(vaultCardShape())
                        .clickable { toggleScope(WriteScope.CHAT) }
                        .testTag("chat_gate_card"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ExpressiveIconBadge(
                            icon = if (settings.chatWriteLocked) VaultIcons.Lock else VaultIcons.Unlock,
                            tint = if (settings.chatWriteLocked) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            sizeDp = 36,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.chat_gate_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(
                                    if (settings.chatWriteLocked) {
                                        R.string.chat_gate_body_locked
                                    } else {
                                        R.string.chat_gate_body_active
                                    },
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                if (settings.chatWriteLocked) {
                                    R.string.gate_status_readonly
                                } else {
                                    R.string.gate_status_active
                                },
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (settings.chatWriteLocked) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                        )
                        Icon(
                            imageVector = VaultIcons.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                    when {
                        !isSignedIn -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(bottom = 116.dp),
                            ) {
                                VaultlineEmptyState(
                                    icon = VaultIcons.Chat,
                                    title = stringResource(R.string.chat_signed_out_title),
                                    body = stringResource(R.string.chat_signed_out_body),
                                    actionLabel = stringResource(R.string.chat_login_cta),
                                    actionIcon = VaultIcons.Unlock,
                                    tonalAction = false,
                                    onAction = { onNavigate(AppDestination.AUTH) },
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                )
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    data class ChatShortcut(
                                        val labelRes: Int,
                                        val icon: ImageVector,
                                        val tag: String,
                                        val onClick: () -> Unit,
                                    )
                                    val shortcuts = listOf(
                                        ChatShortcut(R.string.chat_action_accounts, Icons.Outlined.Person, "chat_action_accounts") { onNavigate(AppDestination.ACCOUNTS) },
                                        ChatShortcut(R.string.chat_action_channels, Icons.Outlined.Dns, "chat_action_channels") { onNavigate(AppDestination.CHANNELS) },
                                        ChatShortcut(R.string.chat_action_drive_gate, Icons.Outlined.Security, "chat_action_drive_gate") { toggleScope(WriteScope.DRIVE) },
                                        ChatShortcut(R.string.chat_action_berkas, VaultIcons.Files, "chat_action_berkas", onOpenBerkasFolder),
                                    )
                                    shortcuts.forEachIndexed { idx, shortcut ->
                                        val (badgeBg, badgeFg) = if (idx % 2 == 0) {
                                            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                                        }
                                        ChatActionRow(
                                            label = stringResource(shortcut.labelRes),
                                            icon = shortcut.icon,
                                            badgeContainer = badgeBg,
                                            badgeTint = badgeFg,
                                            shape = expressiveGroupShape(idx, shortcuts.size),
                                            onClick = shortcut.onClick,
                                            testTag = shortcut.tag,
                                        )
                                    }
                                }
                            }
                        }
                        globalSearchQuery.trim().length >= 2 -> {
                            ChatSearchResults(
                                state = state,
                                query = globalSearchQuery,
                                onResultClick = { peerKey, msgId ->
                                    vm.openChat(peerKey, highlightMsgId = msgId)
                                    globalSearchQuery = ""
                                    globalSearchOnline = false
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        else -> {
                            val saveableHolder = rememberSaveableStateHolder()
                            VaultPullToRefreshBox(
                                isRefreshing = state.chatSync.syncing,
                                onRefresh = { vm.refreshChatDialogs() },
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                saveableHolder.SaveableStateProvider(key = state.chatFilter.name) {
                                    val listState = rememberLazyListState()
                                    val dialogs = state.chatDialogs.filter { matchesFilter(it, state.chatFilter) }
                                    if (dialogs.isEmpty()) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(bottom = 116.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                        ) {
                                            // Spinner HANYA saat sinkron benar-benar berjalan.
                                            // Offline/error/selesai-tapi-kosong wajib kartu jujur
                                            // + tombol Coba lagi — tidak pernah spinner abadi.
                                            when {
                                                state.chatSync.syncing -> {
                                                    VaultlineLoadingIndicator()
                                                    Spacer(modifier = Modifier.height(12.dp))
                                                    Text(
                                                        text = stringResource(R.string.chat_dialogs_loading),
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                state.chatSync.lastError != null -> {
                                                    ChatSyncProblemCard(
                                                        title = stringResource(R.string.chat_sync_error_title),
                                                        body = state.chatSync.lastError.orEmpty(),
                                                        onRetry = { vm.refreshChatDialogs() },
                                                        modifier = Modifier.padding(horizontal = 16.dp),
                                                    )
                                                }
                                                !state.chatSync.online -> {
                                                    ChatSyncProblemCard(
                                                        title = stringResource(R.string.chat_offline_title),
                                                        body = stringResource(R.string.chat_offline_body),
                                                        onRetry = { vm.refreshChatDialogs() },
                                                        modifier = Modifier.padding(horizontal = 16.dp),
                                                    )
                                                }
                                                else -> {
                                                    VaultlineEmptyState(
                                                        icon = VaultIcons.Chat,
                                                        title = stringResource(R.string.chat_no_dialogs_title),
                                                        body = stringResource(R.string.chat_no_dialogs_body),
                                                        modifier = Modifier.padding(horizontal = 16.dp),
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        LazyColumn(
                                            state = listState,
                                            modifier = Modifier.fillMaxSize(),
                                            contentPadding = PaddingValues(bottom = 116.dp),
                                        ) {
                                            items(dialogs, key = { it.dialog.peerKey }) { snapshot ->
                                                Column(modifier = Modifier.animateItem()) {
                                                    ChatDialogRowItem(
                                                        snapshot = snapshot,
                                                        menuOpen = menuPeerKey == snapshot.dialog.peerKey,
                                                        onMenuOpenChange = { open ->
                                                            menuPeerKey = if (open) snapshot.dialog.peerKey else null
                                                        },
                                                        onClick = { vm.openChat(snapshot.dialog.peerKey) },
                                                        onFavorite = { vm.setChatDialogFavorite(snapshot.dialog.peerKey, it) },
                                                        onPinned = { vm.setChatDialogPinned(snapshot.dialog.peerKey, it) },
                                                        onMuted = { vm.setChatDialogMuted(snapshot.dialog.peerKey, it) },
                                                    )
                                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f), modifier = Modifier.padding(start = 72.dp))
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

        if (showAccounts) {
            ChatAccountSwitcherSheet(
                accounts = accounts,
                activeAccountId = activeAccountId,
                onSwitch = { id ->
                    showAccounts = false
                    onSwitchAccount(id)
                },
                onAdd = {
                    showAccounts = false
                    onNavigate(AppDestination.ACCOUNTS)
                },
                onDismiss = { showAccounts = false },
            )
        }

        if (showChatDiagnostics) {
            ChatDiagnosticsSheet(
                state = state,
                onDismiss = { showChatDiagnostics = false },
                onSyncNow = {
                    showChatDiagnostics = false
                    vm.refreshChatDialogs()
                },
            )
        }

        pendingUnlockScope?.let { scope ->
            WriteGateConfirmDialog(
                scope = scope,
                driveLocked = settings.readOnlyMode,
                chatLocked = settings.chatWriteLocked,
                onConfirmUnlock = {
                    applyScopeLocked(scope, locked = false)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    pendingUnlockScope = null
                },
                onDismiss = { pendingUnlockScope = null },
            )
        }
    }
}

@Composable
private fun ChatHeader(
    state: MainUiState,
    onNavigate: (AppDestination) -> Unit,
    onAccountsTap: () -> Unit = {},
) {
    val auth = state.authState
    val appLocale = LocalConfiguration.current.locales.get(0)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.nav_chat),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        val accountLabel = auth.displayName ?: auth.username
            ?: stringResource(R.string.chat_account_signed_out)
        Surface(
            shape = vaultTagShape(),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 0.dp,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .heightIn(min = 38.dp)
                .clip(vaultTagShape())
                .clickable {
                    if (auth.isSignedIn) onAccountsTap() else onNavigate(AppDestination.AUTH)
                }
                .testTag("chat_account_chip"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = accountLabel.take(1).uppercase(appLocale),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Text(
                    text = accountLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 140.dp),
                )
            }
        }
        IconButton(
            onClick = { onNavigate(AppDestination.SETTINGS) },
            modifier = Modifier.testTag("chat_security_shortcut"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Security,
                contentDescription = stringResource(R.string.chat_security_shortcut_cd),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ChatGlobalSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onlineRequested: Boolean,
    onToggleOnline: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        TextField(
            value = query,
            onValueChange = onQueryChange,
            shape = vaultTagShape(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("chat_global_search"),
            singleLine = true,
            placeholder = {
                Text(
                    text = stringResource(R.string.chat_search_hint),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = stringResource(R.string.chat_search_cd),
                )
            },
            trailingIcon = if (query.isNotBlank()) {
                {
                    TextButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(text = stringResource(R.string.action_clear))
                    }
                }
            } else {
                null
            },
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
            ),
        )
        if (query.trim().length >= 2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.chat_search_local_results),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = { onToggleOnline(!onlineRequested) },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = stringResource(R.string.chat_search_online),
                        color = if (onlineRequested) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatSyncProblemCard(
    title: String,
    body: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        VaultlineEmptyState(
            icon = VaultIcons.Chat,
            title = title,
            body = body,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = onRetry,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("chat_retry_button"),
        ) {
            Text(text = stringResource(R.string.chat_retry))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatDiagnosticsSheet(
    state: MainUiState,
    onDismiss: () -> Unit,
    onSyncNow: () -> Unit,
) {
    val sync = state.chatSync
    val diag = state.chatDiagnostics
    val appLocale = LocalConfiguration.current.locales.get(0)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accountLabel = state.authState.displayName?.takeIf { it.isNotBlank() }
        ?: state.authState.username?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.chat_diag_none)
    val stepLabel = stringResource(
        when (sync.syncStep) {
            ChatSyncStep.IDLE -> R.string.chat_diag_step_idle
            ChatSyncStep.GET_STATE -> R.string.chat_diag_step_get_state
            ChatSyncStep.GET_DIFFERENCE -> R.string.chat_diag_step_get_difference
            ChatSyncStep.GET_DIALOGS -> R.string.chat_diag_step_get_dialogs
            ChatSyncStep.GET_FILTERS -> R.string.chat_diag_step_get_filters
            ChatSyncStep.DONE -> R.string.chat_diag_step_done
            ChatSyncStep.ERROR -> R.string.chat_diag_step_error
            ChatSyncStep.OFFLINE -> R.string.chat_diag_step_offline
            ChatSyncStep.FLOOD_WAIT -> R.string.chat_diag_step_flood_wait
        },
    )
    fun formatMs(ms: Long): String =
        if (ms > 0) {
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, appLocale)
                .format(Date(ms))
        } else {
            "—"
        }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = vaultSheetTopRadius(), topEnd = vaultSheetTopRadius()),
        modifier = Modifier.testTag("chat_diagnostics_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.chat_diag_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(12.dp))
            ChatDiagRow(
                label = stringResource(R.string.chat_diag_connection),
                value = state.connectionState.name,
            )
            ChatDiagRow(
                label = stringResource(R.string.chat_diag_online),
                value = stringResource(if (sync.online) R.string.chat_diag_yes else R.string.chat_diag_no),
            )
            ChatDiagRow(
                label = stringResource(R.string.chat_diag_account),
                value = accountLabel,
            )
            ChatDiagRow(
                label = stringResource(R.string.chat_diag_step),
                value = if (sync.syncing) "$stepLabel…" else stepLabel,
            )
            if (sync.floodWaitSeconds > 0) {
                ChatDiagRow(
                    label = stringResource(R.string.chat_diag_flood),
                    value = stringResource(R.string.chat_cooldown, sync.floodWaitSeconds),
                )
            }
            ChatDiagRow(
                label = stringResource(R.string.chat_diag_error),
                value = sync.lastError?.takeIf { it.isNotBlank() }
                    ?: stringResource(R.string.chat_diag_none),
            )
            ChatDiagRow(
                label = stringResource(R.string.chat_diag_dialogs),
                value = (diag?.dialogCount ?: state.chatDialogs.size).toString(),
            )
            ChatDiagRow(
                label = stringResource(R.string.chat_diag_messages),
                value = diag?.messageCount?.toString() ?: "—",
            )
            ChatDiagRow(
                label = stringResource(R.string.chat_diag_unread),
                value = sync.totalUnread.toString(),
            )
            ChatDiagRow(
                label = stringResource(R.string.chat_diag_last_sync),
                value = formatMs(sync.lastSyncMs),
            )
            ChatDiagRow(
                label = stringResource(R.string.chat_diag_last_attempt),
                value = formatMs(sync.lastAttemptMs),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onSyncNow,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("chat_diag_sync_now"),
                ) {
                    Text(text = stringResource(R.string.chat_diag_sync_now))
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("chat_diag_close"),
                ) {
                    Text(text = stringResource(R.string.chat_diag_close))
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ChatDiagRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1.4f),
        )
    }
}

@Composable
private fun ChatStatusRow(
    state: MainUiState,
    onRefresh: () -> Unit,
    onToggleDriveGate: () -> Unit,
    onShowDiagnostics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sync = state.chatSync
    val appLocale = LocalConfiguration.current.locales.get(0)
    val syncLabel = when {
        sync.floodWaitSeconds > 0 -> stringResource(R.string.chat_cooldown, sync.floodWaitSeconds)
        sync.syncing -> stringResource(R.string.chat_syncing)
        !sync.online -> stringResource(R.string.chat_offline)
        sync.lastSyncMs > 0 -> stringResource(
            R.string.chat_synced_at,
            chatDateLabel((sync.lastSyncMs / 1000L).toInt(), appLocale),
        )
        else -> stringResource(R.string.chat_never_synced)
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            shape = vaultTagShape(),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(vaultTagShape())
                .clickable { onShowDiagnostics() }
                .testTag("chat_sync_chip"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = stringResource(R.string.chat_refresh_cd),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = syncLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Surface(
            shape = vaultTagShape(),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(vaultTagShape())
                .clickable { onToggleDriveGate() }
                .testTag("chat_drive_gate_chip"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (state.settings.readOnlyMode) {
                        VaultIcons.Lock
                    } else {
                        VaultIcons.Unlock
                    },
                    contentDescription = null,
                    tint = if (state.settings.readOnlyMode) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_drive_write_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(
                            if (state.settings.readOnlyMode) {
                                R.string.gate_status_readonly
                            } else {
                                R.string.gate_status_active
                            },
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (state.settings.readOnlyMode) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatDialogRowItem(
    snapshot: ChatDialogSnapshot,
    menuOpen: Boolean,
    onMenuOpenChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    onFavorite: (Boolean) -> Unit,
    onPinned: (Boolean) -> Unit,
    onMuted: (Boolean) -> Unit,
) {
    val dialog = snapshot.dialog
    val peer = snapshot.peer
    val appLocale = LocalConfiguration.current.locales.get(0)
    val title = peer?.displayName ?: dialog.peerKey
    val snippet = dialog.lastMessageText.ifBlank {
        if (dialog.lastMessageHasMedia) stringResource(R.string.chat_media_other) else ""
    }
    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { onMenuOpenChange(true) },
                )
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("chat_dialog_${dialog.peerKey}"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                val initial = avatarInitial(title, appLocale)
                if (initial.isEmpty()) {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp),
                    )
                } else {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (dialog.unreadCount > 0) FontWeight.Bold else FontWeight.SemiBold,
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
                        ChatMiniBadge(stringResource(R.string.chat_badge_bot))
                    }
                    if (peer?.isForum == true) {
                        ChatMiniBadge(stringResource(R.string.chat_badge_forum))
                    }
                    if (dialog.isLocalMuted) {
                        ChatMiniBadge(stringResource(R.string.chat_badge_muted))
                    }
                    if (dialog.isLocalFavorite) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Outlined.StarOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    if (dialog.isLocalPinned || dialog.isPinnedRemote) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Outlined.PushPin,
                            contentDescription = stringResource(R.string.chat_badge_pinned),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = snippet,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (dialog.lastMessageDate > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = chatDateLabel(dialog.lastMessageDate, appLocale),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    if (dialog.unreadCount > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = vaultTagShape(),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.heightIn(min = 24.dp),
                        ) {
                            Text(
                                text = Formatters.formatCount(dialog.unreadCount, appLocale),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
            IconButton(
                onClick = { onMenuOpenChange(true) },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("chat_dialog_menu_${dialog.peerKey}"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = stringResource(R.string.cd_more_options),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { onMenuOpenChange(false) },
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(
                            if (dialog.isLocalFavorite) {
                                R.string.chat_menu_unfavorite
                            } else {
                                R.string.chat_menu_favorite
                            },
                        ),
                    )
                },
                onClick = {
                    onFavorite(!dialog.isLocalFavorite)
                    onMenuOpenChange(false)
                },
            )
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(
                            if (dialog.isLocalPinned) R.string.chat_menu_unpin else R.string.chat_menu_pin,
                        ),
                    )
                },
                onClick = {
                    onPinned(!dialog.isLocalPinned)
                    onMenuOpenChange(false)
                },
            )
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(
                            if (dialog.isLocalMuted) R.string.chat_menu_unmute else R.string.chat_menu_mute,
                        ),
                    )
                },
                onClick = {
                    onMuted(!dialog.isLocalMuted)
                    onMenuOpenChange(false)
                },
            )
        }
    }
}

@Composable
private fun ChatMiniBadge(label: String) {
    Spacer(modifier = Modifier.width(6.dp))
    Surface(
        shape = vaultTagShape(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun ChatSearchResults(
    state: MainUiState,
    query: String,
    onResultClick: (String, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val appLocale = LocalConfiguration.current.locales.get(0)
    val results = state.chatSearchResults
    val snapshots = remember(state.chatDialogs) {
        state.chatDialogs.associateBy { it.dialog.peerKey }
    }
    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.chat_search_local_results),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        if (results.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(bottom = 116.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.chat_search_no_results),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 116.dp),
            ) {
                items(results, key = { "${it.peerKey}:${it.msgId}" }) { row ->
                    val title = snapshots[row.peerKey]?.peer?.displayName ?: row.peerKey
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onResultClick(row.peerKey, row.msgId) }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .testTag("chat_search_result_${row.peerKey}_${row.msgId}"),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = chatDateLabel(row.date, appLocale),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = row.text.ifBlank { row.docName ?: row.photoName ?: "" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                }
            }
        }
    }
}

@Composable
private fun ChatActionRow(
    label: String,
    icon: ImageVector,
    badgeContainer: Color,
    badgeTint: Color,
    shape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    ExpressiveGroupCard(
        shape = shape,
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExpressiveIconBadge(
                icon = icon,
                tint = badgeTint,
                containerColor = badgeContainer,
                sizeDp = 36,
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = VaultIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun ChatAccountSwitcherSheet(
    accounts: List<AccountSummary>,
    activeAccountId: String?,
    onSwitch: (String) -> Unit,
    onAdd: () -> Unit,
    onDismiss: () -> Unit,
) {
    val appLocale = LocalConfiguration.current.locales.get(0)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.chat_accounts_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                if (accounts.isEmpty()) {
                    Text(
                        text = stringResource(R.string.chat_account_signed_out),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    accounts.forEach { account ->
                        val isActive = account.accountId == activeAccountId || account.isActive
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isActive) { onSwitch(account.accountId) }
                                .padding(vertical = 10.dp)
                                .testTag("chat_account_row_${account.accountId}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = (account.displayName ?: account.username ?: "?")
                                        .take(1).uppercase(appLocale),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = account.displayName ?: account.username ?: account.accountId,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val sub = account.username?.let { "@$it" }
                                    ?: account.tgUserId?.toString()
                                    ?: ""
                                if (sub.isNotBlank()) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                            if (isActive) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = onAdd,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.chat_accounts_add))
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

