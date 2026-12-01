package com.example.data.backup

import kotlinx.serialization.Serializable

@Serializable
data class BackupSnapshot(
    val schemaVersion: Int = 1,
    val appId: String = "MyPersonalHisab",
    val createdAtMillis: Long,
    val includedAttachments: Boolean,
    val accounts: List<BackupAccount> = emptyList(),
    val categories: List<BackupCategory> = emptyList(),
    val persons: List<BackupPerson> = emptyList(),
    val transactions: List<BackupTransaction> = emptyList(),
    val attachments: List<BackupAttachment> = emptyList(),
    val savingsGoals: List<BackupSavingsGoal> = emptyList(),
    val savingsContributions: List<BackupSavingsContribution> = emptyList(),
    val reminders: List<BackupReminder> = emptyList()
)

@Serializable
data class BackupAccount(
    val id: String,
    val name: String,
    val type: String,
    val openingBalancePaise: Long,
    val notes: String,
    val isArchived: Boolean,
    val createdAtMillis: Long
)

@Serializable
data class BackupCategory(
    val id: String,
    val nameEn: String,
    val nameHi: String,
    val kind: String,
    val iconKey: String,
    val colorHex: Long,
    val isCustom: Boolean,
    val sortOrder: Int
)

@Serializable
data class BackupPerson(
    val id: String,
    val name: String,
    val mobileNumber: String,
    val address: String,
    val openingBalancePaise: Long,
    val dueDateMillis: Long?,
    val reminderEnabled: Boolean,
    val notes: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Serializable
data class BackupTransaction(
    val id: String,
    val type: String,
    val amountPaise: Long,
    val dateMillis: Long,
    val accountId: String,
    val toAccountId: String?,
    val categoryId: String?,
    val personId: String?,
    val sourceOrParty: String,
    val paymentMethod: String,
    val description: String,
    val notes: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Serializable
data class BackupAttachment(
    val id: String,
    val transactionId: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val createdAtMillis: Long,
    val contentBase64: String? = null
)

@Serializable
data class BackupSavingsGoal(
    val id: String,
    val name: String,
    val targetAmountPaise: Long,
    val savedAmountPaise: Long,
    val targetDateMillis: Long?,
    val notes: String,
    val colorHex: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Serializable
data class BackupSavingsContribution(
    val id: String,
    val goalId: String,
    val accountId: String?,
    val amountPaise: Long,
    val dateMillis: Long,
    val notes: String,
    val createdAtMillis: Long
)

@Serializable
data class BackupReminder(
    val id: String,
    val title: String,
    val amountPaise: Long?,
    val dueDateMillis: Long,
    val personId: String?,
    val isCompleted: Boolean,
    val notes: String,
    val createdAtMillis: Long
)
