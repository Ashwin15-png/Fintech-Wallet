package com.learning.projectone.service;

import com.learning.projectone.dto.request.BudgetRequest;
import com.learning.projectone.dto.response.BudgetStatusResponse;
import com.learning.projectone.enums.TransactionCategory;

import java.util.List;

public interface BudgetService {

    BudgetStatusResponse upsertBudget(Long userId, BudgetRequest request);

    List<BudgetStatusResponse> getBudgetsForMonth(Long userId, String monthYear);

    void deleteBudget(Long userId, Long budgetId);

    void evaluateBudgetThreshold(Long userId, TransactionCategory category);
}

