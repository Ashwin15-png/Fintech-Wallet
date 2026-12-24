package com.learning.projectone.service;

import com.learning.projectone.dto.response.TransactionResponse;
import com.learning.projectone.entity.WalletTransaction;

public interface RiskEvaluationService {

    void evaluateTransaction(WalletTransaction tx, Long userId);

    TransactionResponse reviewFlaggedTransaction(Long adminUserId, String adminEmail, String transactionReference);
}

