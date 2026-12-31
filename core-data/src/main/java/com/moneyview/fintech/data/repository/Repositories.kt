package com.moneyview.fintech.data.repository

import com.moneyview.fintech.data.analytics.FintechAnalyticsTracker
import com.moneyview.fintech.data.backend.MoneyviewBackendServer
import com.moneyview.fintech.data.local.ActiveLoanEntity
import com.moneyview.fintech.data.local.EmiInstallmentEntity
import com.moneyview.fintech.data.local.FixedDepositDao
import com.moneyview.fintech.data.local.FixedDepositEntity
import com.moneyview.fintech.data.local.GoldHoldingDao
import com.moneyview.fintech.data.local.GoldHoldingEntity
import com.moneyview.fintech.data.local.LoanDao
import com.moneyview.fintech.data.local.UpiTxnDao
import com.moneyview.fintech.data.local.UpiTxnEntity
import com.moneyview.fintech.data.local.UserProfileDao
import com.moneyview.fintech.data.local.UserProfileEntity
import com.moneyview.fintech.data.network.AddMoneyRequestDto
import com.moneyview.fintech.data.network.EwaWithdrawRequestDto
import com.moneyview.fintech.data.network.FdBookRequestDto
import com.moneyview.fintech.data.network.FdWithdrawRequestDto
import com.moneyview.fintech.data.network.GoldBuyRequestDto
import com.moneyview.fintech.data.network.GoldSellRequestDto
import com.moneyview.fintech.data.network.LoanDisburseRequestDto
import com.moneyview.fintech.data.network.MoneyviewApiService
import com.moneyview.fintech.data.network.NetworkSimulationController
import com.moneyview.fintech.data.network.PanVerifyRequestDto
import com.moneyview.fintech.data.network.UpiPayRequestDto
import com.moneyview.fintech.data.network.UpiReceiveRequestDto
import com.moneyview.fintech.data.network.UpiStatusRequestDto
import com.moneyview.fintech.finance.EligibilityEngine
import com.moneyview.fintech.finance.EmiCalculator
import com.moneyview.fintech.finance.LoanQuote
import com.moneyview.fintech.finance.MoneyUtils
import com.moneyview.fintech.security.SecurePrefsStorage
import com.moneyview.fintech.upisdk.UpiCallback
import com.moneyview.fintech.upisdk.UpiPaymentRequest
import com.moneyview.fintech.upisdk.UpiSdkClient
import com.moneyview.fintech.upisdk.UpiSdkException
import com.moneyview.fintech.upisdk.UpiTransactionResult
import com.moneyview.fintech.upisdk.UpiTransactionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.json.JSONObject
import retrofit2.Response
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.random.Random

sealed interface UpiPaymentProgress {
    data class Stage(val state: UpiTransactionState, val detail: String) : UpiPaymentProgress
    data class Terminal(val txn: UpiTxnEntity, val isIdempotencyReplay: Boolean) : UpiPaymentProgress
    data class Failure(val message: String) : UpiPaymentProgress
}

private fun <T> Response<T>.requireBody(): T {
    if (isSuccessful) {
        return body() ?: throw IllegalStateException("Empty server response")
    }
    val errText = errorBody()?.string().orEmpty()
    val parsedMsg = runCatching { JSONObject(errText).optString("error") }
        .getOrNull()
        ?.takeIf { it.isNotBlank() }
    throw IllegalStateException(parsedMsg ?: "Server error (${code()})")
}

/**
 * Bridges Java UpiSdkClient (VPA validation + multi-stage state machine via callbackFlow)
 * and Retrofit MoneyviewApiService into Kotlin Coroutines/Flow + Room cache.
 */
class UpiRepository(
    private val upiSdkClient: UpiSdkClient,
    private val upiTxnDao: UpiTxnDao,
    private val userProfileDao: UserProfileDao,
    private val backendServer: MoneyviewBackendServer,
    private val okHttpClient: OkHttpClient,
    private val networkController: NetworkSimulationController,
    private val analytics: FintechAnalyticsTracker
) {
    private val api: MoneyviewApiService by lazy {
        MoneyviewApiService.create(backendServer.getBaseUrl(), okHttpClient)
    }

    fun observeTransactions(): Flow<List<UpiTxnEntity>> = upiTxnDao.observeAll()

    suspend fun validateVpa(vpa: String): Result<UpiSdkClient.VpaDetails> = withContext(Dispatchers.IO) {
        upiSdkClient.setSimulateNetworkOffline(networkController.isOffline.value)
        runCatching {
            suspendCancellableCoroutine { cont ->
                val handle = upiSdkClient.validateVpa(vpa, object : UpiCallback<UpiSdkClient.VpaDetails> {
                    override fun onSuccess(result: UpiSdkClient.VpaDetails) {
                        if (cont.isActive) cont.resume(result)
                    }

                    override fun onError(error: UpiSdkException) {
                        if (cont.isActive) cont.resumeWithException(error)
                    }
                })
                cont.invokeOnCancellation { handle.cancel() }
            }
        }
    }

    /**
     * Streams live UPI lifecycle transitions (INITIATED -> PENDING -> SUCCESS/FAILED/DEEMED)
     * from Java UpiSdkClient via callbackFlow, backed by Retrofit idempotent settlement.
     */
    fun payViaUpiStream(
        payeeVpa: String,
        payeeName: String,
        amountPaise: Long,
        note: String,
        mpin: String,
        idempotencyKey: String = UUID.randomUUID().toString()
    ): Flow<UpiPaymentProgress> = callbackFlow {
        upiSdkClient.setSimulateNetworkOffline(networkController.isOffline.value)
        analytics.logEvent(
            "upi_txn_initiated",
            mapOf("payeeVpa" to payeeVpa, "amountPaise" to amountPaise.toString())
        )

        val sdkRequest = try {
            UpiPaymentRequest.Builder()
                .setIdempotencyKey(idempotencyKey)
                .setPayerVpa("arjun@moneyview")
                .setPayeeVpa(payeeVpa)
                .setPayeeName(payeeName)
                .setAmountPaise(amountPaise)
                .setNote(note)
                .setMpinToken(mpin)
                .build()
        } catch (e: Exception) {
            trySend(UpiPaymentProgress.Failure(e.message ?: "Invalid UPI request"))
            close()
            return@callbackFlow
        }

        val handle = upiSdkClient.initiatePaymentStream(sdkRequest, object : UpiSdkClient.UpiStateListener {
            override fun onStateChanged(state: UpiTransactionState, statusDetail: String) {
                trySend(UpiPaymentProgress.Stage(state, statusDetail))
            }

            override fun onCompleted(result: UpiTransactionResult) {
                launch(Dispatchers.IO) {
                    runCatching {
                        val dto = api.payUpi(
                            idempotencyKey = idempotencyKey,
                            request = UpiPayRequestDto(
                                payeeVpa = payeeVpa,
                                payeeName = payeeName,
                                amountPaise = amountPaise,
                                note = note,
                                mpin = mpin,
                                idempotencyKey = idempotencyKey
                            )
                        ).requireBody()

                        val newBalance = dto.bankBalancePaise ?: backendServer.bankBalancePaise
                        userProfileDao.updateBankBalance(newBalance)

                        val entity = UpiTxnEntity(
                            transactionId = dto.transactionId ?: result.transactionId,
                            idempotencyKey = dto.idempotencyKey ?: idempotencyKey,
                            rrn = dto.rrn,
                            payeeVpa = payeeVpa,
                            payeeName = payeeName,
                            amountPaise = amountPaise,
                            note = note,
                            state = dto.state ?: result.state.name,
                            responseCode = dto.responseCode ?: result.responseCode,
                            statusMessage = dto.message ?: result.message,
                            timestampEpochMs = dto.timestampEpochMs ?: result.timestampEpochMs,
                            isCredit = false
                        )
                        upiTxnDao.upsert(entity)
                        val replay = dto.idempotencyReplay == true
                        analytics.logEvent(
                            "upi_txn_result",
                            mapOf("state" to entity.state, "replay" to replay.toString())
                        )
                        trySend(UpiPaymentProgress.Terminal(entity, replay))
                    }.onFailure { err ->
                        trySend(UpiPaymentProgress.Failure(err.message ?: "UPI settlement failed"))
                    }
                    close()
                }
            }

            override fun onError(error: UpiSdkException) {
                trySend(UpiPaymentProgress.Failure(error.message ?: "UPI SDK failure"))
                close()
            }
        })

        awaitClose { handle.cancel() }
    }.flowOn(Dispatchers.IO)

    suspend fun payViaUpi(
        payeeVpa: String,
        payeeName: String,
        amountPaise: Long,
        note: String,
        mpin: String,
        idempotencyKey: String = UUID.randomUUID().toString()
    ): Result<UpiTxnEntity> = runCatching {
        val finalEvent = payViaUpiStream(payeeVpa, payeeName, amountPaise, note, mpin, idempotencyKey)
            .first { it is UpiPaymentProgress.Terminal || it is UpiPaymentProgress.Failure }
        when (finalEvent) {
            is UpiPaymentProgress.Terminal -> finalEvent.txn
            is UpiPaymentProgress.Failure -> throw IllegalStateException(finalEvent.message)
            else -> throw IllegalStateException("Unexpected stream state")
        }
    }

    suspend fun refreshTransactionStatus(transactionId: String): Result<UpiTxnEntity> =
        withContext(Dispatchers.IO) {
            upiSdkClient.setSimulateNetworkOffline(networkController.isOffline.value)
            val existing = upiTxnDao.getById(transactionId)
                ?: return@withContext Result.failure(IllegalStateException("Transaction not found"))

            runCatching {
                val dto = api.checkUpiStatus(UpiStatusRequestDto(transactionId)).requireBody()
                val updated = existing.copy(
                    state = dto.state ?: existing.state,
                    responseCode = dto.responseCode ?: existing.responseCode,
                    statusMessage = dto.message ?: existing.statusMessage,
                    timestampEpochMs = dto.timestampEpochMs ?: existing.timestampEpochMs
                )
                upiTxnDao.upsert(updated)
                updated
            }
        }

    suspend fun receiveMoneyViaQr(
        amountPaise: Long,
        senderVpa: String = "rahul.verma@okaxis",
        senderName: String = "Rahul Verma"
    ): Result<UpiTxnEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val dto = api.receiveUpi(UpiReceiveRequestDto(amountPaise, senderVpa, senderName)).requireBody()
            dto.bankBalancePaise?.let { userProfileDao.updateBankBalance(it) }
            val entity = UpiTxnEntity(
                transactionId = dto.transactionId ?: "MVUPI${System.currentTimeMillis()}",
                idempotencyKey = dto.idempotencyKey ?: UUID.randomUUID().toString(),
                rrn = dto.rrn,
                payeeVpa = senderVpa,
                payeeName = senderName,
                amountPaise = amountPaise,
                note = "Received via Moneyview QR",
                state = UpiTransactionState.SUCCESS.name,
                responseCode = "00",
                statusMessage = "Credited to HDFC ••4821",
                timestampEpochMs = dto.timestampEpochMs ?: System.currentTimeMillis(),
                isCredit = true
            )
            upiTxnDao.upsert(entity)
            analytics.logEvent("upi_qr_received", mapOf("amountPaise" to amountPaise.toString()))
            entity
        }
    }

    suspend fun seedSampleHistoryIfEmpty() = withContext(Dispatchers.IO) {
        val sampleId = "MVUPI99001122"
        if (upiTxnDao.getById(sampleId) == null) {
            val now = System.currentTimeMillis()
            upiTxnDao.upsert(
                UpiTxnEntity(
                    transactionId = sampleId,
                    idempotencyKey = "seed-1",
                    rrn = "412345678901",
                    payeeVpa = "zepto@okicici",
                    payeeName = "Zepto Marketplace",
                    amountPaise = 48500L,
                    note = "Groceries",
                    state = UpiTransactionState.SUCCESS.name,
                    responseCode = "00",
                    statusMessage = "Payment successful",
                    timestampEpochMs = now - 86_400_000L,
                    isCredit = false
                )
            )
            upiTxnDao.upsert(
                UpiTxnEntity(
                    transactionId = "MVUPI99001123",
                    idempotencyKey = "seed-2",
                    rrn = "412345678902",
                    payeeVpa = "bescom.bill@okhdfcbank",
                    payeeName = "BESCOM Electricity",
                    amountPaise = 142000L,
                    note = "Monthly Bill",
                    state = UpiTransactionState.SUCCESS.name,
                    responseCode = "00",
                    statusMessage = "Payment successful",
                    timestampEpochMs = now - 172_800_000L,
                    isCredit = false
                )
            )
        }
    }
}

/**
 * Manages KYC underwriting (Retrofit + Java EligibilityEngine), Loan Disbursal (Java EmiCalculator),
 * Earned Wage Access (Jify), and EMI tracking in Room.
 */
class LendingRepository(
    private val userProfileDao: UserProfileDao,
    private val loanDao: LoanDao,
    private val goldHoldingDao: GoldHoldingDao,
    private val securePrefs: SecurePrefsStorage,
    private val backendServer: MoneyviewBackendServer,
    private val okHttpClient: OkHttpClient,
    private val analytics: FintechAnalyticsTracker
) {
    private val api: MoneyviewApiService by lazy {
        MoneyviewApiService.create(backendServer.getBaseUrl(), okHttpClient)
    }

    fun observeProfile(): Flow<UserProfileEntity?> = userProfileDao.observeProfile()
    fun observeActiveLoan(): Flow<ActiveLoanEntity?> = loanDao.observeActiveLoan()
    fun observeInstallments(loanId: String): Flow<List<EmiInstallmentEntity>> =
        loanDao.observeInstallments(loanId)

    suspend fun syncServerWithRoomIfPresent() = withContext(Dispatchers.IO) {
        val profile = userProfileDao.getProfile()
        val gold = goldHoldingDao.getHolding()
        if (profile != null) {
            backendServer.syncStateFromLocalCache(
                profile.bankBalancePaise,
                profile.ewaWithdrawnPaise,
                gold?.totalGramsMilli ?: 0L
            )
        }
    }

    fun completeFirebaseOtpSession(phone: String, firebaseUid: String, idToken: String) {
        securePrefs.phoneNumber = phone
        securePrefs.saveEncryptedSessionToken(idToken)
        analytics.logEvent(
            "otp_verified",
            mapOf("provider" to "auth_verified", "uidTail" to firebaseUid.takeLast(6))
        )
    }

    fun getEncryptedTokenPreview(): String? = securePrefs.getRawEncryptedSessionToken()
    fun getDecryptedTokenPreview(): String? = securePrefs.getDecryptedSessionToken()

    suspend fun submitKycAndProfile(
        fullName: String,
        pan: String,
        monthlyIncomeInr: Long,
        existingEmisInr: Long,
        employmentType: EligibilityEngine.EmploymentType
    ): Result<UserProfileEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val dto = api.verifyPan(
                PanVerifyRequestDto(
                    fullName = fullName.trim(),
                    pan = pan.trim().uppercase(),
                    monthlyIncomeInr = monthlyIncomeInr,
                    existingEmisInr = existingEmisInr,
                    employmentType = employmentType.name
                )
            ).requireBody()

            val masked = dto.maskedPan ?: (pan.take(2) + "XXXXX" + pan.takeLast(3))
            val score = dto.creditScore ?: 750
            val balancePaise = dto.bankBalancePaise ?: backendServer.bankBalancePaise
            val phone = securePrefs.phoneNumber ?: "9876543210"

            val profile = UserProfileEntity(
                fullName = fullName.trim(),
                phone = phone,
                maskedPan = masked,
                creditScore = score,
                monthlyIncomeInr = monthlyIncomeInr,
                existingEmisInr = existingEmisInr,
                employmentType = employmentType.name,
                kycVerified = true,
                ewaWithdrawnPaise = 0L,
                bankBalancePaise = balancePaise
            )
            securePrefs.maskedPan = masked
            securePrefs.isLoggedIn = true
            userProfileDao.upsert(profile)
            analytics.logEvent("kyc_completed", mapOf("score" to score.toString()))
            profile
        }
    }

    suspend fun ensureDemoProfileIfMissing() = withContext(Dispatchers.IO) {
        if (userProfileDao.getProfile() == null && securePrefs.isLoggedIn) {
            userProfileDao.upsert(
                UserProfileEntity(
                    fullName = "Arjun Sharma",
                    phone = securePrefs.phoneNumber ?: "9876543210",
                    maskedPan = securePrefs.maskedPan ?: "ABXXXXX34F",
                    creditScore = 774,
                    monthlyIncomeInr = 85000L,
                    existingEmisInr = 12000L,
                    employmentType = EligibilityEngine.EmploymentType.SALARIED.name,
                    kycVerified = true,
                    bankBalancePaise = backendServer.bankBalancePaise
                )
            )
        }
    }

    fun evaluateEligibility(profile: UserProfileEntity): EligibilityEngine.EligibilityResult {
        val emp = runCatching {
            EligibilityEngine.EmploymentType.valueOf(profile.employmentType)
        }.getOrDefault(EligibilityEngine.EmploymentType.SALARIED)
        return EligibilityEngine.evaluate(
            BigDecimal.valueOf(profile.monthlyIncomeInr),
            BigDecimal.valueOf(profile.existingEmisInr),
            profile.creditScore,
            emp
        )
    }

    fun buildQuote(
        principalInr: BigDecimal,
        annualRatePercent: BigDecimal,
        tenureMonths: Int,
        processingFeePercent: BigDecimal
    ): LoanQuote = EmiCalculator.generateLoanQuote(
        principalInr,
        annualRatePercent,
        tenureMonths,
        processingFeePercent
    )

    suspend fun acceptAndDisburseLoan(
        quote: LoanQuote,
        lenderPartner: String,
        processingFeePercent: BigDecimal
    ): Result<ActiveLoanEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val dto = api.disburseLoan(
                LoanDisburseRequestDto(
                    principalInr = quote.principal.toLong(),
                    tenureMonths = quote.tenureMonths,
                    annualRatePercent = quote.annualInterestRatePercent.toPlainString(),
                    processingFeePercent = processingFeePercent.toPlainString(),
                    lenderPartner = lenderPartner
                )
            ).requireBody()

            val loanId = dto.loanId ?: "MVLN-${(100000..999999).random()}"
            dto.bankBalancePaise?.let { userProfileDao.updateBankBalance(it) }

            val loan = ActiveLoanEntity(
                loanId = loanId,
                lenderPartner = lenderPartner,
                principalPaise = dto.principalPaise ?: MoneyUtils.rupeesToPaise(quote.principal),
                annualRatePercent = quote.annualInterestRatePercent.toPlainString(),
                tenureMonths = quote.tenureMonths,
                emiPaise = dto.monthlyEmiPaise ?: MoneyUtils.rupeesToPaise(quote.monthlyEmi),
                paidInstallments = 0,
                createdEpochMs = System.currentTimeMillis()
            )
            loanDao.insertLoan(loan)

            val formatter = DateTimeFormatter.ofPattern("dd MMM yyyy")
            val startDate = LocalDate.now().plusMonths(1).withDayOfMonth(5)
            val installments = quote.schedule.map { item ->
                EmiInstallmentEntity(
                    id = "${loanId}_M${item.monthNumber}",
                    loanId = loanId,
                    installmentNumber = item.monthNumber,
                    dueDateLabel = startDate.plusMonths((item.monthNumber - 1).toLong()).format(formatter),
                    emiPaise = MoneyUtils.rupeesToPaise(item.emiAmount),
                    principalPaise = MoneyUtils.rupeesToPaise(item.principalComponent),
                    interestPaise = MoneyUtils.rupeesToPaise(item.interestComponent),
                    paid = false
                )
            }
            loanDao.insertInstallments(installments)
            analytics.logEvent(
                "loan_disbursed",
                mapOf("loanId" to loanId, "netDisbursedPaise" to (dto.netDisbursedPaise ?: 0L).toString())
            )
            loan
        }
    }

    suspend fun markEmiPaid(loanId: String, installmentId: String, txnId: String) =
        withContext(Dispatchers.IO) {
            loanDao.markInstallmentPaid(installmentId, txnId)
            loanDao.incrementPaidCount(loanId)
            analytics.logEvent("emi_paid", mapOf("installmentId" to installmentId, "txnId" to txnId))
        }

    suspend fun withdrawEarnedWage(amountInr: Long, maxLimitPaise: Long): Result<Long> =
        withContext(Dispatchers.IO) {
            runCatching {
                val dto = api.withdrawEwa(EwaWithdrawRequestDto(amountInr * 100L, maxLimitPaise)).requireBody()
                val newBalance = dto.bankBalancePaise ?: backendServer.bankBalancePaise
                val ewaUsed = dto.ewaUsedPaise ?: 0L
                val current = userProfileDao.getProfile()
                if (current != null) {
                    userProfileDao.upsert(
                        current.copy(
                            ewaWithdrawnPaise = ewaUsed,
                            bankBalancePaise = newBalance
                        )
                    )
                }
                analytics.logEvent("ewa_withdrawn", mapOf("amountInr" to amountInr.toString()))
                newBalance
            }
        }

    suspend fun addBankMoney(amountInr: Long): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val dto = api.addMoney(AddMoneyRequestDto(amountInr * 100L)).requireBody()
            val newBalance = dto.bankBalancePaise ?: backendServer.bankBalancePaise
            userProfileDao.updateBankBalance(newBalance)
            analytics.logEvent("bank_topup", mapOf("amountInr" to amountInr.toString()))
            newBalance
        }
    }

    suspend fun resetAllUserData() = withContext(Dispatchers.IO) {
        securePrefs.clearSession()
        backendServer.resetUserLedger()
    }
}

/**
 * Manages live-ticking 24K Digital Gold (buy & sell) and Fixed Deposit booking/liquidation
 * backed by Retrofit + MoneyviewBackendServer + Room persistence.
 */
class WealthRepository(
    private val goldHoldingDao: GoldHoldingDao,
    private val fixedDepositDao: FixedDepositDao,
    private val userProfileDao: UserProfileDao,
    private val backendServer: MoneyviewBackendServer,
    private val okHttpClient: OkHttpClient,
    private val analytics: FintechAnalyticsTracker
) {
    private val api: MoneyviewApiService by lazy {
        MoneyviewApiService.create(backendServer.getBaseUrl(), okHttpClient)
    }

    fun observeGoldHolding(): Flow<GoldHoldingEntity?> = goldHoldingDao.observeHolding()
    fun observeFixedDeposits(): Flow<List<FixedDepositEntity>> = fixedDepositDao.observeAll()

    fun liveGoldPriceStream(): Flow<BigDecimal> = flow {
        var current = 7645.50
        while (true) {
            emit(MoneyUtils.scaleCurrency(BigDecimal.valueOf(current)))
            delay(4000)
            val delta = Random.nextDouble(-14.0, 16.0)
            current = (current + delta).coerceIn(7400.0, 7950.0)
        }
    }.flowOn(Dispatchers.Default)

    suspend fun buyDigitalGold(amountInr: BigDecimal, livePricePerGram: BigDecimal): Result<BigDecimal> =
        withContext(Dispatchers.IO) {
            runCatching {
                val amountPaise = MoneyUtils.rupeesToPaise(amountInr)
                val dto = api.buyGold(GoldBuyRequestDto(amountPaise, livePricePerGram.toPlainString())).requireBody()
                dto.bankBalancePaise?.let { userProfileDao.updateBankBalance(it) }

                val existing = goldHoldingDao.getHolding() ?: GoldHoldingEntity(
                    totalGramsMilli = 0L,
                    totalInvestedPaise = 0L,
                    sipEnabled = false,
                    sipMonthlyPaise = 100000L
                )
                goldHoldingDao.upsert(
                    existing.copy(
                        totalGramsMilli = dto.totalGramsTenThousandths ?: existing.totalGramsMilli,
                        totalInvestedPaise = existing.totalInvestedPaise + amountPaise
                    )
                )
                analytics.logEvent("digital_gold_bought", mapOf("inr" to amountInr.toPlainString()))
                BigDecimal(dto.gramsPurchased ?: "0")
            }
        }

    suspend fun sellAllGold(sellPricePerGram: BigDecimal): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val existing = goldHoldingDao.getHolding()
                ?: throw IllegalStateException("No gold in locker to sell")
            if (existing.totalGramsMilli <= 0L) {
                throw IllegalStateException("No gold in locker to sell")
            }
            val dto = api.sellGold(GoldSellRequestDto(existing.totalGramsMilli, sellPricePerGram.toPlainString())).requireBody()
            dto.bankBalancePaise?.let { userProfileDao.updateBankBalance(it) }
            goldHoldingDao.upsert(
                existing.copy(
                    totalGramsMilli = dto.totalGramsTenThousandths ?: 0L,
                    totalInvestedPaise = 0L
                )
            )
            val credited = dto.creditedPaise ?: 0L
            analytics.logEvent("digital_gold_sold", mapOf("creditedPaise" to credited.toString()))
            credited
        }
    }

    suspend fun toggleGoldSip(enabled: Boolean, monthlyAmountInr: Long = 1000L) = withContext(Dispatchers.IO) {
        val existing = goldHoldingDao.getHolding() ?: GoldHoldingEntity(
            totalGramsMilli = 0L,
            totalInvestedPaise = 0L,
            sipEnabled = false,
            sipMonthlyPaise = 100000L
        )
        goldHoldingDao.upsert(
            existing.copy(
                sipEnabled = enabled,
                sipMonthlyPaise = monthlyAmountInr * 100L
            )
        )
        analytics.logEvent("gold_sip_toggled", mapOf("enabled" to enabled.toString()))
    }

    suspend fun bookFixedDeposit(
        bankName: String,
        principalInr: Long,
        baseRatePercent: BigDecimal,
        tenureMonths: Int,
        seniorCitizen: Boolean
    ): Result<FixedDepositEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val dto = api.bookFd(
                FdBookRequestDto(
                    bankName = bankName,
                    principalPaise = principalInr * 100L,
                    baseRatePercent = baseRatePercent.toPlainString(),
                    tenureMonths = tenureMonths,
                    seniorCitizen = seniorCitizen
                )
            ).requireBody()
            dto.bankBalancePaise?.let { userProfileDao.updateBankBalance(it) }

            val fd = FixedDepositEntity(
                fdId = dto.fdId ?: "MVFD-${(100000..999999).random()}",
                bankName = dto.bankName ?: bankName,
                principalPaise = dto.principalPaise ?: (principalInr * 100L),
                effectiveRatePercent = dto.effectiveRatePercent ?: baseRatePercent.toPlainString(),
                tenureMonths = dto.tenureMonths ?: tenureMonths,
                maturityPaise = dto.maturityPaise ?: 0L,
                interestEarnedPaise = dto.interestEarnedPaise ?: 0L,
                bookedEpochMs = System.currentTimeMillis(),
                status = "ACTIVE"
            )
            fixedDepositDao.insert(fd)
            analytics.logEvent("fd_booked", mapOf("fdId" to fd.fdId, "bank" to bankName))
            fd
        }
    }

    suspend fun withdrawFixedDeposit(fd: FixedDepositEntity): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val dto = api.withdrawFd(FdWithdrawRequestDto(fd.principalPaise)).requireBody()
            dto.bankBalancePaise?.let { userProfileDao.updateBankBalance(it) }
            fixedDepositDao.updateStatus(fd.fdId, "WITHDRAWN")
            analytics.logEvent("fd_withdrawn", mapOf("fdId" to fd.fdId))
            dto.creditedPaise ?: fd.principalPaise
        }
    }
}
