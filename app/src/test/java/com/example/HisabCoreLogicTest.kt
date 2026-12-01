package com.example

import com.example.data.backup.BackupAccount
import com.example.data.backup.BackupCategory
import com.example.data.backup.BackupPerson
import com.example.data.backup.BackupSavingsGoal
import com.example.data.backup.BackupSnapshot
import com.example.data.backup.BackupTransaction
import com.example.data.export.ExcelExportGenerator
import com.example.data.security.CryptoManager
import com.example.domain.model.AccountModel
import com.example.domain.model.AccountType
import com.example.domain.model.AccountingEngine
import com.example.domain.model.AppLanguage
import com.example.domain.model.CategoryKind
import com.example.domain.model.CategoryModel
import com.example.domain.model.CurrencyOption
import com.example.domain.model.DateFormatPattern
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PersonModel
import com.example.domain.model.ReportPeriod
import com.example.domain.model.SavingsGoalModel
import com.example.domain.model.TransactionDetails
import com.example.domain.model.TransactionModel
import com.example.domain.model.TransactionType
import com.example.localization.stringsFor
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class HisabCoreLogicTest {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun `encrypted backup snapshot round trip succeeds with valid passphrase and fails with wrong one`() {
        val now = 1_780_000_000_000L
        val snapshot = BackupSnapshot(
            createdAtMillis = now,
            includedAttachments = true,
            accounts = listOf(
                BackupAccount("acc1", "Cash in Hand", AccountType.CASH.name, 50_000L, "", false, now)
            ),
            categories = listOf(
                BackupCategory("inc_salary", "Salary", "वेतन", CategoryKind.INCOME.name, "work", 0xFF0D9464, false, 1)
            ),
            persons = listOf(
                BackupPerson("p1", "Amit", "9876543210", "Jaipur", 0L, null, false, "", now, now)
            ),
            transactions = listOf(
                BackupTransaction(
                    "tx1", TransactionType.INCOME.name, 1_500_000L, now, "acc1",
                    null, "inc_salary", null, "Company", PaymentMethod.BANK_TRANSFER.name,
                    "May Salary", "", now, now
                )
            ),
            savingsGoals = listOf(
                BackupSavingsGoal("g1", "Bike", 10_000_000L, 2_000_000L, null, "", 0xFF0E5341, now, now)
            )
        )

        val plain = json.encodeToString(BackupSnapshot.serializer(), snapshot)
        val encrypted = CryptoManager.encryptBackup(plain, "HisabSecret#2026")
        assertTrue(encrypted.contains("MY_PERSONAL_HISAB_ENC_V1"))
        assertFalse(encrypted.contains("May Salary"))

        val decryptedJson = CryptoManager.decryptBackup(encrypted, "HisabSecret#2026")
        val restored = json.decodeFromString(BackupSnapshot.serializer(), decryptedJson)
        assertEquals(1, restored.transactions.size)
        assertEquals("May Salary", restored.transactions.first().description)
        assertEquals("Bike", restored.savingsGoals.first().name)

        var wrongFailed = false
        try {
            CryptoManager.decryptBackup(encrypted, "WrongPass")
        } catch (_: Exception) {
            wrongFailed = true
        }
        assertTrue(wrongFailed)
    }

    @Test
    fun `excel export builds valid multi-sheet xlsx workbook`() {
        val now = 1_780_000_000_000L
        val acc = AccountModel("acc1", "SBI", AccountType.SAVINGS_BANK, 100_000L, "", false, now)
        val cat = CategoryModel("inc_sal", "Salary", "वेतन", CategoryKind.INCOME, "work", 0xFF0D9464, false, 1)
        val person = PersonModel("p1", "Ravi", "9988776655", "", 0L, null, false, "", now, now)
        val tx = TransactionModel(
            id = "tx1",
            type = TransactionType.INCOME,
            amountPaise = 2_500_000L,
            dateMillis = now,
            accountId = acc.id,
            categoryId = cat.id,
            description = "Salary Credit",
            createdAtMillis = now,
            updatedAtMillis = now
        )
        val details = listOf(
            TransactionDetails(tx, acc.name, acc.type, category = cat)
        )
        val goals = listOf(
            SavingsGoalModel("g1", "Home", 50_000_000L, 10_000_000L, null, "", 0xFF0E5341, now, now)
        )

        val report = AccountingEngine.computeReportSummary(
            period = ReportPeriod.MONTHLY,
            startMillis = now - 86_400_000L,
            endMillis = now + 86_400_000L,
            accounts = listOf(acc),
            persons = listOf(person),
            categories = listOf(cat),
            allTransactions = listOf(tx),
            allDetails = details,
            savingsGoals = goals
        )

        val out = ByteArrayOutputStream()
        ExcelExportGenerator.writeFinancialReportXlsx(
            outputStream = out,
            report = report,
            currency = CurrencyOption.INR,
            dateFormat = DateFormatPattern.DD_MM_YYYY,
            language = AppLanguage.ENGLISH
        )
        val bytes = out.toByteArray()
        assertTrue(bytes.size > 500)

        val entries = mutableSetOf<String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                entries.add(e.name)
                e = zis.nextEntry
            }
        }
        assertTrue("[Content_Types].xml" in entries)
        assertTrue("xl/workbook.xml" in entries)
        assertTrue("xl/styles.xml" in entries)
        assertTrue("xl/worksheets/sheet1.xml" in entries)
        assertTrue("xl/worksheets/sheet2.xml" in entries)
        assertTrue("xl/worksheets/sheet5.xml" in entries)
    }

    @Test
    fun `hindi and english switching and pin hashing behave accurately`() {
        val en = stringsFor(AppLanguage.ENGLISH)
        val hi = stringsFor(AppLanguage.HINDI)
        assertEquals("My Personal Hisab", en.appName)
        assertEquals("माई पर्सनल हिसाब", hi.appName)
        assertEquals("Udhar Khata", en.udharKhata)
        assertEquals("उधार खाता", hi.udharKhata)

        val salt = CryptoManager.generateSaltBase64()
        val hash = CryptoManager.hashSecret("2580", salt)
        assertTrue(CryptoManager.verifySecret("2580", hash, salt))
        assertFalse(CryptoManager.verifySecret("1234", hash, salt))
    }

    @Test
    fun `duplicate signature detects identical same-day entries`() {
        val day = 1_780_000_000_000L
        val sig1 = AccountingEngine.computeDuplicateSignature(
            TransactionType.EXPENSE, 45_000L, day, "acc1", null, null, "exp_food", "Lunch"
        )
        val sig2 = AccountingEngine.computeDuplicateSignature(
            TransactionType.EXPENSE, 45_000L, day + 3_600_000L, "acc1", null, null, "exp_food", " lunch "
        )
        assertEquals(sig1, sig2)
    }
}
