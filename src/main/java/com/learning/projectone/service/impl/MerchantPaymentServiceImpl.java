package com.learning.projectone.service.impl;

import com.learning.projectone.config.AppProperties;
import com.learning.projectone.dto.request.ConfirmQrRequest;
import com.learning.projectone.dto.request.CreateQrRequest;
import com.learning.projectone.dto.request.MerchantPaymentRequest;
import com.learning.projectone.dto.response.MerchantResponse;
import com.learning.projectone.dto.response.QrPaymentResponse;
import com.learning.projectone.dto.response.TransactionResponse;
import com.learning.projectone.entity.*;
import com.learning.projectone.enums.*;
import com.learning.projectone.event.FinWalletDomainEvent;
import com.learning.projectone.exception.InsufficientBalanceException;
import com.learning.projectone.exception.InvalidOperationException;
import com.learning.projectone.exception.ResourceNotFoundException;
import com.learning.projectone.repository.*;
import com.learning.projectone.service.*;
import com.learning.projectone.service.LedgerService.LedgerLine;
import com.learning.projectone.util.CurrencyUtil;
import com.learning.projectone.util.QrCodeSvgGenerator;
import com.learning.projectone.util.ReferenceGenerator;
import com.learning.projectone.util.TransactionMapper;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class MerchantPaymentServiceImpl implements MerchantPaymentService {

    private final MerchantRepository merchantRepository;
    private final QrPaymentRequestRepository qrRepository;
    private final WalletRepository walletRepository;
    private final WalletTransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final SavingsService savingsService;
    private final LedgerService ledgerService;
    private final RiskEvaluationService riskEvaluationService;
    private final BudgetService budgetService;
    private final AuditLogService auditLogService;
    private final ApplicationEventPublisher eventPublisher;
    private final AppProperties appProperties;

    public MerchantPaymentServiceImpl(
            MerchantRepository merchantRepository,
            QrPaymentRequestRepository qrRepository,
            WalletRepository walletRepository,
            WalletTransactionRepository transactionRepository,
            UserRepository userRepository,
            SavingsService savingsService,
            LedgerService ledgerService,
            RiskEvaluationService riskEvaluationService,
            BudgetService budgetService,
            AuditLogService auditLogService,
            ApplicationEventPublisher eventPublisher,
            AppProperties appProperties) {
        this.merchantRepository = merchantRepository;
        this.qrRepository = qrRepository;
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
        this.savingsService = savingsService;
        this.ledgerService = ledgerService;
        this.riskEvaluationService = riskEvaluationService;
        this.budgetService = budgetService;
        this.auditLogService = auditLogService;
        this.eventPublisher = eventPublisher;
        this.appProperties = appProperties;
    }

    @Override
    @Transactional(readOnly = true)
    public List<MerchantResponse> listActiveMerchants() {
        return merchantRepository.findByActiveTrueOrderByNameAsc()
                .stream()
                .map(this::toMerchantResponse)
                .toList();
    }

    @Override
    @Transactional
    public TransactionResponse payMerchant(Long userId, MerchantPaymentRequest request) {
        String idempotencyKey = StringUtils.hasText(request.idempotencyKey()) ? request.idempotencyKey().trim() : null;
        if (idempotencyKey != null) {
            Optional<WalletTransaction> existing = transactionRepository
                    .findByInitiatorUserIdAndIdempotencyKey(userId, idempotencyKey);
            if (existing.isPresent()) {
                return TransactionMapper.toResponse(existing.get());
            }
        }

        Merchant merchant = merchantRepository.findByMerchantCodeIgnoreCase(request.merchantCode().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Merchant not found: " + request.merchantCode()));
        if (!merchant.isActive()) {
            throw new InvalidOperationException("Merchant is currently inactive: " + merchant.getName());
        }

        BigDecimal paymentAmount = CurrencyUtil.scale(request.amount());
        if (paymentAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidOperationException("Payment amount must be greater than zero");
        }

        boolean applyRoundUp = !Boolean.FALSE.equals(request.applyRoundUp());
        return executeMerchantDebit(
                userId,
                merchant,
                paymentAmount,
                TransactionType.MERCHANT_PAYMENT,
                request.description(),
                idempotencyKey,
                null,
                applyRoundUp,
                Boolean.TRUE.equals(request.simulateFailure())
        );
    }

    @Override
    @Transactional
    public QrPaymentResponse generateQrRequest(Long userId, CreateQrRequest request) {
        Merchant merchant = merchantRepository.findByMerchantCodeIgnoreCase(request.merchantCode().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Merchant not found: " + request.merchantCode()));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        BigDecimal amount = CurrencyUtil.scale(request.amount());
        String qrRef = ReferenceGenerator.qrReference();
        String payload = "finwallet://pay?ref=" + qrRef
                + "&merchant=" + merchant.getMerchantCode()
                + "&amount=" + amount;
        String svg = QrCodeSvgGenerator.generateSvg(payload, 220);

        QrPaymentRequest qr = new QrPaymentRequest();
        qr.setQrReference(qrRef);
        qr.setMerchant(merchant);
        qr.setCreatedByUser(user);
        qr.setAmount(amount);
        qr.setCategory(merchant.getCategory());
        qr.setDescription(StringUtils.hasText(request.description())
                ? request.description().trim()
                : "Simulated QR payment to " + merchant.getName());
        qr.setStatus(QrPaymentStatus.PENDING);
        qr.setQrPayload(payload);
        qr.setQrSvg(svg);
        qr.setExpiresAt(Instant.now().plus(30, ChronoUnit.MINUTES));

        return toQrResponse(qrRepository.save(qr));
    }

    @Override
    @Transactional(readOnly = true)
    public QrPaymentResponse lookupQrRequest(String qrReference) {
        QrPaymentRequest qr = qrRepository.findByQrReference(qrReference.trim())
                .orElseThrow(() -> new ResourceNotFoundException("QR payment request not found: " + qrReference));
        return toQrResponse(qr);
    }

    @Override
    @Transactional(readOnly = true)
    public List<QrPaymentResponse> listRecentQrRequests() {
        return qrRepository.findTop25ByOrderByCreatedAtDesc()
                .stream()
                .map(this::toQrResponse)
                .toList();
    }

    @Override
    @Transactional
    public QrPaymentResponse confirmQrPayment(Long userId, ConfirmQrRequest request) {
        QrPaymentRequest qr = qrRepository.findByQrReference(request.qrReference().trim())
                .orElseThrow(() -> new ResourceNotFoundException("QR payment request not found: " + request.qrReference()));

        if (qr.getStatus() == QrPaymentStatus.PAID) {
            return toQrResponse(qr);
        }
        if (qr.getStatus() != QrPaymentStatus.PENDING) {
            throw new InvalidOperationException("QR payment request is already " + qr.getStatus());
        }
        if (qr.getExpiresAt().isBefore(Instant.now())) {
            qr.setStatus(QrPaymentStatus.EXPIRED);
            qrRepository.save(qr);
            throw new InvalidOperationException("QR payment request has expired");
        }

        boolean applyRoundUp = !Boolean.FALSE.equals(request.applyRoundUp());
        boolean simulateFailure = Boolean.TRUE.equals(request.simulateFailure());

        TransactionResponse tx = executeMerchantDebit(
                userId,
                qr.getMerchant(),
                qr.getAmount(),
                TransactionType.QR_PAYMENT,
                qr.getDescription(),
                request.idempotencyKey(),
                qr.getQrReference(),
                applyRoundUp,
                simulateFailure
        );

        qr.setTransactionReference(tx.transactionReference());
        qr.setStatus(tx.status() == TransactionStatus.SUCCESS ? QrPaymentStatus.PAID : QrPaymentStatus.FAILED);
        return toQrResponse(qrRepository.save(qr));
    }

    private TransactionResponse executeMerchantDebit(
            Long userId,
            Merchant merchant,
            BigDecimal paymentAmount,
            TransactionType txType,
            String description,
            String idempotencyKey,
            String qrReference,
            boolean applyRoundUp,
            boolean simulateFailure) {

        Wallet mainLookup = walletRepository.findByUserIdAndWalletType(userId, WalletType.MAIN)
                .orElseThrow(() -> new ResourceNotFoundException("MAIN wallet not found"));
        Wallet savingsLookup = walletRepository.findByUserIdAndWalletType(userId, WalletType.SAVINGS)
                .orElseThrow(() -> new ResourceNotFoundException("SAVINGS wallet not found"));

        if (simulateFailure) {
            WalletTransaction failedTx = new WalletTransaction();
            failedTx.setTransactionReference(ReferenceGenerator.transactionRef());
            failedTx.setIdempotencyKey(StringUtils.hasText(idempotencyKey) ? idempotencyKey.trim() : null);
            failedTx.setInitiatorUser(mainLookup.getUser());
            failedTx.setSenderWallet(mainLookup);
            failedTx.setSenderLabel(mainLookup.getUser().getFullName() + " (MAIN)");
            failedTx.setReceiverLabel(merchant.getName());
            failedTx.setAmount(paymentAmount);
            failedTx.setRoundUpAmount(CurrencyUtil.ZERO);
            failedTx.setTotalDebitedAmount(CurrencyUtil.ZERO);
            failedTx.setTransactionType(txType);
            failedTx.setStatus(TransactionStatus.FAILED);
            failedTx.setCategory(merchant.getCategory());
            failedTx.setMerchantCode(merchant.getMerchantCode());
            failedTx.setQrReference(qrReference);
            failedTx.setDescription(StringUtils.hasText(description) ? description.trim() : "Simulated merchant failure");
            failedTx = transactionRepository.save(failedTx);
            riskEvaluationService.evaluateTransaction(failedTx, userId);

            eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                    userId,
                    EventType.PAYMENT_FAILED,
                    "Merchant Payment Failed",
                    "Payment of ₹" + paymentAmount + " to " + merchant.getName() + " failed (simulated)",
                    failedTx.getTransactionReference(),
                    Map.of("transactionReference", failedTx.getTransactionReference(), "status", "FAILED"),
                    true
            ));
            return TransactionMapper.toResponse(failedTx);
        }

        long firstId = Math.min(mainLookup.getId(), savingsLookup.getId());
        long secondId = Math.max(mainLookup.getId(), savingsLookup.getId());
        Wallet first = walletRepository.findByIdForUpdate(firstId).orElseThrow();
        Wallet second = walletRepository.findByIdForUpdate(secondId).orElseThrow();
        Wallet mainWallet = first.getId().equals(mainLookup.getId()) ? first : second;
        Wallet savingsWallet = first.getId().equals(savingsLookup.getId()) ? first : second;

        if (mainWallet.getStatus() != WalletStatus.ACTIVE) {
            throw new InvalidOperationException("MAIN wallet is not active");
        }

        BigDecimal spareChange = applyRoundUp
                ? savingsService.calculateRoundUpForUser(userId, paymentAmount)
                : CurrencyUtil.ZERO;
        BigDecimal totalDebit = CurrencyUtil.scale(paymentAmount.add(spareChange));

        if (mainWallet.getBalance().compareTo(totalDebit) < 0) {
            auditLogService.logInNewTransaction(userId, mainWallet.getUser().getEmail(),
                    "MERCHANT_INSUFFICIENT_FUNDS", "WALLET", mainWallet.getWalletNumber(),
                    "Attempted payment of INR " + totalDebit + " to " + merchant.getName(),
                    RiskLevel.MEDIUM);
            throw new InsufficientBalanceException(
                    "Insufficient MAIN wallet balance (need ₹" + totalDebit + "). Available: ₹"
                            + CurrencyUtil.scale(mainWallet.getBalance()));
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

        merchant.setTotalReceived(CurrencyUtil.scale(merchant.getTotalReceived().add(paymentAmount)));
        merchant.setTransactionCount(merchant.getTransactionCount() + 1);
        merchantRepository.save(merchant);

        WalletTransaction tx = new WalletTransaction();
        tx.setTransactionReference(ReferenceGenerator.transactionRef());
        tx.setIdempotencyKey(StringUtils.hasText(idempotencyKey) ? idempotencyKey.trim() : null);
        tx.setInitiatorUser(mainWallet.getUser());
        tx.setSenderWallet(mainWallet);
        tx.setSenderLabel(mainWallet.getUser().getFullName() + " (MAIN)");
        tx.setReceiverLabel(merchant.getName());
        tx.setAmount(paymentAmount);
        tx.setRoundUpAmount(spareChange);
        tx.setTotalDebitedAmount(totalDebit);
        tx.setTransactionType(txType);
        tx.setStatus(TransactionStatus.SUCCESS);
        tx.setCategory(merchant.getCategory());
        tx.setMerchantCode(merchant.getMerchantCode());
        tx.setQrReference(qrReference);
        tx.setDescription(StringUtils.hasText(description)
                ? description.trim()
                : "Payment to " + merchant.getName());
        tx = transactionRepository.save(tx);

        List<LedgerLine> lines = new ArrayList<>();
        lines.add(new LedgerLine(mainWallet, "WALLET:" + mainWallet.getWalletNumber(), LedgerEntryType.DEBIT,
                totalDebit, mainAfter, "Payment to " + merchant.getName() + " (incl. round-up)"));
        lines.add(new LedgerLine(null, "MERCHANT:" + merchant.getMerchantCode(), LedgerEntryType.CREDIT,
                paymentAmount, null, "Merchant settlement for " + merchant.getName()));
        if (spareChange.compareTo(BigDecimal.ZERO) > 0) {
            lines.add(new LedgerLine(savingsWallet, "WALLET:" + savingsWallet.getWalletNumber(),
                    LedgerEntryType.CREDIT, spareChange, savingsAfter,
                    "Smart round-up spare change saved from ₹" + paymentAmount + " payment"));
        }
        ledgerService.recordBalancedEntries(tx, lines);

        riskEvaluationService.evaluateTransaction(tx, userId);
        budgetService.evaluateBudgetThreshold(userId, merchant.getCategory());

        auditLogService.log(userId, mainWallet.getUser().getEmail(), txType.name(),
                "WALLET_TRANSACTION", tx.getTransactionReference(),
                "Paid INR " + paymentAmount + " to " + merchant.getName() + " (round-up INR " + spareChange + ")",
                tx.getRiskLevel());

        eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                userId,
                EventType.PAYMENT_SUCCESS,
                "Payment Successful",
                "Paid ₹" + paymentAmount + " to " + merchant.getName()
                        + (spareChange.compareTo(BigDecimal.ZERO) > 0 ? " • Round-up saved ₹" + spareChange : ""),
                tx.getTransactionReference(),
                Map.of("transactionReference", tx.getTransactionReference(), "amount", paymentAmount,
                        "roundUpAmount", spareChange, "merchant", merchant.getName()),
                true
        ));
        eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                userId,
                EventType.WALLET_BALANCE_UPDATED,
                "Wallet Updated",
                "MAIN balance: ₹" + mainAfter,
                tx.getTransactionReference(),
                Map.of("mainBalance", mainAfter, "savingsBalance", savingsAfter),
                false
        ));
        if (spareChange.compareTo(BigDecimal.ZERO) > 0) {
            eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                    userId,
                    EventType.SAVINGS_UPDATED,
                    "Round-Up Micro-Savings",
                    "Rounded up ₹" + paymentAmount + " → ₹" + totalDebit + " (saved ₹" + spareChange + ")",
                    tx.getTransactionReference(),
                    Map.of("savingsBalance", savingsAfter, "roundUpAmount", spareChange),
                    false
            ));
        }

        if (mainAfter.compareTo(appProperties.getWallet().getLowBalanceThreshold()) < 0) {
            eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                    userId,
                    EventType.LOW_BALANCE_ALERT,
                    "Low Balance Alert",
                    "Your MAIN wallet balance is ₹" + mainAfter + " (below ₹"
                            + appProperties.getWallet().getLowBalanceThreshold() + ")",
                    mainWallet.getWalletNumber(),
                    Map.of("mainBalance", mainAfter),
                    true
            ));
        }

        return TransactionMapper.toResponse(tx);
    }

    private MerchantResponse toMerchantResponse(Merchant m) {
        return new MerchantResponse(
                m.getId(),
                m.getMerchantCode(),
                m.getName(),
                m.getCategory(),
                m.getDescription(),
                CurrencyUtil.scale(m.getTotalReceived()),
                m.getTransactionCount(),
                m.isActive()
        );
    }

    private QrPaymentResponse toQrResponse(QrPaymentRequest qr) {
        return new QrPaymentResponse(
                qr.getId(),
                qr.getQrReference(),
                qr.getMerchant().getMerchantCode(),
                qr.getMerchant().getName(),
                CurrencyUtil.scale(qr.getAmount()),
                qr.getCategory(),
                qr.getDescription(),
                qr.getStatus(),
                qr.getQrPayload(),
                qr.getQrSvg(),
                qr.getTransactionReference(),
                qr.getExpiresAt(),
                qr.getCreatedAt()
        );
    }
}

