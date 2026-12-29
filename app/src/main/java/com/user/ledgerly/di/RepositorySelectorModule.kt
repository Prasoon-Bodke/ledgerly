package com.user.ledgerly.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.user.ledgerly.BuildConfig
import com.user.ledgerly.capture.RealCaptureRepository
import com.user.ledgerly.data.dao.CategoryDao
import com.user.ledgerly.data.dao.ReviewItemDao
import com.user.ledgerly.data.db.AppDatabase
import com.user.ledgerly.data.fake.FakeAppLockManager
import com.user.ledgerly.data.fake.FakeBudgetRepository
import com.user.ledgerly.data.fake.FakeCaptureRepository
import com.user.ledgerly.data.fake.FakeCategoryRepository
import com.user.ledgerly.data.fake.FakeEmailAccountRepository
import com.user.ledgerly.data.fake.FakeReviewQueueRepository
import com.user.ledgerly.data.fake.FakeSettingsRepository
import com.user.ledgerly.data.fake.FakeTransactionRepository
import com.user.ledgerly.data.repository.AccountRepository
import com.user.ledgerly.data.repository.BudgetRepositoryImpl
import com.user.ledgerly.data.repository.CategoryRepositoryImpl
import com.user.ledgerly.data.repository.CsvExportRepository
import com.user.ledgerly.data.repository.CsvImportExportRepository
import com.user.ledgerly.data.repository.DataStoreSettingsRepository
import com.user.ledgerly.data.repository.MerchantRuleRepositoryImpl
import com.user.ledgerly.data.repository.RealAppLockManager
import com.user.ledgerly.data.repository.RoomReviewQueueRepository
import com.user.ledgerly.data.repository.TransactionRepositoryImpl
import com.user.ledgerly.domain.enums.AppLockManager
import com.user.ledgerly.domain.enums.BudgetRepository
import com.user.ledgerly.domain.enums.CaptureRepository
import com.user.ledgerly.domain.enums.CategoryRepository
import com.user.ledgerly.domain.enums.MerchantRuleRepository
import com.user.ledgerly.domain.enums.ReviewQueueRepository
import com.user.ledgerly.domain.enums.SettingsRepository
import com.user.ledgerly.domain.enums.TransactionRepository
import com.user.ledgerly.imap.DataStoreEmailAllowlistRepository
import com.user.ledgerly.imap.EmailAccountRepository
import com.user.ledgerly.imap.EmailAllowlistRepository
import com.user.ledgerly.imap.EmailCredentialStore
import com.user.ledgerly.imap.ImapManager
import com.user.ledgerly.imap.RealEmailAccountRepository
import com.user.ledgerly.parser.ParserManager
import com.user.ledgerly.worker.AndroidBudgetAlertNotifier
import com.user.ledgerly.worker.BudgetAlertNotifier
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private val Context.csvMappingPrefs: DataStore<Preferences> by
    preferencesDataStore(name = "csv_mapping_prefs")

/**
 * The single place that binds domain interfaces to implementations.
 * Real Room / DataStore implementations are always used unless
 * `BuildConfig.USE_FAKE_REPOSITORIES` is explicitly enabled.
 */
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
    fun provideSettingsRepository(
        real: DataStoreSettingsRepository
    ): SettingsRepository {
        return if (BuildConfig.USE_FAKE_REPOSITORIES) {
            FakeSettingsRepository()
        } else {
            real
        }
    }

    @Provides
    @Singleton
    fun provideCaptureRepository(
        @ApplicationContext context: Context,
        parserManager: ParserManager,
        transactionRepository: TransactionRepositoryImpl,
        imapManager: ImapManager
    ): CaptureRepository {
        return if (BuildConfig.USE_FAKE_REPOSITORIES) {
            FakeCaptureRepository()
        } else {
            RealCaptureRepository(context, parserManager, transactionRepository, imapManager)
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
    fun provideMerchantRuleRepository(db: AppDatabase): MerchantRuleRepository =
        MerchantRuleRepositoryImpl(db.merchantRuleDao())

    @Provides
    @Singleton
    fun provideTransactionDao(db: AppDatabase): com.user.ledgerly.data.dao.TransactionDao =
        db.transactionDao()

    @Provides
    @Singleton
    fun provideBudgetDao(db: AppDatabase): com.user.ledgerly.data.dao.BudgetDao =
        db.budgetDao()

    @Provides
    @Singleton
    fun provideBudgetAlertStateDao(db: AppDatabase): com.user.ledgerly.data.dao.BudgetAlertStateDao =
        db.budgetAlertStateDao()

    @Provides
    @Singleton
    fun provideReviewItemDao(db: AppDatabase): ReviewItemDao =
        db.reviewItemDao()

    @Provides
    @Singleton
    fun provideBudgetAlertNotifier(
        @ApplicationContext context: Context
    ): BudgetAlertNotifier = AndroidBudgetAlertNotifier(context)

    @Provides
    @Singleton
    fun provideMerchantRuleDao(db: AppDatabase): com.user.ledgerly.data.dao.MerchantRuleDao =
        db.merchantRuleDao()

    @Provides
    @Singleton
    fun provideCategoryDao(db: AppDatabase): CategoryDao = db.categoryDao()

    @Provides
    @Singleton
    fun provideAccountRepository(db: AppDatabase): AccountRepository =
        AccountRepository(db.accountDao())

    @Provides
    @Singleton
    fun provideCsvImportExportRepository(
        db: AppDatabase,
        @ApplicationContext context: Context
    ): CsvImportExportRepository = CsvImportExportRepository(db.transactionDao(), context)

    @Provides
    @Singleton
    fun provideCsvExportRepository(db: AppDatabase): CsvExportRepository =
        CsvExportRepository(db.transactionDao())

    @Provides
    @Singleton
    fun provideCsvMappingDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.csvMappingPrefs

    @Provides
    @Singleton
    fun provideEmailAllowlistRepository(
        real: DataStoreEmailAllowlistRepository
    ): EmailAllowlistRepository = real

    @Provides
    @Singleton
    fun provideEmailAccountRepository(
        imapManager: ImapManager,
        credentialStore: EmailCredentialStore,
        @ApplicationContext context: Context
    ): EmailAccountRepository {
        return if (BuildConfig.USE_FAKE_REPOSITORIES) {
            FakeEmailAccountRepository()
        } else {
            RealEmailAccountRepository(imapManager, credentialStore, context)
        }
    }

    @Provides
    @Singleton
    fun provideReviewQueueRepository(
        roomRepo: RoomReviewQueueRepository
    ): ReviewQueueRepository {
        return if (BuildConfig.USE_FAKE_REPOSITORIES) {
            FakeReviewQueueRepository()
        } else {
            roomRepo
        }
    }
}
