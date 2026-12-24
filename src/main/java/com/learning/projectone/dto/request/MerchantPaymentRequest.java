package com.learning.projectone.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record MerchantPaymentRequest(
        @NotBlank(message = "Merchant code is required")
        String merchantCode,

        @NotNull(message = "Amount is required")
        @DecimalMin(value = "1.00", message = "Minimum payment amount is ₹1.00")
        BigDecimal amount,

        @Size(max = 255)
        String description,

        @Size(max = 100)
        String idempotencyKey,

        Boolean applyRoundUp,
        Boolean simulateFailure
) {
}

