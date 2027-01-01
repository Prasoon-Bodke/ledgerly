package com.user.ledgerly.di

import android.content.Context
import androidx.room.Room
import com.user.ledgerly.data.db.AppDatabase
import com.user.ledgerly.imap.ImapParser
import com.user.ledgerly.parser.*
import com.user.ledgerly.categorizer.CategorizerEngine
import com.user.ledgerly.categorizer.DefaultCategorizerEngine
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
        )
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4,
                AppDatabase.MIGRATION_4_5,
                AppDatabase.MIGRATION_5_6
            )
            .fallbackToDestructiveMigration()
            .build()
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
    fun provideImapParser(): ImapParser = ImapParser()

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
        generic: GenericUpiParser,
        imap: ImapParser
    ): ParserManager = ParserManager(hdfc, icici, sbi, axis, kotak, googlePay, phonePe, paytm, generic)
}

@Module
@InstallIn(SingletonComponent::class)
object CategorizerModule {
    @Provides
    @Singleton
    fun provideCategorizerEngine(): CategorizerEngine = DefaultCategorizerEngine()
}

