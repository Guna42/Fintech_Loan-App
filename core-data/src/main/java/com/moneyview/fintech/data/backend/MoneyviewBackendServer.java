package com.moneyview.fintech.data.backend;

import com.moneyview.fintech.finance.EligibilityEngine;
import com.moneyview.fintech.finance.EmiCalculator;
import com.moneyview.fintech.finance.LoanQuote;
import com.moneyview.fintech.finance.MoneyUtils;
import com.moneyview.fintech.finance.WealthCalculator;
import com.moneyview.fintech.upisdk.UpiCallback;
import com.moneyview.fintech.upisdk.UpiPaymentRequest;
import com.moneyview.fintech.upisdk.UpiSdkClient;
import com.moneyview.fintech.upisdk.UpiSdkException;
import com.moneyview.fintech.upisdk.UpiTransactionResult;
import com.moneyview.fintech.upisdk.UpiTransactionState;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;

/**
 * Real embedded HTTP/1.1 JSON REST backend server written in Java.
 * Runs locally on 127.0.0.1:<ephemeralPort> inside the app process so OkHttp makes
 * genuine TCP HTTP calls with dynamic OTP verification, server-side KFS/EMI math,
 * unified bank balance ledger, idempotency enforcement, and wealth booking.
 */
public final class MoneyviewBackendServer {

    private static final Pattern PHONE_PATTERN = Pattern.compile("^[0-9]{10}$");
    private static final Pattern PAN_PATTERN = Pattern.compile("^[A-Z]{5}[0-9]{4}[A-Z]$");

    private static final class OtpSession {
        final String otpCode;
        final long expiresAtEpochMs;
        int attemptsLeft;

        OtpSession(String otpCode, long expiresAtEpochMs, int attemptsLeft) {
            this.otpCode = otpCode;
            this.expiresAtEpochMs = expiresAtEpochMs;
            this.attemptsLeft = attemptsLeft;
        }
    }

    private static final class HttpReply {
        final int statusCode;
        final String statusText;
        final String jsonBody;

        HttpReply(int statusCode, String statusText, String jsonBody) {
            this.statusCode = statusCode;
            this.statusText = statusText;
            this.jsonBody = jsonBody;
        }
    }

    private final UpiSdkClient upiSdkClient;
    private final SecureRandom secureRandom = new SecureRandom();
    private final ExecutorService executor = Executors.newCachedThreadPool();

    private final Map<String, OtpSession> otpStore = new ConcurrentHashMap<>();
    private final Map<String, HttpReply> idempotencyCache = new ConcurrentHashMap<>();
    private final AtomicLong bankBalancePaise = new AtomicLong(25_000_00L); // ₹25,000.00 initial linked bank balance
    private final AtomicLong ewaUsedPaise = new AtomicLong(0L);
    private final AtomicLong goldGramsTenThousandths = new AtomicLong(0L);

    private ServerSocket serverSocket;
    private volatile boolean running = false;
    private volatile int port = -1;

    public MoneyviewBackendServer(UpiSdkClient upiSdkClient) {
        this.upiSdkClient = upiSdkClient;
    }

    public synchronized void start() {
        if (running) return;
        try {
            serverSocket = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
            port = serverSocket.getLocalPort();
            running = true;
            executor.execute(this::acceptLoop);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to start embedded Moneyview backend server", e);
        }
    }

    public synchronized void stop() {
        running = false;
        if (serverSocket != null) {
            try {
                serverSocket.close();
            } catch (IOException ignored) {
            }
        }
    }

    public String getBaseUrl() {
        if (!running) {
            start();
        }
        return "http://127.0.0.1:" + port;
    }

    public long getBankBalancePaise() {
        return bankBalancePaise.get();
    }

    public void syncStateFromLocalCache(long balancePaise, long ewaPaise, long goldTenThousandths) {
        bankBalancePaise.set(balancePaise);
        ewaUsedPaise.set(ewaPaise);
        goldGramsTenThousandths.set(goldTenThousandths);
    }

    public void resetUserLedger() {
        otpStore.clear();
        idempotencyCache.clear();
        bankBalancePaise.set(25_000_00L);
        ewaUsedPaise.set(0L);
        goldGramsTenThousandths.set(0L);
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket client = serverSocket.accept();
                executor.execute(() -> handleConnection(client));
            } catch (IOException e) {
                if (running) {
                    // Continue accepting unless stopped
                }
            }
        }
    }

    private void handleConnection(Socket socket) {
        try (Socket s = socket) {
            s.setSoTimeout(10_000);
            InputStream in = new BufferedInputStream(s.getInputStream());
            OutputStream out = s.getOutputStream();

            String requestLine = readLine(in);
            if (requestLine == null || requestLine.isEmpty()) {
                return;
            }
            String[] parts = requestLine.split(" ");
            String method = parts.length > 0 ? parts[0] : "GET";
            String rawPath = parts.length > 1 ? parts[1] : "/";
            int queryIdx = rawPath.indexOf('?');
            String path = queryIdx >= 0 ? rawPath.substring(0, queryIdx) : rawPath;

            Map<String, String> headers = new HashMap<>();
            int contentLength = 0;
            String headerLine;
            while ((headerLine = readLine(in)) != null && !headerLine.isEmpty()) {
                int colon = headerLine.indexOf(':');
                if (colon > 0) {
                    String name = headerLine.substring(0, colon).trim().toLowerCase(Locale.ROOT);
                    String val = headerLine.substring(colon + 1).trim();
                    headers.put(name, val);
                    if ("content-length".equals(name)) {
                        contentLength = Integer.parseInt(val);
                    }
                }
            }

            String body = "";
            if (contentLength > 0) {
                byte[] buf = in.readNBytes(contentLength);
                body = new String(buf, StandardCharsets.UTF_8);
            }

            HttpReply reply = routeRequest(method, path, headers, body);
            byte[] jsonBytes = reply.jsonBody.getBytes(StandardCharsets.UTF_8);
            String responseHeader = "HTTP/1.1 " + reply.statusCode + " " + reply.statusText + "\r\n"
                    + "Content-Type: application/json; charset=utf-8\r\n"
                    + "Content-Length: " + jsonBytes.length + "\r\n"
                    + "Connection: close\r\n\r\n";
            out.write(responseHeader.getBytes(StandardCharsets.UTF_8));
            out.write(jsonBytes);
            out.flush();
        } catch (Exception ignored) {
        }
    }

    private HttpReply routeRequest(String method, String path, Map<String, String> headers, String body) {
        try {
            String idemKey = headers.get("x-idempotency-key");
            if ("POST".equalsIgnoreCase(method) && idemKey != null && !idemKey.isEmpty()) {
                HttpReply cached = idempotencyCache.get(path + "::" + idemKey);
                if (cached != null) {
                    try {
                        JSONObject replayJson = new JSONObject(cached.jsonBody);
                        replayJson.put("idempotencyReplay", true);
                        replayJson.put("bankBalancePaise", bankBalancePaise.get());
                        return new HttpReply(cached.statusCode, cached.statusText, replayJson.toString());
                    } catch (Exception ignored) {
                        return cached;
                    }
                }
            }

            JSONObject reqJson = body.trim().isEmpty() ? new JSONObject() : new JSONObject(body);
            HttpReply reply;

            if ("POST".equalsIgnoreCase(method) && "/v1/auth/otp/send".equals(path)) {
                reply = handleSendOtp(reqJson);
            } else if ("POST".equalsIgnoreCase(method) && "/v1/auth/otp/verify".equals(path)) {
                reply = handleVerifyOtp(reqJson);
            } else if ("POST".equalsIgnoreCase(method) && "/v1/kyc/verify-pan".equals(path)) {
                reply = handleVerifyPan(reqJson);
            } else if ("GET".equalsIgnoreCase(method) && "/v1/account/summary".equals(path)) {
                reply = handleAccountSummary();
            } else if ("POST".equalsIgnoreCase(method) && "/v1/account/add-money".equals(path)) {
                reply = handleAddMoney(reqJson);
            } else if ("POST".equalsIgnoreCase(method) && "/v1/loans/disburse".equals(path)) {
                reply = handleLoanDisburse(reqJson);
            } else if ("POST".equalsIgnoreCase(method) && "/v1/ewa/withdraw".equals(path)) {
                reply = handleEwaWithdraw(reqJson);
            } else if ("POST".equalsIgnoreCase(method) && "/v1/upi/pay".equals(path)) {
                reply = handleUpiPay(reqJson, idemKey);
            } else if ("POST".equalsIgnoreCase(method) && "/v1/upi/status".equals(path)) {
                reply = handleUpiStatus(reqJson);
            } else if ("POST".equalsIgnoreCase(method) && "/v1/upi/receive".equals(path)) {
                reply = handleUpiReceive(reqJson);
            } else if ("POST".equalsIgnoreCase(method) && "/v1/wealth/gold/buy".equals(path)) {
                reply = handleGoldBuy(reqJson);
            } else if ("POST".equalsIgnoreCase(method) && "/v1/wealth/gold/sell".equals(path)) {
                reply = handleGoldSell(reqJson);
            } else if ("POST".equalsIgnoreCase(method) && "/v1/wealth/fd/book".equals(path)) {
                reply = handleFdBook(reqJson);
            } else if ("POST".equalsIgnoreCase(method) && "/v1/wealth/fd/withdraw".equals(path)) {
                reply = handleFdWithdraw(reqJson);
            } else {
                reply = error(404, "Not Found", "Unknown endpoint: " + path);
            }

            if ("POST".equalsIgnoreCase(method) && idemKey != null && !idemKey.isEmpty() && reply.statusCode < 500) {
                if (path.startsWith("/v1/loans/") || path.startsWith("/v1/ewa/") || path.startsWith("/v1/upi/pay")
                        || path.startsWith("/v1/wealth/") || path.startsWith("/v1/account/")) {
                    idempotencyCache.put(path + "::" + idemKey, reply);
                }
            }
            return reply;
        } catch (Exception e) {
            return error(400, "Bad Request", e.getMessage() != null ? e.getMessage() : "Malformed request");
        }
    }

    private HttpReply handleSendOtp(JSONObject req) throws Exception {
        String phone = req.optString("phone", "").trim();
        if (!PHONE_PATTERN.matcher(phone).matches()) {
            return error(422, "Unprocessable Entity", "Enter a valid 10-digit mobile number");
        }
        String otp = String.format(Locale.US, "%06d", 100000 + secureRandom.nextInt(900000));
        long expiresAt = System.currentTimeMillis() + 120_000L;
        otpStore.put(phone, new OtpSession(otp, expiresAt, 3));

        JSONObject res = new JSONObject();
        res.put("status", "SENT");
        res.put("phone", phone);
        res.put("expiresInSec", 120);
        res.put("otpCode", otp);
        res.put("smsText", "Moneyview Verification: Your OTP is " + otp + ". Valid for 2 minutes. Do not share.");
        return ok(res);
    }

    private HttpReply handleVerifyOtp(JSONObject req) throws Exception {
        String phone = req.optString("phone", "").trim();
        String otp = req.optString("otp", "").trim();

        OtpSession session = otpStore.get(phone);
        if (session == null) {
            return error(400, "Bad Request", "No active OTP found. Please request a new OTP.");
        }
        if (System.currentTimeMillis() > session.expiresAtEpochMs) {
            otpStore.remove(phone);
            return error(410, "Gone", "OTP expired. Please tap Resend OTP.");
        }
        if (session.attemptsLeft <= 0) {
            return error(429, "Too Many Requests", "Maximum attempts exceeded. Request a new OTP.");
        }
        if (!session.otpCode.equals(otp)) {
            session.attemptsLeft -= 1;
            return error(401, "Unauthorized",
                    "Incorrect OTP. " + session.attemptsLeft + " attempt(s) remaining.");
        }

        otpStore.remove(phone);
        JSONObject res = new JSONObject();
        res.put("status", "VERIFIED");
        res.put("token", "mv_jwt_" + UUID.randomUUID());
        res.put("userId", "usr_" + phone.substring(6));
        return ok(res);
    }

    private HttpReply handleVerifyPan(JSONObject req) throws Exception {
        String pan = req.optString("pan", "").trim().toUpperCase(Locale.ROOT);
        String fullName = req.optString("fullName", "").trim();
        long monthlyIncome = req.optLong("monthlyIncomeInr", 0L);
        long existingEmis = req.optLong("existingEmisInr", 0L);
        String empRaw = req.optString("employmentType", "SALARIED");

        if (fullName.length() < 2) {
            return error(422, "Unprocessable Entity", "Enter your full name as per PAN");
        }
        if (!PAN_PATTERN.matcher(pan).matches()) {
            return error(422, "Unprocessable Entity", "Invalid PAN format (example: ABCDE1234F)");
        }
        if (monthlyIncome <= 0) {
            return error(422, "Unprocessable Entity", "Monthly income must be greater than zero");
        }

        EligibilityEngine.EmploymentType empType = "SELF_EMPLOYED".equals(empRaw)
                ? EligibilityEngine.EmploymentType.SELF_EMPLOYED
                : EligibilityEngine.EmploymentType.SALARIED;
        int creditScore = computeBureauScore(pan, monthlyIncome, existingEmis);
        EligibilityEngine.EligibilityResult elig = EligibilityEngine.evaluate(
                BigDecimal.valueOf(monthlyIncome),
                BigDecimal.valueOf(existingEmis),
                creditScore,
                empType
        );

        JSONObject res = new JSONObject();
        res.put("status", "KYC_VERIFIED");
        res.put("maskedPan", pan.substring(0, 2) + "XXXXX" + pan.substring(7));
        res.put("creditScore", creditScore);
        res.put("eligible", elig.isEligible());
        res.put("tierLabel", elig.getTierLabel());
        res.put("lenderPartner", elig.getLenderPartner());
        res.put("maxLoanInr", elig.getMaxLoanAmount().longValue());
        res.put("bankBalancePaise", bankBalancePaise.get());
        return ok(res);
    }

    private HttpReply handleAccountSummary() throws Exception {
        JSONObject res = new JSONObject();
        res.put("bankName", "HDFC Bank ••4821");
        res.put("bankBalancePaise", bankBalancePaise.get());
        res.put("ewaUsedPaise", ewaUsedPaise.get());
        res.put("goldGramsTenThousandths", goldGramsTenThousandths.get());
        return ok(res);
    }

    private HttpReply handleAddMoney(JSONObject req) throws Exception {
        long amountPaise = req.optLong("amountPaise", 0L);
        if (amountPaise <= 0 || amountPaise > 50_000_000L) {
            return error(422, "Unprocessable Entity", "Enter an amount between ₹1 and ₹5,00,000");
        }
        long updated = bankBalancePaise.addAndGet(amountPaise);
        JSONObject res = new JSONObject();
        res.put("status", "CREDITED");
        res.put("creditedPaise", amountPaise);
        res.put("bankBalancePaise", updated);
        return ok(res);
    }

    private HttpReply handleLoanDisburse(JSONObject req) throws Exception {
        long principalInr = req.optLong("principalInr", 0L);
        int tenureMonths = req.optInt("tenureMonths", 12);
        BigDecimal rate = new BigDecimal(req.optString("annualRatePercent", "14.00"));
        BigDecimal feePercent = new BigDecimal(req.optString("processingFeePercent", "2.00"));
        String lender = req.optString("lenderPartner", "Whizdm Finance (Direct)");

        if (principalInr < 10_000L || tenureMonths <= 0) {
            return error(422, "Unprocessable Entity", "Minimum loan principal is ₹10,000");
        }

        LoanQuote quote = EmiCalculator.generateLoanQuote(
                BigDecimal.valueOf(principalInr),
                rate,
                tenureMonths,
                feePercent
        );
        long netDisbursedPaise = MoneyUtils.rupeesToPaise(quote.getNetDisbursedAmount());
        long updatedBalance = bankBalancePaise.addAndGet(netDisbursedPaise);
        String loanId = "MVLN-" + (100000 + secureRandom.nextInt(900000));

        JSONObject res = new JSONObject();
        res.put("loanId", loanId);
        res.put("lenderPartner", lender);
        res.put("principalPaise", MoneyUtils.rupeesToPaise(quote.getPrincipal()));
        res.put("netDisbursedPaise", netDisbursedPaise);
        res.put("monthlyEmiPaise", MoneyUtils.rupeesToPaise(quote.getMonthlyEmi()));
        res.put("effectiveAprPercent", quote.getEffectiveAprPercent().toPlainString());
        res.put("bankBalancePaise", updatedBalance);
        return ok(res);
    }

    private HttpReply handleEwaWithdraw(JSONObject req) throws Exception {
        long amountPaise = req.optLong("amountPaise", 0L);
        long maxLimitPaise = req.optLong("maxLimitPaise", 25_000_00L);
        if (amountPaise <= 0) {
            return error(422, "Unprocessable Entity", "Invalid EWA withdrawal amount");
        }
        synchronized (this) {
            if (ewaUsedPaise.get() + amountPaise > maxLimitPaise) {
                return error(422, "Unprocessable Entity", "Earned Wage Access limit exceeded");
            }
            ewaUsedPaise.addAndGet(amountPaise);
        }
        long updatedBalance = bankBalancePaise.addAndGet(amountPaise);
        JSONObject res = new JSONObject();
        res.put("status", "DISBURSED");
        res.put("ewaUsedPaise", ewaUsedPaise.get());
        res.put("bankBalancePaise", updatedBalance);
        return ok(res);
    }

    private HttpReply handleUpiPay(JSONObject req, String headerIdemKey) throws Exception {
        String payeeVpa = req.optString("payeeVpa", "").trim();
        String payeeName = req.optString("payeeName", "Merchant").trim();
        long amountPaise = req.optLong("amountPaise", 0L);
        String note = req.optString("note", "UPI Payment");
        String mpin = req.optString("mpin", "");
        String idemKey = req.optString("idempotencyKey", headerIdemKey != null ? headerIdemKey : UUID.randomUUID().toString());

        if (amountPaise <= 0) {
            return error(422, "Unprocessable Entity", "Payment amount must be > ₹0");
        }

        // Balance check before debiting unless explicit test-fail MPIN/VPA
        boolean isTestFail = "0000".equals(mpin) || "000000".equals(mpin)
                || payeeVpa.toLowerCase(Locale.ROOT).contains("fail");
        if (!isTestFail && bankBalancePaise.get() < amountPaise) {
            String txnId = "MVUPI" + (10000000 + secureRandom.nextInt(89999999));
            JSONObject insufficient = new JSONObject();
            insufficient.put("transactionId", txnId);
            insufficient.put("idempotencyKey", idemKey);
            insufficient.put("rrn", JSONObject.NULL);
            insufficient.put("state", UpiTransactionState.FAILED.name());
            insufficient.put("responseCode", "U30");
            insufficient.put("message", "Insufficient balance in HDFC Bank ••4821");
            insufficient.put("timestampEpochMs", System.currentTimeMillis());
            insufficient.put("bankBalancePaise", bankBalancePaise.get());
            return ok(insufficient);
        }

        UpiPaymentRequest sdkReq = new UpiPaymentRequest.Builder()
                .setIdempotencyKey(idemKey)
                .setPayerVpa("arjun@moneyview")
                .setPayeeVpa(payeeVpa)
                .setPayeeName(payeeName)
                .setAmountPaise(amountPaise)
                .setNote(note)
                .setMpinToken(mpin)
                .build();

        UpiTransactionResult result = awaitSdkPayment(sdkReq);
        if (result.getState() == UpiTransactionState.SUCCESS || result.getState() == UpiTransactionState.DEEMED) {
            bankBalancePaise.addAndGet(-amountPaise);
        }

        JSONObject res = toUpiJson(result);
        res.put("bankBalancePaise", bankBalancePaise.get());
        return ok(res);
    }

    private HttpReply handleUpiStatus(JSONObject req) throws Exception {
        String txnId = req.optString("transactionId", "").trim();
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<UpiTransactionResult> okRef = new AtomicReference<>();
        AtomicReference<UpiSdkException> errRef = new AtomicReference<>();
        upiSdkClient.checkTransactionStatus(txnId, new UpiCallback<UpiTransactionResult>() {
            @Override
            public void onSuccess(UpiTransactionResult result) {
                okRef.set(result);
                latch.countDown();
            }

            @Override
            public void onError(UpiSdkException error) {
                errRef.set(error);
                latch.countDown();
            }
        });
        latch.await(5, TimeUnit.SECONDS);
        if (errRef.get() != null) {
            return error(404, "Not Found", errRef.get().getMessage());
        }
        JSONObject res = toUpiJson(okRef.get());
        res.put("bankBalancePaise", bankBalancePaise.get());
        return ok(res);
    }

    private HttpReply handleUpiReceive(JSONObject req) throws Exception {
        long amountPaise = req.optLong("amountPaise", 0L);
        String senderVpa = req.optString("senderVpa", "friend@okicici");
        String senderName = req.optString("senderName", "Rahul Verma");
        if (amountPaise <= 0) {
            return error(422, "Unprocessable Entity", "Amount must be > ₹0");
        }
        long updated = bankBalancePaise.addAndGet(amountPaise);
        String txnId = "MVUPI" + (10000000 + secureRandom.nextInt(89999999));
        String rrn = String.valueOf(400000000000L + Math.abs(secureRandom.nextLong() % 90000000000L));

        JSONObject res = new JSONObject();
        res.put("transactionId", txnId);
        res.put("idempotencyKey", UUID.randomUUID().toString());
        res.put("rrn", rrn);
        res.put("senderVpa", senderVpa);
        res.put("senderName", senderName);
        res.put("state", UpiTransactionState.SUCCESS.name());
        res.put("responseCode", "00");
        res.put("message", "Received via UPI QR");
        res.put("timestampEpochMs", System.currentTimeMillis());
        res.put("bankBalancePaise", updated);
        return ok(res);
    }

    private HttpReply handleGoldBuy(JSONObject req) throws Exception {
        long amountPaise = req.optLong("amountPaise", 0L);
        BigDecimal livePrice = new BigDecimal(req.optString("livePricePerGram", "7645.50"));
        if (amountPaise <= 0) {
            return error(422, "Unprocessable Entity", "Amount must be > ₹0");
        }
        if (bankBalancePaise.get() < amountPaise) {
            return error(422, "Unprocessable Entity", "Insufficient bank balance for Gold purchase");
        }

        WealthCalculator.GoldPurchaseBreakdown breakdown = WealthCalculator.calculateGoldFromInr(
                MoneyUtils.paiseToRupees(amountPaise),
                livePrice
        );
        long addedTenThousandths = breakdown.getGrams().multiply(new BigDecimal("10000")).longValue();
        long updatedBalance = bankBalancePaise.addAndGet(-amountPaise);
        long totalGrams = goldGramsTenThousandths.addAndGet(addedTenThousandths);

        JSONObject res = new JSONObject();
        res.put("gramsPurchased", breakdown.getGrams().toPlainString());
        res.put("goldValueInr", breakdown.getGoldValueInr().toPlainString());
        res.put("gstInr", breakdown.getGstInr().toPlainString());
        res.put("addedGramsTenThousandths", addedTenThousandths);
        res.put("totalGramsTenThousandths", totalGrams);
        res.put("bankBalancePaise", updatedBalance);
        return ok(res);
    }

    private HttpReply handleGoldSell(JSONObject req) throws Exception {
        long gramsTenThousandths = req.optLong("gramsTenThousandths", 0L);
        BigDecimal sellPrice = new BigDecimal(req.optString("sellPricePerGram", "7410.00"));
        if (gramsTenThousandths <= 0) {
            return error(422, "Unprocessable Entity", "No gold balance available to sell");
        }
        synchronized (this) {
            if (gramsTenThousandths > goldGramsTenThousandths.get()) {
                return error(422, "Unprocessable Entity", "Insufficient digital gold balance");
            }
            goldGramsTenThousandths.addAndGet(-gramsTenThousandths);
        }
        BigDecimal grams = BigDecimal.valueOf(gramsTenThousandths).divide(new BigDecimal("10000"), 4, RoundingMode.DOWN);
        BigDecimal proceedsInr = WealthCalculator.calculateGoldSellValue(grams, sellPrice);
        long proceedsPaise = MoneyUtils.rupeesToPaise(proceedsInr);
        long updatedBalance = bankBalancePaise.addAndGet(proceedsPaise);

        JSONObject res = new JSONObject();
        res.put("soldGrams", grams.toPlainString());
        res.put("creditedPaise", proceedsPaise);
        res.put("totalGramsTenThousandths", goldGramsTenThousandths.get());
        res.put("bankBalancePaise", updatedBalance);
        return ok(res);
    }

    private HttpReply handleFdBook(JSONObject req) throws Exception {
        String bankName = req.optString("bankName", "Unity Small Finance Bank");
        long principalPaise = req.optLong("principalPaise", 0L);
        BigDecimal baseRate = new BigDecimal(req.optString("baseRatePercent", "9.00"));
        int tenureMonths = req.optInt("tenureMonths", 12);
        boolean senior = req.optBoolean("seniorCitizen", false);

        if (principalPaise < 1000_00L) {
            return error(422, "Unprocessable Entity", "Minimum FD amount is ₹1,000");
        }
        if (bankBalancePaise.get() < principalPaise) {
            return error(422, "Unprocessable Entity", "Insufficient bank balance to book FD");
        }

        WealthCalculator.FdMaturityResult maturity = WealthCalculator.calculateFdMaturity(
                MoneyUtils.paiseToRupees(principalPaise),
                baseRate,
                tenureMonths,
                senior
        );
        long updatedBalance = bankBalancePaise.addAndGet(-principalPaise);
        String fdId = "MVFD-" + (100000 + secureRandom.nextInt(900000));

        JSONObject res = new JSONObject();
        res.put("fdId", fdId);
        res.put("bankName", bankName);
        res.put("principalPaise", principalPaise);
        res.put("effectiveRatePercent", maturity.getEffectiveAnnualRatePercent().toPlainString());
        res.put("tenureMonths", tenureMonths);
        res.put("maturityPaise", MoneyUtils.rupeesToPaise(maturity.getMaturityAmount()));
        res.put("interestEarnedPaise", MoneyUtils.rupeesToPaise(maturity.getInterestEarned()));
        res.put("bankBalancePaise", updatedBalance);
        return ok(res);
    }

    private HttpReply handleFdWithdraw(JSONObject req) throws Exception {
        long payoutPaise = req.optLong("payoutPaise", 0L);
        if (payoutPaise <= 0) {
            return error(422, "Unprocessable Entity", "Invalid FD withdrawal amount");
        }
        long updatedBalance = bankBalancePaise.addAndGet(payoutPaise);
        JSONObject res = new JSONObject();
        res.put("status", "LIQUIDATED");
        res.put("creditedPaise", payoutPaise);
        res.put("bankBalancePaise", updatedBalance);
        return ok(res);
    }

    private UpiTransactionResult awaitSdkPayment(UpiPaymentRequest sdkReq) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<UpiTransactionResult> okRef = new AtomicReference<>();
        AtomicReference<UpiSdkException> errRef = new AtomicReference<>();
        upiSdkClient.initiatePayment(sdkReq, new UpiCallback<UpiTransactionResult>() {
            @Override
            public void onSuccess(UpiTransactionResult result) {
                okRef.set(result);
                latch.countDown();
            }

            @Override
            public void onError(UpiSdkException error) {
                errRef.set(error);
                latch.countDown();
            }
        });
        latch.await(5, TimeUnit.SECONDS);
        if (errRef.get() != null) {
            throw errRef.get();
        }
        return okRef.get();
    }

    private static JSONObject toUpiJson(UpiTransactionResult r) throws Exception {
        JSONObject obj = new JSONObject();
        obj.put("transactionId", r.getTransactionId());
        obj.put("idempotencyKey", r.getIdempotencyKey());
        obj.put("rrn", r.getRrn() != null ? r.getRrn() : JSONObject.NULL);
        obj.put("state", r.getState().name());
        obj.put("responseCode", r.getResponseCode());
        obj.put("message", r.getMessage());
        obj.put("timestampEpochMs", r.getTimestampEpochMs());
        return obj;
    }

    private static int computeBureauScore(String pan, long monthlyIncome, long existingEmis) {
        int hash = Math.abs(pan.hashCode()) % 45;
        int base = monthlyIncome >= 60_000L ? 755 : 705;
        int penalty = existingEmis > monthlyIncome / 2 ? 45 : 0;
        return Math.min(850, Math.max(630, base + hash - penalty));
    }

    private static HttpReply ok(JSONObject json) {
        return new HttpReply(200, "OK", json.toString());
    }

    private static HttpReply error(int code, String statusText, String message) {
        try {
            JSONObject obj = new JSONObject();
            obj.put("error", message);
            return new HttpReply(code, statusText, obj.toString());
        } catch (Exception e) {
            return new HttpReply(code, statusText, "{\"error\":\"Request failed\"}");
        }
    }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') break;
            if (b != '\r') baos.write(b);
        }
        if (b == -1 && baos.size() == 0) return null;
        return baos.toString(StandardCharsets.UTF_8);
    }
}
