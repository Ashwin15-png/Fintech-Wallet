package com.learning.projectone.service.impl;

import com.learning.projectone.config.AppProperties;
import com.learning.projectone.entity.Wallet;
import com.learning.projectone.entity.WalletTransaction;
import com.learning.projectone.enums.EventType;
import com.learning.projectone.enums.LedgerEntryType;
import com.learning.projectone.enums.TransactionStatus;
import com.learning.projectone.event.FinWalletDomainEvent;
import com.learning.projectone.repository.WalletRepository;
import com.learning.projectone.repository.WalletTransactionRepository;
import com.learning.projectone.service.AsyncSettlementService;
import com.learning.projectone.service.LedgerService;
import com.learning.projectone.service.LedgerService.LedgerLine;
import com.learning.projectone.util.CurrencyUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
public class AsyncSettlementServiceImpl implements AsyncSettlementService {

    private static final Logger log = LoggerFactory.getLogger(AsyncSettlementServiceImpl.class);

    private final TaskScheduler taskScheduler;
    private final ObjectProvider<AsyncSettlementService> selfProvider;
    private final WalletTransactionRepository transactionRepository;
    private final WalletRepository walletRepository;
    private final LedgerService ledgerService;
    private final ApplicationEventPublisher eventPublisher;
    private final AppProperties appProperties;

    public AsyncSettlementServiceImpl(
            TaskScheduler taskScheduler,
            ObjectProvider<AsyncSettlementService> selfProvider,
            WalletTransactionRepository transactionRepository,
            WalletRepository walletRepository,
            LedgerService ledgerService,
            ApplicationEventPublisher eventPublisher,
            AppProperties appProperties) {
        this.taskScheduler = taskScheduler;
        this.selfProvider = selfProvider;
        this.transactionRepository = transactionRepository;
        this.walletRepository = walletRepository;
        this.ledgerService = ledgerService;
        this.eventPublisher = eventPublisher;
        this.appProperties = appProperties;
    }

    @Override
    public void scheduleTransferSettlement(Long transactionId, long delaySeconds) {
        taskScheduler.schedule(
                () -> {
                    try {
                        selfProvider.getObject().settlePendingTransfer(transactionId);
                    } catch (Exception ex) {
                        log.error("Failed async settlement for tx {}: {}", transactionId, ex.getMessage());
                    }
                },
                Instant.now().plusSeconds(Math.max(1, delaySeconds))
        );
    }

    @Override
    @Transactional
    public void settlePendingTransfer(Long transactionId) {
        WalletTransaction tx = transactionRepository.findById(transactionId).orElse(null);
        if (tx == null || tx.getStatus() != TransactionStatus.PENDING) {
            return;
        }
        Wallet senderLookup = tx.getSenderWallet();
        Wallet receiverLookup = tx.getReceiverWallet();
        if (senderLookup == null || receiverLookup == null) {
            tx.setStatus(TransactionStatus.FAILED);
            transactionRepository.save(tx);
            return;
        }

        long firstId = Math.min(senderLookup.getId(), receiverLookup.getId());
        long secondId = Math.max(senderLookup.getId(), receiverLookup.getId());
        Wallet first = walletRepository.findByIdForUpdate(firstId).orElseThrow();
        Wallet second = walletRepository.findByIdForUpdate(secondId).orElseThrow();

        Wallet sender = first.getId().equals(senderLookup.getId()) ? first : second;
        Wallet receiver = first.getId().equals(receiverLookup.getId()) ? first : second;

        BigDecimal amount = CurrencyUtil.scale(tx.getAmount());
        if (sender.getBalance().compareTo(amount) < 0) {
            tx.setStatus(TransactionStatus.FAILED);
            tx.setRiskReason("Insufficient balance at settlement time");
            transactionRepository.save(tx);
            eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                    sender.getUser().getId(),
                    EventType.PAYMENT_FAILED,
                    "Async Transfer Failed",
                    "Transfer " + tx.getTransactionReference() + " failed due to insufficient balance",
                    tx.getTransactionReference(),
                    Map.of("transactionReference", tx.getTransactionReference(), "status", "FAILED"),
                    true
            ));
            return;
        }

        BigDecimal senderAfter = CurrencyUtil.scale(sender.getBalance().subtract(amount));
        BigDecimal receiverAfter = CurrencyUtil.scale(receiver.getBalance().add(amount));
        sender.setBalance(senderAfter);
        receiver.setBalance(receiverAfter);
        walletRepository.save(sender);
        walletRepository.save(receiver);

        tx.setStatus(TransactionStatus.SUCCESS);
        tx.setTotalDebitedAmount(amount);
        transactionRepository.save(tx);

        ledgerService.recordBalancedEntries(tx, List.of(
                new LedgerLine(sender, "WALLET:" + sender.getWalletNumber(), LedgerEntryType.DEBIT,
                        amount, senderAfter, "Async P2P transfer sent"),
                new LedgerLine(receiver, "WALLET:" + receiver.getWalletNumber(), LedgerEntryType.CREDIT,
                        amount, receiverAfter, "Async P2P transfer received")
        ));

        eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                sender.getUser().getId(),
                EventType.TRANSACTION_UPDATED,
                "Transfer Settled",
                "Transfer of ₹" + amount + " to " + receiver.getUser().getFullName() + " succeeded",
                tx.getTransactionReference(),
                Map.of("transactionReference", tx.getTransactionReference(), "status", "SUCCESS",
                        "mainBalance", senderAfter),
                true
        ));
        eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                sender.getUser().getId(),
                EventType.WALLET_BALANCE_UPDATED,
                "Wallet Updated",
                "MAIN balance is now ₹" + senderAfter,
                tx.getTransactionReference(),
                Map.of("mainBalance", senderAfter),
                false
        ));
        eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                receiver.getUser().getId(),
                EventType.PAYMENT_SUCCESS,
                "Money Received",
                "Received ₹" + amount + " from " + sender.getUser().getFullName(),
                tx.getTransactionReference(),
                Map.of("mainBalance", receiverAfter, "amount", amount),
                true
        ));

        if (senderAfter.compareTo(appProperties.getWallet().getLowBalanceThreshold()) < 0) {
            eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                    sender.getUser().getId(),
                    EventType.LOW_BALANCE_ALERT,
                    "Low Balance Alert",
                    "Your MAIN wallet balance is ₹" + senderAfter + " (below ₹"
                            + appProperties.getWallet().getLowBalanceThreshold() + ")",
                    sender.getWalletNumber(),
                    Map.of("mainBalance", senderAfter),
                    true
            ));
        }
    }
}

