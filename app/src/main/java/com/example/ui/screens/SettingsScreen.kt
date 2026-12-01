package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.backup.DriveFileMetadata
import com.example.data.local.AppPreferences
import com.example.data.security.BiometricHelper
import com.example.domain.model.AppLanguage
import com.example.domain.model.BackupHistoryModel
import com.example.domain.model.CategoryKind
import com.example.domain.model.CategoryModel
import com.example.domain.model.CurrencyOption
import com.example.domain.model.DateFormatPattern
import com.example.domain.model.Formatting
import com.example.domain.model.ThemeMode
import com.example.localization.LocalStrings
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.DriveActionResult
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    prefs: AppPreferences,
    categories: List<CategoryModel>,
    backupHistory: List<BackupHistoryModel>,
    driveBackups: List<DriveFileMetadata>,
    driveActionState: DriveActionResult,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetCurrency: (CurrencyOption) -> Unit,
    onSetDateFormat: (DateFormatPattern) -> Unit,
    onSetupPin: (String, String, String) -> Unit,
    onRemovePin: () -> Unit,
    onSetBiometric: (Boolean) -> Unit,
    onSetAutoLock: (Boolean) -> Unit,
    onSetAutoDailyBackup: (Boolean) -> Unit,
    onSetIncludeAttachments: (Boolean) -> Unit,
    onSetNotifications: (Boolean) -> Unit,
    onConnectDrive: (Activity) -> Unit,
    onDisconnectDrive: () -> Unit,
    onBackupNow: (Activity, String) -> Unit,
    onFetchDriveBackups: (Activity) -> Unit,
    onRestoreDriveFile: (Activity, String, String) -> Unit,
    onHandleDriveIntentResult: (android.content.Intent?) -> Unit,
    onClearDriveState: () -> Unit,
    onExportLocalBackup: suspend (String) -> ByteArray,
    onImportLocalBackup: suspend (ByteArray, String) -> Result<Int>,
    onAddCustomCategory: (String, String, CategoryKind, Long) -> Unit,
    onDeleteCustomCategory: (String) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val biometricSupported = remember(context) { BiometricHelper.isBiometricAvailable(context) }

    var showPinDialog by remember { mutableStateOf(false) }
    var showCategoriesDialog by remember { mutableStateOf(false) }
    var showRestoreDriveDialog by remember { mutableStateOf(false) }
    var passphrase by remember(prefs.driveConnectedEmail) {
        mutableStateOf(prefs.driveConnectedEmail.ifBlank { "" })
    }
    var pendingLocalImportBytes by remember { mutableStateOf<ByteArray?>(null) }

    val authConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        onHandleDriveIntentResult(result.data)
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onSetNotifications(granted)
    }

    val localExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val bytes = onExportLocalBackup(passphrase)
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                }.onSuccess {
                    snackbarHostState.showSnackbar("Encrypted backup file saved")
                }.onFailure {
                    snackbarHostState.showSnackbar("Backup export failed: ${it.localizedMessage}")
                }
            }
        }
    }

    val localImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null) {
                    val res = onImportLocalBackup(bytes, passphrase)
                    res.fold(
                        onSuccess = { count ->
                            snackbarHostState.showSnackbar("Restored $count transactions")
                        },
                        onFailure = {
                            pendingLocalImportBytes = bytes
                        }
                    )
                }
            }
        }
    }

    LaunchedEffect(driveActionState) {
        when (driveActionState) {
            is DriveActionResult.NeedsConsent -> {
                authConsentLauncher.launch(
                    IntentSenderRequest.Builder(driveActionState.pendingIntent.intentSender).build()
                )
            }
            is DriveActionResult.Success -> {
                snackbarHostState.showSnackbar(driveActionState.message)
                onClearDriveState()
            }
            is DriveActionResult.Error -> {
                snackbarHostState.showSnackbar(driveActionState.message)
                onClearDriveState()
            }
            else -> Unit
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(strings.settings) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancel)
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Language & Appearance
            item {
                SectionCard(title = strings.languageSetting) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = prefs.language == AppLanguage.ENGLISH,
                            onClick = { onSetLanguage(AppLanguage.ENGLISH) },
                            label = { Text("English") },
                            modifier = Modifier.testTag("lang_en_chip")
                        )
                        FilterChip(
                            selected = prefs.language == AppLanguage.HINDI,
                            onClick = { onSetLanguage(AppLanguage.HINDI) },
                            label = { Text("हिन्दी (Hindi)") },
                            modifier = Modifier.testTag("lang_hi_chip")
                        )
                    }

                    HorizontalDivider()
                    Text(strings.themeSetting, style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = prefs.themeMode == ThemeMode.LIGHT,
                            onClick = { onSetThemeMode(ThemeMode.LIGHT) },
                            label = { Text(strings.lightTheme) }
                        )
                        FilterChip(
                            selected = prefs.themeMode == ThemeMode.DARK,
                            onClick = { onSetThemeMode(ThemeMode.DARK) },
                            label = { Text(strings.darkTheme) }
                        )
                        FilterChip(
                            selected = prefs.themeMode == ThemeMode.SYSTEM,
                            onClick = { onSetThemeMode(ThemeMode.SYSTEM) },
                            label = { Text(strings.systemTheme) }
                        )
                    }

                    HorizontalDivider()
                    Text(strings.currencySetting, style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CurrencyOption.entries.forEach { c ->
                            FilterChip(
                                selected = prefs.currency == c,
                                onClick = { onSetCurrency(c) },
                                label = { Text("${c.symbol} ${c.code}") }
                            )
                        }
                    }

                    HorizontalDivider()
                    Text(strings.dateFormatSetting, style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DateFormatPattern.entries.forEach { df ->
                            FilterChip(
                                selected = prefs.dateFormat == df,
                                onClick = { onSetDateFormat(df) },
                                label = { Text(df.label) }
                            )
                        }
                    }
                }
            }

            // Security & PIN / Fingerprint
            item {
                SectionCard(title = strings.securitySection) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showPinDialog = true },
                            modifier = Modifier.weight(1f).testTag("setup_pin_button")
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (prefs.hasPinConfigured) strings.changePin else strings.setupPin)
                        }
                        if (prefs.hasPinConfigured) {
                            OutlinedButton(
                                onClick = onRemovePin,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(strings.removePin)
                            }
                        }
                    }

                    if (prefs.hasPinConfigured) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.Fingerprint, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.fingerprintLock, style = MaterialTheme.typography.bodyMedium)
                            }
                            Switch(
                                checked = prefs.biometricEnabled,
                                enabled = biometricSupported,
                                onCheckedChange = onSetBiometric
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.Security, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.autoLockApp, style = MaterialTheme.typography.bodyMedium)
                            }
                            Switch(
                                checked = prefs.autoLockEnabled,
                                onCheckedChange = onSetAutoLock
                            )
                        }
                    }
                }
            }

            // Google Drive Cloud Backup & Restore
            item {
                SectionCard(title = strings.googleDriveBackup) {
                    if (prefs.hasGoogleDriveConnected) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = IncomeGreen.copy(alpha = 0.1f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Filled.CloudDone, contentDescription = null, tint = IncomeGreen)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            prefs.driveConnectedName.ifBlank { prefs.driveConnectedEmail },
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            prefs.driveConnectedEmail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                TextButton(onClick = onDisconnectDrive) {
                                    Text(strings.disconnectGoogleAccount)
                                }
                            }
                        }
                    } else {
                        Button(
                            onClick = { activity?.let(onConnectDrive) },
                            modifier = Modifier.fillMaxWidth().testTag("connect_drive_button")
                        ) {
                            Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.connectGoogleAccount)
                        }
                    }

                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text(strings.backupPassphrase) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.includeAttachments, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(checked = prefs.includeAttachmentsInBackup, onCheckedChange = onSetIncludeAttachments)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.autoDailyBackup, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(
                            checked = prefs.autoDailyBackupEnabled,
                            enabled = prefs.hasGoogleDriveConnected,
                            onCheckedChange = onSetAutoDailyBackup
                        )
                    }

                    if (driveActionState is DriveActionResult.Busy) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(driveActionState.message, style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { activity?.let { onBackupNow(it, passphrase) } },
                            modifier = Modifier.weight(1f).testTag("drive_backup_now_button")
                        ) {
                            Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.backupNow, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                activity?.let { onFetchDriveBackups(it) }
                                showRestoreDriveDialog = true
                            },
                            modifier = Modifier.weight(1f).testTag("drive_restore_button")
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.restoreBackup, maxLines = 1)
                        }
                    }

                    // Last backup status
                    Text(
                        text = if (prefs.lastBackupMillis > 0L) {
                            "${strings.lastBackup}: ${Formatting.formatDateTime(prefs.lastBackupMillis, prefs.dateFormat)} • ${prefs.lastBackupStatus}"
                        } else {
                            strings.neverBackedUp
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (prefs.lastBackupStatus == "FAILED") ExpenseRed else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (backupHistory.isNotEmpty()) {
                        HorizontalDivider()
                        Text(strings.backupHistory, style = MaterialTheme.typography.titleSmall)
                        backupHistory.take(5).forEach { h ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${Formatting.formatDateTime(h.timestampMillis, prefs.dateFormat)} (${h.mode})",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    h.status,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                    color = if (h.status == "SUCCESS") IncomeGreen else ExpenseRed,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    HorizontalDivider()
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                localExportLauncher.launch("MyPersonalHisab_${Formatting.formatDate(System.currentTimeMillis())}.hisab.json")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.exportAllData, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { localImportLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.importData, maxLines = 1)
                        }
                    }
                }
            }

            // Custom Categories & Notifications
            item {
                SectionCard(title = strings.customCategories) {
                    OutlinedButton(
                        onClick = { showCategoriesDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("${strings.customCategories} (${categories.size})")
                    }
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Notifications, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.enableDueReminders, style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(
                            checked = prefs.notificationsEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onSetNotifications(enabled)
                                }
                            }
                        )
                    }
                }
            }

            // About App
            item {
                SectionCard(title = strings.aboutApp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("${strings.appName} • v1.0", fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = strings.privacySummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }

    if (showPinDialog) {
        SetupPinDialog(
            onSave = { pin, question, answer ->
                onSetupPin(pin, question, answer)
                showPinDialog = false
            },
            onDismiss = { showPinDialog = false }
        )
    }

    if (showCategoriesDialog) {
        ManageCategoriesDialog(
            categories = categories,
            language = prefs.language,
            onAdd = onAddCustomCategory,
            onDelete = onDeleteCustomCategory,
            onDismiss = { showCategoriesDialog = false }
        )
    }

    if (showRestoreDriveDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreDriveDialog = false },
            title = { Text(strings.restoreBackup) },
            text = {
                if (driveBackups.isEmpty()) {
                    Text("No backups found in Google Drive App Data folder yet.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        driveBackups.forEach { file ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showRestoreDriveDialog = false
                                        activity?.let { onRestoreDriveFile(it, file.id, passphrase) }
                                    }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(file.name, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${(file.sizeBytes / 1024L).coerceAtLeast(1L)} KB • ${file.modifiedTime}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRestoreDriveDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    pendingLocalImportBytes?.let { bytes ->
        var importPass by remember { mutableStateOf("") }
        var importErr by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { pendingLocalImportBytes = null },
            title = { Text(strings.backupPassphrase) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = importPass,
                        onValueChange = { importPass = it; importErr = null },
                        label = { Text(strings.backupPassphrase) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    if (importErr != null) {
                        Text(importErr!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        onImportLocalBackup(bytes, importPass).fold(
                            onSuccess = { count ->
                                pendingLocalImportBytes = null
                                snackbarHostState.showSnackbar("Restored $count transactions")
                            },
                            onFailure = {
                                importErr = "Invalid passphrase or corrupted backup"
                            }
                        )
                    }
                }) { Text(strings.restoreBackup) }
            },
            dismissButton = {
                OutlinedButton(onClick = { pendingLocalImportBytes = null }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun SetupPinDialog(
    onSave: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var question by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.setupPin) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin = it },
                    label = { Text(strings.enterPin) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) confirmPin = it },
                    label = { Text(strings.confirmPin) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text(strings.recoveryQuestionLabel) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = answer,
                    onValueChange = { answer = it },
                    label = { Text(strings.recoveryAnswerLabel) },
                    singleLine = true
                )
                if (err != null) {
                    Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                when {
                    pin.length != 4 -> err = "PIN must be 4 digits"
                    pin != confirmPin -> err = "PINs do not match"
                    question.isBlank() || answer.isBlank() -> err = "Enter recovery question & answer"
                    else -> onSave(pin, question, answer)
                }
            }) { Text(strings.save) }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
private fun ManageCategoriesDialog(
    categories: List<CategoryModel>,
    language: AppLanguage,
    onAdd: (String, String, CategoryKind, Long) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    var nameEn by remember { mutableStateOf("") }
    var nameHi by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(CategoryKind.EXPENSE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.customCategories) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = kind == CategoryKind.EXPENSE,
                        onClick = { kind = CategoryKind.EXPENSE },
                        label = { Text(strings.typeExpense) }
                    )
                    FilterChip(
                        selected = kind == CategoryKind.INCOME,
                        onClick = { kind = CategoryKind.INCOME },
                        label = { Text(strings.typeIncome) }
                    )
                }
                OutlinedTextField(
                    value = nameEn,
                    onValueChange = { nameEn = it },
                    label = { Text("Category (English)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = nameHi,
                    onValueChange = { nameHi = it },
                    label = { Text("श्रेणी (हिन्दी)") },
                    singleLine = true
                )
                Button(
                    onClick = {
                        if (nameEn.isNotBlank()) {
                            onAdd(nameEn, nameHi, kind, 0xFF0E5341)
                            nameEn = ""
                            nameHi = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.addCategory)
                }

                val customOnly = categories.filter { it.isCustom }
                if (customOnly.isNotEmpty()) {
                    HorizontalDivider()
                    customOnly.forEach { cat ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${cat.localizedName(language)} (${cat.kind.name})")
                            IconButton(onClick = { onDelete(cat.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.confirm) }
        }
    )
}
