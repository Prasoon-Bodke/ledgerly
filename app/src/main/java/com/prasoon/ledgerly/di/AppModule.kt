package com.prasoon.ledgerly.di

import android.content.Context
import androidx.room.Room
import com.prasoon.ledgerly.data.db.AppDatabase
import com.prasoon.ledgerly.parser.*
import com.prasoon.ledgerly.categorizer.CategorizerEngine
import com.prasoon.ledgerly.categorizer.DefaultCategorizerEngine
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "ledgerly_db"
        ).fallbackToDestructiveMigration().build()
    }
}

@Module
@InstallIn(SingletonComponent::class)
object ParserModule {
    @Provides
    @Singleton
    fun provideHdfcParser(): HdfcParser = HdfcParser()

    @Provides
    @Singleton
    fun provideIciciParser(): IciciParser = IciciParser()

    @Provides
    @Singleton
    fun provideSbiParser(): SbiParser = SbiParser()

    @Provides
    @Singleton
    fun provideAxisParser(): AxisParser = AxisParser()

    @Provides
    @Singleton
    fun provideKotakParser(): KotakParser = KotakParser()

    @Provides
    @Singleton
    fun provideGooglePayParser(): GooglePayParser = GooglePayParser()

    @Provides
    @Singleton
    fun providePhonePeParser(): PhonePeParser = PhonePeParser()

    @Provides
    @Singleton
    fun providePaytmParser(): PaytmParser = PaytmParser()

    @Provides
    @Singleton
    fun provideGenericParser(): GenericUpiParser = GenericUpiParser()

    @Provides
    @Singleton
    fun provideParserManager(
        hdfc: HdfcParser,
        icici: IciciParser,
        sbi: SbiParser,
        axis: AxisParser,
        kotak: KotakParser,
        googlePay: GooglePayParser,
        phonePe: PhonePeParser,
        paytm: PaytmParser,
        generic: GenericUpiParser
    ): ParserManager = ParserManager(hdfc, icici, sbi, axis, kotak, googlePay, phonePe, paytm, generic)
}

@Module
@InstallIn(SingletonComponent::class)
object CategorizerModule {
    @Provides
    @Singleton
    fun provideCategorizerEngine(): CategorizerEngine = DefaultCategorizerEngine()
}

@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {
    @Provides
    @Singleton
    fun provideTransactionRepository(db: AppDatabase): com.prasoon.ledgerly.data.repository.TransactionRepository {
        return com.prasoon.ledgerly.data.repository.TransactionRepository(db.transactionDao())
    }

    @Provides
    @Singleton
    fun provideAccountRepository(db: AppDatabase): com.prasoon.ledgerly.data.repository.AccountRepository {
        return com.prasoon.ledgerly.data.repository.AccountRepository(db.accountDao())
    }

    @Provides
    @Singleton
    fun provideCategoryRepository(db: AppDatabase): com.prasoon.ledgerly.data.repository.CategoryRepository {
        return com.prasoon.ledgerly.data.repository.CategoryRepository(db.categoryDao())
    }

    @Provides
    @Singleton
    fun provideCsvImportExportRepository(
        db: AppDatabase,
        @ApplicationContext context: Context
    ): com.prasoon.ledgerly.data.repository.CsvImportExportRepository {
        return com.prasoon.ledgerly.data.repository.CsvImportExportRepository(db.transactionDao(), context)
    }

    @Provides
    @Singleton
    fun provideCsvExportRepository(db: AppDatabase): com.prasoon.ledgerly.data.repository.CsvExportRepository {
        return com.prasoon.ledgerly.data.repository.CsvExportRepository(db.transactionDao())
    }
}