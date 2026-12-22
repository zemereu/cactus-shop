// Funcția online de retragere din contract, în doi pași: declarația, apoi confirmarea ei.
// Funcțiile și constantele comune vin din shared.ts.

const withdrawalForm = document.getElementById('withdrawal-form') as HTMLFormElement;
const withdrawalReview = document.getElementById('withdrawal-review')!;
const withdrawalDone = document.getElementById('withdrawal-done')!;
const withdrawalError = document.getElementById('withdrawal-error')!;
const withdrawalConfirm = document.getElementById('withdrawal-confirm') as HTMLButtonElement;
const withdrawalName = document.getElementById('withdrawal-name') as HTMLInputElement;
const withdrawalOrder = document.getElementById('withdrawal-order') as HTMLInputElement;
const withdrawalEmail = document.getElementById('withdrawal-email') as HTMLInputElement;
const withdrawalDetails = document.getElementById('withdrawal-details') as HTMLTextAreaElement;

withdrawalOrder.value = new URLSearchParams(window.location.search).get('order') || '';

getCustomerProfile().then(profile => {
    if (!profile) return;
    withdrawalName.value = withdrawalName.value || profile.name;
    withdrawalEmail.value = withdrawalEmail.value || profile.email;
}).catch(() => {});

function showWithdrawalStep(step: HTMLElement) {
    [withdrawalForm, withdrawalReview, withdrawalDone].forEach(el => el.hidden = el !== step);
}

function withdrawalRows(rows: Array<[string, string]>): string {
    return rows.filter(([, value]) => value)
        .map(([label, value]) => `<dt>${label}</dt><dd>${escapeHtml(value)}</dd>`).join('');
}

function withdrawalStatementRows(): Array<[string, string]> {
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
        if (!input.reportValidity()) return;
    }
    withdrawalError.hidden = true;
    document.getElementById('withdrawal-summary')!.innerHTML = withdrawalRows(withdrawalStatementRows());
    showWithdrawalStep(withdrawalReview);
    document.getElementById('withdrawal-review-title')!.focus();
});

document.getElementById('withdrawal-back')!.addEventListener('click', () => {
    if (withdrawalConfirm.disabled) return;
    showWithdrawalStep(withdrawalForm);
    withdrawalName.focus();
});

withdrawalConfirm.addEventListener('click', async () => {
    if (withdrawalConfirm.disabled) return;
    withdrawalConfirm.disabled = true;
    withdrawalError.hidden = true;

    try {
        const response = await fetch(`${API_BASE}/api/orders/withdrawal`, {
            method: 'POST',
            headers: {'Content-Type': 'application/json'},
            body: JSON.stringify({
                name: withdrawalName.value.trim(),
                orderReference: withdrawalOrder.value.trim(),
                email: withdrawalEmail.value.trim(),
                details: withdrawalDetails.value.trim()
            })
        });
        if (!response.ok) throw new Error(await responseError(response));

        const order = await response.json();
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
    } catch (error) {
        withdrawalError.textContent = error instanceof TypeError
            ? 'Nu am putut contacta serverul. Verifică internetul și reîncearcă.'
            : (error as Error).message;
        withdrawalError.hidden = false;
    } finally {
        withdrawalConfirm.disabled = false;
    }
});
