package com.moneyview.fintech.security;

import android.app.Activity;
import android.view.WindowManager;

import androidx.annotation.NonNull;

/**
 * Prevents screenshots, screen recording, and recent-apps preview thumbnails on
 * sensitive fintech screens (MPIN entry, PAN/Aadhaar KYC, KFS secrets).
 */
public final class ScreenSecurityHelper {

    private ScreenSecurityHelper() {
    }

    public static void enableScreenProtection(@NonNull Activity activity) {
        activity.getWindow().setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
        );
    }

    public static void disableScreenProtection(@NonNull Activity activity) {
        activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }
}
