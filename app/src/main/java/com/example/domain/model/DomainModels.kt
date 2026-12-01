package com.example.domain.model

enum class TransactionType {
    INCOME,
    EXPENSE,
    TRANSFER,
    LOAN_GIVEN,
    LOAN_RECEIVED,
    LOAN_COLLECTION,
    LOAN_REPAYMENT
}

enum class AccountType {
    CASH,
    SAVINGS_BANK,
    CURRENT_BANK,
    UPI,
    OTHER
}

enum class PaymentMethod {
    CASH,
    UPI,
    BANK_TRANSFER,
    CARD,
    CHEQUE,
    OTHER
}

enum class CategoryKind {
    INCOME,
    EXPENSE
}

enum class AppLanguage(val code: String) {
    ENGLISH("en"),
    HINDI("hi");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

enum class ThemeMode {
    LIGHT,
    DARK,
    SYSTEM
}

enum class DateFormatPattern(val pattern: String, val label: String) {
    DD_MM_YYYY("dd-MM-yyyy", "DD-MM-YYYY"),
    DD_MMM_YYYY("dd MMM yyyy", "DD MMM YYYY"),
    YYYY_MM_DD("yyyy-MM-dd", "YYYY-MM-DD")
}

enum class CurrencyOption(val code: String, val symbol: String, val label: String) {
    INR("INR", "₹", "Indian Rupee (₹)"),
    USD("USD", "$", "US Dollar ($)"),
    AED("AED", "د.إ", "UAE Dirham (AED)"),
    GBP("GBP", "£", "British Pound (£)"),
    EUR("EUR", "€", "Euro (€)")
}

enum class UdharSection {
    OWE_ME,
    I_OWE,
    SETTLED
}

enum class ReportPeriod {
    DAILY,
    WEEKLY,
    MONTHLY,
    YEARLY,
    CUSTOM
}

enum class ReportTab {
    OVERVIEW,
    INCOME,
    EXPENSE,
    ACCOUNTS,
    CATEGORIES,
    UDHAR,
    SAVINGS,
    CASH_FLOW
}

enum class SortOrder {
    NEWEST_FIRST,
    OLDEST_FIRST,
    HIGHEST_AMOUNT,
    LOWEST_AMOUNT
}

data class AccountModel(
    val id: String,
    val name: String,
    val type: AccountType,
    val openingBalancePaise: Long,
    val notes: String,
    val isArchived: Boolean = false,
    val createdAtMillis: Long
)

data class AccountWithBalance(
    val account: AccountModel,
    val currentBalancePaise: Long,
    val totalCreditPaise: Long,
    val totalDebitPaise: Long
)

data class CategoryModel(
    val id: String,
    val nameEn: String,
    val nameHi: String,
    val kind: CategoryKind,
    val iconKey: String,
    val colorHex: Long,
    val isCustom: Boolean,
    val sortOrder: Int
) {
    fun localizedName(language: AppLanguage): String =
        if (language == AppLanguage.HINDI && nameHi.isNotBlank()) nameHi else nameEn
}

data class PersonModel(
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

data class PersonWithBalance(
    val person: PersonModel,
    val moneyGivenPaise: Long,
    val moneyReceivedPaise: Long,
    val moneyTakenPaise: Long,
    val moneyPaidPaise: Long,
    val currentOutstandingPaise: Long
) {
    val section: UdharSection
        get() = when {
            currentOutstandingPaise > 0L -> UdharSection.OWE_ME
            currentOutstandingPaise < 0L -> UdharSection.I_OWE
            else -> UdharSection.SETTLED
        }

    val absoluteOutstandingPaise: Long
        get() = kotlin.math.abs(currentOutstandingPaise)
}

data class AttachmentModel(
    val id: String,
    val transactionId: String,
    val displayName: String,
    val mimeType: String,
    val localPath: String,
    val sizeBytes: Long,
    val createdAtMillis: Long
)

data class TransactionModel(
    val id: String,
    val type: TransactionType,
    val amountPaise: Long,
    val dateMillis: Long,
    val accountId: String,
    val toAccountId: String? = null,
    val categoryId: String? = null,
    val personId: String? = null,
    val sourceOrParty: String = "",
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val description: String = "",
    val notes: String = "",
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

data class TransactionDetails(
    val transaction: TransactionModel,
    val accountName: String,
    val accountType: AccountType,
    val toAccountName: String? = null,
    val category: CategoryModel? = null,
    val personName: String? = null,
    val attachments: List<AttachmentModel> = emptyList()
)

data class SavingsGoalModel(
    val id: String,
    val name: String,
    val targetAmountPaise: Long,
    val savedAmountPaise: Long,
    val targetDateMillis: Long?,
    val notes: String,
    val colorHex: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    val remainingAmountPaise: Long
        get() = (targetAmountPaise - savedAmountPaise).coerceAtLeast(0L)

    val progressFraction: Float
        get() = if (targetAmountPaise <= 0L) 0f
        else (savedAmountPaise.toDouble() / targetAmountPaise.toDouble()).toFloat().coerceIn(0f, 1f)

    val progressPercent: Int
        get() = if (targetAmountPaise <= 0L) 0
        else ((savedAmountPaise.toDouble() / targetAmountPaise.toDouble()) * 100.0).toInt().coerceIn(0, 100)
}

data class SavingsContributionModel(
    val id: String,
    val goalId: String,
    val accountId: String?,
    val amountPaise: Long,
    val dateMillis: Long,
    val notes: String,
    val createdAtMillis: Long
)

data class ReminderModel(
    val id: String,
    val title: String,
    val amountPaise: Long?,
    val dueDateMillis: Long,
    val personId: String?,
    val isCompleted: Boolean,
    val notes: String,
    val createdAtMillis: Long
)

data class BackupHistoryModel(
    val id: String,
    val timestampMillis: Long,
    val status: String,
    val mode: String,
    val driveFileId: String?,
    val fileName: String?,
    val fileSizeBytes: Long,
    val includedAttachments: Boolean,
    val message: String
)

data class MonthlyPoint(
    val year: Int,
    val monthZeroBased: Int,
    val label: String,
    val incomePaise: Long,
    val expensePaise: Long,
    val netSavingsPaise: Long
)

data class CategorySpend(
    val categoryId: String,
    val nameEn: String,
    val nameHi: String,
    val colorHex: Long,
    val amountPaise: Long,
    val percentage: Float
)

data class DashboardSummary(
    val totalAvailableBalancePaise: Long,
    val totalIncomePaise: Long,
    val totalExpensePaise: Long,
    val totalSavingsPaise: Long,
    val totalMoneyGivenPaise: Long,
    val totalMoneyBorrowedPaise: Long,
    val cashInHandPaise: Long,
    val totalBankBalancePaise: Long,
    val currentMonthIncomePaise: Long,
    val currentMonthExpensePaise: Long,
    val currentMonthNetSavingsPaise: Long
)

data class CashFlowSummary(
    val openingCashFlowPaise: Long,
    val operatingInflowPaise: Long,
    val operatingOutflowPaise: Long,
    val loanInflowPaise: Long,
    val loanOutflowPaise: Long,
    val netCashFlowPaise: Long,
    val closingBalancePaise: Long
)

data class ReportSummary(
    val period: ReportPeriod,
    val startMillis: Long,
    val endMillis: Long,
    val totalIncomePaise: Long,
    val totalExpensePaise: Long,
    val netSavingsPaise: Long,
    val loanGivenPaise: Long,
    val loanReceivedPaise: Long,
    val loanCollectedPaise: Long,
    val loanRepaidPaise: Long,
    val incomeByCategory: List<CategorySpend>,
    val expenseByCategory: List<CategorySpend>,
    val accountSummaries: List<AccountWithBalance>,
    val personSummaries: List<PersonWithBalance>,
    val savingsGoals: List<SavingsGoalModel>,
    val cashFlow: CashFlowSummary,
    val transactions: List<TransactionDetails>
)
