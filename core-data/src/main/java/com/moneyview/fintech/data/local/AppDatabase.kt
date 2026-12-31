package com.moneyview.fintech.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        ActiveLoanEntity::class,
        EmiInstallmentEntity::class,
        UpiTxnEntity::class,
        GoldHoldingEntity::class,
        FixedDepositEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun loanDao(): LoanDao
    abstract fun upiTxnDao(): UpiTxnDao
    abstract fun goldHoldingDao(): GoldHoldingDao
    abstract fun fixedDepositDao(): FixedDepositDao
}
