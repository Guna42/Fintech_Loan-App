package com.moneyview.fintech.finance;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java financial math engine using BigDecimal for reducing-balance EMI,
 * full amortization schedule generation, and RBI KFS effective APR calculation.
 */
public final class EmiCalculator {

    private static final BigDecimal TWELVE_HUNDRED = new BigDecimal("1200");
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal GST_RATE_PERCENT = new BigDecimal("18");
    private static final MathContext MC = new MathContext(16, RoundingMode.HALF_EVEN);

    private EmiCalculator() {
    }

    /**
     * Computes reducing-balance monthly EMI:
     * EMI = P * r * (1 + r)^n / ((1 + r)^n - 1)
     */
    public static BigDecimal calculateMonthlyEmi(
            BigDecimal principal,
            BigDecimal annualInterestRatePercent,
            int tenureMonths
    ) {
        validateInputs(principal, annualInterestRatePercent, tenureMonths);

        if (annualInterestRatePercent.compareTo(BigDecimal.ZERO) == 0) {
            return principal.divide(BigDecimal.valueOf(tenureMonths), MoneyUtils.CURRENCY_SCALE, MoneyUtils.BANKING_ROUNDING);
        }

        BigDecimal monthlyRate = annualInterestRatePercent.divide(TWELVE_HUNDRED, MoneyUtils.CALC_SCALE, MoneyUtils.BANKING_ROUNDING);
        BigDecimal onePlusR = BigDecimal.ONE.add(monthlyRate, MC);
        BigDecimal factor = onePlusR.pow(tenureMonths, MC);

        BigDecimal numerator = principal.multiply(monthlyRate, MC).multiply(factor, MC);
        BigDecimal denominator = factor.subtract(BigDecimal.ONE, MC);

        return numerator.divide(denominator, MoneyUtils.CURRENCY_SCALE, MoneyUtils.BANKING_ROUNDING);
    }

    /**
     * Generates a complete RBI Key Fact Statement (KFS) quote with amortization schedule
     * where the final installment absorbs rounding so closing balance equals exactly 0.00.
     */
    public static LoanQuote generateLoanQuote(
            BigDecimal principal,
            BigDecimal annualInterestRatePercent,
            int tenureMonths,
            BigDecimal processingFeePercent
    ) {
        validateInputs(principal, annualInterestRatePercent, tenureMonths);
        Objects.requireNonNull(processingFeePercent, "processingFeePercent must not be null");
        if (processingFeePercent.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("processingFeePercent must be >= 0");
        }

        BigDecimal scaledPrincipal = MoneyUtils.scaleCurrency(principal);
        BigDecimal monthlyEmi = calculateMonthlyEmi(scaledPrincipal, annualInterestRatePercent, tenureMonths);
        BigDecimal monthlyRate = annualInterestRatePercent.divide(TWELVE_HUNDRED, MoneyUtils.CALC_SCALE, MoneyUtils.BANKING_ROUNDING);

        List<EmiScheduleItem> schedule = new ArrayList<>(tenureMonths);
        BigDecimal remainingPrincipal = scaledPrincipal;
        BigDecimal totalInterest = BigDecimal.ZERO;
        BigDecimal totalPayable = BigDecimal.ZERO;

        for (int month = 1; month <= tenureMonths; month++) {
            BigDecimal interest = MoneyUtils.scaleCurrency(remainingPrincipal.multiply(monthlyRate, MC));
            BigDecimal principalPaid;
            BigDecimal installmentEmi;

            if (month == tenureMonths) {
                // Final month settles exact remaining principal to avoid residual paise drift.
                principalPaid = remainingPrincipal;
                installmentEmi = principalPaid.add(interest);
                remainingPrincipal = BigDecimal.ZERO.setScale(MoneyUtils.CURRENCY_SCALE, MoneyUtils.BANKING_ROUNDING);
            } else {
                principalPaid = monthlyEmi.subtract(interest);
                if (principalPaid.compareTo(remainingPrincipal) > 0) {
                    principalPaid = remainingPrincipal;
                }
                installmentEmi = monthlyEmi;
                remainingPrincipal = MoneyUtils.scaleCurrency(remainingPrincipal.subtract(principalPaid));
            }

            totalInterest = totalInterest.add(interest);
            totalPayable = totalPayable.add(installmentEmi);
            schedule.add(new EmiScheduleItem(month, installmentEmi, principalPaid, interest, remainingPrincipal));
        }

        BigDecimal processingFee = MoneyUtils.scaleCurrency(
                scaledPrincipal.multiply(processingFeePercent).divide(HUNDRED, MoneyUtils.CALC_SCALE, MoneyUtils.BANKING_ROUNDING)
        );
        BigDecimal processingFeeGst = MoneyUtils.scaleCurrency(
                processingFee.multiply(GST_RATE_PERCENT).divide(HUNDRED, MoneyUtils.CALC_SCALE, MoneyUtils.BANKING_ROUNDING)
        );
        BigDecimal netDisbursed = MoneyUtils.scaleCurrency(
                scaledPrincipal.subtract(processingFee).subtract(processingFeeGst)
        );

        BigDecimal effectiveApr = calculateEffectiveAprPercent(netDisbursed, schedule);

        return new LoanQuote(
                scaledPrincipal,
                tenureMonths,
                MoneyUtils.scaleCurrency(annualInterestRatePercent),
                monthlyEmi,
                MoneyUtils.scaleCurrency(totalInterest),
                processingFee,
                processingFeeGst,
                netDisbursed,
                MoneyUtils.scaleCurrency(totalPayable),
                effectiveApr,
                schedule
        );
    }

    /**
     * Computes annualized Effective APR (%) using binary search IRR over net cash flows:
     * Net disbursed at t=0, followed by monthly EMI outflows at t=1..n.
     */
    public static BigDecimal calculateEffectiveAprPercent(
            BigDecimal netDisbursed,
            List<EmiScheduleItem> schedule
    ) {
        if (netDisbursed.compareTo(BigDecimal.ZERO) <= 0 || schedule.isEmpty()) {
            return BigDecimal.ZERO.setScale(MoneyUtils.CURRENCY_SCALE, MoneyUtils.BANKING_ROUNDING);
        }
        double target = netDisbursed.doubleValue();
        double low = 0.0;
        double high = 2.0; // Up to 200% monthly rate safety bound

        for (int iter = 0; iter < 80; iter++) {
            double mid = (low + high) / 2.0;
            double npv = 0.0;
            double discount = 1.0;
            for (int i = 0; i < schedule.size(); i++) {
                discount *= (1.0 + mid);
                npv += schedule.get(i).getEmiAmount().doubleValue() / discount;
            }
            if (npv > target) {
                low = mid;
            } else {
                high = mid;
            }
        }
        double annualApr = ((low + high) / 2.0) * 12.0 * 100.0;
        return BigDecimal.valueOf(annualApr).setScale(MoneyUtils.CURRENCY_SCALE, MoneyUtils.BANKING_ROUNDING);
    }

    private static void validateInputs(
            BigDecimal principal,
            BigDecimal annualInterestRatePercent,
            int tenureMonths
    ) {
        Objects.requireNonNull(principal, "principal must not be null");
        Objects.requireNonNull(annualInterestRatePercent, "annualInterestRatePercent must not be null");
        if (principal.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("principal must be positive");
        }
        if (annualInterestRatePercent.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("annualInterestRatePercent must be >= 0");
        }
        if (tenureMonths <= 0) {
            throw new IllegalArgumentException("tenureMonths must be positive");
        }
    }
}
