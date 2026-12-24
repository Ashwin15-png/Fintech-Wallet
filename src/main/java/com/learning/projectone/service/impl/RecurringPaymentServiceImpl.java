package com.learning.projectone.service.impl;

import com.learning.projectone.dto.request.BillPaymentRequest;
import com.learning.projectone.dto.request.CreateRecurringPaymentRequest;
import com.learning.projectone.dto.response.RecurringPaymentResponse;
import com.learning.projectone.dto.response.TransactionResponse;
import com.learning.projectone.entity.RecurringPayment;
import com.learning.projectone.entity.User;
import com.learning.projectone.enums.SavingsFrequency;
import com.learning.projectone.enums.TransactionCategory;
import com.learning.projectone.exception.ResourceNotFoundException;
import com.learning.projectone.exception.UnauthorizedActionException;
import com.learning.projectone.repository.RecurringPaymentRepository;
import com.learning.projectone.repository.UserRepository;
import com.learning.projectone.service.RecurringPaymentService;
import com.learning.projectone.service.TransactionService;
import com.learning.projectone.util.CurrencyUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class RecurringPaymentServiceImpl implements RecurringPaymentService {

    private final RecurringPaymentRepository recurringRepository;
    private final UserRepository userRepository;
    private final TransactionService transactionService;

    public RecurringPaymentServiceImpl(
            RecurringPaymentRepository recurringRepository,
            UserRepository userRepository,
            TransactionService transactionService) {
        this.recurringRepository = recurringRepository;
        this.userRepository = userRepository;
        this.transactionService = transactionService;
    }

    @Override
    @Transactional
    public RecurringPaymentResponse createSchedule(Long userId, CreateRecurringPaymentRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        RecurringPayment rp = new RecurringPayment();
        rp.setUser(user);
        rp.setTitle(request.title().trim());
        rp.setBillerName(request.billerName().trim());
        rp.setBillType(request.billType());
        rp.setCategory(request.category() != null ? request.category() : TransactionCategory.BILLS);
        rp.setAmount(CurrencyUtil.scale(request.amount()));
        rp.setFrequency(request.frequency());
        rp.setApplyRoundUp(!Boolean.FALSE.equals(request.applyRoundUp()));
        rp.setActive(true);
        rp.setNextRunAt(computeNextRun(request.frequency()));

        return toResponse(recurringRepository.save(rp));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecurringPaymentResponse> getUserSchedules(Long userId) {
        return recurringRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public RecurringPaymentResponse toggleSchedule(Long userId, Long scheduleId, boolean active) {
        RecurringPayment rp = recurringRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Recurring payment not found: " + scheduleId));
        if (!rp.getUser().getId().equals(userId)) {
            throw new UnauthorizedActionException("Cannot modify another user's recurring payment");
        }
        rp.setActive(active);
        return toResponse(recurringRepository.save(rp));
    }

    @Override
    @Transactional
    public TransactionResponse executeNow(Long userId, Long scheduleId) {
        RecurringPayment rp = recurringRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Recurring payment not found: " + scheduleId));
        if (!rp.getUser().getId().equals(userId)) {
            throw new UnauthorizedActionException("Cannot execute another user's recurring payment");
        }
        return runSingle(rp);
    }

    @Override
    @Transactional
    public int runDueRecurringPayments() {
        List<RecurringPayment> due = recurringRepository.findByActiveTrueAndNextRunAtBefore(Instant.now());
        int count = 0;
        for (RecurringPayment rp : due) {
            try {
                runSingle(rp);
                count++;
            } catch (Exception ex) {
                rp.setNextRunAt(computeNextRun(rp.getFrequency()));
                recurringRepository.save(rp);
            }
        }
        return count;
    }

    private TransactionResponse runSingle(RecurringPayment rp) {
        TransactionResponse tx = transactionService.payBill(
                rp.getUser().getId(),
                new BillPaymentRequest(
                        rp.getBillerName(),
                        rp.getBillType(),
                        rp.getAmount(),
                        rp.getCategory(),
                        "Recurring: " + rp.getTitle(),
                        null,
                        rp.isApplyRoundUp()
                )
        );
        rp.setLastRunAt(Instant.now());
        rp.setNextRunAt(computeNextRun(rp.getFrequency()));
        rp.setRunCount(rp.getRunCount() + 1);
        recurringRepository.save(rp);
        return tx;
    }

    private Instant computeNextRun(SavingsFrequency frequency) {
        Instant now = Instant.now();
        return switch (frequency) {
            case DAILY -> now.plus(1, ChronoUnit.DAYS);
            case WEEKLY -> now.plus(7, ChronoUnit.DAYS);
            case MONTHLY -> now.plus(30, ChronoUnit.DAYS);
        };
    }

    private RecurringPaymentResponse toResponse(RecurringPayment rp) {
        return new RecurringPaymentResponse(
                rp.getId(),
                rp.getTitle(),
                rp.getBillerName(),
                rp.getBillType(),
                rp.getCategory(),
                CurrencyUtil.scale(rp.getAmount()),
                rp.getFrequency(),
                rp.isApplyRoundUp(),
                rp.isActive(),
                rp.getLastRunAt(),
                rp.getNextRunAt(),
                rp.getRunCount()
        );
    }
}

