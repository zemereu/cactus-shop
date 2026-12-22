"use strict";
// Funcția online de retragere din contract, în doi pași: declarația, apoi confirmarea ei.
// Funcțiile și constantele comune vin din shared.ts.
var __awaiter = (this && this.__awaiter) || function (thisArg, _arguments, P, generator) {
    function adopt(value) { return value instanceof P ? value : new P(function (resolve) { resolve(value); }); }
    return new (P || (P = Promise))(function (resolve, reject) {
        function fulfilled(value) { try { step(generator.next(value)); } catch (e) { reject(e); } }
        function rejected(value) { try { step(generator["throw"](value)); } catch (e) { reject(e); } }
        function step(result) { result.done ? resolve(result.value) : adopt(result.value).then(fulfilled, rejected); }
        step((generator = generator.apply(thisArg, _arguments || [])).next());
    });
};
const withdrawalForm = document.getElementById('withdrawal-form');
const withdrawalReview = document.getElementById('withdrawal-review');
const withdrawalDone = document.getElementById('withdrawal-done');
const withdrawalError = document.getElementById('withdrawal-error');
const withdrawalConfirm = document.getElementById('withdrawal-confirm');
const withdrawalName = document.getElementById('withdrawal-name');
const withdrawalOrder = document.getElementById('withdrawal-order');
const withdrawalEmail = document.getElementById('withdrawal-email');
const withdrawalDetails = document.getElementById('withdrawal-details');
withdrawalOrder.value = new URLSearchParams(window.location.search).get('order') || '';
getCustomerProfile().then(profile => {
    if (!profile)
        return;
    withdrawalName.value = withdrawalName.value || profile.name;
    withdrawalEmail.value = withdrawalEmail.value || profile.email;
}).catch(() => { });
function showWithdrawalStep(step) {
    [withdrawalForm, withdrawalReview, withdrawalDone].forEach(el => el.hidden = el !== step);
}
function withdrawalRows(rows) {
    return rows.filter(([, value]) => value)
        .map(([label, value]) => `<dt>${label}</dt><dd>${escapeHtml(value)}</dd>`).join('');
}
function withdrawalStatementRows() {
    return [
        ['Nume', withdrawalName.value.trim()],
        ['Comanda', withdrawalOrder.value.trim()],
        ['Email pentru confirmare', withdrawalEmail.value.trim()],
        ['Detalii', withdrawalDetails.value.trim()]
    ];
}
withdrawalForm.addEventListener('submit', event => {
    event.preventDefault();
    for (const input of [withdrawalName, withdrawalOrder]) {
        input.value = input.value.trim();
        if (!input.reportValidity())
            return;
    }
    withdrawalError.hidden = true;
    document.getElementById('withdrawal-summary').innerHTML = withdrawalRows(withdrawalStatementRows());
    showWithdrawalStep(withdrawalReview);
    document.getElementById('withdrawal-review-title').focus();
});
document.getElementById('withdrawal-back').addEventListener('click', () => {
    if (withdrawalConfirm.disabled)
        return;
    showWithdrawalStep(withdrawalForm);
    withdrawalName.focus();
});
withdrawalConfirm.addEventListener('click', () => __awaiter(void 0, void 0, void 0, function* () {
    if (withdrawalConfirm.disabled)
        return;
    withdrawalConfirm.disabled = true;
    withdrawalError.hidden = true;
    try {
        const response = yield fetch(`${API_BASE}/api/orders/withdrawal`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                name: withdrawalName.value.trim(),
                orderReference: withdrawalOrder.value.trim(),
                email: withdrawalEmail.value.trim(),
                details: withdrawalDetails.value.trim()
            })
        });
        if (!response.ok)
            throw new Error(yield responseError(response));
        const order = yield response.json();
        withdrawalDone.innerHTML = `
            <h3 style="color: #2f694b; margin-top: 0;">Am primit declarația de retragere</h3>
            <p>Trimitem confirmarea la <strong>${escapeHtml(withdrawalEmail.value.trim())}</strong>. Verifică și folderul Spam.</p>
            <dl>${withdrawalRows([
            ['Trimisă la', formatOrderDate(order.withdrawalRequestedAt)],
            ['Comanda', `#${order.id}`],
            ['Produse', order.purchasedItems],
            ['Nume', withdrawalName.value.trim()],
            ['Detalii', withdrawalDetails.value.trim()]
        ])}</dl>
            <p>Te contactăm pentru pașii următori.</p>`;
        showWithdrawalStep(withdrawalDone);
    }
    catch (error) {
        withdrawalError.textContent = error instanceof TypeError
            ? 'Nu am putut contacta serverul. Verifică internetul și reîncearcă.'
            : error.message;
        withdrawalError.hidden = false;
    }
    finally {
        withdrawalConfirm.disabled = false;
    }
}));
