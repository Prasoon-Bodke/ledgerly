package com.prasoon.ledgerly.di

import com.prasoon.ledgerly.data.fake.FakeAppLockManager
import com.prasoon.ledgerly.data.fake.FakeBudgetRepository
import com.prasoon.ledgerly.data.fake.FakeCaptureRepository
import com.prasoon.ledgerly.data.fake.FakeCategoryRepository
import com.prasoon.ledgerly.data.fake.FakeSettingsRepository
import com.prasoon.ledgerly.data.fake.FakeTransactionRepository
import com.prasoon.ledgerly.domain.enums.AppLockManager
import com.prasoon.ledgerly.domain.enums.BudgetRepository
import com.prasoon.ledgerly.domain.enums.CaptureRepository
import com.prasoon.ledgerly.domain.enums.CategoryRepository
import com.prasoon.ledgerly.domain.enums.SettingsRepository
import com.prasoon.ledgerly.domain.enums.TransactionRepository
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