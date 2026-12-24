(() => {
    const state = {
        token: localStorage.getItem('finwallet_token') || null,
        user: null,
        wallets: [],
        merchants: [],
        savingsRule: null,
        currentQr: null,
        sse: null,
        sseFeed: []
    };

    const $ = (id) => document.getElementById(id);

    const fmtINR = (val) => {
        const num = Number(val || 0);
        return '₹' + num.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    };

    const fmtDate = (iso) => {
        if (!iso) return '-';
        return new Date(iso).toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short' });
    };

    async function api(path, options = {}) {
        const headers = { 'Content-Type': 'application/json', ...(options.headers || {}) };
        if (state.token) {
            headers['Authorization'] = 'Bearer ' + state.token;
        }
        const res = await fetch(path, { ...options, headers });
        if (res.status === 204) return null;
        const text = await res.text();
        let data = null;
        try {
            data = text ? JSON.parse(text) : null;
        } catch {
            data = { message: text };
        }
        if (!res.ok) {
            const msg = data?.message || ('Request failed with status ' + res.status);
            throw new Error(msg);
        }
        return data;
    }

    function toast(title, message, level = 'info') {
        const area = $('global-toast-area');
        const el = document.createElement('div');
        el.className = 'toast ' + (level === 'error' ? 'error' : level === 'warn' ? 'warn' : '');
        el.innerHTML = `<strong>${escapeHtml(title)}</strong><div class="small-text">${escapeHtml(message)}</div>`;
        area.prepend(el);
        setTimeout(() => el.remove(), 4800);
    }

    function escapeHtml(str) {
        return String(str ?? '')
            .replaceAll('&', '&amp;')
            .replaceAll('<', '&lt;')
            .replaceAll('>', '&gt;')
            .replaceAll('"', '&quot;');
    }

    function statusTag(status) {
        if (status === 'SUCCESS' || status === 'PAID' || status === 'COMPLETED' || status === 'ACTIVE') {
            return `<span class="tag tag-success">${status}</span>`;
        }
        if (status === 'PENDING') {
            return `<span class="tag tag-warn">${status}</span>`;
        }
        if (status === 'FAILED' || status === 'HIGH' || status === 'CANCELLED') {
            return `<span class="tag tag-danger">${status}</span>`;
        }
        return `<span class="tag tag-info">${status}</span>`;
    }

    function riskTag(risk) {
        if (risk === 'HIGH') return '<span class="tag tag-danger">HIGH</span>';
        if (risk === 'MEDIUM') return '<span class="tag tag-warn">MEDIUM</span>';
        return '<span class="tag tag-success">LOW</span>';
    }

    // AUTH INITIALIZATION
    async function loadDemoAccounts() {
        try {
            const accounts = await api('/api/demo/accounts');
            const box = $('demo-accounts-list');
            if (!accounts || accounts.length === 0) {
                box.innerHTML = '<p class="muted small-text">Demo quick accounts disabled in current profile.</p>';
                return;
            }
            box.innerHTML = accounts.map(acc => `
                <button type="button" class="demo-account-btn" data-email="${escapeHtml(acc.email)}" data-pass="${escapeHtml(acc.password)}">
                    <div class="da-name">${escapeHtml(acc.fullName)} <span class="da-role">(${acc.role})</span></div>
                    <div class="da-email">${escapeHtml(acc.email)}</div>
                    <div class="small-text muted">${escapeHtml(acc.label)}</div>
                </button>
            `).join('');
            box.querySelectorAll('.demo-account-btn').forEach(btn => {
                btn.addEventListener('click', () => performLogin(btn.dataset.email, btn.dataset.pass));
            });
        } catch {
            $('demo-accounts-list').innerHTML = '<p class="muted small-text">Sign in with your account credentials.</p>';
        }
    }

    async function performLogin(email, password) {
        try {
            const res = await api('/api/auth/login', {
                method: 'POST',
                body: JSON.stringify({ email, password })
            });
            onAuthSuccess(res);
        } catch (err) {
            showAuthMessage(err.message, true);
        }
    }

    function showAuthMessage(msg, isError) {
        const box = $('auth-message');
        box.textContent = msg;
        box.className = 'alert ' + (isError ? 'alert-error' : 'alert-success');
    }

    async function onAuthSuccess(authRes) {
        state.token = authRes.token;
        state.user = authRes.user;
        localStorage.setItem('finwallet_token', authRes.token);
        enterDashboard();
    }

    function logout() {
        if (state.sse) {
            state.sse.close();
            state.sse = null;
        }
        state.token = null;
        state.user = null;
        localStorage.removeItem('finwallet_token');
        $('app-shell').classList.add('hidden');
        $('auth-screen').classList.remove('hidden');
    }

    async function enterDashboard() {
        $('auth-screen').classList.add('hidden');
        $('app-shell').classList.remove('hidden');
        try {
            if (!state.user) {
                state.user = await api('/api/users/me');
            }
            $('topbar-user-info').textContent = `${state.user.fullName} (${state.user.email}) • ${state.user.role}`;
            const isAdmin = state.user.role === 'ADMIN';
            document.querySelectorAll('.admin-only').forEach(el => {
                el.classList.toggle('hidden', !isAdmin);
            });
            connectSse();
            await refreshAllData();
        } catch (err) {
            toast('Session Expired', err.message, 'error');
            logout();
        }
    }

    // SSE REAL-TIME STREAMING
    function connectSse() {
        if (state.sse) state.sse.close();
        const url = '/api/events/stream?token=' + encodeURIComponent(state.token);
        const es = new EventSource(url);
        state.sse = es;

        const setConnected = (ok, label) => {
            $('sse-status-pill').classList.toggle('connected', ok);
            $('sse-status-text').textContent = label;
        };

        es.onopen = () => setConnected(true, 'SSE Live Connected');
        es.onerror = () => setConnected(false, 'SSE Reconnecting...');

        const eventTypes = [
            'TRANSACTION_CREATED', 'TRANSACTION_UPDATED', 'PAYMENT_SUCCESS',
            'PAYMENT_FAILED', 'WALLET_BALANCE_UPDATED', 'SAVINGS_UPDATED',
            'GOAL_COMPLETED', 'LOW_BALANCE_ALERT', 'BUDGET_THRESHOLD_ALERT',
            'RISK_ALERT', 'SYSTEM_HEARTBEAT'
        ];

        eventTypes.forEach(evtName => {
            es.addEventListener(evtName, (e) => {
                try {
                    const payload = JSON.parse(e.data);
                    if (evtName === 'SYSTEM_HEARTBEAT') {
                        setConnected(true, 'SSE Live Connected');
                        return;
                    }
                    pushLiveFeedItem(payload);
                    const lvl = evtName.includes('FAILED') || evtName.includes('RISK') ? 'error'
                        : evtName.includes('ALERT') ? 'warn' : 'info';
                    toast(payload.title, payload.message, lvl);
                    refreshCoreOnEvent();
                } catch {
                    // ignore malformed ping
                }
            });
        });
    }

    function pushLiveFeedItem(payload) {
        state.sseFeed.unshift(payload);
        state.sseFeed = state.sseFeed.slice(0, 15);
        renderLiveFeed();
    }

    function renderLiveFeed() {
        const el = $('live-sse-feed');
        if (state.sseFeed.length === 0) {
            el.innerHTML = '<p class="muted">Listening for live wallet, savings, and transaction events...</p>';
            return;
        }
        el.innerHTML = state.sseFeed.map(ev => `
            <div class="sse-item">
                <div class="card-header">
                    <strong>${escapeHtml(ev.title)}</strong>
                    <span class="tag tag-info">${escapeHtml(ev.eventType)}</span>
                </div>
                <div>${escapeHtml(ev.message)}</div>
                <div class="muted small-text">${fmtDate(ev.timestamp)}</div>
            </div>
        `).join('');
    }

    let refreshTimer = null;
    function refreshCoreOnEvent() {
        clearTimeout(refreshTimer);
        refreshTimer = setTimeout(() => {
            refreshAllData();
        }, 250);
    }

    async function refreshAllData() {
        await Promise.all([
            loadWallets(),
            loadSavings(),
            loadMerchants(),
            loadTransactions(),
            loadRecurring(),
            loadBudgets(),
            loadAnalytics(),
            loadNotifications(),
            loadProfile()
        ]);
        if (state.user && state.user.role === 'ADMIN') {
            await loadAdminOverview();
        }
    }

    async function loadWallets() {
        state.wallets = await api('/api/wallets');
        const main = state.wallets.find(w => w.walletType === 'MAIN');
        const sav = state.wallets.find(w => w.walletType === 'SAVINGS');
        $('topbar-main-balance').textContent = fmtINR(main?.balance);
        $('topbar-savings-balance').textContent = fmtINR(sav?.balance);
        $('ov-main-balance').textContent = fmtINR(main?.balance);
        $('ov-main-number').textContent = main ? `${main.walletNumber} • ${main.currency}` : '-';
        $('ov-savings-balance').textContent = fmtINR(sav?.balance);
        $('ov-savings-number').textContent = sav ? `${sav.walletNumber} • ${sav.currency}` : '-';

        $('wallets-cards-grid').innerHTML = state.wallets.map(w => `
            <div class="card wallet-hero ${w.walletType === 'MAIN' ? 'main-wallet' : 'savings-wallet'}">
                <div class="card-label">${w.walletType} WALLET</div>
                <div class="hero-amount">${fmtINR(w.balance)}</div>
                <div class="small-text">Account No: <strong>${escapeHtml(w.walletNumber)}</strong></div>
                <div class="small-text mt-8">Status: ${w.status} • Currency: ${w.currency}</div>
            </div>
        `).join('');
    }

    async function loadSavings() {
        const overview = await api('/api/savings');
        state.savingsRule = overview.rule;
        const rule = overview.rule;

        $('ov-auto-saved').textContent = fmtINR(rule.totalAutoSaved);
        $('ov-roundup-rule').textContent = rule.autoRoundUpEnabled
            ? `Auto Round-Up: ₹${rule.roundUpIncrement} increments`
            : 'Auto Round-Up: Disabled';

        $('sr-roundup-enabled').checked = rule.autoRoundUpEnabled;
        $('sr-increment').value = String(Number(rule.roundUpIncrement));
        $('sr-fixed-enabled').checked = rule.fixedSavingsEnabled;
        $('sr-fixed-amount').value = Number(rule.fixedSavingsAmount);
        $('sr-frequency').value = rule.frequency;
        $('sr-savings-balance').textContent = fmtINR(overview.savingsWalletBalance);
        $('sr-total-autosaved').textContent = fmtINR(rule.totalAutoSaved);

        updateRoundUpPreview();
        renderGoals(overview.goals || []);
    }

    function updateRoundUpPreview() {
        const amt = Number($('mp-amount')?.value || 0);
        const enabled = $('mp-roundup')?.checked && state.savingsRule?.autoRoundUpEnabled;
        const inc = Number(state.savingsRule?.roundUpIncrement || 10);
        const preview = $('mp-roundup-preview');
        if (!preview) return;
        if (!enabled || amt <= 0) {
            preview.textContent = `Smart Round-Up disabled — MAIN wallet will be debited ${fmtINR(amt)}.`;
            return;
        }
        const rem = amt % inc;
        const spare = rem === 0 ? 0 : inc - rem;
        const total = amt + spare;
        preview.textContent = `Smart Round-Up (₹${inc} rule): Pay ${fmtINR(amt)} → Debit MAIN ${fmtINR(total)} → Save ${fmtINR(spare)} to SAVINGS!`;
    }

    function renderGoals(goals) {
        const html = goals.length === 0
            ? '<p class="muted">No savings goals yet. Create your first goal!</p>'
            : goals.map(g => `
                <div class="item-box">
                    <div class="card-header">
                        <strong>${escapeHtml(g.name)} <span class="muted small-text">(${escapeHtml(g.category)})</span></strong>
                        ${statusTag(g.status)}
                    </div>
                    <div class="progress-track">
                        <div class="progress-fill" style="width:${Math.min(100, Number(g.progressPercentage))}%"></div>
                    </div>
                    <div class="stat-row">
                        <span>Saved: <strong>${fmtINR(g.savedAmount)}</strong> / ${fmtINR(g.targetAmount)}</span>
                        <span>${Number(g.progressPercentage).toFixed(1)}% (Remaining: ${fmtINR(g.remainingAmount)})</span>
                    </div>
                    ${g.status === 'ACTIVE' ? `
                    <div class="input-with-btn mt-8">
                        <input type="number" min="1" step="0.01" value="500" id="contrib-amt-${g.id}">
                        <button type="button" class="btn btn-primary btn-sm" onclick="window.__contributeGoal(${g.id})">Contribute</button>
                    </div>` : ''}
                </div>
            `).join('');
        $('goals-list').innerHTML = html;
        $('ov-goals-list').innerHTML = goals.slice(0, 3).map(g => `
            <div class="item-box">
                <div class="card-header">
                    <strong>${escapeHtml(g.name)}</strong>
                    <span class="small-text">${Number(g.progressPercentage).toFixed(1)}%</span>
                </div>
                <div class="progress-track"><div class="progress-fill" style="width:${Math.min(100, Number(g.progressPercentage))}%"></div></div>
                <div class="small-text muted">${fmtINR(g.savedAmount)} of ${fmtINR(g.targetAmount)}</div>
            </div>
        `).join('') || '<p class="muted">No active savings goals.</p>';
    }

    window.__contributeGoal = async (goalId) => {
        const input = document.getElementById('contrib-amt-' + goalId);
        try {
            await api(`/api/goals/${goalId}/contribute`, {
                method: 'POST',
                body: JSON.stringify({ amount: Number(input.value) })
            });
            toast('Goal Funded', 'Added contribution to your savings goal.');
            await refreshAllData();
        } catch (err) {
            toast('Contribution Failed', err.message, 'error');
        }
    };

    async function loadMerchants() {
        state.merchants = await api('/api/merchants');
        const options = state.merchants.map(m =>
            `<option value="${escapeHtml(m.merchantCode)}">${escapeHtml(m.name)} (${m.category})</option>`
        ).join('');
        $('mp-merchant').innerHTML = options;
        $('qr-merchant').innerHTML = options;

        $('merchants-grid').innerHTML = state.merchants.map(m => `
            <div class="item-box">
                <div class="card-header">
                    <strong>${escapeHtml(m.name)}</strong>
                    <span class="tag tag-info">${m.category}</span>
                </div>
                <p class="small-text muted mt-8">${escapeHtml(m.description)}</p>
                <div class="stat-row mt-8">
                    <span>Simulated Volume:</span>
                    <strong>${fmtINR(m.totalReceived)} (${m.transactionCount} tx)</strong>
                </div>
            </div>
        `).join('');
    }

    async function loadTransactions() {
        const params = new URLSearchParams();
        if ($('tx-filter-type').value) params.set('type', $('tx-filter-type').value);
        if ($('tx-filter-status').value) params.set('status', $('tx-filter-status').value);
        if ($('tx-filter-category').value) params.set('category', $('tx-filter-category').value);
        const query = params.toString() ? '?' + params.toString() : '';
        const list = await api('/api/transactions' + query);

        const renderTable = (items) => {
            if (!items || items.length === 0) return '<p class="muted">No transactions found.</p>';
            return `<table>
                <thead>
                    <tr>
                        <th>Reference</th><th>Type</th><th>From → To</th>
                        <th>Amount</th><th>Round-Up</th><th>Category</th>
                        <th>Status</th><th>Risk</th><th>Time</th>
                    </tr>
                </thead>
                <tbody>
                    ${items.map(t => `
                        <tr class="clickable" onclick="window.__openReceipt('${escapeHtml(t.transactionReference)}')">
                            <td><code>${escapeHtml(t.transactionReference)}</code></td>
                            <td>${t.transactionType}</td>
                            <td>${escapeHtml(t.senderLabel)} → ${escapeHtml(t.receiverLabel)}</td>
                            <td><strong>${fmtINR(t.amount)}</strong></td>
                            <td>${Number(t.roundUpAmount) > 0 ? `<span class="tag tag-success">+${fmtINR(t.roundUpAmount)}</span>` : '-'}</td>
                            <td>${t.category}</td>
                            <td>${statusTag(t.status)}</td>
                            <td>${riskTag(t.riskLevel)}</td>
                            <td>${fmtDate(t.createdAt)}</td>
                        </tr>
                    `).join('')}
                </tbody>
            </table>`;
        };

        $('transactions-table-wrap').innerHTML = renderTable(list);
        $('ov-recent-txns').innerHTML = renderTable((list || []).slice(0, 6));
    }

    window.__openReceipt = async (ref) => {
        try {
            const receipt = await api(`/api/transactions/${encodeURIComponent(ref)}/receipt`);
            const tx = receipt.transaction;
            $('receipt-modal-body').innerHTML = `
                <div class="stat-row"><span>Reference:</span><code>${escapeHtml(tx.transactionReference)}</code></div>
                <div class="stat-row"><span>Type / Status:</span><span>${tx.transactionType} • ${statusTag(tx.status)}</span></div>
                <div class="stat-row"><span>From → To:</span><span>${escapeHtml(tx.senderLabel)} → ${escapeHtml(tx.receiverLabel)}</span></div>
                <div class="stat-row"><span>Base Amount:</span><strong>${fmtINR(tx.amount)}</strong></div>
                <div class="stat-row"><span>Smart Round-Up Saved:</span><strong>${fmtINR(tx.roundUpAmount)}</strong></div>
                <div class="stat-row"><span>Total Debited:</span><strong>${fmtINR(tx.totalDebitedAmount)}</strong></div>
                <div class="stat-row"><span>Risk Assessment:</span><span>${riskTag(tx.riskLevel)} ${escapeHtml(tx.riskReason || '')}</span></div>
                <div class="divider"></div>
                <div class="card-header">
                    <h4>Double-Entry Ledger Entries</h4>
                    ${receipt.ledgerBalanced ? '<span class="tag tag-success">DEBITS == CREDITS BALANCED</span>' : '<span class="tag tag-warn">NO LEDGER ENTRIES</span>'}
                </div>
                <div class="table-wrap mt-8">
                    <table>
                        <thead><tr><th>Ledger Ref</th><th>Account</th><th>Type</th><th>Amount</th><th>Balance After</th></tr></thead>
                        <tbody>
                            ${receipt.ledgerEntries.map(le => `
                                <tr>
                                    <td><code>${escapeHtml(le.ledgerReference)}</code></td>
                                    <td>${escapeHtml(le.accountCode)}</td>
                                    <td>${le.entryType === 'DEBIT' ? '<span class="tag tag-danger">DEBIT</span>' : '<span class="tag tag-success">CREDIT</span>'}</td>
                                    <td><strong>${fmtINR(le.amount)}</strong></td>
                                    <td>${le.balanceAfter != null ? fmtINR(le.balanceAfter) : '-'}</td>
                                </tr>
                            `).join('') || '<tr><td colspan="5" class="muted">No ledger rows (failed/pending transaction)</td></tr>'}
                        </tbody>
                    </table>
                </div>
                <div class="stat-row mt-8">
                    <span>Total Debits: <strong>${fmtINR(receipt.totalDebits)}</strong></span>
                    <span>Total Credits: <strong>${fmtINR(receipt.totalCredits)}</strong></span>
                </div>
            `;
            $('receipt-modal').classList.remove('hidden');
        } catch (err) {
            toast('Receipt Error', err.message, 'error');
        }
    };

    async function loadRecurring() {
        const items = await api('/api/recurring-payments');
        $('recurring-list').innerHTML = items.length === 0
            ? '<p class="muted">No recurring payment schedules yet.</p>'
            : items.map(r => `
                <div class="item-box">
                    <div class="card-header">
                        <strong>${escapeHtml(r.title)} (${fmtINR(r.amount)})</strong>
                        ${statusTag(r.active ? 'ACTIVE' : 'CANCELLED')}
                    </div>
                    <div class="small-text muted mt-8">${escapeHtml(r.billerName)} • ${r.billType} • ${r.frequency} • Runs: ${r.runCount}</div>
                    <div class="btn-row mt-8">
                        <button type="button" class="btn btn-primary btn-sm" onclick="window.__runRecurring(${r.id})">Simulate Payment Now</button>
                        <button type="button" class="btn btn-outline btn-sm" onclick="window.__toggleRecurring(${r.id}, ${!r.active})">${r.active ? 'Pause' : 'Resume'}</button>
                    </div>
                </div>
            `).join('');
    }

    window.__runRecurring = async (id) => {
        try {
            await api(`/api/recurring-payments/${id}/execute-now`, { method: 'POST' });
            toast('Recurring Bill Paid', 'Simulated recurring bill payment executed.');
            await refreshAllData();
        } catch (err) {
            toast('Execution Failed', err.message, 'error');
        }
    };

    window.__toggleRecurring = async (id, active) => {
        try {
            await api(`/api/recurring-payments/${id}/toggle?active=${active}`, { method: 'PUT' });
            await loadRecurring();
        } catch (err) {
            toast('Update Failed', err.message, 'error');
        }
    };

    async function loadBudgets() {
        const budgets = await api('/api/budgets');
        $('budgets-list').innerHTML = budgets.length === 0
            ? '<p class="muted">No monthly budgets configured yet.</p>'
            : budgets.map(b => {
                const pct = Number(b.usagePercentage || 0);
                const cls = b.exceeded ? 'danger' : b.thresholdReached ? 'warn' : '';
                return `
                    <div class="item-box">
                        <div class="card-header">
                            <strong>${b.category} (${b.monthYear})</strong>
                            <span class="tag ${b.exceeded ? 'tag-danger' : b.thresholdReached ? 'tag-warn' : 'tag-success'}">${pct.toFixed(1)}% Used</span>
                        </div>
                        <div class="progress-track"><div class="progress-fill ${cls}" style="width:${Math.min(100, pct)}%"></div></div>
                        <div class="stat-row">
                            <span>Spent: <strong>${fmtINR(b.spentAmount)}</strong> / ${fmtINR(b.limitAmount)}</span>
                            <span>Remaining: ${fmtINR(b.remainingAmount)}</span>
                        </div>
                    </div>
                `;
            }).join('');
    }

    async function loadAnalytics() {
        const data = await api('/api/analytics/summary');
        $('analytics-kpis').innerHTML = `
            <div class="kpi-card"><div class="muted small-text">Monthly Income</div><div class="kpi-val">${fmtINR(data.totalIncome)}</div></div>
            <div class="kpi-card"><div class="muted small-text">Monthly Expenses</div><div class="kpi-val">${fmtINR(data.totalExpenses)}</div></div>
            <div class="kpi-card"><div class="muted small-text">Total Saved (Month)</div><div class="kpi-val">${fmtINR(data.totalSaved)}</div></div>
            <div class="kpi-card"><div class="muted small-text">Savings Rate</div><div class="kpi-val">${Number(data.savingsRatePercent).toFixed(1)}%</div></div>
        `;
        window.FinCharts.drawCategoryBars($('category-chart'), data.categoryExpenses);
        window.FinCharts.drawTrendChart($('trend-chart'), data.spendingTrend);
    }

    async function loadNotifications() {
        const [items, countObj] = await Promise.all([
            api('/api/notifications'),
            api('/api/notifications/unread-count')
        ]);
        const unread = countObj?.unreadCount || 0;
        $('topbar-unread-count').textContent = unread;
        $('nav-unread-badge').textContent = unread;
        $('nav-unread-badge').classList.toggle('hidden', unread === 0);

        $('notifications-list').innerHTML = items.length === 0
            ? '<p class="muted">No notifications yet.</p>'
            : items.map(n => `
                <div class="item-box">
                    <div class="card-header">
                        <strong>${escapeHtml(n.title)} ${n.readFlag ? '' : '<span class="tag tag-info">NEW</span>'}</strong>
                        <span class="small-text muted">${fmtDate(n.createdAt)}</span>
                    </div>
                    <div class="mt-8">${escapeHtml(n.message)}</div>
                    ${!n.readFlag ? `<button type="button" class="btn btn-ghost btn-sm mt-8" onclick="window.__markRead(${n.id})">Mark Read</button>` : ''}
                </div>
            `).join('');
    }

    window.__markRead = async (id) => {
        await api(`/api/notifications/${id}/read`, { method: 'PUT' });
        await loadNotifications();
    };

    async function loadProfile() {
        const p = await api('/api/users/me');
        state.user = p;
        $('prof-name').value = p.fullName;
        $('prof-email').value = p.email;
        $('prof-phone').value = p.phone || '';
        $('prof-role').textContent = p.role;
        $('prof-status').textContent = p.status;
    }

    async function loadAdminOverview() {
        const ov = await api('/api/admin/overview');
        $('admin-kpis').innerHTML = `
            <div class="kpi-card"><div class="muted small-text">Simulated System Funds</div><div class="kpi-val">${fmtINR(ov.totalSimulatedFunds)}</div></div>
            <div class="kpi-card"><div class="muted small-text">Total Savings Pool</div><div class="kpi-val">${fmtINR(ov.totalSavingsFunds)}</div></div>
            <div class="kpi-card"><div class="muted small-text">Success / Failed Tx</div><div class="kpi-val">${ov.successfulTransactions} / ${ov.failedTransactions}</div></div>
            <div class="kpi-card"><div class="muted small-text">Users / Active SSE</div><div class="kpi-val">${ov.totalUsers} / ${ov.activeSseConnections}</div></div>
        `;

        $('admin-risk-alerts').innerHTML = ov.riskAlerts.length === 0
            ? '<p class="muted">No flagged risk transactions.</p>'
            : `<table><thead><tr><th>Ref</th><th>Risk</th><th>Reason</th><th>Action</th></tr></thead><tbody>
                ${ov.riskAlerts.map(r => `
                    <tr>
                        <td><code>${escapeHtml(r.transactionReference)}</code></td>
                        <td>${riskTag(r.riskLevel)}</td>
                        <td>${escapeHtml(r.riskReason)}</td>
                        <td>${r.reviewedByAdmin ? '<span class="tag tag-success">Reviewed</span>'
                            : `<button class="btn btn-outline btn-sm" onclick="window.__reviewRisk('${escapeHtml(r.transactionReference)}')">Review</button>`}</td>
                    </tr>
                `).join('')}
            </tbody></table>`;

        $('admin-merchant-stats').innerHTML = `<table>
            <thead><tr><th>Merchant</th><th>Category</th><th>Tx Count</th><th>Volume</th></tr></thead>
            <tbody>${ov.merchantStats.map(m => `
                <tr><td>${escapeHtml(m.name)}</td><td>${m.category}</td><td>${m.transactionCount}</td><td><strong>${fmtINR(m.totalReceived)}</strong></td></tr>
            `).join('')}</tbody>
        </table>`;

        $('admin-users-table').innerHTML = `<table>
            <thead><tr><th>ID</th><th>Name</th><th>Email</th><th>Role</th><th>Status</th></tr></thead>
            <tbody>${ov.users.map(u => `
                <tr><td>${u.id}</td><td>${escapeHtml(u.fullName)}</td><td>${escapeHtml(u.email)}</td><td>${u.role}</td><td>${statusTag(u.status)}</td></tr>
            `).join('')}</tbody>
        </table>`;

        $('admin-txns-table').innerHTML = `<table>
            <thead><tr><th>Ref</th><th>Type</th><th>From → To</th><th>Amount</th><th>Status</th><th>Risk</th></tr></thead>
            <tbody>${ov.recentTransactions.map(t => `
                <tr class="clickable" onclick="window.__openReceipt('${escapeHtml(t.transactionReference)}')">
                    <td><code>${escapeHtml(t.transactionReference)}</code></td>
                    <td>${t.transactionType}</td>
                    <td>${escapeHtml(t.senderLabel)} → ${escapeHtml(t.receiverLabel)}</td>
                    <td><strong>${fmtINR(t.amount)}</strong></td>
                    <td>${statusTag(t.status)}</td>
                    <td>${riskTag(t.riskLevel)}</td>
                </tr>
            `).join('')}</tbody>
        </table>`;
    }

    window.__reviewRisk = async (ref) => {
        await api(`/api/admin/risk/${encodeURIComponent(ref)}/review`, { method: 'POST' });
        toast('Risk Reviewed', `Marked ${ref} as reviewed.`);
        await loadAdminOverview();
    };

    // NAVIGATION & EVENT BINDINGS
    function navigate(section) {
        document.querySelectorAll('.nav-item').forEach(b => b.classList.toggle('active', b.dataset.section === section));
        document.querySelectorAll('.page-section').forEach(s => s.classList.toggle('active', s.id === 'sec-' + section));
        const activeBtn = document.querySelector(`.nav-item[data-section="${section}"]`);
        $('page-title').textContent = activeBtn ? activeBtn.textContent.replace(/\d+$/, '').trim() : section;
        $('sidebar').classList.remove('open');
        if (section === 'analytics') loadAnalytics();
        if (section === 'admin' && state.user?.role === 'ADMIN') loadAdminOverview();
    }

    function bindUiEvents() {
        document.querySelectorAll('[data-auth-tab]').forEach(btn => {
            btn.addEventListener('click', () => {
                const tab = btn.dataset.authTab;
                document.querySelectorAll('[data-auth-tab]').forEach(b => b.classList.toggle('active', b === btn));
                $('login-form').classList.toggle('hidden', tab !== 'login');
                $('register-form').classList.toggle('hidden', tab !== 'register');
            });
        });

        $('login-form').addEventListener('submit', (e) => {
            e.preventDefault();
            performLogin($('login-email').value, $('login-password').value);
        });

        $('register-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const res = await api('/api/auth/register', {
                    method: 'POST',
                    body: JSON.stringify({
                        fullName: $('reg-name').value,
                        email: $('reg-email').value,
                        phone: $('reg-phone').value,
                        password: $('reg-password').value
                    })
                });
                onAuthSuccess(res);
            } catch (err) {
                showAuthMessage(err.message, true);
            }
        });

        $('logout-btn').addEventListener('click', logout);
        $('open-sidebar-btn').addEventListener('click', () => $('sidebar').classList.add('open'));
        $('close-sidebar-btn').addEventListener('click', () => $('sidebar').classList.remove('open'));
        $('topbar-notif-btn').addEventListener('click', () => navigate('notifications'));

        document.querySelectorAll('.nav-item').forEach(btn => {
            btn.addEventListener('click', () => navigate(btn.dataset.section));
        });
        document.querySelectorAll('[data-goto]').forEach(btn => {
            btn.addEventListener('click', () => navigate(btn.dataset.goto));
        });

        $('topup-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                await api('/api/transactions/topup', {
                    method: 'POST',
                    body: JSON.stringify({
                        amount: Number($('topup-amount').value),
                        description: $('topup-desc').value,
                        idempotencyKey: crypto.randomUUID()
                    })
                });
                await refreshAllData();
            } catch (err) { toast('Top-Up Failed', err.message, 'error'); }
        });

        $('withdraw-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                await api('/api/transactions/withdraw', {
                    method: 'POST',
                    body: JSON.stringify({
                        amount: Number($('withdraw-amount').value),
                        description: $('withdraw-desc').value,
                        idempotencyKey: crypto.randomUUID()
                    })
                });
                await refreshAllData();
            } catch (err) { toast('Withdrawal Failed', err.message, 'error'); }
        });

        $('lookup-recipient-btn').addEventListener('click', async () => {
            try {
                const res = await api('/api/wallets/lookup?email=' + encodeURIComponent($('transfer-email').value));
                $('recipient-lookup-result').textContent = `Verified: ${res.fullName} (${res.mainWalletNumber})`;
            } catch (err) {
                $('recipient-lookup-result').textContent = err.message;
            }
        });

        $('transfer-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                await api('/api/transactions/transfer', {
                    method: 'POST',
                    body: JSON.stringify({
                        recipientEmail: $('transfer-email').value,
                        amount: Number($('transfer-amount').value),
                        category: $('transfer-category').value,
                        description: $('transfer-desc').value,
                        idempotencyKey: crypto.randomUUID(),
                        simulateAsync: $('transfer-async').checked
                    })
                });
                await refreshAllData();
            } catch (err) { toast('Transfer Failed', err.message, 'error'); }
        });

        $('mp-amount').addEventListener('input', updateRoundUpPreview);
        $('mp-roundup').addEventListener('change', updateRoundUpPreview);

        $('merchant-pay-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                await api('/api/merchants/pay', {
                    method: 'POST',
                    body: JSON.stringify({
                        merchantCode: $('mp-merchant').value,
                        amount: Number($('mp-amount').value),
                        description: $('mp-desc').value,
                        idempotencyKey: crypto.randomUUID(),
                        applyRoundUp: $('mp-roundup').checked,
                        simulateFailure: $('mp-fail').checked
                    })
                });
                await refreshAllData();
            } catch (err) { toast('Merchant Payment Failed', err.message, 'error'); }
        });

        const showQr = (qr) => {
            state.currentQr = qr;
            $('qr-display-box').classList.remove('hidden');
            $('qr-svg-container').innerHTML = qr.qrSvg;
            $('qr-ref-display').textContent = qr.qrReference;
            $('qr-details-display').textContent = `${qr.merchantName} • ${fmtINR(qr.amount)} • Status: ${qr.status}`;
        };

        $('qr-generate-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const qr = await api('/api/qr/generate', {
                    method: 'POST',
                    body: JSON.stringify({
                        merchantCode: $('qr-merchant').value,
                        amount: Number($('qr-amount').value),
                        description: 'QR checkout simulation'
                    })
                });
                showQr(qr);
            } catch (err) { toast('QR Generation Failed', err.message, 'error'); }
        });

        $('qr-lookup-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const qr = await api('/api/qr/' + encodeURIComponent($('qr-lookup-input').value.trim()));
                showQr(qr);
            } catch (err) { toast('QR Lookup Failed', err.message, 'error'); }
        });

        const payCurrentQr = async (simulateFailure) => {
            if (!state.currentQr) return;
            try {
                const res = await api('/api/qr/confirm', {
                    method: 'POST',
                    body: JSON.stringify({
                        qrReference: state.currentQr.qrReference,
                        idempotencyKey: crypto.randomUUID(),
                        applyRoundUp: true,
                        simulateFailure
                    })
                });
                showQr(res);
                await refreshAllData();
                if (res.transactionReference) {
                    window.__openReceipt(res.transactionReference);
                }
            } catch (err) { toast('QR Payment Error', err.message, 'error'); }
        };

        $('qr-pay-btn').addEventListener('click', () => payCurrentQr(false));
        $('qr-fail-btn').addEventListener('click', () => payCurrentQr(true));

        $('tx-apply-filters').addEventListener('click', loadTransactions);
        $('close-receipt-modal').addEventListener('click', () => $('receipt-modal').classList.add('hidden'));

        $('savings-rule-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                await api('/api/savings/rule', {
                    method: 'PUT',
                    body: JSON.stringify({
                        autoRoundUpEnabled: $('sr-roundup-enabled').checked,
                        roundUpIncrement: Number($('sr-increment').value),
                        fixedSavingsEnabled: $('sr-fixed-enabled').checked,
                        fixedSavingsAmount: Number($('sr-fixed-amount').value),
                        frequency: $('sr-frequency').value
                    })
                });
                toast('Savings Rules Saved', 'Smart micro-savings rules updated.');
                await loadSavings();
            } catch (err) { toast('Update Failed', err.message, 'error'); }
        });

        $('run-scheduled-savings-btn').addEventListener('click', async () => {
            try {
                await api('/api/savings/simulate-scheduled', { method: 'POST' });
                await refreshAllData();
            } catch (err) { toast('Scheduled Save Failed', err.message, 'error'); }
        });

        $('savings-deposit-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                await api('/api/savings/deposit', {
                    method: 'POST',
                    body: JSON.stringify({ amount: Number($('sav-dep-amt').value) })
                });
                await refreshAllData();
            } catch (err) { toast('Deposit Failed', err.message, 'error'); }
        });

        $('savings-withdraw-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                await api('/api/savings/withdraw', {
                    method: 'POST',
                    body: JSON.stringify({ amount: Number($('sav-wd-amt').value) })
                });
                await refreshAllData();
            } catch (err) { toast('Withdrawal Failed', err.message, 'error'); }
        });

        $('create-goal-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                await api('/api/goals', {
                    method: 'POST',
                    body: JSON.stringify({
                        name: $('goal-name').value,
                        category: $('goal-category').value,
                        targetAmount: Number($('goal-target').value),
                        targetDate: $('goal-date').value || null
                    })
                });
                $('goal-name').value = '';
                await loadSavings();
            } catch (err) { toast('Goal Error', err.message, 'error'); }
        });

        $('recurring-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                await api('/api/recurring-payments', {
                    method: 'POST',
                    body: JSON.stringify({
                        title: $('rec-title').value,
                        billerName: $('rec-biller').value,
                        billType: $('rec-billtype').value,
                        category: $('rec-cat').value,
                        amount: Number($('rec-amount').value),
                        frequency: $('rec-freq').value,
                        applyRoundUp: true
                    })
                });
                $('rec-title').value = '';
                await loadRecurring();
                toast('Schedule Created', 'Recurring bill schedule saved.');
            } catch (err) { toast('Schedule Error', err.message, 'error'); }
        });

        $('budget-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                await api('/api/budgets', {
                    method: 'POST',
                    body: JSON.stringify({
                        category: $('bud-cat').value,
                        limitAmount: Number($('bud-limit').value),
                        alertThresholdPercent: Number($('bud-threshold').value)
                    })
                });
                await loadBudgets();
                toast('Budget Saved', 'Monthly category budget updated.');
            } catch (err) { toast('Budget Error', err.message, 'error'); }
        });

        $('mark-all-read-btn').addEventListener('click', async () => {
            await api('/api/notifications/read-all', { method: 'PUT' });
            await loadNotifications();
        });

        $('profile-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const updated = await api('/api/users/me', {
                    method: 'PUT',
                    body: JSON.stringify({ fullName: $('prof-name').value, phone: $('prof-phone').value })
                });
                state.user = updated;
                toast('Profile Updated', 'Your profile details were saved.');
            } catch (err) { toast('Profile Error', err.message, 'error'); }
        });

        document.querySelectorAll('[data-demo-action]').forEach(btn => {
            btn.addEventListener('click', async () => {
                const action = btn.dataset.demoAction;
                if (action === 'reset' && !confirm('Reset all demo data back to initial seeded state?')) {
                    return;
                }
                try {
                    await api(`/api/demo/${action}`, {
                        method: 'POST',
                        body: JSON.stringify({ userEmail: $('demo-target-email').value })
                    });
                    toast('Demo Control Executed', `Action '${action}' completed.`);
                    if (action === 'reset') {
                        await loadDemoAccounts();
                    }
                    await refreshAllData();
                } catch (err) {
                    toast('Demo Action Failed', err.message, 'error');
                }
            });
        });
    }

    // BOOTSTRAP
    bindUiEvents();
    loadDemoAccounts();
    if (state.token) {
        enterDashboard();
    }
})();

