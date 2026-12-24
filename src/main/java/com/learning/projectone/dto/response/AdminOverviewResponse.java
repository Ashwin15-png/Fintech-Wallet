package com.learning.projectone.dto.response;

import com.learning.projectone.entity.AuditLog;

import java.math.BigDecimal;
import java.util.List;

public record AdminOverviewResponse(
        long totalUsers,
        long activeWallets,
        BigDecimal totalSimulatedFunds,
        BigDecimal totalSavingsFunds,
        long dailyTransactionCount,
        long successfulTransactions,
        long failedTransactions,
        long flaggedTransactionsCount,
        int activeSseConnections,
        List<UserProfileResponse> users,
        List<TransactionResponse> recentTransactions,
        List<TransactionResponse> riskAlerts,
        List<MerchantResponse> merchantStats,
        List<AuditLog> recentAuditLogs
) {
}

