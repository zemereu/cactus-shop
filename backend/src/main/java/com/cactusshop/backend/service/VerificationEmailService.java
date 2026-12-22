package com.cactusshop.backend.service;

import com.cactusshop.backend.model.Order;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Service
public class VerificationEmailService {
    private final HttpClient client;
    private final String apiKey;
    private final String from;
    private final String publicUrl;
    private final ShopSettings settings;
    private final JsonMapper json = JsonMapper.builder().build();

    @Autowired
    public VerificationEmailService(
            @Value("${BREVO_API_KEY:}") String apiKey,
            @Value("${app.mail.from:}") String from,
            @Value("${app.public-url}") String publicUrl,
            ShopSettings settings) {
        this(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build(),
                apiKey, from, publicUrl, settings);
    }

    VerificationEmailService(HttpClient client, String apiKey, String from, String publicUrl,
                             ShopSettings settings) {
        this.client = client;
        this.apiKey = apiKey;
        this.from = from;
        this.publicUrl = publicUrl;
        this.settings = settings;
    }

    public void send(String email, String token) {
        String link = publicUrl.replaceAll("/+$", "") + "/account.html?verify="
                + java.net.URLEncoder.encode(token, java.nio.charset.StandardCharsets.UTF_8);
        String safeLink = org.springframework.web.util.HtmlUtils.htmlEscape(link);

        sendMessage(email, "Verifică adresa de email — Cactus Shop",
                "Confirmă adresa de email în următoarele 24 de ore:\n" + link,
                "<p>Confirmă adresa de email în următoarele 24 de ore:</p>"
                        + "<p><a href=\"" + safeLink + "\">Verifică adresa de email</a></p>");
    }

    public void sendPasswordReset(String email, String token) {
        String link = publicUrl.replaceAll("/+$", "") + "/account.html#reset=" + token;
        String text = "Resetează parola în următoarele 30 de minute: " + link
                + "\nDacă nu ai cerut resetarea, ignoră acest mesaj.";

        sendMessage(email, "Resetare parolă — Cactus Shop", text,
                "<p>Linkul expiră în 30 de minute.</p><p><a href=\""
                        + org.springframework.web.util.HtmlUtils.htmlEscape(link)
                        + "\">Resetează parola</a></p><p>Dacă nu ai cerut resetarea, ignoră acest mesaj.</p>");
    }

    @Async
    public void sendOrderConfirmation(Order order) {
        sendOrderMessage(order, order.getEmail(), "Confirmare comandă #" + order.getId() + " — Cactus Shop",
                "Comanda #" + order.getId() + " a fost înregistrată.\n\n"
                        + summary(order)
                        + "\n\n" + paymentDetails(order)
                        + "\n\nCod comandă: " + order.getOrderToken()
                        + "\nPoți verifica statusul folosind codul și emailul la " + page("orders.html")
                        + "\nAcest mesaj confirmă înregistrarea comenzii, nu plata."
                        + "\n\nRetrageți-vă din contract aici: " + withdrawalPage(order)
                        + "\nTermeni și condiții: " + page("terms.html"));
    }

    @Async
    public void sendNewOrderNotification(Order order) {
        if (settings.getOrderNotifyEmail().isEmpty()) return;

        sendOrderMessage(order, settings.getOrderNotifyEmail(),
                "Comandă nouă #" + order.getId() + " — " + order.getTotalPrice().setScale(2) + " RON",
                "Client: " + order.getCustomerName()
                        + "\nTelefon: " + order.getPhone()
                        + "\nEmail: " + order.getEmail()
                        + "\n\n" + summary(order)
                        + "\n\nVezi comanda în " + page("admin.html"));
    }

    @Async
    public void sendOrderStatus(Order order, boolean unpaidInTime) {
        String message = switch (order.getStatus()) {
            case "Plătită - în pregătire" -> "Am primit plata. Pregătim comanda pentru livrare.";
            case "Expediată" -> "Comanda a fost predată pentru livrare.";
            case "Livrată" -> "Comanda a fost livrată. Îți mulțumim!";
            case "Anulată" -> unpaidInTime
                    ? "Comanda a fost anulată automat, pentru că plata nu a fost confirmată la timp."
                    + " Dacă ai plătit deja, contactează-ne."
                    : "Comanda a fost anulată.";
            case "Returnată" -> "Am înregistrat returul produselor.";
            default -> null;
        };
        if (message == null) return;

        sendOrderMessage(order, order.getEmail(),
                "Comanda #" + order.getId() + ": " + order.getStatus() + " — Cactus Shop",
                message + "\n\n" + summary(order));
    }

    // Confirmarea de primire cerută de lege: conținutul declarației, data și ora.
    @Async
    public void sendWithdrawalReceipt(Order order) {
        sendOrderMessage(order, order.getEmail(),
                "Am primit retragerea din contract — comanda #" + order.getId() + " — Cactus Shop",
                "Am primit declarația ta de retragere din contract.\n\n"
                        + withdrawalStatement(order)
                        + "\n\nPăstrează acest email ca dovadă. Te contactăm pentru pașii următori.");
    }

    @Async
    public void sendWithdrawalNotification(Order order) {
        if (settings.getOrderNotifyEmail().isEmpty()) return;

        sendOrderMessage(order, settings.getOrderNotifyEmail(),
                "Retragere din contract — comanda #" + order.getId(),
                withdrawalStatement(order)
                        + "\nTelefon: " + (order.getPhone() == null ? "—" : order.getPhone())
                        + "\nStatus comandă: " + order.getStatus()
                        + "\n\nVezi comanda în " + page("admin.html"));
    }

    private String withdrawalStatement(Order order) {
        String details = order.getWithdrawalDetails().isEmpty()
                ? "" : "\nDetalii: " + order.getWithdrawalDetails();

        return "Trimisă la: " + ShopTime.format(order.getWithdrawalRequestedAt())
                + "\nNume: " + order.getWithdrawalName()
                + "\nEmail: " + order.getEmail()
                + "\nComanda: #" + order.getId()
                + "\nProduse: " + order.getPurchasedItems()
                + details;
    }

    private String withdrawalPage(Order order) {
        return page("withdrawal.html?order=" + order.getId());
    }

    private String summary(Order order) {
        String shipping = order.getShippingCost() == null
                ? "" : "\nLivrare: " + order.getShippingCost().setScale(2) + " RON";

        return "Produse: " + order.getPurchasedItems() + shipping
                + "\nTotal: " + order.getTotalPrice().setScale(2) + " RON"
                + "\nAdresă: " + order.getAddress();
    }

    private String paymentDetails(Order order) {
        String due = order.getPaymentDueAt() == null ? "" : "\nPlătește până la "
                + ShopTime.format(order.getPaymentDueAt())
                + ". După acest termen, comanda se anulează automat.";

        if (settings.getIban().isEmpty()) {
            return "Contactează-ne pentru datele de plată." + due;
        }

        return "Plata prin transfer bancar:"
                + "\nIBAN: " + settings.getIban()
                + "\nBanca: " + settings.getBank()
                + "\nTitular: " + settings.getHolder()
                + "\nDetalii plată: Comanda " + order.getId() + due;
    }

    private String contactDetails() {
        String contact = java.util.stream.Stream.of(settings.getContactEmail(), settings.getContactPhone())
                .filter(value -> !value.isEmpty())
                .collect(java.util.stream.Collectors.joining(", "));
        return contact.isEmpty() ? "" : "\n\nContact: " + contact;
    }

    private String page(String name) {
        return publicUrl.replaceAll("/+$", "") + "/" + name;
    }

    // Rulează în fundal: o problemă la email nu trebuie să afecteze comanda.
    private void sendOrderMessage(Order order, String to, String subject, String text) {
        String body = to.equals(order.getEmail()) ? text + contactDetails() : text;
        try {
            sendMessage(to, subject, body, "<p>"
                    + org.springframework.web.util.HtmlUtils.htmlEscape(body).replace("\n", "<br>") + "</p>");
        } catch (RuntimeException ex) {
            org.slf4j.LoggerFactory.getLogger(VerificationEmailService.class)
                    .warn("Email not confirmed for order {} ({})", order.getId(), subject);
        }
    }

    private void sendMessage(String email, String subject, String text, String html) {
        if (apiKey.isBlank() || from.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Trimiterea emailurilor nu este configurată încă.");
        }

        String body = json.writeValueAsString(Map.of(
                "sender", Map.of("name", "Cactus Shop", "email", from),
                "to", List.of(Map.of("email", email)),
                "subject", subject,
                "textContent", text,
                "htmlContent", html));

        HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.brevo.com/v3/smtp/email"))
                .timeout(Duration.ofSeconds(10))
                .header("api-key", apiKey)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        try {
            var response = client.send(request, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw unavailable();
            }
        } catch (IOException ex) {
            throw unavailable();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw unavailable();
        }
    }

    private ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Trimiterea emailului nu a putut fi confirmată. Verifică inboxul sau reîncearcă mai târziu.");
    }
}