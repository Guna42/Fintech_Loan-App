package com.moneyview.fintech.data.analytics

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AnalyticsEventRecord(
    val name: String,
    val properties: Map<String, String>,
    val formattedTime: String
)

/**
 * Kotlin implementation of Java AnalyticsLogger tracking lending & UPI funnels.
 */
class FintechAnalyticsTracker : AnalyticsLogger {

    private val _events = MutableStateFlow<List<AnalyticsEventRecord>>(emptyList())
    val events: StateFlow<List<AnalyticsEventRecord>> = _events.asStateFlow()

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    override fun logEvent(eventName: String, properties: Map<String, String>) {
        val record = AnalyticsEventRecord(
            name = eventName,
            properties = properties,
            formattedTime = timeFormat.format(Date())
        )
        _events.update { current -> (listOf(record) + current).take(50) }
    }

    fun trackScreen(screenName: String) {
        logEvent("screen_view", mapOf("screen" to screenName))
    }
}
