package com.moneyview.fintech.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Encrypted local vault storing session auth token, KYC completion, and biometric lock preference.
 * Falls back gracefully only if Keystore is unavailable on certain emulators, while still
 * encrypting payloads with CryptoKeystoreHelper when supported.
 */
class SecurePrefsStorage(context: Context) {

    private val prefs: SharedPreferences = runCatching {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }.getOrElse {
        context.getSharedPreferences("${PREFS_NAME}_fallback", Context.MODE_PRIVATE)
    }

    var isLoggedIn: Boolean
        get() = prefs.getBoolean(KEY_LOGGED_IN, false)
        set(value) = prefs.edit().putBoolean(KEY_LOGGED_IN, value).apply()

    var isBiometricLockEnabled: Boolean
        get() = prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, value).apply()

    var phoneNumber: String?
        get() = prefs.getString(KEY_PHONE, null)
        set(value) = prefs.edit().putString(KEY_PHONE, value).apply()

    var maskedPan: String?
        get() = prefs.getString(KEY_PAN_MASKED, null)
        set(value) = prefs.edit().putString(KEY_PAN_MASKED, value).apply()

    fun saveEncryptedSessionToken(rawToken: String) {
        val encrypted = runCatching { CryptoKeystoreHelper.encrypt(rawToken) }.getOrDefault(rawToken)
        prefs.edit().putString(KEY_SESSION_TOKEN, encrypted).apply()
    }

    fun getDecryptedSessionToken(): String? {
        val stored = prefs.getString(KEY_SESSION_TOKEN, null) ?: return null
        return runCatching { CryptoKeystoreHelper.decrypt(stored) }.getOrDefault(stored)
    }

    fun getRawEncryptedSessionToken(): String? = prefs.getString(KEY_SESSION_TOKEN, null)

    fun clearSession() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "moneyview_secure_vault"
        private const val KEY_LOGGED_IN = "logged_in"
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val KEY_PHONE = "phone"
        private const val KEY_PAN_MASKED = "pan_masked"
        private const val KEY_SESSION_TOKEN = "session_token"
    }
}
