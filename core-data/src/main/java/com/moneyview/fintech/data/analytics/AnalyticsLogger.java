package com.moneyview.fintech.data.analytics;

import androidx.annotation.NonNull;

import java.util.Map;

/**
 * Legacy/shared Java Analytics contract implemented by Kotlin feature trackers.
 */
public interface AnalyticsLogger {
    void logEvent(@NonNull String eventName, @NonNull Map<String, String> properties);
}
