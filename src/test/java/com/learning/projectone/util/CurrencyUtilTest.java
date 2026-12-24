package com.learning.projectone.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CurrencyUtilTest {

    @Test
    void shouldCalculateRoundUpFor143WithIncrement10() {
        BigDecimal payment = new BigDecimal("143.00");
        BigDecimal increment = new BigDecimal("10.00");

        assertEquals(new BigDecimal("7.00"), CurrencyUtil.calculateRoundUpSpareChange(payment, increment));
        assertEquals(new BigDecimal("150.00"), CurrencyUtil.calculateRoundUpTotal(payment, increment));
    }

    @Test
    void shouldReturnZeroRoundUpWhenExactMultiple() {
        BigDecimal payment = new BigDecimal("200.00");
        BigDecimal increment = new BigDecimal("10.00");

        assertEquals(new BigDecimal("0.00"), CurrencyUtil.calculateRoundUpSpareChange(payment, increment));
        assertEquals(new BigDecimal("200.00"), CurrencyUtil.calculateRoundUpTotal(payment, increment));
    }

    @Test
    void shouldCalculateRoundUpWithPaiseAndIncrement50() {
        BigDecimal payment = new BigDecimal("143.25");
        BigDecimal increment = new BigDecimal("50.00");

        assertEquals(new BigDecimal("6.75"), CurrencyUtil.calculateRoundUpSpareChange(payment, increment));
        assertEquals(new BigDecimal("150.00"), CurrencyUtil.calculateRoundUpTotal(payment, increment));
    }
}

