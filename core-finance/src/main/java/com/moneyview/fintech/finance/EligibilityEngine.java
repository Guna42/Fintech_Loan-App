package com.moneyview.fintech.finance;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Lending underwriting engine calculating FOIR (Fixed Obligation to Income Ratio),
 * max eligible personal loan limit, interest tier, and Earned Wage Access (EWA) limit.
 */
public final class EligibilityEngine {

    public enum EmploymentType {
        SALARIED,
        SELF_EMPLOYED
    }

    public static final class EligibilityResult {
        private final boolean eligible;
        private final String tierLabel;
        private final String lenderPartner;
        private final BigDecimal maxLoanAmount;
        private final BigDecimal maxAffordableEmi;
        private final BigDecimal recommendedAprPercent;
        private final BigDecimal processingFeePercent;
        private final BigDecimal foirUsedPercent;
        private final BigDecimal earnedWageLimit;
        private final String reason;

        public EligibilityResult(
                boolean eligible,
                String tierLabel,
                String lenderPartner,
                BigDecimal maxLoanAmount,
                BigDecimal maxAffordableEmi,
                BigDecimal recommendedAprPercent,
                BigDecimal processingFeePercent,
                BigDecimal foirUsedPercent,
                BigDecimal earnedWageLimit,
                String reason
        ) {
            this.eligible = eligible;
            this.tierLabel = tierLabel;
            this.lenderPartner = lenderPartner;
            this.maxLoanAmount = maxLoanAmount;
            this.maxAffordableEmi = maxAffordableEmi;
            this.recommendedAprPercent = recommendedAprPercent;
            this.processingFeePercent = processingFeePercent;
            this.foirUsedPercent = foirUsedPercent;
            this.earnedWageLimit = earnedWageLimit;
            this.reason = reason;
        }

        public boolean isEligible() {
            return eligible;
        }

        public String getTierLabel() {
            return tierLabel;
        }

        public String getLenderPartner() {
            return lenderPartner;
        }

        public BigDecimal getMaxLoanAmount() {
            return maxLoanAmount;
        }

        public BigDecimal getMaxAffordableEmi() {
            return maxAffordableEmi;
        }

        public BigDecimal getRecommendedAprPercent() {
            return recommendedAprPercent;
        }

        public BigDecimal getProcessingFeePercent() {
            return processingFeePercent;
        }

        public BigDecimal getFoirUsedPercent() {
            return foirUsedPercent;
        }

        public BigDecimal getEarnedWageLimit() {
            return earnedWageLimit;
        }

        public String getReason() {
            return reason;
        }
    }

    private static final BigDecimal MIN_SALARY_ELIGIBLE = new BigDecimal("15000");
    private static final BigDecimal MAX_LOAN_CAP = new BigDecimal("1000000");
    private static final BigDecimal MIN_LOAN_FLOOR = new BigDecimal("10000");
    private static final BigDecimal EWA_CAP = new BigDecimal("25000");
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private EligibilityEngine() {
    }

    public static EligibilityResult evaluate(
            BigDecimal monthlyIncome,
            BigDecimal existingMonthlyEmis,
            int creditScore,
            EmploymentType employmentType
    ) {
        Objects.requireNonNull(monthlyIncome, "monthlyIncome must not be null");
        Objects.requireNonNull(existingMonthlyEmis, "existingMonthlyEmis must not be null");
        Objects.requireNonNull(employmentType, "employmentType must not be null");

        if (monthlyIncome.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("monthlyIncome must be > 0");
        }
        if (existingMonthlyEmis.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("existingMonthlyEmis must be >= 0");
        }

        BigDecimal foirUsedPercent = existingMonthlyEmis
                .multiply(HUNDRED)
                .divide(monthlyIncome, MoneyUtils.CURRENCY_SCALE, MoneyUtils.BANKING_ROUNDING);

        BigDecimal ewaLimit = employmentType == EmploymentType.SALARIED
                ? MoneyUtils.scaleCurrency(monthlyIncome.multiply(new BigDecimal("0.35")).min(EWA_CAP))
                : BigDecimal.ZERO.setScale(2, MoneyUtils.BANKING_ROUNDING);

        if (monthlyIncome.compareTo(MIN_SALARY_ELIGIBLE) < 0) {
            return new EligibilityResult(
                    false,
                    "Ineligible",
                    "Whizdm Finance",
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    foirUsedPercent,
                    ewaLimit,
                    "Minimum monthly income of ₹15,000 is required."
            );
        }

        if (creditScore < 620) {
            return new EligibilityResult(
                    false,
                    "Score Too Low",
                    "Whizdm Finance",
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    foirUsedPercent,
                    ewaLimit,
                    "Credit score below 620 does not meet lending policy."
            );
        }

        BigDecimal foirCap = employmentType == EmploymentType.SALARIED
                ? new BigDecimal("0.55")
                : new BigDecimal("0.45");

        BigDecimal maxAllowedTotalObligation = monthlyIncome.multiply(foirCap);
        BigDecimal maxAffordableEmi = MoneyUtils.scaleCurrency(
                maxAllowedTotalObligation.subtract(existingMonthlyEmis)
        );

        if (maxAffordableEmi.compareTo(new BigDecimal("800")) < 0) {
            return new EligibilityResult(
                    false,
                    "High FOIR",
                    "Whizdm Finance",
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    foirUsedPercent,
                    ewaLimit,
                    "Existing EMIs exceed allowed FOIR threshold."
            );
        }

        String tier;
        String partner;
        BigDecimal rate;
        BigDecimal feePercent;

        if (creditScore >= 760) {
            tier = "Prime";
            partner = "Whizdm Finance (Direct)";
            rate = new BigDecimal("13.50");
            feePercent = new BigDecimal("2.00");
        } else if (creditScore >= 700) {
            tier = "Plus";
            partner = "IDFC First / Whizdm Co-Lend";
            rate = new BigDecimal("16.50");
            feePercent = new BigDecimal("2.50");
        } else {
            tier = "Starter";
            partner = "DMI Finance Partner";
            rate = new BigDecimal("21.00");
            feePercent = new BigDecimal("3.00");
        }

        // Convert max affordable EMI at 36-month tenure into present value loan principal.
        BigDecimal monthlyRate = rate.divide(new BigDecimal("1200"), 10, MoneyUtils.BANKING_ROUNDING);
        BigDecimal onePlusR = BigDecimal.ONE.add(monthlyRate);
        BigDecimal factor = onePlusR.pow(36);
        BigDecimal pvMultiplier = factor.subtract(BigDecimal.ONE)
                .divide(monthlyRate.multiply(factor), 10, MoneyUtils.BANKING_ROUNDING);

        BigDecimal rawMaxLoan = maxAffordableEmi.multiply(pvMultiplier);
        // Round down to nearest ₹5,000 multiple for clean product offers.
        BigDecimal fiveThousand = new BigDecimal("5000");
        BigDecimal roundedMaxLoan = rawMaxLoan
                .divide(fiveThousand, 0, RoundingMode.FLOOR)
                .multiply(fiveThousand)
                .min(MAX_LOAN_CAP);

        if (roundedMaxLoan.compareTo(MIN_LOAN_FLOOR) < 0) {
            return new EligibilityResult(
                    false,
                    "Low Capacity",
                    partner,
                    BigDecimal.ZERO,
                    maxAffordableEmi,
                    rate,
                    feePercent,
                    foirUsedPercent,
                    ewaLimit,
                    "Eligible amount is below minimum ticket size of ₹10,000."
            );
        }

        return new EligibilityResult(
                true,
                tier,
                partner,
                MoneyUtils.scaleCurrency(roundedMaxLoan),
                maxAffordableEmi,
                rate,
                feePercent,
                foirUsedPercent,
                ewaLimit,
                "Pre-approved based on FOIR and bureau profile."
        );
    }
}
