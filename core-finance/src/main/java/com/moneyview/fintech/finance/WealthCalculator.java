package com.moneyview.fintech.finance;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Pure Java calculations for 24K Digital Gold (with 3% GST) and Fixed Deposit
 * quarterly-compounding maturity projections.
 */
public final class WealthCalculator {

    private static final BigDecimal GOLD_GST_PERCENT = new BigDecimal("3.0");
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final MathContext MC = new MathContext(12, RoundingMode.HALF_EVEN);

    public static final class GoldPurchaseBreakdown {
        private final BigDecimal totalPayableInr;
        private final BigDecimal goldValueInr;
        private final BigDecimal gstInr;
        private final BigDecimal grams;

        public GoldPurchaseBreakdown(
                BigDecimal totalPayableInr,
                BigDecimal goldValueInr,
                BigDecimal gstInr,
                BigDecimal grams
        ) {
            this.totalPayableInr = totalPayableInr;
            this.goldValueInr = goldValueInr;
            this.gstInr = gstInr;
            this.grams = grams;
        }

        public BigDecimal getTotalPayableInr() {
            return totalPayableInr;
        }

        public BigDecimal getGoldValueInr() {
            return goldValueInr;
        }

        public BigDecimal getGstInr() {
            return gstInr;
        }

        public BigDecimal getGrams() {
            return grams;
        }
    }

    public static final class FdMaturityResult {
        private final BigDecimal principal;
        private final BigDecimal effectiveAnnualRatePercent;
        private final int tenureMonths;
        private final BigDecimal maturityAmount;
        private final BigDecimal interestEarned;

        public FdMaturityResult(
                BigDecimal principal,
                BigDecimal effectiveAnnualRatePercent,
                int tenureMonths,
                BigDecimal maturityAmount,
                BigDecimal interestEarned
        ) {
            this.principal = principal;
            this.effectiveAnnualRatePercent = effectiveAnnualRatePercent;
            this.tenureMonths = tenureMonths;
            this.maturityAmount = maturityAmount;
            this.interestEarned = interestEarned;
        }

        public BigDecimal getPrincipal() {
            return principal;
        }

        public BigDecimal getEffectiveAnnualRatePercent() {
            return effectiveAnnualRatePercent;
        }

        public int getTenureMonths() {
            return tenureMonths;
        }

        public BigDecimal getMaturityAmount() {
            return maturityAmount;
        }

        public BigDecimal getInterestEarned() {
            return interestEarned;
        }
    }

    private WealthCalculator() {
    }

    /**
     * Given total budget in INR (inclusive of 3% GST), calculates net gold value, GST,
     * and grams allocated at live 24K rate per gram.
     */
    public static GoldPurchaseBreakdown calculateGoldFromInr(
            BigDecimal totalBudgetInr,
            BigDecimal pricePerGramExclGst
    ) {
        Objects.requireNonNull(totalBudgetInr);
        Objects.requireNonNull(pricePerGramExclGst);
        if (totalBudgetInr.compareTo(BigDecimal.ZERO) <= 0 || pricePerGramExclGst.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount and gold price must be positive");
        }

        BigDecimal taxFactor = BigDecimal.ONE.add(GOLD_GST_PERCENT.divide(HUNDRED, MC)); // 1.03
        BigDecimal goldValue = MoneyUtils.scaleCurrency(totalBudgetInr.divide(taxFactor, MC));
        BigDecimal gst = MoneyUtils.scaleCurrency(totalBudgetInr.subtract(goldValue));
        BigDecimal grams = goldValue.divide(pricePerGramExclGst, 4, RoundingMode.DOWN);

        return new GoldPurchaseBreakdown(
                MoneyUtils.scaleCurrency(totalBudgetInr),
                goldValue,
                gst,
                grams
        );
    }

    /**
     * Computes INR proceeds when selling 24K digital gold at live sell rate.
     */
    public static BigDecimal calculateGoldSellValue(
            BigDecimal grams,
            BigDecimal sellPricePerGram
    ) {
        Objects.requireNonNull(grams);
        Objects.requireNonNull(sellPricePerGram);
        if (grams.compareTo(BigDecimal.ZERO) <= 0 || sellPricePerGram.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Grams and sell price must be positive");
        }
        return MoneyUtils.scaleCurrency(grams.multiply(sellPricePerGram, MC));
    }

    /**
     * Computes Indian bank/NBFC FD maturity using quarterly compounding:
     * A = P * (1 + r/4)^(4 * years)
     */
    public static FdMaturityResult calculateFdMaturity(
            BigDecimal principal,
            BigDecimal baseAnnualRatePercent,
            int tenureMonths,
            boolean isSeniorCitizen
    ) {
        Objects.requireNonNull(principal);
        Objects.requireNonNull(baseAnnualRatePercent);
        if (principal.compareTo(BigDecimal.ZERO) <= 0 || tenureMonths <= 0) {
            throw new IllegalArgumentException("Principal and tenure must be positive");
        }

        BigDecimal effectiveRate = isSeniorCitizen
                ? baseAnnualRatePercent.add(new BigDecimal("0.50"))
                : baseAnnualRatePercent;

        double r = effectiveRate.divide(HUNDRED, MC).doubleValue();
        double years = tenureMonths / 12.0;
        double maturityDouble = principal.doubleValue() * Math.pow(1.0 + (r / 4.0), 4.0 * years);

        BigDecimal maturity = MoneyUtils.scaleCurrency(BigDecimal.valueOf(maturityDouble));
        BigDecimal interest = MoneyUtils.scaleCurrency(maturity.subtract(principal));

        return new FdMaturityResult(
                MoneyUtils.scaleCurrency(principal),
                MoneyUtils.scaleCurrency(effectiveRate),
                tenureMonths,
                maturity,
                interest
        );
    }
}
