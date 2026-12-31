package com.moneyview.fintech.upisdk;

import androidx.annotation.NonNull;

/**
 * Typed checked exception thrown/delivered by the Java UPI PSP SDK.
 */
public final class UpiSdkException extends Exception {
    private final String errorCode;
    private final boolean retryable;

    public UpiSdkException(@NonNull String errorCode, @NonNull String message, boolean retryable) {
        super(message);
        this.errorCode = errorCode;
        this.retryable = retryable;
    }

    @NonNull
    public String getErrorCode() {
        return errorCode;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
