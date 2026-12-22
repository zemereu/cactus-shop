// Datele de contact din footer. Fișierul nu depinde de shared.ts, ca să meargă și pe paginile simple.
(async () => {
    const footerLinks = document.querySelector('.legal-links');
    if (!footerLinks) return;

    try {
        const response = await fetch('/api/config');
        if (!response.ok) return;
        const config = await response.json();

        const addContact = (value: unknown, href: (text: string) => string) => {
            if (typeof value !== 'string' || !value) return;
            const link = document.createElement('a');
            link.href = href(value);
            link.textContent = value;
            footerLinks.appendChild(link);
        };

        addContact(config.contactEmail, email => `mailto:${email}`);
        addContact(config.contactPhone, phone => `tel:${phone.replace(/[^+0-9]/g, '')}`);
    } catch {
        // Restul paginii funcționează și fără datele de contact.
    }
})();
