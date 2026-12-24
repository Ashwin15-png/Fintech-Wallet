package com.learning.projectone.repository;

import com.learning.projectone.entity.WalletTransaction;
import com.learning.projectone.enums.RiskLevel;
import com.learning.projectone.enums.TransactionStatus;
import com.learning.projectone.enums.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface WalletTransactionRepository extends JpaRepository<WalletTransaction, Long> {

    Optional<WalletTransaction> findByTransactionReference(String transactionReference);

    Optional<WalletTransaction> findByInitiatorUserIdAndIdempotencyKey(Long initiatorUserId, String idempotencyKey);

    @Query("""
            SELECT DISTINCT t FROM WalletTransaction t
            LEFT JOIN t.senderWallet sw
            LEFT JOIN t.receiverWallet rw
            WHERE t.initiatorUser.id = :userId
               OR (sw IS NOT NULL AND sw.user.id = :userId)
               OR (rw IS NOT NULL AND rw.user.id = :userId)
            ORDER BY t.createdAt DESC
            """)
    List<WalletTransaction> findAllForUser(@Param("userId") Long userId);

    List<WalletTransaction> findAllByOrderByCreatedAtDesc();

    List<WalletTransaction> findByFlaggedTrueOrderByCreatedAtDesc();

    long countByStatus(TransactionStatus status);

    long countByFlaggedTrue();

    long countByCreatedAtAfter(Instant since);

    long countByInitiatorUserIdAndTransactionTypeAndCreatedAtAfter(
            Long userId, TransactionType type, Instant since);

    long countByInitiatorUserIdAndStatusAndCreatedAtAfter(
            Long userId, TransactionStatus status, Instant since);

    List<WalletTransaction> findByStatusAndCreatedAtAfterOrderByCreatedAtDesc(
            TransactionStatus status, Instant since);

    long countByRiskLevel(RiskLevel riskLevel);
}

