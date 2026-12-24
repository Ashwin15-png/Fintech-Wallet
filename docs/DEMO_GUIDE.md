# FinWallet Demo & Interview Guide

## 1. Starting MySQL (Windows 11)
1. Ensure the MySQL 8.0 service (`MySQL80`) is running via **Services** (`services.msc`) or PowerShell:
   ```powershell
   Get-Service MySQL*
   ```
2. Verify database `finwallet_db` and user `finwallet_app` are accessible on `localhost:3306`.

## 2. Running FinWallet in IntelliJ IDEA
1. Open `D:\FinWallet\projectone` in IntelliJ IDEA.
2. Open **Run → Edit Configurations... → ProjectoneApplication**.
3. Under **Environment variables**, add:
   ```text
   DB_PASSWORD=your_mysql_password
   ```
4. Click **Run**. The `demo` profile activates automatically (`spring.profiles.default=demo`) and `DemoDataSeeder` seeds demo users, merchants, goals, budgets, recurring bills, and initial transactions idempotently.

Or run from PowerShell:
```powershell
cd D:\FinWallet\projectone
$env:DB_PASSWORD="your_mysql_password"
.\mvnw.cmd spring-boot:run
```

## 3. Opening the Dashboard & Logging In
1. Navigate to `http://localhost:8081/`.
2. Verify health check anytime at `http://localhost:8081/api/health`.
3. On the Sign-In screen, click any **Quick Demo Sign-In** card:
   - **Aarav Sharma (`USER`):** `aarav@finwallet.demo` / `Demo@123`
   - **Priya Nair (`USER`):** `priya@finwallet.demo` / `Demo@123`
   - **Rohan Verma (`USER`):** `rohan@finwallet.demo` / `Demo@123`
   - **FinWallet Admin (`ADMIN`):** `admin@finwallet.demo` / `Admin@123`

## 4. Simulating Transactions & Observing Real-Time SSE Events
1. Sign in as **Aarav Sharma**. Confirm the sidebar footer shows **SSE Live Connected** (green dot).
2. Go to **Merchant & QR Pay**:
   - Enter `143` for **Demo Cafe** and observe the live preview: `Pay ₹143.00 → Debit MAIN ₹150.00 → Save ₹7.00 to SAVINGS!`.
   - Click **Pay Merchant Now**. Watch the topbar `MAIN` and `SAVINGS` chips update immediately without refreshing, and observe the live SSE toast + Overview event stream.
   - Generate a QR code for **Tech Store**, then click **Scan & Pay QR** to view the SVG QR flow and Digital Receipt + Double-Entry Ledger modal.
3. Go to **Send Money**, enter `priya@finwallet.demo`, check **Simulate Async Settlement (PENDING → SUCCESS over SSE in 2s)**, and submit to watch the non-blocking `PENDING` → `SUCCESS` real-time transition.
4. Go to **Transaction History**, click any row, and inspect the balanced `DEBIT` / `CREDIT` ledger entries.
5. Sign out and click **FinWallet Admin** to open **Admin & Demo Control** and test Salary Credit, Force Failure, Low-Balance Alert, Risk Alert Review, and Demo Reset.

## 5. Verifying Database Changes in MySQL Workbench
Connect to `finwallet_db` and run:
```sql
SELECT id, full_name, email, role FROM app_users;
SELECT w.wallet_number, u.email, w.wallet_type, w.balance FROM wallets w JOIN app_users u ON w.user_id = u.id;
SELECT transaction_reference, transaction_type, amount, round_up_amount, total_debited_amount, status FROM wallet_transactions ORDER BY created_at DESC LIMIT 10;
SELECT l.ledger_reference, l.account_code, l.entry_type, l.amount, l.balance_after FROM ledger_entries l ORDER BY l.id DESC LIMIT 12;
```

---

## 6. Technical Interview Demonstration Script (3–4 Minutes)

1. **Architecture & Baseline (30s):** Explain the layered Spring Boot 4 / Java 21 + MySQL 8 architecture, `DECIMAL(19,2)` `BigDecimal` discipline, and `GET /api/health`.
2. **Flagship Smart Round-Up + Double-Entry Ledger (60s):** Live-execute a `₹143` payment to Demo Cafe. Open the Transaction Receipt modal to show the 3 ledger rows (`DEBIT MAIN ₹150`, `CREDIT MERCHANT ₹143`, `CREDIT SAVINGS ₹7`) and explain how `LedgerService` guarantees `DEBITS == CREDITS` inside a single `@Transactional` boundary with ascending `PESSIMISTIC_WRITE` wallet locks.
3. **Real-Time SSE & Non-Blocking Async Lifecycle (45s):** Trigger an async P2P transfer (`PENDING` → `SUCCESS` via `TaskScheduler`) and show how `@TransactionalEventListener(AFTER_COMMIT)` ensures SSE pushes only committed database state.
4. **Budgets, Risk Rules & Admin Demo Controls (45s):** Show budget progress bars, simulated risk alert review, and the profile-gated `ADMIN` Demo Control Center.

