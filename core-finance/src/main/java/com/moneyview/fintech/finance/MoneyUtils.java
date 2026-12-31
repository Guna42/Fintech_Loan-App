package com.moneyview.fintech.finance;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Objects;

/**
 * Utility helpers for currency arithmetic and Indian Rupee (INR) formatting.
 * Uses BigDecimal with HALF_EVEN (banker's rounding) to prevent floating-point drift.
 */
public final class MoneyUtils {

    public static final RoundingMode BANKING_ROUNDING = RoundingMode.HALF_EVEN;
    public static final int CURRENCY_SCALE = 2;
    public static final int CALC_SCALE = 12;

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private MoneyUtils() {
        // Utility class
    }

    public static BigDecimal scaleCurrency(BigDecimal value) {
        Objects.requireNonNull(value, "value must not be null");
        return value.setScale(CURRENCY_SCALE, BANKING_ROUNDING);
    }

    public static long rupeesToPaise(BigDecimal rupees) {
        Objects.requireNonNull(rupees, "rupees must not be null");
        return rupees.multiply(HUNDRED).setScale(0, BANKING_ROUNDING).longValueExact();
    }

    public static BigDecimal paiseToRupees(long paise) {
        return BigDecimal.valueOf(paise)
                .divide(HUNDRED, CURRENCY_SCALE, BANKING_ROUNDING);
    }

    /**
     * Formats a BigDecimal into Indian numbering format (e.g., ₹1,25,000 or ₹1,25,000.50).
     */
    public static String formatInr(BigDecimal amount, boolean showDecimals) {
        if (amount == null) {
            return showDecimals ? "₹0.00" : "₹0";
        }
        BigDecimal scaled = amount.setScale(showDecimals ? 2 : 0, BANKING_ROUNDING);
        boolean negative = scaled.signum() < 0;
        BigDecimal abs = scaled.abs();

        String plain = abs.toPlainString();
        String[] parts = plain.split("\\.");
        String intPart = parts[0];
        String decPart = parts.length > 1 ? parts[1] : "";

        String formattedInt = formatIndianDigits(intPart);
        StringBuilder sb = new StringBuilder();
        if (negative) {
            sb.append("-");
        }
        sb.append("₹").append(formattedInt);
        if (showDecimals) {
            sb.append(".").append(decPart.isEmpty() ? "00" : decPart);
        }
        return sb.toString();
    }

    public static String formatInr(BigDecimal amount) {
        return formatInr(amount, false);
    }

    public static String formatInrExact(BigDecimal amount) {
        return formatInr(amount, true);
    }

    public static String formatPaise(long paise) {
        return formatInr(paiseToRupees(paise), paise % 100 != 0);
    }

    private static String formatIndianDigits(String digits) {
        int len = digits.length();
        if (len <= 3) {
            return digits;
        }
        String lastThree = digits.substring(len - 3);
        String remaining = digits.substring(0, len - 3);

        StringBuilder grouped = new StringBuilder();
        int remLen = remaining.length();
        for (int i = 0; i < remLen; i++) {
            grouped.append(remaining.charAt(i));
            int posFromRight = remLen - 1 - i;
            if (posFromRight > 0 && posFromRight % 2 == 0) {
                grouped.append(',');
            }
        }
        grouped.append(',').append(lastThree);
        return grouped.toString();
    }
}
