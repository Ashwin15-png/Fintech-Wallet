package com.learning.projectone.dto.response;

import com.learning.projectone.enums.GoalStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record SavingsGoalResponse(
        Long id,
        String name,
        String category,
        BigDecimal targetAmount,
        BigDecimal savedAmount,
        BigDecimal remainingAmount,
        BigDecimal progressPercentage,
        GoalStatus status,
        LocalDate targetDate,
        Instant completedAt,
        Instant createdAt
) {
}

