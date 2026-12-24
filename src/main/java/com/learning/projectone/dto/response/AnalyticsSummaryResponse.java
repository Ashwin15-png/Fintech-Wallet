package com.learning.projectone.dto.response;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record AnalyticsSummaryResponse(
        String monthYear,
        BigDecimal totalIncome,
        BigDecimal totalExpenses,
        BigDecimal totalSaved,
        BigDecimal netCashflow,
        BigDecimal savingsRatePercent,
        long totalTransactions,
        long weeklyTransactionCount,
        long monthlyTransactionCount,
        Map<String, BigDecimal> categoryExpenses,
        List<TrendPoint> spendingTrend
) {
    public record TrendPoint(
            String date,
            BigDecimal spend,
            BigDecimal saved
    ) {
    }
}

