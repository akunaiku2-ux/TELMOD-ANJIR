/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.components

/**
 * Kontrol sakral dua gerbang tulis: baris Drive sama Chat yang switches-nya jujur — buka kunci mana pun wajib lewat dialog konfirmasi yang bilang scope sebelah tetap terkunci, sedangkan ngunci lagi langsung jepret tanpa drama. Dipakai ulang persis sama di Keamanan dan tab Chat biar state-nya nggak pernah ribut sendiri.
 */

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import vaultline.client.WriteScope

/**
 * Satu baris kendali gerbang tulis: badge tonal 40dp, judul + penjelasan scope,
 * label status live (Hanya-baca/Aktif), dan Switch. Ketukan switch diteruskan
 * sebagai [onToggle] — keputusan "dialog dulu" atau "kunci langsung" ada di
 * pemanggil supaya Keamanan dan tab Chat berperilaku identik.
 */
@Composable
fun WriteGateScopeRow(
    title: String,
    description: String,
    icon: ImageVector,
    locked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExpressiveIconBadge(
            icon = icon,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            sizeDp = 40,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = stringResource(
                    if (locked) R.string.gate_status_readonly else R.string.gate_status_active,
                ),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (locked) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.padding(bottom = 2.dp),
            )
            Switch(
                checked = !locked,
                onCheckedChange = { onToggle() },
            )
        }
    }
}

/**
 * Dialog konfirmasi eksplisit sebelum membuka kunci satu scope: menyebut persis
 * apa yang dibuka scope ini dan menegaskan scope sebelah tidak ikut terbuka
 * (beserta status live-nya saat dialog dibuka). Satu-satunya jalan membuka
 * kunci — dipakai Keamanan dan kartu gerbang di tab Chat.
 */
@Composable
fun WriteGateConfirmDialog(
    scope: WriteScope,
    driveLocked: Boolean,
    chatLocked: Boolean,
    onConfirmUnlock: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDrive = scope == WriteScope.DRIVE
    val otherLocked = if (isDrive) chatLocked else driveLocked
    val otherName = stringResource(
        if (isDrive) R.string.settings_chat_write_title else R.string.settings_drive_write_title,
    )
    val otherStatus = stringResource(
        if (otherLocked) R.string.gate_status_readonly else R.string.gate_status_active,
    )
    ExpressiveConfirmDialog(
        title = stringResource(
            if (isDrive) R.string.gate_unlock_drive_title else R.string.gate_unlock_chat_title,
        ),
        body = stringResource(
            if (isDrive) R.string.gate_unlock_drive_body else R.string.gate_unlock_chat_body,
            otherName,
            otherStatus,
        ),
        confirmLabel = stringResource(R.string.gate_unlock_confirm),
        onConfirm = onConfirmUnlock,
        onDismiss = onDismiss,
        cancelLabel = stringResource(R.string.action_cancel),
        modifier = modifier,
    )
}
