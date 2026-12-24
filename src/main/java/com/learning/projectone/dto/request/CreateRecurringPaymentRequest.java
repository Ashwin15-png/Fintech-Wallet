package com.learning.projectone.dto.request;

import com.learning.projectone.enums.BillType;
import com.learning.projectone.enums.SavingsFrequency;
import com.learning.projectone.enums.TransactionCategory;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateRecurringPaymentRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 120)
        String title,

        @NotBlank(message = "Biller name is required")
        @Size(max = 120)
        String billerName,

        @NotNull(message = "Bill type is required")
        BillType billType,

        TransactionCategory category,

        @NotNull(message = "Amount is required")
        @DecimalMin(value = "1.00", message = "Minimum amount is ₹1.00")
        BigDecimal amount,

        @NotNull(message = "Frequency is required")
        SavingsFrequency frequency,

        Boolean applyRoundUp
) {
}

