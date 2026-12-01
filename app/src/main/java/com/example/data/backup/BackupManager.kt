package com.example.data.backup

import androidx.room.withTransaction
import com.example.data.local.AccountEntity
import com.example.data.local.AttachmentEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.HisabDatabase
import com.example.data.local.PersonEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.SavingsContributionEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.repository.AttachmentStorage
import com.example.data.security.Base64Compat
import com.example.data.security.CryptoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

class BackupManager(
    private val db: HisabDatabase,
    private val attachmentStorage: AttachmentStorage
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun createSnapshot(includeAttachments: Boolean): BackupSnapshot =
        withContext(Dispatchers.IO) {
            val accounts = db.accountDao().getAllOnce().map {
                BackupAccount(it.id, it.name, it.type, it.openingBalancePaise, it.notes, it.isArchived, it.createdAtMillis)
            }
            val categories = db.categoryDao().getAllOnce().map {
                BackupCategory(it.id, it.nameEn, it.nameHi, it.kind, it.iconKey, it.colorHex, it.isCustom, it.sortOrder)
            }
            val persons = db.personDao().getAllOnce().map {
                BackupPerson(it.id, it.name, it.mobileNumber, it.address, it.openingBalancePaise, it.dueDateMillis, it.reminderEnabled, it.notes, it.createdAtMillis, it.updatedAtMillis)
            }
            val transactions = db.transactionDao().getAllOnce().map {
                BackupTransaction(it.id, it.type, it.amountPaise, it.dateMillis, it.accountId, it.toAccountId, it.categoryId, it.personId, it.sourceOrParty, it.paymentMethod, it.description, it.notes, it.createdAtMillis, it.updatedAtMillis)
            }
            val attachments = db.attachmentDao().getAllOnce().map { att ->
                val payload = if (includeAttachments) {
                    runCatching {
                        val f = File(att.localPath)
                        if (f.exists() && f.length() <= 10 * 1024 * 1024L) {
                            Base64Compat.encode(f.readBytes())
                        } else null
                    }.getOrNull()
                } else null
                BackupAttachment(
                    id = att.id,
                    transactionId = att.transactionId,
                    displayName = att.displayName,
                    mimeType = att.mimeType,
                    sizeBytes = att.sizeBytes,
                    createdAtMillis = att.createdAtMillis,
                    contentBase64 = payload
                )
            }
            val goals = db.savingsGoalDao().getAllGoalsOnce().map {
                BackupSavingsGoal(it.id, it.name, it.targetAmountPaise, it.savedAmountPaise, it.targetDateMillis, it.notes, it.colorHex, it.createdAtMillis, it.updatedAtMillis)
            }
            val contributions = db.savingsGoalDao().getAllContributionsOnce().map {
                BackupSavingsContribution(it.id, it.goalId, it.accountId, it.amountPaise, it.dateMillis, it.notes, it.createdAtMillis)
            }
            val reminders = db.reminderDao().getAllOnce().map {
                BackupReminder(it.id, it.title, it.amountPaise, it.dueDateMillis, it.personId, it.isCompleted, it.notes, it.createdAtMillis)
            }

            BackupSnapshot(
                createdAtMillis = System.currentTimeMillis(),
                includedAttachments = includeAttachments,
                accounts = accounts,
                categories = categories,
                persons = persons,
                transactions = transactions,
                attachments = attachments,
                savingsGoals = goals,
                savingsContributions = contributions,
                reminders = reminders
            )
        }

    suspend fun createEncryptedBackupPayload(
        includeAttachments: Boolean,
        passphrase: String
    ): ByteArray = withContext(Dispatchers.Default) {
        val snapshot = createSnapshot(includeAttachments)
        val plainJson = json.encodeToString(BackupSnapshot.serializer(), snapshot)
        val encryptedEnvelope = CryptoManager.encryptBackup(plainJson, passphrase)
        encryptedEnvelope.toByteArray(Charsets.UTF_8)
    }

    suspend fun restoreFromEncryptedPayload(
        payloadBytes: ByteArray,
        passphrase: String
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val rawText = String(payloadBytes, Charsets.UTF_8).trim()
            val snapshotJson = if (rawText.contains("MY_PERSONAL_HISAB_ENC_V1")) {
                CryptoManager.decryptBackup(rawText, passphrase)
            } else {
                rawText
            }
            val snapshot = json.decodeFromString(BackupSnapshot.serializer(), snapshotJson)
            restoreSnapshot(snapshot)
            snapshot.transactions.size
        }
    }

    suspend fun restoreSnapshot(snapshot: BackupSnapshot) = withContext(Dispatchers.IO) {
        attachmentStorage.clearAll()
        val restoredAttachments = snapshot.attachments.mapNotNull { att ->
            val bytes = att.contentBase64?.let {
                runCatching { Base64Compat.decode(it) }.getOrNull()
            }
            if (bytes != null) {
                val path = attachmentStorage.writeRestoredAttachment(att.id, att.displayName, bytes)
                AttachmentEntity(
                    id = att.id,
                    transactionId = att.transactionId,
                    displayName = att.displayName,
                    mimeType = att.mimeType,
                    localPath = path,
                    sizeBytes = bytes.size.toLong(),
                    createdAtMillis = att.createdAtMillis
                )
            } else {
                null
            }
        }

        db.withTransaction {
            db.attachmentDao().deleteAll()
            db.transactionDao().deleteAll()
            db.savingsGoalDao().deleteAllContributions()
            db.savingsGoalDao().deleteAllGoals()
            db.reminderDao().deleteAll()
            db.personDao().deleteAll()
            db.categoryDao().deleteAll()
            db.accountDao().deleteAll()

            val accountsToRestore = if (snapshot.accounts.isEmpty()) {
                HisabDatabase.defaultAccounts()
            } else {
                snapshot.accounts.map {
                    AccountEntity(it.id, it.name, it.type, it.openingBalancePaise, it.notes, it.isArchived, it.createdAtMillis)
                }
            }
            val categoriesToRestore = if (snapshot.categories.isEmpty()) {
                HisabDatabase.defaultCategories()
            } else {
                snapshot.categories.map {
                    CategoryEntity(it.id, it.nameEn, it.nameHi, it.kind, it.iconKey, it.colorHex, it.isCustom, it.sortOrder)
                }
            }

            db.accountDao().upsertAll(accountsToRestore)
            db.categoryDao().upsertAll(categoriesToRestore)
            db.personDao().upsertAll(snapshot.persons.map {
                PersonEntity(it.id, it.name, it.mobileNumber, it.address, it.openingBalancePaise, it.dueDateMillis, it.reminderEnabled, it.notes, it.createdAtMillis, it.updatedAtMillis)
            })
            db.transactionDao().upsertAll(snapshot.transactions.map {
                TransactionEntity(it.id, it.type, it.amountPaise, it.dateMillis, it.accountId, it.toAccountId, it.categoryId, it.personId, it.sourceOrParty, it.paymentMethod, it.description, it.notes, it.createdAtMillis, it.updatedAtMillis)
            })
            if (restoredAttachments.isNotEmpty()) {
                db.attachmentDao().upsertAll(restoredAttachments)
            }
            db.savingsGoalDao().upsertAllGoals(snapshot.savingsGoals.map {
                SavingsGoalEntity(it.id, it.name, it.targetAmountPaise, it.savedAmountPaise, it.targetDateMillis, it.notes, it.colorHex, it.createdAtMillis, it.updatedAtMillis)
            })
            db.savingsGoalDao().upsertAllContributions(snapshot.savingsContributions.map {
                SavingsContributionEntity(it.id, it.goalId, it.accountId, it.amountPaise, it.dateMillis, it.notes, it.createdAtMillis)
            })
            db.reminderDao().upsertAll(snapshot.reminders.map {
                ReminderEntity(it.id, it.title, it.amountPaise, it.dueDateMillis, it.personId, it.isCompleted, it.notes, it.createdAtMillis)
            })
        }
    }
}
