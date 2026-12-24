package com.learning.projectone.dto.response;

import com.learning.projectone.enums.WalletStatus;
import com.learning.projectone.enums.WalletType;

import java.math.BigDecimal;
import java.time.Instant;

public record WalletResponse(
        Long id,
        String walletNumber,
        Long ownerId,
        String ownerName,
        String ownerEmail,
        WalletType walletType,
        String currency,
        BigDecimal balance,
        WalletStatus status,
        Instant createdAt
) {
}

