package com.moneyview.fintech.upisdk;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Objects;

/**
 * Immutable result returned by the Java PSP/NPCI SDK.
 */
public final class UpiTransactionResult {
    private final String transactionId;
    private final String idempotencyKey;
    private final String rrn;
    private final UpiTransactionState state;
    private final String responseCode;
    private final String message;
    private final long timestampEpochMs;

    public UpiTransactionResult(
            @NonNull String transactionId,
            @NonNull String idempotencyKey,
            @Nullable String rrn,
            @NonNull UpiTransactionState state,
            @NonNull String responseCode,
            @NonNull String message,
            long timestampEpochMs
    ) {
        this.transactionId = Objects.requireNonNull(transactionId);
        this.idempotencyKey = Objects.requireNonNull(idempotencyKey);
        this.rrn = rrn;
        this.state = Objects.requireNonNull(state);
        this.responseCode = Objects.requireNonNull(responseCode);
        this.message = Objects.requireNonNull(message);
        this.timestampEpochMs = timestampEpochMs;
    }

    @NonNull
    public String getTransactionId() {
        return transactionId;
    }

    @NonNull
    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    @Nullable
    public String getRrn() {
        return rrn;
    }

    @NonNull
    public UpiTransactionState getState() {
        return state;
    }

    @NonNull
    public String getResponseCode() {
        return responseCode;
    }

    @NonNull
    public String getMessage() {
        return message;
    }

    public long getTimestampEpochMs() {
        return timestampEpochMs;
    }
}
