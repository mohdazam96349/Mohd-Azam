package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AccountEntity
import com.example.data.local.AttachmentEntity
import com.example.data.local.BackupHistoryEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.HisabDatabase
import com.example.data.local.PersonEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.SavingsContributionEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.domain.model.AccountModel
import com.example.domain.model.AccountType
import com.example.domain.model.AccountWithBalance
import com.example.domain.model.AccountingEngine
import com.example.domain.model.AttachmentModel
import com.example.domain.model.BackupHistoryModel
import com.example.domain.model.CategoryKind
import com.example.domain.model.CategoryModel
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PersonModel
import com.example.domain.model.PersonWithBalance
import com.example.domain.model.ReminderModel
import com.example.domain.model.SavingsContributionModel
import com.example.domain.model.SavingsGoalModel
import com.example.domain.model.TransactionDetails
import com.example.domain.model.TransactionModel
import com.example.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

sealed class SaveTransactionResult {
    data class Success(val transactionId: String) : SaveTransactionResult()
    data class DuplicateDetected(val existingTransactionId: String) : SaveTransactionResult()
    data class Error(val message: String) : SaveTransactionResult()
}

class HisabRepository(
    private val db: HisabDatabase,
    private val attachmentStorage: AttachmentStorage
) {
    private val accountDao = db.accountDao()
    private val categoryDao = db.categoryDao()
    private val personDao = db.personDao()
    private val transactionDao = db.transactionDao()
    private val attachmentDao = db.attachmentDao()
    private val savingsGoalDao = db.savingsGoalDao()
    private val reminderDao = db.reminderDao()
    private val backupHistoryDao = db.backupHistoryDao()

    val accountsFlow: Flow<List<AccountModel>> =
        accountDao.observeAll().map { list -> list.map { it.toDomain() } }

    val categoriesFlow: Flow<List<CategoryModel>> =
        categoryDao.observeAll().map { list -> list.map { it.toDomain() } }

    val personsFlow: Flow<List<PersonModel>> =
        personDao.observeAll().map { list -> list.map { it.toDomain() } }

    val transactionsFlow: Flow<List<TransactionModel>> =
        transactionDao.observeAll().map { list -> list.map { it.toDomain() } }

    val attachmentsFlow: Flow<List<AttachmentModel>> =
        attachmentDao.observeAll().map { list -> list.map { it.toDomain() } }

    val savingsGoalsFlow: Flow<List<SavingsGoalModel>> =
        savingsGoalDao.observeAllGoals().map { list -> list.map { it.toDomain() } }

    val savingsContributionsFlow: Flow<List<SavingsContributionModel>> =
        savingsGoalDao.observeAllContributions().map { list -> list.map { it.toDomain() } }

    val remindersFlow: Flow<List<ReminderModel>> =
        reminderDao.observeAll().map { list -> list.map { it.toDomain() } }

    val backupHistoryFlow: Flow<List<BackupHistoryModel>> =
        backupHistoryDao.observeAll().map { list -> list.map { it.toDomain() } }

    val accountsWithBalanceFlow: Flow<List<AccountWithBalance>> =
        combine(accountsFlow, transactionsFlow) { accounts, txs ->
            accounts.map { acc -> AccountingEngine.computeAccountBalance(acc, txs) }
        }

    val personsWithBalanceFlow: Flow<List<PersonWithBalance>> =
        combine(personsFlow, transactionsFlow) { persons, txs ->
            persons.map { person -> AccountingEngine.computePersonBalance(person, txs) }
        }

    val transactionDetailsFlow: Flow<List<TransactionDetails>> =
        combine(
            transactionsFlow,
            accountsFlow,
            categoriesFlow,
            personsFlow,
            attachmentsFlow
        ) { txs, accounts, categories, persons, attachments ->
            val accMap = accounts.associateBy { it.id }
            val catMap = categories.associateBy { it.id }
            val personMap = persons.associateBy { it.id }
            val attachByTx = attachments.groupBy { it.transactionId }

            txs.map { tx ->
                val acc = accMap[tx.accountId]
                val toAcc = tx.toAccountId?.let { accMap[it] }
                TransactionDetails(
                    transaction = tx,
                    accountName = acc?.name ?: "Account",
                    accountType = acc?.type ?: AccountType.OTHER,
                    toAccountName = toAcc?.name,
                    category = tx.categoryId?.let { catMap[it] },
                    personName = tx.personId?.let { personMap[it]?.name },
                    attachments = attachByTx[tx.id].orEmpty()
                )
            }
        }

    suspend fun ensureDefaultsSeeded() {
        db.withTransaction {
            if (accountDao.getAllOnce().isEmpty()) {
                accountDao.upsertAll(HisabDatabase.defaultAccounts())
            }
            if (categoryDao.getAllOnce().isEmpty()) {
                categoryDao.upsertAll(HisabDatabase.defaultCategories())
            }
        }
    }

    suspend fun saveTransaction(
        transaction: TransactionModel,
        attachments: List<AttachmentModel>,
        allowDuplicate: Boolean = false
    ): SaveTransactionResult {
        if (transaction.amountPaise <= 0L) {
            return SaveTransactionResult.Error("Amount must be greater than zero")
        }
        if (transaction.accountId.isBlank()) {
            return SaveTransactionResult.Error("Please select an account")
        }
        if (transaction.type == TransactionType.TRANSFER) {
            if (transaction.toAccountId.isNullOrBlank()) {
                return SaveTransactionResult.Error("Please select a destination account")
            }
            if (transaction.toAccountId == transaction.accountId) {
                return SaveTransactionResult.Error("Source and destination accounts must differ")
            }
        }
        if (transaction.type in listOf(
                TransactionType.LOAN_GIVEN,
                TransactionType.LOAN_RECEIVED,
                TransactionType.LOAN_COLLECTION,
                TransactionType.LOAN_REPAYMENT
            ) && transaction.personId.isNullOrBlank()
        ) {
            return SaveTransactionResult.Error("Please select a person for Udhar entry")
        }

        return db.withTransaction {
            val existing = transactionDao.getById(transaction.id)
            if (existing == null && !allowDuplicate) {
                val targetSig = AccountingEngine.computeDuplicateSignature(
                    type = transaction.type,
                    amountPaise = transaction.amountPaise,
                    dateMillis = transaction.dateMillis,
                    accountId = transaction.accountId,
                    toAccountId = transaction.toAccountId,
                    personId = transaction.personId,
                    categoryId = transaction.categoryId,
                    description = transaction.description
                )
                val allExisting = transactionDao.getAllOnce().map { it.toDomain() }
                val dup = allExisting.firstOrNull { old ->
                    AccountingEngine.computeDuplicateSignature(
                        type = old.type,
                        amountPaise = old.amountPaise,
                        dateMillis = old.dateMillis,
                        accountId = old.accountId,
                        toAccountId = old.toAccountId,
                        personId = old.personId,
                        categoryId = old.categoryId,
                        description = old.description
                    ) == targetSig
                }
                if (dup != null) {
                    return@withTransaction SaveTransactionResult.DuplicateDetected(dup.id)
                }
            }

            transactionDao.upsert(TransactionEntity.fromDomain(transaction))
            val existingAttachments = attachmentDao.getForTransaction(transaction.id)
            val keptIds = attachments.map { it.id }.toSet()
            existingAttachments
                .filter { it.id !in keptIds }
                .forEach { removed ->
                    attachmentStorage.deleteFile(removed.localPath)
                }
            attachmentDao.deleteForTransaction(transaction.id)
            if (attachments.isNotEmpty()) {
                attachmentDao.upsertAll(
                    attachments.map {
                        AttachmentEntity.fromDomain(it.copy(transactionId = transaction.id))
                    }
                )
            }
            SaveTransactionResult.Success(transaction.id)
        }
    }

    suspend fun deleteTransaction(transactionId: String) {
        db.withTransaction {
            val attachments = attachmentDao.getForTransaction(transactionId)
            attachments.forEach { attachmentStorage.deleteFile(it.localPath) }
            transactionDao.deleteById(transactionId)
        }
    }

    suspend fun duplicateTransaction(transactionId: String): String? {
        return db.withTransaction {
            val original = transactionDao.getById(transactionId)?.toDomain() ?: return@withTransaction null
            val now = System.currentTimeMillis()
            val newId = UUID.randomUUID().toString()
            val copy = original.copy(
                id = newId,
                createdAtMillis = now,
                updatedAtMillis = now
            )
            transactionDao.upsert(TransactionEntity.fromDomain(copy))
            newId
        }
    }

    suspend fun saveAccount(account: AccountModel) {
        db.withTransaction {
            accountDao.upsert(AccountEntity.fromDomain(account))
        }
    }

    suspend fun deleteAccount(accountId: String): Boolean {
        return db.withTransaction {
            val hasTx = transactionDao.getAllOnce().any {
                it.accountId == accountId || it.toAccountId == accountId
            }
            if (hasTx) {
                false
            } else {
                accountDao.deleteById(accountId)
                true
            }
        }
    }

    suspend fun saveCustomCategory(
        nameEn: String,
        nameHi: String,
        kind: CategoryKind,
        colorHex: Long
    ) {
        val now = System.currentTimeMillis()
        val category = CategoryModel(
            id = "cat_${UUID.randomUUID()}",
            nameEn = nameEn.trim(),
            nameHi = nameHi.trim().ifBlank { nameEn.trim() },
            kind = kind,
            iconKey = "label",
            colorHex = colorHex,
            isCustom = true,
            sortOrder = (now % 100_000L).toInt() + 100
        )
        categoryDao.upsert(CategoryEntity.fromDomain(category))
    }

    suspend fun deleteCustomCategory(categoryId: String) {
        categoryDao.deleteCustomById(categoryId)
    }

    suspend fun savePerson(person: PersonModel) {
        db.withTransaction {
            personDao.upsert(PersonEntity.fromDomain(person))
        }
    }

    suspend fun deletePerson(personId: String): Boolean {
        return db.withTransaction {
            val hasTx = transactionDao.getAllOnce().any { it.personId == personId }
            if (hasTx) {
                false
            } else {
                personDao.deleteById(personId)
                true
            }
        }
    }

    suspend fun recordUdharSettlement(
        personWithBalance: PersonWithBalance,
        amountPaise: Long,
        accountId: String,
        paymentMethod: PaymentMethod,
        dateMillis: Long,
        notes: String
    ): SaveTransactionResult {
        if (amountPaise <= 0L) {
            return SaveTransactionResult.Error("Payment amount must be greater than zero")
        }
        val txType = if (personWithBalance.currentOutstandingPaise >= 0L) {
            TransactionType.LOAN_COLLECTION
        } else {
            TransactionType.LOAN_REPAYMENT
        }
        val now = System.currentTimeMillis()
        val tx = TransactionModel(
            id = UUID.randomUUID().toString(),
            type = txType,
            amountPaise = amountPaise,
            dateMillis = dateMillis,
            accountId = accountId,
            personId = personWithBalance.person.id,
            sourceOrParty = personWithBalance.person.name,
            paymentMethod = paymentMethod,
            description = if (txType == TransactionType.LOAN_COLLECTION) {
                "Udhar received from ${personWithBalance.person.name}"
            } else {
                "Udhar paid to ${personWithBalance.person.name}"
            },
            notes = notes,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        return saveTransaction(tx, emptyList(), allowDuplicate = true)
    }

    suspend fun saveSavingsGoal(goal: SavingsGoalModel) {
        db.withTransaction {
            savingsGoalDao.upsertGoal(SavingsGoalEntity.fromDomain(goal))
        }
    }

    suspend fun deleteSavingsGoal(goalId: String) {
        db.withTransaction {
            savingsGoalDao.deleteGoalById(goalId)
        }
    }

    suspend fun addSavingsContribution(
        goalId: String,
        amountPaise: Long,
        sourceAccountId: String?,
        dateMillis: Long,
        notes: String
    ) {
        if (amountPaise <= 0L) return
        val now = System.currentTimeMillis()
        db.withTransaction {
            val goal = savingsGoalDao.getGoalById(goalId)?.toDomain() ?: return@withTransaction
            val updated = goal.copy(
                savedAmountPaise = goal.savedAmountPaise + amountPaise,
                updatedAtMillis = now
            )
            savingsGoalDao.upsertGoal(SavingsGoalEntity.fromDomain(updated))
            savingsGoalDao.upsertContribution(
                SavingsContributionEntity(
                    id = UUID.randomUUID().toString(),
                    goalId = goalId,
                    accountId = sourceAccountId,
                    amountPaise = amountPaise,
                    dateMillis = dateMillis,
                    notes = notes,
                    createdAtMillis = now
                )
            )
            if (!sourceAccountId.isNullOrBlank()) {
                // Record internal transfer note or keep savings separate from expense?
                // Accounting rule: savings allocation should not artificially inflate Expenses;
                // if user wants account deduction, record a transfer or leave balance intact if unassigned.
                // Let's keep savings tracking non-destructive unless transferred to a dedicated Savings account.
            }
        }
    }

    suspend fun saveReminder(reminder: ReminderModel) {
        reminderDao.upsert(ReminderEntity.fromDomain(reminder))
    }

    suspend fun toggleReminderComplete(reminder: ReminderModel) {
        reminderDao.update(ReminderEntity.fromDomain(reminder.copy(isCompleted = !reminder.isCompleted)))
    }

    suspend fun deleteReminder(reminderId: String) {
        reminderDao.deleteById(reminderId)
    }

    suspend fun recordBackupHistory(history: BackupHistoryModel) {
        backupHistoryDao.insert(BackupHistoryEntity.fromDomain(history))
    }
}
