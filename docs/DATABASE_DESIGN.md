# FinWallet Database Design (`finwallet_db`)

FinWallet uses MySQL 8.0.46 with Hibernate ORM (`spring.jpa.hibernate.ddl-auto=update`) managing 12 normalized tables.

## Entity Relationship Diagram

```mermaid
erDiagram
    app_users ||--o{ wallets : owns
    app_users ||--|| savings_rules : configures
    app_users ||--o{ savings_goals : creates
    app_users ||--o{ budgets : sets
    app_users ||--o{ recurring_payments : schedules
    app_users ||--o{ notifications : receives
    app_users ||--o{ wallet_transactions : initiates
    wallets ||--o{ ledger_entries : records
    wallet_transactions ||--o{ ledger_entries : contains
    merchants ||--o{ qr_payment_requests : issues
```

## Tables & Constraints

| Table | Entity | Key Columns & Constraints |
|---|---|---|
| `app_users` | `User` | `id`, unique `email`, `password_hash` (BCrypt), `role` (`USER`/`ADMIN`), `status` |
| `wallets` | `Wallet` | `id`, unique `wallet_number`, unique `(user_id, wallet_type)` (`MAIN`/`SAVINGS`), `balance DECIMAL(19,2)`, `currency` (`INR`) |
| `merchants` | `Merchant` | `id`, unique `merchant_code`, `name`, `category`, `total_received DECIMAL(19,2)`, `transaction_count` |
| `qr_payment_requests` | `QrPaymentRequest` | `id`, unique `qr_reference`, `merchant_id`, `amount DECIMAL(19,2)`, `status`, `qr_payload`, `qr_svg`, `expires_at` |
| `wallet_transactions` | `WalletTransaction` | `id`, unique `transaction_reference`, unique `(initiator_user_id, idempotency_key)`, `amount`, `round_up_amount`, `total_debited_amount`, `transaction_type`, `status`, `category`, `risk_level`, `flagged` |
| `ledger_entries` | `LedgerEntry` | Append-only (`updatable=false`): `ledger_reference`, `transaction_id`, `wallet_id`, `account_code`, `entry_type` (`DEBIT`/`CREDIT`), `amount DECIMAL(19,2)`, `balance_after DECIMAL(19,2)` |
| `savings_rules` | `SavingsRule` | `id`, unique `user_id`, `auto_round_up_enabled`, `round_up_increment`, `fixed_savings_enabled`, `fixed_savings_amount`, `frequency`, `total_auto_saved` |
| `savings_goals` | `SavingsGoal` | `id`, `user_id`, `name`, `target_amount DECIMAL(19,2)`, `saved_amount DECIMAL(19,2)`, `status`, `completed_at` |
| `budgets` | `Budget` | `id`, unique `(user_id, category, month_year)`, `limit_amount DECIMAL(19,2)`, `alert_threshold_percent` |
| `recurring_payments` | `RecurringPayment` | `id`, `user_id`, `biller_name`, `bill_type`, `amount DECIMAL(19,2)`, `frequency`, `active`, `next_run_at`, `run_count` |
| `notifications` | `Notification` | `id`, `user_id`, `title`, `message`, `event_type`, `reference_code`, `read_flag` |
| `audit_logs` | `AuditLog` | `id`, `actor_user_id`, `actor_email`, `action`, `entity_type`, `entity_id`, `details`, `risk_level` |

## Important Constraints
- `uk_wallet_user_type` prevents a user from ever having duplicate `MAIN` or `SAVINGS` wallets.
- `uk_txn_user_idempotency` prevents duplicate financial submissions at the database layer while permitting `NULL` when no idempotency key is supplied.
- `LedgerEntry` fields are marked `updatable = false` to enforce an immutable audit trail.

