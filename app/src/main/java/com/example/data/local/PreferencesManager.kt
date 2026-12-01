package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppLanguage
import com.example.domain.model.CurrencyOption
import com.example.domain.model.DateFormatPattern
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.hisabDataStore: DataStore<Preferences> by preferencesDataStore(name = "hisab_prefs")

data class AppPreferences(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val currency: CurrencyOption = CurrencyOption.INR,
    val dateFormat: DateFormatPattern = DateFormatPattern.DD_MM_YYYY,
    val pinHash: String = "",
    val pinSalt: String = "",
    val recoveryQuestion: String = "",
    val recoveryAnswerHash: String = "",
    val recoveryAnswerSalt: String = "",
    val biometricEnabled: Boolean = false,
    val autoLockEnabled: Boolean = true,
    val driveConnectedEmail: String = "",
    val driveConnectedName: String = "",
    val lastBackupMillis: Long = 0L,
    val lastBackupStatus: String = "",
    val lastBackupMessage: String = "",
    val autoDailyBackupEnabled: Boolean = false,
    val includeAttachmentsInBackup: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0
) {
    val hasPinConfigured: Boolean get() = pinHash.isNotBlank() && pinSalt.isNotBlank()
    val hasGoogleDriveConnected: Boolean get() = driveConnectedEmail.isNotBlank()
}

class PreferencesManager(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CURRENCY = stringPreferencesKey("currency")
        val DATE_FORMAT = stringPreferencesKey("date_format")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val RECOVERY_QUESTION = stringPreferencesKey("recovery_question")
        val RECOVERY_ANSWER_HASH = stringPreferencesKey("recovery_answer_hash")
        val RECOVERY_ANSWER_SALT = stringPreferencesKey("recovery_answer_salt")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val AUTO_LOCK_ENABLED = booleanPreferencesKey("auto_lock_enabled")
        val DRIVE_EMAIL = stringPreferencesKey("drive_email")
        val DRIVE_NAME = stringPreferencesKey("drive_name")
        val LAST_BACKUP_MILLIS = longPreferencesKey("last_backup_millis")
        val LAST_BACKUP_STATUS = stringPreferencesKey("last_backup_status")
        val LAST_BACKUP_MSG = stringPreferencesKey("last_backup_msg")
        val AUTO_DAILY_BACKUP = booleanPreferencesKey("auto_daily_backup")
        val INCLUDE_ATTACHMENTS = booleanPreferencesKey("include_attachments")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
    }

    val preferencesFlow: Flow<AppPreferences> = context.hisabDataStore.data.map { p ->
        AppPreferences(
            language = AppLanguage.fromCode(p[Keys.LANGUAGE]),
            themeMode = ThemeMode.entries.firstOrNull { it.name == p[Keys.THEME_MODE] } ?: ThemeMode.LIGHT,
            currency = CurrencyOption.entries.firstOrNull { it.code == p[Keys.CURRENCY] } ?: CurrencyOption.INR,
            dateFormat = DateFormatPattern.entries.firstOrNull { it.name == p[Keys.DATE_FORMAT] }
                ?: DateFormatPattern.DD_MM_YYYY,
            pinHash = p[Keys.PIN_HASH].orEmpty(),
            pinSalt = p[Keys.PIN_SALT].orEmpty(),
            recoveryQuestion = p[Keys.RECOVERY_QUESTION].orEmpty(),
            recoveryAnswerHash = p[Keys.RECOVERY_ANSWER_HASH].orEmpty(),
            recoveryAnswerSalt = p[Keys.RECOVERY_ANSWER_SALT].orEmpty(),
            biometricEnabled = p[Keys.BIOMETRIC_ENABLED] ?: false,
            autoLockEnabled = p[Keys.AUTO_LOCK_ENABLED] ?: true,
            driveConnectedEmail = p[Keys.DRIVE_EMAIL].orEmpty(),
            driveConnectedName = p[Keys.DRIVE_NAME].orEmpty(),
            lastBackupMillis = p[Keys.LAST_BACKUP_MILLIS] ?: 0L,
            lastBackupStatus = p[Keys.LAST_BACKUP_STATUS].orEmpty(),
            lastBackupMessage = p[Keys.LAST_BACKUP_MSG].orEmpty(),
            autoDailyBackupEnabled = p[Keys.AUTO_DAILY_BACKUP] ?: false,
            includeAttachmentsInBackup = p[Keys.INCLUDE_ATTACHMENTS] ?: true,
            notificationsEnabled = p[Keys.NOTIFICATIONS_ENABLED] ?: true,
            reminderHour = p[Keys.REMINDER_HOUR] ?: 9,
            reminderMinute = p[Keys.REMINDER_MINUTE] ?: 0
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.hisabDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.hisabDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setCurrency(currency: CurrencyOption) {
        context.hisabDataStore.edit { it[Keys.CURRENCY] = currency.code }
    }

    suspend fun setDateFormat(pattern: DateFormatPattern) {
        context.hisabDataStore.edit { it[Keys.DATE_FORMAT] = pattern.name }
    }

    suspend fun setPinCredentials(
        pinHash: String,
        pinSalt: String,
        recoveryQuestion: String,
        recoveryAnswerHash: String,
        recoveryAnswerSalt: String
    ) {
        context.hisabDataStore.edit {
            it[Keys.PIN_HASH] = pinHash
            it[Keys.PIN_SALT] = pinSalt
            it[Keys.RECOVERY_QUESTION] = recoveryQuestion
            it[Keys.RECOVERY_ANSWER_HASH] = recoveryAnswerHash
            it[Keys.RECOVERY_ANSWER_SALT] = recoveryAnswerSalt
        }
    }

    suspend fun clearPinCredentials() {
        context.hisabDataStore.edit {
            it[Keys.PIN_HASH] = ""
            it[Keys.PIN_SALT] = ""
            it[Keys.BIOMETRIC_ENABLED] = false
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.hisabDataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setAutoLockEnabled(enabled: Boolean) {
        context.hisabDataStore.edit { it[Keys.AUTO_LOCK_ENABLED] = enabled }
    }

    suspend fun setDriveAccount(email: String, name: String) {
        context.hisabDataStore.edit {
            it[Keys.DRIVE_EMAIL] = email
            it[Keys.DRIVE_NAME] = name
        }
    }

    suspend fun recordBackupStatus(millis: Long, status: String, message: String) {
        context.hisabDataStore.edit {
            it[Keys.LAST_BACKUP_MILLIS] = millis
            it[Keys.LAST_BACKUP_STATUS] = status
            it[Keys.LAST_BACKUP_MSG] = message
        }
    }

    suspend fun setAutoDailyBackup(enabled: Boolean) {
        context.hisabDataStore.edit { it[Keys.AUTO_DAILY_BACKUP] = enabled }
    }

    suspend fun setIncludeAttachments(enabled: Boolean) {
        context.hisabDataStore.edit { it[Keys.INCLUDE_ATTACHMENTS] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.hisabDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }
}
