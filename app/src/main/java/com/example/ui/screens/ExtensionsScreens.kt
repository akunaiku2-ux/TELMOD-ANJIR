/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.ui.screens

/**
 * Layar tambahan buat multi-akun Telegram, wizard enkripsi opt-in TDE1/TDKB, dialog unduhan HTTP/BitTorrent, pemindai histori channel, sama kartu backup konfigurasi VLCF. Semuanya dipoles ke gaya tonal borderless 28dp tanpa border kaku, ID internal akun dipindahin ke dialog detail, dan form aman dari keyboard clipping.
 */

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
import com.example.ui.components.StatusPill
import com.example.ui.components.VaultlineConnectedButtonGroup
import com.example.ui.components.VaultlineEmptyState
import com.example.ui.components.VaultlineSegmentedItem
import com.example.ui.components.VaultlineWavyLinearProgressIndicator
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.ExpressiveRadii
import com.example.ui.components.fluidCardShape
import com.example.ui.components.fluidControlShape
import com.example.ui.components.fluidGroupedShape
import com.example.ui.components.fluidSheetShape
import com.example.ui.components.fluidTagShape
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.StatusOkColor
import com.example.ui.theme.StatusWarnColor
import com.example.ui.theme.VaultlineExpressiveShapes
import com.example.ui.components.fluidExpressiveRadius
import com.example.ui.theme.statusOkForeground
import com.example.ui.theme.statusWarnForeground
import vaultline.engine.TdkbKeyBackup
import vaultline.model.AccountSummary
import vaultline.model.AutoFolderTemplate
import vaultline.model.ScanCandidateGroup
import vaultline.model.SelfCheckStatus

fun Modifier.dpadActivatable(onActivate: () -> Unit): Modifier =
    this
        .focusable()
        .onKeyEvent { event ->
            if (event.type == KeyEventType.KeyUp &&
                (event.key == Key.Enter || event.key == Key.NumPadEnter || event.key == Key.DirectionCenter)
            ) {
                onActivate()
                true
            } else {
                false
            }
        }

fun isOnCellularNetwork(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) &&
        !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
}

@Composable
fun AccountsManagerScreen(
    accounts: List<AccountSummary>,
    activeAccountId: String?,
    onAddAccount: (String) -> Unit,
    onSwitchAccount: (String) -> Unit,
    onRemoveAccount: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var pendingRemove by remember { mutableStateOf<AccountSummary?>(null) }
    var detailAccount by remember { mutableStateOf<AccountSummary?>(null) }
    var deleteLocal by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 1000.dp),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.accounts_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                    )
                    Button(
                        onClick = { showAddDialog = true },
                        shape = fluidControlShape(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("add_account_button"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.accounts_add))
                    }
                }
            }

            itemsIndexed(accounts, key = { _, acc -> acc.accountId }) { idx, acc ->
                val isActive = acc.accountId == activeAccountId || acc.isActive
                val displayLabel = acc.displayName?.takeIf { it.isNotBlank() }
                    ?: acc.username
                    ?: stringResource(R.string.nav_accounts)
                val initial = displayLabel.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "V"
                VaultlineSegmentedItem(
                    index = idx,
                    count = accounts.size,
                    containerColor = if (isActive) {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(fluidCardShape())
                                    .background(
                                        if (isActive) MaterialTheme.colorScheme.surfaceContainerHigh
                                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = initial,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isActive) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val subtitle = acc.username?.let { "@$it" }
                                    ?: acc.tgUserId?.toString()
                                    ?: stringResource(R.string.accounts_write_enabled)
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (isActive) {
                                StatusPill(text = stringResource(R.string.accounts_active), status = SelfCheckStatus.OK)
                            }
                            IconButton(onClick = { detailAccount = acc }) {
                                Icon(
                                    Icons.Outlined.Info,
                                    contentDescription = stringResource(R.string.action_view_details),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (acc.isPremium) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatusPill(text = stringResource(R.string.accounts_premium), status = SelfCheckStatus.OK)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!isActive) {
                                Button(
                                    onClick = { onSwitchAccount(acc.accountId) },
                                    shape = fluidControlShape(),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("switch_account_${acc.accountId}")
                                        .dpadActivatable { onSwitchAccount(acc.accountId) },
                                ) {
                                    Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.accounts_switch))
                                }
                            }
                            FilledTonalButton(
                                onClick = {
                                    deleteLocal = false
                                    pendingRemove = acc
                                },
                                shape = fluidControlShape(),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("remove_account_${acc.accountId}"),
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.accounts_remove))
                            }
                        }
                    }
                }
            }
        }
    }

    detailAccount?.let { acc ->
        AlertDialog(
            onDismissRequest = { detailAccount = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            shape = RoundedCornerShape(fluidExpressiveRadius(VaultlineExpressiveShapes.dialog)),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.accounts_details_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = acc.displayName?.takeIf { it.isNotBlank() } ?: acc.username ?: "-",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${stringResource(R.string.accounts_id_label)}: ${acc.accountId}",
                        style = MonoCodeStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    acc.tgUserId?.let { uid ->
                        Text(
                            text = "Telegram ID: $uid",
                            style = MonoCodeStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = "${stringResource(R.string.accounts_mode_label)}: " + stringResource(R.string.accounts_write_enabled),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { detailAccount = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            shape = RoundedCornerShape(fluidExpressiveRadius(VaultlineExpressiveShapes.dialog)),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.accounts_add_title)) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text(stringResource(R.string.accounts_name_label)) },
                    singleLine = true,
                    shape = fluidControlShape(),
                    modifier = Modifier.fillMaxWidth().testTag("new_account_name_input"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddAccount(newName.trim().ifEmpty { "Account ${accounts.size + 1}" })
                        newName = ""
                        showAddDialog = false
                    },
                    shape = fluidControlShape(),
                    modifier = Modifier.testTag("confirm_add_account_button"),
                ) {
                    Text(stringResource(R.string.accounts_add))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    pendingRemove?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingRemove = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            shape = RoundedCornerShape(fluidExpressiveRadius(VaultlineExpressiveShapes.dialog)),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.accounts_remove_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.accounts_remove_body, target.displayName ?: target.username ?: target.accountId.take(8)))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { deleteLocal = !deleteLocal },
                    ) {
                        Checkbox(checked = deleteLocal, onCheckedChange = { deleteLocal = it })
                        Text(stringResource(R.string.accounts_delete_local), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveAccount(target.accountId, deleteLocal)
                        pendingRemove = null
                    },
                    shape = fluidControlShape(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("confirm_remove_account_button"),
                ) {
                    Text(stringResource(R.string.accounts_remove))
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

@Composable
fun EncryptionWizardScreen(
    state: MainUiState,
    onCreateKey: (label: String, hint: String, passphrase: CharArray, iterations: Int, onBackupReady: (String, ByteArray) -> Unit) -> Unit,
    onSetActiveKey: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val ioScope = rememberCoroutineScope()
    var label by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf("") }
    var passphrase by remember { mutableStateOf("") }
    var iterations by remember { mutableIntStateOf(TdkbKeyBackup.DEFAULT_ITERATIONS) }
    var pendingSaveBlob by remember { mutableStateOf<ByteArray?>(null) }

    val saveBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        val blob = pendingSaveBlob
        pendingSaveBlob = null
        if (uri != null && blob != null) {
            ioScope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val out = context.contentResolver.openOutputStream(uri)
                            ?: error("Output stream unavailable")
                        out.use { it.write(blob) }
                    }.isSuccess
                }
                val msg = if (ok) R.string.msg_saved else R.string.msg_backup_save_failed
                Toast.makeText(context, resources.getString(msg), Toast.LENGTH_SHORT).show()
            }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 1000.dp).imePadding(),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Surface(
                    shape = fluidCardShape(),
                    color = StatusWarnColor.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = statusWarnForeground(),
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(R.string.encryption_legacy_banner),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(fluidExpressiveRadius(VaultlineExpressiveShapes.cardHero)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.encryption_create_key),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        OutlinedTextField(
                            value = label,
                            onValueChange = { label = it },
                            label = { Text(stringResource(R.string.encryption_key_label)) },
                            singleLine = true,
                            shape = fluidControlShape(),
                            modifier = Modifier.fillMaxWidth().testTag("encryption_label_input"),
                        )
                        OutlinedTextField(
                            value = hint,
                            onValueChange = { hint = it },
                            label = { Text(stringResource(R.string.encryption_key_hint)) },
                            singleLine = true,
                            shape = fluidControlShape(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = passphrase,
                            onValueChange = { passphrase = it },
                            label = { Text(stringResource(R.string.encryption_passphrase)) },
                            singleLine = true,
                            shape = fluidControlShape(),
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                autoCorrectEnabled = false,
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("encryption_passphrase_input"),
                        )
                        Text(
                            text = "${stringResource(R.string.encryption_iterations)}: $iterations",
                            style = MonoNumericStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        VaultlineConnectedButtonGroup(
                            options = listOf(
                                ConnectedOption(100_000, "100k"),
                                ConnectedOption(300_000, "300k"),
                                ConnectedOption(600_000, "600k"),
                            ),
                            selected = iterations,
                            onSelect = { iterations = it },
                        )
                        Button(
                            onClick = {
                                val chars = passphrase.toCharArray()
                                onCreateKey(label, hint, chars, iterations) { fileName, blob ->
                                    pendingSaveBlob = blob
                                    saveBackupLauncher.launch(fileName)
                                }
                                label = ""
                                hint = ""
                                passphrase = ""
                            },
                            enabled = label.isNotBlank() && passphrase.length >= 8,
                            shape = fluidControlShape(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("create_encryption_key_button"),
                        ) {
                            Icon(Icons.Outlined.EnhancedEncryption, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.encryption_create_key))
                        }
                    }
                }
            }

            if (state.encryptionKeys.isEmpty()) {
                item {
                    VaultlineEmptyState(
                        icon = Icons.Outlined.Key,
                        title = stringResource(R.string.encryption_title),
                        body = stringResource(R.string.encryption_empty),
                    )
                }
            } else {
                itemsIndexed(state.encryptionKeys, key = { _, k -> k.keyId }) { idx, key ->
                    VaultlineSegmentedItem(index = idx, count = state.encryptionKeys.size) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ExpressiveIconBadge(
                                icon = Icons.Outlined.Key,
                                tint = if (key.isActiveForNewUploads) statusOkForeground() else MaterialTheme.colorScheme.onSurfaceVariant,
                                containerColor = if (key.isActiveForNewUploads) {
                                    StatusOkColor.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                sizeDp = 40,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(key.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "TDE1 · PBKDF2 ${key.kdfIterations / 1000}k" + if (key.hint.isNotBlank()) " · ${key.hint}" else "",
                                    style = MonoNumericStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (key.isActiveForNewUploads) {
                                TextButton(
                                    onClick = { onSetActiveKey(null) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(stringResource(R.string.encryption_disable_active))
                                }
                            } else {
                                FilledTonalButton(
                                    onClick = { onSetActiveKey(key.keyId) },
                                    shape = fluidControlShape(),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(stringResource(R.string.encryption_set_active))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddDownloadDialog(
    initialMagnet: String? = null,
    initialTorrentName: String? = null,
    initialTorrentBytes: ByteArray? = null,
    onDismiss: () -> Unit,
    onStartHttp: (
        url: String,
        connections: Int,
        allowLan: Boolean,
        expectedChecksum: String?,
        autoUpload: Boolean,
        deleteLocalAfterUpload: Boolean,
        directPipe: Boolean,
        folderTemplate: String,
        sortByMime: Boolean,
    ) -> Unit,
    onStartMagnet: (
        magnetUri: String,
        sequential: Boolean,
        autoStopSeeding: Boolean,
        autoUpload: Boolean,
        deleteLocalAfterUpload: Boolean,
        folderTemplate: String,
        sortByMime: Boolean,
    ) -> Unit,
    onStartTorrentBytes: (
        bytes: ByteArray,
        sequential: Boolean,
        autoStopSeeding: Boolean,
        autoUpload: Boolean,
        deleteLocalAfterUpload: Boolean,
        folderTemplate: String,
        sortByMime: Boolean,
    ) -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val onCellular = remember { isOnCellularNetwork(context) }
    val startsOnBt = !initialMagnet.isNullOrBlank() || initialTorrentBytes != null
    var tabIndex by remember { mutableIntStateOf(if (startsOnBt) 1 else 0) }

    var url by remember { mutableStateOf("") }
    var connections by remember { mutableFloatStateOf(4f) }
    var checksum by remember { mutableStateOf("") }
    var directPipe by remember { mutableStateOf(false) }
    var allowLan by remember { mutableStateOf(false) }
    var autoUpload by remember { mutableStateOf(false) }
    var deleteLocal by remember { mutableStateOf(false) }
    var sortByMime by remember { mutableStateOf(false) }
    var template by remember { mutableStateOf(if (startsOnBt) "Downloads/Torrents/{name}" else "Downloads/HTTP") }

    var magnetUri by remember { mutableStateOf(initialMagnet.orEmpty()) }
    var pickedTorrentName by remember { mutableStateOf(initialTorrentName) }
    var pickedTorrentBytes by remember { mutableStateOf(initialTorrentBytes) }
    var sequential by remember { mutableStateOf(false) }
    var autoStopSeeding by remember { mutableStateOf(true) }

    val ioScope = rememberCoroutineScope()
    val torrentPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            ioScope.launch {
                val maxBytes = 16 * 1024 * 1024
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { readBoundedBytes(it, maxBytes) }
                    }
                }
                result.onSuccess { bytes ->
                    if (bytes == null) {
                        Toast.makeText(context, resources.getString(R.string.msg_file_too_large, 16), Toast.LENGTH_SHORT).show()
                    } else if (bytes.isNotEmpty()) {
                        pickedTorrentBytes = bytes
                        pickedTorrentName = uri.lastPathSegment?.substringAfterLast('/') ?: "selected.torrent"
                    }
                }.onFailure { err ->
                    Toast.makeText(context, "${resources.getString(R.string.error_generic_prefix)} ${err.message.orEmpty()}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
                .imePadding()
                .padding(horizontal = 12.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (startsOnBt) stringResource(R.string.downloads_confirm_intent_title)
                else stringResource(R.string.downloads_modal_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (onCellular) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = StatusWarnColor.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = statusWarnForeground(), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.downloads_cellular_warning), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (startsOnBt) {
                    Text(stringResource(R.string.downloads_confirm_intent_body), style = MaterialTheme.typography.bodySmall)
                }

                VaultlineConnectedButtonGroup(
                    options = listOf(
                        ConnectedOption(0, stringResource(R.string.downloads_tab_http)),
                        ConnectedOption(1, stringResource(R.string.downloads_tab_bt)),
                    ),
                    selected = tabIndex,
                    onSelect = { idx ->
                        tabIndex = idx
                        if (idx == 0 && template == "Downloads/Torrents/{name}") template = "Downloads/HTTP"
                        if (idx == 1 && template == "Downloads/HTTP") template = "Downloads/Torrents/{name}"
                    },
                )

                if (tabIndex == 0) {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text(stringResource(R.string.downloads_url_label)) },
                        singleLine = true,
                        shape = fluidControlShape(),
                        modifier = Modifier.fillMaxWidth().testTag("http_download_url_input"),
                    )
                    Text(
                        text = stringResource(R.string.downloads_connections_label, connections.toInt()),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Slider(
                        value = connections,
                        onValueChange = { connections = it },
                        valueRange = 1f..16f,
                        steps = 14,
                    )
                    OutlinedTextField(
                        value = checksum,
                        onValueChange = { checksum = it },
                        label = { Text(stringResource(R.string.downloads_checksum_label)) },
                        singleLine = true,
                        shape = fluidControlShape(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    SwitchRow(stringResource(R.string.downloads_allow_lan), allowLan) { allowLan = it }
                    SwitchRow(stringResource(R.string.downloads_direct_pipe), directPipe) {
                        directPipe = it
                        if (it) autoUpload = false
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.downloads_dht_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                    OutlinedTextField(
                        value = magnetUri,
                        onValueChange = { magnetUri = it },
                        label = { Text(stringResource(R.string.downloads_magnet_label)) },
                        maxLines = 3,
                        shape = fluidControlShape(),
                        modifier = Modifier.fillMaxWidth().testTag("magnet_uri_input"),
                    )
                    FilledTonalButton(
                        onClick = { torrentPicker.launch(arrayOf("application/x-bittorrent", "application/octet-stream", "*/*")) },
                        shape = fluidControlShape(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(pickedTorrentName ?: stringResource(R.string.downloads_pick_torrent))
                    }
                    SwitchRow(stringResource(R.string.downloads_sequential), sequential) { sequential = it }
                    SwitchRow(stringResource(R.string.downloads_auto_stop_seed), autoStopSeeding) { autoStopSeeding = it }
                }

                SwitchRow(stringResource(R.string.downloads_auto_upload), autoUpload, enabled = !directPipe) {
                    autoUpload = it
                }
                if (autoUpload) {
                    SwitchRow(stringResource(R.string.downloads_delete_local), deleteLocal) { deleteLocal = it }
                }
                OutlinedTextField(
                    value = template,
                    onValueChange = { template = it },
                    label = { Text(stringResource(R.string.downloads_template_label)) },
                    isError = !AutoFolderTemplate.validate(template),
                    singleLine = true,
                    shape = fluidControlShape(),
                    modifier = Modifier.fillMaxWidth(),
                )
                SwitchRow(stringResource(R.string.downloads_sort_mime), sortByMime) { sortByMime = it }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        val safeTemplate = if (AutoFolderTemplate.validate(template)) template else "Downloads/HTTP"
                        if (tabIndex == 0) {
                            onStartHttp(url, connections.toInt(), allowLan, checksum.ifBlank { null }, autoUpload, deleteLocal, directPipe, safeTemplate, sortByMime)
                        } else {
                            val tb = pickedTorrentBytes
                            if (tb != null) {
                                onStartTorrentBytes(tb, sequential, autoStopSeeding, autoUpload, deleteLocal, safeTemplate, sortByMime)
                            } else {
                                onStartMagnet(magnetUri, sequential, autoStopSeeding, autoUpload, deleteLocal, safeTemplate, sortByMime)
                            }
                        }
                    },
                    enabled = if (tabIndex == 0) url.trim().startsWith("http") else (magnetUri.trim().startsWith("magnet:") || pickedTorrentBytes != null),
                    shape = fluidControlShape(),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_start_download_button"),
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.downloads_start))
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = enabled) { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelScannerSheet(
    state: MainUiState,
    onDismiss: () -> Unit,
    onScanNext: () -> Unit,
    onScanNewest: () -> Unit = onScanNext,
    onToggleCandidate: (String) -> Unit,
    onSetAllSelected: (Boolean) -> Unit = {},
    onImportSelected: () -> Unit,
) {
    val selectedItems = remember(state.scanCandidates) { state.scanCandidates.filter { it.selected } }
    val selectedCount = selectedItems.size
    val selectedBytes = remember(selectedItems) { selectedItems.sumOf { it.totalBytes } }
    val allSelected = state.scanCandidates.isNotEmpty() && selectedCount == state.scanCandidates.size
    val isAllChannelsView = state.scanChannelId == com.example.ui.VaultlineViewModel.ALL_CHANNELS_SCAN_ID
    val channelTitlesById = remember(state.channels) { state.channels.associate { it.channelId to it.title } }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Radar, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = state.scanChannelTitle ?: stringResource(R.string.scanner_title),
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (state.scanCursor?.isComplete == true) {
                    StatusPill(stringResource(R.string.scanner_complete_badge), SelfCheckStatus.OK)
                }
            }
            Text(
                text = stringResource(R.string.scanner_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            state.scanCursor?.let { cur ->
                Text(
                    text = stringResource(R.string.scanner_cursor_info, cur.scannedCount, cur.foundCount),
                    style = MonoNumericStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (state.isScanningChannel) {
                VaultlineWavyLinearProgressIndicator(indeterminate = true)
            }
            state.scanError?.let { err ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = fluidCardShape(),
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
            if (!isAllChannelsView) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = onScanNewest,
                        enabled = !state.isScanningChannel,
                        shape = fluidControlShape(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("scan_newest_button"),
                    ) {
                        Text(
                            if (state.isScanningChannel) stringResource(R.string.scanner_scanning)
                            else stringResource(R.string.scanner_scan_newest),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    FilledTonalButton(
                        onClick = onScanNext,
                        enabled = !state.isScanningChannel,
                        shape = fluidControlShape(),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("scan_next_page_button"),
                    ) {
                        Text(
                            stringResource(R.string.scanner_scan_older),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Button(
                onClick = onImportSelected,
                enabled = selectedCount > 0,
                shape = fluidControlShape(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("import_scanned_button"),
            ) {
                Text(stringResource(R.string.scanner_import_selected, selectedCount))
            }

            if (state.scanCandidates.isEmpty()) {
                VaultlineEmptyState(
                    icon = Icons.Outlined.Radar,
                    title = stringResource(R.string.scanner_title),
                    body = stringResource(R.string.scanner_empty),
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(
                            R.string.scanner_selected_summary,
                            selectedCount,
                            Formatters.formatBytes(selectedBytes),
                        ),
                        style = MonoNumericStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(
                        onClick = { onSetAllSelected(!allSelected) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("scan_toggle_all_button"),
                    ) {
                        Text(
                            stringResource(
                                if (allSelected) R.string.scanner_clear_selection else R.string.scanner_select_all,
                            ),
                        )
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(280.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    itemsIndexed(state.scanCandidates, key = { _, g -> g.groupId }) { idx, group ->
                        val chId = group.parts.firstOrNull()?.channelId
                        val sourceTitle = if (isAllChannelsView && chId != null) {
                            channelTitlesById[chId] ?: "ID $chId"
                        } else {
                            null
                        }
                        ScanGroupRow(
                            group = group,
                            sourceChannelTitle = sourceTitle,
                            index = idx,
                            count = state.scanCandidates.size,
                            onToggle = { onToggleCandidate(group.groupId) },
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ScanGroupRow(
    group: ScanCandidateGroup,
    sourceChannelTitle: String?,
    index: Int,
    count: Int,
    onToggle: () -> Unit,
) {
    VaultlineSegmentedItem(
        index = index,
        count = count,
        containerColor = if (group.selected) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        onClick = onToggle,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = group.selected, onCheckedChange = { onToggle() })
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    group.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = buildString {
                    append(Formatters.formatBytes(group.totalBytes))
                    if (!sourceChannelTitle.isNullOrBlank()) {
                        append(" · ")
                        append(stringResource(R.string.scanner_channel_prefix, sourceChannelTitle))
                    }
                }
                Text(
                    text = subtitle,
                    style = MonoNumericStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (group.isSplitArchive) {
                StatusPill(
                    text = stringResource(R.string.scanner_split_badge, group.parts.size),
                    status = SelfCheckStatus.WARN,
                )
            }
        }
    }
}

@Composable
fun EncryptedConfigCard(
    onExportConfig: (passphrase: CharArray, includeProxies: Boolean, onReady: (ByteArray) -> Unit) -> Unit,
    onImportConfig: (blob: ByteArray, passphrase: CharArray) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val ioScope = rememberCoroutineScope()
    var passphrase by remember { mutableStateOf("") }
    var includeProxies by remember { mutableStateOf(true) }
    var pendingExportBlob by remember { mutableStateOf<ByteArray?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        val blob = pendingExportBlob
        pendingExportBlob = null
        if (uri != null && blob != null) {
            ioScope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val out = context.contentResolver.openOutputStream(uri)
                            ?: error("Output stream unavailable")
                        out.use { it.write(blob) }
                    }.isSuccess
                }
                val msg = if (ok) R.string.config_exported_ok else R.string.msg_backup_save_failed
                Toast.makeText(context, resources.getString(msg), Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null && passphrase.length >= 8) {
            val pwChars = passphrase.toCharArray()
            ioScope.launch {
                val maxBytes = 8 * 1024 * 1024
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val stream = context.contentResolver.openInputStream(uri)
                            ?: error("Input stream unavailable")
                        stream.use { readBoundedBytes(it, maxBytes) }
                    }
                }
                result.onSuccess { blob ->
                    if (blob == null) {
                        Toast.makeText(context, resources.getString(R.string.msg_file_too_large, 8), Toast.LENGTH_SHORT).show()
                    } else if (blob.isNotEmpty()) {
                        onImportConfig(blob, pwChars)
                        passphrase = ""
                    }
                }.onFailure { err ->
                    Toast.makeText(context, "${resources.getString(R.string.error_generic_prefix)} ${err.message.orEmpty()}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(fluidExpressiveRadius(VaultlineExpressiveShapes.cardStandard)),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ExpressiveIconBadge(
                    icon = Icons.Outlined.Save,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    sizeDp = 38,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.config_backup_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        stringResource(R.string.config_backup_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OutlinedTextField(
                value = passphrase,
                onValueChange = { passphrase = it },
                label = { Text(stringResource(R.string.config_passphrase_label)) },
                singleLine = true,
                shape = fluidControlShape(),
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    autoCorrectEnabled = false,
                ),
                modifier = Modifier.fillMaxWidth().testTag("config_passphrase_input"),
            )
            SwitchRow(stringResource(R.string.config_include_proxies), includeProxies) { includeProxies = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        onExportConfig(passphrase.toCharArray(), includeProxies) { blob ->
                            pendingExportBlob = blob
                            exportLauncher.launch("vaultline-config.vlcf")
                            passphrase = ""
                        }
                    },
                    enabled = passphrase.length >= 8,
                    shape = fluidControlShape(),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("export_config_button"),
                ) {
                    Text(stringResource(R.string.config_export))
                }
                FilledTonalButton(
                    onClick = { importLauncher.launch(arrayOf("*/*")) },
                    enabled = passphrase.length >= 8,
                    shape = fluidControlShape(),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("import_config_button"),
                ) {
                    Text(stringResource(R.string.config_import))
                }
            }
        }
    }
}

private fun readBoundedBytes(input: InputStream, maxBytes: Int): ByteArray? {
    val out = ByteArrayOutputStream()
    val buf = ByteArray(8192)
    var total = 0
    while (true) {
        val read = input.read(buf)
        if (read <= 0) break
        total += read
        if (total > maxBytes) return null
        out.write(buf, 0, read)
    }
    return out.toByteArray()
}
