/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.screens

/**
 * Layar migrasi Teldrive yang rapi dan borderless: hasil impor sekarang pake ringkasan pill tonal + label status terlokalisasi (`Selesai` / `Ada Peringatan` / `Gagal`), catatan channel yang ringkas tanpa kotak berat, wavy progress saat narik DB, dan accordion `VaultlineExpandableSection` buat dump offline serta alat lanjutan mode aman.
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.Formatters
import com.example.ui.MainUiState
import com.example.ui.components.ExpressiveIconBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.VaultlineExpandableSection
import com.example.ui.components.VaultlineWavyLinearProgressIndicator
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.ExpressiveRadii
import com.example.ui.components.fluidCardShape
import com.example.ui.components.isAppleFluid
import com.example.ui.components.fluidControlShape
import com.example.ui.components.fluidGroupedShape
import com.example.ui.components.fluidSheetShape
import com.example.ui.components.fluidTagShape
import com.example.ui.theme.expressiveWriteEnabledTone
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.VaultlineExpressiveShapes
import com.example.ui.components.fluidExpressiveRadius
import vaultline.model.ImportVerdict
import vaultline.model.SelfCheckStatus

private const val PG_DUMP_CMD =
    "pg_dump --format=plain --no-owner --no-privileges --schema=teldrive \"\$DATABASE_URL\" > teldrive_dump.sql"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImporterScreen(
    state: MainUiState,
    onConnectPostgres: (String, String) -> Unit,
    onPickDump: () -> Unit,
    onVerifySamples: () -> Unit,
    onBackfillSizes: () -> Unit,
    onCopyNotice: () -> Unit,
    onOpenChannels: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    var pgUri by remember { mutableStateOf("") }
    var showPgUri by remember { mutableStateOf(false) }
    var userIdFilter by remember { mutableStateOf("") }
    var showOfflineSection by remember { mutableStateOf(false) }
    var showAdvancedSection by remember(state.verificationReport != null) {
        mutableStateOf(state.verificationReport != null)
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1000.dp)
                .imePadding(),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(fluidExpressiveRadius(VaultlineExpressiveShapes.cardStandard)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.importer_rules_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "• ${stringResource(R.string.importer_rules_channel)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "• ${stringResource(R.string.importer_rules_account)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (state.isLoading) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        VaultlineWavyLinearProgressIndicator(indeterminate = true)
                        state.progressMessage?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ExpressiveIconBadge(
                                icon = Icons.Outlined.CloudDownload,
                                tint = MaterialTheme.colorScheme.primary,
                                                                sizeDp = 42,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    stringResource(R.string.importer_pg_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    stringResource(R.string.importer_pg_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        OutlinedTextField(
                            value = pgUri,
                            onValueChange = { pgUri = it },
                            label = { Text(stringResource(R.string.importer_pg_uri_label)) },
                            visualTransformation = if (showPgUri) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = if (showPgUri) KeyboardType.Uri else KeyboardType.Password,
                                autoCorrectEnabled = false,
                            ),
                            trailingIcon = {
                                IconButton(onClick = { showPgUri = !showPgUri }) {
                                    Icon(
                                        imageVector = if (showPgUri) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = stringResource(R.string.cd_more_options),
                                    )
                                }
                            },
                            singleLine = true,
                            shape = fluidControlShape(),
                            modifier = Modifier.fillMaxWidth().testTag("importer_pg_uri_input"),
                        )
                        OutlinedTextField(
                            value = userIdFilter,
                            onValueChange = { userIdFilter = it },
                            label = { Text(stringResource(R.string.importer_user_id_optional)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = fluidControlShape(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = {
                                val submitted = pgUri
                                pgUri = ""
                                onConnectPostgres(submitted, userIdFilter)
                            },
                            enabled = !state.isLoading && pgUri.isNotBlank(),
                            shape = fluidControlShape(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("importer_pg_connect_button"),
                        ) {
                            Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.importer_pg_connect_btn))
                        }
                    }
                }
            }

            state.importReport?.let { report ->
                item {
                    val status = when (report.verdict) {
                        ImportVerdict.PASSED -> SelfCheckStatus.OK
                        ImportVerdict.PASSED_WITH_WARNINGS -> SelfCheckStatus.WARN
                        ImportVerdict.FAILED -> SelfCheckStatus.FAIL
                    }
                    val verdictLabel = when (report.verdict) {
                        ImportVerdict.PASSED -> stringResource(R.string.importer_verdict_passed)
                        ImportVerdict.PASSED_WITH_WARNINGS -> stringResource(R.string.importer_verdict_warnings)
                        ImportVerdict.FAILED -> stringResource(R.string.importer_verdict_failed)
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(fluidExpressiveRadius(VaultlineExpressiveShapes.cardHero)),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    stringResource(R.string.importer_verdict),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    StatusPill(verdictLabel, status)
                                    IconButton(
                                        onClick = {
                                            val text = buildString {
                                                appendLine("Verdict: $verdictLabel")
                                                appendLine("Files: ${report.filesImported}/${report.filesSource} | Parts: ${report.partsImported}/${report.partsSource}")
                                                appendLine("Bytes: ${report.bytesImported}/${report.bytesSource}")
                                                if (report.availableUserIds.isNotEmpty()) {
                                                    appendLine("Users: ${report.availableUserIds.joinToString(", ")}")
                                                }
                                                if (report.warnings.isNotEmpty()) {
                                                    appendLine("Warnings:")
                                                    report.warnings.forEach { appendLine("- $it") }
                                                }
                                                if (report.errors.isNotEmpty()) {
                                                    appendLine("Errors:")
                                                    report.errors.forEach { appendLine("- $it") }
                                                }
                                            }
                                            clipboard.setText(AnnotatedString(text))
                                            onCopyNotice()
                                        },
                                        modifier = Modifier.testTag("importer_copy_report_button"),
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = stringResource(R.string.msg_copied))
                                    }
                                }
                            }
                            if (report.availableUserIds.size > 1) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    report.availableUserIds.forEach { uid ->
                                        val uidStr = uid.toString()
                                        FilterChip(
                                            selected = userIdFilter.trim() == uidStr,
                                            onClick = { userIdFilter = uidStr },
                                            label = { Text("user_id: $uidStr", style = MonoNumericStyle) },
                                            modifier = Modifier.testTag("importer_user_chip_$uidStr"),
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ImporterMetricTile(
                                    label = stringResource(R.string.importer_files_label),
                                    value = "${report.filesImported} / ${report.filesSource}",
                                    modifier = Modifier.weight(1f),
                                )
                                ImporterMetricTile(
                                    label = stringResource(R.string.importer_parts_label),
                                    value = "${report.partsImported} / ${report.partsSource}",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "${stringResource(R.string.importer_bytes_delta)}: ${Formatters.formatBytes(report.bytesImported - report.bytesSource)} (${Formatters.formatBytes(report.bytesImported)})",
                                    style = MonoNumericStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    "${stringResource(R.string.importer_encrypted_rows)}: ${report.encryptedRows}",
                                    style = MonoNumericStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    "${stringResource(R.string.importer_orphan_parts)}: ${report.orphanParts}",
                                    style = MonoNumericStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    "${stringResource(R.string.importer_missing_sizes)}: ${report.partsMissingSize}",
                                    style = MonoNumericStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (report.sourceAccountMismatch) {
                                val warnTone = expressiveWriteEnabledTone()
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = warnTone.container,
                                    shape = fluidCardShape(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.WarningAmber,
                                            contentDescription = null,
                                            tint = warnTone.foreground,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = stringResource(R.string.importer_mismatch_title),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = warnTone.foreground,
                                            )
                                            Text(
                                                text = stringResource(
                                                    R.string.importer_mismatch_body,
                                                    report.userId?.toString() ?: "—",
                                                    report.activeAccountUserId?.toString() ?: "—",
                                                ),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = warnTone.foreground,
                                            )
                                        }
                                    }
                                }
                            }
                            if (report.boundChannelIds.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.importer_bound_channels_label, report.boundChannelIds.size),
                                        style = MonoNumericStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                    FilledTonalButton(
                                        onClick = onOpenChannels,
                                        shape = fluidControlShape(),
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("importer_open_channels_button"),
                                    ) {
                                        Icon(Icons.Outlined.Dns, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.importer_open_channels))
                                    }
                                }
                            }
                            Text(
                                text = stringResource(R.string.importer_channel_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (report.partsMissingSize > 0) {
                                FilledTonalButton(
                                    onClick = onBackfillSizes,
                                    enabled = !state.isLoading,
                                    shape = fluidControlShape(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("importer_inline_backfill_button"),
                                ) {
                                    Text(stringResource(R.string.action_backfill_sizes))
                                }
                            }
                            val visibleWarnings = remember(report.warnings, report.partsMissingSize) {
                                if (report.partsMissingSize > 0) {
                                    report.warnings.filterNot { it.contains("missing plain_size", ignoreCase = true) }
                                } else {
                                    report.warnings
                                }
                            }
                            if (visibleWarnings.isNotEmpty() || report.errors.isNotEmpty()) {
                                SelectionContainer {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        visibleWarnings.forEach {
                                            Text(
                                                "• $it",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.tertiary,
                                            )
                                        }
                                        report.errors.forEach {
                                            Text(
                                                "• $it",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                VaultlineExpandableSection(
                    title = stringResource(R.string.importer_offline_section),
                    icon = Icons.Outlined.UploadFile,
                    expanded = showOfflineSection,
                    onToggle = { showOfflineSection = !showOfflineSection },
                    testTag = "importer_offline_toggle",
                ) {
                    Text(
                        stringResource(R.string.importer_command_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = if (isAppleFluid()) fluidCardShape() else RoundedCornerShape(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(PG_DUMP_CMD, style = MonoCodeStyle, modifier = Modifier.weight(1f))
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(PG_DUMP_CMD))
                                    onCopyNotice()
                                },
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = stringResource(R.string.msg_copied))
                            }
                        }
                    }
                    FilledTonalButton(
                        onClick = onPickDump,
                        enabled = !state.isLoading,
                        shape = fluidControlShape(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("importer_pick_button"),
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.importer_pick_file))
                    }
                }
            }

            item {
                VaultlineExpandableSection(
                    title = stringResource(R.string.importer_advanced_section),
                    icon = Icons.Outlined.Tune,
                    expanded = showAdvancedSection,
                    onToggle = { showAdvancedSection = !showAdvancedSection },
                    testTag = "importer_advanced_toggle",
                ) {
                    Text(
                        stringResource(R.string.importer_sample_disclaimer),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        FilledTonalButton(
                            onClick = onVerifySamples,
                            shape = fluidControlShape(),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("importer_verify_button"),
                        ) {
                            Text(
                                stringResource(R.string.action_verify_sample),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        FilledTonalButton(
                            onClick = onBackfillSizes,
                            shape = fluidControlShape(),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("importer_backfill_button"),
                        ) {
                            Text(
                                stringResource(R.string.action_backfill_sizes),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    state.verificationReport?.let { vr ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${vr.samples.size} (${vr.durationMs} ms)", style = MonoNumericStyle)
                            StatusPill(
                                text = stringResource(if (vr.passed) R.string.status_ok else R.string.status_fail),
                                status = if (vr.passed) SelfCheckStatus.OK else SelfCheckStatus.FAIL,
                            )
                        }
                        if (vr.missingCategories.isNotEmpty()) {
                            Text(
                                vr.missingCategories.joinToString(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImporterMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = fluidCardShape(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MonoNumericStyle.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
