package com.learning.projectone.service;

public interface AsyncSettlementService {

    void scheduleTransferSettlement(Long transactionId, long delaySeconds);

    void settlePendingTransfer(Long transactionId);
}

