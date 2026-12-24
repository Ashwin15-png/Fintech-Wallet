package com.learning.projectone.service.impl;

import com.learning.projectone.dto.response.AdminOverviewResponse;
import com.learning.projectone.dto.response.MerchantResponse;
import com.learning.projectone.dto.response.TransactionResponse;
import com.learning.projectone.dto.response.UserProfileResponse;
import com.learning.projectone.enums.TransactionStatus;
import com.learning.projectone.enums.WalletStatus;
import com.learning.projectone.enums.WalletType;
import com.learning.projectone.repository.*;
import com.learning.projectone.service.AdminService;
import com.learning.projectone.service.RiskEvaluationService;
import com.learning.projectone.service.SseEventService;
import com.learning.projectone.util.CurrencyUtil;
import com.learning.projectone.util.TransactionMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
public class AdminServiceImpl implements AdminService {

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final WalletTransactionRepository transactionRepository;
    private final MerchantRepository merchantRepository;
    private final AuditLogRepository auditLogRepository;
    private final RiskEvaluationService riskEvaluationService;
    private final SseEventService sseEventService;

    public AdminServiceImpl(
            UserRepository userRepository,
            WalletRepository walletRepository,
            WalletTransactionRepository transactionRepository,
            MerchantRepository merchantRepository,
            AuditLogRepository auditLogRepository,
            RiskEvaluationService riskEvaluationService,
            SseEventService sseEventService) {
        this.userRepository = userRepository;
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.merchantRepository = merchantRepository;
        this.auditLogRepository = auditLogRepository;
        this.riskEvaluationService = riskEvaluationService;
        this.sseEventService = sseEventService;
    }

    @Override
    @Transactional(readOnly = true)
    public AdminOverviewResponse getAdminOverview() {
        Instant todayStart = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant();

        long totalUsers = userRepository.count();
        long activeWallets = walletRepository.countByStatus(WalletStatus.ACTIVE);
        BigDecimal totalFunds = CurrencyUtil.scale(walletRepository.sumAllBalances());
        BigDecimal totalSavings = CurrencyUtil.scale(walletRepository.sumBalancesByType(WalletType.SAVINGS));
        long dailyCount = transactionRepository.countByCreatedAtAfter(todayStart);
        long successCount = transactionRepository.countByStatus(TransactionStatus.SUCCESS);
        long failedCount = transactionRepository.countByStatus(TransactionStatus.FAILED);
        long flaggedCount = transactionRepository.countByFlaggedTrue();

        List<UserProfileResponse> users = userRepository.findAll().stream()
                .map(AuthServiceImpl::toProfile)
                .toList();

        List<TransactionResponse> recentTxns = transactionRepository.findAllByOrderByCreatedAtDesc().stream()
                .limit(30)
                .map(TransactionMapper::toResponse)
                .toList();

        List<TransactionResponse> riskAlerts = transactionRepository.findByFlaggedTrueOrderByCreatedAtDesc().stream()
                .limit(20)
                .map(TransactionMapper::toResponse)
                .toList();

        List<MerchantResponse> merchants = merchantRepository.findByActiveTrueOrderByNameAsc().stream()
                .map(m -> new MerchantResponse(
                        m.getId(), m.getMerchantCode(), m.getName(), m.getCategory(),
                        m.getDescription(), CurrencyUtil.scale(m.getTotalReceived()),
                        m.getTransactionCount(), m.isActive()))
                .toList();

        return new AdminOverviewResponse(
                totalUsers,
                activeWallets,
                totalFunds,
                totalSavings,
                dailyCount,
                successCount,
                failedCount,
                flaggedCount,
                sseEventService.activeConnectionsCount(),
                users,
                recentTxns,
                riskAlerts,
                merchants,
                auditLogRepository.findTop100ByOrderByCreatedAtDesc()
        );
    }

    @Override
    @Transactional
    public TransactionResponse reviewRiskAlert(Long adminUserId, String adminEmail, String transactionReference) {
        return riskEvaluationService.reviewFlaggedTransaction(adminUserId, adminEmail, transactionReference);
    }
}

