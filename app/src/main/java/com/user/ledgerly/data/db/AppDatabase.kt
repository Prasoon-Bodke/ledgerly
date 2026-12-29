package com.user.ledgerly.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.user.ledgerly.data.dao.AccountDao
import com.user.ledgerly.data.dao.BudgetAlertStateDao
import com.user.ledgerly.data.dao.BudgetDao
import com.user.ledgerly.data.dao.CategoryDao
import com.user.ledgerly.data.dao.MerchantRuleDao
import com.user.ledgerly.data.dao.TransactionDao
import com.user.ledgerly.data.entity.AccountEntity
import com.user.ledgerly.data.entity.BudgetAlertStateEntity
import com.user.ledgerly.data.entity.BudgetEntity
import com.user.ledgerly.data.entity.CategoryEntity
import com.user.ledgerly.data.entity.MerchantRuleEntity
import com.user.ledgerly.data.entity.TransactionEntity
import com.user.ledgerly.data.util.Converters

@Database(
    entities = [
        TransactionEntity::class,
        AccountEntity::class,
        CategoryEntity::class,
        BudgetEntity::class,
        MerchantRuleEntity::class,
        BudgetAlertStateEntity::class
    ],
    version = 4,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun budgetDao(): BudgetDao
    abstract fun merchantRuleDao(): MerchantRuleDao
    abstract fun budgetAlertStateDao(): BudgetAlertStateDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * Adds nullable `source_id` and a unique index on `(source, source_id)`
         * without wiping any existing user data.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN source_id TEXT")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_transactions_source_source_id " +
                        "ON transactions (source, source_id)"
                )
            }
        }

        /**
         * Adds `category_locked_by_user` without wiping any existing user data.
         */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE transactions ADD COLUMN category_locked_by_user INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        /**
         * Creates `budget_alert_state` with unique index on `(month_key, limit_paise, level)`
         * without wiping any existing user data.
         */
        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `budget_alert_state` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `month_key` TEXT NOT NULL,
                        `limit_paise` INTEGER NOT NULL,
                        `level` TEXT NOT NULL,
                        `fired_at` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_budget_alert_state_month_key_limit_paise_level` " +
                        "ON `budget_alert_state` (`month_key`, `limit_paise`, `level`)"
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ledgerly_db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
