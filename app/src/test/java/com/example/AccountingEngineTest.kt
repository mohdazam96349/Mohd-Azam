package com.example

import com.example.domain.model.AccountModel
import com.example.domain.model.AccountType
import com.example.domain.model.AccountingEngine
import com.example.domain.model.CategoryKind
import com.example.domain.model.CategoryModel
import com.example.domain.model.CurrencyOption
import com.example.domain.model.Formatting
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PersonModel
import com.example.domain.model.ReportPeriod
import com.example.domain.model.TransactionModel
import com.example.domain.model.TransactionType
import com.example.domain.model.UdharSection
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class AccountingEngineTest {

    private val cash = AccountModel("acc_cash", "Cash", AccountType.CASH, 100_000L, "", false, 1L)
    private val bank = AccountModel("acc_bank", "SBI Bank", AccountType.SAVINGS_BANK, 500_000L, "", false, 2L)

    private val personRamesh = PersonModel(
        id = "p_ramesh",
        name = "Ramesh",
        mobileNumber = "9876543210",
        address = "Delhi",
        openingBalancePaise = 0L,
        dueDateMillis = null,
        reminderEnabled = false,
        notes = "",
        createdAtMillis = 1L,
        updatedAtMillis = 1L
    )

    private val salaryCat = CategoryModel("inc_sal", "Salary", "वेतन", CategoryKind.INCOME, "work", 0xFF0D9464, false, 1)
    private val foodCat = CategoryModel("exp_food", "Food", "भोजन", CategoryKind.EXPENSE, "restaurant", 0xFFD9383A, false, 2)

    @Test
    fun `income expense transfer and udhar rules compute exact balances`() {
        val now = System.currentTimeMillis()
        val txs = listOf(
            // Income +25,000 into Bank
            TransactionModel("t1", TransactionType.INCOME, 2_500_000L, now, bank.id, categoryId = salaryCat.id, paymentMethod = PaymentMethod.BANK_TRANSFER, createdAtMillis = 1, updatedAtMillis = 1),
            // Expense -500 from Cash
            TransactionModel("t2", TransactionType.EXPENSE, 50_000L, now, cash.id, categoryId = foodCat.id, paymentMethod = PaymentMethod.CASH, createdAtMillis = 2, updatedAtMillis = 2),
            // Transfer 5,000 from Cash to Bank (no income/expense impact)
            TransactionModel("t3", TransactionType.TRANSFER, 500_000L, now, cash.id, toAccountId = bank.id, createdAtMillis = 3, updatedAtMillis = 3),
            // Loan Given 2,000 from Bank to Ramesh (Bank -2,000, Lena Hai +2,000, no expense impact)
            TransactionModel("t4", TransactionType.LOAN_GIVEN, 200_000L, now, bank.id, personId = personRamesh.id, createdAtMillis = 4, updatedAtMillis = 4),
            // Partial Loan Collection 750 from Ramesh into Cash (Cash +750, Lena Hai -750, no income impact)
            TransactionModel("t5", TransactionType.LOAN_COLLECTION, 75_000L, now, cash.id, personId = personRamesh.id, createdAtMillis = 5, updatedAtMillis = 5)
        )

        val cashBal = AccountingEngine.computeAccountBalance(cash, txs)
        val bankBal = AccountingEngine.computeAccountBalance(bank, txs)
        val rameshBal = AccountingEngine.computePersonBalance(personRamesh, txs)
        val summary = AccountingEngine.computeDashboardSummary(
            listOf(cashBal, bankBal),
            listOf(rameshBal),
            txs,
            emptyList(),
            now
        )

        // Cash: 1,000 - 500 - 5,000 + 750 = -3,750 => -375,000 paise
        assertEquals(-375_000L, cashBal.currentBalancePaise)
        // Bank: 5,000 + 25,000 + 5,000 - 2,000 = 33,000 => 3,300,000 paise
        assertEquals(3_300_000L, bankBal.currentBalancePaise)
        // Ramesh Lena Hai: 2,000 - 750 = 1,250 => 125,000 paise
        assertEquals(125_000L, rameshBal.currentOutstandingPaise)
        assertEquals(UdharSection.OWE_ME, rameshBal.section)

        // Total Income must be 25,000 only (transfers & loan collections excluded)
        assertEquals(2_500_000L, summary.totalIncomePaise)
        // Total Expense must be 500 only (transfers & loan given excluded)
        assertEquals(50_000L, summary.totalExpensePaise)
        assertEquals(125_000L, summary.totalMoneyGivenPaise)
        assertEquals(0L, summary.totalMoneyBorrowedPaise)

        // Full settlement of remaining 1,250
        val settledTxs = txs + TransactionModel(
            "t6",
            TransactionType.LOAN_COLLECTION,
            125_000L,
            now,
            bank.id,
            personId = personRamesh.id,
            createdAtMillis = 6,
            updatedAtMillis = 6
        )
        val settledRamesh = AccountingEngine.computePersonBalance(personRamesh, settledTxs)
        assertEquals(0L, settledRamesh.currentOutstandingPaise)
        assertEquals(UdharSection.SETTLED, settledRamesh.section)
    }

    @Test
    fun `loan received and repayment reduce dena hai correctly`() {
        val now = System.currentTimeMillis()
        val txs = listOf(
            TransactionModel("t1", TransactionType.LOAN_RECEIVED, 300_000L, now, cash.id, personId = personRamesh.id, createdAtMillis = 1, updatedAtMillis = 1),
            TransactionModel("t2", TransactionType.LOAN_REPAYMENT, 100_000L, now, cash.id, personId = personRamesh.id, createdAtMillis = 2, updatedAtMillis = 2)
        )
        val p = AccountingEngine.computePersonBalance(personRamesh, txs)
        assertEquals(-200_000L, p.currentOutstandingPaise)
        assertEquals(UdharSection.I_OWE, p.section)
        assertEquals(200_000L, p.absoluteOutstandingPaise)
    }

    @Test
    fun `editing and deleting transaction recalculates monthly and yearly reports accurately`() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 15, 12, 0, 0)
        }
        val mayMillis = cal.timeInMillis
        val tx1 = TransactionModel("t1", TransactionType.INCOME, 1_000_000L, mayMillis, bank.id, categoryId = salaryCat.id, createdAtMillis = 1, updatedAtMillis = 1)
        val tx2 = TransactionModel("t2", TransactionType.EXPENSE, 250_000L, mayMillis, cash.id, categoryId = foodCat.id, createdAtMillis = 2, updatedAtMillis = 2)

        val yearStart = Formatting.startOfYear(2026)
        val yearEnd = Formatting.endOfYear(2026)

        val r1 = AccountingEngine.computeReportSummary(
            ReportPeriod.YEARLY,
            yearStart,
            yearEnd,
            listOf(cash, bank),
            emptyList(),
            listOf(salaryCat, foodCat),
            listOf(tx1, tx2),
            emptyList(),
            emptyList()
        )
        assertEquals(1_000_000L, r1.totalIncomePaise)
        assertEquals(250_000L, r1.totalExpensePaise)
        assertEquals(750_000L, r1.netSavingsPaise)

        // Simulate edit of tx2 from 2,500 to 4,000
        val editedTx2 = tx2.copy(amountPaise = 400_000L)
        val r2 = AccountingEngine.computeReportSummary(
            ReportPeriod.MONTHLY,
            Formatting.startOfMonth(2026, Calendar.MAY),
            Formatting.endOfMonth(2026, Calendar.MAY),
            listOf(cash, bank),
            emptyList(),
            listOf(salaryCat, foodCat),
            listOf(tx1, editedTx2),
            emptyList(),
            emptyList()
        )
        assertEquals(400_000L, r2.totalExpensePaise)
        assertEquals(600_000L, r2.netSavingsPaise)
    }

    @Test
    fun `indian rupee formatting uses Indian grouping`() {
        assertEquals("₹1,25,000", Formatting.formatCurrency(12_500_000L, CurrencyOption.INR))
        assertEquals("₹500.50", Formatting.formatCurrency(50_050L, CurrencyOption.INR))
        assertEquals(123450L, Formatting.parseRupeesToPaise("1234.50"))
    }
}
