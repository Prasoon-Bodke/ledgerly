package com.prasoon.ledgerly.di

import android.content.Context
import com.prasoon.ledgerly.BuildConfig
import com.prasoon.ledgerly.data.db.AppDatabase
import com.prasoon.ledgerly.data.fake.FakeAppLockManager
import com.prasoon.ledgerly.data.fake.FakeBudgetRepository
import com.prasoon.ledgerly.data.fake.FakeCaptureRepository
import com.prasoon.ledgerly.data.fake.FakeCategoryRepository
import com.prasoon.ledgerly.data.fake.FakeSettingsRepository
import com.prasoon.ledgerly.data.fake.FakeTransactionRepository
import com.prasoon.ledgerly.data.repository.BudgetRepositoryImpl
import com.prasoon.ledgerly.data.repository.CategoryRepositoryImpl
import com.prasoon.ledgerly.data.repository.MerchantRuleRepositoryImpl
import com.prasoon.ledgerly.data.repository.RealAppLockManager
import com.prasoon.ledgerly.data.repository.TransactionRepositoryImpl
import com.prasoon.ledgerly.domain.enums.AppLockManager
import com.prasoon.ledgerly.domain.enums.BudgetRepository
import com.prasoon.ledgerly.domain.enums.CaptureRepository
import com.prasoon.ledgerly.domain.enums.CategoryRepository
import com.prasoon.ledgerly.domain.enums.MerchantRuleRepository
import com.prasoon.ledgerly.domain.enums.SettingsRepository
import com.prasoon.ledgerly.domain.enums.TransactionRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RepositorySelectorModule {

    @Provides
    @Singleton
    fun provideTransactionRepository(db: AppDatabase): TransactionRepository {
        return if (BuildConfig.USE_FAKE_REPOSITORIES) {
            FakeTransactionRepository()
        } else {
            TransactionRepositoryImpl(db.transactionDao())
        }
    }

    @Provides
    @Singleton
    fun provideCategoryRepository(db: AppDatabase): CategoryRepository {
        return if (BuildConfig.USE_FAKE_REPOSITORIES) {
            FakeCategoryRepository()
        } else {
            CategoryRepositoryImpl(db.categoryDao())
        }
    }

    @Provides
    @Singleton
    fun provideBudgetRepository(db: AppDatabase): BudgetRepository {
        return if (BuildConfig.USE_FAKE_REPOSITORIES) {
            FakeBudgetRepository(FakeTransactionRepository())
        } else {
            BudgetRepositoryImpl(db.budgetDao())
        }
    }

    @Provides
    @Singleton
    fun provideSettingsRepository(): SettingsRepository {
        return if (BuildConfig.USE_FAKE_REPOSITORIES) {
            FakeSettingsRepository()
        } else {
            // Real settings repository would use DataStore
            // For now, return fake to maintain compatibility
            FakeSettingsRepository()
        }
    }

    @Provides
    @Singleton
    fun provideCaptureRepository(): CaptureRepository {
        return if (BuildConfig.USE_FAKE_REPOSITORIES) {
            FakeCaptureRepository()
        } else {
            // Real capture repository would use actual permission/capture logic
            // For now, return fake to maintain compatibility
            FakeCaptureRepository()
        }
    }

    @Provides
    @Singleton
    fun provideAppLockManager(@ApplicationContext context: Context): AppLockManager {
        return if (BuildConfig.USE_FAKE_REPOSITORIES) {
            FakeAppLockManager()
        } else {
            RealAppLockManager(context)
        }
    }

    @Provides
    @Singleton
    fun provideMerchantRuleRepository(db: AppDatabase): MerchantRuleRepository {
        return MerchantRuleRepositoryImpl(db.merchantRuleDao())
    }
}