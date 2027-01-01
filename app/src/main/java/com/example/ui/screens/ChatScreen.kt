/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.screens

/**
 * Shell tab Chat Stage 1 yang jujur: belum ada pesan beneran di sini, jadi yang ditampilkan cuma fakta live (akun aktif, status dua gerbang tulis, jumlah channel penyimpanan terindeks) plus strip filter ala Plus Messenger yang bikin user langsung paham isinya nanti. Nol thread bohongan, nol tombol mati — semua aksi di layar ini beneran jalan.
 */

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.example.ui.Formatters
import com.example.ui.MainUiState
import com.example.ui.components.ExpressiveIconBadge
import com.example.ui.components.VaultIcons
import com.example.ui.components.VaultlineEmptyState
import com.example.ui.components.WriteGateConfirmDialog
import com.example.ui.theme.ExpressiveRadii
import vaultline.model.AppSettingsSnapshot
import vaultline.client.WriteScope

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

private fun chatFilterDescRes(filter: ChatFilter): Int = when (filter) {
    ChatFilter.ALL -> R.string.chat_filter_desc_all
    ChatFilter.DM -> R.string.chat_filter_desc_dm
    ChatFilter.GROUPS -> R.string.chat_filter_desc_groups
    ChatFilter.SUPERGROUPS -> R.string.chat_filter_desc_supergroups
    ChatFilter.CHANNELS -> R.string.chat_filter_desc_channels
    ChatFilter.BOTS -> R.string.chat_filter_desc_bots
    ChatFilter.UNREAD -> R.string.chat_filter_desc_unread
    ChatFilter.FAVORITES -> R.string.chat_filter_desc_favorites
}

/**
 * Tab Chat Stage 1: header tenang + chip akun live (sumber auth yang sama
 * dengan Beranda & Pusat Kontrol), strip 8 filter ala Plus Messenger,
 * kartu status `ChatWriteGate` yang bisa diklik (dialog yang sama dengan
 * Keamanan), dan kartu kesiapan jujur dari fakta live — tanpa satu pun
 * percakapan palsu.
 */
@Composable
fun ChatScreen(
    state: MainUiState,
    onChatFilterChanged: (ChatFilter) -> Unit,
    onUpdateSettings: ((AppSettingsSnapshot) -> AppSettingsSnapshot) -> Unit,
    onNavigate: (AppDestination) -> Unit,
    onOpenBerkasFolder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = state.settings
    val auth = state.authState
    val isSignedIn = auth.isSignedIn
    val appLocale = LocalConfiguration.current.locales.get(0)
    val haptic = LocalHapticFeedback.current
    var pendingUnlockScope by remember { mutableStateOf<WriteScope?>(null) }

    fun applyScopeLocked(scope: WriteScope, locked: Boolean) {
        onUpdateSettings { s ->
            when (scope) {
                WriteScope.DRIVE -> s.copy(readOnlyMode = locked)
                WriteScope.CHAT -> s.copy(chatWriteLocked = locked)
            }
        }
    }

    // Pola gerbang yang sama dengan Keamanan: terkunci -> dialog konfirmasi;
    // terbuka -> kunci langsung + haptic.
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

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1000.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 116.dp),
        ) {
            // Header: judul tenang + chip akun live + shortcut Keamanan.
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
                    shape = ExpressiveRadii.tag,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(ExpressiveRadii.tag)
                        .clickable {
                            onNavigate(if (isSignedIn) AppDestination.ACCOUNTS else AppDestination.AUTH)
                        }
                        .testTag("chat_account_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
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

            // Strip filter ala Plus Messenger: horizontal-scroll, state tersimpan.
            val stripState = androidx.compose.runtime.saveable.rememberSaveable(
                saver = androidx.compose.foundation.lazy.LazyListState.Saver,
            ) { androidx.compose.foundation.lazy.LazyListState() }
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
                            .clip(ExpressiveRadii.tag)
                            .clickable { onChatFilterChanged(filter) }
                            .padding(vertical = 4.dp)
                            .testTag("chat_filter_${filter.name.lowercase(appLocale)}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .height(40.dp)
                                .clip(ExpressiveRadii.tag)
                                .background(
                                    if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                )
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(chatFilterLabelRes(filter)),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Text(
                text = stringResource(chatFilterDescRes(state.chatFilter)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
            )

            // Kartu status ChatWriteGate live — tap membuka dialog yang sama
            // dengan Keamanan; DriveWriteGate dinyatakan tetap terpisah.
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = ExpressiveRadii.card,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(ExpressiveRadii.card)
                    .clickable { toggleScope(WriteScope.CHAT) }
                    .testTag("chat_gate_card"),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ExpressiveIconBadge(
                        icon = if (settings.chatWriteLocked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        sizeDp = 40,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.chat_gate_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.chat_gate_body),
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
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (!isSignedIn) {
                VaultlineEmptyState(
                    icon = VaultIcons.Chat,
                    title = stringResource(R.string.chat_signed_out_title),
                    body = stringResource(R.string.chat_signed_out_body),
                    actionLabel = stringResource(R.string.chat_login_cta),
                    actionIcon = Icons.Outlined.LockOpen,
                    onAction = { onNavigate(AppDestination.AUTH) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = ExpressiveRadii.card,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shadowElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = stringResource(R.string.chat_ready_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.chat_ready_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            ChatFactRow(
                                label = stringResource(R.string.chat_fact_account),
                                value = auth.displayName ?: auth.username
                                    ?: stringResource(R.string.chat_account_signed_out),
                            )
                            ChatFactRow(
                                label = stringResource(R.string.settings_drive_write_title),
                                value = stringResource(
                                    if (settings.readOnlyMode) {
                                        R.string.gate_status_readonly
                                    } else {
                                        R.string.gate_status_active
                                    },
                                ),
                            )
                            ChatFactRow(
                                label = stringResource(R.string.settings_chat_write_title),
                                value = stringResource(
                                    if (settings.chatWriteLocked) {
                                        R.string.gate_status_readonly
                                    } else {
                                        R.string.gate_status_active
                                    },
                                ),
                            )
                            ChatFactRow(
                                label = stringResource(R.string.chat_fact_channels),
                                value = Formatters.formatCount(state.channels.size, appLocale),
                            )
                        }
                    }

                    ChatActionButton(
                        label = stringResource(R.string.chat_action_accounts),
                        onClick = { onNavigate(AppDestination.ACCOUNTS) },
                        testTag = "chat_action_accounts",
                    )
                    ChatActionButton(
                        label = stringResource(R.string.chat_action_channels),
                        onClick = { onNavigate(AppDestination.CHANNELS) },
                        testTag = "chat_action_channels",
                    )
                    ChatActionButton(
                        label = stringResource(R.string.chat_action_drive_gate),
                        onClick = { toggleScope(WriteScope.DRIVE) },
                        testTag = "chat_action_drive_gate",
                    )
                    ChatActionButton(
                        label = stringResource(R.string.chat_action_berkas),
                        onClick = onOpenBerkasFolder,
                        testTag = "chat_action_berkas",
                    )
                }
            }
        }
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

@Composable
private fun ChatFactRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ChatActionButton(
    label: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    FilledTonalButton(
        onClick = onClick,
        shape = ExpressiveRadii.control,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag(testTag),
    ) {
        Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = Color.Unspecified,
            modifier = Modifier.size(18.dp),
        )
    }
}
