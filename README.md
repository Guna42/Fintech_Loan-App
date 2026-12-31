# Moneyview Fintech Android App (Java + Kotlin)

An interview-ready, multi-module Android fintech application inspired by **Moneyview's** lending, UPI, and wealth superapp ecosystem.

## Modules

- **`core-finance` (Pure Java)**: `BigDecimal` reducing-balance EMI calculator, amortization schedule, RBI Key Fact Statement (KFS) Effective APR, FOIR underwriting (`EligibilityEngine`), 24K Digital Gold & FD maturity (`WealthCalculator`), and Indian currency formatting (`MoneyUtils`).
- **`core-upi-sdk` (Android Java)**: Callback-based mock NPCI/PSP UPI SDK (`UpiSdkClient`), idempotency key enforcement (`UpiPaymentRequest.Builder`), lifecycle state machine (`INITIATED → PENDING → SUCCESS / FAILED / DEEMED`), and MPIN challenge contract.
- **`core-security` (Java + Kotlin)**: Hardware-backed `AndroidKeyStore` AES-256-GCM encryption (`CryptoKeystoreHelper.java`), `FLAG_SECURE` window protection (`ScreenSecurityHelper.java`), `EncryptedSharedPreferences` (`SecurePrefsStorage.kt`), and `BiometricPrompt` (`BiometricAuthManager.kt`).
- **`core-data` (Kotlin + Java Contract)**: Room offline-first cache (`AppDatabase`), OkHttp `IdempotencyInterceptor` & `MockFintechInterceptor`, `suspendCancellableCoroutine` bridge over Java UPI callbacks (`UpiRepository`), and `AnalyticsLogger.java` implemented by `FintechAnalyticsTracker.kt`.
- **`app` (Kotlin + Jetpack Compose + Hilt)**: Onboarding & PAN KYC, Superapp Dashboard with Earned Wage Access (Jify-style), Loan Offer customizer + KFS + EMI Repayment Tracker, UPI Pay & History with `DEEMED` status polling, 24K Digital Gold live ticker, and FD Marketplace.

See [INTERVIEW_PREP.md](INTERVIEW_PREP.md) for Moneyview-specific architecture and interview walkthrough notes.
