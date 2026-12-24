package com.learning.projectone.service.impl;

import com.learning.projectone.config.AppProperties;
import com.learning.projectone.dto.response.TransactionResponse;
import com.learning.projectone.entity.WalletTransaction;
import com.learning.projectone.enums.EventType;
import com.learning.projectone.enums.RiskLevel;
import com.learning.projectone.enums.TransactionStatus;
import com.learning.projectone.enums.TransactionType;
import com.learning.projectone.event.FinWalletDomainEvent;
import com.learning.projectone.exception.ResourceNotFoundException;
import com.learning.projectone.repository.WalletTransactionRepository;
import com.learning.projectone.service.AuditLogService;
import com.learning.projectone.service.RiskEvaluationService;
import com.learning.projectone.util.TransactionMapper;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class RiskEvaluationServiceImpl implements RiskEvaluationService {

    private final WalletTransactionRepository transactionRepository;
    private final AppProperties appProperties;
    private final AuditLogService auditLogService;
    private final ApplicationEventPublisher eventPublisher;

    public RiskEvaluationServiceImpl(
            WalletTransactionRepository transactionRepository,
            AppProperties appProperties,
            AuditLogService auditLogService,
            ApplicationEventPublisher eventPublisher) {
        this.transactionRepository = transactionRepository;
        this.appProperties = appProperties;
        this.auditLogService = auditLogService;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    public void evaluateTransaction(WalletTransaction tx, Long userId) {
        if (userId == null || tx == null) {
            return;
        }
        AppProperties.Risk riskCfg = appProperties.getRisk();
        RiskLevel level = RiskLevel.LOW;
        List<String> reasons = new ArrayList<>();

        BigDecimal amount = tx.getAmount();
        if (amount.compareTo(riskCfg.getHighAmountThreshold()) >= 0) {
            level = RiskLevel.HIGH;
            reasons.add("Demo Rule: High-value transaction >= ₹" + riskCfg.getHighAmountThreshold());
        } else if (amount.compareTo(riskCfg.getMediumAmountThreshold()) >= 0) {
            level = RiskLevel.MEDIUM;
            reasons.add("Demo Rule: Elevated transaction >= ₹" + riskCfg.getMediumAmountThreshold());
        }

        Instant windowStart = Instant.now().minus(riskCfg.getBurstWindowSeconds(), ChronoUnit.SECONDS);
        long recentTransfers = transactionRepository.countByInitiatorUserIdAndTransactionTypeAndCreatedAtAfter(
                userId, TransactionType.TRANSFER, windowStart);
        if (recentTransfers >= riskCfg.getBurstMaxTransfers()) {
            level = RiskLevel.HIGH;
            reasons.add("Demo Rule: Burst activity (" + recentTransfers + " transfers in "
                    + riskCfg.getBurstWindowSeconds() + "s)");
        }

        long recentFailures = transactionRepository.countByInitiatorUserIdAndStatusAndCreatedAtAfter(
                userId, TransactionStatus.FAILED, Instant.now().minus(10, ChronoUnit.MINUTES));
        if (recentFailures >= 2) {
            if (level == RiskLevel.LOW) {
                level = RiskLevel.MEDIUM;
            }
            reasons.add("Demo Rule: Repeated failed transactions (" + recentFailures + " in last 10m)");
        }

        tx.setRiskLevel(level);
        if (!reasons.isEmpty()) {
            tx.setRiskReason(String.join("; ", reasons));
            tx.setFlagged(true);
            transactionRepository.save(tx);

            eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                    userId,
                    EventType.RISK_ALERT,
                    "Simulated Risk Alert (" + level + ")",
                    tx.getTransactionReference() + ": " + tx.getRiskReason(),
                    tx.getTransactionReference(),
                    Map.of("riskLevel", level.name(), "reason", tx.getRiskReason()),
                    true
            ));
        } else {
            tx.setFlagged(false);
            tx.setRiskReason("Demo Rule: Normal simulated activity");
            transactionRepository.save(tx);
        }
    }

    @Override
    @Transactional
    public TransactionResponse reviewFlaggedTransaction(
            Long adminUserId, String adminEmail, String transactionReference) {
        WalletTransaction tx = transactionRepository.findByTransactionReference(transactionReference)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + transactionReference));
        tx.setReviewedByAdmin(true);
        tx = transactionRepository.save(tx);
        auditLogService.log(adminUserId, adminEmail, "RISK_ALERT_REVIEWED",
                "WALLET_TRANSACTION", tx.getTransactionReference(),
                "Admin marked simulated risk alert as reviewed", tx.getRiskLevel());
        return TransactionMapper.toResponse(tx);
    }
}

