package com.moneyview.fintech.data.network

import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

data class PanVerifyRequestDto(
    val fullName: String,
    val pan: String,
    val monthlyIncomeInr: Long,
    val existingEmisInr: Long,
    val employmentType: String
)

data class PanVerifyResponseDto(
    val status: String?,
    val maskedPan: String?,
    val creditScore: Int?,
    val eligible: Boolean?,
    val tierLabel: String?,
    val lenderPartner: String?,
    val maxLoanInr: Long?,
    val bankBalancePaise: Long?,
    val error: String?
)

data class LoanDisburseRequestDto(
    val principalInr: Long,
    val tenureMonths: Int,
    val annualRatePercent: String,
    val processingFeePercent: String,
    val lenderPartner: String
)

data class LoanDisburseResponseDto(
    val loanId: String?,
    val lenderPartner: String?,
    val principalPaise: Long?,
    val netDisbursedPaise: Long?,
    val monthlyEmiPaise: Long?,
    val effectiveAprPercent: String?,
    val bankBalancePaise: Long?,
    val error: String?
)

data class EwaWithdrawRequestDto(
    val amountPaise: Long,
    val maxLimitPaise: Long
)

data class EwaWithdrawResponseDto(
    val status: String?,
    val ewaUsedPaise: Long?,
    val bankBalancePaise: Long?,
    val error: String?
)

data class AddMoneyRequestDto(
    val amountPaise: Long
)

data class AddMoneyResponseDto(
    val status: String?,
    val creditedPaise: Long?,
    val bankBalancePaise: Long?,
    val error: String?
)

data class UpiPayRequestDto(
    val payeeVpa: String,
    val payeeName: String,
    val amountPaise: Long,
    val note: String,
    val mpin: String,
    val idempotencyKey: String
)

data class UpiTxnResponseDto(
    val transactionId: String?,
    val idempotencyKey: String?,
    val rrn: String?,
    val state: String?,
    val responseCode: String?,
    val message: String?,
    val timestampEpochMs: Long?,
    val bankBalancePaise: Long?,
    val idempotencyReplay: Boolean?,
    val error: String?
)

data class UpiStatusRequestDto(
    val transactionId: String
)

data class UpiReceiveRequestDto(
    val amountPaise: Long,
    val senderVpa: String,
    val senderName: String
)

data class GoldBuyRequestDto(
    val amountPaise: Long,
    val livePricePerGram: String
)

data class GoldBuyResponseDto(
    val gramsPurchased: String?,
    val totalGramsTenThousandths: Long?,
    val bankBalancePaise: Long?,
    val error: String?
)

data class GoldSellRequestDto(
    val gramsTenThousandths: Long,
    val sellPricePerGram: String
)

data class GoldSellResponseDto(
    val creditedPaise: Long?,
    val totalGramsTenThousandths: Long?,
    val bankBalancePaise: Long?,
    val error: String?
)

data class FdBookRequestDto(
    val bankName: String,
    val principalPaise: Long,
    val baseRatePercent: String,
    val tenureMonths: Int,
    val seniorCitizen: Boolean
)

data class FdBookResponseDto(
    val fdId: String?,
    val bankName: String?,
    val principalPaise: Long?,
    val effectiveRatePercent: String?,
    val tenureMonths: Int?,
    val maturityPaise: Long?,
    val interestEarnedPaise: Long?,
    val bankBalancePaise: Long?,
    val error: String?
)

data class FdWithdrawRequestDto(
    val payoutPaise: Long
)

data class FdWithdrawResponseDto(
    val creditedPaise: Long?,
    val bankBalancePaise: Long?,
    val error: String?
)

/**
 * Type-safe Retrofit 2 REST client communicating with MoneyviewBackendServer over OkHttp.
 */
interface MoneyviewApiService {

    @POST("/v1/kyc/verify-pan")
    suspend fun verifyPan(@Body request: PanVerifyRequestDto): Response<PanVerifyResponseDto>

    @POST("/v1/loans/disburse")
    suspend fun disburseLoan(@Body request: LoanDisburseRequestDto): Response<LoanDisburseResponseDto>

    @POST("/v1/ewa/withdraw")
    suspend fun withdrawEwa(@Body request: EwaWithdrawRequestDto): Response<EwaWithdrawResponseDto>

    @POST("/v1/account/add-money")
    suspend fun addMoney(@Body request: AddMoneyRequestDto): Response<AddMoneyResponseDto>

    @POST("/v1/upi/pay")
    suspend fun payUpi(
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body request: UpiPayRequestDto
    ): Response<UpiTxnResponseDto>

    @POST("/v1/upi/status")
    suspend fun checkUpiStatus(@Body request: UpiStatusRequestDto): Response<UpiTxnResponseDto>

    @POST("/v1/upi/receive")
    suspend fun receiveUpi(@Body request: UpiReceiveRequestDto): Response<UpiTxnResponseDto>

    @POST("/v1/wealth/gold/buy")
    suspend fun buyGold(@Body request: GoldBuyRequestDto): Response<GoldBuyResponseDto>

    @POST("/v1/wealth/gold/sell")
    suspend fun sellGold(@Body request: GoldSellRequestDto): Response<GoldSellResponseDto>

    @POST("/v1/wealth/fd/book")
    suspend fun bookFd(@Body request: FdBookRequestDto): Response<FdBookResponseDto>

    @POST("/v1/wealth/fd/withdraw")
    suspend fun withdrawFd(@Body request: FdWithdrawRequestDto): Response<FdWithdrawResponseDto>

    companion object {
        fun create(baseUrl: String, okHttpClient: OkHttpClient): MoneyviewApiService {
            return Retrofit.Builder()
                .baseUrl(if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/")
                .client(okHttpClient)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(MoneyviewApiService::class.java)
        }
    }
}
