package com.learning.projectone.service;

import com.learning.projectone.dto.request.BillPaymentRequest;
import com.learning.projectone.dto.request.TopUpRequest;
import com.learning.projectone.dto.request.TransferRequest;
import com.learning.projectone.dto.request.WithdrawRequest;
import com.learning.projectone.dto.response.TransactionReceiptResponse;
import com.learning.projectone.dto.response.TransactionResponse;
import com.learning.projectone.entity.WalletTransaction;
import com.learning.projectone.enums.TransactionCategory;
import com.learning.projectone.enums.TransactionStatus;
import com.learning.projectone.enums.TransactionType;

import java.math.BigDecimal;
import java.util.List;

public interface TransactionService {

    TransactionResponse topUp(Long userId, TopUpRequest request);

    TransactionResponse withdraw(Long userId, WithdrawRequest request);

    TransactionResponse transfer(Long userId, TransferRequest request);

    TransactionResponse payBill(Long userId, BillPaymentRequest request);

    TransactionResponse creditSystemReward(Long userId, BigDecimal amount, TransactionType type, String description);

    TransactionResponse recordForcedFailure(Long userId, BigDecimal amount, String receiverLabel, String description);

    List<TransactionResponse> getUserTransactions(
            Long userId,
            TransactionType type,
            TransactionStatus status,
            TransactionCategory category);

    TransactionReceiptResponse getReceipt(Long userId, boolean isAdmin, String transactionReference);

    TransactionResponse toResponse(WalletTransaction tx);
}

