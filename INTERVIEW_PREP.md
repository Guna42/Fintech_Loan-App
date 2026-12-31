# Moneyview Android Fintech App — Java + Kotlin Interview Playbook

This project is structured as a multi-module Android Fintech Superapp tailored to **Moneyview's product ecosystem** (Personal Loans, Earned Wage Access/Jify, UPI built from the ground up, 24K Digital Gold, and FD Marketplace) with **authentic Java + Kotlin interoperability**.

---

## 1. Where Java and Kotlin Are Used (and Why)

| Module | Language | Responsibility | Interview Talking Point |
|---|---|---|---|
| `core-finance` | **Pure Java 17** | `EmiCalculator`, `EligibilityEngine`, `WealthCalculator`, `MoneyUtils` | Financial math uses `BigDecimal` + `RoundingMode.HALF_EVEN` (banker's rounding) and integer **paise** (`long`) to eliminate IEEE-754 floating-point drift. |
| `core-upi-sdk` | **Android Java** | `UpiSdkClient`, `UpiPaymentRequest`, `UpiTransactionState`, `MpinChallengeCallback` | Simulates an NPCI / PSP Common Library SDK using Java Builder pattern, `@NonNull`/`@Nullable` annotations, and callback interfaces (`UpiCallback<T>`). |
| `core-security` | **Java + Kotlin** | `CryptoKeystoreHelper.java`, `ScreenSecurityHelper.java`, `SecurePrefsStorage.kt`, `BiometricAuthManager.kt` | Hardware-backed `AndroidKeyStore` AES-256-GCM encryption + `FLAG_SECURE` window protection in Java, consumed seamlessly by Kotlin `SecurePrefsStorage` & Compose `DisposableEffect`. |
| `core-data` | **Kotlin + Java Contract** | `AnalyticsLogger.java`, `FintechAnalyticsTracker.kt`, Room DB, OkHttp Interceptors, Repositories | Bridges Java callback SDKs into Kotlin `suspendCancellableCoroutine` with cancellation propagation, offline-first Room persistence, and OkHttp `X-Idempotency-Key` injection. |
| `app` | **Kotlin + Jetpack Compose** | `MoneyviewMainViewModel`, Material 3 screens, Hilt DI | Unidirectional Data Flow (UDF) with `StateFlow`, `whileSubscribed(5000)`, Compose state hoisting, and live network/offline simulation. |

---

## 2. Likely Moneyview Interview Questions & Code Pointers

### Q1: How did you build UPI payments and handle network drops / ambiguous states?
- **State Machine**: `UpiTransactionState` (`INITIATED → PENDING → SUCCESS / FAILED / DEEMED`).
- **Idempotency**: Every payment attempt carries a `UUID` `idempotencyKey` (`UpiPaymentRequest.Builder`). In `UpiSdkClient.initiatePayment`, duplicate submissions with the same key return the original transaction result without re-debiting.
- **`DEEMED` Settlement**: Test VPA `deemed.store@okaxis` returns `DEEMED` (`U69`) initially and settles to `SUCCESS` (`00`) after polling `checkTransactionStatus`.
- **Java-to-Kotlin Bridge**: `UpiRepository.payViaUpi` wraps `UpiSdkClient.initiatePayment` inside `suspendCancellableCoroutine` and calls `handle.cancel()` in `cont.invokeOnCancellation`.

### Q2: Why `BigDecimal` and `paise` instead of `Double`?
- `Double` cannot represent decimals like `0.1` or `18.33` exactly in binary, causing cumulative rounding errors across 12–36 EMI installments.
- `EmiCalculator.generateLoanQuote` calculates monthly interest with 16-digit `MathContext`, applies `HALF_EVEN`, and reconciles the final EMI (`month == tenureMonths`) against `remainingPrincipal` so closing balance is **strictly `0.00`**.
- Room entities store amounts as `Long` paise (`principalPaise`, `emiPaise`, `amountPaise`).

### Q3: How does your lending engine mirror RBI Digital Lending Guidelines?
- `EligibilityEngine.evaluate` computes **FOIR** (`existingMonthlyEmis / monthlyIncome`) with salaried (55%) vs self-employed (45%) caps, bureau tiers (`Prime` via Whizdm Finance Direct, `Plus` co-lending, `Starter`), and **Earned Wage Access (EWA)** limits.
- `LoanQuote` generates an expandable **RBI Key Fact Statement (KFS)** showing Principal, Reducing Rate, Processing Fee + 18% GST, Net Disbursed Amount, Total Interest, and **Effective Annualized APR** (computed via binary-search IRR in `EmiCalculator.calculateEffectiveAprPercent`).

### Q4: How do you secure sensitive fintech flows on Android?
- **Hardware Keystore**: `CryptoKeystoreHelper.java` generates a 256-bit AES-GCM key inside `AndroidKeyStore` and prepends the random IV to ciphertext.
- **Screen Protection**: `UpiScreen.kt` uses `DisposableEffect` + `ScreenSecurityHelper.enableScreenProtection(activity)` (`FLAG_SECURE`) while the MPIN dialog is open so screenshots and recent-apps thumbnails are blocked.
- **Biometric Gate**: `BiometricAuthManager.kt` wraps `BiometricPrompt` (`BIOMETRIC_STRONG | DEVICE_CREDENTIAL`).

### Q5: How do you handle offline mode and retries?
- Tap the **Wi-Fi icon** in the top app bar to toggle `NetworkSimulationController.isOffline`.
- `MockFintechInterceptor` throws `IOException` and `UpiSdkClient` returns `NET_OFFLINE` (`retryable = true`).
- `IdempotencyInterceptor` ensures `POST` retries carry `X-Idempotency-Key`.
- Existing loans, EMI schedules, and UPI history remain readable from Room (`AppDatabase`).

---

## 3. Running & Testing

```bash
# Run all Java & Kotlin unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug
```
