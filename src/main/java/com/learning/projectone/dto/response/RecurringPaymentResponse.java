package com.learning.projectone.dto.response;

import com.learning.projectone.enums.BillType;
import com.learning.projectone.enums.SavingsFrequency;
import com.learning.projectone.enums.TransactionCategory;

import java.math.BigDecimal;
import java.time.Instant;

public record RecurringPaymentResponse(
        Long id,
        String title,
        String billerName,
        BillType billType,
        TransactionCategory category,
        BigDecimal amount,
        SavingsFrequency frequency,
        boolean applyRoundUp,
        boolean active,
        Instant lastRunAt,
        Instant nextRunAt,
        long runCount
) {
}

