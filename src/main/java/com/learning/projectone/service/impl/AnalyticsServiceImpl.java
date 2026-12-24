package com.learning.projectone.service.impl;

import com.learning.projectone.dto.response.AnalyticsSummaryResponse;
import com.learning.projectone.dto.response.AnalyticsSummaryResponse.TrendPoint;
import com.learning.projectone.entity.Wallet;
import com.learning.projectone.entity.WalletTransaction;
import com.learning.projectone.enums.TransactionCategory;
import com.learning.projectone.enums.TransactionStatus;
import com.learning.projectone.enums.TransactionType;
import com.learning.projectone.enums.WalletType;
import com.learning.projectone.repository.WalletRepository;
import com.learning.projectone.repository.WalletTransactionRepository;
import com.learning.projectone.service.AnalyticsService;
import com.learning.projectone.util.CurrencyUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class AnalyticsServiceImpl implements AnalyticsService {

    private static final Set<TransactionType> INCOME_TYPES = Set.of(
            TransactionType.TOP_UP,
            TransactionType.CASHBACK,
            TransactionType.SALARY_CREDIT
    );

    private static final Set<TransactionType> EXPENSE_TYPES = Set.of(
            TransactionType.WITHDRAWAL,
            TransactionType.TRANSFER,
            TransactionType.MERCHANT_PAYMENT,
            TransactionType.QR_PAYMENT,
            TransactionType.BILL_PAYMENT,
            TransactionType.RECURRING_PAYMENT
    );

    private final WalletTransactionRepository transactionRepository;
    private final WalletRepository walletRepository;

    public AnalyticsServiceImpl(
            WalletTransactionRepository transactionRepository,
            WalletRepository walletRepository) {
        this.transactionRepository = transactionRepository;
        this.walletRepository = walletRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public AnalyticsSummaryResponse getUserAnalytics(Long userId, String monthYear) {
        YearMonth ym = StringUtils.hasText(monthYear) ? YearMonth.parse(monthYear.trim()) : YearMonth.now();
        ZoneId zone = ZoneId.systemDefault();
        Instant monthStart = ym.atDay(1).atStartOfDay(zone).toInstant();
        Instant monthEnd = ym.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant();
        Instant weekStart = Instant.now().minus(7, ChronoUnit.DAYS);

        List<WalletTransaction> all = transactionRepository.findAllForUser(userId).stream()
                .filter(t -> t.getStatus() == TransactionStatus.SUCCESS)
                .toList();

        List<WalletTransaction> monthly = all.stream()
                .filter(t -> !t.getCreatedAt().isBefore(monthStart) && t.getCreatedAt().isBefore(monthEnd))
                .toList();

        BigDecimal totalIncome = CurrencyUtil.ZERO;
        BigDecimal totalExpenses = CurrencyUtil.ZERO;
        BigDecimal totalRoundUpSaved = CurrencyUtil.ZERO;
        BigDecimal manualSavings = CurrencyUtil.ZERO;

        Map<String, BigDecimal> categoryExpenses = new LinkedHashMap<>();
        for (TransactionCategory cat : TransactionCategory.values()) {
            categoryExpenses.put(cat.name(), CurrencyUtil.ZERO);
        }

        for (WalletTransaction tx : monthly) {
            boolean isReceiver = tx.getReceiverWallet() != null
                    && tx.getReceiverWallet().getUser().getId().equals(userId);
            boolean isSender = tx.getSenderWallet() != null
                    && tx.getSenderWallet().getUser().getId().equals(userId);

            if (INCOME_TYPES.contains(tx.getTransactionType())
                    || (tx.getTransactionType() == TransactionType.TRANSFER && isReceiver && !isSender)) {
                totalIncome = totalIncome.add(tx.getAmount());
            } else if (EXPENSE_TYPES.contains(tx.getTransactionType()) && isSender) {
                totalExpenses = totalExpenses.add(tx.getAmount());
                String catKey = tx.getCategory() != null ? tx.getCategory().name() : TransactionCategory.OTHER.name();
                categoryExpenses.put(catKey, CurrencyUtil.scale(categoryExpenses.get(catKey).add(tx.getAmount())));
            } else if (tx.getTransactionType() == TransactionType.SAVINGS_DEPOSIT) {
                manualSavings = manualSavings.add(tx.getAmount());
            }

            if (isSender && tx.getRoundUpAmount() != null) {
                totalRoundUpSaved = totalRoundUpSaved.add(tx.getRoundUpAmount());
            }
        }

        BigDecimal savingsWalletBalance = walletRepository.findByUserIdAndWalletType(userId, WalletType.SAVINGS)
                .map(Wallet::getBalance)
                .orElse(CurrencyUtil.ZERO);

        BigDecimal totalSavedThisMonth = CurrencyUtil.scale(totalRoundUpSaved.add(manualSavings));
        BigDecimal netCashflow = CurrencyUtil.scale(totalIncome.subtract(totalExpenses));
        BigDecimal savingsRate = totalIncome.compareTo(BigDecimal.ZERO) > 0
                ? totalSavedThisMonth.multiply(new BigDecimal("100"))
                        .divide(totalIncome, 2, RoundingMode.HALF_UP)
                : (savingsWalletBalance.compareTo(BigDecimal.ZERO) > 0 ? new BigDecimal("100.00") : CurrencyUtil.ZERO);

        long weeklyCount = all.stream()
                .filter(t -> !t.getCreatedAt().isBefore(weekStart))
                .count();

        // Build 7-day trend
        LocalDate today = LocalDate.now(zone);
        List<TrendPoint> trend = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            Instant dStart = day.atStartOfDay(zone).toInstant();
            Instant dEnd = day.plusDays(1).atStartOfDay(zone).toInstant();
            BigDecimal daySpend = CurrencyUtil.ZERO;
            BigDecimal daySaved = CurrencyUtil.ZERO;

            for (WalletTransaction tx : all) {
                if (!tx.getCreatedAt().isBefore(dStart) && tx.getCreatedAt().isBefore(dEnd)) {
                    boolean isSender = tx.getSenderWallet() != null
                            && tx.getSenderWallet().getUser().getId().equals(userId);
                    if (isSender && EXPENSE_TYPES.contains(tx.getTransactionType())) {
                        daySpend = daySpend.add(tx.getAmount());
                    }
                    if (isSender && tx.getRoundUpAmount() != null) {
                        daySaved = daySaved.add(tx.getRoundUpAmount());
                    }
                    if (tx.getTransactionType() == TransactionType.SAVINGS_DEPOSIT && isSender) {
                        daySaved = daySaved.add(tx.getAmount());
                    }
                }
            }
            trend.add(new TrendPoint(day.toString(), CurrencyUtil.scale(daySpend), CurrencyUtil.scale(daySaved)));
        }

        return new AnalyticsSummaryResponse(
                ym.toString(),
                CurrencyUtil.scale(totalIncome),
                CurrencyUtil.scale(totalExpenses),
                totalSavedThisMonth,
                netCashflow,
                savingsRate,
                all.size(),
                weeklyCount,
                monthly.size(),
                categoryExpenses,
                trend
        );
    }
}

