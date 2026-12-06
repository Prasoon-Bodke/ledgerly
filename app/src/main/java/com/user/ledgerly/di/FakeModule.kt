package com.user.ledgerly.di

import com.user.ledgerly.data.fake.FakeAppLockManager
import com.user.ledgerly.data.fake.FakeBudgetRepository
import com.user.ledgerly.data.fake.FakeCaptureRepository
import com.user.ledgerly.data.fake.FakeCategoryRepository
import com.user.ledgerly.data.fake.FakeSettingsRepository
import com.user.ledgerly.data.fake.FakeTransactionRepository
import com.user.ledgerly.domain.enums.AppLockManager
import com.user.ledgerly.domain.enums.BudgetRepository
import com.user.ledgerly.domain.enums.CaptureRepository
import com.user.ledgerly.domain.enums.CategoryRepository
import com.user.ledgerly.domain.enums.SettingsRepository
import com.user.ledgerly.domain.enums.TransactionRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object FakeModule {

    @Provides
    @Singleton
    fun provideTransactionRepository(fake: FakeTransactionRepository): TransactionRepository = fake

    @Provides
    @Singleton
    fun provideCategoryRepository(fake: FakeCategoryRepository): CategoryRepository = fake

    @Provides
    @Singleton
    fun provideBudgetRepository(fake: FakeBudgetRepository): BudgetRepository = fake

    @Provides
    @Singleton
    fun provideSettingsRepository(fake: FakeSettingsRepository): SettingsRepository = fake

    @Provides
    @Singleton
    fun provideCaptureRepository(fake: FakeCaptureRepository): CaptureRepository = fake

    @Provides
    @Singleton
    fun provideAppLockManager(fake: FakeAppLockManager): AppLockManager = fake
}