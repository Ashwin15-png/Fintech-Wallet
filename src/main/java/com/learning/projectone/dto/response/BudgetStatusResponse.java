package com.learning.projectone.dto.response;

import com.learning.projectone.enums.TransactionCategory;

import java.math.BigDecimal;

public record BudgetStatusResponse(
        Long id,
        TransactionCategory category,
        String monthYear,
        BigDecimal limitAmount,
        BigDecimal spentAmount,
        BigDecimal remainingAmount,
        BigDecimal usagePercentage,
        int alertThresholdPercent,
        boolean thresholdReached,
        boolean exceeded
) {
}

