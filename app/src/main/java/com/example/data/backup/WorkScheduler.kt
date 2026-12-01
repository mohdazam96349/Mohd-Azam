package com.example.data.backup

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.local.HisabDatabase
import com.example.data.local.PreferencesManager
import com.example.data.repository.AttachmentStorage
import com.example.domain.model.AccountingEngine
import com.example.domain.model.BackupHistoryModel
import com.example.domain.model.Formatting
import kotlinx.coroutines.flow.first
import java.util.UUID
import java.util.concurrent.TimeUnit

object WorkScheduler {
    private const val WORK_AUTO_BACKUP = "hisab_daily_auto_backup"
    private const val WORK_REMINDERS = "hisab_daily_reminders"

    fun syncAutoBackupSchedule(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_AUTO_BACKUP)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(24, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        wm.enqueueUniquePeriodicWork(
            WORK_AUTO_BACKUP,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun syncReminderSchedule(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_REMINDERS)
            return
        }
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(12, TimeUnit.HOURS)
            .build()
        wm.enqueueUniquePeriodicWork(
            WORK_REMINDERS,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}

class AutoBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefsManager = PreferencesManager(applicationContext)
        val prefs = prefsManager.preferencesFlow.first()
        if (!prefs.autoDailyBackupEnabled || !prefs.hasGoogleDriveConnected) {
            return Result.success()
        }

        val db = HisabDatabase.getInstance(applicationContext)
        val storage = AttachmentStorage(applicationContext)
        val backupManager = BackupManager(db, storage)
        val driveClient = GoogleDriveBackupClient(applicationContext)

        val now = System.currentTimeMillis()
        val authOutcome = driveClient.requestAuthorization(null)
        val token = when (authOutcome) {
            is DriveAuthOutcome.Authorized -> authOutcome.accessToken
            is DriveAuthOutcome.NeedsConsent -> {
                val msg = "Google Drive consent required; open app to re-authorize"
                recordFailure(db, prefsManager, now, prefs.includeAttachmentsInBackup, msg)
                return Result.success()
            }
            is DriveAuthOutcome.Error -> {
                recordFailure(db, prefsManager, now, prefs.includeAttachmentsInBackup, authOutcome.message)
                return Result.retry()
            }
        }

        val passphrase = prefs.driveConnectedEmail.ifBlank { "MyPersonalHisabBackupKey" }
        val payload = backupManager.createEncryptedBackupPayload(
            includeAttachments = prefs.includeAttachmentsInBackup,
            passphrase = passphrase
        )
        val fileName = "hisab_auto_${Formatting.formatDate(now)}.hisab.json"
        val uploadResult = driveClient.uploadEncryptedBackup(token, fileName, payload)

        return uploadResult.fold(
            onSuccess = { meta ->
                val msg = "Auto backup uploaded (${meta.name})"
                prefsManager.recordBackupStatus(now, "SUCCESS", msg)
                db.backupHistoryDao().insert(
                    com.example.data.local.BackupHistoryEntity.fromDomain(
                        BackupHistoryModel(
                            id = UUID.randomUUID().toString(),
                            timestampMillis = now,
                            status = "SUCCESS",
                            mode = "AUTO",
                            driveFileId = meta.id,
                            fileName = meta.name,
                            fileSizeBytes = meta.sizeBytes,
                            includedAttachments = prefs.includeAttachmentsInBackup,
                            message = msg
                        )
                    )
                )
                Result.success()
            },
            onFailure = { err ->
                recordFailure(
                    db,
                    prefsManager,
                    now,
                    prefs.includeAttachmentsInBackup,
                    err.localizedMessage ?: "Drive upload failed"
                )
                Result.retry()
            }
        )
    }

    private suspend fun recordFailure(
        db: HisabDatabase,
        prefsManager: PreferencesManager,
        now: Long,
        includedAttachments: Boolean,
        message: String
    ) {
        prefsManager.recordBackupStatus(now, "FAILED", message)
        db.backupHistoryDao().insert(
            com.example.data.local.BackupHistoryEntity.fromDomain(
                BackupHistoryModel(
                    id = UUID.randomUUID().toString(),
                    timestampMillis = now,
                    status = "FAILED",
                    mode = "AUTO",
                    driveFileId = null,
                    fileName = null,
                    fileSizeBytes = 0L,
                    includedAttachments = includedAttachments,
                    message = message
                )
            )
        )
    }
}

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = PreferencesManager(applicationContext).preferencesFlow.first()
        if (!prefs.notificationsEnabled) return Result.success()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        val db = HisabDatabase.getInstance(applicationContext)
        val now = System.currentTimeMillis()
        val endOfTomorrow = Formatting.endOfDay(now + 24L * 60L * 60L * 1000L)

        val persons = db.personDao().getAllOnce().map { it.toDomain() }
        val txs = db.transactionDao().getAllOnce().map { it.toDomain() }
        val duePersons = persons
            .filter { it.reminderEnabled && it.dueDateMillis != null && it.dueDateMillis <= endOfTomorrow }
            .map { AccountingEngine.computePersonBalance(it, txs) }
            .filter { it.currentOutstandingPaise != 0L }

        val customReminders = db.reminderDao().getAllOnce()
            .map { it.toDomain() }
            .filter { !it.isCompleted && it.dueDateMillis <= endOfTomorrow }

        if (duePersons.isEmpty() && customReminders.isEmpty()) return Result.success()

        ensureChannel(applicationContext)

        val summaryLines = buildList {
            duePersons.forEach { p ->
                val dir = if (p.currentOutstandingPaise > 0) "Lena Hai" else "Dena Hai"
                add("${p.person.name}: ${Formatting.formatCurrency(p.absoluteOutstandingPaise, prefs.currency)} ($dir)")
            }
            customReminders.forEach { r ->
                val amt = r.amountPaise?.let { " - ${Formatting.formatCurrency(it, prefs.currency)}" }.orEmpty()
                add("${r.title}$amt")
            }
        }

        val intent = Intent(applicationContext, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            applicationContext,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(applicationContext.getString(R.string.app_name))
            .setContentText(summaryLines.first())
            .setStyle(NotificationCompat.BigTextStyle().bigText(summaryLines.joinToString("\n")))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(2001, notification)
        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "hisab_payment_reminders"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Payment & Udhar Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
                nm.createNotificationChannel(channel)
            }
        }
    }
}
