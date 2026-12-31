package com.moneyview.fintech.upisdk;

import androidx.annotation.NonNull;

/**
 * Java callback contract representing NPCI Common Library MPIN verification challenge.
 */
public interface MpinChallengeCallback {
    void onChallengeStarted(@NonNull String transactionId);

    void onMpinValidated(@NonNull String encryptedPinBlock);

    void onChallengeFailed(@NonNull String reason);
}
