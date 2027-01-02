/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.screens

/**
 * Layar login Telegram berbasis wizard langkah yang lebih tenang dan tanpa border kaku: kalau udah terhubung langsung nunjukin kartu profil akun & tombol aksi cepat; kalau belum login nunjukin pill langkah terlokalisasi, form API yang bisa dilipat, OTP, 2FA SRP, dan QR dinamis, semua aman sama `imePadding()`.
 */

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.MainUiState
import com.example.ui.components.ExpressiveIconBadge
import com.example.ui.components.QrCodeMatrix
import com.example.ui.components.StatusPill
import com.example.ui.components.VaultlineLoadingIndicator
import com.example.ui.components.VaultlineTonalBadge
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.example.ui.theme.StatusFailColor
import com.example.ui.theme.StatusOkColor
import com.example.ui.theme.VaultlineExpressiveShapes
import com.example.ui.components.fluidExpressiveRadius
import com.example.ui.theme.statusFailForeground
import com.example.ui.theme.statusOkForeground
import kotlinx.coroutines.delay
import vaultline.model.AuthStep
import vaultline.model.SelfCheckStatus

@Composable
fun AuthScreen(
    state: MainUiState,
    onSaveCredentials: (String, String, Boolean) -> Unit,
    onSendCode: (String) -> Unit,
    onResendCode: () -> Unit,
    onSubmitOtp: (String) -> Unit,
    onSubmit2fa: (String) -> Unit,
    onStartQr: () -> Unit,
    onCancelQr: () -> Unit,
    onFinishSetup: () -> Unit,
    onLogout: () -> Unit,
    onManageAccounts: () -> Unit = {},
    onGoHome: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var apiId by remember { mutableStateOf("") }
    var apiHash by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showApiForm by remember(state.hasApiCredentials) { mutableStateOf(!state.hasApiCredentials) }

    val qrExpiresAt = state.authState.qrExpiresAtMs
    val resendAt = state.authState.codeResendAvailableAtMs
    LaunchedEffect(qrExpiresAt, resendAt) {
        if (qrExpiresAt != null || resendAt != null) {
            while (true) {
                val current = System.currentTimeMillis()
                nowMs = current
                val qrDone = qrExpiresAt == null || current >= qrExpiresAt
                val resendDone = resendAt == null || current >= resendAt
                if (qrDone && resendDone) break
                delay(1000L)
            }
        }
    }

    val auth = state.authState
    val isBusy = auth.isBusy
    val isAuthenticated = auth.step == AuthStep.AUTHENTICATED
    val statusLabel = when {
        auth.step == AuthStep.AUTHENTICATED -> stringResource(R.string.auth_step_done)
        auth.qrUri != null -> stringResource(R.string.auth_step_qr)
        auth.step == AuthStep.CODE_SENT -> stringResource(R.string.auth_step_otp)
        auth.step == AuthStep.PASSWORD_REQUIRED -> stringResource(R.string.auth_step_2fa)
        !state.hasApiCredentials -> stringResource(R.string.auth_step_credentials)
        else -> stringResource(R.string.auth_step_phone)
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
            if (isAuthenticated) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth().testTag("auth_connected_card"),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(fluidExpressiveRadius(VaultlineExpressiveShapes.cardHero)),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    ExpressiveIconBadge(
                                        icon = Icons.Outlined.CheckCircle,
                                        tint = statusOkForeground(),
                                        containerColor = StatusOkColor.copy(alpha = 0.14f),
                                        sizeDp = 46,
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = stringResource(R.string.auth_connected_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = auth.displayName?.takeIf { it.isNotBlank() }
                                                ?: auth.username?.let { "@$it" }
                                                ?: stringResource(R.string.auth_status_connected),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                StatusPill(text = statusLabel, status = SelfCheckStatus.OK)
                            }

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = fluidCardShape(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    auth.username?.takeIf { it.isNotBlank() }?.let { uname ->
                                        Text(
                                            text = "@$uname",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                    auth.phoneMasked?.takeIf { it.isNotBlank() }?.let { masked ->
                                        Text(
                                            text = masked,
                                            style = MonoNumericStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    auth.userId?.let { uid ->
                                        Text(
                                            text = "ID: $uid",
                                            style = MonoCodeStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Spacer(modifier = Modifier.size(2.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        VaultlineTonalBadge(
                                            text = stringResource(if (auth.useTestDc) R.string.auth_env_test else R.string.auth_env_prod),
                                            containerColor = if (auth.useTestDc) {
                                                expressiveWriteEnabledTone().container
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            contentColor = if (auth.useTestDc) {
                                                expressiveWriteEnabledTone().foreground
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                        auth.homeDc?.let { dc ->
                                            VaultlineTonalBadge(text = if (auth.useTestDc) "TEST DC$dc" else "DC$dc")
                                        }
                                    }
                                }
                            }

                            Text(
                                text = stringResource(R.string.auth_connected_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            Button(
                                onClick = onGoHome,
                                shape = fluidControlShape(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("auth_go_home_button"),
                            ) {
                                Text(stringResource(R.string.auth_go_home))
                            }

                            FilledTonalButton(
                                onClick = onManageAccounts,
                                shape = fluidControlShape(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("auth_manage_accounts_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AccountCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.auth_manage_accounts))
                            }

                            TextButton(
                                onClick = onLogout,
                                enabled = !isBusy,
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("auth_logout_button"),
                            ) {
                                Text(stringResource(R.string.action_logout))
                            }
                        }
                    }
                }
            } else {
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
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    ExpressiveIconBadge(
                                        icon = Icons.Outlined.Shield,
                                        tint = MaterialTheme.colorScheme.primary,
                                                                                sizeDp = 42,
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            stringResource(R.string.tool_auth),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = stringResource(R.string.auth_tap_to_sign_in),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                StatusPill(text = statusLabel, status = SelfCheckStatus.WARN)
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                VaultlineTonalBadge(
                                    text = stringResource(if (auth.useTestDc) R.string.auth_env_test else R.string.auth_env_prod),
                                )
                                auth.homeDc?.let { dc ->
                                    VaultlineTonalBadge(text = if (auth.useTestDc) "TEST DC$dc" else "DC$dc")
                                }
                                StatusPill(
                                    text = stringResource(
                                        if (state.hasApiCredentials) R.string.auth_creds_configured else R.string.auth_creds_missing,
                                    ),
                                    status = if (state.hasApiCredentials) SelfCheckStatus.OK else SelfCheckStatus.WARN,
                                )
                            }
                        }
                    }
                }
            }

            if (isBusy) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { liveRegion = LiveRegionMode.Polite }
                            .testTag("auth_busy_banner"),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = fluidCardShape(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            VaultlineLoadingIndicator(size = 24.dp)
                            Text(
                                text = auth.authBusyMessage ?: stringResource(R.string.auth_connecting),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            auth.authError?.let { errorText ->
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { liveRegion = LiveRegionMode.Polite }
                            .testTag("auth_error_banner"),
                        color = StatusFailColor.copy(alpha = 0.12f),
                        shape = fluidCardShape(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = statusFailForeground(),
                                modifier = Modifier.size(20.dp),
                            )
                            SelectionContainer(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = errorText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            if (!isAuthenticated) {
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    ExpressiveIconBadge(
                                        icon = Icons.Outlined.Key,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        sizeDp = 36,
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = if (state.hasApiCredentials && !showApiForm) {
                                            stringResource(R.string.auth_creds_configured)
                                        } else {
                                            stringResource(R.string.auth_api_id)
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                if (state.hasApiCredentials) {
                                    TextButton(
                                        onClick = { showApiForm = !showApiForm },
                                        modifier = Modifier.testTag("auth_toggle_api_form_button"),
                                    ) {
                                        Text(stringResource(R.string.auth_change_api_creds))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = if (showApiForm) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                            AnimatedVisibility(
                                visible = showApiForm,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut(),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        stringResource(R.string.auth_api_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    OutlinedTextField(
                                        value = apiId,
                                        onValueChange = { apiId = it },
                                        label = { Text(stringResource(R.string.auth_api_id)) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = fluidControlShape(),
                                        modifier = Modifier.fillMaxWidth().testTag("auth_api_id_input"),
                                    )
                                    OutlinedTextField(
                                        value = apiHash,
                                        onValueChange = { apiHash = it },
                                        label = { Text(stringResource(R.string.auth_api_hash)) },
                                        visualTransformation = PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                                        singleLine = true,
                                        shape = fluidControlShape(),
                                        modifier = Modifier.fillMaxWidth().testTag("auth_api_hash_input"),
                                    )
                                    Text(
                                        text = stringResource(R.string.auth_env_hint_diag),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Button(
                                        onClick = { onSaveCredentials(apiId, apiHash, auth.useTestDc) },
                                        enabled = apiId.isNotBlank() && apiHash.isNotBlank() && !isBusy,
                                        shape = fluidControlShape(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("auth_save_creds_button"),
                                    ) {
                                        Text(stringResource(R.string.action_save))
                                    }
                                }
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
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ExpressiveIconBadge(
                                    icon = Icons.Outlined.QrCode2,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    sizeDp = 36,
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    stringResource(R.string.action_sign_in),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it },
                                label = { Text(stringResource(R.string.auth_phone)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                enabled = !isBusy,
                                shape = fluidControlShape(),
                                modifier = Modifier.fillMaxWidth().testTag("auth_phone_input"),
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Button(
                                    onClick = { onSendCode(phone) },
                                    enabled = phone.isNotBlank() && !isBusy,
                                    shape = fluidControlShape(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("auth_send_code_button"),
                                ) {
                                    Text(stringResource(R.string.auth_send_code))
                                }
                                FilledTonalButton(
                                    onClick = onStartQr,
                                    enabled = !isBusy,
                                    shape = fluidControlShape(),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("auth_qr_button"),
                                ) {
                                    Text(stringResource(R.string.auth_qr_login))
                                }
                            }

                            auth.qrUri?.let { qr ->
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    QrCodeMatrix(
                                        payload = qr,
                                        description = stringResource(R.string.cd_qr_code),
                                    )
                                    if (qrExpiresAt != null) {
                                        val remainSec = ((qrExpiresAt - nowMs) / 1000L).coerceAtLeast(0L)
                                        StatusPill(
                                            text = stringResource(R.string.auth_qr_expires_in, remainSec),
                                            status = if (remainSec > 10L) SelfCheckStatus.OK else SelfCheckStatus.WARN,
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.auth_qr_instructions),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        FilledTonalButton(
                                            onClick = onStartQr,
                                            enabled = !isBusy,
                                            shape = fluidControlShape(),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("auth_refresh_qr_button"),
                                        ) {
                                            Text(stringResource(R.string.auth_refresh_qr))
                                        }
                                        TextButton(
                                            onClick = onCancelQr,
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("auth_cancel_qr_button"),
                                        ) {
                                            Text(stringResource(R.string.auth_cancel_qr))
                                        }
                                    }
                                }
                            }

                            if (auth.step == AuthStep.CODE_SENT) {
                                val maskedTarget = auth.phoneMasked.orEmpty()
                                val deliveryText = when (auth.codeDeliveryType) {
                                    "APP" -> stringResource(R.string.auth_code_sent_app, maskedTarget)
                                    "SMS", "SMS_WORD", "SMS_PHRASE", "FIREBASE_SMS" -> stringResource(R.string.auth_code_sent_sms, maskedTarget)
                                    "CALL", "FLASH_CALL", "MISSED_CALL" -> stringResource(R.string.auth_code_sent_call, maskedTarget)
                                    "EMAIL" -> stringResource(R.string.auth_code_sent_email, auth.codeEmailPattern ?: maskedTarget)
                                    "FRAGMENT_SMS" -> stringResource(R.string.auth_code_sent_fragment, maskedTarget)
                                    else -> stringResource(R.string.auth_code_sent_generic, auth.codeDeliveryType ?: "Telegram", maskedTarget)
                                }
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = if (isAppleFluid()) fluidCardShape() else RoundedCornerShape(14.dp),
                                ) {
                                    Text(
                                        text = deliveryText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(12.dp),
                                    )
                                }
                                OutlinedTextField(
                                    value = otp,
                                    onValueChange = { otp = it },
                                    label = { Text(stringResource(R.string.auth_otp)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    enabled = !isBusy,
                                    shape = fluidControlShape(),
                                    modifier = Modifier.fillMaxWidth().testTag("auth_otp_input"),
                                )
                                Button(
                                    onClick = { onSubmitOtp(otp) },
                                    enabled = otp.isNotBlank() && !isBusy,
                                    shape = fluidControlShape(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("auth_submit_otp_button"),
                                ) {
                                    Text(stringResource(R.string.auth_submit_code))
                                }
                                val resendRemainSec = resendAt?.let { ((it - nowMs) / 1000L).coerceAtLeast(0L) } ?: 0L
                                FilledTonalButton(
                                    onClick = onResendCode,
                                    enabled = !isBusy && resendRemainSec == 0L,
                                    shape = fluidControlShape(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("auth_resend_code_button"),
                                ) {
                                    Text(
                                        if (resendRemainSec > 0L) {
                                            stringResource(R.string.auth_resend_in, resendRemainSec)
                                        } else {
                                            stringResource(R.string.auth_resend_code)
                                        },
                                    )
                                }
                            }

                            if (auth.step == AuthStep.PASSWORD_REQUIRED) {
                                auth.passwordHint?.takeIf { it.isNotBlank() }?.let { hint ->
                                    Text(
                                        text = hint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                OutlinedTextField(
                                    value = password,
                                    onValueChange = { password = it },
                                    label = { Text(stringResource(R.string.auth_2fa)) },
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                                    singleLine = true,
                                    enabled = !isBusy,
                                    shape = fluidControlShape(),
                                    modifier = Modifier.fillMaxWidth().testTag("auth_2fa_input"),
                                )
                                Button(
                                    onClick = { onSubmit2fa(password); password = "" },
                                    enabled = password.isNotEmpty() && !isBusy,
                                    shape = fluidControlShape(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("auth_submit_2fa_button"),
                                ) {
                                    Text(stringResource(R.string.auth_submit_password))
                                }
                            }

                            if (auth.step == AuthStep.CHANNEL_SETUP) {
                                Button(
                                    onClick = onFinishSetup,
                                    shape = fluidControlShape(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("auth_finish_setup_button"),
                                ) {
                                    Text(stringResource(R.string.auth_finish_setup))
                                }
                            }

                            if (auth.step != AuthStep.UNCONFIGURED && auth.step != AuthStep.SIGNED_OUT) {
                                TextButton(
                                    onClick = onLogout,
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("auth_logout_button"),
                                ) {
                                    Text(stringResource(R.string.action_logout))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
