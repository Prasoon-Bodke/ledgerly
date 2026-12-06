package com.user.ledgerly.di

import com.user.ledgerly.BuildConfig
import com.user.ledgerly.capture.BankSmsParser
import com.user.ledgerly.capture.SmsParserManager
import com.user.ledgerly.capture.GenericUpiParser
import com.user.ledgerly.capture.HdfcParser
import com.user.ledgerly.capture.IciciParser
import com.user.ledgerly.capture.KotakParser
import com.user.ledgerly.capture.SbiParser
import com.user.ledgerly.capture.AxisParser
import com.user.ledgerly.capture.RealCaptureRepository
import com.user.ledgerly.data.fake.FakeCaptureRepository
import com.user.ledgerly.domain.enums.CaptureRepository
import com.user.ledgerly.domain.usecase.ScanInboxUseCase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object CaptureModule {

    @Provides
    @Singleton
    fun provideHdfcParser(): BankSmsParser = HdfcParser()

    @Provides
    @Singleton
    fun provideIciciParser(): BankSmsParser = IciciParser()

    @Provides
    @Singleton
    fun provideSbiParser(): BankSmsParser = SbiParser()

    @Provides
    @Singleton
    fun provideAxisParser(): BankSmsParser = AxisParser()

    @Provides
    @Singleton
    fun provideKotakParser(): BankSmsParser = KotakParser()

    @Provides
    @Singleton
    fun provideGenericParser(): BankSmsParser = GenericUpiParser()

    @Provides
    @Singleton
    fun provideSmsParserManager(
        hdfc: HdfcParser,
        icici: IciciParser,
        sbi: SbiParser,
        axis: AxisParser,
        kotak: KotakParser,
        generic: GenericUpiParser
    ): SmsParserManager = SmsParserManager(listOf(hdfc, icici, sbi, axis, kotak, generic))

    @Provides
    @Singleton
    fun provideCaptureRepository(
        parserManager: SmsParserManager,
        transactionRepository: com.user.ledgerly.data.repository.TransactionRepositoryImpl,
        context: android.content.Context
    ): CaptureRepository {
        return if (BuildConfig.USE_FAKE_REPOSITORIES) {
            FakeCaptureRepository()
        } else {
            RealCaptureRepository(context, parserManager, transactionRepository)
        }
    }

    @Provides
    @Singleton
    fun provideScanInboxUseCase(captureRepository: CaptureRepository): ScanInboxUseCase {
        return ScanInboxUseCase(captureRepository)
    }
}