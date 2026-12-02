package com.prasoon.ledgerly.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.prasoon.ledgerly.data.dao.AccountDao
import com.prasoon.ledgerly.data.dao.BudgetDao
import com.prasoon.ledgerly.data.dao.CategoryDao
import com.prasoon.ledgerly.data.dao.MerchantRuleDao
import com.prasoon.ledgerly.data.dao.TransactionDao
import com.prasoon.ledgerly.data.entity.AccountEntity
import com.prasoon.ledgerly.data.entity.BudgetEntity
import com.prasoon.ledgerly.data.entity.CategoryEntity
import com.prasoon.ledgerly.data.entity.MerchantRuleEntity
import com.prasoon.ledgerly.data.entity.TransactionEntity
import com.prasoon.ledgerly.data.util.Converters

@Database(
    entities = [
        TransactionEntity::class,
        AccountEntity::class,
        CategoryEntity::class,
        BudgetEntity::class,
        MerchantRuleEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun budgetDao(): BudgetDao
    abstract fun merchantRuleDao(): MerchantRuleDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ledgerly_db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}