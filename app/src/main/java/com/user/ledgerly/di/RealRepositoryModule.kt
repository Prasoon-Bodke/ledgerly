package com.user.ledgerly.di

import com.user.ledgerly.data.db.AppDatabase
import com.user.ledgerly.data.repository.BudgetRepositoryImpl
import com.user.ledgerly.data.repository.CategoryRepositoryImpl
import com.user.ledgerly.data.repository.MerchantRuleRepositoryImpl
import com.user.ledgerly.data.repository.TransactionRepositoryImpl
import com.user.ledgerly.domain.enums.BudgetRepository
import com.user.ledgerly.domain.enums.CategoryRepository
import com.user.ledgerly.domain.enums.MerchantRuleRepository
import com.user.ledgerly.domain.enums.TransactionRepository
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