# FinWallet REST & SSE API Documentation

Base URL: `http://localhost:8081`  
Authentication: `Authorization: Bearer <JWT>` (or `?token=<JWT>` on `/api/events/stream`)

## 1. Public & Health
| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/health` | Returns `{"application":"FinWallet","status":"UP","database":"MySQL Connected"}` |
| `POST` | `/api/auth/register` | Register new user, hash password (BCrypt), auto-create `MAIN` + `SAVINGS` wallets & default `SavingsRule` |
| `POST` | `/api/auth/login` | Authenticate and return JWT bearer token |
| `GET` | `/api/demo/accounts` | List simulated demo login accounts (when `finwallet.demo.enabled=true`) |

## 2. User & Wallets
| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/users/me` | Current user profile |
| `PUT` | `/api/users/me` | Update full name and phone |
| `GET` | `/api/wallets` | Get user's `MAIN` and `SAVINGS` wallets |
| `GET` | `/api/wallets/{id}` | Get specific wallet (owner or `ADMIN`) |
| `GET` | `/api/wallets/lookup?email=...` | Verify recipient name & `MAIN` wallet number before transfer |

## 3. Transactions & Receipts
| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/transactions/topup` | Simulated bank deposit into `MAIN` wallet |
| `POST` | `/api/transactions/withdraw` | Simulated withdrawal from `MAIN` wallet |
| `POST` | `/api/transactions/transfer` | P2P transfer (`simulateAsync: true` triggers `PENDING` → `SUCCESS` over SSE) |
| `POST` | `/api/transactions/bills` | Simulated utility/subscription payment (supports Smart Round-Up) |
| `GET` | `/api/transactions` | Filterable history (`?type=&status=&category=`) |
| `GET` | `/api/transactions/{reference}/receipt` | Full receipt + double-entry ledger entries + debit/credit totals |

## 4. Smart Savings & Goals
| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/savings` | Wallet balances, active savings rules, and goals |
| `PUT` | `/api/savings/rule` | Update round-up toggle/increment and fixed scheduled savings |
| `POST` | `/api/savings/deposit` | Transfer `MAIN` → `SAVINGS` |
| `POST` | `/api/savings/withdraw` | Transfer `SAVINGS` → `MAIN` |
| `POST` | `/api/savings/simulate-scheduled` | Immediately run fixed micro-savings rule for demo |
| `GET` | `/api/goals` | List user savings goals |
| `POST` | `/api/goals` | Create goal (`Laptop`, `Travel`, etc.) |
| `POST` | `/api/goals/{goalId}/contribute` | Move funds from `MAIN` → `SAVINGS` toward goal |
| `DELETE` | `/api/goals/{goalId}` | Cancel goal |

## 5. Merchants & QR Simulation
| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/merchants` | List active simulated merchants |
| `POST` | `/api/merchants/pay` | Pay merchant with optional Smart Round-Up & `simulateFailure` |
| `POST` | `/api/qr/generate` | Generate internal `FINWALLET-QR-...` request + SVG QR code |
| `GET` | `/api/qr/{qrReference}` | Lookup QR request details |
| `POST` | `/api/qr/confirm` | Confirm QR payment (round-up + optional failure simulation) |

## 6. Recurring Bills, Budgets, Analytics & Notifications
| Method | Endpoint | Description |
|---|---|---|
| `GET` / `POST` | `/api/recurring-payments` | List or create recurring bill schedule |
| `PUT` | `/api/recurring-payments/{id}/toggle?active=true` | Pause or resume schedule |
| `POST` | `/api/recurring-payments/{id}/execute-now` | Simulate scheduled bill immediately |
| `GET` / `POST` | `/api/budgets` | List or upsert monthly category budget |
| `DELETE` | `/api/budgets/{budgetId}` | Delete budget |
| `GET` | `/api/analytics/summary` | Income, expenses, savings rate, category breakdown & 7-day trend |
| `GET` | `/api/notifications` | Latest 50 notifications |
| `GET` | `/api/notifications/unread-count` | Unread alert count |
| `PUT` | `/api/notifications/{id}/read` & `/read-all` | Mark notification(s) read |
| `GET` | `/api/events/stream` | Real-time Server-Sent Events (`text/event-stream`) |

## 7. Admin & Demo Control Center (`ROLE_ADMIN` Required)
| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/admin/overview` | System metrics, users, recent transactions, risk alerts, merchant stats, audit logs |
| `POST` | `/api/admin/risk/{reference}/review` | Mark flagged transaction reviewed |
| `POST` | `/api/demo/salary-credit` | Credit simulated salary |
| `POST` | `/api/demo/add-balance` | Add mock top-up balance |
| `POST` | `/api/demo/trigger-payment` | Trigger ₹143→₹150 round-up merchant payment |
| `POST` | `/api/demo/force-failure` | Record simulated failed payment + SSE alert |
| `POST` | `/api/demo/low-balance-alert` | Emit low-balance SSE alert |
| `POST` | `/api/demo/merchant-payments` | Generate sample merchant payments |
| `POST` | `/api/demo/simulate-bills` | Execute active scheduled bills |
| `POST` | `/api/demo/generate-activity` | Run mixed simulated activity batch |
| `POST` | `/api/demo/reset` | Wipe & re-seed demo dataset cleanly |

