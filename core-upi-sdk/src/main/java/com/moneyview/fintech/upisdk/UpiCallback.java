package com.moneyview.fintech.upisdk;

import androidx.annotation.NonNull;

/**
 * Callback interface for async Java PSP/NPCI operations, designed to be bridged
 * cleanly into Kotlin Coroutines (suspendCancellableCoroutine / callbackFlow).
 */
public interface UpiCallback<T> {
    void onSuccess(@NonNull T result);

    void onError(@NonNull UpiSdkException error);
}
