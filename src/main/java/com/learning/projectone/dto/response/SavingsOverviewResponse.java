package com.learning.projectone.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record SavingsOverviewResponse(
        BigDecimal savingsWalletBalance,
        BigDecimal mainWalletBalance,
        SavingsRuleResponse rule,
        List<SavingsGoalResponse> goals
) {
}

