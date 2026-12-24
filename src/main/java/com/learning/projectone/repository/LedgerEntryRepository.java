package com.learning.projectone.repository;

import com.learning.projectone.entity.LedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    List<LedgerEntry> findByTransactionIdOrderByIdAsc(Long transactionId);

    List<LedgerEntry> findByWalletIdOrderByCreatedAtDesc(Long walletId);
}

