package com.learning.projectone.service;

import com.learning.projectone.dto.response.LedgerEntryResponse;
import com.learning.projectone.entity.LedgerEntry;
import com.learning.projectone.entity.Wallet;
import com.learning.projectone.entity.WalletTransaction;
import com.learning.projectone.enums.LedgerEntryType;

import java.math.BigDecimal;
import java.util.List;

public interface LedgerService {

    record LedgerLine(
            Wallet wallet,
            String accountCode,
            LedgerEntryType entryType,
            BigDecimal amount,
            BigDecimal balanceAfter,
            String description
    ) {
    }

    List<LedgerEntry> recordBalancedEntries(WalletTransaction transaction, List<LedgerLine> lines);

    List<LedgerEntryResponse> getEntriesForTransaction(Long transactionId);

    boolean isTransactionBalanced(Long transactionId);
}

