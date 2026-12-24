package com.learning.projectone.service;

import com.learning.projectone.dto.request.CreateRecurringPaymentRequest;
import com.learning.projectone.dto.response.RecurringPaymentResponse;
import com.learning.projectone.dto.response.TransactionResponse;

import java.util.List;

public interface RecurringPaymentService {

    RecurringPaymentResponse createSchedule(Long userId, CreateRecurringPaymentRequest request);

    List<RecurringPaymentResponse> getUserSchedules(Long userId);

    RecurringPaymentResponse toggleSchedule(Long userId, Long scheduleId, boolean active);

    TransactionResponse executeNow(Long userId, Long scheduleId);

    int runDueRecurringPayments();
}

