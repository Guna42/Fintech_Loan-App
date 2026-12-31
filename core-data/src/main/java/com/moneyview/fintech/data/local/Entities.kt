package com.moneyview.fintech.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val fullName: String,
    val phone: String,
    val maskedPan: String,
    val creditScore: Int,
    val monthlyIncomeInr: Long,
    val existingEmisInr: Long,
    val employmentType: String,
    val kycVerified: Boolean,
    val ewaWithdrawnPaise: Long = 0L,
    val bankBalancePaise: Long = 25_000_00L
)

@Entity(tableName = "active_loans")
data class ActiveLoanEntity(
    @PrimaryKey val loanId: String,
    val lenderPartner: String,
    val principalPaise: Long,
    val annualRatePercent: String,
    val tenureMonths: Int,
    val emiPaise: Long,
    val paidInstallments: Int,
    val createdEpochMs: Long
)

@Entity(tableName = "emi_installments")
data class EmiInstallmentEntity(
    @PrimaryKey val id: String,
    val loanId: String,
    val installmentNumber: Int,
    val dueDateLabel: String,
    val emiPaise: Long,
    val principalPaise: Long,
    val interestPaise: Long,
    val paid: Boolean,
    val paidTxnId: String? = null
)

@Entity(tableName = "upi_transactions")
data class UpiTxnEntity(
    @PrimaryKey val transactionId: String,
    val idempotencyKey: String,
    val rrn: String?,
    val payeeVpa: String,
    val payeeName: String,
    val amountPaise: Long,
    val note: String,
    val state: String,
    val responseCode: String,
    val statusMessage: String,
    val timestampEpochMs: Long,
    val isCredit: Boolean = false
)

@Entity(tableName = "gold_holdings")
data class GoldHoldingEntity(
    @PrimaryKey val id: Int = 1,
    val totalGramsMilli: Long, // grams * 10000 for exact storage
    val totalInvestedPaise: Long,
    val sipEnabled: Boolean,
    val sipMonthlyPaise: Long
)

@Entity(tableName = "fixed_deposits")
data class FixedDepositEntity(
    @PrimaryKey val fdId: String,
    val bankName: String,
    val principalPaise: Long,
    val effectiveRatePercent: String,
    val tenureMonths: Int,
    val maturityPaise: Long,
    val interestEarnedPaise: Long,
    val bookedEpochMs: Long,
    val status: String = "ACTIVE"
)
