package com.moneyview.fintech.data.network

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import okio.Buffer
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

data class ApiTrafficEntry(
    val id: String,
    val method: String,
    val endpoint: String,
    val statusCode: Int,
    val durationMs: Long,
    val idempotencyKey: String?,
    val requestBody: String,
    val responseBody: String,
    val timeLabel: String
)

/**
 * Shared network connectivity simulator so users/interviewers can toggle offline mode
 * at runtime and observe graceful offline-first Room caching + retry behavior.
 */
class NetworkSimulationController {
    private val _isOffline = MutableStateFlow(false)
    val isOffline: StateFlow<Boolean> = _isOffline.asStateFlow()

    fun setOffline(offline: Boolean) {
        _isOffline.value = offline
    }

    fun toggleOffline() {
        _isOffline.value = !_isOffline.value
    }
}

class ApiTrafficLogger {
    private val _logs = MutableStateFlow<List<ApiTrafficEntry>>(emptyList())
    val logs: StateFlow<List<ApiTrafficEntry>> = _logs.asStateFlow()

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    fun record(entry: ApiTrafficEntry) {
        _logs.update { current -> (listOf(entry) + current).take(30) }
    }

    fun nowLabel(): String = timeFormat.format(Date())
}

/**
 * Attaches an X-Idempotency-Key header to every mutating POST request if absent.
 */
class IdempotencyInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        if (original.method.equals("POST", ignoreCase = true) &&
            original.header("X-Idempotency-Key") == null
        ) {
            val updated = original.newBuilder()
                .header("X-Idempotency-Key", UUID.randomUUID().toString())
                .build()
            return chain.proceed(updated)
        }
        return chain.proceed(original)
    }
}

/**
 * Simulates airplane/offline mode cleanly before real TCP requests hit MoneyviewBackendServer.
 */
class OfflineSimulationInterceptor(
    private val controller: NetworkSimulationController
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        if (controller.isOffline.value) {
            throw IOException("Network offline (simulated). Data served from Room cache.")
        }
        return chain.proceed(chain.request())
    }
}

/**
 * Captures real HTTP request/response traffic for the in-app API Inspector drawer.
 */
class ApiTrafficInterceptor(
    private val logger: ApiTrafficLogger
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val reqBodyStr = request.body?.let { body ->
            Buffer().use { buffer ->
                body.writeTo(buffer)
                buffer.readUtf8()
            }
        } ?: ""

        val start = System.currentTimeMillis()
        val response = chain.proceed(request)
        val duration = System.currentTimeMillis() - start

        val rawBody = response.body
        val mediaType = rawBody?.contentType()
        val respBytes = rawBody?.bytes() ?: ByteArray(0)
        val respStr = String(respBytes)

        logger.record(
            ApiTrafficEntry(
                id = UUID.randomUUID().toString(),
                method = request.method,
                endpoint = request.url.encodedPath,
                statusCode = response.code,
                durationMs = duration,
                idempotencyKey = request.header("X-Idempotency-Key"),
                requestBody = reqBodyStr,
                responseBody = respStr,
                timeLabel = logger.nowLabel()
            )
        )

        return response.newBuilder()
            .body(respBytes.toResponseBody(mediaType))
            .build()
    }
}

object FintechHttpClientFactory {
    fun create(
        controller: NetworkSimulationController,
        trafficLogger: ApiTrafficLogger = ApiTrafficLogger()
    ): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        return OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .addInterceptor(OfflineSimulationInterceptor(controller))
            .addInterceptor(IdempotencyInterceptor())
            .addInterceptor(ApiTrafficInterceptor(trafficLogger))
            .addInterceptor(logging)
            .build()
    }
}
