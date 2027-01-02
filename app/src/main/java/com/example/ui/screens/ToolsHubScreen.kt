/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.screens

/**
 * Pusat Kontrol Vaultline yang bersih tanpa teks debug enum, tanpa warna-warni neon di ikon baris, tanpa duplikasi judul seksi/status akun, lengkap dengan pintu masuk khusus YouTube Music (akun Google, kualitas Low/Medium/High, cache, & unduhan offline).
 */

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.AppDestination
import com.example.ui.Formatters
import com.example.ui.MainUiState
import com.example.ui.components.ExpressiveGroupCard
import com.example.ui.components.ExpressiveIconBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.VaultIcons
import com.example.ui.components.expressiveGroupShape
import com.example.ui.theme.ExpressiveRadii
import com.example.ui.components.fluidCardShape
import com.example.ui.components.fluidControlShape
import com.example.ui.components.fluidGroupedShape
import com.example.ui.components.fluidSheetShape
import com.example.ui.components.fluidTagShape
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.StatusFailColor
import com.example.ui.theme.StatusOkColor
import com.example.ui.theme.StatusWarnColor
import com.example.ui.theme.staggeredEntrance
import com.example.ui.theme.statusForegroundFor
import com.example.ui.theme.statusOkForeground

private data class ToolEntry(
    val destination: AppDestination,
    val titleRes: Int,
    val descRes: Int,
    val icon: ImageVector,
    val iconTint: Color? = null,
    val tag: String,
    val badge: String? = null,
    val badgeTint: Color? = null,
)

@Composable
fun ToolsHubScreen(
    state: MainUiState,
    onNavigate: (AppDestination) -> Unit,
    modifier: Modifier = Modifier,
    musicCacheBytes: Long = 0L,
    musicSignedIn: Boolean = false,
) {
    val activeProxies = state.proxies.count { it.isActive }
    val pendingOps = state.syncStatus?.pendingOutboxCount ?: 0
    val reclaimable = state.cacheStats?.totalReclaimableBytes ?: 0L
    val isAuthed = state.authState.isSignedIn
    val badgeActive = stringResource(R.string.tools_badge_active)
    val hasActiveEncryption = state.encryptionKeys.any { it.isActiveForNewUploads }

    // Disciplined palette: uniform neutral tonal icons; accents reserved strictly for semantics.
    val sections = listOf(
        R.string.tools_section_access to listOf(
            ToolEntry(
                destination = AppDestination.ACCOUNTS,
                titleRes = R.string.nav_accounts,
                descRes = R.string.accounts_manage_hint,
                icon = Icons.Outlined.AccountCircle,
                tag = "tool_accounts",
            ),
            ToolEntry(
                destination = AppDestination.AUTH,
                titleRes = R.string.tool_auth,
                descRes = R.string.tool_auth_desc,
                icon = Icons.Outlined.Key,
                tag = "tool_auth",
                badge = if (isAuthed) badgeActive else null,
                badgeTint = if (isAuthed) StatusOkColor else null,
            ),
            ToolEntry(
                destination = AppDestination.IMPORTER,
                titleRes = R.string.tool_importer,
                descRes = R.string.tool_importer_desc,
                icon = Icons.Outlined.CloudUpload,
                tag = "tool_importer",
            ),
        ),
        R.string.tools_section_storage to listOf(
            ToolEntry(
                destination = AppDestination.BOTS,
                titleRes = R.string.tool_bots,
                descRes = R.string.tool_bots_desc,
                icon = Icons.Outlined.SmartToy,
                tag = "tool_bots",
                badge = state.bots.size.takeIf { it > 0 }?.toString(),
                badgeTint = if (state.bots.isNotEmpty()) StatusOkColor else null,
            ),
            ToolEntry(
                destination = AppDestination.CHANNELS,
                titleRes = R.string.tool_channels,
                descRes = R.string.tool_channels_desc,
                icon = Icons.Outlined.Dns,
                tag = "tool_channels",
                badge = state.channels.size.takeIf { it > 0 }?.toString(),
            ),
            ToolEntry(
                destination = AppDestination.SHARES,
                titleRes = R.string.tool_shares,
                descRes = R.string.tool_shares_desc,
                icon = Icons.Outlined.Link,
                tag = "tool_shares",
                badge = state.shares.size.takeIf { it > 0 }?.toString(),
            ),
            ToolEntry(
                destination = AppDestination.SYNC,
                titleRes = R.string.tool_sync,
                descRes = R.string.tool_sync_desc,
                icon = Icons.Outlined.Sync,
                tag = "tool_sync",
                badge = pendingOps.takeIf { it > 0 }?.toString(),
                badgeTint = if (pendingOps > 0) StatusWarnColor else null,
            ),
        ),
        R.string.settings_transfers_section to listOf(
            ToolEntry(
                destination = AppDestination.BACKUP,
                titleRes = R.string.tool_backup,
                descRes = R.string.tool_backup_desc,
                icon = Icons.Outlined.Backup,
                tag = "tool_backup",
                badge = state.backupRules.size.takeIf { it > 0 }?.toString(),
            ),
            ToolEntry(
                destination = AppDestination.TRASH,
                titleRes = R.string.tool_trash,
                descRes = R.string.tool_trash_desc,
                icon = Icons.Outlined.DeleteOutline,
                iconTint = StatusFailColor,
                tag = "tool_trash",
                badge = state.trashItems.size.takeIf { it > 0 }?.toString(),
            ),
            ToolEntry(
                destination = AppDestination.CLEANER,
                titleRes = R.string.tool_cleaner,
                descRes = R.string.tool_cleaner_desc,
                icon = Icons.Outlined.CleaningServices,
                tag = "tool_cleaner",
                badge = if (reclaimable > 0L) Formatters.formatBytes(reclaimable) else null,
            ),
            ToolEntry(
                destination = AppDestination.MUSIC_TOOLS,
                titleRes = R.string.tool_music_hub,
                descRes = R.string.tool_music_hub_desc,
                icon = VaultIcons.Music,
                iconTint = if (musicSignedIn) StatusOkColor else null,
                tag = "tool_music_hub",
                badge = if (musicCacheBytes > 0L) Formatters.formatBytes(musicCacheBytes) else if (musicSignedIn) badgeActive else null,
                badgeTint = if (musicCacheBytes == 0L && musicSignedIn) StatusOkColor else null,
            ),
        ),
        R.string.tools_section_system to listOf(
            ToolEntry(
                destination = AppDestination.ENCRYPTION,
                titleRes = R.string.nav_encryption,
                descRes = R.string.settings_security_section,
                icon = Icons.Outlined.EnhancedEncryption,
                iconTint = if (hasActiveEncryption) StatusOkColor else null,
                tag = "tool_encryption",
                badge = if (hasActiveEncryption) badgeActive else null,
                badgeTint = if (hasActiveEncryption) StatusOkColor else null,
            ),
            ToolEntry(
                destination = AppDestination.PROXIES,
                titleRes = R.string.tool_proxies,
                descRes = R.string.tool_proxies_desc,
                icon = Icons.Outlined.Router,
                tag = "tool_proxies",
                badge = activeProxies.takeIf { it > 0 }?.toString(),
                badgeTint = if (activeProxies > 0) StatusOkColor else null,
            ),
            ToolEntry(
                destination = AppDestination.SETTINGS,
                titleRes = R.string.tool_settings,
                descRes = R.string.tool_settings_desc,
                icon = Icons.Outlined.Settings,
                tag = "tool_settings",
            ),
            ToolEntry(
                destination = AppDestination.DIAGNOSTICS,
                titleRes = R.string.tool_diagnostics,
                descRes = R.string.tool_diagnostics_desc,
                icon = Icons.Outlined.BugReport,
                tag = "tool_diagnostics",
            ),
        ),
    )

    val toolsListState = rememberLazyListState()
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            state = toolsListState,
            modifier = Modifier.fillMaxSize().widthIn(max = 1000.dp),
            contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.tools_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            // Account card: zero duplicated status text
            item {
                val auth = state.authState
                val titleText = if (isAuthed) {
                    auth.displayName?.takeIf { it.isNotBlank() }
                        ?: auth.username?.let { "@$it" }
                        ?: stringResource(R.string.auth_status_connected)
                } else {
                    stringResource(R.string.tools_account_disconnected_title)
                }
                val subtitleText = if (isAuthed) {
                    listOfNotNull(
                        auth.username?.takeIf { it.isNotBlank() }?.let { "@$it" },
                        auth.phoneMasked?.takeIf { it.isNotBlank() },
                    ).joinToString(" · ").ifBlank { stringResource(R.string.accounts_manage_hint) }
                } else {
                    stringResource(R.string.tools_account_disconnected_body)
                }
                ExpressiveGroupCard(
                    shape = expressiveGroupShape(0, 1),
                    onClick = { onNavigate(if (isAuthed) AppDestination.ACCOUNTS else AppDestination.AUTH) },
                    modifier = Modifier.testTag("tools_active_account_card"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(fluidCardShape())
                                .background(
                                    if (isAuthed) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isAuthed) {
                                Text(
                                    text = titleText.firstOrNull()?.uppercase() ?: "V",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.AccountCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = titleText,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = VaultIcons.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            sections.forEachIndexed { secIndex, (headerRes, entries) ->
                item(key = "sec_$headerRes") {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.staggeredEntrance(secIndex),
                    ) {
                        SectionHeader(
                            title = stringResource(headerRes),
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                        entries.forEachIndexed { idx, entry ->
                            // Hanya dua pasangan container yang dijamin kontras oleh skema;
                            // tertiaryContainer sengaja tak dipakai di sini biar ikon tak pernah gelap-di-gelap.
                            val (tonalContainer, tonalContent) = when ((secIndex + idx) % 2) {
                                0 -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                                else -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                            }
                            ExpressiveGroupCard(
                                shape = expressiveGroupShape(idx, entries.size),
                                onClick = { onNavigate(entry.destination) },
                                modifier = Modifier.testTag(entry.tag),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ExpressiveIconBadge(
                                        icon = entry.icon,
                                        tint = entry.iconTint?.let { statusForegroundFor(it) } ?: tonalContent,
                                        containerColor = if (entry.iconTint != null) {
                                            entry.iconTint.copy(alpha = 0.13f)
                                        } else {
                                            tonalContainer
                                        },
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(entry.titleRes),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = stringResource(entry.descRes),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    entry.badge?.let { badgeText ->
                                        val bTint = entry.badgeTint
                                        Surface(
                                            color = bTint?.copy(alpha = 0.14f) ?: MaterialTheme.colorScheme.surfaceContainerHigh,
                                            shape = fluidTagShape(),
                                        ) {
                                            Text(
                                                text = badgeText,
                                                style = if (badgeText.any(Char::isDigit)) {
                                                    MonoNumericStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize)
                                                } else {
                                                    MaterialTheme.typography.labelSmall
                                                },
                                                fontWeight = FontWeight.SemiBold,
                                                color = bTint?.let { statusForegroundFor(it) } ?: MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                                maxLines = 1,
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                    Icon(
                                        imageVector = VaultIcons.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
