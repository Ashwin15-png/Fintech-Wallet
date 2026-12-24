package com.learning.projectone;

import com.learning.projectone.dto.request.*;
import com.learning.projectone.dto.response.*;
import com.learning.projectone.entity.Merchant;
import com.learning.projectone.entity.User;
import com.learning.projectone.entity.Wallet;
import com.learning.projectone.entity.WalletTransaction;
import com.learning.projectone.enums.*;
import com.learning.projectone.event.FinWalletDomainEvent;
import com.learning.projectone.exception.InsufficientBalanceException;
import com.learning.projectone.exception.InvalidOperationException;
import com.learning.projectone.repository.*;
import com.learning.projectone.service.*;
import com.learning.projectone.service.LedgerService.LedgerLine;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class FinWalletIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private AuthService authService;
    @Autowired private WalletService walletService;
    @Autowired private TransactionService transactionService;
    @Autowired private LedgerService ledgerService;
    @Autowired private SavingsService savingsService;
    @Autowired private MerchantPaymentService merchantPaymentService;
    @Autowired private BudgetService budgetService;
    @Autowired private NotificationService notificationService;
    @Autowired private SseEventService sseEventService;
    @Autowired private RecurringPaymentService recurringPaymentService;
    @Autowired private AsyncSettlementService asyncSettlementService;

    @Autowired private UserRepository userRepository;
    @Autowired private WalletRepository walletRepository;
    @Autowired private WalletTransactionRepository transactionRepository;
    @Autowired private LedgerEntryRepository ledgerEntryRepository;
    @Autowired private SavingsGoalRepository goalRepository;
    @Autowired private SavingsRuleRepository ruleRepository;
    @Autowired private BudgetRepository budgetRepository;
    @Autowired private RecurringPaymentRepository recurringPaymentRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private MerchantRepository merchantRepository;
    @Autowired private QrPaymentRequestRepository qrRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ApplicationEvents applicationEvents;

    private final List<Long> createdUserIds = new ArrayList<>();
    private final List<String> createdMerchantCodes = new ArrayList<>();

    @AfterEach
    void cleanupTestRecords() {
        for (String code : createdMerchantCodes) {
            merchantRepository.findByMerchantCodeIgnoreCase(code).ifPresent(m -> {
                qrRepository.findAll().stream()
                        .filter(q -> q.getMerchant().getId().equals(m.getId()))
                        .forEach(qrRepository::delete);
                merchantRepository.delete(m);
            });
        }
        createdMerchantCodes.clear();

        for (Long userId : createdUserIds) {
            List<WalletTransaction> txns = transactionRepository.findAllForUser(userId);
            for (WalletTransaction tx : txns) {
                ledgerEntryRepository.deleteAll(ledgerEntryRepository.findByTransactionIdOrderByIdAsc(tx.getId()));
                transactionRepository.delete(tx);
            }
            notificationRepository.deleteAll(notificationRepository.findTop50ByUserIdOrderByCreatedAtDesc(userId));
            recurringPaymentRepository.deleteAll(recurringPaymentRepository.findByUserIdOrderByCreatedAtDesc(userId));
            budgetRepository.deleteAll(budgetRepository.findAll().stream()
                    .filter(b -> b.getUser().getId().equals(userId)).toList());
            goalRepository.deleteAll(goalRepository.findByUserIdOrderByCreatedAtDesc(userId));
            ruleRepository.findByUserId(userId).ifPresent(ruleRepository::delete);
            walletRepository.deleteAll(walletRepository.findByUserIdOrderByWalletTypeAsc(userId));
            userRepository.findById(userId).ifPresent(userRepository::delete);
        }
        createdUserIds.clear();
    }

    private AuthResponse registerUniqueUser(String name) {
        String email = "test-" + UUID.randomUUID().toString().substring(0, 8) + "@finwallet.test";
        AuthResponse res = authService.register(new RegisterRequest(name, email, "+91-9999999999", "Test@1234"));
        createdUserIds.add(res.user().id());
        return res;
    }

    private Merchant createUniqueMerchant(String name, TransactionCategory cat) {
        String code = "TEST_M_" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        Merchant m = new Merchant();
        m.setMerchantCode(code);
        m.setName(name);
        m.setCategory(cat);
        m.setDescription("Integration test merchant");
        m.setActive(true);
        createdMerchantCodes.add(code);
        return merchantRepository.save(m);
    }

    @Test
    void healthEndpointRemainsPublicAndUp() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.application").value("FinWallet"))
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.database").value("MySQL Connected"));
    }

    @Test
    void authorizationBlocksAnonymousAndNonAdminAccess() throws Exception {
        mockMvc.perform(get("/api/wallets"))
                .andExpect(status().isUnauthorized());

        AuthResponse userAuth = registerUniqueUser("Auth Test User");
        mockMvc.perform(get("/api/wallets")
                        .header("Authorization", "Bearer " + userAuth.token()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/overview")
                        .header("Authorization", "Bearer " + userAuth.token()))
                .andExpect(status().isForbidden());

        // Create temporary ADMIN user and verify access
        String adminEmail = "test-admin-" + UUID.randomUUID().toString().substring(0, 6) + "@finwallet.test";
        User admin = new User();
        admin.setFullName("Test Admin");
        admin.setEmail(adminEmail);
        admin.setPasswordHash(passwordEncoder.encode("Admin@123"));
        admin.setRole(Role.ADMIN);
        admin.setStatus(AccountStatus.ACTIVE);
        admin = userRepository.save(admin);
        walletService.createDefaultWalletsForUser(admin);
        createdUserIds.add(admin.getId());

        AuthResponse adminAuth = authService.login(new LoginRequest(adminEmail, "Admin@123"));
        mockMvc.perform(get("/api/admin/overview")
                        .header("Authorization", "Bearer " + adminAuth.token())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUsers").isNumber());
    }

    @Test
    void registrationCreatesMainAndSavingsWalletsWithZeroInrBalance() {
        AuthResponse reg = registerUniqueUser("Wallet Creation User");
        List<WalletResponse> wallets = walletService.getUserWallets(reg.user().id());

        assertEquals(2, wallets.size());
        assertTrue(wallets.stream().anyMatch(w -> w.walletType() == WalletType.MAIN
                && "INR".equals(w.currency())
                && w.balance().compareTo(new BigDecimal("0.00")) == 0));
        assertTrue(wallets.stream().anyMatch(w -> w.walletType() == WalletType.SAVINGS
                && "INR".equals(w.currency())
                && w.balance().compareTo(new BigDecimal("0.00")) == 0));
    }

    @Test
    void topUpWithdrawalTransferIdempotencyAndInsufficientBalanceRollback() {
        AuthResponse sender = registerUniqueUser("Sender One");
        AuthResponse receiver = registerUniqueUser("Receiver Two");
        Long senderId = sender.user().id();
        Long receiverId = receiver.user().id();

        // Top-up with idempotency key
        String idemKey = "idem-" + UUID.randomUUID();
        TransactionResponse t1 = transactionService.topUp(senderId, new TopUpRequest(new BigDecimal("1000.00"), "Top up", idemKey));
        TransactionResponse t1Dup = transactionService.topUp(senderId, new TopUpRequest(new BigDecimal("1000.00"), "Top up", idemKey));
        assertEquals(t1.transactionReference(), t1Dup.transactionReference());
        assertEquals(new BigDecimal("1000.00"), walletService.getWalletForUser(senderId, WalletType.MAIN).getBalance());

        // Withdrawal
        transactionService.withdraw(senderId, new WithdrawRequest(new BigDecimal("200.00"), "ATM Sim", null));
        assertEquals(new BigDecimal("800.00"), walletService.getWalletForUser(senderId, WalletType.MAIN).getBalance());

        // P2P Transfer
        TransactionResponse xfer = transactionService.transfer(senderId,
                new TransferRequest(receiver.user().email(), null, new BigDecimal("300.00"),
                        TransactionCategory.OTHER, "Split", null, false));
        assertEquals(new BigDecimal("500.00"), walletService.getWalletForUser(senderId, WalletType.MAIN).getBalance());
        assertEquals(new BigDecimal("300.00"), walletService.getWalletForUser(receiverId, WalletType.MAIN).getBalance());
        assertTrue(ledgerService.isTransactionBalanced(xfer.id()));

        // Insufficient balance -> exception + atomic rollback (balances unchanged!)
        long countBefore = transactionRepository.findAllForUser(senderId).size();
        assertThrows(InsufficientBalanceException.class, () ->
                transactionService.transfer(senderId,
                        new TransferRequest(receiver.user().email(), null, new BigDecimal("999.00"),
                                TransactionCategory.OTHER, "Overspend", null, false)));
        assertEquals(new BigDecimal("500.00"), walletService.getWalletForUser(senderId, WalletType.MAIN).getBalance());
        assertEquals(new BigDecimal("300.00"), walletService.getWalletForUser(receiverId, WalletType.MAIN).getBalance());
        assertEquals(countBefore, transactionRepository.findAllForUser(senderId).size());
    }

    @Test
    void smartRoundUp143To150Debits150CreditsMerchant143AndSavings7WithBalancedLedger() {
        AuthResponse user = registerUniqueUser("RoundUp Flagship User");
        Long userId = user.user().id();
        Merchant cafe = createUniqueMerchant("Flagship Cafe", TransactionCategory.FOOD);

        transactionService.topUp(userId, new TopUpRequest(new BigDecimal("500.00"), "Seed", null));
        savingsService.updateRule(userId, new UpdateSavingsRuleRequest(
                true, new BigDecimal("10.00"), false, new BigDecimal("100.00"), SavingsFrequency.WEEKLY));

        TransactionResponse tx = merchantPaymentService.payMerchant(userId,
                new MerchantPaymentRequest(cafe.getMerchantCode(), new BigDecimal("143.00"),
                        "Coffee ₹143 round-up test", null, true, false));

        assertEquals(TransactionStatus.SUCCESS, tx.status());
        assertEquals(new BigDecimal("143.00"), tx.amount());
        assertEquals(new BigDecimal("7.00"), tx.roundUpAmount());
        assertEquals(new BigDecimal("150.00"), tx.totalDebitedAmount());

        Wallet mainAfter = walletService.getWalletForUser(userId, WalletType.MAIN);
        Wallet savingsAfter = walletService.getWalletForUser(userId, WalletType.SAVINGS);
        assertEquals(new BigDecimal("350.00"), mainAfter.getBalance());
        assertEquals(new BigDecimal("7.00"), savingsAfter.getBalance());

        Merchant updatedMerchant = merchantRepository.findByMerchantCodeIgnoreCase(cafe.getMerchantCode()).orElseThrow();
        assertEquals(new BigDecimal("143.00"), updatedMerchant.getTotalReceived());

        TransactionReceiptResponse receipt = transactionService.getReceipt(userId, false, tx.transactionReference());
        assertTrue(receipt.ledgerBalanced());
        assertEquals(new BigDecimal("150.00"), receipt.totalDebits());
        assertEquals(new BigDecimal("150.00"), receipt.totalCredits());
        assertEquals(3, receipt.ledgerEntries().size());
    }

    @Test
    void ledgerRejectsUnbalancedEntriesAndPreventsCorruptPersistence() {
        AuthResponse user = registerUniqueUser("Ledger Guard User");
        Long userId = user.user().id();
        TransactionResponse tx = transactionService.topUp(userId, new TopUpRequest(new BigDecimal("250.00"), "Base", null));
        WalletTransaction entity = transactionRepository.findByTransactionReference(tx.transactionReference()).orElseThrow();
        Wallet main = walletService.getWalletForUser(userId, WalletType.MAIN);

        assertThrows(InvalidOperationException.class, () -> ledgerService.recordBalancedEntries(entity, List.of(
                new LedgerLine(main, "WALLET:" + main.getWalletNumber(), LedgerEntryType.DEBIT,
                        new BigDecimal("100.00"), main.getBalance(), "Unbalanced debit"),
                new LedgerLine(null, "SYSTEM:TEST", LedgerEntryType.CREDIT,
                        new BigDecimal("90.00"), null, "Unbalanced credit")
        )));
    }

    @Test
    void savingsGoalCompletionBudgetAlertsQrAndSseEventsWork() {
        AuthResponse user = registerUniqueUser("Goal Budget SSE User");
        Long userId = user.user().id();
        Merchant store = createUniqueMerchant("QR Book Store", TransactionCategory.EDUCATION);

        transactionService.topUp(userId, new TopUpRequest(new BigDecimal("10000.00"), "Salary seed", null));

        // Goal creation & completion
        SavingsGoalResponse goal = savingsService.createGoal(userId,
                new CreateGoalRequest("Laptop Fund", "Education", new BigDecimal("1000.00"), LocalDate.now().plusMonths(1)));
        SavingsGoalResponse completedGoal = savingsService.contributeToGoal(userId, goal.id(),
                new GoalContributionRequest(new BigDecimal("1000.00")));
        assertEquals(GoalStatus.COMPLETED, completedGoal.status());
        assertEquals(new BigDecimal("100.00"), completedGoal.progressPercentage());

        // Budget & alert trigger
        budgetService.upsertBudget(userId, new BudgetRequest(
                TransactionCategory.EDUCATION, null, new BigDecimal("500.00"), 80));

        // Subscribe SSE emitter to verify real-time channel registration
        SseEmitter emitter = sseEventService.subscribe(userId, false);
        assertNotNull(emitter);
        assertTrue(sseEventService.activeConnectionsCount() >= 1);
        emitter.complete();

        // QR generation + confirmation exceeding 80% of 500 budget
        QrPaymentResponse qr = merchantPaymentService.generateQrRequest(userId,
                new CreateQrRequest(store.getMerchantCode(), new BigDecimal("450.00"), "Java Architecture Book"));
        assertEquals(QrPaymentStatus.PENDING, qr.status());
        assertTrue(qr.qrSvg().contains("<svg"));

        QrPaymentResponse paidQr = merchantPaymentService.confirmQrPayment(userId,
                new ConfirmQrRequest(qr.qrReference(), null, false, false));
        assertEquals(QrPaymentStatus.PAID, paidQr.status());

        // Verify domain events published for Goal Completed, Budget Threshold Alert, Payment Success
        long goalCompletedEvents = applicationEvents.stream(FinWalletDomainEvent.class)
                .filter(e -> e.eventType() == EventType.GOAL_COMPLETED && userId.equals(e.userId()))
                .count();
        long budgetAlerts = applicationEvents.stream(FinWalletDomainEvent.class)
                .filter(e -> e.eventType() == EventType.BUDGET_THRESHOLD_ALERT && userId.equals(e.userId()))
                .count();
        assertTrue(goalCompletedEvents >= 1);
        assertTrue(budgetAlerts >= 1);

        List<NotificationResponse> notifications = notificationService.getUserNotifications(userId);
        assertTrue(notifications.stream().anyMatch(n -> n.eventType() == EventType.GOAL_COMPLETED));
        assertTrue(notifications.stream().anyMatch(n -> n.eventType() == EventType.BUDGET_THRESHOLD_ALERT));
    }

    @Test
    void asyncTransferLifecycleAndRecurringBillExecutionWork() {
        AuthResponse sender = registerUniqueUser("Async Sender");
        AuthResponse receiver = registerUniqueUser("Async Receiver");
        Long senderId = sender.user().id();
        Long receiverId = receiver.user().id();

        transactionService.topUp(senderId, new TopUpRequest(new BigDecimal("2000.00"), "Init", null));

        // 1. Async transfer starts as PENDING
        TransactionResponse pendingTx = transactionService.transfer(senderId,
                new TransferRequest(receiver.user().email(), null, new BigDecimal("250.00"),
                        TransactionCategory.OTHER, "Async settlement test", null, true));
        assertEquals(TransactionStatus.PENDING, pendingTx.status());

        // Settle via AsyncSettlementService
        asyncSettlementService.settlePendingTransfer(pendingTx.id());
        WalletTransaction settled = transactionRepository.findById(pendingTx.id()).orElseThrow();
        assertEquals(TransactionStatus.SUCCESS, settled.getStatus());
        assertTrue(ledgerService.isTransactionBalanced(settled.getId()));
        assertEquals(new BigDecimal("1750.00"), walletService.getWalletForUser(senderId, WalletType.MAIN).getBalance());
        assertEquals(new BigDecimal("250.00"), walletService.getWalletForUser(receiverId, WalletType.MAIN).getBalance());

        // 2. Recurring bill execution with round-up disabled/enabled
        RecurringPaymentResponse schedule = recurringPaymentService.createSchedule(senderId,
                new CreateRecurringPaymentRequest("Test Internet", "FinNet", BillType.INTERNET,
                        TransactionCategory.BILLS, new BigDecimal("500.00"), SavingsFrequency.MONTHLY, false));
        TransactionResponse billTx = recurringPaymentService.executeNow(senderId, schedule.id());
        assertEquals(TransactionStatus.SUCCESS, billTx.status());
        assertTrue(ledgerService.isTransactionBalanced(billTx.id()));
        assertEquals(new BigDecimal("1250.00"), walletService.getWalletForUser(senderId, WalletType.MAIN).getBalance());
    }
}

