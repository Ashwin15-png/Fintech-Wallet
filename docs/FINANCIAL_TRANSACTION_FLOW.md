# Financial Transaction & Double-Entry Ledger Flow

## 1. Atomic Payment & Smart Round-Up Flow (Example: ₹143 → ₹150)

When a user with `autoRoundUpEnabled = true` and `roundUpIncrement = ₹10.00` pays **₹143.00** to **Demo Cafe**:

```mermaid
sequenceDiagram
    participant UI as Browser / API Client
    participant Ctrl as MerchantController
    participant Svc as MerchantPaymentService
    participant DB as MySQL (InnoDB Locks)
    participant Ldg as LedgerService
    participant Evt as AFTER_COMMIT Listener -> SSE

    UI->>Ctrl: POST /api/merchants/pay (DEMO_CAFE, ₹143.00)
    Ctrl->>Svc: payMerchant(userId, request)
    Note over Svc,DB: Acquire PESSIMISTIC_WRITE locks in ascending wallet ID order
    Svc->>DB: Lock MAIN wallet & SAVINGS wallet
    Svc->>Svc: Calculate round-up: 10 - (143 % 10) = ₹7.00
    Svc->>Svc: Verify MAIN balance >= ₹150.00
    Svc->>DB: MAIN.balance -= ₹150.00; SAVINGS.balance += ₹7.00
    Svc->>DB: Merchant.totalReceived += ₹143.00
    Svc->>DB: Insert WalletTransaction (amount=143, roundUp=7, totalDebited=150)
    Svc->>Ldg: recordBalancedEntries(tx, 3 lines)
    Note over Ldg: Assert SUM(DEBIT 150.00) == SUM(CREDIT 143.00 + 7.00)
    Ldg->>DB: Insert 3 immutable LedgerEntry rows
    Svc-->>DB: COMMIT Transaction
    DB-->>Evt: TransactionPhase.AFTER_COMMIT
    Evt-->>UI: SSE Push (PAYMENT_SUCCESS, WALLET_BALANCE_UPDATED, SAVINGS_UPDATED)
```

## 2. Double-Entry Ledger Accounting Table

Every `SUCCESS` transaction records balanced entries in `ledger_entries`:

| Operation | Debit Account | Credit Account(s) | Invariant |
|---|---|---|---|
| **Top-Up (₹1,000)** | `SYSTEM:EXTERNAL_TOPUP` ₹1,000 | `WALLET:<MAIN>` ₹1,000 | `1000 == 1000` |
| **Withdrawal (₹500)** | `WALLET:<MAIN>` ₹500 | `SYSTEM:EXTERNAL_WITHDRAWAL` ₹500 | `500 == 500` |
| **P2P Transfer (₹300)** | `WALLET:<SENDER_MAIN>` ₹300 | `WALLET:<RECEIVER_MAIN>` ₹300 | `300 == 300` |
| **Merchant Pay w/ Round-Up (₹143)** | `WALLET:<MAIN>` ₹150 | `MERCHANT:DEMO_CAFE` ₹143 + `WALLET:<SAVINGS>` ₹7 | `150 == 143 + 7` |
| **Savings Deposit (₹500)** | `WALLET:<MAIN>` ₹500 | `WALLET:<SAVINGS>` ₹500 | `500 == 500` |
| **Savings Withdrawal (₹200)** | `WALLET:<SAVINGS>` ₹200 | `WALLET:<MAIN>` ₹200 | `200 == 200` |
| **Salary / Cashback (₹45,000)** | `SYSTEM:SALARY_POOL` ₹45,000 | `WALLET:<MAIN>` ₹45,000 | `45000 == 45000` |

If any imbalance or exception occurs inside `@Transactional`, Spring rolls back all wallet balances, merchant totals, and ledger entries atomically.

