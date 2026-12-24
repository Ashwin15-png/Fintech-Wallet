package com.learning.projectone.service;

import com.learning.projectone.dto.request.CreateGoalRequest;
import com.learning.projectone.dto.request.GoalContributionRequest;
import com.learning.projectone.dto.request.SavingsTransferRequest;
import com.learning.projectone.dto.request.UpdateSavingsRuleRequest;
import com.learning.projectone.dto.response.SavingsGoalResponse;
import com.learning.projectone.dto.response.SavingsOverviewResponse;
import com.learning.projectone.dto.response.SavingsRuleResponse;
import com.learning.projectone.dto.response.TransactionResponse;
import com.learning.projectone.entity.User;

import java.math.BigDecimal;
import java.util.List;

public interface SavingsService {

    void createDefaultRuleForUser(User user);

    SavingsOverviewResponse getOverview(Long userId);

    SavingsRuleResponse updateRule(Long userId, UpdateSavingsRuleRequest request);

    BigDecimal calculateRoundUpForUser(Long userId, BigDecimal paymentAmount);

    void recordAutoSaved(Long userId, BigDecimal roundUpAmount);

    TransactionResponse depositToSavings(Long userId, SavingsTransferRequest request);

    TransactionResponse withdrawFromSavings(Long userId, SavingsTransferRequest request);

    TransactionResponse executeScheduledSavingsNow(Long userId);

    int runDueScheduledSavings();

    SavingsGoalResponse createGoal(Long userId, CreateGoalRequest request);

    List<SavingsGoalResponse> getUserGoals(Long userId);

    SavingsGoalResponse contributeToGoal(Long userId, Long goalId, GoalContributionRequest request);

    void cancelGoal(Long userId, Long goalId);
}

