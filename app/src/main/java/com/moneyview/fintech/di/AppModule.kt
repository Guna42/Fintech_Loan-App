package com.moneyview.fintech.di

import android.content.Context
import androidx.room.Room
import com.moneyview.fintech.auth.FirebasePhoneAuthManager
import com.moneyview.fintech.auth.TwoFactorOtpService
import com.moneyview.fintech.data.analytics.FintechAnalyticsTracker
import com.moneyview.fintech.data.backend.MoneyviewBackendServer
import com.moneyview.fintech.data.local.AppDatabase
import com.moneyview.fintech.data.local.FixedDepositDao
import com.moneyview.fintech.data.local.GoldHoldingDao
import com.moneyview.fintech.data.local.LoanDao
import com.moneyview.fintech.data.local.UpiTxnDao
import com.moneyview.fintech.data.local.UserProfileDao
import com.moneyview.fintech.data.network.ApiTrafficLogger
import com.moneyview.fintech.data.network.FintechHttpClientFactory
import com.moneyview.fintech.data.network.NetworkSimulationController
import com.moneyview.fintech.data.repository.LendingRepository
import com.moneyview.fintech.data.repository.UpiRepository
import com.moneyview.fintech.data.repository.WealthRepository
import com.moneyview.fintech.security.SecurePrefsStorage
import com.moneyview.fintech.upisdk.UpiSdkClient
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "moneyview_fintech.db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideUserProfileDao(db: AppDatabase): UserProfileDao = db.userProfileDao()

    @Provides
    fun provideLoanDao(db: AppDatabase): LoanDao = db.loanDao()

    @Provides
    fun provideUpiTxnDao(db: AppDatabase): UpiTxnDao = db.upiTxnDao()

    @Provides
    fun provideGoldHoldingDao(db: AppDatabase): GoldHoldingDao = db.goldHoldingDao()

    @Provides
    fun provideFixedDepositDao(db: AppDatabase): FixedDepositDao = db.fixedDepositDao()

    @Provides
    @Singleton
    fun provideSecurePrefs(@ApplicationContext context: Context): SecurePrefsStorage =
        SecurePrefsStorage(context)

    @Provides
    @Singleton
    fun provideNetworkController(): NetworkSimulationController = NetworkSimulationController()

    @Provides
    @Singleton
    fun provideApiTrafficLogger(): ApiTrafficLogger = ApiTrafficLogger()

    @Provides
    @Singleton
    fun provideOkHttpClient(
        controller: NetworkSimulationController,
        trafficLogger: ApiTrafficLogger
    ): OkHttpClient = FintechHttpClientFactory.create(controller, trafficLogger)

    @Provides
    @Singleton
    fun provideFirebasePhoneAuthManager(): FirebasePhoneAuthManager = FirebasePhoneAuthManager()

    @Provides
    @Singleton
    fun provideTwoFactorOtpService(trafficLogger: ApiTrafficLogger): TwoFactorOtpService =
        TwoFactorOtpService(trafficLogger)

    @Provides
    @Singleton
    fun provideAnalyticsTracker(): FintechAnalyticsTracker = FintechAnalyticsTracker()

    @Provides
    @Singleton
    fun provideUpiSdkClient(): UpiSdkClient = UpiSdkClient()

    @Provides
    @Singleton
    fun provideBackendServer(upiSdkClient: UpiSdkClient): MoneyviewBackendServer =
        MoneyviewBackendServer(upiSdkClient).apply { start() }

    @Provides
    @Singleton
    fun provideUpiRepository(
        sdk: UpiSdkClient,
        dao: UpiTxnDao,
        profileDao: UserProfileDao,
        backendServer: MoneyviewBackendServer,
        okHttpClient: OkHttpClient,
        networkController: NetworkSimulationController,
        analytics: FintechAnalyticsTracker
    ): UpiRepository = UpiRepository(
        sdk,
        dao,
        profileDao,
        backendServer,
        okHttpClient,
        networkController,
        analytics
    )

    @Provides
    @Singleton
    fun provideLendingRepository(
        profileDao: UserProfileDao,
        loanDao: LoanDao,
        goldHoldingDao: GoldHoldingDao,
        securePrefs: SecurePrefsStorage,
        backendServer: MoneyviewBackendServer,
        okHttpClient: OkHttpClient,
        analytics: FintechAnalyticsTracker
    ): LendingRepository = LendingRepository(
        profileDao,
        loanDao,
        goldHoldingDao,
        securePrefs,
        backendServer,
        okHttpClient,
        analytics
    )

    @Provides
    @Singleton
    fun provideWealthRepository(
        goldHoldingDao: GoldHoldingDao,
        fixedDepositDao: FixedDepositDao,
        profileDao: UserProfileDao,
        backendServer: MoneyviewBackendServer,
        okHttpClient: OkHttpClient,
        analytics: FintechAnalyticsTracker
    ): WealthRepository = WealthRepository(
        goldHoldingDao,
        fixedDepositDao,
        profileDao,
        backendServer,
        okHttpClient,
        analytics
    )
}
