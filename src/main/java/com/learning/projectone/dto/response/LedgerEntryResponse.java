package com.learning.projectone.dto.response;

import com.learning.projectone.enums.LedgerEntryType;

import java.math.BigDecimal;
import java.time.Instant;

public record LedgerEntryResponse(
        Long id,
        String ledgerReference,
        String accountCode,
        LedgerEntryType entryType,
        BigDecimal amount,
        BigDecimal balanceAfter,
        String currency,
        String description,
        Instant createdAt
) {
}

