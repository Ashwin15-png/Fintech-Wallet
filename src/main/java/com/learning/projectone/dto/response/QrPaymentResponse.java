package com.learning.projectone.dto.response;

import com.learning.projectone.enums.QrPaymentStatus;
import com.learning.projectone.enums.TransactionCategory;

import java.math.BigDecimal;
import java.time.Instant;

public record QrPaymentResponse(
        Long id,
        String qrReference,
        String merchantCode,
        String merchantName,
        BigDecimal amount,
        TransactionCategory category,
        String description,
        QrPaymentStatus status,
        String qrPayload,
        String qrSvg,
        String transactionReference,
        Instant expiresAt,
        Instant createdAt
) {
}

