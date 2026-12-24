package com.learning.projectone.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record GoalContributionRequest(
        @NotNull(message = "Contribution amount is required")
        @DecimalMin(value = "1.00", message = "Minimum contribution is ₹1.00")
        BigDecimal amount
) {
}

