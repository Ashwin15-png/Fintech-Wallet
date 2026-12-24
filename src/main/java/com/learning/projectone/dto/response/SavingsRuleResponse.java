package com.learning.projectone.dto.response;

import com.learning.projectone.enums.SavingsFrequency;

import java.math.BigDecimal;
import java.time.Instant;

public record SavingsRuleResponse(
        Long id,
        boolean autoRoundUpEnabled,
        BigDecimal roundUpIncrement,
        boolean fixedSavingsEnabled,
        BigDecimal fixedSavingsAmount,
        SavingsFrequency frequency,
        BigDecimal totalAutoSaved,
        Instant lastExecutedAt,
        Instant nextExecutionAt
) {
}

