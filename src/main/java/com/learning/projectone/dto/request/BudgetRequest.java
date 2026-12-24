package com.learning.projectone.dto.request;

import com.learning.projectone.enums.TransactionCategory;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record BudgetRequest(
        @NotNull(message = "Category is required")
        TransactionCategory category,

        @Pattern(regexp = "\\d{4}-\\d{2}", message = "monthYear must follow YYYY-MM format")
        String monthYear,

        @NotNull(message = "Limit amount is required")
        @DecimalMin(value = "10.00", message = "Minimum budget limit is ₹10.00")
        BigDecimal limitAmount,

        @Min(10)
        @Max(100)
        Integer alertThresholdPercent
) {
}
