package com.moneyview.fintech.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getProfile(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: UserProfileEntity)

    @Query("UPDATE user_profile SET bankBalancePaise = :balancePaise WHERE id = 1")
    suspend fun updateBankBalance(balancePaise: Long)
}

@Dao
interface LoanDao {
    @Query("SELECT * FROM active_loans ORDER BY createdEpochMs DESC LIMIT 1")
    fun observeActiveLoan(): Flow<ActiveLoanEntity?>

    @Query("SELECT * FROM active_loans ORDER BY createdEpochMs DESC LIMIT 1")
    suspend fun getActiveLoan(): ActiveLoanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLoan(loan: ActiveLoanEntity)

    @Query("SELECT * FROM emi_installments WHERE loanId = :loanId ORDER BY installmentNumber ASC")
    fun observeInstallments(loanId: String): Flow<List<EmiInstallmentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInstallments(items: List<EmiInstallmentEntity>)

    @Query("UPDATE emi_installments SET paid = 1, paidTxnId = :txnId WHERE id = :installmentId")
    suspend fun markInstallmentPaid(installmentId: String, txnId: String)

    @Query("UPDATE active_loans SET paidInstallments = paidInstallments + 1 WHERE loanId = :loanId")
    suspend fun incrementPaidCount(loanId: String)
}

@Dao
interface UpiTxnDao {
    @Query("SELECT * FROM upi_transactions ORDER BY timestampEpochMs DESC")
    fun observeAll(): Flow<List<UpiTxnEntity>>

    @Query("SELECT * FROM upi_transactions WHERE transactionId = :txnId")
    suspend fun getById(txnId: String): UpiTxnEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(txn: UpiTxnEntity)
}

@Dao
interface GoldHoldingDao {
    @Query("SELECT * FROM gold_holdings WHERE id = 1")
    fun observeHolding(): Flow<GoldHoldingEntity?>

    @Query("SELECT * FROM gold_holdings WHERE id = 1")
    suspend fun getHolding(): GoldHoldingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(holding: GoldHoldingEntity)
}

@Dao
interface FixedDepositDao {
    @Query("SELECT * FROM fixed_deposits ORDER BY bookedEpochMs DESC")
    fun observeAll(): Flow<List<FixedDepositEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(fd: FixedDepositEntity)

    @Query("UPDATE fixed_deposits SET status = :status WHERE fdId = :fdId")
    suspend fun updateStatus(fdId: String, status: String)
}
