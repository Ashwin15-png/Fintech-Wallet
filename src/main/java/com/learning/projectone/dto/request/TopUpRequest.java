package com.learning.projectone.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record TopUpRequest(
        @NotNull(message = "Amount is required")
        @DecimalMin(value = "1.00", message = "Minimum top-up amount is ₹1.00")
        BigDecimal amount,

        @Size(max = 255)
        String description,

        @Size(max = 100)
        String idempotencyKey
) {
}

