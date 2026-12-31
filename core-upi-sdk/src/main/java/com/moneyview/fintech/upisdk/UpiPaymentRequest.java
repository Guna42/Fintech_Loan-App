package com.moneyview.fintech.upisdk;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable UPI payment request constructed via Java Builder pattern.
 * Enforces an idempotencyKey so retries never double-debit a customer's account.
 */
public final class UpiPaymentRequest {
    private final String idempotencyKey;
    private final String payerVpa;
    private final String payeeVpa;
    private final String payeeName;
    private final long amountPaise;
    private final String note;
    private final String mpinToken;

    private UpiPaymentRequest(Builder builder) {
        this.idempotencyKey = builder.idempotencyKey;
        this.payerVpa = builder.payerVpa;
        this.payeeVpa = builder.payeeVpa;
        this.payeeName = builder.payeeName;
        this.amountPaise = builder.amountPaise;
        this.note = builder.note;
        this.mpinToken = builder.mpinToken;
    }

    @NonNull
    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    @NonNull
    public String getPayerVpa() {
        return payerVpa;
    }

    @NonNull
    public String getPayeeVpa() {
        return payeeVpa;
    }

    @NonNull
    public String getPayeeName() {
        return payeeName;
    }

    public long getAmountPaise() {
        return amountPaise;
    }

    @Nullable
    public String getNote() {
        return note;
    }

    @NonNull
    public String getMpinToken() {
        return mpinToken;
    }

    public static final class Builder {
        private String idempotencyKey = UUID.randomUUID().toString();
        private String payerVpa = "user@moneyview";
        private String payeeVpa;
        private String payeeName = "Merchant";
        private long amountPaise;
        private String note = "UPI Payment";
        private String mpinToken;

        public Builder setIdempotencyKey(@NonNull String idempotencyKey) {
            this.idempotencyKey = Objects.requireNonNull(idempotencyKey);
            return this;
        }

        public Builder setPayerVpa(@NonNull String payerVpa) {
            this.payerVpa = Objects.requireNonNull(payerVpa);
            return this;
        }

        public Builder setPayeeVpa(@NonNull String payeeVpa) {
            this.payeeVpa = Objects.requireNonNull(payeeVpa);
            return this;
        }

        public Builder setPayeeName(@NonNull String payeeName) {
            this.payeeName = Objects.requireNonNull(payeeName);
            return this;
        }

        public Builder setAmountPaise(long amountPaise) {
            this.amountPaise = amountPaise;
            return this;
        }

        public Builder setNote(@Nullable String note) {
            this.note = note;
            return this;
        }

        public Builder setMpinToken(@NonNull String mpinToken) {
            this.mpinToken = Objects.requireNonNull(mpinToken);
            return this;
        }

        @NonNull
        public UpiPaymentRequest build() {
            if (payeeVpa == null || payeeVpa.trim().isEmpty()) {
                throw new IllegalArgumentException("payeeVpa is required");
            }
            if (amountPaise <= 0) {
                throw new IllegalArgumentException("amountPaise must be > 0");
            }
            if (mpinToken == null || mpinToken.length() < 4) {
                throw new IllegalArgumentException("Valid MPIN token is required");
            }
            return new UpiPaymentRequest(this);
        }
    }
}
