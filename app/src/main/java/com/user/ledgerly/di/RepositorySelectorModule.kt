package com.user.ledgerly.di

import android.content.Context
import com.user.ledgerly.BuildConfig
import com.user.ledgerly.data.db.AppDatabase
import com.user.ledgerly.data.fake.FakeAppLockManager
import com.user.ledgerly.data.fake.FakeBudgetRepository
import com.user.ledgerly.data.fake.FakeCaptureRepository
import com.user.ledgerly.data.fake.FakeCategoryRepository
import com.user.ledgerly.data.fake.FakeSettingsRepository
import com.user.ledgerly.data.fake.FakeTransactionRepository
import com.user.ledgerly.data.repository.BudgetRepositoryImpl
import com.user.ledgerly.data.repository.CategoryRepositoryImpl
import com.user.ledgerly.data.repository.MerchantRuleRepositoryImpl
import com.user.ledgerly.data.repository.RealAppLockManager
import com.user.ledgerly.data.repository.TransactionRepositoryImpl
import com.user.ledgerly.domain.enums.AppLockManager
import com.user.ledgerly.domain.enums.BudgetRepository
import com.user.ledgerly.domain.enums.CaptureRepository
import com.user.ledgerly.domain.enums.CategoryRepository
import com.user.ledgerly.domain.enums.MerchantRuleRepository
import com.user.ledgerly.domain.enums.SettingsRepository
import com.user.ledgerly.domain.enums.TransactionRepository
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