package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.HisabApplication
import com.example.data.export.ExcelExportGenerator
import com.example.data.export.PdfExportGenerator
import com.example.data.local.AppPreferences
import com.example.data.local.PreferencesManager
import com.example.data.repository.AttachmentStorage
import com.example.data.repository.HisabRepository
import com.example.data.repository.SaveTransactionResult
import com.example.domain.model.AccountModel
import com.example.domain.model.AccountType
import com.example.domain.model.AccountWithBalance
import com.example.domain.model.AccountingEngine
import com.example.domain.model.AttachmentModel
import com.example.domain.model.CategoryKind
import com.example.domain.model.CategoryModel
import com.example.domain.model.CategorySpend
import com.example.domain.model.DashboardSummary
import com.example.domain.model.Formatting
import com.example.domain.model.MonthlyPoint
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PersonModel
import com.example.domain.model.PersonWithBalance
import com.example.domain.model.ReminderModel
import com.example.domain.model.ReportPeriod
import com.example.domain.model.ReportSummary
import com.example.domain.model.SavingsContributionModel
import com.example.domain.model.SavingsGoalModel
import com.example.domain.model.SortOrder
import com.example.domain.model.TransactionDetails
import com.example.domain.model.TransactionModel
import com.example.domain.model.TransactionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.util.Calendar
import java.util.UUID

data class TransactionFilterState(
    val searchQuery: String = "",
    val typeFilter: TransactionType? = null,
    val accountIdFilter: String? = null,
    val categoryIdFilter: String? = null,
    val startDateMillis: Long? = null,
    val endDateMillis: Long? = null,
    val minAmountPaise: Long? = null,
    val maxAmountPaise: Long? = null,
    val sortOrder: SortOrder = SortOrder.NEWEST_FIRST
)

data class ReportFilterState(
    val period: ReportPeriod = ReportPeriod.MONTHLY,
    val customStartMillis: Long = Formatting.startOfMonth(
        Calendar.getInstance().get(Calendar.YEAR),
        Calendar.getInstance().get(Calendar.MONTH)
    ),
    val customEndMillis: Long = Formatting.endOfMonth(
        Calendar.getInstance().get(Calendar.YEAR),
        Calendar.getInstance().get(Calendar.MONTH)
    )
)

class HisabViewModel(
    private val repository: HisabRepository,
    private val preferencesManager: PreferencesManager,
    private val attachmentStorage: AttachmentStorage
) : ViewModel() {

    val preferences: StateFlow<AppPreferences> = preferencesManager.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences())

    val accountsWithBalance: StateFlow<List<AccountWithBalance>> =
        repository.accountsWithBalanceFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val personsWithBalance: StateFlow<List<PersonWithBalance>> =
        repository.personsWithBalanceFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<CategoryModel>> =
        repository.categoriesFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transactionDetails: StateFlow<List<TransactionDetails>> =
        repository.transactionDetailsFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savingsGoals: StateFlow<List<SavingsGoalModel>> =
        repository.savingsGoalsFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savingsContributions: StateFlow<List<SavingsContributionModel>> =
        repository.savingsContributionsFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reminders: StateFlow<List<ReminderModel>> =
        repository.remindersFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dashboardSummary: StateFlow<DashboardSummary> = combine(
        accountsWithBalance,
        personsWithBalance,
        repository.transactionsFlow,
        savingsGoals
    ) { accs, persons, txs, goals ->
        AccountingEngine.computeDashboardSummary(accs, persons, txs, goals)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        DashboardSummary(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0)
    )

    val monthlySeries: StateFlow<List<MonthlyPoint>> = combine(
        repository.transactionsFlow,
        preferences
    ) { txs, _ ->
        AccountingEngine.computeMonthlySeries(txs, monthsCount = 6)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val expenseCategoryBreakdown: StateFlow<List<CategorySpend>> = combine(
        repository.transactionsFlow,
        categories
    ) { txs, cats ->
        val now = Calendar.getInstance()
        val start = Formatting.startOfMonth(now.get(Calendar.YEAR), now.get(Calendar.MONTH))
        val end = Formatting.endOfMonth(now.get(Calendar.YEAR), now.get(Calendar.MONTH))
        val monthTx = txs.filter { it.dateMillis in start..end }
        val list = AccountingEngine.computeCategoryBreakdown(monthTx, cats, CategoryKind.EXPENSE)
        if (list.isNotEmpty()) list
        else AccountingEngine.computeCategoryBreakdown(txs, cats, CategoryKind.EXPENSE)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _txFilter = MutableStateFlow(TransactionFilterState())
    val txFilter: StateFlow<TransactionFilterState> = _txFilter

    val filteredTransactions: StateFlow<List<TransactionDetails>> = combine(
        transactionDetails,
        _txFilter
    ) { list, filter ->
        val q = filter.searchQuery.trim().lowercase()
        val filtered = list.filter { item ->
            val tx = item.transaction
            val matchesQuery = q.isEmpty() ||
                tx.description.lowercase().contains(q) ||
                tx.notes.lowercase().contains(q) ||
                tx.sourceOrParty.lowercase().contains(q) ||
                item.accountName.lowercase().contains(q) ||
                (item.category?.nameEn?.lowercase()?.contains(q) == true) ||
                (item.category?.nameHi?.lowercase()?.contains(q) == true) ||
                (item.personName?.lowercase()?.contains(q) == true)
            val matchesType = filter.typeFilter == null || tx.type == filter.typeFilter
            val matchesAccount = filter.accountIdFilter == null ||
                tx.accountId == filter.accountIdFilter ||
                tx.toAccountId == filter.accountIdFilter
            val matchesCategory = filter.categoryIdFilter == null || tx.categoryId == filter.categoryIdFilter
            val matchesStart = filter.startDateMillis == null || tx.dateMillis >= filter.startDateMillis
            val matchesEnd = filter.endDateMillis == null || tx.dateMillis <= filter.endDateMillis
            val matchesMin = filter.minAmountPaise == null || tx.amountPaise >= filter.minAmountPaise
            val matchesMax = filter.maxAmountPaise == null || tx.amountPaise <= filter.maxAmountPaise

            matchesQuery && matchesType && matchesAccount && matchesCategory &&
                matchesStart && matchesEnd && matchesMin && matchesMax
        }

        when (filter.sortOrder) {
            SortOrder.NEWEST_FIRST -> filtered.sortedWith(
                compareByDescending<TransactionDetails> { it.transaction.dateMillis }
                    .thenByDescending { it.transaction.createdAtMillis }
            )
            SortOrder.OLDEST_FIRST -> filtered.sortedWith(
                compareBy<TransactionDetails> { it.transaction.dateMillis }
                    .thenBy { it.transaction.createdAtMillis }
            )
            SortOrder.HIGHEST_AMOUNT -> filtered.sortedByDescending { it.transaction.amountPaise }
            SortOrder.LOWEST_AMOUNT -> filtered.sortedBy { it.transaction.amountPaise }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _reportFilter = MutableStateFlow(ReportFilterState())
    val reportFilter: StateFlow<ReportFilterState> = _reportFilter

    val currentReport: StateFlow<ReportSummary> = combine(
        _reportFilter,
        repository.accountsFlow,
        repository.personsFlow,
        categories,
        repository.transactionsFlow,
        transactionDetails,
        savingsGoals
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val filter = values[0] as ReportFilterState
        @Suppress("UNCHECKED_CAST")
        val accs = values[1] as List<AccountModel>
        @Suppress("UNCHECKED_CAST")
        val persons = values[2] as List<PersonModel>
        @Suppress("UNCHECKED_CAST")
        val cats = values[3] as List<CategoryModel>
        @Suppress("UNCHECKED_CAST")
        val txs = values[4] as List<TransactionModel>
        @Suppress("UNCHECKED_CAST")
        val details = values[5] as List<TransactionDetails>
        @Suppress("UNCHECKED_CAST")
        val goals = values[6] as List<SavingsGoalModel>

        val (start, end) = resolveReportRange(filter)
        AccountingEngine.computeReportSummary(
            period = filter.period,
            startMillis = start,
            endMillis = end,
            accounts = accs,
            persons = persons,
            categories = cats,
            allTransactions = txs,
            allDetails = details,
            savingsGoals = goals
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AccountingEngine.computeReportSummary(
            ReportPeriod.MONTHLY,
            0L,
            System.currentTimeMillis(),
            emptyList(),
            emptyList(),
            emptyList(),
            emptyList(),
            emptyList(),
            emptyList()
        )
    )

    private fun resolveReportRange(filter: ReportFilterState): Pair<Long, Long> {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        return when (filter.period) {
            ReportPeriod.DAILY -> Formatting.startOfDay(now) to Formatting.endOfDay(now)
            ReportPeriod.WEEKLY -> Formatting.startOfWeek(now) to Formatting.endOfWeek(now)
            ReportPeriod.MONTHLY -> Formatting.startOfMonth(
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH)
            ) to Formatting.endOfMonth(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
            ReportPeriod.YEARLY -> Formatting.startOfYear(cal.get(Calendar.YEAR)) to
                Formatting.endOfYear(cal.get(Calendar.YEAR))
            ReportPeriod.CUSTOM -> Formatting.startOfDay(filter.customStartMillis) to
                Formatting.endOfDay(filter.customEndMillis)
        }
    }

    fun updateTxFilter(transform: (TransactionFilterState) -> TransactionFilterState) {
        _txFilter.value = transform(_txFilter.value)
    }

    fun clearTxFilters() {
        _txFilter.value = TransactionFilterState()
    }

    fun updateReportPeriod(period: ReportPeriod) {
        _reportFilter.value = _reportFilter.value.copy(period = period)
    }

    fun updateCustomReportRange(startMillis: Long, endMillis: Long) {
        _reportFilter.value = _reportFilter.value.copy(
            period = ReportPeriod.CUSTOM,
            customStartMillis = minOf(startMillis, endMillis),
            customEndMillis = maxOf(startMillis, endMillis)
        )
    }

    suspend fun copyAttachmentFromUri(uri: Uri, transactionId: String): AttachmentModel? =
        withContext(Dispatchers.IO) {
            attachmentStorage.copyFromUri(uri, transactionId)
        }

    suspend fun saveTransaction(
        tx: TransactionModel,
        attachments: List<AttachmentModel>,
        allowDuplicate: Boolean
    ): SaveTransactionResult = repository.saveTransaction(tx, attachments, allowDuplicate)

    fun deleteTransaction(id: String) {
        viewModelScope.launch { repository.deleteTransaction(id) }
    }

    fun duplicateTransaction(id: String) {
        viewModelScope.launch { repository.duplicateTransaction(id) }
    }

    fun saveAccount(
        existing: AccountModel?,
        name: String,
        type: AccountType,
        openingBalancePaise: Long,
        notes: String
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val model = existing?.copy(
                name = name.trim(),
                type = type,
                openingBalancePaise = openingBalancePaise,
                notes = notes.trim()
            ) ?: AccountModel(
                id = "acc_${UUID.randomUUID()}",
                name = name.trim(),
                type = type,
                openingBalancePaise = openingBalancePaise,
                notes = notes.trim(),
                createdAtMillis = now
            )
            repository.saveAccount(model)
        }
    }

    suspend fun deleteAccount(accountId: String): Boolean = repository.deleteAccount(accountId)

    fun saveCustomCategory(nameEn: String, nameHi: String, kind: CategoryKind, colorHex: Long) {
        viewModelScope.launch {
            repository.saveCustomCategory(nameEn, nameHi, kind, colorHex)
        }
    }

    fun deleteCustomCategory(categoryId: String) {
        viewModelScope.launch { repository.deleteCustomCategory(categoryId) }
    }

    fun savePerson(
        existing: PersonModel?,
        name: String,
        mobile: String,
        address: String,
        openingBalancePaise: Long,
        dueDateMillis: Long?,
        reminderEnabled: Boolean,
        notes: String
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val model = existing?.copy(
                name = name.trim(),
                mobileNumber = mobile.trim(),
                address = address.trim(),
                openingBalancePaise = openingBalancePaise,
                dueDateMillis = dueDateMillis,
                reminderEnabled = reminderEnabled,
                notes = notes.trim(),
                updatedAtMillis = now
            ) ?: PersonModel(
                id = "per_${UUID.randomUUID()}",
                name = name.trim(),
                mobileNumber = mobile.trim(),
                address = address.trim(),
                openingBalancePaise = openingBalancePaise,
                dueDateMillis = dueDateMillis,
                reminderEnabled = reminderEnabled,
                notes = notes.trim(),
                createdAtMillis = now,
                updatedAtMillis = now
            )
            repository.savePerson(model)
        }
    }

    suspend fun deletePerson(personId: String): Boolean = repository.deletePerson(personId)

    suspend fun recordUdharSettlement(
        personWithBalance: PersonWithBalance,
        amountPaise: Long,
        accountId: String,
        paymentMethod: PaymentMethod,
        dateMillis: Long,
        notes: String
    ): SaveTransactionResult = repository.recordUdharSettlement(
        personWithBalance,
        amountPaise,
        accountId,
        paymentMethod,
        dateMillis,
        notes
    )

    fun saveSavingsGoal(
        existing: SavingsGoalModel?,
        name: String,
        targetAmountPaise: Long,
        savedAmountPaise: Long,
        targetDateMillis: Long?,
        notes: String,
        colorHex: Long
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val model = existing?.copy(
                name = name.trim(),
                targetAmountPaise = targetAmountPaise,
                savedAmountPaise = savedAmountPaise,
                targetDateMillis = targetDateMillis,
                notes = notes.trim(),
                colorHex = colorHex,
                updatedAtMillis = now
            ) ?: SavingsGoalModel(
                id = "goal_${UUID.randomUUID()}",
                name = name.trim(),
                targetAmountPaise = targetAmountPaise,
                savedAmountPaise = savedAmountPaise,
                targetDateMillis = targetDateMillis,
                notes = notes.trim(),
                colorHex = colorHex,
                createdAtMillis = now,
                updatedAtMillis = now
            )
            repository.saveSavingsGoal(model)
        }
    }

    fun deleteSavingsGoal(goalId: String) {
        viewModelScope.launch { repository.deleteSavingsGoal(goalId) }
    }

    fun addSavingsContribution(
        goalId: String,
        amountPaise: Long,
        sourceAccountId: String?,
        dateMillis: Long,
        notes: String
    ) {
        viewModelScope.launch {
            repository.addSavingsContribution(goalId, amountPaise, sourceAccountId, dateMillis, notes)
        }
    }

    fun saveReminder(
        title: String,
        amountPaise: Long?,
        dueDateMillis: Long,
        personId: String?,
        notes: String
    ) {
        viewModelScope.launch {
            repository.saveReminder(
                ReminderModel(
                    id = "rem_${UUID.randomUUID()}",
                    title = title.trim(),
                    amountPaise = amountPaise,
                    dueDateMillis = dueDateMillis,
                    personId = personId,
                    isCompleted = false,
                    notes = notes.trim(),
                    createdAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun toggleReminderComplete(reminder: ReminderModel) {
        viewModelScope.launch { repository.toggleReminderComplete(reminder) }
    }

    fun deleteReminder(reminderId: String) {
        viewModelScope.launch { repository.deleteReminder(reminderId) }
    }

    suspend fun exportReportPdf(outputStream: OutputStream) = withContext(Dispatchers.IO) {
        val prefs = preferences.value
        PdfExportGenerator.writeFinancialReportPdf(
            outputStream = outputStream,
            report = currentReport.value,
            currency = prefs.currency,
            dateFormat = prefs.dateFormat,
            language = prefs.language
        )
    }

    suspend fun exportReportExcel(outputStream: OutputStream) = withContext(Dispatchers.IO) {
        val prefs = preferences.value
        ExcelExportGenerator.writeFinancialReportXlsx(
            outputStream = outputStream,
            report = currentReport.value,
            currency = prefs.currency,
            dateFormat = prefs.dateFormat,
            language = prefs.language
        )
    }

    suspend fun exportPersonStatementPdf(
        outputStream: OutputStream,
        personWithBalance: PersonWithBalance
    ) = withContext(Dispatchers.IO) {
        val prefs = preferences.value
        val personTx = transactionDetails.value.filter {
            it.transaction.personId == personWithBalance.person.id
        }
        PdfExportGenerator.writeUdharPersonStatementPdf(
            outputStream = outputStream,
            personWithBalance = personWithBalance,
            transactions = personTx,
            currency = prefs.currency,
            dateFormat = prefs.dateFormat
        )
    }

    companion object {
        fun factory(app: HisabApplication): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return HisabViewModel(
                        repository = app.repository,
                        preferencesManager = app.preferencesManager,
                        attachmentStorage = app.attachmentStorage
                    ) as T
                }
            }
    }
}
