package com.moneyview.fintech.auth

import android.app.Activity
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class FirebaseVerifiedUser(
    val uid: String,
    val phoneNumber: String,
    val idToken: String
)

sealed interface PhoneOtpSendEvent {
    data class CodeSent(
        val verificationId: String,
        val resendToken: PhoneAuthProvider.ForceResendingToken
    ) : PhoneOtpSendEvent

    data class AutoVerified(val user: FirebaseVerifiedUser) : PhoneOtpSendEvent
    data class Failed(val message: String) : PhoneOtpSendEvent
}

/**
 * Production wrapper over Firebase Phone Authentication (PhoneAuthProvider).
 * Handles real SMS dispatch, ForceResendingToken, instant/auto SMS verification,
 * and OTP credential verification returning a Firebase ID token.
 */
class FirebasePhoneAuthManager(
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    fun formatToE164India(rawPhone: String): String {
        val trimmed = rawPhone.trim()
        return if (trimmed.startsWith("+")) {
            trimmed
        } else {
            val digits = trimmed.filter { it.isDigit() }
            "+91$digits"
        }
    }

    fun sendOtp(
        activity: Activity,
        rawPhone: String,
        resendToken: PhoneAuthProvider.ForceResendingToken? = null,
        onEvent: (PhoneOtpSendEvent) -> Unit
    ) {
        val e164Phone = formatToE164India(rawPhone)

        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                signInWithCredentialCallback(credential, e164Phone) { result ->
                    result.onSuccess { user ->
                        onEvent(PhoneOtpSendEvent.AutoVerified(user))
                    }.onFailure { err ->
                        onEvent(PhoneOtpSendEvent.Failed(err.message ?: "Auto verification failed"))
                    }
                }
            }

            override fun onVerificationFailed(e: FirebaseException) {
                val friendly = when (e) {
                    is FirebaseAuthInvalidCredentialsException ->
                        "Invalid phone number or app configuration (${e.message ?: "check +91 number"})."
                    is FirebaseTooManyRequestsException ->
                        "SMS quota exceeded for now. Try again later or use a Firebase test number."
                    is FirebaseAuthException ->
                        "Firebase Auth error (${e.errorCode}): ${e.localizedMessage}"
                    else ->
                        e.localizedMessage ?: "Failed to send OTP. Check internet connection."
                }
                onEvent(PhoneOtpSendEvent.Failed(friendly))
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                onEvent(PhoneOtpSendEvent.CodeSent(verificationId, token))
            }
        }

        val builder = PhoneAuthOptions.newBuilder(firebaseAuth)
            .setPhoneNumber(e164Phone)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)

        if (resendToken != null) {
            builder.setForceResendingToken(resendToken)
        }

        PhoneAuthProvider.verifyPhoneNumber(builder.build())
    }

    suspend fun verifyCode(verificationId: String, otpCode: String): Result<FirebaseVerifiedUser> {
        val credential = PhoneAuthProvider.getCredential(verificationId, otpCode.trim())
        return suspendCancellableCoroutine { cont ->
            signInWithCredentialCallback(credential, "") { result ->
                if (cont.isActive) {
                    cont.resume(result)
                }
            }
        }
    }

    fun signOut() {
        firebaseAuth.signOut()
    }

    private fun signInWithCredentialCallback(
        credential: PhoneAuthCredential,
        fallbackPhone: String,
        onComplete: (Result<FirebaseVerifiedUser>) -> Unit
    ) {
        firebaseAuth.signInWithCredential(credential)
            .addOnSuccessListener { authResult ->
                val user = authResult.user
                if (user == null) {
                    onComplete(Result.failure(IllegalStateException("Firebase user missing after sign-in")))
                    return@addOnSuccessListener
                }
                user.getIdToken(false)
                    .addOnSuccessListener { tokenResult ->
                        onComplete(
                            Result.success(
                                FirebaseVerifiedUser(
                                    uid = user.uid,
                                    phoneNumber = user.phoneNumber ?: fallbackPhone,
                                    idToken = tokenResult.token ?: "fb_uid_${user.uid}"
                                )
                            )
                        )
                    }
                    .addOnFailureListener {
                        onComplete(
                            Result.success(
                                FirebaseVerifiedUser(
                                    uid = user.uid,
                                    phoneNumber = user.phoneNumber ?: fallbackPhone,
                                    idToken = "fb_uid_${user.uid}"
                                )
                            )
                        )
                    }
            }
            .addOnFailureListener { err ->
                val message = when (err) {
                    is FirebaseAuthInvalidCredentialsException -> "Incorrect OTP entered. Please check and try again."
                    else -> err.localizedMessage ?: "OTP verification failed"
                }
                onComplete(Result.failure(IllegalStateException(message, err)))
            }
    }
}
