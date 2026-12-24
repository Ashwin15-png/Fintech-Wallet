package com.learning.projectone.service.impl;

import com.learning.projectone.config.AppProperties;
import com.learning.projectone.dto.request.BillPaymentRequest;
import com.learning.projectone.dto.request.TopUpRequest;
import com.learning.projectone.dto.request.TransferRequest;
import com.learning.projectone.dto.request.WithdrawRequest;
import com.learning.projectone.dto.response.LedgerEntryResponse;
import com.learning.projectone.dto.response.TransactionReceiptResponse;
import com.learning.projectone.dto.response.TransactionResponse;
import com.learning.projectone.entity.User;
import com.learning.projectone.entity.Wallet;
import com.learning.projectone.entity.WalletTransaction;
import com.learning.projectone.enums.*;
import com.learning.projectone.event.FinWalletDomainEvent;
import com.learning.projectone.exception.*;
import com.learning.projectone.repository.UserRepository;
import com.learning.projectone.repository.WalletRepository;
import com.learning.projectone.repository.WalletTransactionRepository;
import com.learning.projectone.service.*;
import com.learning.projectone.service.LedgerService.LedgerLine;
import com.learning.projectone.util.CurrencyUtil;
import com.learning.projectone.util.ReferenceGenerator;
import com.learning.projectone.util.TransactionMapper;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class TransactionServiceImpl implements TransactionService {

    private final WalletRepository walletRepository;
    private final WalletTransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final LedgerService ledgerService;
    private final AuditLogService auditLogService;
    private final SavingsService savingsService;
    private final AsyncSettlementService asyncSettlementService;
    private final RiskEvaluationService riskEvaluationService;
    private final BudgetService budgetService;
    private final ApplicationEventPublisher eventPublisher;
    private final AppProperties appProperties;

    public TransactionServiceImpl(
            WalletRepository walletRepository,
            WalletTransactionRepository transactionRepository,
            UserRepository userRepository,
            LedgerService ledgerService,
            AuditLogService auditLogService,
            SavingsService savingsService,
            AsyncSettlementService asyncSettlementService,
            RiskEvaluationService riskEvaluationService,
            BudgetService budgetService,
            ApplicationEventPublisher eventPublisher,
            AppProperties appProperties) {
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
        this.ledgerService = ledgerService;
        this.auditLogService = auditLogService;
        this.savingsService = savingsService;
        this.asyncSettlementService = asyncSettlementService;
        this.riskEvaluationService = riskEvaluationService;
        this.budgetService = budgetService;
        this.eventPublisher = eventPublisher;
        this.appProperties = appProperties;
    }

    @Override
    @Transactional
    public TransactionResponse topUp(Long userId, TopUpRequest request) {
        Optional<WalletTransaction> existing = checkIdempotency(userId, request.idempotencyKey());
        if (existing.isPresent()) {
            return toResponse(existing.get());
        }

        BigDecimal amount = validatePositiveAmount(request.amount());
        Wallet mainWallet = lockWallet(userId, WalletType.MAIN);
        ensureWalletActive(mainWallet);

        BigDecimal updatedBalance = CurrencyUtil.scale(mainWallet.getBalance().add(amount));
        mainWallet.setBalance(updatedBalance);
        walletRepository.save(mainWallet);

        WalletTransaction tx = new WalletTransaction();
        tx.setTransactionReference(ReferenceGenerator.transactionRef());
        tx.setIdempotencyKey(cleanKey(request.idempotencyKey()));
        tx.setInitiatorUser(mainWallet.getUser());
        tx.setReceiverWallet(mainWallet);
        tx.setSenderLabel("FinWallet Bank Simulation");
        tx.setReceiverLabel(mainWallet.getUser().getFullName() + " (MAIN)");
        tx.setAmount(amount);
        tx.setRoundUpAmount(CurrencyUtil.ZERO);
        tx.setTotalDebitedAmount(CurrencyUtil.ZERO);
        tx.setTransactionType(TransactionType.TOP_UP);
        tx.setStatus(TransactionStatus.SUCCESS);
        tx.setCategory(TransactionCategory.OTHER);
        tx.setDescription(StringUtils.hasText(request.description())
                ? request.description().trim()
                : "Simulated wallet top-up");
        tx = transactionRepository.save(tx);

        ledgerService.recordBalancedEntries(tx, List.of(
                new LedgerLine(null, "SYSTEM:EXTERNAL_TOPUP", LedgerEntryType.DEBIT, amount, null,
                        "Simulated external funding source"),
                new LedgerLine(mainWallet, "WALLET:" + mainWallet.getWalletNumber(), LedgerEntryType.CREDIT,
                        amount, updatedBalance, "Top-up credited to MAIN wallet")
        ));

        auditLogService.log(userId, mainWallet.getUser().getEmail(), "TOP_UP",
                "WALLET_TRANSACTION", tx.getTransactionReference(),
                "Credited INR " + amount + " to MAIN wallet", tx.getRiskLevel());

        publishBalanceAndSuccessEvents(userId, tx, updatedBalance, null,
                "Wallet Top-Up Successful",
                "Added ₹" + amount + " to your MAIN wallet");

        return toResponse(tx);
    }

    @Override
    @Transactional
    public TransactionResponse withdraw(Long userId, WithdrawRequest request) {
        Optional<WalletTransaction> existing = checkIdempotency(userId, request.idempotencyKey());
        if (existing.isPresent()) {
            return toResponse(existing.get());
        }

        BigDecimal amount = validatePositiveAmount(request.amount());
        Wallet mainWallet = lockWallet(userId, WalletType.MAIN);
        ensureWalletActive(mainWallet);

        if (mainWallet.getBalance().compareTo(amount) < 0) {
            auditLogService.logInNewTransaction(userId, mainWallet.getUser().getEmail(),
                    "WITHDRAWAL_INSUFFICIENT_FUNDS", "WALLET", mainWallet.getWalletNumber(),
                    "Attempted withdrawal of INR " + amount + " with balance INR " + mainWallet.getBalance(),
                    RiskLevel.MEDIUM);
            throw new InsufficientBalanceException(
                    "Insufficient MAIN wallet balance. Available: ₹" + CurrencyUtil.scale(mainWallet.getBalance()));
        }

        BigDecimal updatedBalance = CurrencyUtil.scale(mainWallet.getBalance().subtract(amount));
        mainWallet.setBalance(updatedBalance);
        walletRepository.save(mainWallet);

        WalletTransaction tx = new WalletTransaction();
        tx.setTransactionReference(ReferenceGenerator.transactionRef());
        tx.setIdempotencyKey(cleanKey(request.idempotencyKey()));
        tx.setInitiatorUser(mainWallet.getUser());
        tx.setSenderWallet(mainWallet);
        tx.setSenderLabel(mainWallet.getUser().getFullName() + " (MAIN)");
        tx.setReceiverLabel("Simulated Bank Withdrawal");
        tx.setAmount(amount);
        tx.setRoundUpAmount(CurrencyUtil.ZERO);
        tx.setTotalDebitedAmount(amount);
        tx.setTransactionType(TransactionType.WITHDRAWAL);
        tx.setStatus(TransactionStatus.SUCCESS);
        tx.setCategory(TransactionCategory.OTHER);
        tx.setDescription(StringUtils.hasText(request.description())
                ? request.description().trim()
                : "Simulated bank withdrawal");
        tx = transactionRepository.save(tx);

        ledgerService.recordBalancedEntries(tx, List.of(
                new LedgerLine(mainWallet, "WALLET:" + mainWallet.getWalletNumber(), LedgerEntryType.DEBIT,
                        amount, updatedBalance, "Debited from MAIN wallet for withdrawal"),
                new LedgerLine(null, "SYSTEM:EXTERNAL_WITHDRAWAL", LedgerEntryType.CREDIT, amount, null,
                        "Simulated external withdrawal settlement")
        ));

        auditLogService.log(userId, mainWallet.getUser().getEmail(), "WITHDRAWAL",
                "WALLET_TRANSACTION", tx.getTransactionReference(),
                "Withdrew INR " + amount + " from MAIN wallet", tx.getRiskLevel());

        publishBalanceAndSuccessEvents(userId, tx, updatedBalance, null,
                "Withdrawal Processed",
                "Withdrew ₹" + amount + " from your MAIN wallet");
        checkLowBalanceAlert(userId, mainWallet);

        return toResponse(tx);
    }

    @Override
    @Transactional
    public TransactionResponse transfer(Long userId, TransferRequest request) {
        Optional<WalletTransaction> existing = checkIdempotency(userId, request.idempotencyKey());
        if (existing.isPresent()) {
            return toResponse(existing.get());
        }

        BigDecimal amount = validatePositiveAmount(request.amount());
        Wallet senderLookup = walletRepository.findByUserIdAndWalletType(userId, WalletType.MAIN)
                .orElseThrow(() -> new ResourceNotFoundException("Sender MAIN wallet not found"));
        Wallet recipientLookup = resolveRecipientMainWallet(request);

        if (senderLookup.getId().equals(recipientLookup.getId())) {
            throw new InvalidOperationException("Cannot transfer funds to your own MAIN wallet");
        }

        if (Boolean.TRUE.equals(request.simulateAsync())) {
            ensureWalletActive(senderLookup);
            ensureWalletActive(recipientLookup);
            if (senderLookup.getBalance().compareTo(amount) < 0) {
                throw new InsufficientBalanceException(
                        "Insufficient MAIN wallet balance. Available: ₹"
                                + CurrencyUtil.scale(senderLookup.getBalance()));
            }
            WalletTransaction pendingTx = new WalletTransaction();
            pendingTx.setTransactionReference(ReferenceGenerator.transactionRef());
            pendingTx.setIdempotencyKey(cleanKey(request.idempotencyKey()));
            pendingTx.setInitiatorUser(senderLookup.getUser());
            pendingTx.setSenderWallet(senderLookup);
            pendingTx.setReceiverWallet(recipientLookup);
            pendingTx.setSenderLabel(senderLookup.getUser().getFullName() + " (" + senderLookup.getWalletNumber() + ")");
            pendingTx.setReceiverLabel(recipientLookup.getUser().getFullName() + " (" + recipientLookup.getWalletNumber() + ")");
            pendingTx.setAmount(amount);
            pendingTx.setRoundUpAmount(CurrencyUtil.ZERO);
            pendingTx.setTotalDebitedAmount(CurrencyUtil.ZERO);
            pendingTx.setTransactionType(TransactionType.TRANSFER);
            pendingTx.setStatus(TransactionStatus.PENDING);
            pendingTx.setCategory(request.category() != null ? request.category() : TransactionCategory.OTHER);
            pendingTx.setDescription(StringUtils.hasText(request.description())
                    ? request.description().trim()
                    : "Async peer-to-peer transfer");
            pendingTx = transactionRepository.save(pendingTx);

            eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                    userId,
                    EventType.TRANSACTION_CREATED,
                    "Transfer Initiated",
                    "Transfer of ₹" + amount + " to " + recipientLookup.getUser().getFullName() + " is processing",
                    pendingTx.getTransactionReference(),
                    Map.of("transactionReference", pendingTx.getTransactionReference(), "status", "PENDING"),
                    true
            ));

            asyncSettlementService.scheduleTransferSettlement(pendingTx.getId(), 2);
            return toResponse(pendingTx);
        }

        // Lock wallets in deterministic ascending ID order to prevent database deadlocks
        long firstId = Math.min(senderLookup.getId(), recipientLookup.getId());
        long secondId = Math.max(senderLookup.getId(), recipientLookup.getId());
        Wallet firstLocked = walletRepository.findByIdForUpdate(firstId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found: " + firstId));
        Wallet secondLocked = walletRepository.findByIdForUpdate(secondId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found: " + secondId));

        Wallet senderWallet = firstLocked.getId().equals(senderLookup.getId()) ? firstLocked : secondLocked;
        Wallet receiverWallet = firstLocked.getId().equals(recipientLookup.getId()) ? firstLocked : secondLocked;

        ensureWalletActive(senderWallet);
        ensureWalletActive(receiverWallet);

        if (senderWallet.getBalance().compareTo(amount) < 0) {
            auditLogService.logInNewTransaction(userId, senderWallet.getUser().getEmail(),
                    "TRANSFER_INSUFFICIENT_FUNDS", "WALLET", senderWallet.getWalletNumber(),
                    "Attempted transfer of INR " + amount + " with balance INR " + senderWallet.getBalance(),
                    RiskLevel.MEDIUM);
            throw new InsufficientBalanceException(
                    "Insufficient MAIN wallet balance. Available: ₹" + CurrencyUtil.scale(senderWallet.getBalance()));
        }

        BigDecimal senderNewBalance = CurrencyUtil.scale(senderWallet.getBalance().subtract(amount));
        BigDecimal receiverNewBalance = CurrencyUtil.scale(receiverWallet.getBalance().add(amount));

        senderWallet.setBalance(senderNewBalance);
        receiverWallet.setBalance(receiverNewBalance);
        walletRepository.save(senderWallet);
        walletRepository.save(receiverWallet);

        WalletTransaction tx = new WalletTransaction();
        tx.setTransactionReference(ReferenceGenerator.transactionRef());
        tx.setIdempotencyKey(cleanKey(request.idempotencyKey()));
        tx.setInitiatorUser(senderWallet.getUser());
        tx.setSenderWallet(senderWallet);
        tx.setReceiverWallet(receiverWallet);
        tx.setSenderLabel(senderWallet.getUser().getFullName() + " (" + senderWallet.getWalletNumber() + ")");
        tx.setReceiverLabel(receiverWallet.getUser().getFullName() + " (" + receiverWallet.getWalletNumber() + ")");
        tx.setAmount(amount);
        tx.setRoundUpAmount(CurrencyUtil.ZERO);
        tx.setTotalDebitedAmount(amount);
        tx.setTransactionType(TransactionType.TRANSFER);
        tx.setStatus(TransactionStatus.SUCCESS);
        tx.setCategory(request.category() != null ? request.category() : TransactionCategory.OTHER);
        tx.setDescription(StringUtils.hasText(request.description())
                ? request.description().trim()
                : "Peer-to-peer wallet transfer");
        tx = transactionRepository.save(tx);

        ledgerService.recordBalancedEntries(tx, List.of(
                new LedgerLine(senderWallet, "WALLET:" + senderWallet.getWalletNumber(), LedgerEntryType.DEBIT,
                        amount, senderNewBalance, "P2P transfer sent to " + receiverWallet.getUser().getFullName()),
                new LedgerLine(receiverWallet, "WALLET:" + receiverWallet.getWalletNumber(), LedgerEntryType.CREDIT,
                        amount, receiverNewBalance, "P2P transfer received from " + senderWallet.getUser().getFullName())
        ));

        auditLogService.log(userId, senderWallet.getUser().getEmail(), "P2P_TRANSFER",
                "WALLET_TRANSACTION", tx.getTransactionReference(),
                "Transferred INR " + amount + " to " + receiverWallet.getUser().getEmail(), tx.getRiskLevel());

        riskEvaluationService.evaluateTransaction(tx, userId);
        budgetService.evaluateBudgetThreshold(userId, tx.getCategory());

        publishBalanceAndSuccessEvents(userId, tx, senderNewBalance, null,
                "Transfer Sent",
                "Sent ₹" + amount + " to " + receiverWallet.getUser().getFullName());
        checkLowBalanceAlert(userId, senderWallet);

        eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                receiverWallet.getUser().getId(),
                EventType.PAYMENT_SUCCESS,
                "Money Received",
                "Received ₹" + amount + " from " + senderWallet.getUser().getFullName(),
                tx.getTransactionReference(),
                Map.of("mainBalance", receiverNewBalance, "amount", amount),
                true
        ));
        eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                receiverWallet.getUser().getId(),
                EventType.WALLET_BALANCE_UPDATED,
                "Wallet Updated",
                "MAIN balance credited ₹" + amount,
                tx.getTransactionReference(),
                Map.of("mainBalance", receiverNewBalance),
                false
        ));

        return toResponse(tx);
    }

    @Override
    @Transactional
    public TransactionResponse payBill(Long userId, BillPaymentRequest request) {
        Optional<WalletTransaction> existing = checkIdempotency(userId, request.idempotencyKey());
        if (existing.isPresent()) {
            return toResponse(existing.get());
        }

        BigDecimal billAmount = validatePositiveAmount(request.amount());
        boolean applyRoundUp = !Boolean.FALSE.equals(request.applyRoundUp());
        BigDecimal spareChange = applyRoundUp
                ? savingsService.calculateRoundUpForUser(userId, billAmount)
                : CurrencyUtil.ZERO;
        BigDecimal totalDebit = CurrencyUtil.scale(billAmount.add(spareChange));

        Wallet mainLookup = walletRepository.findByUserIdAndWalletType(userId, WalletType.MAIN)
                .orElseThrow(() -> new ResourceNotFoundException("MAIN wallet not found"));
        Wallet savingsLookup = walletRepository.findByUserIdAndWalletType(userId, WalletType.SAVINGS)
                .orElseThrow(() -> new ResourceNotFoundException("SAVINGS wallet not found"));

        long firstId = Math.min(mainLookup.getId(), savingsLookup.getId());
        long secondId = Math.max(mainLookup.getId(), savingsLookup.getId());
        Wallet first = walletRepository.findByIdForUpdate(firstId).orElseThrow();
        Wallet second = walletRepository.findByIdForUpdate(secondId).orElseThrow();
        Wallet mainWallet = first.getId().equals(mainLookup.getId()) ? first : second;
        Wallet savingsWallet = first.getId().equals(savingsLookup.getId()) ? first : second;

        ensureWalletActive(mainWallet);

        if (mainWallet.getBalance().compareTo(totalDebit) < 0) {
            throw new InsufficientBalanceException(
                    "Insufficient MAIN wallet balance for bill payment (required ₹" + totalDebit
                            + "). Available: ₹" + CurrencyUtil.scale(mainWallet.getBalance()));
        }

        BigDecimal mainAfter = CurrencyUtil.scale(mainWallet.getBalance().subtract(totalDebit));
        mainWallet.setBalance(mainAfter);
        walletRepository.save(mainWallet);

        BigDecimal savingsAfter = CurrencyUtil.scale(savingsWallet.getBalance());
        if (spareChange.compareTo(BigDecimal.ZERO) > 0) {
            savingsAfter = CurrencyUtil.scale(savingsAfter.add(spareChange));
            savingsWallet.setBalance(savingsAfter);
            walletRepository.save(savingsWallet);
            savingsService.recordAutoSaved(userId, spareChange);
        }

        WalletTransaction tx = new WalletTransaction();
        tx.setTransactionReference(ReferenceGenerator.transactionRef());
        tx.setIdempotencyKey(cleanKey(request.idempotencyKey()));
        tx.setInitiatorUser(mainWallet.getUser());
        tx.setSenderWallet(mainWallet);
        tx.setSenderLabel(mainWallet.getUser().getFullName() + " (MAIN)");
        tx.setReceiverLabel(request.billerName().trim() + " [" + request.billType().name() + "]");
        tx.setAmount(billAmount);
        tx.setRoundUpAmount(spareChange);
        tx.setTotalDebitedAmount(totalDebit);
        tx.setTransactionType(TransactionType.BILL_PAYMENT);
        tx.setStatus(TransactionStatus.SUCCESS);
        tx.setCategory(request.category() != null ? request.category() : TransactionCategory.BILLS);
        tx.setDescription(StringUtils.hasText(request.description())
                ? request.description().trim()
                : request.billType().name() + " bill payment");
        tx = transactionRepository.save(tx);

        List<LedgerLine> lines = new ArrayList<>();
        lines.add(new LedgerLine(mainWallet, "WALLET:" + mainWallet.getWalletNumber(), LedgerEntryType.DEBIT,
                totalDebit, mainAfter, "Bill payment + round-up debit for " + request.billerName()));
        lines.add(new LedgerLine(null, "BILLER:" + request.billType().name(), LedgerEntryType.CREDIT,
                billAmount, null, "Simulated biller settlement for " + request.billerName()));
        if (spareChange.compareTo(BigDecimal.ZERO) > 0) {
            lines.add(new LedgerLine(savingsWallet, "WALLET:" + savingsWallet.getWalletNumber(),
                    LedgerEntryType.CREDIT, spareChange, savingsAfter, "Smart round-up micro-savings"));
        }
        ledgerService.recordBalancedEntries(tx, lines);

        auditLogService.log(userId, mainWallet.getUser().getEmail(), "BILL_PAYMENT",
                "WALLET_TRANSACTION", tx.getTransactionReference(),
                "Paid INR " + billAmount + " to " + request.billerName() + " (round-up INR " + spareChange + ")",
                tx.getRiskLevel());

        riskEvaluationService.evaluateTransaction(tx, userId);
        budgetService.evaluateBudgetThreshold(userId, tx.getCategory());

        publishBalanceAndSuccessEvents(userId, tx, mainAfter,
                spareChange.compareTo(BigDecimal.ZERO) > 0 ? savingsAfter : null,
                "Bill Paid Successfully",
                "Paid ₹" + billAmount + " to " + request.billerName()
                        + (spareChange.compareTo(BigDecimal.ZERO) > 0 ? " + ₹" + spareChange + " auto-saved" : ""));
        checkLowBalanceAlert(userId, mainWallet);

        return toResponse(tx);
    }

    @Override
    @Transactional
    public TransactionResponse creditSystemReward(Long userId, BigDecimal amount, TransactionType type, String description) {
        BigDecimal scaled = validatePositiveAmount(amount);
        Wallet mainWallet = lockWallet(userId, WalletType.MAIN);
        ensureWalletActive(mainWallet);

        BigDecimal updatedBalance = CurrencyUtil.scale(mainWallet.getBalance().add(scaled));
        mainWallet.setBalance(updatedBalance);
        walletRepository.save(mainWallet);

        boolean isSalary = type == TransactionType.SALARY_CREDIT;
        WalletTransaction tx = new WalletTransaction();
        tx.setTransactionReference(ReferenceGenerator.transactionRef());
        tx.setInitiatorUser(mainWallet.getUser());
        tx.setReceiverWallet(mainWallet);
        tx.setSenderLabel(isSalary ? "Simulated Payroll Disbursement" : "FinWallet Cashback Rewards");
        tx.setReceiverLabel(mainWallet.getUser().getFullName() + " (MAIN)");
        tx.setAmount(scaled);
        tx.setRoundUpAmount(CurrencyUtil.ZERO);
        tx.setTotalDebitedAmount(CurrencyUtil.ZERO);
        tx.setTransactionType(type);
        tx.setStatus(TransactionStatus.SUCCESS);
        tx.setCategory(TransactionCategory.OTHER);
        tx.setDescription(description);
        tx = transactionRepository.save(tx);

        ledgerService.recordBalancedEntries(tx, List.of(
                new LedgerLine(null, isSalary ? "SYSTEM:SALARY_POOL" : "SYSTEM:CASHBACK_POOL",
                        LedgerEntryType.DEBIT, scaled, null, description),
                new LedgerLine(mainWallet, "WALLET:" + mainWallet.getWalletNumber(),
                        LedgerEntryType.CREDIT, scaled, updatedBalance, description)
        ));

        publishBalanceAndSuccessEvents(userId, tx, updatedBalance, null,
                isSalary ? "Salary Credited" : "Cashback Credited",
                description + " (₹" + scaled + ")");

        return toResponse(tx);
    }

    @Override
    @Transactional
    public TransactionResponse recordForcedFailure(Long userId, BigDecimal amount, String receiverLabel, String description) {
        BigDecimal scaled = validatePositiveAmount(amount);
        Wallet mainWallet = walletRepository.findByUserIdAndWalletType(userId, WalletType.MAIN)
                .orElseThrow(() -> new ResourceNotFoundException("MAIN wallet not found"));
        WalletTransaction tx = new WalletTransaction();
        tx.setTransactionReference(ReferenceGenerator.transactionRef());
        tx.setInitiatorUser(mainWallet.getUser());
        tx.setSenderWallet(mainWallet);
        tx.setSenderLabel(mainWallet.getUser().getFullName() + " (MAIN)");
        tx.setReceiverLabel(receiverLabel);
        tx.setAmount(scaled);
        tx.setRoundUpAmount(CurrencyUtil.ZERO);
        tx.setTotalDebitedAmount(CurrencyUtil.ZERO);
        tx.setTransactionType(TransactionType.MERCHANT_PAYMENT);
        tx.setStatus(TransactionStatus.FAILED);
        tx.setCategory(TransactionCategory.OTHER);
        tx.setRiskLevel(RiskLevel.MEDIUM);
        tx.setRiskReason("Simulated failed payment rule triggered");
        tx.setFlagged(true);
        tx.setDescription(description);
        tx = transactionRepository.save(tx);

        eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                userId,
                EventType.PAYMENT_FAILED,
                "Payment Failed (Simulated)",
                "Payment of ₹" + scaled + " to " + receiverLabel + " failed: " + description,
                tx.getTransactionReference(),
                Map.of("transactionReference", tx.getTransactionReference(), "status", "FAILED"),
                true
        ));

        return toResponse(tx);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TransactionResponse> getUserTransactions(
            Long userId,
            TransactionType type,
            TransactionStatus status,
            TransactionCategory category) {
        return transactionRepository.findAllForUser(userId)
                .stream()
                .filter(t -> type == null || t.getTransactionType() == type)
                .filter(t -> status == null || t.getStatus() == status)
                .filter(t -> category == null || t.getCategory() == category)
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public TransactionReceiptResponse getReceipt(Long userId, boolean isAdmin, String transactionReference) {
        WalletTransaction tx = transactionRepository.findByTransactionReference(transactionReference)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + transactionReference));

        boolean ownsTransaction = (tx.getInitiatorUser() != null && tx.getInitiatorUser().getId().equals(userId))
                || (tx.getSenderWallet() != null && tx.getSenderWallet().getUser().getId().equals(userId))
                || (tx.getReceiverWallet() != null && tx.getReceiverWallet().getUser().getId().equals(userId));

        if (!isAdmin && !ownsTransaction) {
            throw new UnauthorizedActionException("You are not authorized to view this receipt");
        }

        List<LedgerEntryResponse> entries = ledgerService.getEntriesForTransaction(tx.getId());
        BigDecimal debits = entries.stream()
                .filter(e -> e.entryType() == LedgerEntryType.DEBIT)
                .map(LedgerEntryResponse::amount)
                .reduce(CurrencyUtil.ZERO, BigDecimal::add);
        BigDecimal credits = entries.stream()
                .filter(e -> e.entryType() == LedgerEntryType.CREDIT)
                .map(LedgerEntryResponse::amount)
                .reduce(CurrencyUtil.ZERO, BigDecimal::add);
        boolean balanced = !entries.isEmpty() && debits.compareTo(credits) == 0;

        return new TransactionReceiptResponse(toResponse(tx), entries, debits, credits, balanced);
    }

    @Override
    public TransactionResponse toResponse(WalletTransaction tx) {
        return TransactionMapper.toResponse(tx);
    }

    private void publishBalanceAndSuccessEvents(
            Long userId,
            WalletTransaction tx,
            BigDecimal mainBalance,
            BigDecimal savingsBalance,
            String title,
            String message) {
        eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                userId,
                EventType.PAYMENT_SUCCESS,
                title,
                message,
                tx.getTransactionReference(),
                Map.of(
                        "transactionReference", tx.getTransactionReference(),
                        "amount", tx.getAmount(),
                        "roundUpAmount", tx.getRoundUpAmount(),
                        "type", tx.getTransactionType().name()
                ),
                true
        ));
        eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                userId,
                EventType.WALLET_BALANCE_UPDATED,
                "Wallet Updated",
                "MAIN balance: ₹" + mainBalance,
                tx.getTransactionReference(),
                savingsBalance != null
                        ? Map.of("mainBalance", mainBalance, "savingsBalance", savingsBalance)
                        : Map.of("mainBalance", mainBalance),
                false
        ));
        if (savingsBalance != null) {
            eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                    userId,
                    EventType.SAVINGS_UPDATED,
                    "Auto Round-Up Saved",
                    "Saved ₹" + tx.getRoundUpAmount() + " into your SAVINGS wallet",
                    tx.getTransactionReference(),
                    Map.of("savingsBalance", savingsBalance, "roundUpAmount", tx.getRoundUpAmount()),
                    false
            ));
        }
    }

    private void checkLowBalanceAlert(Long userId, Wallet mainWallet) {
        BigDecimal threshold = appProperties.getWallet().getLowBalanceThreshold();
        if (mainWallet.getBalance().compareTo(threshold) < 0) {
            eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                    userId,
                    EventType.LOW_BALANCE_ALERT,
                    "Low Balance Alert",
                    "Your MAIN wallet balance is ₹" + CurrencyUtil.scale(mainWallet.getBalance())
                            + " (below ₹" + threshold + ")",
                    mainWallet.getWalletNumber(),
                    Map.of("mainBalance", mainWallet.getBalance(), "threshold", threshold),
                    true
            ));
        }
    }

    private Optional<WalletTransaction> checkIdempotency(Long userId, String key) {
        String cleaned = cleanKey(key);
        if (cleaned == null) {
            return Optional.empty();
        }
        return transactionRepository.findByInitiatorUserIdAndIdempotencyKey(userId, cleaned);
    }

    private String cleanKey(String key) {
        return StringUtils.hasText(key) ? key.trim() : null;
    }

    private Wallet lockWallet(Long userId, WalletType type) {
        return walletRepository.findByUserIdAndWalletTypeForUpdate(userId, type)
                .orElseThrow(() -> new ResourceNotFoundException(type + " wallet not found for user " + userId));
    }

    private Wallet resolveRecipientMainWallet(TransferRequest request) {
        if (StringUtils.hasText(request.recipientWalletNumber())) {
            Wallet target = walletRepository.findByWalletNumber(request.recipientWalletNumber().trim())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Recipient wallet not found: " + request.recipientWalletNumber()));
            if (target.getWalletType() != WalletType.MAIN) {
                throw new InvalidOperationException("P2P transfers can only target a MAIN wallet");
            }
            return target;
        }
        if (StringUtils.hasText(request.recipientEmail())) {
            User recipient = userRepository.findByEmailIgnoreCase(request.recipientEmail().trim())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Recipient user not found: " + request.recipientEmail()));
            return walletRepository.findByUserIdAndWalletType(recipient.getId(), WalletType.MAIN)
                    .orElseThrow(() -> new ResourceNotFoundException("Recipient MAIN wallet not found"));
        }
        throw new InvalidOperationException("Either recipientEmail or recipientWalletNumber must be provided");
    }

    private BigDecimal validatePositiveAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidOperationException("Transaction amount must be greater than zero");
        }
        return CurrencyUtil.scale(amount);
    }

    private void ensureWalletActive(Wallet wallet) {
        if (wallet.getStatus() != WalletStatus.ACTIVE) {
            throw new InvalidOperationException("Wallet " + wallet.getWalletNumber() + " is " + wallet.getStatus());
        }
    }
}
