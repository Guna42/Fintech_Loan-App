package com.moneyview.fintech.auth

import com.moneyview.fintech.BuildConfig
import com.moneyview.fintech.data.network.ApiTrafficEntry
import com.moneyview.fintech.data.network.ApiTrafficLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Real Indian (+91) SMS OTP client using 2Factor.in AUTOGEN & VERIFY REST APIs.
 * Reads TWOFACTOR_API_KEY from BuildConfig (populated from local.properties).
 */
class TwoFactorOtpService(
    private val apiTrafficLogger: ApiTrafficLogger
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun isConfigured(): Boolean = BuildConfig.TWOFACTOR_API_KEY.isNotBlank()

    fun normalizePhone(rawPhone: String): String {
        val digits = rawPhone.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "+91$digits"
            rawPhone.trim().startsWith("+") -> rawPhone.trim()
            else -> "+$digits"
        }
    }

    suspend fun sendSmsOtp(rawPhone: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = BuildConfig.TWOFACTOR_API_KEY.trim()
            require(apiKey.isNotEmpty()) {
                "TWOFACTOR_API_KEY missing in local.properties. Add your 2Factor.in key and rebuild."
            }

            val e164Phone = normalizePhone(rawPhone)
            val url = "https://2factor.in/API/V1/$apiKey/SMS/$e164Phone/AUTOGEN"
            val request = Request.Builder().url(url).get().build()

            val start = System.currentTimeMillis()
            httpClient.newCall(request).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                val duration = System.currentTimeMillis() - start
                apiTrafficLogger.record(
                    ApiTrafficEntry(
                        id = UUID.randomUUID().toString(),
                        method = "GET",
                        endpoint = "https://2factor.in/API/V1/***/SMS/$e164Phone/AUTOGEN",
                        statusCode = resp.code,
                        durationMs = duration,
                        idempotencyKey = null,
                        requestBody = "",
                        responseBody = bodyStr,
                        timeLabel = apiTrafficLogger.nowLabel()
                    )
                )

                val json = if (bodyStr.isNotBlank()) JSONObject(bodyStr) else JSONObject()
                val status = json.optString("Status", "")
                val details = json.optString("Details", "Failed to send SMS OTP")
                if (!resp.isSuccessful || !status.equals("Success", ignoreCase = true)) {
                    throw IllegalStateException("2Factor SMS error: $details")
                }
                details // session_id required for VERIFY
            }
        }
    }

    suspend fun verifySmsOtp(sessionId: String, otpCode: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = BuildConfig.TWOFACTOR_API_KEY.trim()
            require(apiKey.isNotEmpty()) {
                "TWOFACTOR_API_KEY missing in local.properties."
            }

            val cleanOtp = otpCode.trim()
            val url = "https://2factor.in/API/V1/$apiKey/SMS/VERIFY/$sessionId/$cleanOtp"
            val request = Request.Builder().url(url).get().build()

            val start = System.currentTimeMillis()
            httpClient.newCall(request).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                val duration = System.currentTimeMillis() - start
                apiTrafficLogger.record(
                    ApiTrafficEntry(
                        id = UUID.randomUUID().toString(),
                        method = "GET",
                        endpoint = "https://2factor.in/API/V1/***/SMS/VERIFY/${sessionId.take(8)}.../***",
                        statusCode = resp.code,
                        durationMs = duration,
                        idempotencyKey = null,
                        requestBody = "",
                        responseBody = bodyStr,
                        timeLabel = apiTrafficLogger.nowLabel()
                    )
                )

                val json = if (bodyStr.isNotBlank()) JSONObject(bodyStr) else JSONObject()
                val status = json.optString("Status", "")
                val details = json.optString("Details", "OTP verification failed")
                if (!resp.isSuccessful || !status.equals("Success", ignoreCase = true)) {
                    throw IllegalStateException(details)
                }
            }
        }
    }
}
