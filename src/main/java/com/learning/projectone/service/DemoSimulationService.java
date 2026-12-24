package com.learning.projectone.service;

import com.learning.projectone.dto.request.DemoActionRequest;
import com.learning.projectone.dto.response.DemoAccountResponse;

import java.util.List;
import java.util.Map;

public interface DemoSimulationService {

    List<DemoAccountResponse> getDemoAccounts();

    void seedInitialDemoDataIfEmpty();

    Map<String, Object> simulateSalaryCredit(DemoActionRequest request);

    Map<String, Object> addMockBalance(DemoActionRequest request);

    Map<String, Object> triggerSuccessfulPayment(DemoActionRequest request);

    Map<String, Object> forceFailedTransaction(DemoActionRequest request);

    Map<String, Object> triggerLowBalanceAlert(DemoActionRequest request);

    Map<String, Object> generateMerchantPayments(DemoActionRequest request);

    Map<String, Object> simulateScheduledBills();

    Map<String, Object> generateDemoActivity();

    Map<String, Object> resetDemoData();
}

