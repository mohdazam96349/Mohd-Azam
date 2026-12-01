package com.example

import android.app.Application
import com.example.data.backup.BackupManager
import com.example.data.backup.GoogleDriveBackupClient
import com.example.data.backup.ReminderWorker
import com.example.data.backup.WorkScheduler
import com.example.data.local.HisabDatabase
import com.example.data.local.PreferencesManager
import com.example.data.repository.AttachmentStorage
import com.example.data.repository.HisabRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class HisabApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: HisabDatabase by lazy { HisabDatabase.getInstance(this) }
    val attachmentStorage: AttachmentStorage by lazy { AttachmentStorage(this) }
    val repository: HisabRepository by lazy { HisabRepository(database, attachmentStorage) }
    val preferencesManager: PreferencesManager by lazy { PreferencesManager(this) }
    val backupManager: BackupManager by lazy { BackupManager(database, attachmentStorage) }
    val driveClient: GoogleDriveBackupClient by lazy { GoogleDriveBackupClient(this) }

    override fun onCreate() {
        super.onCreate()
        ReminderWorker.ensureChannel(this)
        appScope.launch {
            repository.ensureDefaultsSeeded()
            val prefs = preferencesManager.preferencesFlow.first()
            WorkScheduler.syncAutoBackupSchedule(this@HisabApplication, prefs.autoDailyBackupEnabled)
            WorkScheduler.syncReminderSchedule(this@HisabApplication, prefs.notificationsEnabled)
        }
    }
}
