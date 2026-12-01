package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.AccountModel
import com.example.domain.model.AccountType
import com.example.domain.model.AttachmentModel
import com.example.domain.model.BackupHistoryModel
import com.example.domain.model.CategoryKind
import com.example.domain.model.CategoryModel
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PersonModel
import com.example.domain.model.ReminderModel
import com.example.domain.model.SavingsContributionModel
import com.example.domain.model.SavingsGoalModel
import com.example.domain.model.TransactionModel
import com.example.domain.model.TransactionType

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val openingBalancePaise: Long,
    val notes: String,
    val isArchived: Boolean = false,
    val createdAtMillis: Long
) {
    fun toDomain() = AccountModel(
        id = id,
        name = name,
        type = AccountType.entries.firstOrNull { it.name == type } ?: AccountType.OTHER,
        openingBalancePaise = openingBalancePaise,
        notes = notes,
        isArchived = isArchived,
        createdAtMillis = createdAtMillis
    )

    companion object {
        fun fromDomain(m: AccountModel) = AccountEntity(
            id = m.id,
            name = m.name,
            type = m.type.name,
            openingBalancePaise = m.openingBalancePaise,
            notes = m.notes,
            isArchived = m.isArchived,
            createdAtMillis = m.createdAtMillis
        )
    }
}

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val nameEn: String,
    val nameHi: String,
    val kind: String,
    val iconKey: String,
    val colorHex: Long,
    val isCustom: Boolean,
    val sortOrder: Int
) {
    fun toDomain() = CategoryModel(
        id = id,
        nameEn = nameEn,
        nameHi = nameHi,
        kind = CategoryKind.entries.firstOrNull { it.name == kind } ?: CategoryKind.EXPENSE,
        iconKey = iconKey,
        colorHex = colorHex,
        isCustom = isCustom,
        sortOrder = sortOrder
    )

    companion object {
        fun fromDomain(m: CategoryModel) = CategoryEntity(
            id = m.id,
            nameEn = m.nameEn,
            nameHi = m.nameHi,
            kind = m.kind.name,
            iconKey = m.iconKey,
            colorHex = m.colorHex,
            isCustom = m.isCustom,
            sortOrder = m.sortOrder
        )
    }
}

@Entity(tableName = "persons")
data class PersonEntity(
    @PrimaryKey val id: String,
    val name: String,
    val mobileNumber: String,
    val address: String,
    val openingBalancePaise: Long,
    val dueDateMillis: Long?,
    val reminderEnabled: Boolean,
    val notes: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain() = PersonModel(
        id = id,
        name = name,
        mobileNumber = mobileNumber,
        address = address,
        openingBalancePaise = openingBalancePaise,
        dueDateMillis = dueDateMillis,
        reminderEnabled = reminderEnabled,
        notes = notes,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )

    companion object {
        fun fromDomain(m: PersonModel) = PersonEntity(
            id = m.id,
            name = m.name,
            mobileNumber = m.mobileNumber,
            address = m.address,
            openingBalancePaise = m.openingBalancePaise,
            dueDateMillis = m.dueDateMillis,
            reminderEnabled = m.reminderEnabled,
            notes = m.notes,
            createdAtMillis = m.createdAtMillis,
            updatedAtMillis = m.updatedAtMillis
        )
    }
}

@Entity(
    tableName = "transactions",
    indices = [
        Index("dateMillis"),
        Index("accountId"),
        Index("toAccountId"),
        Index("categoryId"),
        Index("personId"),
        Index("type")
    ]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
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
) {
    fun toDomain() = TransactionModel(
        id = id,
        type = TransactionType.entries.firstOrNull { it.name == type } ?: TransactionType.EXPENSE,
        amountPaise = amountPaise,
        dateMillis = dateMillis,
        accountId = accountId,
        toAccountId = toAccountId,
        categoryId = categoryId,
        personId = personId,
        sourceOrParty = sourceOrParty,
        paymentMethod = PaymentMethod.entries.firstOrNull { it.name == paymentMethod }
            ?: PaymentMethod.CASH,
        description = description,
        notes = notes,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )

    companion object {
        fun fromDomain(m: TransactionModel) = TransactionEntity(
            id = m.id,
            type = m.type.name,
            amountPaise = m.amountPaise,
            dateMillis = m.dateMillis,
            accountId = m.accountId,
            toAccountId = m.toAccountId,
            categoryId = m.categoryId,
            personId = m.personId,
            sourceOrParty = m.sourceOrParty,
            paymentMethod = m.paymentMethod.name,
            description = m.description,
            notes = m.notes,
            createdAtMillis = m.createdAtMillis,
            updatedAtMillis = m.updatedAtMillis
        )
    }
}

@Entity(
    tableName = "attachments",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("transactionId")]
)
data class AttachmentEntity(
    @PrimaryKey val id: String,
    val transactionId: String,
    val displayName: String,
    val mimeType: String,
    val localPath: String,
    val sizeBytes: Long,
    val createdAtMillis: Long
) {
    fun toDomain() = AttachmentModel(
        id = id,
        transactionId = transactionId,
        displayName = displayName,
        mimeType = mimeType,
        localPath = localPath,
        sizeBytes = sizeBytes,
        createdAtMillis = createdAtMillis
    )

    companion object {
        fun fromDomain(m: AttachmentModel) = AttachmentEntity(
            id = m.id,
            transactionId = m.transactionId,
            displayName = m.displayName,
            mimeType = m.mimeType,
            localPath = m.localPath,
            sizeBytes = m.sizeBytes,
            createdAtMillis = m.createdAtMillis
        )
    }
}

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey val id: String,
    val name: String,
    val targetAmountPaise: Long,
    val savedAmountPaise: Long,
    val targetDateMillis: Long?,
    val notes: String,
    val colorHex: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain() = SavingsGoalModel(
        id = id,
        name = name,
        targetAmountPaise = targetAmountPaise,
        savedAmountPaise = savedAmountPaise,
        targetDateMillis = targetDateMillis,
        notes = notes,
        colorHex = colorHex,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )

    companion object {
        fun fromDomain(m: SavingsGoalModel) = SavingsGoalEntity(
            id = m.id,
            name = m.name,
            targetAmountPaise = m.targetAmountPaise,
            savedAmountPaise = m.savedAmountPaise,
            targetDateMillis = m.targetDateMillis,
            notes = m.notes,
            colorHex = m.colorHex,
            createdAtMillis = m.createdAtMillis,
            updatedAtMillis = m.updatedAtMillis
        )
    }
}

@Entity(
    tableName = "savings_contributions",
    foreignKeys = [
        ForeignKey(
            entity = SavingsGoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goalId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("goalId")]
)
data class SavingsContributionEntity(
    @PrimaryKey val id: String,
    val goalId: String,
    val accountId: String?,
    val amountPaise: Long,
    val dateMillis: Long,
    val notes: String,
    val createdAtMillis: Long
) {
    fun toDomain() = SavingsContributionModel(
        id = id,
        goalId = goalId,
        accountId = accountId,
        amountPaise = amountPaise,
        dateMillis = dateMillis,
        notes = notes,
        createdAtMillis = createdAtMillis
    )

    companion object {
        fun fromDomain(m: SavingsContributionModel) = SavingsContributionEntity(
            id = m.id,
            goalId = m.goalId,
            accountId = m.accountId,
            amountPaise = m.amountPaise,
            dateMillis = m.dateMillis,
            notes = m.notes,
            createdAtMillis = m.createdAtMillis
        )
    }
}

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey val id: String,
    val title: String,
    val amountPaise: Long?,
    val dueDateMillis: Long,
    val personId: String?,
    val isCompleted: Boolean,
    val notes: String,
    val createdAtMillis: Long
) {
    fun toDomain() = ReminderModel(
        id = id,
        title = title,
        amountPaise = amountPaise,
        dueDateMillis = dueDateMillis,
        personId = personId,
        isCompleted = isCompleted,
        notes = notes,
        createdAtMillis = createdAtMillis
    )

    companion object {
        fun fromDomain(m: ReminderModel) = ReminderEntity(
            id = m.id,
            title = m.title,
            amountPaise = m.amountPaise,
            dueDateMillis = m.dueDateMillis,
            personId = m.personId,
            isCompleted = m.isCompleted,
            notes = m.notes,
            createdAtMillis = m.createdAtMillis
        )
    }
}

@Entity(tableName = "backup_history")
data class BackupHistoryEntity(
    @PrimaryKey val id: String,
    val timestampMillis: Long,
    val status: String,
    val mode: String,
    val driveFileId: String?,
    val fileName: String?,
    val fileSizeBytes: Long,
    val includedAttachments: Boolean,
    val message: String
) {
    fun toDomain() = BackupHistoryModel(
        id = id,
        timestampMillis = timestampMillis,
        status = status,
        mode = mode,
        driveFileId = driveFileId,
        fileName = fileName,
        fileSizeBytes = fileSizeBytes,
        includedAttachments = includedAttachments,
        message = message
    )

    companion object {
        fun fromDomain(m: BackupHistoryModel) = BackupHistoryEntity(
            id = m.id,
            timestampMillis = m.timestampMillis,
            status = m.status,
            mode = m.mode,
            driveFileId = m.driveFileId,
            fileName = m.fileName,
            fileSizeBytes = m.fileSizeBytes,
            includedAttachments = m.includedAttachments,
            message = m.message
        )
    }
}
