package com.moneyview.fintech.upisdk;

import org.junit.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

public class UpiSdkClientTest {

    @Test
    public void duplicatePaymentWithSameIdempotencyKeyReturnsSameTxn() throws InterruptedException {
        UpiSdkClient client = new UpiSdkClient();
        String idemKey = "idem-test-001";

        UpiPaymentRequest request = new UpiPaymentRequest.Builder()
                .setIdempotencyKey(idemKey)
                .setPayeeVpa("swiggy@okicici")
                .setPayeeName("Swiggy")
                .setAmountPaise(49900)
                .setMpinToken("1234")
                .build();

        UpiTransactionResult first = invokeSync(client, request);
        UpiTransactionResult second = invokeSync(client, request);

        assertEquals(UpiTransactionState.SUCCESS, first.getState());
        assertEquals(first.getTransactionId(), second.getTransactionId());
        assertEquals(first.getRrn(), second.getRrn());
    }

    @Test
    public void deemedTransactionSettlesAfterStatusPolling() throws InterruptedException {
        UpiSdkClient client = new UpiSdkClient();
        UpiPaymentRequest request = new UpiPaymentRequest.Builder()
                .setPayeeVpa("deemed.merchant@okaxis")
                .setAmountPaise(10000)
                .setMpinToken("1234")
                .build();

        UpiTransactionResult initial = invokeSync(client, request);
        assertEquals(UpiTransactionState.DEEMED, initial.getState());

        UpiTransactionResult poll1 = pollSync(client, initial.getTransactionId());
        assertEquals(UpiTransactionState.DEEMED, poll1.getState());

        UpiTransactionResult poll2 = pollSync(client, initial.getTransactionId());
        assertEquals(UpiTransactionState.SUCCESS, poll2.getState());
    }

    private UpiTransactionResult invokeSync(UpiSdkClient client, UpiPaymentRequest req) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<UpiTransactionResult> ref = new AtomicReference<>();
        client.initiatePayment(req, new UpiCallback<UpiTransactionResult>() {
            @Override
            public void onSuccess(UpiTransactionResult result) {
                ref.set(result);
                latch.countDown();
            }

            @Override
            public void onError(UpiSdkException error) {
                latch.countDown();
            }
        });
        latch.await(5, TimeUnit.SECONDS);
        assertNotNull(ref.get());
        return ref.get();
    }

    private UpiTransactionResult pollSync(UpiSdkClient client, String txnId) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<UpiTransactionResult> ref = new AtomicReference<>();
        client.checkTransactionStatus(txnId, new UpiCallback<UpiTransactionResult>() {
            @Override
            public void onSuccess(UpiTransactionResult result) {
                ref.set(result);
                latch.countDown();
            }

            @Override
            public void onError(UpiSdkException error) {
                latch.countDown();
            }
        });
        latch.await(5, TimeUnit.SECONDS);
        assertNotNull(ref.get());
        return ref.get();
    }
}
