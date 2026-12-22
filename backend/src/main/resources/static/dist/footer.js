"use strict";
var __awaiter = (this && this.__awaiter) || function (thisArg, _arguments, P, generator) {
    function adopt(value) { return value instanceof P ? value : new P(function (resolve) { resolve(value); }); }
    return new (P || (P = Promise))(function (resolve, reject) {
        function fulfilled(value) { try { step(generator.next(value)); } catch (e) { reject(e); } }
        function rejected(value) { try { step(generator["throw"](value)); } catch (e) { reject(e); } }
        function step(result) { result.done ? resolve(result.value) : adopt(result.value).then(fulfilled, rejected); }
        step((generator = generator.apply(thisArg, _arguments || [])).next());
    });
};
// Datele de contact din footer. Fișierul nu depinde de shared.ts, ca să meargă și pe paginile simple.
(() => __awaiter(void 0, void 0, void 0, function* () {
    const footerLinks = document.querySelector('.legal-links');
    if (!footerLinks)
        return;
    try {
        const response = yield fetch('/api/config');
        if (!response.ok)
            return;
        const config = yield response.json();
        const addContact = (value, href) => {
            if (typeof value !== 'string' || !value)
                return;
            const link = document.createElement('a');
            link.href = href(value);
            link.textContent = value;
            footerLinks.appendChild(link);
        };
        addContact(config.contactEmail, email => `mailto:${email}`);
        addContact(config.contactPhone, phone => `tel:${phone.replace(/[^+0-9]/g, '')}`);
    }
    catch (_a) {
        // Restul paginii funcționează și fără datele de contact.
    }
}))();
