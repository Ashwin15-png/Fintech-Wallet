package com.learning.projectone.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class CurrencyUtil {

    public static final String DEFAULT_CURRENCY = "INR";
    public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private CurrencyUtil() {
    }

    public static BigDecimal scale(BigDecimal amount) {
        if (amount == null) {
            return ZERO;
        }
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal calculateRoundUpSpareChange(BigDecimal paymentAmount, BigDecimal increment) {
        if (paymentAmount == null || increment == null || increment.compareTo(BigDecimal.ZERO) <= 0) {
            return ZERO;
        }
        BigDecimal scaledAmount = scale(paymentAmount);
        BigDecimal scaledIncrement = scale(increment);
        BigDecimal remainder = scaledAmount.remainder(scaledIncrement);
        if (remainder.compareTo(BigDecimal.ZERO) == 0) {
            return ZERO;
        }
        return scale(scaledIncrement.subtract(remainder));
    }

    public static BigDecimal calculateRoundUpTotal(BigDecimal paymentAmount, BigDecimal increment) {
        BigDecimal scaledAmount = scale(paymentAmount);
        return scale(scaledAmount.add(calculateRoundUpSpareChange(scaledAmount, increment)));
    }
}

