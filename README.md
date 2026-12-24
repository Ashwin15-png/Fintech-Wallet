# FinWallet — Smart Digital Wallet & Real-Time Financial Simulation Platform

> **FinWallet Simulation Environment** — All balances, bank transfers, merchants, QR payment requests, and alerts operate entirely on simulated data stored in MySQL. No real banking, UPI, or card networks are connected.

---

## Overview

FinWallet is a Spring Boot 4 / Java 21 FinTech backend and responsive web dashboard demonstrating:

- **JWT & BCrypt Security** (`USER` and `ADMIN` roles)
- **Dual Digital Wallets** (`MAIN` and `SAVINGS` wallets auto-created in `INR` with `DECIMAL(19,2)` / `BigDecimal` precision)
- **Atomic Double-Entry Ledger** (`SUM(DEBIT) == SUM(CREDIT)` enforced inside `@Transactional`)
- **Concurrency & Idempotency** (ordered `PESSIMISTIC_WRITE` row locks + per-user idempotency keys)
- **Flagship Smart Round-Up Micro-Savings** (e.g., paying ₹143 debits ₹150 from `MAIN`, credits ₹143 to Merchant, and auto-saves ₹7 to `SAVINGS`)
- **Savings Goals, Recurring Bills & Monthly Category Budgets**
- **Real-Time Server-Sent Events (SSE)** via `SseEmitter` + `@TransactionalEventListener(AFTER_COMMIT)`
- **Internal QR Payment Simulation** (local ZXing SVG QR codes — zero external CDN dependencies)
- **Rule-Based Demo Risk Engine & Admin Control Center**

---

## Tech Stack

- **Java:** 21 runtime (`<java.version>17</java.version>` in `pom.xml`)
- **Spring Boot:** `4.0.10` (`spring-boot-starter-webmvc`, `spring-boot-starter-data-jpa`, `spring-boot-starter-security`, `spring-boot-starter-validation`)
- **Database:** MySQL `8.0.46` (`finwallet_db`, user `finwallet_app`)
- **JWT & QR:** `io.jsonwebtoken:jjwt-*` (`0.12.6`), `com.google.zxing:core` (`3.5.3`)
- **Frontend:** Vanilla HTML5, CSS3, ES6 JavaScript, HTML5 Canvas Charts (`src/main/resources/static/`)

---

## Package Structure

```text
com.learning.projectone
├── ProjectoneApplication.java
├── config/       # AppProperties, AsyncConfig, SecurityConfig, DemoDataSeeder
├── controller/   # REST & SSE controllers (incl. preserved HealthController)
├── dto/
│   ├── request/
│   └── response/
├── entity/       # 12 normalized JPA entities
├── enums/        # Domain status, type, category & event enums
├── event/        # FinWalletDomainEvent + AFTER_COMMIT listener
├── exception/    # GlobalExceptionHandler & custom exceptions
├── repository/   # Spring Data JPA repositories + PESSIMISTIC_WRITE queries
├── scheduler/    # ScheduledSavingsScheduler & RecurringPaymentScheduler
├── security/     # JwtTokenProvider, JwtAuthenticationFilter, UserPrincipal
├── service/
│   └── impl/     # Transactional business services
└── util/         # CurrencyUtil, ReferenceGenerator, QrCodeSvgGenerator, TransactionMapper
```

---

## Quick Start

1. **Ensure MySQL 8 is running** on `localhost:3306` with database `finwallet_db` and user `finwallet_app`.
2. **Set `DB_PASSWORD`** in PowerShell or IntelliJ Run Configuration:
   ```powershell
   $env:DB_PASSWORD="your_mysql_password"
   ```
3. **Run tests:**
   ```powershell
   .\mvnw.cmd clean test
   ```
4. **Start the application:**
   ```powershell
   .\mvnw.cmd spring-boot:run
   ```
5. **Open the dashboard:** `http://localhost:8081/`  
   **Health endpoint:** `GET http://localhost:8081/api/health`

---

## Documentation Index

- [Architecture Guide](docs/ARCHITECTURE.md)
- [Database Design](docs/DATABASE_DESIGN.md)
- [API Documentation](docs/API_DOCUMENTATION.md)
- [Financial Transaction & Ledger Flow](docs/FINANCIAL_TRANSACTION_FLOW.md)
- [Demo & Interview Guide](docs/DEMO_GUIDE.md)
