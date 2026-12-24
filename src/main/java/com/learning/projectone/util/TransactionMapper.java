package com.learning.projectone.util;

import com.learning.projectone.dto.response.TransactionResponse;
import com.learning.projectone.entity.WalletTransaction;

public final class TransactionMapper {

    private TransactionMapper() {
    }

    public static TransactionResponse toResponse(WalletTransaction tx) {
        return new TransactionResponse(
                tx.getId(),
                tx.getTransactionReference(),
                tx.getSenderLabel(),
                tx.getReceiverLabel(),
                CurrencyUtil.scale(tx.getAmount()),
                CurrencyUtil.scale(tx.getRoundUpAmount()),
                CurrencyUtil.scale(tx.getTotalDebitedAmount()),
                tx.getCurrency(),
                tx.getTransactionType(),
                tx.getStatus(),
                tx.getCategory(),
                tx.getRiskLevel(),
                tx.getRiskReason(),
                tx.isFlagged(),
                tx.isReviewedByAdmin(),
                tx.getDescription(),
                tx.getMerchantCode(),
                tx.getQrReference(),
                tx.getCreatedAt(),
                tx.getUpdatedAt()
        );
    }
}

