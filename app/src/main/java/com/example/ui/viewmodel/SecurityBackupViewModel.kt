package com.example.ui.viewmodel

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.HisabApplication
import com.example.data.backup.BackupManager
import com.example.data.backup.DriveAuthOutcome
import com.example.data.backup.DriveFileMetadata
import com.example.data.backup.GoogleDriveBackupClient
import com.example.data.backup.WorkScheduler
import com.example.data.local.AppPreferences
import com.example.data.local.PreferencesManager
import com.example.data.repository.HisabRepository
import com.example.data.security.CryptoManager
import com.example.domain.model.AppLanguage
import com.example.domain.model.BackupHistoryModel
import com.example.domain.model.CurrencyOption
import com.example.domain.model.DateFormatPattern
import com.example.domain.model.Formatting
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

sealed class DriveActionResult {
    data object Idle : DriveActionResult()
    data class Busy(val message: String) : DriveActionResult()
    data class NeedsConsent(val pendingIntent: PendingIntent, val pendingAction: PendingDriveAction) : DriveActionResult()
    data class Success(val message: String) : DriveActionResult()
    data class Error(val message: String) : DriveActionResult()
}

enum class PendingDriveAction {
    CONNECT,
    BACKUP_NOW,
    LIST_BACKUPS
}

class SecurityBackupViewModel(
    private val appContext: Context,
    private val repository: HisabRepository,
    private val preferencesManager: PreferencesManager,
    private val backupManager: BackupManager,
    private val driveClient: GoogleDriveBackupClient
) : ViewModel() {

    val preferences: StateFlow<AppPreferences> = preferencesManager.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences())

    val backupHistory: StateFlow<List<BackupHistoryModel>> = repository.backupHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked

    private val _driveActionState = MutableStateFlow<DriveActionResult>(DriveActionResult.Idle)
    val driveActionState: StateFlow<DriveActionResult> = _driveActionState

    private val _driveBackups = MutableStateFlow<List<DriveFileMetadata>>(emptyList())
    val driveBackups: StateFlow<List<DriveFileMetadata>> = _driveBackups

    private var pendingPassphraseForBackup: String = ""
    private var pendingActionType: PendingDriveAction = PendingDriveAction.CONNECT

    init {
        viewModelScope.launch {
            val prefs = preferencesManager.preferencesFlow.first()
            if (!prefs.hasPinConfigured) {
                _isUnlocked.value = true
            }
        }
    }

    fun unlockWithPin(pin: String): Boolean {
        val prefs = preferences.value
        val valid = CryptoManager.verifySecret(pin, prefs.pinHash, prefs.pinSalt)
        if (valid) {
            _isUnlocked.value = true
        }
        return valid
    }

    fun unlockWithBiometric() {
        _isUnlocked.value = true
    }

    fun lockIfEnabled() {
        val prefs = preferences.value
        if (prefs.hasPinConfigured && prefs.autoLockEnabled) {
            _isUnlocked.value = false
        }
    }

    fun setupOrUpdatePin(pin: String, recoveryQuestion: String, recoveryAnswer: String) {
        viewModelScope.launch {
            val pinSalt = CryptoManager.generateSaltBase64()
            val pinHash = CryptoManager.hashSecret(pin, pinSalt)
            val ansSalt = CryptoManager.generateSaltBase64()
            val ansHash = CryptoManager.hashSecret(recoveryAnswer.lowercase(), ansSalt)
            preferencesManager.setPinCredentials(
                pinHash = pinHash,
                pinSalt = pinSalt,
                recoveryQuestion = recoveryQuestion.trim(),
                recoveryAnswerHash = ansHash,
                recoveryAnswerSalt = ansSalt
            )
            _isUnlocked.value = true
        }
    }

    fun verifyRecoveryAnswer(answer: String): Boolean {
        val prefs = preferences.value
        return CryptoManager.verifySecret(
            answer.trim().lowercase(),
            prefs.recoveryAnswerHash,
            prefs.recoveryAnswerSalt
        )
    }

    fun removePin() {
        viewModelScope.launch {
            preferencesManager.clearPinCredentials()
            _isUnlocked.value = true
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setBiometricEnabled(enabled) }
    }

    fun setAutoLockEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setAutoLockEnabled(enabled) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { preferencesManager.setLanguage(language) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesManager.setThemeMode(mode) }
    }

    fun setCurrency(currency: CurrencyOption) {
        viewModelScope.launch { preferencesManager.setCurrency(currency) }
    }

    fun setDateFormat(pattern: DateFormatPattern) {
        viewModelScope.launch { preferencesManager.setDateFormat(pattern) }
    }

    fun setAutoDailyBackup(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setAutoDailyBackup(enabled)
            WorkScheduler.syncAutoBackupSchedule(appContext, enabled)
        }
    }

    fun setIncludeAttachments(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setIncludeAttachments(enabled) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setNotificationsEnabled(enabled)
            WorkScheduler.syncReminderSchedule(appContext, enabled)
        }
    }

    fun clearDriveActionState() {
        _driveActionState.value = DriveActionResult.Idle
    }

    fun connectGoogleDrive(activity: Activity) {
        pendingActionType = PendingDriveAction.CONNECT
        viewModelScope.launch {
            _driveActionState.value = DriveActionResult.Busy("Connecting Google Account...")
            when (val auth = driveClient.requestAuthorization(activity)) {
                is DriveAuthOutcome.Authorized -> handleConnectedToken(auth.accessToken)
                is DriveAuthOutcome.NeedsConsent -> {
                    _driveActionState.value =
                        DriveActionResult.NeedsConsent(auth.pendingIntent, PendingDriveAction.CONNECT)
                }
                is DriveAuthOutcome.Error -> {
                    _driveActionState.value = DriveActionResult.Error(auth.message)
                }
            }
        }
    }

    fun disconnectGoogleDrive() {
        viewModelScope.launch {
            preferencesManager.setDriveAccount("", "")
            preferencesManager.setAutoDailyBackup(false)
            WorkScheduler.syncAutoBackupSchedule(appContext, false)
            _driveBackups.value = emptyList()
            _driveActionState.value = DriveActionResult.Success("Google Account disconnected")
        }
    }

    fun backupNowToDrive(activity: Activity, passphrase: String) {
        val effectivePass = passphrase.trim().ifBlank {
            preferences.value.driveConnectedEmail.ifBlank { "MyPersonalHisabBackupKey" }
        }
        pendingPassphraseForBackup = effectivePass
        pendingActionType = PendingDriveAction.BACKUP_NOW
        viewModelScope.launch {
            _driveActionState.value = DriveActionResult.Busy("Authorizing Google Drive...")
            when (val auth = driveClient.requestAuthorization(activity)) {
                is DriveAuthOutcome.Authorized -> performDriveUpload(auth.accessToken, effectivePass)
                is DriveAuthOutcome.NeedsConsent -> {
                    _driveActionState.value =
                        DriveActionResult.NeedsConsent(auth.pendingIntent, PendingDriveAction.BACKUP_NOW)
                }
                is DriveAuthOutcome.Error -> {
                    recordManualBackupFailure(auth.message)
                    _driveActionState.value = DriveActionResult.Error(auth.message)
                }
            }
        }
    }

    fun fetchDriveBackups(activity: Activity) {
        pendingActionType = PendingDriveAction.LIST_BACKUPS
        viewModelScope.launch {
            _driveActionState.value = DriveActionResult.Busy("Loading Google Drive backups...")
            when (val auth = driveClient.requestAuthorization(activity)) {
                is DriveAuthOutcome.Authorized -> loadDriveBackupsWithToken(auth.accessToken)
                is DriveAuthOutcome.NeedsConsent -> {
                    _driveActionState.value =
                        DriveActionResult.NeedsConsent(auth.pendingIntent, PendingDriveAction.LIST_BACKUPS)
                }
                is DriveAuthOutcome.Error -> {
                    _driveActionState.value = DriveActionResult.Error(auth.message)
                }
            }
        }
    }

    fun handleAuthorizationIntentResult(data: Intent?) {
        viewModelScope.launch {
            val tokenResult = driveClient.extractTokenFromResultIntent(data)
            tokenResult.fold(
                onSuccess = { token ->
                    when (pendingActionType) {
                        PendingDriveAction.CONNECT -> handleConnectedToken(token)
                        PendingDriveAction.BACKUP_NOW -> performDriveUpload(token, pendingPassphraseForBackup)
                        PendingDriveAction.LIST_BACKUPS -> loadDriveBackupsWithToken(token)
                    }
                },
                onFailure = { err ->
                    val msg = err.localizedMessage ?: "Google authorization cancelled"
                    if (pendingActionType == PendingDriveAction.BACKUP_NOW) {
                        recordManualBackupFailure(msg)
                    }
                    _driveActionState.value = DriveActionResult.Error(msg)
                }
            )
        }
    }

    fun restoreFromDriveFile(activity: Activity, fileId: String, passphrase: String) {
        val effectivePass = passphrase.trim().ifBlank {
            preferences.value.driveConnectedEmail.ifBlank { "MyPersonalHisabBackupKey" }
        }
        viewModelScope.launch {
            _driveActionState.value = DriveActionResult.Busy("Downloading & decrypting backup...")
            when (val auth = driveClient.requestAuthorization(activity)) {
                is DriveAuthOutcome.Authorized -> {
                    driveClient.downloadBackup(auth.accessToken, fileId).fold(
                        onSuccess = { bytes ->
                            backupManager.restoreFromEncryptedPayload(bytes, effectivePass).fold(
                                onSuccess = { count ->
                                    _driveActionState.value =
                                        DriveActionResult.Success("Restored $count transactions from Drive")
                                },
                                onFailure = { err ->
                                    _driveActionState.value = DriveActionResult.Error(
                                        err.localizedMessage ?: "Decryption or restore failed. Check passphrase."
                                    )
                                }
                            )
                        },
                        onFailure = { err ->
                            _driveActionState.value =
                                DriveActionResult.Error(err.localizedMessage ?: "Drive download failed")
                        }
                    )
                }
                is DriveAuthOutcome.NeedsConsent -> {
                    _driveActionState.value =
                        DriveActionResult.NeedsConsent(auth.pendingIntent, PendingDriveAction.LIST_BACKUPS)
                }
                is DriveAuthOutcome.Error -> {
                    _driveActionState.value = DriveActionResult.Error(auth.message)
                }
            }
        }
    }

    suspend fun createLocalEncryptedBackupBytes(passphrase: String): ByteArray {
        val effectivePass = passphrase.trim().ifBlank { "MyPersonalHisabBackupKey" }
        return backupManager.createEncryptedBackupPayload(
            includeAttachments = preferences.value.includeAttachmentsInBackup,
            passphrase = effectivePass
        )
    }

    suspend fun restoreLocalBackupBytes(bytes: ByteArray, passphrase: String): Result<Int> {
        val effectivePass = passphrase.trim().ifBlank { "MyPersonalHisabBackupKey" }
        return backupManager.restoreFromEncryptedPayload(bytes, effectivePass)
    }

    private suspend fun handleConnectedToken(token: String) {
        driveClient.fetchUserProfile(token).fold(
            onSuccess = { profile ->
                val email = profile.email.ifBlank { "Connected Google Account" }
                preferencesManager.setDriveAccount(email, profile.name)
                _driveActionState.value = DriveActionResult.Success("Connected: $email")
                loadDriveBackupsWithToken(token)
            },
            onFailure = { err ->
                _driveActionState.value =
                    DriveActionResult.Error(err.localizedMessage ?: "Failed to read Google profile")
            }
        )
    }

    private suspend fun loadDriveBackupsWithToken(token: String) {
        driveClient.listAppDataBackups(token).fold(
            onSuccess = { files ->
                _driveBackups.value = files
                if (_driveActionState.value is DriveActionResult.Busy) {
                    _driveActionState.value = DriveActionResult.Idle
                }
            },
            onFailure = { err ->
                _driveActionState.value =
                    DriveActionResult.Error(err.localizedMessage ?: "Could not list Drive backups")
            }
        )
    }

    private suspend fun performDriveUpload(token: String, passphrase: String) {
        _driveActionState.value = DriveActionResult.Busy("Encrypting & uploading to Google Drive...")
        val prefs = preferences.value
        if (prefs.driveConnectedEmail.isBlank()) {
            driveClient.fetchUserProfile(token).onSuccess {
                if (it.email.isNotBlank()) preferencesManager.setDriveAccount(it.email, it.name)
            }
        }
        val now = System.currentTimeMillis()
        val payload = backupManager.createEncryptedBackupPayload(
            includeAttachments = prefs.includeAttachmentsInBackup,
            passphrase = passphrase
        )
        val fileName = "hisab_backup_${Formatting.formatDate(now)}_${now % 10000}.hisab.json"
        driveClient.uploadEncryptedBackup(token, fileName, payload).fold(
            onSuccess = { meta ->
                val msg = "Uploaded to Google Drive (${meta.name})"
                preferencesManager.recordBackupStatus(now, "SUCCESS", msg)
                repository.recordBackupHistory(
                    BackupHistoryModel(
                        id = UUID.randomUUID().toString(),
                        timestampMillis = now,
                        status = "SUCCESS",
                        mode = "MANUAL",
                        driveFileId = meta.id,
                        fileName = meta.name,
                        fileSizeBytes = meta.sizeBytes,
                        includedAttachments = prefs.includeAttachmentsInBackup,
                        message = msg
                    )
                )
                loadDriveBackupsWithToken(token)
                _driveActionState.value = DriveActionResult.Success(msg)
            },
            onFailure = { err ->
                val msg = err.localizedMessage ?: "Google Drive upload failed"
                recordManualBackupFailure(msg)
                _driveActionState.value = DriveActionResult.Error(msg)
            }
        )
    }

    private suspend fun recordManualBackupFailure(message: String) {
        val now = System.currentTimeMillis()
        val prefs = preferences.value
        preferencesManager.recordBackupStatus(now, "FAILED", message)
        repository.recordBackupHistory(
            BackupHistoryModel(
                id = UUID.randomUUID().toString(),
                timestampMillis = now,
                status = "FAILED",
                mode = "MANUAL",
                driveFileId = null,
                fileName = null,
                fileSizeBytes = 0L,
                includedAttachments = prefs.includeAttachmentsInBackup,
                message = message
            )
        )
    }

    companion object {
        fun factory(app: HisabApplication): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SecurityBackupViewModel(
                        appContext = app.applicationContext,
                        repository = app.repository,
                        preferencesManager = app.preferencesManager,
                        backupManager = app.backupManager,
                        driveClient = app.driveClient
                    ) as T
                }
            }
    }
}
