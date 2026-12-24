# FinWallet System Architecture

## 1. Layered Architecture

FinWallet follows a strict layered Spring Boot architecture inside `com.learning.projectone`:

```mermaid
flowchart TB
    Browser["Browser SPA (HTML / CSS / JS + EventSource SSE)"]
    Security["JwtAuthenticationFilter + SecurityFilterChain"]
    Controllers["REST & SSE Controllers (/api/**)"]
    Services["Transactional Services (@Transactional + PESSIMISTIC_WRITE)"]
    Ledger["LedgerService (Double-Entry Enforcement)"]
    Events["ApplicationEventPublisher -> AFTER_COMMIT Listener"]
    SSE["SseEventService (SseEmitter Registry)"]
    Repos["Spring Data JPA Repositories"]
    DB[("MySQL 8.0.46 (finwallet_db)")]

    Browser -->|"HTTP + JWT / SSE"| Security
    Security --> Controllers
    Controllers --> Services
    Services --> Ledger
    Services --> Repos
    Ledger --> Repos
    Repos --> DB
    Services -->|"Publish Event"| Events
    Events -->|"After DB Commit"| SSE
    SSE -->|"Push SSE Events"| Browser
```

## 2. Key Architectural Decisions

### A. Monetary Precision
- All financial fields use `java.math.BigDecimal` persisted as MySQL `DECIMAL(19,2)`.
- `CurrencyUtil` standardizes scale `2` with `RoundingMode.HALF_UP`.

### B. Deadlock-Free Concurrency Control
- Balance-mutating operations acquire `LockModeType.PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`) via `WalletRepository.findByIdForUpdate` and `findByUserIdAndWalletTypeForUpdate`.
- When two wallets are involved (e.g., P2P transfer or `MAIN` + `SAVINGS` round-up), locks are always acquired in ascending `wallet.id` order to prevent circular wait deadlocks.

### C. Transactional Event Publishing (`AFTER_COMMIT`)
- `FinWalletEventListener` uses `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)`.
- Real-time SSE events (`WALLET_BALANCE_UPDATED`, `SAVINGS_UPDATED`, `PAYMENT_SUCCESS`, `GOAL_COMPLETED`, `BUDGET_THRESHOLD_ALERT`) are dispatched **only after** MySQL commits the transaction, preventing phantom UI updates on rollback.
- Persistent notifications are saved in `Propagation.REQUIRES_NEW` so notification persistence runs cleanly after the outer commit.

### D. Non-Blocking Asynchronous Payment Lifecycle
- `AsyncSettlementServiceImpl` uses Spring `TaskScheduler` (`finwallet-sched-*`) to transition `PENDING` simulated transfers to `SUCCESS` without blocking HTTP request threads (`Thread.sleep` is never used in controllers/services).

### E. Profile Separation (`demo` vs non-demo)
- `application.properties` activates `spring.profiles.default=demo` for seamless IntelliJ & local demo execution.
- `application-demo.properties` sets `finwallet.demo.enabled=true` and `finwallet.demo.seed-on-startup=true`.
- Running with `--spring.profiles.active=prod` disables demo seeding and locks down `/api/demo/**` via `DemoModeDisabledException` + `ADMIN` authorization.

