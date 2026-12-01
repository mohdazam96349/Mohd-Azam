package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.domain.model.AccountType
import com.example.domain.model.CategoryKind

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        PersonEntity::class,
        TransactionEntity::class,
        AttachmentEntity::class,
        SavingsGoalEntity::class,
        SavingsContributionEntity::class,
        ReminderEntity::class,
        BackupHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class HisabDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun personDao(): PersonDao
    abstract fun transactionDao(): TransactionDao
    abstract fun attachmentDao(): AttachmentDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun reminderDao(): ReminderDao
    abstract fun backupHistoryDao(): BackupHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: HisabDatabase? = null

        fun getInstance(context: Context): HisabDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    HisabDatabase::class.java,
                    "my_personal_hisab.db"
                ).build()
                INSTANCE = instance
                instance
            }
        }

        fun defaultAccounts(now: Long = System.currentTimeMillis()): List<AccountEntity> = listOf(
            AccountEntity(
                id = "acc_cash_hand",
                name = "Cash in Hand",
                type = AccountType.CASH.name,
                openingBalancePaise = 0L,
                notes = "",
                createdAtMillis = now
            ),
            AccountEntity(
                id = "acc_primary_bank",
                name = "Savings Bank",
                type = AccountType.SAVINGS_BANK.name,
                openingBalancePaise = 0L,
                notes = "",
                createdAtMillis = now + 1
            ),
            AccountEntity(
                id = "acc_upi_wallet",
                name = "UPI Account",
                type = AccountType.UPI.name,
                openingBalancePaise = 0L,
                notes = "",
                createdAtMillis = now + 2
            )
        )

        fun defaultCategories(): List<CategoryEntity> = listOf(
            // Income Categories (7)
            CategoryEntity("inc_salary", "Salary", "वेतन", CategoryKind.INCOME.name, "work", 0xFF0D9464, false, 1),
            CategoryEntity("inc_business", "Business Income", "व्यापार आय", CategoryKind.INCOME.name, "store", 0xFF0E5341, false, 2),
            CategoryEntity("inc_freelancing", "Freelancing", "फ्रीलांसिंग", CategoryKind.INCOME.name, "laptop", 0xFF1D6CE0, false, 3),
            CategoryEntity("inc_commission", "Commission", "कमीशन", CategoryKind.INCOME.name, "percent", 0xFF7C3AED, false, 4),
            CategoryEntity("inc_interest", "Interest", "ब्याज", CategoryKind.INCOME.name, "trending_up", 0xFF0891B2, false, 5),
            CategoryEntity("inc_rent", "Rent Received", "किराया प्राप्त", CategoryKind.INCOME.name, "home", 0xFFD97706, false, 6),
            CategoryEntity("inc_other", "Other Income", "अन्य आय", CategoryKind.INCOME.name, "payments", 0xFF65A30D, false, 7),

            // Expense Categories (14)
            CategoryEntity("exp_food", "Food", "भोजन", CategoryKind.EXPENSE.name, "restaurant", 0xFFD9383A, false, 10),
            CategoryEntity("exp_shopping", "Shopping", "खरीदारी", CategoryKind.EXPENSE.name, "shopping_bag", 0xFFDB2777, false, 11),
            CategoryEntity("exp_petrol", "Petrol", "पेट्रोल", CategoryKind.EXPENSE.name, "local_gas_station", 0xFFEA580C, false, 12),
            CategoryEntity("exp_travel", "Travel", "यात्रा", CategoryKind.EXPENSE.name, "directions_car", 0xFF1D6CE0, false, 13),
            CategoryEntity("exp_electricity", "Electricity", "बिजली बिल", CategoryKind.EXPENSE.name, "bolt", 0xFFD97706, false, 14),
            CategoryEntity("exp_mobile", "Mobile Recharge", "मोबाइल रिचार्ज", CategoryKind.EXPENSE.name, "smartphone", 0xFF0891B2, false, 15),
            CategoryEntity("exp_internet", "Internet", "इंटरनेट", CategoryKind.EXPENSE.name, "wifi", 0xFF4F46E5, false, 16),
            CategoryEntity("exp_medical", "Medical", "चिकित्सा", CategoryKind.EXPENSE.name, "medical_services", 0xFFDC2626, false, 17),
            CategoryEntity("exp_education", "Education", "शिक्षा", CategoryKind.EXPENSE.name, "school", 0xFF7C3AED, false, 18),
            CategoryEntity("exp_rent", "Rent", "किराया", CategoryKind.EXPENSE.name, "apartment", 0xFF0E5341, false, 19),
            CategoryEntity("exp_entertainment", "Entertainment", "मनोरंजन", CategoryKind.EXPENSE.name, "movie", 0xFF9333EA, false, 20),
            CategoryEntity("exp_family", "Family Expenses", "पारिवारिक खर्च", CategoryKind.EXPENSE.name, "family_restroom", 0xFF0D9464, false, 21),
            CategoryEntity("exp_personal", "Personal Expenses", "व्यक्तिगत खर्च", CategoryKind.EXPENSE.name, "person", 0xFF2563EB, false, 22),
            CategoryEntity("exp_other", "Other Expenses", "अन्य खर्च", CategoryKind.EXPENSE.name, "category", 0xFF64748B, false, 23)
        )
    }
}
