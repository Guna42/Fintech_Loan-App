package com.moneyview.fintech.upisdk;

/**
 * NPCI/PSP UPI Transaction lifecycle states.
 * DEEMED occurs when NPCI switches time out and final settlement requires status polling.
 */
public enum UpiTransactionState {
    INITIATED,
    PENDING,
    SUCCESS,
    FAILED,
    DEEMED
}
