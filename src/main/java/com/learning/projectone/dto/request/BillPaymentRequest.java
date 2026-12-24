package com.learning.projectone.dto.request;

import com.learning.projectone.enums.BillType;
import com.learning.projectone.enums.TransactionCategory;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record BillPaymentRequest(
        @NotBlank(message = "Biller name is required")
        @Size(max = 120)
        String billerName,

        @NotNull(message = "Bill type is required")
        BillType billType,

        @NotNull(message = "Amount is required")
        @DecimalMin(value = "1.00", message = "Minimum bill amount is ₹1.00")
        BigDecimal amount,

        TransactionCategory category,

        @Size(max = 255)
        String description,

        @Size(max = 100)
        String idempotencyKey,

        Boolean applyRoundUp
) {
}

