package com.learning.projectone.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateGoalRequest(
        @NotBlank(message = "Goal name is required")
        @Size(min = 2, max = 120)
        String name,

        @Size(max = 60)
        String category,

        @NotNull(message = "Target amount is required")
        @DecimalMin(value = "10.00", message = "Minimum goal target is ₹10.00")
        BigDecimal targetAmount,

        LocalDate targetDate
) {
}

