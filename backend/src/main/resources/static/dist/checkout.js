"use strict";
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
const cart = loadCartFromStorage();
window.addEventListener('storage', event => {
    if ((event.key === CART_STORAGE_KEY || event.key === null) && !checkoutSubmitting && !checkoutCompleted) {
        cart.splice(0, cart.length, ...loadCartFromStorage());
        renderCheckoutItems();
    }
});
if (cart.length === 0) {
    window.location.href = 'shop.html';
}
// Null până când serverul confirmă costul de livrare.
let shopConfig = null;
function cartTotalCents() {
    var _a;
    return cart.reduce((sum, item) => sum + Math.round(item.price * 100), 0)
        + Math.round(((_a = shopConfig === null || shopConfig === void 0 ? void 0 : shopConfig.shippingCost) !== null && _a !== void 0 ? _a : 0) * 100);
}
function renderCheckoutItems() {
    const container = document.getElementById('checkout-items');
    const totalEl = document.getElementById('checkout-total');
    if (!container || !totalEl)
        return;
    const grouped = groupCartItems(cart);
    let html = '';
    grouped.forEach(({ item, qty }) => {
        const line = Math.round(item.price * 100) * qty;
        html += `
            <div style="display: flex; justify-content: space-between; align-items: center; padding: 8px 0; border-bottom: 1px dashed #eee; font-size: 0.95em;">
                <div>
                    <i class="fa-solid fa-leaf" style="color: #2f694b; margin-right: 4px;"></i>
                    <strong>${escapeHtml(item.name)}</strong> ${hybridBadge(item)}
                    <span style="color: #59645c; margin-left: 4px;">×${qty}</span>
                </div>
                <strong style="color: #b32626;">${(line / 100).toFixed(2)} RON</strong>
            </div>`;
    });
    container.innerHTML = html;
    totalEl.innerText = (cartTotalCents() / 100).toFixed(2);
    const shippingEl = document.getElementById('checkout-shipping');
    if (shippingEl && shopConfig) {
        shippingEl.innerText = shopConfig.shippingCost > 0
            ? `${shopConfig.shippingCost.toFixed(2)} RON`
            : 'gratuită';
    }
}
renderCheckoutItems();
// Dacă eșuează, reîncercăm la trimiterea comenzii.
const configRequest = fetchShopConfig().then(config => {
    shopConfig = config;
    renderCheckoutItems();
}).catch(() => { });
const phoneInput = document.getElementById('checkout-phone');
// Aceeași regulă ca în OrderRequestDTO.
function isValidPhone(value) {
    const digits = value.replace(/[^0-9]/g, '').length;
    return /^[+0-9() .-]{9,30}$/.test(value) && digits >= 9 && digits <= 15;
}
// Datele contului autentificat
let isLoggedIn = false;
function prefillFromAccount() {
    return __awaiter(this, void 0, void 0, function* () {
        try {
            const profile = yield getCustomerProfile();
            if (!profile)
                return;
            isLoggedIn = true;
            document.getElementById('checkout-name').value = profile.name || '';
            document.getElementById('checkout-email').value = profile.email || '';
            document.getElementById('checkout-address').value = profile.address || '';
            phoneInput.value = profile.phone || '';
            // Cerem telefonul aici dacă nu e salvat în cont.
            const hasPhone = isValidPhone(phoneInput.value.trim());
            document.getElementById('checkout-phone-field').style.display = hasPhone ? 'none' : 'block';
            const formFields = document.getElementById('checkout-fields');
            const info = document.getElementById('logged-in-info');
            const loggedName = document.getElementById('checkout-logged-name');
            formFields.style.display = 'none';
            loggedName.innerText = profile.name;
            info.style.display = 'block';
            info.innerHTML = `
            <div style="margin-bottom: 12px;">
                <i class="fa-solid fa-circle-check" style="color: #2f694b; font-size: 1.2em;"></i>
                <strong style="color: #2f694b;"> Logat ca ${escapeHtml(profile.name)}</strong>
            </div>
            <div style="display: flex; flex-direction: column; gap: 6px; font-size: 0.95em;">
                <div><i class="fa-solid fa-envelope" style="color: #2f694b; width: 20px;"></i> ${escapeHtml(profile.email)}</div>
                <div><i class="fa-solid fa-location-dot" style="color: #2f694b; width: 20px;"></i> ${escapeHtml(profile.address || 'Fără adresă salvată')}</div>
                ${hasPhone ? `<div><i class="fa-solid fa-phone" style="color: #2f694b; width: 20px;"></i> ${escapeHtml(phoneInput.value)}</div>` : ''}
            </div>
            ${!profile.address ? '<p style="color: #b32626; margin: 8px 0 0; font-size: 0.85em;"><i class="fa-solid fa-triangle-exclamation"></i> Adaugă o adresă în <a href="account.html" style="color: #2f694b; font-weight: bold;">contul tău</a> înainte de a comanda.</p>' : ''}
        `;
        }
        catch (_a) {
            // Formularul rămâne disponibil dacă autentificarea nu poate fi verificată.
        }
    });
}
const accountPrefill = prefillFromAccount();
// Aceeași cheie este păstrată la reîncercări cu rezultat incert.
const CHECKOUT_ATTEMPT_KEY = 'checkoutAttempt';
const checkoutSubmitBtn = document.getElementById('submit-order-btn');
let checkoutSubmitting = false;
let checkoutCompleted = false;
function readPendingAttempt() {
    try {
        const stored = JSON.parse(sessionStorage.getItem(CHECKOUT_ATTEMPT_KEY) || 'null');
        return stored && typeof stored.key === 'string' && typeof stored.body === 'string' ? stored : null;
    }
    catch (_a) {
        return null;
    }
}
// Spune dacă o cerere cu răspuns pierdut a creat totuși comanda.
function findPlacedOrder(key) {
    return __awaiter(this, void 0, void 0, function* () {
        const response = yield fetch(`${API_BASE}/api/orders/attempt/${encodeURIComponent(key)}`);
        if (response.status === 404)
            return null;
        if (!response.ok) {
            throw new Error('Nu am putut verifica dacă încercarea anterioară a fost înregistrată. Reîncearcă în câteva momente.');
        }
        return response.json();
    });
}
function finishCheckout(order, orderedIds, fromEarlierAttempt) {
    checkoutCompleted = true;
    // Eliminăm doar cantitățile comandate, păstrând adăugările din alte taburi.
    const ordered = new Map();
    orderedIds.forEach(id => ordered.set(id, (ordered.get(id) || 0) + 1));
    const remaining = loadCartFromStorage().filter(item => {
        const left = ordered.get(item.id) || 0;
        if (left === 0)
            return true;
        ordered.set(item.id, left - 1);
        return false;
    });
    if (saveCartToStorage(remaining)) {
        try {
            sessionStorage.removeItem(CHECKOUT_ATTEMPT_KEY);
        }
        catch (_a) {
        }
    }
    document.querySelector('main > div > div[style*="display: flex"]').style.display = 'none';
    const confirm = document.getElementById('order-confirmation');
    confirm.style.display = 'block';
    confirm.innerHTML = `
        <i class="fa-solid fa-circle-check" style="font-size: 3em; color: #2f694b; margin-bottom: 15px;"></i>
        <h3 style="color: #2f694b; margin: 0 0 10px;">Comanda #${order.id} a fost plasată!</h3>
        ${fromEarlierAttempt ? '<p role="status" style="background: #fff3e0; padding: 12px; border-radius: 8px;">Prima încercare fusese deja înregistrată, cu datele și produsele de atunci. Modificările făcute după aceea nu sunt incluse. Contactează-ne dacă trebuie schimbat ceva.</p>' : ''}
        <p>Total de plată: <strong>${Number(order.totalPrice).toFixed(2)} RON</strong></p>
        <p style="color: #555; margin: 0 0 15px;">Codul comenzii tale:</p>
        <code style="background: #f0edd4; padding: 8px 16px; border-radius: 6px; font-size: 1.2em; font-weight: bold; display: inline-block; margin-bottom: 15px;">${escapeHtml(order.orderToken)}</code>
        <p style="color: #555; font-size: 0.9em;">Salvează codul pentru verificare ulterioară.</p>
        ${paymentDetailsHtml(order, shopConfig)}
        <div style="margin-top: 20px; display: flex; gap: 10px; justify-content: center;">
            <a href="orders.html" style="background: #2f694b; color: #fdf2b8; padding: 10px 20px; border-radius: 8px; text-decoration: none; font-weight: bold;">
                <i class="fa-solid fa-box"></i> Vezi comenzile
            </a>
            <a href="shop.html" style="background: #FF9800; color: white; padding: 10px 20px; border-radius: 8px; text-decoration: none; font-weight: bold;">
                <i class="fa-solid fa-cart-shopping"></i> Continuă cumpărăturile
            </a>
        </div>`;
}
if (checkoutSubmitBtn) {
    checkoutSubmitBtn.addEventListener('click', () => __awaiter(void 0, void 0, void 0, function* () {
        yield Promise.all([accountPrefill, configRequest]);
        if (checkoutSubmitting || checkoutCompleted)
            return;
        cart.splice(0, cart.length, ...loadCartFromStorage());
        renderCheckoutItems();
        if (!cart.length) {
            showToast('Coșul este gol. Adaugă produse înainte de a comanda.');
            return;
        }
        const nameVal = document.getElementById('checkout-name').value.trim();
        const emailVal = document.getElementById('checkout-email').value.trim();
        const addressVal = document.getElementById('checkout-address').value.trim();
        const errorEl = document.getElementById('checkout-error');
        if (!nameVal || !emailVal || !addressVal) {
            if (errorEl) {
                errorEl.innerHTML = isLoggedIn && !addressVal
                    ? 'Adaugă o adresă în <a href="account.html" style="color:#2f694b; font-weight:bold;">contul tău</a> mai întâi.'
                    : 'Completează toate câmpurile.';
                errorEl.style.display = 'block';
            }
            return;
        }
        if (errorEl)
            errorEl.style.display = 'none';
        if (!isLoggedIn) {
            for (const id of ['checkout-name', 'checkout-email', 'checkout-address']) {
                const field = document.getElementById(id);
                field.value = field.value.trim();
                field.setCustomValidity(field.value.length > 255
                    ? 'Folosește cel mult 255 de caractere.' : '');
                if (!field.reportValidity())
                    return;
            }
        }
        const phoneVal = phoneInput.value.trim();
        phoneInput.setCustomValidity(isValidPhone(phoneVal) ? '' : 'Introdu un număr de telefon valid.');
        if (!phoneInput.reportValidity())
            return;
        checkoutSubmitting = true;
        checkoutSubmitBtn.setAttribute('disabled', 'true');
        checkoutSubmitBtn.innerHTML = '<i class="fa-solid fa-spinner fa-spin"></i> Se procesează...';
        try {
            const body = JSON.stringify({
                customerName: nameVal,
                email: emailVal,
                phone: phoneVal,
                address: addressVal,
                cactusIds: cart.map(item => item.id).sort((a, b) => a - b),
                expectedTotal: (cartTotalCents() / 100).toFixed(2)
            });
            let pending = readPendingAttempt();
            // Datele s-au schimbat după o încercare cu rezultat incert: întrebăm serverul,
            // ca să nu blocăm clientul și nici să nu dublăm comanda.
            if (pending && pending.body !== body) {
                const placed = yield findPlacedOrder(pending.key);
                if (placed) {
                    finishCheckout(placed, JSON.parse(pending.body).cactusIds, true);
                    return;
                }
                sessionStorage.removeItem(CHECKOUT_ATTEMPT_KEY);
                pending = null;
            }
            // Reîncercarea ajunge la server chiar dacă prima cerere a consumat ultimul produs.
            if (!pending) {
                const config = yield fetchShopConfig().catch(() => {
                    throw new Error('Nu am putut verifica costul de livrare. Coșul a fost păstrat. Reîncearcă mai târziu.');
                });
                const shippingChanged = config.shippingCost !== (shopConfig === null || shopConfig === void 0 ? void 0 : shopConfig.shippingCost);
                shopConfig = config;
                if (shippingChanged) {
                    renderCheckoutItems();
                    throw new Error('Costul de livrare s-a actualizat. Verifică totalul și apasă din nou Trimite Comanda pentru confirmare.');
                }
                const cartCounts = groupCartItems(cart);
                const problems = [];
                const prices = new Map();
                for (const [id, { qty }] of cartCounts) {
                    const r = yield fetch(`${API_BASE}/api/cacti/${id}`);
                    if (r.status === 404) {
                        problems.push(`Produsul #${id} nu mai este disponibil.`);
                        continue;
                    }
                    if (!r.ok) {
                        throw new Error('Nu am putut verifica produsele. Coșul a fost păstrat. Reîncearcă mai târziu.');
                    }
                    const fresh = yield r.json();
                    if (!Number.isFinite(fresh.price) || fresh.price < 0) {
                        throw new Error("Preț invalid. Reîncearcă mai târziu.");
                    }
                    prices.set(id, fresh.price);
                    if (fresh.stock < qty) {
                        problems.push(`"${fresh.name}" — doar ${fresh.stock} în stoc, ai ${qty} în coș.`);
                    }
                }
                if (problems.length)
                    throw new Error(problems.join('\n'));
                if (cart.some(item => Math.round(item.price * 100) !== Math.round(prices.get(item.id) * 100))) {
                    cart.forEach(item => item.price = prices.get(item.id));
                    localStorage.setItem(CART_STORAGE_KEY, JSON.stringify(cart));
                    renderCheckoutItems();
                    throw new Error('Prețurile s-au modificat. Verifică totalul actualizat și apasă din nou Trimite Comanda pentru confirmare.');
                }
            }
            const attempt = pending || { key: crypto.randomUUID(), body };
            // Nu trimitem comanda dacă nu putem salva cheia pentru reîncercare.
            sessionStorage.setItem(CHECKOUT_ATTEMPT_KEY, JSON.stringify(attempt));
            const response = yield fetch(`${API_BASE}/api/orders`, {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                    'Idempotency-Key': attempt.key
                },
                body: attempt.body
            });
            if (!response.ok) {
                const errText = yield responseError(response);
                if (response.status >= 400 && response.status < 500 && ![408, 429].includes(response.status)) {
                    sessionStorage.removeItem(CHECKOUT_ATTEMPT_KEY);
                }
                throw new Error(errText);
            }
            finishCheckout(yield response.json(), cart.map(item => item.id), false);
        }
        catch (e) {
            if (errorEl) {
                errorEl.innerText = e instanceof Error
                    ? e.message
                    : 'Eroare de conexiune. Reîncearcă pentru confirmarea comenzii.';
                errorEl.style.display = 'block';
            }
        }
        finally {
            if (!checkoutCompleted) {
                checkoutSubmitting = false;
                checkoutSubmitBtn.removeAttribute('disabled');
                checkoutSubmitBtn.innerHTML = '<i class="fa-solid fa-paper-plane"></i> Trimite Comanda';
            }
        }
    }));
}
