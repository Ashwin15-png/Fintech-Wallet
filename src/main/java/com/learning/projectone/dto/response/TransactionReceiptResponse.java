package com.learning.projectone.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record TransactionReceiptResponse(
        TransactionResponse transaction,
        List<LedgerEntryResponse> ledgerEntries,
        BigDecimal totalDebits,
        BigDecimal totalCredits,
        boolean ledgerBalanced
) {
}

