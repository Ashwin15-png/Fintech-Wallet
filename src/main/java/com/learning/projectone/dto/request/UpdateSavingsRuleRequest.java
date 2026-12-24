package com.learning.projectone.dto.request;

import com.learning.projectone.enums.SavingsFrequency;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record UpdateSavingsRuleRequest(
        @NotNull(message = "autoRoundUpEnabled is required")
        Boolean autoRoundUpEnabled,

        @NotNull(message = "Round-up increment is required")
        @DecimalMin(value = "1.00", message = "Round-up increment must be at least ₹1.00")
        BigDecimal roundUpIncrement,

        @NotNull(message = "fixedSavingsEnabled is required")
        Boolean fixedSavingsEnabled,

        @NotNull(message = "Fixed savings amount is required")
        @DecimalMin(value = "1.00", message = "Fixed savings amount must be at least ₹1.00")
        BigDecimal fixedSavingsAmount,

        @NotNull(message = "Frequency is required")
        SavingsFrequency frequency
) {
}

