package com.learning.projectone.service.impl;

import com.learning.projectone.config.AppProperties;
import com.learning.projectone.dto.request.*;
import com.learning.projectone.dto.response.DemoAccountResponse;
import com.learning.projectone.dto.response.TransactionResponse;
import com.learning.projectone.entity.*;
import com.learning.projectone.enums.*;
import com.learning.projectone.event.FinWalletDomainEvent;
import com.learning.projectone.exception.DemoModeDisabledException;
import com.learning.projectone.exception.ResourceNotFoundException;
import com.learning.projectone.repository.*;
import com.learning.projectone.service.*;
import com.learning.projectone.util.CurrencyUtil;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

@Service
public class DemoSimulationServiceImpl implements DemoSimulationService {

    private static final String DEFAULT_DEMO_USER = "aarav@finwallet.demo";

    private final AppProperties appProperties;
    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final WalletTransactionRepository transactionRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final MerchantRepository merchantRepository;
    private final QrPaymentRequestRepository qrRepository;
    private final SavingsGoalRepository goalRepository;
    private final SavingsRuleRepository ruleRepository;
    private final BudgetRepository budgetRepository;
    private final RecurringPaymentRepository recurringRepository;
    private final NotificationRepository notificationRepository;
    private final AuditLogRepository auditLogRepository;
    private final PasswordEncoder passwordEncoder;
    private final WalletService walletService;
    private final SavingsService savingsService;
    private final TransactionService transactionService;
    private final MerchantPaymentService merchantPaymentService;
    private final RecurringPaymentService recurringPaymentService;
    private final BudgetService budgetService;
    private final ApplicationEventPublisher eventPublisher;

    public DemoSimulationServiceImpl(
            AppProperties appProperties,
            UserRepository userRepository,
            WalletRepository walletRepository,
            WalletTransactionRepository transactionRepository,
            LedgerEntryRepository ledgerEntryRepository,
            MerchantRepository merchantRepository,
            QrPaymentRequestRepository qrRepository,
            SavingsGoalRepository goalRepository,
            SavingsRuleRepository ruleRepository,
            BudgetRepository budgetRepository,
            RecurringPaymentRepository recurringRepository,
            NotificationRepository notificationRepository,
            AuditLogRepository auditLogRepository,
            PasswordEncoder passwordEncoder,
            WalletService walletService,
            SavingsService savingsService,
            TransactionService transactionService,
            MerchantPaymentService merchantPaymentService,
            RecurringPaymentService recurringPaymentService,
            BudgetService budgetService,
            ApplicationEventPublisher eventPublisher) {
        this.appProperties = appProperties;
        this.userRepository = userRepository;
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.merchantRepository = merchantRepository;
        this.qrRepository = qrRepository;
        this.goalRepository = goalRepository;
        this.ruleRepository = ruleRepository;
        this.budgetRepository = budgetRepository;
        this.recurringRepository = recurringRepository;
        this.notificationRepository = notificationRepository;
        this.auditLogRepository = auditLogRepository;
        this.passwordEncoder = passwordEncoder;
        this.walletService = walletService;
        this.savingsService = savingsService;
        this.transactionService = transactionService;
        this.merchantPaymentService = merchantPaymentService;
        this.recurringPaymentService = recurringPaymentService;
        this.budgetService = budgetService;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public List<DemoAccountResponse> getDemoAccounts() {
        if (!appProperties.getDemo().isEnabled()) {
            return List.of();
        }
        return List.of(
                new DemoAccountResponse("Aarav Sharma", "aarav@finwallet.demo", "Demo@123", Role.USER,
                        "Primary Demo User (Round-Up Enabled)"),
                new DemoAccountResponse("Priya Nair", "priya@finwallet.demo", "Demo@123", Role.USER,
                        "Peer Transfer Recipient"),
                new DemoAccountResponse("Rohan Verma", "rohan@finwallet.demo", "Demo@123", Role.USER,
                        "Secondary Demo User"),
                new DemoAccountResponse("FinWallet Admin", "admin@finwallet.demo", "Admin@123", Role.ADMIN,
                        "Administrator & Demo Control Center")
        );
    }

    @Override
    @Transactional
    public void seedInitialDemoDataIfEmpty() {
        seedMerchants();
        if (userRepository.count() > 0) {
            return;
        }
        seedDemoCoreData();
    }

    @Override
    @Transactional
    public Map<String, Object> simulateSalaryCredit(DemoActionRequest request) {
        requireDemoEnabled();
        User target = resolveTargetUser(request);
        BigDecimal amt = request != null && request.amount() != null
                ? request.amount()
                : new BigDecimal("45000.00");
        TransactionResponse tx = transactionService.creditSystemReward(
                target.getId(), amt, TransactionType.SALARY_CREDIT,
                "Simulated Monthly Salary Credit");
        return Map.of("action", "SALARY_CREDIT", "user", target.getEmail(), "transaction", tx);
    }

    @Override
    @Transactional
    public Map<String, Object> addMockBalance(DemoActionRequest request) {
        requireDemoEnabled();
        User target = resolveTargetUser(request);
        BigDecimal amt = request != null && request.amount() != null
                ? request.amount()
                : new BigDecimal("5000.00");
        TransactionResponse tx = transactionService.topUp(
                target.getId(),
                new TopUpRequest(amt, "Demo Control Panel Balance Top-Up", null));
        return Map.of("action", "ADD_MOCK_BALANCE", "user", target.getEmail(), "transaction", tx);
    }

    @Override
    @Transactional
    public Map<String, Object> triggerSuccessfulPayment(DemoActionRequest request) {
        requireDemoEnabled();
        User target = resolveTargetUser(request);
        String merchantCode = request != null && StringUtils.hasText(request.merchantCode())
                ? request.merchantCode()
                : "DEMO_CAFE";
        BigDecimal amt = request != null && request.amount() != null
                ? request.amount()
                : new BigDecimal("143.00");
        TransactionResponse tx = merchantPaymentService.payMerchant(
                target.getId(),
                new MerchantPaymentRequest(merchantCode, amt,
                        "Demo Panel Round-Up Payment (₹" + amt + ")", null, true, false));
        return Map.of("action", "TRIGGER_PAYMENT_SUCCESS", "user", target.getEmail(), "transaction", tx);
    }

    @Override
    @Transactional
    public Map<String, Object> forceFailedTransaction(DemoActionRequest request) {
        requireDemoEnabled();
        User target = resolveTargetUser(request);
        BigDecimal amt = request != null && request.amount() != null
                ? request.amount()
                : new BigDecimal("999.00");
        TransactionResponse tx = transactionService.recordForcedFailure(
                target.getId(), amt, "Online Shopping Store",
                "Simulated gateway timeout / declined card demo");
        return Map.of("action", "FORCE_FAILED_TRANSACTION", "user", target.getEmail(), "transaction", tx);
    }

    @Override
    @Transactional
    public Map<String, Object> triggerLowBalanceAlert(DemoActionRequest request) {
        requireDemoEnabled();
        User target = resolveTargetUser(request);
        Wallet main = walletRepository.findByUserIdAndWalletType(target.getId(), WalletType.MAIN)
                .orElseThrow();
        eventPublisher.publishEvent(FinWalletDomainEvent.userEvent(
                target.getId(),
                EventType.LOW_BALANCE_ALERT,
                "Low Balance Alert (Demo Triggered)",
                "Simulated alert: MAIN wallet balance is ₹" + CurrencyUtil.scale(main.getBalance()),
                main.getWalletNumber(),
                Map.of("mainBalance", main.getBalance()),
                true
        ));
        return Map.of("action", "LOW_BALANCE_ALERT", "user", target.getEmail(), "mainBalance", main.getBalance());
    }

    @Override
    @Transactional
    public Map<String, Object> generateMerchantPayments(DemoActionRequest request) {
        requireDemoEnabled();
        User target = resolveTargetUser(request);
        TransactionResponse tx1 = merchantPaymentService.payMerchant(target.getId(),
                new MerchantPaymentRequest("DEMO_CAFE", new BigDecimal("143.00"), "Demo Cafe Latte & Croissant", null, true, false));
        TransactionResponse tx2 = merchantPaymentService.payMerchant(target.getId(),
                new MerchantPaymentRequest("GROCERY_STORE", new BigDecimal("364.00"), "Fresh Groceries Basket", null, true, false));
        return Map.of("action", "GENERATE_MERCHANT_PAYMENTS", "transactions", List.of(tx1, tx2));
    }

    @Override
    @Transactional
    public Map<String, Object> simulateScheduledBills() {
        requireDemoEnabled();
        List<RecurringPayment> activeBills = recurringRepository.findAll().stream()
                .filter(RecurringPayment::isActive)
                .limit(5)
                .toList();
        int executed = 0;
        for (RecurringPayment rp : activeBills) {
            try {
                recurringPaymentService.executeNow(rp.getUser().getId(), rp.getId());
                executed++;
            } catch (Exception ignored) {
            }
        }
        return Map.of("action", "SIMULATE_SCHEDULED_BILLS", "billsExecuted", executed);
    }

    @Override
    @Transactional
    public Map<String, Object> generateDemoActivity() {
        requireDemoEnabled();
        User aarav = userRepository.findByEmailIgnoreCase(DEFAULT_DEMO_USER)
                .orElseThrow(() -> new ResourceNotFoundException("Demo user not found"));
        User priya = userRepository.findByEmailIgnoreCase("priya@finwallet.demo")
                .orElseThrow(() -> new ResourceNotFoundException("Demo user Priya not found"));

        TransactionResponse topUp = transactionService.topUp(aarav.getId(),
                new TopUpRequest(new BigDecimal("2500.00"), "Demo Activity Top-Up", null));
        TransactionResponse cafe = merchantPaymentService.payMerchant(aarav.getId(),
                new MerchantPaymentRequest("DEMO_CAFE", new BigDecimal("143.00"), "Artisan Coffee", null, true, false));
        TransactionResponse transfer = transactionService.transfer(aarav.getId(),
                new TransferRequest(priya.getEmail(), null, new BigDecimal("450.00"),
                        TransactionCategory.OTHER, "Dinner split", null, false));
        TransactionResponse cashback = transactionService.creditSystemReward(aarav.getId(),
                new BigDecimal("35.00"), TransactionType.CASHBACK, "Merchant Cashback Reward");

        return Map.of("action", "GENERATE_DEMO_ACTIVITY",
                "generatedTransactions", List.of(topUp, cafe, transfer, cashback));
    }

    @Override
    @Transactional
    public Map<String, Object> resetDemoData() {
        requireDemoEnabled();
        auditLogRepository.deleteAllInBatch();
        notificationRepository.deleteAllInBatch();
        ledgerEntryRepository.deleteAllInBatch();
        qrRepository.deleteAllInBatch();
        transactionRepository.deleteAllInBatch();
        recurringRepository.deleteAllInBatch();
        budgetRepository.deleteAllInBatch();
        goalRepository.deleteAllInBatch();
        ruleRepository.deleteAllInBatch();
        walletRepository.deleteAllInBatch();
        merchantRepository.deleteAllInBatch();
        userRepository.deleteAllInBatch();

        seedMerchants();
        seedDemoCoreData();
        return Map.of("action", "RESET_DEMO_DATA", "status", "RESET_COMPLETE");
    }

    private void seedMerchants() {
        createMerchantIfMissing("DEMO_CAFE", "Demo Cafe", TransactionCategory.FOOD,
                "Artisan coffee, snacks and quick campus meals");
        createMerchantIfMissing("TECH_STORE", "Tech Store", TransactionCategory.SHOPPING,
                "Gadgets, accessories and laptop peripherals");
        createMerchantIfMissing("GROCERY_STORE", "Grocery Store", TransactionCategory.FOOD,
                "Daily essentials, fresh produce and pantry items");
        createMerchantIfMissing("ONLINE_SHOP", "Online Shopping Store", TransactionCategory.SHOPPING,
                "Simulated e-commerce marketplace");
        createMerchantIfMissing("ELECTRICITY_CO", "Electricity Provider", TransactionCategory.BILLS,
                "Monthly power & smart meter utility billing");
        createMerchantIfMissing("METRO_TRANSIT", "Metro Transit", TransactionCategory.TRAVEL,
                "Smart commuter pass & city travel fares");
    }

    private void createMerchantIfMissing(String code, String name, TransactionCategory cat, String desc) {
        merchantRepository.findByMerchantCodeIgnoreCase(code).orElseGet(() -> {
            Merchant m = new Merchant();
            m.setMerchantCode(code);
            m.setName(name);
            m.setCategory(cat);
            m.setDescription(desc);
            m.setActive(true);
            return merchantRepository.save(m);
        });
    }

    private void seedDemoCoreData() {
        User admin = createUser("FinWallet Admin", "admin@finwallet.demo", "+91-9000000001",
                "Admin@123", Role.ADMIN);
        User aarav = createUser("Aarav Sharma", "aarav@finwallet.demo", "+91-9876543210",
                "Demo@123", Role.USER);
        User priya = createUser("Priya Nair", "priya@finwallet.demo", "+91-9876543211",
                "Demo@123", Role.USER);
        User rohan = createUser("Rohan Verma", "rohan@finwallet.demo", "+91-9876543212",
                "Demo@123", Role.USER);

        // Initial simulated top-ups (balanced via double-entry ledger!)
        transactionService.topUp(admin.getId(), new TopUpRequest(new BigDecimal("50000.00"),
                "Admin Treasury Seed", null));
        transactionService.topUp(aarav.getId(), new TopUpRequest(new BigDecimal("20000.00"),
                "Initial Simulated Bank Deposit", null));
        transactionService.topUp(priya.getId(), new TopUpRequest(new BigDecimal("14000.00"),
                "Initial Simulated Bank Deposit", null));
        transactionService.topUp(rohan.getId(), new TopUpRequest(new BigDecimal("8500.00"),
                "Initial Simulated Bank Deposit", null));

        // Sample Goals for Aarav
        SavingsGoal laptop = new SavingsGoal();
        laptop.setUser(aarav);
        laptop.setName("Laptop");
        laptop.setCategory("Education");
        laptop.setTargetAmount(new BigDecimal("20000.00"));
        laptop.setSavedAmount(new BigDecimal("6500.00"));
        laptop.setTargetDate(LocalDate.now().plusMonths(4));
        goalRepository.save(laptop);

        SavingsGoal travel = new SavingsGoal();
        travel.setUser(aarav);
        travel.setName("Travel");
        travel.setCategory("Travel");
        travel.setTargetAmount(new BigDecimal("15000.00"));
        travel.setSavedAmount(new BigDecimal("4200.00"));
        travel.setTargetDate(LocalDate.now().plusMonths(6));
        goalRepository.save(travel);

        SavingsGoal emergency = new SavingsGoal();
        emergency.setUser(aarav);
        emergency.setName("Emergency Fund");
        emergency.setCategory("Safety");
        emergency.setTargetAmount(new BigDecimal("50000.00"));
        emergency.setSavedAmount(new BigDecimal("12000.00"));
        emergency.setTargetDate(LocalDate.now().plusMonths(12));
        goalRepository.save(emergency);

        // Seed some balanced transactions & flagship ₹143 -> ₹150 example for Aarav
        savingsService.depositToSavings(aarav.getId(),
                new SavingsTransferRequest(new BigDecimal("3000.00"), "Monthly Emergency Fund Allocation"));
        merchantPaymentService.payMerchant(aarav.getId(),
                new MerchantPaymentRequest("DEMO_CAFE", new BigDecimal("143.00"),
                        "Coffee & Sandwich (Smart Round-Up Demo)", null, true, false));
        merchantPaymentService.payMerchant(aarav.getId(),
                new MerchantPaymentRequest("GROCERY_STORE", new BigDecimal("486.00"),
                        "Weekly Groceries", null, true, false));
        merchantPaymentService.payMerchant(aarav.getId(),
                new MerchantPaymentRequest("METRO_TRANSIT", new BigDecimal("128.00"),
                        "Metro Commuter Pass", null, true, false));
        transactionService.transfer(aarav.getId(),
                new TransferRequest("priya@finwallet.demo", null, new BigDecimal("750.00"),
                        TransactionCategory.OTHER, "Shared project supplies", null, false));
        transactionService.creditSystemReward(aarav.getId(), new BigDecimal("50.00"),
                TransactionType.CASHBACK, "Welcome Cashback Bonus");

        // Sample monthly budgets for Aarav
        String month = YearMonth.now().toString();
        budgetService.upsertBudget(aarav.getId(),
                new BudgetRequest(TransactionCategory.FOOD, month, new BigDecimal("5000.00"), 80));
        budgetService.upsertBudget(aarav.getId(),
                new BudgetRequest(TransactionCategory.SHOPPING, month, new BigDecimal("8000.00"), 80));
        budgetService.upsertBudget(aarav.getId(),
                new BudgetRequest(TransactionCategory.BILLS, month, new BigDecimal("4000.00"), 80));
        budgetService.upsertBudget(aarav.getId(),
                new BudgetRequest(TransactionCategory.TRAVEL, month, new BigDecimal("3000.00"), 80));

        // Sample recurring payments for Aarav
        createRecurring(aarav, "Home Electricity Bill", "Electricity Provider",
                BillType.ELECTRICITY, TransactionCategory.BILLS, new BigDecimal("842.00"), SavingsFrequency.MONTHLY);
        createRecurring(aarav, "Fiber Broadband Plan", "FinNet Broadband",
                BillType.INTERNET, TransactionCategory.BILLS, new BigDecimal("799.00"), SavingsFrequency.MONTHLY);
        createRecurring(aarav, "Music & Video Stream", "StreamBox Demo",
                BillType.STREAMING_SUBSCRIPTION, TransactionCategory.ENTERTAINMENT,
                new BigDecimal("199.00"), SavingsFrequency.MONTHLY);
    }

    private User createUser(String fullName, String email, String phone, String rawPass, Role role) {
        User u = new User();
        u.setFullName(fullName);
        u.setEmail(email);
        u.setPhone(phone);
        u.setPasswordHash(passwordEncoder.encode(rawPass));
        u.setRole(role);
        u.setStatus(AccountStatus.ACTIVE);
        User saved = userRepository.save(u);
        walletService.createDefaultWalletsForUser(saved);
        savingsService.createDefaultRuleForUser(saved);
        return saved;
    }

    private void createRecurring(User user, String title, String biller, BillType billType,
                                 TransactionCategory cat, BigDecimal amount, SavingsFrequency freq) {
        RecurringPayment rp = new RecurringPayment();
        rp.setUser(user);
        rp.setTitle(title);
        rp.setBillerName(biller);
        rp.setBillType(billType);
        rp.setCategory(cat);
        rp.setAmount(amount);
        rp.setFrequency(freq);
        rp.setApplyRoundUp(true);
        rp.setActive(true);
        rp.setNextRunAt(Instant.now().plus(30, ChronoUnit.DAYS));
        recurringRepository.save(rp);
    }

    private User resolveTargetUser(DemoActionRequest request) {
        String email = request != null && StringUtils.hasText(request.userEmail())
                ? request.userEmail().trim()
                : DEFAULT_DEMO_USER;
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("Demo user not found: " + email));
    }

    private void requireDemoEnabled() {
        if (!appProperties.getDemo().isEnabled()) {
            throw new DemoModeDisabledException("Demo controls are disabled outside the demo profile");
        }
    }
}

