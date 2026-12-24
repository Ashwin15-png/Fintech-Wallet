package com.learning.projectone.dto.response;

import com.learning.projectone.enums.TransactionCategory;

import java.math.BigDecimal;

public record MerchantResponse(
        Long id,
        String merchantCode,
        String name,
        TransactionCategory category,
        String description,
        BigDecimal totalReceived,
        long transactionCount,
        boolean active
) {
}

