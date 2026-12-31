package com.moneyview.fintech.upisdk;

import androidx.annotation.NonNull;

import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

/**
 * Mock NPCI / PSP Java SDK simulating real-world UPI integration:
 * - Callback-based async execution on an internal SDK ExecutorService
 * - Idempotency cache keyed by idempotencyKey to prevent duplicate debits
 * - VPA verification & deterministic test triggers:
 *      - VPA containing "fail"   -> FAILED (U30 - Insufficient Funds / Debit Failed)
 *      - VPA containing "deemed" -> DEEMED initially, settles to SUCCESS on status poll
 *      - MPIN "0000"             -> Invalid MPIN failure
 * - Cancelable task handles for coroutine cancellation interop
 */
public final class UpiSdkClient {

    public interface Cancellable {
        void cancel();
    }

    public interface UpiStateListener {
        void onStateChanged(@NonNull UpiTransactionState state, @NonNull String statusDetail);

        void onCompleted(@NonNull UpiTransactionResult result);

        void onError(@NonNull UpiSdkException error);
    }

    public static final class VpaDetails {
        private final String vpa;
        private final String verifiedName;
        private final String bankHandle;

        public VpaDetails(@NonNull String vpa, @NonNull String verifiedName, @NonNull String bankHandle) {
            this.vpa = vpa;
            this.verifiedName = verifiedName;
            this.bankHandle = bankHandle;
        }

        @NonNull
        public String getVpa() {
            return vpa;
        }

        @NonNull
        public String getVerifiedName() {
            return verifiedName;
        }

        @NonNull
        public String getBankHandle() {
            return bankHandle;
        }
    }

    private static final Pattern VPA_PATTERN =
            Pattern.compile("^[a-zA-Z0-9._-]{2,256}@[a-zA-Z]{2,64}$");

    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final Map<String, UpiTransactionResult> idempotencyStore = new ConcurrentHashMap<>();
    private final Map<String, UpiTransactionResult> txnStore = new ConcurrentHashMap<>();
    private final Map<String, Integer> pollCounts = new ConcurrentHashMap<>();
    private final Random random = new Random();
    private volatile boolean simulateNetworkOffline = false;

    public void setSimulateNetworkOffline(boolean offline) {
        this.simulateNetworkOffline = offline;
    }

    public boolean isSimulateNetworkOffline() {
        return simulateNetworkOffline;
    }

    @NonNull
    public Cancellable validateVpa(
            @NonNull String vpa,
            @NonNull UpiCallback<VpaDetails> callback
    ) {
        final boolean[] cancelled = {false};
        executor.execute(() -> {
            sleepQuietly(250);
            if (cancelled[0]) return;

            if (simulateNetworkOffline) {
                callback.onError(new UpiSdkException("NET_OFFLINE", "No internet connection while verifying VPA", true));
                return;
            }

            String normalized = vpa.trim().toLowerCase(Locale.ROOT);
            if (!VPA_PATTERN.matcher(normalized).matches()) {
                callback.onError(new UpiSdkException("INVALID_VPA", "Enter a valid UPI ID (e.g. name@okaxis)", false));
                return;
            }

            String[] parts = normalized.split("@");
            String handle = parts[1];
            String displayName = deriveNameFromVpa(parts[0]);
            callback.onSuccess(new VpaDetails(normalized, displayName, handle.toUpperCase(Locale.ROOT)));
        });
        return () -> cancelled[0] = true;
    }

    /**
     * Emits real-time lifecycle state transitions (INITIATED -> PENDING) via Java callback
     * before resolving final settlement, designed for Kotlin callbackFlow bridging.
     */
    @NonNull
    public Cancellable initiatePaymentStream(
            @NonNull UpiPaymentRequest request,
            @NonNull UpiStateListener listener
    ) {
        final boolean[] cancelled = {false};
        executor.execute(() -> {
            if (cancelled[0]) return;
            listener.onStateChanged(
                    UpiTransactionState.INITIATED,
                    "Signed UPI payload • Key: " + request.getIdempotencyKey().substring(0, Math.min(8, request.getIdempotencyKey().length()))
            );
            sleepQuietly(350);
            if (cancelled[0]) return;

            if (simulateNetworkOffline) {
                listener.onError(new UpiSdkException("NET_OFFLINE", "Network unavailable. Retry safely with same idempotency key.", true));
                return;
            }

            listener.onStateChanged(
                    UpiTransactionState.PENDING,
                    "Submitted to NPCI Switch • Awaiting remitter bank ACK"
            );
            sleepQuietly(400);
            if (cancelled[0]) return;

            initiatePayment(request, new UpiCallback<UpiTransactionResult>() {
                @Override
                public void onSuccess(@NonNull UpiTransactionResult result) {
                    if (!cancelled[0]) listener.onCompleted(result);
                }

                @Override
                public void onError(@NonNull UpiSdkException error) {
                    if (!cancelled[0]) listener.onError(error);
                }
            });
        });
        return () -> cancelled[0] = true;
    }

    @NonNull
    public Cancellable initiatePayment(
            @NonNull UpiPaymentRequest request,
            @NonNull UpiCallback<UpiTransactionResult> callback
    ) {
        final boolean[] cancelled = {false};
        executor.execute(() -> {
            sleepQuietly(550);
            if (cancelled[0]) return;

            if (simulateNetworkOffline) {
                callback.onError(new UpiSdkException("NET_OFFLINE", "Network unavailable. Retry safely with same idempotency key.", true));
                return;
            }

            // Idempotency check: return cached transaction result without re-debiting.
            UpiTransactionResult existing = idempotencyStore.get(request.getIdempotencyKey());
            if (existing != null) {
                callback.onSuccess(existing);
                return;
            }

            long now = System.currentTimeMillis();
            String txnId = "MVUPI" + (10000000 + random.nextInt(89999999));
            String rrn = String.valueOf(400000000000L + Math.abs(random.nextLong() % 90000000000L));
            String lowerPayee = request.getPayeeVpa().toLowerCase(Locale.ROOT);

            UpiTransactionResult result;
            if ("0000".equals(request.getMpinToken()) || "000000".equals(request.getMpinToken())) {
                result = new UpiTransactionResult(
                        txnId,
                        request.getIdempotencyKey(),
                        null,
                        UpiTransactionState.FAILED,
                        "ZM",
                        "Invalid MPIN entered. Transaction declined.",
                        now
                );
            } else if (lowerPayee.contains("fail")) {
                result = new UpiTransactionResult(
                        txnId,
                        request.getIdempotencyKey(),
                        rrn,
                        UpiTransactionState.FAILED,
                        "U30",
                        "Debit failed at remitter bank. Any hold will auto-reverse.",
                        now
                );
            } else if (lowerPayee.contains("deemed") || lowerPayee.contains("pending")) {
                result = new UpiTransactionResult(
                        txnId,
                        request.getIdempotencyKey(),
                        rrn,
                        UpiTransactionState.DEEMED,
                        "U69",
                        "Awaiting NPCI settlement confirmation. Checking status...",
                        now
                );
                pollCounts.put(txnId, 0);
            } else {
                result = new UpiTransactionResult(
                        txnId,
                        request.getIdempotencyKey(),
                        rrn,
                        UpiTransactionState.SUCCESS,
                        "00",
                        "Payment successful",
                        now
                );
            }

            idempotencyStore.put(request.getIdempotencyKey(), result);
            txnStore.put(txnId, result);
            callback.onSuccess(result);
        });
        return () -> cancelled[0] = true;
    }

    @NonNull
    public Cancellable checkTransactionStatus(
            @NonNull String transactionId,
            @NonNull UpiCallback<UpiTransactionResult> callback
    ) {
        final boolean[] cancelled = {false};
        executor.execute(() -> {
            sleepQuietly(650);
            if (cancelled[0]) return;

            if (simulateNetworkOffline) {
                callback.onError(new UpiSdkException("NET_OFFLINE", "Cannot reach PSP switch while offline", true));
                return;
            }

            UpiTransactionResult current = txnStore.get(transactionId);
            if (current == null) {
                callback.onError(new UpiSdkException("TXN_NOT_FOUND", "Unknown UPI transaction reference", false));
                return;
            }

            if (current.getState() == UpiTransactionState.DEEMED || current.getState() == UpiTransactionState.PENDING) {
                int count = pollCounts.getOrDefault(transactionId, 0) + 1;
                pollCounts.put(transactionId, count);
                if (count >= 2) {
                    UpiTransactionResult settled = new UpiTransactionResult(
                            current.getTransactionId(),
                            current.getIdempotencyKey(),
                            current.getRrn(),
                            UpiTransactionState.SUCCESS,
                            "00",
                            "Settlement confirmed by NPCI switch",
                            System.currentTimeMillis()
                    );
                    txnStore.put(transactionId, settled);
                    idempotencyStore.put(current.getIdempotencyKey(), settled);
                    callback.onSuccess(settled);
                    return;
                }
            }
            callback.onSuccess(current);
        });
        return () -> cancelled[0] = true;
    }

    private static String deriveNameFromVpa(String prefix) {
        String cleaned = prefix.replace('.', ' ').replace('_', ' ').replace('-', ' ');
        String[] words = cleaned.split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            if (!w.isEmpty()) {
                if (sb.length() > 0) sb.append(' ');
                sb.append(Character.toUpperCase(w.charAt(0)));
                if (w.length() > 1) {
                    sb.append(w.substring(1));
                }
            }
        }
        return sb.length() == 0 ? "Verified Payee" : sb.toString();
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }
}
