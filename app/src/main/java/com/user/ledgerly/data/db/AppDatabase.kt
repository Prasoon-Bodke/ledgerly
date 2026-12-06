package com.user.ledgerly.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.user.ledgerly.data.dao.AccountDao
import com.user.ledgerly.data.dao.BudgetDao
import com.user.ledgerly.data.dao.CategoryDao
import com.user.ledgerly.data.dao.MerchantRuleDao
import com.user.ledgerly.data.dao.TransactionDao
import com.user.ledgerly.data.entity.AccountEntity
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