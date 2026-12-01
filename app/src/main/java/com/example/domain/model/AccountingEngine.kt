package com.example.domain.model

import java.util.Calendar
import kotlin.math.abs

/**
 * Pure, deterministic personal accounting engine enforcing all 10 accounting rules:
 * 1. Income increases selected account balance.
 * 2. Expense decreases selected account balance.
 * 3. Transfers only move money between accounts (never counted as income/expense).
 * 4. Loan given increases receivable balance & decreases source account balance.
 * 5. Loan received increases payable balance & increases destination account balance.
 * 6. Loan collection reduces receivable balance & increases destination account balance (never counted as income).
 * 7. Loan repayment reduces payable balance & decreases source account balance (never counted as expense).
 * 8. Editing and deleting transactions always recalculates all balances cleanly from ledger.
 */
object AccountingEngine {

    fun computeAccountBalance(
        account: AccountModel,
        allTransactions: List<TransactionModel>
    ): AccountWithBalance {
        var totalCredit = 0L
        var totalDebit = 0L

        for (tx in allTransactions) {
            when (tx.type) {
                TransactionType.INCOME,
                TransactionType.LOAN_RECEIVED,
                TransactionType.LOAN_COLLECTION -> {
                    if (tx.accountId == account.id) {
                        totalCredit += tx.amountPaise
                    }
                }
                TransactionType.EXPENSE,
                TransactionType.LOAN_GIVEN,
                TransactionType.LOAN_REPAYMENT -> {
                    if (tx.accountId == account.id) {
                        totalDebit += tx.amountPaise
                    }
                }
                TransactionType.TRANSFER -> {
                    if (tx.accountId == account.id) {
                        totalDebit += tx.amountPaise
                    }
                    if (tx.toAccountId == account.id) {
                        totalCredit += tx.amountPaise
                    }
                }
            }
        }

        val currentBalance = account.openingBalancePaise + totalCredit - totalDebit
        return AccountWithBalance(
            account = account,
            currentBalancePaise = currentBalance,
            totalCreditPaise = totalCredit,
            totalDebitPaise = totalDebit
        )
    }

    fun computePersonBalance(
        person: PersonModel,
        allTransactions: List<TransactionModel>
    ): PersonWithBalance {
        var given = 0L
        var received = 0L
        var taken = 0L
        var paid = 0L

        for (tx in allTransactions) {
            if (tx.personId != person.id) continue
            when (tx.type) {
                TransactionType.LOAN_GIVEN -> given += tx.amountPaise
                TransactionType.LOAN_COLLECTION -> received += tx.amountPaise
                TransactionType.LOAN_RECEIVED -> taken += tx.amountPaise
                TransactionType.LOAN_REPAYMENT -> paid += tx.amountPaise
                TransactionType.INCOME,
                TransactionType.EXPENSE,
                TransactionType.TRANSFER -> Unit
            }
        }

        // Positive = person owes me (Lena Hai)
        // Negative = I owe person (Dena Hai)
        val currentOutstanding = person.openingBalancePaise + given - received - taken + paid

        return PersonWithBalance(
            person = person,
            moneyGivenPaise = given,
            moneyReceivedPaise = received,
            moneyTakenPaise = taken,
            moneyPaidPaise = paid,
            currentOutstandingPaise = currentOutstanding
        )
    }

    fun computeDashboardSummary(
        accountsWithBalance: List<AccountWithBalance>,
        personsWithBalance: List<PersonWithBalance>,
        transactions: List<TransactionModel>,
        savingsGoals: List<SavingsGoalModel>,
        nowMillis: Long = System.currentTimeMillis()
    ): DashboardSummary {
        val activeAccounts = accountsWithBalance.filter { !it.account.isArchived }
        val totalBalance = activeAccounts.sumOf { it.currentBalancePaise }
        val cashInHand = activeAccounts
            .filter { it.account.type == AccountType.CASH }
            .sumOf { it.currentBalancePaise }
        val totalBank = activeAccounts
            .filter {
                it.account.type == AccountType.SAVINGS_BANK ||
                    it.account.type == AccountType.CURRENT_BANK ||
                    it.account.type == AccountType.UPI
            }
            .sumOf { it.currentBalancePaise }

        val totalIncome = transactions
            .filter { it.type == TransactionType.INCOME }
            .sumOf { it.amountPaise }
        val totalExpense = transactions
            .filter { it.type == TransactionType.EXPENSE }
            .sumOf { it.amountPaise }

        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val monthStart = Formatting.startOfMonth(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
        val monthEnd = Formatting.endOfMonth(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))

        val monthIncome = transactions
            .filter { it.type == TransactionType.INCOME && it.dateMillis in monthStart..monthEnd }
            .sumOf { it.amountPaise }
        val monthExpense = transactions
            .filter { it.type == TransactionType.EXPENSE && it.dateMillis in monthStart..monthEnd }
            .sumOf { it.amountPaise }

        val totalGivenReceivable = personsWithBalance
            .filter { it.currentOutstandingPaise > 0L }
            .sumOf { it.currentOutstandingPaise }
        val totalBorrowedPayable = personsWithBalance
            .filter { it.currentOutstandingPaise < 0L }
            .sumOf { abs(it.currentOutstandingPaise) }

        val totalSavings = savingsGoals.sumOf { it.savedAmountPaise }

        return DashboardSummary(
            totalAvailableBalancePaise = totalBalance,
            totalIncomePaise = totalIncome,
            totalExpensePaise = totalExpense,
            totalSavingsPaise = totalSavings,
            totalMoneyGivenPaise = totalGivenReceivable,
            totalMoneyBorrowedPaise = totalBorrowedPayable,
            cashInHandPaise = cashInHand,
            totalBankBalancePaise = totalBank,
            currentMonthIncomePaise = monthIncome,
            currentMonthExpensePaise = monthExpense,
            currentMonthNetSavingsPaise = monthIncome - monthExpense
        )
    }

    fun computeMonthlySeries(
        transactions: List<TransactionModel>,
        monthsCount: Int = 6,
        nowMillis: Long = System.currentTimeMillis()
    ): List<MonthlyPoint> {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, -(monthsCount - 1))
        }
        val points = mutableListOf<MonthlyPoint>()
        repeat(monthsCount) {
            val y = cal.get(Calendar.YEAR)
            val m = cal.get(Calendar.MONTH)
            val start = Formatting.startOfMonth(y, m)
            val end = Formatting.endOfMonth(y, m)
            val income = transactions
                .filter { it.type == TransactionType.INCOME && it.dateMillis in start..end }
                .sumOf { it.amountPaise }
            val expense = transactions
                .filter { it.type == TransactionType.EXPENSE && it.dateMillis in start..end }
                .sumOf { it.amountPaise }
            points.add(
                MonthlyPoint(
                    year = y,
                    monthZeroBased = m,
                    label = Formatting.monthShortLabel(y, m),
                    incomePaise = income,
                    expensePaise = expense,
                    netSavingsPaise = income - expense
                )
            )
            cal.add(Calendar.MONTH, 1)
        }
        return points
    }

    fun computeCategoryBreakdown(
        transactions: List<TransactionModel>,
        categories: List<CategoryModel>,
        kind: CategoryKind
    ): List<CategorySpend> {
        val targetType = if (kind == CategoryKind.INCOME) TransactionType.INCOME else TransactionType.EXPENSE
        val matching = transactions.filter { it.type == targetType }
        val total = matching.sumOf { it.amountPaise }
        if (total <= 0L) return emptyList()

        val catMap = categories.associateBy { it.id }
        val grouped = matching.groupBy { it.categoryId ?: "uncategorized" }

        return grouped.map { (catId, txs) ->
            val sum = txs.sumOf { it.amountPaise }
            val cat = catMap[catId]
            CategorySpend(
                categoryId = catId,
                nameEn = cat?.nameEn ?: "Other",
                nameHi = cat?.nameHi ?: "अन्य",
                colorHex = cat?.colorHex ?: 0xFF64748B,
                amountPaise = sum,
                percentage = ((sum.toDouble() / total.toDouble()) * 100.0).toFloat()
            )
        }.sortedByDescending { it.amountPaise }
    }

    fun computeReportSummary(
        period: ReportPeriod,
        startMillis: Long,
        endMillis: Long,
        accounts: List<AccountModel>,
        persons: List<PersonModel>,
        categories: List<CategoryModel>,
        allTransactions: List<TransactionModel>,
        allDetails: List<TransactionDetails>,
        savingsGoals: List<SavingsGoalModel>
    ): ReportSummary {
        val periodTx = allTransactions.filter { it.dateMillis in startMillis..endMillis }
        val periodDetails = allDetails.filter { it.transaction.dateMillis in startMillis..endMillis }

        val totalIncome = periodTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPaise }
        val totalExpense = periodTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPaise }
        val loanGiven = periodTx.filter { it.type == TransactionType.LOAN_GIVEN }.sumOf { it.amountPaise }
        val loanReceived = periodTx.filter { it.type == TransactionType.LOAN_RECEIVED }.sumOf { it.amountPaise }
        val loanCollected = periodTx.filter { it.type == TransactionType.LOAN_COLLECTION }.sumOf { it.amountPaise }
        val loanRepaid = periodTx.filter { it.type == TransactionType.LOAN_REPAYMENT }.sumOf { it.amountPaise }

        val openingTotalAccounts = accounts.sumOf { it.openingBalancePaise }
        val priorTx = allTransactions.filter { it.dateMillis < startMillis }
        val priorNet = priorTx.sumOf { tx ->
            when (tx.type) {
                TransactionType.INCOME,
                TransactionType.LOAN_RECEIVED,
                TransactionType.LOAN_COLLECTION -> tx.amountPaise
                TransactionType.EXPENSE,
                TransactionType.LOAN_GIVEN,
                TransactionType.LOAN_REPAYMENT -> -tx.amountPaise
                TransactionType.TRANSFER -> 0L
            }
        }
        val openingCashFlow = openingTotalAccounts + priorNet
        val operatingInflow = totalIncome
        val operatingOutflow = totalExpense
        val loanInflow = loanReceived + loanCollected
        val loanOutflow = loanGiven + loanRepaid
        val netCashFlow = (operatingInflow + loanInflow) - (operatingOutflow + loanOutflow)

        val accountSummaries = accounts.map { computeAccountBalance(it, periodTx) }
        val personSummaries = persons.map { computePersonBalance(it, allTransactions) }

        return ReportSummary(
            period = period,
            startMillis = startMillis,
            endMillis = endMillis,
            totalIncomePaise = totalIncome,
            totalExpensePaise = totalExpense,
            netSavingsPaise = totalIncome - totalExpense,
            loanGivenPaise = loanGiven,
            loanReceivedPaise = loanReceived,
            loanCollectedPaise = loanCollected,
            loanRepaidPaise = loanRepaid,
            incomeByCategory = computeCategoryBreakdown(periodTx, categories, CategoryKind.INCOME),
            expenseByCategory = computeCategoryBreakdown(periodTx, categories, CategoryKind.EXPENSE),
            accountSummaries = accountSummaries,
            personSummaries = personSummaries,
            savingsGoals = savingsGoals,
            cashFlow = CashFlowSummary(
                openingCashFlowPaise = openingCashFlow,
                operatingInflowPaise = operatingInflow,
                operatingOutflowPaise = operatingOutflow,
                loanInflowPaise = loanInflow,
                loanOutflowPaise = loanOutflow,
                netCashFlowPaise = netCashFlow,
                closingBalancePaise = openingCashFlow + netCashFlow
            ),
            transactions = periodDetails
        )
    }

    fun computeDuplicateSignature(
        type: TransactionType,
        amountPaise: Long,
        dateMillis: Long,
        accountId: String,
        toAccountId: String?,
        personId: String?,
        categoryId: String?,
        description: String
    ): String {
        val day = Formatting.startOfDay(dateMillis)
        return listOf(
            type.name,
            amountPaise.toString(),
            day.toString(),
            accountId,
            toAccountId.orEmpty(),
            personId.orEmpty(),
            categoryId.orEmpty(),
            description.trim().lowercase()
        ).joinToString("|")
    }
}
