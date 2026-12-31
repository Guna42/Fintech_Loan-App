package com.moneyview.fintech.finance;

import org.junit.Test;

import java.math.BigDecimal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FinanceEngineTest {

    @Test
    public void emiScheduleClosesAtZeroWithoutPaiseDrift() {
        LoanQuote quote = EmiCalculator.generateLoanQuote(
                new BigDecimal("100000"),
                new BigDecimal("14.00"),
                12,
                new BigDecimal("2.00")
        );

        assertEquals(12, quote.getSchedule().size());
        EmiScheduleItem last = quote.getSchedule().get(11);
        assertEquals(new BigDecimal("0.00"), last.getClosingBalance());

        BigDecimal sumPrincipal = BigDecimal.ZERO;
        BigDecimal sumInterest = BigDecimal.ZERO;
        for (EmiScheduleItem item : quote.getSchedule()) {
            sumPrincipal = sumPrincipal.add(item.getPrincipalComponent());
            sumInterest = sumInterest.add(item.getInterestComponent());
        }

        assertEquals(new BigDecimal("100000.00"), MoneyUtils.scaleCurrency(sumPrincipal));
        assertEquals(quote.getTotalInterest(), MoneyUtils.scaleCurrency(sumInterest));
        assertTrue(quote.getEffectiveAprPercent().compareTo(quote.getAnnualInterestRatePercent()) > 0);
        // Processing fee 2% = 2000, GST 18% on 2000 = 360 -> net disbursed = 97640
        assertEquals(new BigDecimal("97640.00"), quote.getNetDisbursedAmount());
    }

    @Test
    public void zeroInterestLoanDividesEvenly() {
        BigDecimal emi = EmiCalculator.calculateMonthlyEmi(
                new BigDecimal("12000"),
                BigDecimal.ZERO,
                6
        );
        assertEquals(new BigDecimal("2000.00"), emi);
    }

    @Test
    public void eligibilityEngineRespectsFoirAndCreditScore() {
        EligibilityEngine.EligibilityResult prime = EligibilityEngine.evaluate(
                new BigDecimal("80000"),
                new BigDecimal("10000"),
                780,
                EligibilityEngine.EmploymentType.SALARIED
        );
        assertTrue(prime.isEligible());
        assertEquals("Prime", prime.getTierLabel());
        assertTrue(prime.getMaxLoanAmount().compareTo(new BigDecimal("500000")) >= 0);
        assertEquals(new BigDecimal("25000.00"), prime.getEarnedWageLimit());

        EligibilityEngine.EligibilityResult lowScore = EligibilityEngine.evaluate(
                new BigDecimal("80000"),
                new BigDecimal("0"),
                590,
                EligibilityEngine.EmploymentType.SALARIED
        );
        assertFalse(lowScore.isEligible());
    }

    @Test
    public void goldAndFdCalculationsAreAccurate() {
        WealthCalculator.GoldPurchaseBreakdown gold = WealthCalculator.calculateGoldFromInr(
                new BigDecimal("1030"),
                new BigDecimal("7500")
        );
        assertEquals(new BigDecimal("1000.00"), gold.getGoldValueInr());
        assertEquals(new BigDecimal("30.00"), gold.getGstInr());

        WealthCalculator.FdMaturityResult regularFd = WealthCalculator.calculateFdMaturity(
                new BigDecimal("100000"),
                new BigDecimal("8.00"),
                12,
                false
        );
        WealthCalculator.FdMaturityResult seniorFd = WealthCalculator.calculateFdMaturity(
                new BigDecimal("100000"),
                new BigDecimal("8.00"),
                12,
                true
        );
        assertTrue(seniorFd.getMaturityAmount().compareTo(regularFd.getMaturityAmount()) > 0);
    }

    @Test
    public void indianNumberingFormattingWorks() {
        assertEquals("₹1,25,000", MoneyUtils.formatInr(new BigDecimal("125000")));
        assertEquals("₹12,34,567.89", MoneyUtils.formatInrExact(new BigDecimal("1234567.89")));
    }
}
