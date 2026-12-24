package com.learning.projectone.service.impl;

import com.learning.projectone.dto.request.CreateGoalRequest;
import com.learning.projectone.dto.request.GoalContributionRequest;
import com.learning.projectone.dto.request.SavingsTransferRequest;
import com.learning.projectone.dto.request.UpdateSavingsRuleRequest;
import com.learning.projectone.dto.response.SavingsGoalResponse;
import com.learning.projectone.dto.response.SavingsOverviewResponse;
import com.learning.projectone.dto.response.SavingsRuleResponse;
import com.learning.projectone.dto.response.TransactionResponse;
import com.learning.projectone.entity.*;
import com.learning.projectone.enums.*;
import com.learning.projectone.event.FinWalletDomainEvent;
import com.learning.projectone.exception.InsufficientBalanceException;
import com.learning.projectone.exception.InvalidOperationException;
import com.learning.projectone.exception.ResourceNotFoundException;
import com.learning.projectone.exception.UnauthorizedActionException;
import com.learning.projectone.repository.SavingsGoalRepository;
import com.learning.projectone.repository.SavingsRuleRepository;
import com.learning.projectone.repository.WalletRepository;
import com.learning.projectone.repository.WalletTransactionRepository;
import com.learning.projectone.service.AuditLogService;
import com.learning.projectone.service.LedgerService;
import com.learning.projectone.service.LedgerService.LedgerLine;
import com.learning.projectone.service.SavingsService;
import com.learning.projectone.util.CurrencyUtil;
import com.learning.projectone.util.ReferenceGenerator;
import com.learning.projectone.util.TransactionMapper;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

@Service
public class SavingsServiceImpl implements SavingsService {

    private final SavingsRuleRepository savingsRuleRepository;
    private final SavingsGoalRepository savingsGoalRepository;
    private final WalletRepository walletRepository;
    private final WalletTransactionRepository transactionRepository;
    private final LedgerService ledgerService;
    private final AuditLogService auditLogService;
    private final ApplicationEventPublisher eventPublisher;

    public SavingsServiceImpl(
            SavingsRuleRepository savingsRuleRepository,
            SavingsGoalRepository savingsGoalRepository,
            WalletRepository walletRepository,
            WalletTransactionRepository transactionRepository,
            LedgerService ledgerService,
            AuditLogService auditLogService,
            ApplicationEventPublisher eventPublisher) {
        this.savingsRuleRepository = savingsRuleRepository;
        this.savingsGoalRepository = savingsGoalRepository;
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.ledgerService = ledgerService;
        this.auditLogService = auditLogService;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    public void createDefaultRuleForUser(User user) {
        savingsRuleRepository.findByUserId(user.getId()).orElseGet(() -> {
            SavingsRule rule = new SavingsRule();
            rule.setUser(user);
            rule.setAutoRoundUpEnabled(true);
            rule.setRoundUpIncrement(new BigDecimal("10.00"));
            rule.setFixedSavingsEnabled(false);
            rule.setFixedSavingsAmount(new BigDecimal("100.00"));
            rule.setFrequency(SavingsFrequency.WEEKLY);
            rule.setNextExecutionAt(computeNextExecution(SavingsFrequency.WEEKLY));
            return savingsRuleRepository.save(rule);
        });
    }

    @Override
    @Transactional(readOnly = true)
    public SavingsOverviewResponse getOverview(Long userId) {
        Wallet mainWallet = walletRepository.findByUserIdAndWalletType(userId, WalletType.MAIN)
                .orElseThrow(() -> new ResourceNotFoundException("MAIN wallet not found"));
        Wallet savingsWallet = walletRepository.findByUserIdAndWalletType(userId, WalletType.SAVINGS)
                .orElseThrow(() -> new ResourceNotFoundException("SAVINGS wallet not found"));
        SavingsRule rule = getOrCreateRule(mainWallet.getUser());
        List<SavingsGoalResponse> goals = getUserGoals(userId);
        return new SavingsOverviewResponse(
                CurrencyUtil.scale(savingsWallet.getBalance()),
                CurrencyUtil.scale(mainWallet.getBalance()),
                toRuleResponse(rule),
                goals
        );
    }

    @Override
    @Transactional
    public SavingsRuleResponse updateRule(Long userId, UpdateSavingsRuleRequest request) {
        SavingsRule rule = savingsRuleRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Savings rule not found for user: " + userId));
        rule.setAutoRoundUpEnabled(Boolean.TRUE.equals(request.autoRoundUpEnabled()));
        rule.setRoundUpIncrement(CurrencyUtil.scale(request.roundUpIncrement()));
        rule.setFixedSavingsEnabled(Boolean.TRUE.equals(request.fixedSavingsEnabled()));
        rule.setFixedSavingsAmount(CurrencyUtil.scale(request.fixedSavingsAmount()));
        rule.setFrequency(request.frequency());
        if (rule.getNextExecutionAt() == null) {
            rule.setNextExecutionAt(computeNextExecution(request.frequency()));
        }
        SavingsRule saved = savingsRuleRepository.save(rule);

        eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                userId,
                EventType.SAVINGS_UPDATED,
                "Smart Savings Rule Updated",
                "Round-up " + (saved.isAutoRoundUpEnabled() ? "enabled (₹" + saved.getRoundUpIncrement() + ")" : "disabled"),
                "RULE-" + saved.getId(),
                Map.of("autoRoundUpEnabled", saved.isAutoRoundUpEnabled(),
                        "roundUpIncrement", saved.getRoundUpIncrement()),
                false
        ));

        return toRuleResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal calculateRoundUpForUser(Long userId, BigDecimal paymentAmount) {
        return savingsRuleRepository.findByUserId(userId)
                .filter(SavingsRule::isAutoRoundUpEnabled)
                .map(rule -> CurrencyUtil.calculateRoundUpSpareChange(paymentAmount, rule.getRoundUpIncrement()))
                .orElse(CurrencyUtil.ZERO);
    }

    @Override
    @Transactional
    public void recordAutoSaved(Long userId, BigDecimal roundUpAmount) {
        if (roundUpAmount == null || roundUpAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        savingsRuleRepository.findByUserId(userId).ifPresent(rule -> {
            rule.setTotalAutoSaved(CurrencyUtil.scale(rule.getTotalAutoSaved().add(roundUpAmount)));
            savingsRuleRepository.save(rule);
        });
    }

    @Override
    @Transactional
    public TransactionResponse depositToSavings(Long userId, SavingsTransferRequest request) {
        BigDecimal amount = CurrencyUtil.scale(request.amount());
        String desc = StringUtils.hasText(request.description())
                ? request.description().trim()
                : "Manual deposit to SAVINGS wallet";
        return moveInternalFunds(userId, WalletType.MAIN, WalletType.SAVINGS,
                amount, TransactionType.SAVINGS_DEPOSIT, desc);
    }

    @Override
    @Transactional
    public TransactionResponse withdrawFromSavings(Long userId, SavingsTransferRequest request) {
        BigDecimal amount = CurrencyUtil.scale(request.amount());
        String desc = StringUtils.hasText(request.description())
                ? request.description().trim()
                : "Savings withdrawal to MAIN wallet";
        return moveInternalFunds(userId, WalletType.SAVINGS, WalletType.MAIN,
                amount, TransactionType.SAVINGS_WITHDRAWAL, desc);
    }

    @Override
    @Transactional
    public TransactionResponse executeScheduledSavingsNow(Long userId) {
        SavingsRule rule = savingsRuleRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Savings rule not found"));
        BigDecimal amount = CurrencyUtil.scale(rule.getFixedSavingsAmount());
        TransactionResponse response = moveInternalFunds(
                userId,
                WalletType.MAIN,
                WalletType.SAVINGS,
                amount,
                TransactionType.SAVINGS_DEPOSIT,
                "Scheduled " + rule.getFrequency().name().toLowerCase() + " micro-savings"
        );
        rule.setTotalAutoSaved(CurrencyUtil.scale(rule.getTotalAutoSaved().add(amount)));
        rule.setLastExecutedAt(Instant.now());
        rule.setNextExecutionAt(computeNextExecution(rule.getFrequency()));
        savingsRuleRepository.save(rule);
        return response;
    }

    @Override
    @Transactional
    public int runDueScheduledSavings() {
        List<SavingsRule> dueRules = savingsRuleRepository
                .findByFixedSavingsEnabledTrueAndNextExecutionAtBefore(Instant.now());
        int executed = 0;
        for (SavingsRule rule : dueRules) {
            try {
                executeScheduledSavingsNow(rule.getUser().getId());
                executed++;
            } catch (Exception ignored) {
                // Skip if MAIN wallet has insufficient balance during background sweep
                rule.setNextExecutionAt(computeNextExecution(rule.getFrequency()));
                savingsRuleRepository.save(rule);
            }
        }
        return executed;
    }

    @Override
    @Transactional
    public SavingsGoalResponse createGoal(Long userId, CreateGoalRequest request) {
        Wallet mainWallet = walletRepository.findByUserIdAndWalletType(userId, WalletType.MAIN)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        SavingsGoal goal = new SavingsGoal();
        goal.setUser(mainWallet.getUser());
        goal.setName(request.name().trim());
        goal.setCategory(StringUtils.hasText(request.category()) ? request.category().trim() : "General");
        goal.setTargetAmount(CurrencyUtil.scale(request.targetAmount()));
        goal.setSavedAmount(CurrencyUtil.ZERO);
        goal.setStatus(GoalStatus.ACTIVE);
        goal.setTargetDate(request.targetDate());
        SavingsGoal saved = savingsGoalRepository.save(goal);

        eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                userId,
                EventType.SAVINGS_UPDATED,
                "Savings Goal Created",
                "New goal '" + saved.getName() + "' with target ₹" + saved.getTargetAmount(),
                "GOAL-" + saved.getId(),
                Map.of("goalId", saved.getId(), "goalName", saved.getName()),
                true
        ));

        return toGoalResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SavingsGoalResponse> getUserGoals(Long userId) {
        return savingsGoalRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::toGoalResponse)
                .toList();
    }

    @Override
    @Transactional
    public SavingsGoalResponse contributeToGoal(Long userId, Long goalId, GoalContributionRequest request) {
        SavingsGoal goal = savingsGoalRepository.findById(goalId)
                .orElseThrow(() -> new ResourceNotFoundException("Savings goal not found: " + goalId));
        if (!goal.getUser().getId().equals(userId)) {
            throw new UnauthorizedActionException("You cannot contribute to another user's goal");
        }
        if (goal.getStatus() != GoalStatus.ACTIVE) {
            throw new InvalidOperationException("Cannot contribute to a " + goal.getStatus() + " savings goal");
        }

        BigDecimal contribution = CurrencyUtil.scale(request.amount());
        moveInternalFunds(
                userId,
                WalletType.MAIN,
                WalletType.SAVINGS,
                contribution,
                TransactionType.SAVINGS_DEPOSIT,
                "Contribution to goal: " + goal.getName()
        );

        goal.setSavedAmount(CurrencyUtil.scale(goal.getSavedAmount().add(contribution)));
        boolean justCompleted = false;
        if (goal.getSavedAmount().compareTo(goal.getTargetAmount()) >= 0) {
            goal.setStatus(GoalStatus.COMPLETED);
            goal.setCompletedAt(Instant.now());
            justCompleted = true;
        }
        SavingsGoal saved = savingsGoalRepository.save(goal);

        if (justCompleted) {
            eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                    userId,
                    EventType.GOAL_COMPLETED,
                    "Savings Goal Completed!",
                    "Congratulations! Your goal '" + saved.getName() + "' reached ₹" + saved.getSavedAmount(),
                    "GOAL-" + saved.getId(),
                    Map.of("goalId", saved.getId(), "goalName", saved.getName(),
                            "savedAmount", saved.getSavedAmount()),
                    true
            ));
        }

        return toGoalResponse(saved);
    }

    @Override
    @Transactional
    public void cancelGoal(Long userId, Long goalId) {
        SavingsGoal goal = savingsGoalRepository.findById(goalId)
                .orElseThrow(() -> new ResourceNotFoundException("Savings goal not found: " + goalId));
        if (!goal.getUser().getId().equals(userId)) {
            throw new UnauthorizedActionException("You cannot cancel another user's goal");
        }
        goal.setStatus(GoalStatus.CANCELLED);
        savingsGoalRepository.save(goal);
    }

    private TransactionResponse moveInternalFunds(
            Long userId,
            WalletType sourceType,
            WalletType targetType,
            BigDecimal amount,
            TransactionType txType,
            String description) {
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidOperationException("Amount must be strictly positive");
        }

        Wallet sourceLookup = walletRepository.findByUserIdAndWalletType(userId, sourceType)
                .orElseThrow(() -> new ResourceNotFoundException(sourceType + " wallet not found"));
        Wallet targetLookup = walletRepository.findByUserIdAndWalletType(userId, targetType)
                .orElseThrow(() -> new ResourceNotFoundException(targetType + " wallet not found"));

        long firstId = Math.min(sourceLookup.getId(), targetLookup.getId());
        long secondId = Math.max(sourceLookup.getId(), targetLookup.getId());
        Wallet first = walletRepository.findByIdForUpdate(firstId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found"));
        Wallet second = walletRepository.findByIdForUpdate(secondId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found"));

        Wallet source = first.getId().equals(sourceLookup.getId()) ? first : second;
        Wallet target = first.getId().equals(targetLookup.getId()) ? first : second;

        if (source.getBalance().compareTo(amount) < 0) {
            throw new InsufficientBalanceException(
                    "Insufficient " + sourceType + " wallet balance. Available: ₹"
                            + CurrencyUtil.scale(source.getBalance()));
        }

        BigDecimal sourceAfter = CurrencyUtil.scale(source.getBalance().subtract(amount));
        BigDecimal targetAfter = CurrencyUtil.scale(target.getBalance().add(amount));
        source.setBalance(sourceAfter);
        target.setBalance(targetAfter);
        walletRepository.save(source);
        walletRepository.save(target);

        WalletTransaction tx = new WalletTransaction();
        tx.setTransactionReference(ReferenceGenerator.transactionRef());
        tx.setInitiatorUser(source.getUser());
        tx.setSenderWallet(source);
        tx.setReceiverWallet(target);
        tx.setSenderLabel(source.getUser().getFullName() + " (" + sourceType + ")");
        tx.setReceiverLabel(target.getUser().getFullName() + " (" + targetType + ")");
        tx.setAmount(amount);
        tx.setRoundUpAmount(CurrencyUtil.ZERO);
        tx.setTotalDebitedAmount(amount);
        tx.setTransactionType(txType);
        tx.setStatus(TransactionStatus.SUCCESS);
        tx.setCategory(TransactionCategory.OTHER);
        tx.setDescription(description);
        tx = transactionRepository.save(tx);

        ledgerService.recordBalancedEntries(tx, List.of(
                new LedgerLine(source, "WALLET:" + source.getWalletNumber(), LedgerEntryType.DEBIT,
                        amount, sourceAfter, description),
                new LedgerLine(target, "WALLET:" + target.getWalletNumber(), LedgerEntryType.CREDIT,
                        amount, targetAfter, description)
        ));

        auditLogService.log(userId, source.getUser().getEmail(), txType.name(),
                "WALLET_TRANSACTION", tx.getTransactionReference(), description, RiskLevel.LOW);

        Wallet mainW = sourceType == WalletType.MAIN ? source : target;
        Wallet savW = sourceType == WalletType.SAVINGS ? source : target;

        eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                userId,
                EventType.WALLET_BALANCE_UPDATED,
                "Wallet Balances Updated",
                description + " (₹" + amount + ")",
                tx.getTransactionReference(),
                Map.of("mainBalance", mainW.getBalance(), "savingsBalance", savW.getBalance()),
                false
        ));

        eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                userId,
                EventType.SAVINGS_UPDATED,
                "Savings Updated",
                description + " — Savings balance: ₹" + savW.getBalance(),
                tx.getTransactionReference(),
                Map.of("savingsBalance", savW.getBalance(), "amount", amount),
                true
        ));

        return TransactionMapper.toResponse(tx);
    }

    private SavingsRule getOrCreateRule(User user) {
        return savingsRuleRepository.findByUserId(user.getId()).orElseGet(() -> {
            createDefaultRuleForUser(user);
            return savingsRuleRepository.findByUserId(user.getId()).orElseThrow();
        });
    }

    private Instant computeNextExecution(SavingsFrequency frequency) {
        Instant now = Instant.now();
        return switch (frequency) {
            case DAILY -> now.plus(1, ChronoUnit.DAYS);
            case WEEKLY -> now.plus(7, ChronoUnit.DAYS);
            case MONTHLY -> now.plus(30, ChronoUnit.DAYS);
        };
    }

    private SavingsRuleResponse toRuleResponse(SavingsRule rule) {
        return new SavingsRuleResponse(
                rule.getId(),
                rule.isAutoRoundUpEnabled(),
                CurrencyUtil.scale(rule.getRoundUpIncrement()),
                rule.isFixedSavingsEnabled(),
                CurrencyUtil.scale(rule.getFixedSavingsAmount()),
                rule.getFrequency(),
                CurrencyUtil.scale(rule.getTotalAutoSaved()),
                rule.getLastExecutedAt(),
                rule.getNextExecutionAt()
        );
    }

    private SavingsGoalResponse toGoalResponse(SavingsGoal goal) {
        BigDecimal target = CurrencyUtil.scale(goal.getTargetAmount());
        BigDecimal saved = CurrencyUtil.scale(goal.getSavedAmount());
        BigDecimal remaining = target.subtract(saved).max(CurrencyUtil.ZERO);
        BigDecimal pct = target.compareTo(BigDecimal.ZERO) > 0
                ? saved.multiply(new BigDecimal("100")).divide(target, 2, RoundingMode.HALF_UP)
                        .min(new BigDecimal("100.00"))
                : CurrencyUtil.ZERO;
        return new SavingsGoalResponse(
                goal.getId(),
                goal.getName(),
                goal.getCategory(),
                target,
                saved,
                remaining,
                pct,
                goal.getStatus(),
                goal.getTargetDate(),
                goal.getCompletedAt(),
                goal.getCreatedAt()
        );
    }
}
