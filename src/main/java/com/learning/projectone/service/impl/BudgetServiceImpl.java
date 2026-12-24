package com.learning.projectone.service.impl;

import com.learning.projectone.dto.request.BudgetRequest;
import com.learning.projectone.dto.response.BudgetStatusResponse;
import com.learning.projectone.entity.Budget;
import com.learning.projectone.entity.User;
import com.learning.projectone.entity.WalletTransaction;
import com.learning.projectone.enums.EventType;
import com.learning.projectone.enums.TransactionCategory;
import com.learning.projectone.enums.TransactionStatus;
import com.learning.projectone.enums.TransactionType;
import com.learning.projectone.event.FinWalletDomainEvent;
import com.learning.projectone.exception.ResourceNotFoundException;
import com.learning.projectone.exception.UnauthorizedActionException;
import com.learning.projectone.repository.BudgetRepository;
import com.learning.projectone.repository.UserRepository;
import com.learning.projectone.repository.WalletTransactionRepository;
import com.learning.projectone.service.BudgetService;
import com.learning.projectone.util.CurrencyUtil;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class BudgetServiceImpl implements BudgetService {

    private static final Set<TransactionType> EXPENSE_TYPES = Set.of(
            TransactionType.WITHDRAWAL,
            TransactionType.TRANSFER,
            TransactionType.MERCHANT_PAYMENT,
            TransactionType.QR_PAYMENT,
            TransactionType.BILL_PAYMENT,
            TransactionType.RECURRING_PAYMENT
    );

    private final BudgetRepository budgetRepository;
    private final WalletTransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;

    public BudgetServiceImpl(
            BudgetRepository budgetRepository,
            WalletTransactionRepository transactionRepository,
            UserRepository userRepository,
            ApplicationEventPublisher eventPublisher) {
        this.budgetRepository = budgetRepository;
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    public BudgetStatusResponse upsertBudget(Long userId, BudgetRequest request) {
        String month = resolveMonth(request.monthYear());
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        Budget budget = budgetRepository.findByUserIdAndCategoryAndMonthYear(userId, request.category(), month)
                .orElseGet(() -> {
                    Budget b = new Budget();
                    b.setUser(user);
                    b.setCategory(request.category());
                    b.setMonthYear(month);
                    return b;
                });

        budget.setLimitAmount(CurrencyUtil.scale(request.limitAmount()));
        budget.setAlertThresholdPercent(request.alertThresholdPercent() != null ? request.alertThresholdPercent() : 80);
        budget.setAlertTriggered(false);
        Budget saved = budgetRepository.save(budget);
        return buildStatus(userId, saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BudgetStatusResponse> getBudgetsForMonth(Long userId, String monthYear) {
        String month = resolveMonth(monthYear);
        return budgetRepository.findByUserIdAndMonthYearOrderByCategoryAsc(userId, month)
                .stream()
                .map(b -> buildStatus(userId, b))
                .toList();
    }

    @Override
    @Transactional
    public void deleteBudget(Long userId, Long budgetId) {
        Budget budget = budgetRepository.findById(budgetId)
                .orElseThrow(() -> new ResourceNotFoundException("Budget not found: " + budgetId));
        if (!budget.getUser().getId().equals(userId)) {
            throw new UnauthorizedActionException("Cannot delete another user's budget");
        }
        budgetRepository.delete(budget);
    }

    @Override
    @Transactional
    public void evaluateBudgetThreshold(Long userId, TransactionCategory category) {
        if (userId == null || category == null) {
            return;
        }
        String currentMonth = YearMonth.now().toString();
        budgetRepository.findByUserIdAndCategoryAndMonthYear(userId, category, currentMonth)
                .ifPresent(budget -> {
                    BudgetStatusResponse status = buildStatus(userId, budget);
                    if (status.thresholdReached()) {
                        if (!budget.isAlertTriggered() || status.exceeded()) {
                            budget.setAlertTriggered(true);
                            budgetRepository.save(budget);
                        }
                        String headline = status.exceeded()
                                ? "Budget Exceeded: " + category
                                : "Budget Threshold Alert: " + category;
                        String msg = category + " spending is ₹" + status.spentAmount()
                                + " / ₹" + status.limitAmount() + " (" + status.usagePercentage() + "%)";
                        eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                                userId,
                                EventType.BUDGET_THRESHOLD_ALERT,
                                headline,
                                msg,
                                "BUDGET-" + category + "-" + currentMonth,
                                Map.of(
                                        "category", category.name(),
                                        "spentAmount", status.spentAmount(),
                                        "limitAmount", status.limitAmount(),
                                        "usagePercentage", status.usagePercentage(),
                                        "exceeded", status.exceeded()
                                ),
                                true
                        ));
                    }
                });
    }

    private BudgetStatusResponse buildStatus(Long userId, Budget budget) {
        YearMonth ym = YearMonth.parse(budget.getMonthYear());
        ZoneId zone = ZoneId.systemDefault();
        Instant start = ym.atDay(1).atStartOfDay(zone).toInstant();
        Instant end = ym.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant();

        BigDecimal spent = transactionRepository.findAllForUser(userId).stream()
                .filter(t -> t.getStatus() == TransactionStatus.SUCCESS)
                .filter(t -> t.getCategory() == budget.getCategory())
                .filter(t -> EXPENSE_TYPES.contains(t.getTransactionType()))
                .filter(t -> t.getSenderWallet() != null && t.getSenderWallet().getUser().getId().equals(userId))
                .filter(t -> !t.getCreatedAt().isBefore(start) && t.getCreatedAt().isBefore(end))
                .map(WalletTransaction::getAmount)
                .reduce(CurrencyUtil.ZERO, BigDecimal::add);

        BigDecimal limit = CurrencyUtil.scale(budget.getLimitAmount());
        BigDecimal remaining = limit.subtract(spent).max(CurrencyUtil.ZERO);
        BigDecimal pct = limit.compareTo(BigDecimal.ZERO) > 0
                ? spent.multiply(new BigDecimal("100")).divide(limit, 2, RoundingMode.HALF_UP)
                : CurrencyUtil.ZERO;
        boolean thresholdReached = pct.compareTo(BigDecimal.valueOf(budget.getAlertThresholdPercent())) >= 0;
        boolean exceeded = spent.compareTo(limit) > 0;

        return new BudgetStatusResponse(
                budget.getId(),
                budget.getCategory(),
                budget.getMonthYear(),
                limit,
                CurrencyUtil.scale(spent),
                remaining,
                pct,
                budget.getAlertThresholdPercent(),
                thresholdReached,
                exceeded
        );
    }

    private String resolveMonth(String monthYear) {
        return StringUtils.hasText(monthYear) ? monthYear.trim() : YearMonth.now().toString();
    }
}

