package com.learning.projectone.service.impl;

import com.learning.projectone.dto.response.LedgerEntryResponse;
import com.learning.projectone.entity.LedgerEntry;
import com.learning.projectone.entity.WalletTransaction;
import com.learning.projectone.enums.LedgerEntryType;
import com.learning.projectone.exception.InvalidOperationException;
import com.learning.projectone.repository.LedgerEntryRepository;
import com.learning.projectone.service.LedgerService;
import com.learning.projectone.util.CurrencyUtil;
import com.learning.projectone.util.ReferenceGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service
public class LedgerServiceImpl implements LedgerService {

    private final LedgerEntryRepository ledgerEntryRepository;

    public LedgerServiceImpl(LedgerEntryRepository ledgerEntryRepository) {
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    @Override
    @Transactional
    public List<LedgerEntry> recordBalancedEntries(WalletTransaction transaction, List<LedgerLine> lines) {
        if (lines == null || lines.size() < 2) {
            throw new InvalidOperationException("Double-entry ledger requires at least two entries");
        }

        BigDecimal totalDebits = CurrencyUtil.ZERO;
        BigDecimal totalCredits = CurrencyUtil.ZERO;
        String batchRef = ReferenceGenerator.ledgerBatchRef();
        List<LedgerEntry> entries = new ArrayList<>(lines.size());

        for (LedgerLine line : lines) {
            BigDecimal amt = CurrencyUtil.scale(line.amount());
            if (amt.compareTo(BigDecimal.ZERO) <= 0) {
                throw new InvalidOperationException("Ledger entry amount must be strictly positive");
            }
            if (line.entryType() == LedgerEntryType.DEBIT) {
                totalDebits = totalDebits.add(amt);
            } else {
                totalCredits = totalCredits.add(amt);
            }

            LedgerEntry entry = new LedgerEntry();
            entry.setLedgerReference(batchRef);
            entry.setTransaction(transaction);
            entry.setWallet(line.wallet());
            entry.setAccountCode(line.accountCode());
            entry.setEntryType(line.entryType());
            entry.setAmount(amt);
            entry.setBalanceAfter(line.balanceAfter() != null ? CurrencyUtil.scale(line.balanceAfter()) : null);
            entry.setCurrency(transaction.getCurrency());
            entry.setDescription(line.description());
            entries.add(entry);
        }

        if (totalDebits.compareTo(totalCredits) != 0) {
            throw new InvalidOperationException(
                    "Unbalanced ledger entries detected: debits=" + totalDebits + ", credits=" + totalCredits);
        }

        return ledgerEntryRepository.saveAll(entries);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LedgerEntryResponse> getEntriesForTransaction(Long transactionId) {
        return ledgerEntryRepository.findByTransactionIdOrderByIdAsc(transactionId)
                .stream()
                .map(e -> new LedgerEntryResponse(
                        e.getId(),
                        e.getLedgerReference(),
                        e.getAccountCode(),
                        e.getEntryType(),
                        CurrencyUtil.scale(e.getAmount()),
                        e.getBalanceAfter() != null ? CurrencyUtil.scale(e.getBalanceAfter()) : null,
                        e.getCurrency(),
                        e.getDescription(),
                        e.getCreatedAt()
                ))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isTransactionBalanced(Long transactionId) {
        List<LedgerEntry> entries = ledgerEntryRepository.findByTransactionIdOrderByIdAsc(transactionId);
        if (entries.isEmpty()) {
            return false;
        }
        BigDecimal debits = entries.stream()
                .filter(e -> e.getEntryType() == LedgerEntryType.DEBIT)
                .map(LedgerEntry::getAmount)
                .reduce(CurrencyUtil.ZERO, BigDecimal::add);
        BigDecimal credits = entries.stream()
                .filter(e -> e.getEntryType() == LedgerEntryType.CREDIT)
                .map(LedgerEntry::getAmount)
                .reduce(CurrencyUtil.ZERO, BigDecimal::add);
        return debits.compareTo(BigDecimal.ZERO) > 0 && debits.compareTo(credits) == 0;
    }
}

