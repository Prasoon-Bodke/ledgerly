package com.prasoon.ledgerly.di

import com.prasoon.ledgerly.data.db.AppDatabase
import com.prasoon.ledgerly.data.repository.BudgetRepositoryImpl
import com.prasoon.ledgerly.data.repository.CategoryRepositoryImpl
import com.prasoon.ledgerly.data.repository.MerchantRuleRepositoryImpl
import com.prasoon.ledgerly.data.repository.TransactionRepositoryImpl
import com.prasoon.ledgerly.domain.enums.BudgetRepository
import com.prasoon.ledgerly.domain.enums.CategoryRepository
import com.prasoon.ledgerly.domain.enums.MerchantRuleRepository
import com.prasoon.ledgerly.domain.enums.TransactionRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RealRepositoryModule {

    @Provides
    @Singleton
    fun provideTransactionRepository(db: AppDatabase): TransactionRepository {
        return TransactionRepositoryImpl(db.transactionDao())
    }

    @Provides
    @Singleton
    fun provideCategoryRepository(db: AppDatabase): CategoryRepository {
        return CategoryRepositoryImpl(db.categoryDao())
    }

    @Provides
    @Singleton
    fun provideBudgetRepository(db: AppDatabase): BudgetRepository {
        return BudgetRepositoryImpl(db.budgetDao())
    }

    @Provides
    @Singleton
    fun provideMerchantRuleRepository(db: AppDatabase): MerchantRuleRepository {
        return MerchantRuleRepositoryImpl(db.merchantRuleDao())
    }
}