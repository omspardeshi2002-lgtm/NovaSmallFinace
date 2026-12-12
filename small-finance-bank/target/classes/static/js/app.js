const fmtCurrency = (val) => {
    const num = Number(val || 0);
    return '₹' + num.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
};

function showToast(message, isError = false) {
    const toast = document.getElementById('toast');
    toast.textContent = message;
    toast.className = `fixed bottom-5 right-5 z-50 max-w-sm px-4 py-3 rounded-xl shadow-lg text-sm font-medium text-white transition-all ${isError ? 'bg-rose-600' : 'bg-emerald-600'}`;
    toast.classList.remove('hidden');
    setTimeout(() => toast.classList.add('hidden'), 3500);
}

function switchAuthTab(tab) {
    const loginForm = document.getElementById('login-form');
    const regForm = document.getElementById('register-form');
    const tabLogin = document.getElementById('tab-login');
    const tabReg = document.getElementById('tab-register');

    if (tab === 'login') {
        loginForm.classList.remove('hidden');
        regForm.classList.add('hidden');
        tabLogin.className = 'w-1/2 py-3.5 text-sm font-semibold text-emerald-700 border-b-2 border-emerald-600 bg-emerald-50/40';
        tabReg.className = 'w-1/2 py-3.5 text-sm font-semibold text-slate-500 hover:text-slate-800';
    } else {
        regForm.classList.remove('hidden');
        loginForm.classList.add('hidden');
        tabReg.className = 'w-1/2 py-3.5 text-sm font-semibold text-emerald-700 border-b-2 border-emerald-600 bg-emerald-50/40';
        tabLogin.className = 'w-1/2 py-3.5 text-sm font-semibold text-slate-500 hover:text-slate-800';
    }
}

function fillDemo(email) {
    document.getElementById('login-email').value = email;
    document.getElementById('login-password').value = 'Pass@123';
}

async function handleLogin(e) {
    e.preventDefault();
    const email = document.getElementById('login-email').value;
    const password = document.getElementById('login-password').value;

    const res = await fetch('/api/auth/login', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email, password })
    });
    const data = await res.json();
    if (!res.ok) {
        showToast(data.error || 'Login failed', true);
        return;
    }
    showToast('Welcome back, ' + data.fullName);
    await loadDashboard();
}

async function handleRegister(e) {
    e.preventDefault();
    const payload = {
        fullName: document.getElementById('reg-name').value,
        email: document.getElementById('reg-email').value,
        phone: document.getElementById('reg-phone').value,
        accountType: document.getElementById('reg-type').value,
        password: document.getElementById('reg-password').value
    };

    const res = await fetch('/api/auth/register', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
    });
    const data = await res.json();
    if (!res.ok) {
        showToast(data.error || 'Registration failed', true);
        return;
    }
    showToast('Account opened! A/C: ' + data.accountNumber);
    await loadDashboard();
}

async function logout() {
    await fetch('/api/auth/logout', { method: 'POST' });
    document.getElementById('dashboard-view').classList.add('hidden');
    document.getElementById('nav-user-area').classList.add('hidden');
    document.getElementById('auth-view').classList.remove('hidden');
    showToast('Signed out securely');
}

async function loadDashboard() {
    const res = await fetch('/api/account/me');
    if (!res.ok) {
        document.getElementById('auth-view').classList.remove('hidden');
        document.getElementById('dashboard-view').classList.add('hidden');
        return;
    }
    const data = await res.json();
    document.getElementById('auth-view').classList.add('hidden');
    document.getElementById('dashboard-view').classList.remove('hidden');
    document.getElementById('nav-user-area').classList.remove('hidden');

    document.getElementById('nav-user-name').textContent = data.email;
    document.getElementById('dash-name').textContent = data.fullName;
    document.getElementById('dash-type').textContent = data.accountType + ' ACCOUNT';
    document.getElementById('dash-acc-num').textContent = data.accountNumber;
    document.getElementById('dash-balance').textContent = fmtCurrency(data.balance);

    renderTransactions(data.transactions || []);
}

function renderTransactions(list) {
    const tbody = document.getElementById('tx-table-body');
    if (!list.length) {
        tbody.innerHTML = '<tr><td colspan="6" class="py-8 text-center text-slate-400">No transactions recorded yet.</td></tr>';
        return;
    }
    tbody.innerHTML = list.map(tx => {
        const isCredit = tx.type === 'DEPOSIT' || tx.type === 'TRANSFER_IN';
        const badgeColor = isCredit ? 'bg-emerald-50 text-emerald-700' : 'bg-rose-50 text-rose-700';
        const amountColor = isCredit ? 'text-emerald-600 font-semibold' : 'text-rose-600 font-semibold';
        const sign = isCredit ? '+' : '-';
        const dateStr = new Date(tx.timestamp).toLocaleString('en-IN', {
            day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit'
        });

        return `
            <tr class="hover:bg-slate-50/80 transition">
                <td class="py-3.5 px-6 text-slate-600 whitespace-nowrap text-xs">${dateStr}</td>
                <td class="py-3.5 px-4 font-mono text-xs text-slate-500">${tx.referenceId}</td>
                <td class="py-3.5 px-4 text-slate-800">${tx.description}</td>
                <td class="py-3.5 px-4"><span class="px-2 py-0.5 rounded text-xs font-semibold ${badgeColor}">${tx.type}</span></td>
                <td class="py-3.5 px-4 text-right whitespace-nowrap ${amountColor}">${sign}${fmtCurrency(tx.amount)}</td>
                <td class="py-3.5 px-6 text-right whitespace-nowrap font-medium text-slate-700">${fmtCurrency(tx.postBalance)}</td>
            </tr>
        `;
    }).join('');
}

async function verifyBeneficiary() {
    const acc = document.getElementById('tx-to-acc').value.trim();
    const label = document.getElementById('beneficiary-name');
    if (!acc) {
        label.classList.add('hidden');
        return;
    }
    const res = await fetch('/api/account/lookup/' + encodeURIComponent(acc));
    const data = await res.json();
    label.classList.remove('hidden');
    if (res.ok) {
        label.className = 'text-xs mt-1 text-emerald-700 font-medium';
        label.textContent = 'Verified Beneficiary: ' + data.fullName;
    } else {
        label.className = 'text-xs mt-1 text-rose-600 font-medium';
        label.textContent = data.error || 'Account not found';
    }
}

async function handleTransfer(e) {
    e.preventDefault();
    const toAccountNumber = document.getElementById('tx-to-acc').value;
    const amount = document.getElementById('tx-amount').value;
    const remarks = document.getElementById('tx-remarks').value;

    const res = await fetch('/api/transactions/transfer', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ toAccountNumber, amount, remarks })
    });
    const data = await res.json();
    if (!res.ok) {
        showToast(data.error || 'Transfer failed', true);
        return;
    }
    e.target.reset();
    document.getElementById('beneficiary-name').classList.add('hidden');
    showToast('Transfer completed successfully!');
    await loadDashboard();
}

async function handleDeposit(e) {
    e.preventDefault();
    const amount = document.getElementById('dep-amount').value;
    const remarks = document.getElementById('dep-remarks').value;

    const res = await fetch('/api/transactions/deposit', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ amount, remarks })
    });
    const data = await res.json();
    if (!res.ok) {
        showToast(data.error || 'Deposit failed', true);
        return;
    }
    e.target.reset();
    showToast('Funds credited to your account');
    await loadDashboard();
}

async function handleWithdraw(e) {
    e.preventDefault();
    const amount = document.getElementById('wd-amount').value;
    const remarks = document.getElementById('wd-remarks').value;

    const res = await fetch('/api/transactions/withdraw', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ amount, remarks })
    });
    const data = await res.json();
    if (!res.ok) {
        showToast(data.error || 'Withdrawal failed', true);
        return;
    }
    e.target.reset();
    showToast('Withdrawal processed');
    await loadDashboard();
}

function copyAccNum() {
    const acc = document.getElementById('dash-acc-num').textContent;
    navigator.clipboard.writeText(acc);
    showToast('Account number copied: ' + acc);
}

loadDashboard();
