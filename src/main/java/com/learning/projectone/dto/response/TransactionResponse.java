package com.learning.projectone.dto.response;

import com.learning.projectone.enums.RiskLevel;
import com.learning.projectone.enums.TransactionCategory;
import com.learning.projectone.enums.TransactionStatus;
import com.learning.projectone.enums.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;

public record TransactionResponse(
        Long id,
        String transactionReference,
        String senderLabel,
        String receiverLabel,
        BigDecimal amount,
        BigDecimal roundUpAmount,
        BigDecimal totalDebitedAmount,
        String currency,
        TransactionType transactionType,
        TransactionStatus status,
        TransactionCategory category,
        RiskLevel riskLevel,
        String riskReason,
        boolean flagged,
        boolean reviewedByAdmin,
        String description,
        String merchantCode,
        String qrReference,
        Instant createdAt,
        Instant updatedAt
) {
}

