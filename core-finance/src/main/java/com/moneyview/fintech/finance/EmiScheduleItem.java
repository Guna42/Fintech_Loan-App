package com.moneyview.fintech.finance;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Single monthly row in a reducing-balance EMI amortization schedule.
 */
public final class EmiScheduleItem {
    private final int monthNumber;
    private final BigDecimal emiAmount;
    private final BigDecimal principalComponent;
    private final BigDecimal interestComponent;
    private final BigDecimal closingBalance;

    public EmiScheduleItem(
            int monthNumber,
            BigDecimal emiAmount,
            BigDecimal principalComponent,
            BigDecimal interestComponent,
            BigDecimal closingBalance
    ) {
        this.monthNumber = monthNumber;
        this.emiAmount = Objects.requireNonNull(emiAmount);
        this.principalComponent = Objects.requireNonNull(principalComponent);
        this.interestComponent = Objects.requireNonNull(interestComponent);
        this.closingBalance = Objects.requireNonNull(closingBalance);
    }

    public int getMonthNumber() {
        return monthNumber;
    }

    public BigDecimal getEmiAmount() {
        return emiAmount;
    }

    public BigDecimal getPrincipalComponent() {
        return principalComponent;
    }

    public BigDecimal getInterestComponent() {
        return interestComponent;
    }

    public BigDecimal getClosingBalance() {
        return closingBalance;
    }
}
