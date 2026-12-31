package com.moneyview.fintech.ui.viewmodel

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.PhoneAuthProvider
import com.moneyview.fintech.auth.FirebasePhoneAuthManager
import com.moneyview.fintech.auth.PhoneOtpSendEvent
import com.moneyview.fintech.auth.TwoFactorOtpService
import com.moneyview.fintech.data.analytics.AnalyticsEventRecord
import com.moneyview.fintech.data.analytics.FintechAnalyticsTracker
import com.moneyview.fintech.data.local.ActiveLoanEntity
import com.moneyview.fintech.data.local.EmiInstallmentEntity
import com.moneyview.fintech.data.local.FixedDepositEntity
import com.moneyview.fintech.data.local.GoldHoldingEntity
import com.moneyview.fintech.data.local.UpiTxnEntity
import com.moneyview.fintech.data.local.UserProfileEntity
import com.moneyview.fintech.data.network.ApiTrafficEntry
import com.moneyview.fintech.data.network.ApiTrafficLogger
import com.moneyview.fintech.data.network.NetworkSimulationController
import com.moneyview.fintech.data.repository.LendingRepository
import com.moneyview.fintech.data.repository.UpiPaymentProgress
import com.moneyview.fintech.data.repository.UpiRepository
import com.moneyview.fintech.data.repository.WealthRepository
import com.moneyview.fintech.finance.EligibilityEngine
import com.moneyview.fintech.finance.LoanQuote
import com.moneyview.fintech.finance.MoneyUtils
import com.moneyview.fintech.finance.WealthCalculator
import com.moneyview.fintech.security.SecurePrefsStorage
import com.moneyview.fintech.upisdk.UpiSdkClient
import com.moneyview.fintech.upisdk.UpiTransactionState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.util.UUID
import javax.inject.Inject

data class OnboardingUiState(
    val phone: String = "",
    val otp: String = "",
    val otpSent: Boolean = false,
    val verificationId: String? = null,
    val resendToken: PhoneAuthProvider.ForceResendingToken? = null,
    val infoMessage: String? = null,
    val resendSecondsLeft: Int = 0,
    val fullName: String = "",
    val pan: String = "",
    val monthlyIncome: String = "85000",
    val existingEmis: String = "12000",
    val employmentType: EligibilityEngine.EmploymentType = EligibilityEngine.EmploymentType.SALARIED,
    val kycStep: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null
)

data class LendingUiState(
    val selectedAmountInr: Long = 200000L,
    val selectedTenureMonths: Int = 24,
    val quote: LoanQuote? = null,
    val isDisbursing: Boolean = false,
    val message: String? = null,
    val error: String? = null
)

data class UpiUiState(
    val payeeVpa: String = "swiggy@okicici",
    val payeeName: String = "Swiggy",
    val amountInr: String = "499",
    val note: String = "Lunch Order",
    val verifiedDetails: UpiSdkClient.VpaDetails? = null,
    val vpaError: String? = null,
    val isValidating: Boolean = false,
    val isPaying: Boolean = false,
    val liveStage: UpiTransactionState? = null,
    val stageLogs: List<Pair<UpiTransactionState, String>> = emptyList(),
    val activeTxn: UpiTxnEntity? = null,
    val isIdempotencyReplay: Boolean = false,
    val lastMpinUsed: String = "1234",
    val currentIdempotencyKey: String = UUID.randomUUID().toString(),
    val pendingEmiInstallmentId: String? = null,
    val pendingEmiLoanId: String? = null,
    val error: String? = null
)

data class WealthUiState(
    val isProcessing: Boolean = false,
    val message: String? = null,
    val error: String? = null
)

data class FdPartnerOffer(
    val bankName: String,
    val rating: String,
    val baseRatePercent: BigDecimal,
    val minDepositInr: Long
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MoneyviewMainViewModel @Inject constructor(
    private val lendingRepo: LendingRepository,
    private val upiRepo: UpiRepository,
    private val wealthRepo: WealthRepository,
    private val firebasePhoneAuthManager: FirebasePhoneAuthManager,
    private val twoFactorOtpService: TwoFactorOtpService,
    private val securePrefs: SecurePrefsStorage,
    private val networkController: NetworkSimulationController,
    private val apiTrafficLogger: ApiTrafficLogger,
    private val analytics: FintechAnalyticsTracker
) : ViewModel() {

    val isOffline: StateFlow<Boolean> = networkController.isOffline
    val analyticsEvents: StateFlow<List<AnalyticsEventRecord>> = analytics.events
    val apiTrafficLogs: StateFlow<List<ApiTrafficEntry>> = apiTrafficLogger.logs

    val profile: StateFlow<UserProfileEntity?> = lendingRepo.observeProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val activeLoan: StateFlow<ActiveLoanEntity?> = lendingRepo.observeActiveLoan()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val activeInstallments: StateFlow<List<EmiInstallmentEntity>> = activeLoan
        .flatMapLatest { loan ->
            if (loan == null) flowOf(emptyList()) else lendingRepo.observeInstallments(loan.loanId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val upiTransactions: StateFlow<List<UpiTxnEntity>> = upiRepo.observeTransactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val liveGoldPricePerGram: StateFlow<BigDecimal> = wealthRepo.liveGoldPriceStream()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BigDecimal("7645.50"))

    val goldHolding: StateFlow<GoldHoldingEntity?> = wealthRepo.observeGoldHolding()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val fixedDeposits: StateFlow<List<FixedDepositEntity>> = wealthRepo.observeFixedDeposits()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _isAuthenticated = MutableStateFlow(securePrefs.isLoggedIn)
    val isAuthenticated: StateFlow<Boolean> = _isAuthenticated.asStateFlow()

    private val _isAppLocked = MutableStateFlow(
        securePrefs.isLoggedIn && securePrefs.isBiometricLockEnabled
    )
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

    private val _biometricEnabled = MutableStateFlow(securePrefs.isBiometricLockEnabled)
    val biometricEnabled: StateFlow<Boolean> = _biometricEnabled.asStateFlow()

    private val _onboardingState = MutableStateFlow(OnboardingUiState())
    val onboardingState: StateFlow<OnboardingUiState> = _onboardingState.asStateFlow()

    private val _lendingState = MutableStateFlow(LendingUiState())
    val lendingState: StateFlow<LendingUiState> = _lendingState.asStateFlow()

    private val _upiState = MutableStateFlow(UpiUiState())
    val upiState: StateFlow<UpiUiState> = _upiState.asStateFlow()

    private val _wealthState = MutableStateFlow(WealthUiState())
    val wealthState: StateFlow<WealthUiState> = _wealthState.asStateFlow()

    private val _homeStatusBanner = MutableStateFlow<String?>(null)
    val homeStatusBanner: StateFlow<String?> = _homeStatusBanner.asStateFlow()

    private var otpCountdownJob: Job? = null

    val fdOffers: List<FdPartnerOffer> = listOf(
        FdPartnerOffer("Unity Small Finance Bank", "DICGC ₹5L Insured", BigDecimal("9.00"), 1000),
        FdPartnerOffer("Suryoday Small Finance Bank", "CRISIL A+", BigDecimal("8.65"), 1000),
        FdPartnerOffer("Bajaj Finance", "CRISIL AAA", BigDecimal("8.40"), 15000),
        FdPartnerOffer("Shriram Finance", "ICRA AA+", BigDecimal("8.55"), 5000)
    )

    init {
        viewModelScope.launch {
            lendingRepo.syncServerWithRoomIfPresent()
            lendingRepo.ensureDemoProfileIfMissing()
            upiRepo.seedSampleHistoryIfEmpty()
            profile.collect { loadedProfile ->
                if (loadedProfile != null) {
                    recomputeQuote(loadedProfile)
                }
            }
        }
        recomputeQuote(null)
    }

    fun toggleOfflineMode() {
        networkController.toggleOffline()
        analytics.logEvent("network_simulation_toggled", mapOf("offline" to networkController.isOffline.value.toString()))
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        securePrefs.isBiometricLockEnabled = enabled
        _biometricEnabled.value = enabled
        analytics.logEvent("biometric_lock_updated", mapOf("enabled" to enabled.toString()))
    }

    fun unlockApp() {
        _isAppLocked.value = false
    }

    // --- Onboarding & Real Firebase Phone OTP ---
    fun updatePhone(phone: String) = _onboardingState.update {
        val sanitized = if (phone.startsWith("+")) {
            "+" + phone.drop(1).filter { c -> c.isDigit() }.take(13)
        } else {
            phone.filter { c -> c.isDigit() }.take(10)
        }
        it.copy(phone = sanitized, error = null)
    }

    fun updateOtp(otp: String) = _onboardingState.update {
        it.copy(otp = otp.filter { c -> c.isDigit() }.take(6), error = null)
    }

    fun editPhoneNumber() {
        otpCountdownJob?.cancel()
        _onboardingState.update {
            it.copy(
                otpSent = false,
                otp = "",
                verificationId = null,
                resendToken = null,
                infoMessage = null,
                resendSecondsLeft = 0,
                error = null
            )
        }
    }

    fun updateName(name: String) = _onboardingState.update { it.copy(fullName = name, error = null) }
    fun updatePan(pan: String) = _onboardingState.update { it.copy(pan = pan.uppercase().take(10), error = null) }
    fun updateIncome(income: String) = _onboardingState.update { it.copy(monthlyIncome = income.filter { c -> c.isDigit() }, error = null) }
    fun updateExistingEmis(emis: String) = _onboardingState.update { it.copy(existingEmis = emis.filter { c -> c.isDigit() }, error = null) }
    fun updateEmployment(type: EligibilityEngine.EmploymentType) = _onboardingState.update { it.copy(employmentType = type) }

    fun sendRealSmsOtp(activity: Activity?, forceResend: Boolean = false) {
        val rawPhone = _onboardingState.value.phone.trim()
        val digits = rawPhone.filter { it.isDigit() }
        val valid = (rawPhone.startsWith("+") && digits.length >= 10) || (!rawPhone.startsWith("+") && digits.length == 10)
        if (!valid) {
            _onboardingState.update { it.copy(error = "Enter a valid 10-digit Indian mobile number") }
            return
        }

        // Primary: 2Factor.in real India +91 SMS OTP when configured in local.properties
        if (twoFactorOtpService.isConfigured()) {
            val formattedPhone = twoFactorOtpService.normalizePhone(rawPhone)
            viewModelScope.launch {
                _onboardingState.update { it.copy(isLoading = true, error = null, infoMessage = null) }
                twoFactorOtpService.sendSmsOtp(rawPhone)
                    .onSuccess { sessionId ->
                        analytics.logEvent("twofactor_otp_sent", mapOf("phoneTail" to formattedPhone.takeLast(4)))
                        _onboardingState.update {
                            it.copy(
                                isLoading = false,
                                otpSent = true,
                                otp = "",
                                verificationId = sessionId,
                                infoMessage = "Real SMS OTP sent to $formattedPhone via 2Factor.",
                                resendSecondsLeft = 60
                            )
                        }
                        startResendCountdown()
                    }
                    .onFailure { err ->
                        _onboardingState.update {
                            it.copy(isLoading = false, error = err.message ?: "Failed to send SMS OTP")
                        }
                    }
            }
            return
        }

        // Fallback to Firebase Phone Auth if TWOFACTOR_API_KEY is not yet set
        sendFirebaseOtp(activity, forceResend)
    }

    fun verifyRealSmsOtp() {
        val state = _onboardingState.value
        val verificationId = state.verificationId
        if (verificationId.isNullOrBlank()) {
            _onboardingState.update { it.copy(error = "Please request an OTP first") }
            return
        }
        if (state.otp.length !in 4..6) {
            _onboardingState.update { it.copy(error = "Enter the OTP received via SMS") }
            return
        }

        if (twoFactorOtpService.isConfigured()) {
            val formattedPhone = twoFactorOtpService.normalizePhone(state.phone)
            viewModelScope.launch {
                _onboardingState.update { it.copy(isLoading = true, error = null) }
                twoFactorOtpService.verifySmsOtp(verificationId, state.otp)
                    .onSuccess {
                        otpCountdownJob?.cancel()
                        lendingRepo.completeFirebaseOtpSession(
                            phone = formattedPhone,
                            firebaseUid = "2fa_${formattedPhone.takeLast(4)}",
                            idToken = "2factor_verified_${UUID.randomUUID()}"
                        )
                        _onboardingState.update {
                            it.copy(
                                isLoading = false,
                                kycStep = true,
                                infoMessage = "Mobile number $formattedPhone verified!",
                                fullName = it.fullName.ifBlank { "Arjun Sharma" },
                                pan = it.pan.ifBlank { "ABCDE1234F" }
                            )
                        }
                    }
                    .onFailure { err ->
                        _onboardingState.update { it.copy(isLoading = false, error = err.message ?: "OTP mismatch") }
                    }
            }
            return
        }

        verifyFirebaseOtp()
    }

    fun sendFirebaseOtp(activity: Activity?, forceResend: Boolean = false) {
        if (activity == null) {
            _onboardingState.update { it.copy(error = "Unable to access Activity for verification") }
            return
        }
        val rawPhone = _onboardingState.value.phone.trim()
        val digits = rawPhone.filter { it.isDigit() }
        val valid = (rawPhone.startsWith("+") && digits.length >= 10) || (!rawPhone.startsWith("+") && digits.length == 10)
        if (!valid) {
            _onboardingState.update { it.copy(error = "Enter a valid 10-digit Indian mobile number (or +countrycode)") }
            return
        }

        val token = if (forceResend) _onboardingState.value.resendToken else null
        val formattedPhone = firebasePhoneAuthManager.formatToE164India(rawPhone)
        analytics.logEvent("firebase_otp_requested", mapOf("phoneTail" to formattedPhone.takeLast(4)))
        _onboardingState.update { it.copy(isLoading = true, error = null, infoMessage = null) }

        firebasePhoneAuthManager.sendOtp(activity, rawPhone, token) { event ->
            when (event) {
                is PhoneOtpSendEvent.CodeSent -> {
                    analytics.logEvent("firebase_otp_sent", mapOf("phoneTail" to formattedPhone.takeLast(4)))
                    _onboardingState.update {
                        it.copy(
                            isLoading = false,
                            otpSent = true,
                            otp = "",
                            verificationId = event.verificationId,
                            resendToken = event.resendToken,
                            infoMessage = "6-digit SMS OTP sent to $formattedPhone via Firebase Auth.",
                            resendSecondsLeft = 60
                        )
                    }
                    startResendCountdown()
                }

                is PhoneOtpSendEvent.AutoVerified -> {
                    otpCountdownJob?.cancel()
                    lendingRepo.completeFirebaseOtpSession(
                        phone = event.user.phoneNumber,
                        firebaseUid = event.user.uid,
                        idToken = event.user.idToken
                    )
                    _onboardingState.update {
                        it.copy(
                            isLoading = false,
                            kycStep = true,
                            infoMessage = "Phone number auto-verified!",
                            fullName = it.fullName.ifBlank { "Arjun Sharma" },
                            pan = it.pan.ifBlank { "ABCDE1234F" }
                        )
                    }
                }

                is PhoneOtpSendEvent.Failed -> {
                    _onboardingState.update {
                        it.copy(isLoading = false, error = event.message)
                    }
                }
            }
        }
    }

    private fun startResendCountdown() {
        otpCountdownJob?.cancel()
        otpCountdownJob = viewModelScope.launch {
            for (sec in 60 downTo 1) {
                _onboardingState.update { it.copy(resendSecondsLeft = sec) }
                delay(1000)
            }
            _onboardingState.update { it.copy(resendSecondsLeft = 0) }
        }
    }

    fun verifyFirebaseOtp() {
        val state = _onboardingState.value
        val verificationId = state.verificationId
        if (verificationId.isNullOrBlank()) {
            _onboardingState.update { it.copy(error = "Please request an OTP first") }
            return
        }
        if (state.otp.length != 6) {
            _onboardingState.update { it.copy(error = "Enter the 6-digit OTP received via SMS") }
            return
        }
        viewModelScope.launch {
            _onboardingState.update { it.copy(isLoading = true, error = null) }
            firebasePhoneAuthManager.verifyCode(verificationId, state.otp)
                .onSuccess { verifiedUser ->
                    otpCountdownJob?.cancel()
                    lendingRepo.completeFirebaseOtpSession(
                        phone = verifiedUser.phoneNumber,
                        firebaseUid = verifiedUser.uid,
                        idToken = verifiedUser.idToken
                    )
                    _onboardingState.update {
                        it.copy(
                            isLoading = false,
                            kycStep = true,
                            infoMessage = null,
                            fullName = it.fullName.ifBlank { "Arjun Sharma" },
                            pan = it.pan.ifBlank { "ABCDE1234F" }
                        )
                    }
                }
                .onFailure { err ->
                    _onboardingState.update { it.copy(isLoading = false, error = err.message ?: "OTP verification failed") }
                }
        }
    }

    fun submitKyc() {
        val state = _onboardingState.value
        val income = state.monthlyIncome.toLongOrNull() ?: 0L
        val emis = state.existingEmis.toLongOrNull() ?: 0L
        if (state.fullName.trim().length < 2) {
            _onboardingState.update { it.copy(error = "Enter your full name as per PAN") }
            return
        }
        if (income <= 0L) {
            _onboardingState.update { it.copy(error = "Enter a valid monthly income") }
            return
        }
        viewModelScope.launch {
            _onboardingState.update { it.copy(isLoading = true, error = null) }
            lendingRepo.submitKycAndProfile(state.fullName, state.pan, income, emis, state.employmentType)
                .onSuccess { createdProfile ->
                    _onboardingState.update { it.copy(isLoading = false) }
                    _isAuthenticated.value = true
                    recomputeQuote(createdProfile)
                }
                .onFailure { err ->
                    _onboardingState.update { it.copy(isLoading = false, error = err.message ?: "KYC failed") }
                }
        }
    }

    fun quickDemoLogin() {
        viewModelScope.launch {
            securePrefs.isLoggedIn = true
            securePrefs.phoneNumber = "9876543210"
            securePrefs.saveEncryptedSessionToken("mv_demo_token")
            lendingRepo.ensureDemoProfileIfMissing()
            _isAuthenticated.value = true
        }
    }

    fun logout() {
        viewModelScope.launch {
            firebasePhoneAuthManager.signOut()
            lendingRepo.resetAllUserData()
            _biometricEnabled.value = false
            _isAuthenticated.value = false
            _onboardingState.value = OnboardingUiState()
        }
    }

    // --- Home Bank Account / EWA ---
    fun addBankMoney(amountInr: Long) {
        viewModelScope.launch {
            lendingRepo.addBankMoney(amountInr)
                .onSuccess { newBal ->
                    _homeStatusBanner.value = "+₹$amountInr credited. Balance: ${MoneyUtils.formatPaise(newBal)}"
                }
                .onFailure { err ->
                    _homeStatusBanner.value = err.message ?: "Top-up failed"
                }
        }
    }

    fun withdrawEwa(amountInr: Long) {
        val maxLimitPaise = MoneyUtils.rupeesToPaise(
            currentEligibility()?.earnedWageLimit ?: BigDecimal("25000")
        )
        viewModelScope.launch {
            lendingRepo.withdrawEarnedWage(amountInr, maxLimitPaise)
                .onSuccess { newBal ->
                    _homeStatusBanner.value = "₹$amountInr EWA credited to HDFC ••4821 (${MoneyUtils.formatPaise(newBal)})"
                }
                .onFailure { err ->
                    _homeStatusBanner.value = err.message ?: "EWA withdrawal failed"
                }
        }
    }

    fun clearHomeBanner() {
        _homeStatusBanner.value = null
    }

    // --- Lending & EMI ---
    fun currentEligibility(): EligibilityEngine.EligibilityResult? {
        val p = profile.value ?: return null
        return lendingRepo.evaluateEligibility(p)
    }

    fun updateLoanOffer(amountInr: Long, tenureMonths: Int) {
        _lendingState.update {
            it.copy(selectedAmountInr = amountInr, selectedTenureMonths = tenureMonths, message = null, error = null)
        }
        recomputeQuote(profile.value)
    }

    private fun recomputeQuote(currentProfile: UserProfileEntity?) {
        val eligibility = currentProfile?.let { lendingRepo.evaluateEligibility(it) }
        val rate = eligibility?.recommendedAprPercent?.takeIf { it > BigDecimal.ZERO } ?: BigDecimal("14.00")
        val fee = eligibility?.processingFeePercent?.takeIf { it > BigDecimal.ZERO } ?: BigDecimal("2.00")
        val state = _lendingState.value
        val maxLimit = eligibility?.maxLoanAmount?.toLong()?.takeIf { it >= 10000L } ?: 500000L
        val clampedAmount = state.selectedAmountInr.coerceIn(10000L, maxLimit)
        val quote = lendingRepo.buildQuote(
            BigDecimal.valueOf(clampedAmount),
            rate,
            state.selectedTenureMonths,
            fee
        )
        _lendingState.update { it.copy(selectedAmountInr = clampedAmount, quote = quote) }
    }

    fun acceptLoanOffer() {
        val quote = _lendingState.value.quote ?: return
        val elig = currentEligibility()
        val partner = elig?.lenderPartner ?: "Whizdm Finance"
        val feePercent = elig?.processingFeePercent?.takeIf { it > BigDecimal.ZERO } ?: BigDecimal("2.00")
        viewModelScope.launch {
            _lendingState.update { it.copy(isDisbursing = true, error = null, message = null) }
            lendingRepo.acceptAndDisburseLoan(quote, partner, feePercent)
                .onSuccess { loan ->
                    _lendingState.update {
                        it.copy(
                            isDisbursing = false,
                            message = "Disbursed ${loan.loanId}! ${MoneyUtils.formatInrExact(quote.netDisbursedAmount)} credited to HDFC ••4821."
                        )
                    }
                }
                .onFailure { err ->
                    _lendingState.update { it.copy(isDisbursing = false, error = err.message ?: "Disbursal failed") }
                }
        }
    }

    // --- UPI Payments & QR / Bills ---
    fun updatePayeeVpa(vpa: String) {
        _upiState.update {
            it.copy(
                payeeVpa = vpa,
                verifiedDetails = null,
                vpaError = null,
                error = null,
                currentIdempotencyKey = UUID.randomUUID().toString()
            )
        }
    }

    fun updateUpiAmount(amount: String) {
        _upiState.update {
            it.copy(
                amountInr = amount.filter { ch -> ch.isDigit() || ch == '.' },
                error = null,
                currentIdempotencyKey = UUID.randomUUID().toString()
            )
        }
    }

    fun updateUpiNote(note: String) {
        _upiState.update { it.copy(note = note) }
    }

    fun applyQuickPayPreset(vpa: String, name: String, amount: String, note: String) {
        _upiState.update {
            it.copy(
                payeeVpa = vpa,
                payeeName = name,
                amountInr = amount,
                note = note,
                verifiedDetails = UpiSdkClient.VpaDetails(vpa, name, vpa.substringAfter('@').uppercase()),
                vpaError = null,
                error = null,
                currentIdempotencyKey = UUID.randomUUID().toString()
            )
        }
    }

    fun prepareEmiPaymentViaUpi(loanId: String, installment: EmiInstallmentEntity) {
        val rupees = (installment.emiPaise / 100.0).let {
            if (installment.emiPaise % 100L == 0L) (installment.emiPaise / 100L).toString() else String.format("%.2f", it)
        }
        _upiState.value = UpiUiState(
            payeeVpa = "repay@whizdmfinance",
            payeeName = "Whizdm Finance EMI",
            amountInr = rupees,
            note = "EMI #${installment.installmentNumber} ($loanId)",
            verifiedDetails = UpiSdkClient.VpaDetails("repay@whizdmfinance", "Whizdm Finance EMI", "WHIZDM"),
            pendingEmiInstallmentId = installment.id,
            pendingEmiLoanId = loanId
        )
    }

    fun verifyVpa() {
        val vpa = _upiState.value.payeeVpa
        viewModelScope.launch {
            _upiState.update { it.copy(isValidating = true, vpaError = null) }
            upiRepo.validateVpa(vpa)
                .onSuccess { details ->
                    _upiState.update {
                        it.copy(isValidating = false, verifiedDetails = details, payeeName = details.verifiedName)
                    }
                }
                .onFailure { err ->
                    _upiState.update { it.copy(isValidating = false, vpaError = err.message ?: "Invalid VPA") }
                }
        }
    }

    fun submitUpiPayment(mpin: String) {
        val state = _upiState.value
        val rupees = state.amountInr.toBigDecimalOrNull()
        if (rupees == null || rupees <= BigDecimal.ZERO) {
            _upiState.update { it.copy(error = "Enter a valid amount") }
            return
        }
        val paise = rupees.multiply(BigDecimal(100)).toLong()
        viewModelScope.launch {
            _upiState.update {
                it.copy(
                    isPaying = true,
                    error = null,
                    liveStage = UpiTransactionState.INITIATED,
                    stageLogs = emptyList(),
                    isIdempotencyReplay = false,
                    lastMpinUsed = mpin
                )
            }

            upiRepo.payViaUpiStream(
                payeeVpa = state.payeeVpa,
                payeeName = state.verifiedDetails?.verifiedName ?: state.payeeName,
                amountPaise = paise,
                note = state.note.ifBlank { "UPI Payment" },
                mpin = mpin,
                idempotencyKey = state.currentIdempotencyKey
            ).collect { progress ->
                when (progress) {
                    is UpiPaymentProgress.Stage -> {
                        _upiState.update {
                            it.copy(
                                liveStage = progress.state,
                                stageLogs = it.stageLogs + (progress.state to progress.detail)
                            )
                        }
                    }

                    is UpiPaymentProgress.Terminal -> {
                        val txn = progress.txn
                        val terminalEnum = runCatching { UpiTransactionState.valueOf(txn.state) }
                            .getOrDefault(UpiTransactionState.SUCCESS)
                        if (txn.state == "SUCCESS" && state.pendingEmiLoanId != null && state.pendingEmiInstallmentId != null) {
                            lendingRepo.markEmiPaid(state.pendingEmiLoanId, state.pendingEmiInstallmentId, txn.transactionId)
                        }
                        _upiState.update {
                            it.copy(
                                isPaying = false,
                                liveStage = terminalEnum,
                                stageLogs = it.stageLogs + (terminalEnum to if (progress.isIdempotencyReplay) "Idempotency Cache Hit (0 extra debit)" else txn.statusMessage),
                                activeTxn = txn,
                                isIdempotencyReplay = progress.isIdempotencyReplay,
                                pendingEmiInstallmentId = null,
                                pendingEmiLoanId = null
                            )
                        }
                    }

                    is UpiPaymentProgress.Failure -> {
                        _upiState.update {
                            it.copy(
                                isPaying = false,
                                liveStage = UpiTransactionState.FAILED,
                                error = progress.message
                            )
                        }
                    }
                }
            }
        }
    }

    fun retryWithSameIdempotencyKey() {
        val mpin = _upiState.value.lastMpinUsed
        submitUpiPayment(mpin)
    }

    fun getEncryptedTokenCiphertext(): String? = lendingRepo.getEncryptedTokenPreview()
    fun getDecryptedTokenPlaintext(): String? = lendingRepo.getDecryptedTokenPreview()

    fun receiveMoneyViaQr(amountInr: Long) {
        if (amountInr <= 0) return
        viewModelScope.launch {
            _upiState.update { it.copy(isPaying = true, error = null) }
            upiRepo.receiveMoneyViaQr(amountInr * 100L)
                .onSuccess { txn ->
                    _upiState.update { it.copy(isPaying = false, activeTxn = txn) }
                }
                .onFailure { err ->
                    _upiState.update { it.copy(isPaying = false, error = err.message) }
                }
        }
    }

    fun pollActiveTxnStatus() {
        val txn = _upiState.value.activeTxn ?: return
        viewModelScope.launch {
            _upiState.update { it.copy(isPaying = true, error = null) }
            upiRepo.refreshTransactionStatus(txn.transactionId)
                .onSuccess { updated ->
                    _upiState.update { it.copy(isPaying = false, activeTxn = updated) }
                }
                .onFailure { err ->
                    _upiState.update { it.copy(isPaying = false, error = err.message) }
                }
        }
    }

    fun clearActiveTxn() {
        _upiState.update {
            it.copy(
                activeTxn = null,
                liveStage = null,
                stageLogs = emptyList(),
                isIdempotencyReplay = false,
                error = null,
                currentIdempotencyKey = UUID.randomUUID().toString()
            )
        }
    }

    // --- Wealth: Digital Gold & Fixed Deposits ---
    fun buyGold(amountInr: Long) {
        if (amountInr <= 0) return
        viewModelScope.launch {
            _wealthState.update { it.copy(isProcessing = true, error = null, message = null) }
            wealthRepo.buyDigitalGold(BigDecimal.valueOf(amountInr), liveGoldPricePerGram.value)
                .onSuccess { grams ->
                    _wealthState.update {
                        it.copy(isProcessing = false, message = "Bought ${grams}g 24K Gold for ₹$amountInr!")
                    }
                }
                .onFailure { err ->
                    _wealthState.update { it.copy(isProcessing = false, error = err.message ?: "Gold purchase failed") }
                }
        }
    }

    fun sellAllGold() {
        val sellPrice = (liveGoldPricePerGram.value - BigDecimal("220.00")).max(BigDecimal("7000"))
        viewModelScope.launch {
            _wealthState.update { it.copy(isProcessing = true, error = null, message = null) }
            wealthRepo.sellAllGold(sellPrice)
                .onSuccess { creditedPaise ->
                    _wealthState.update {
                        it.copy(isProcessing = false, message = "Sold gold! ${MoneyUtils.formatPaise(creditedPaise)} credited to HDFC ••4821.")
                    }
                }
                .onFailure { err ->
                    _wealthState.update { it.copy(isProcessing = false, error = err.message ?: "Gold sell failed") }
                }
        }
    }

    fun toggleGoldSip(enabled: Boolean, monthlyInr: Long = 1000L) {
        viewModelScope.launch {
            wealthRepo.toggleGoldSip(enabled, monthlyInr)
        }
    }

    fun bookFd(offer: FdPartnerOffer, principalInr: Long, tenureMonths: Int, seniorCitizen: Boolean) {
        if (principalInr < offer.minDepositInr) {
            _wealthState.update {
                it.copy(error = "${offer.bankName} requires minimum ₹${offer.minDepositInr} deposit")
            }
            return
        }
        viewModelScope.launch {
            _wealthState.update { it.copy(isProcessing = true, error = null, message = null) }
            wealthRepo.bookFixedDeposit(offer.bankName, principalInr, offer.baseRatePercent, tenureMonths, seniorCitizen)
                .onSuccess { fd ->
                    _wealthState.update {
                        it.copy(isProcessing = false, message = "Booked ${fd.fdId} with ${fd.bankName}!")
                    }
                }
                .onFailure { err ->
                    _wealthState.update { it.copy(isProcessing = false, error = err.message ?: "FD booking failed") }
                }
        }
    }

    fun withdrawFd(fd: FixedDepositEntity) {
        viewModelScope.launch {
            _wealthState.update { it.copy(isProcessing = true, error = null, message = null) }
            wealthRepo.withdrawFixedDeposit(fd)
                .onSuccess { credited ->
                    _wealthState.update {
                        it.copy(isProcessing = false, message = "Closed ${fd.fdId}. ${MoneyUtils.formatPaise(credited)} credited to HDFC ••4821.")
                    }
                }
                .onFailure { err ->
                    _wealthState.update { it.copy(isProcessing = false, error = err.message ?: "FD closure failed") }
                }
        }
    }

    fun calculateFdMaturity(
        principalInr: Long,
        baseRate: BigDecimal,
        tenureMonths: Int,
        seniorCitizen: Boolean
    ): WealthCalculator.FdMaturityResult {
        return WealthCalculator.calculateFdMaturity(
            BigDecimal.valueOf(principalInr),
            baseRate,
            tenureMonths,
            seniorCitizen
        )
    }
}
