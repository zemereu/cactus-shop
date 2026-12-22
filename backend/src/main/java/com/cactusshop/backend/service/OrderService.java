package com.cactusshop.backend.service;

import com.cactusshop.backend.dto.OrderRequestDTO;
import com.cactusshop.backend.dto.OrderStatusResponseDTO;
import com.cactusshop.backend.dto.WithdrawalRequestDTO;
import com.cactusshop.backend.dto.WithdrawalResponseDTO;
import com.cactusshop.backend.model.Cactus;
import com.cactusshop.backend.model.Customer;
import com.cactusshop.backend.model.Order;
import com.cactusshop.backend.repository.CactusRepository;
import com.cactusshop.backend.repository.CustomerRepository;
import com.cactusshop.backend.repository.OrderRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class OrderService {

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private CactusRepository cactusRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private VerificationEmailService emailService;

    @Autowired
    private ShopSettings settings;

    private static final Set<String> VALID_STATUSES = Set.of(
            "Neplătită", "Plătită - în pregătire", "Expediată", "Livrată", "Anulată", "Returnată"
    );

    private static final Map<String, Set<String>> STATUS_TRANSITIONS = Map.of(
            "Neplătită", Set.of("Plătită - în pregătire", "Anulată"),
            "Plătită - în pregătire", Set.of("Expediată", "Anulată"),
            "Expediată", Set.of("Livrată", "Returnată"),
            "Livrată", Set.of("Returnată"),
            "Anulată", Set.of(),
            "Returnată", Set.of()
    );

    // Only the authenticated principal can establish account ownership.
    @Transactional
    public Order placeOrder(
            OrderRequestDTO request,
            String authenticatedEmail,
            String idempotencyKey) {

        if (idempotencyKey == null || !idempotencyKey.matches(
                "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")) {
            throw new IllegalArgumentException(
                    "Este necesară o cheie Idempotency-Key UUID validă.");
        }

        UUID key = UUID.fromString(idempotencyKey);
        Customer customer =
                authenticatedEmail == null ? null : requireCustomer(authenticatedEmail);

        Map<Long, Integer> quantityMap = new TreeMap<>();
        for (Long id : request.cactusIds()) {
            if (id == null || id <= 0) {
                throw new IllegalArgumentException("Produs invalid.");
            }
            quantityMap.merge(id, 1, Integer::sum);
        }

        String email = customer != null ? customer.getEmail() : request.email().trim();
        String hash = requestHash(request, customer, email, quantityMap);

        lockAttempt(key);

        Optional<Order> previous = orderRepository.findByIdempotencyKey(key);
        if (previous.isPresent()) {
            if (!hash.equals(previous.get().getRequestHash())) {
                throw new IllegalArgumentException(
                        "Cheia comenzii a fost deja folosită pentru alte date.");
            }
            return previous.get();
        }

        List<String> itemNames = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;

        Map<Long, Cactus> cactiMap = new HashMap<>();
        for (Cactus c : cactusRepository.findAllForOrder(quantityMap.keySet())) {
            cactiMap.put(c.getId(), c);
        }

        for (Map.Entry<Long, Integer> entry : quantityMap.entrySet()) {
            Long id = entry.getKey();
            int qty = entry.getValue();

            Cactus cactus = cactiMap.get(id);
            if (cactus == null || !cactus.isActive()) {
                throw new IllegalArgumentException(
                        "Produs indisponibil (id: " + id + ").");
            }

            itemNames.add(cactus.getName() + " ×" + qty);
            total = total.add(
                    cactus.getPrice().multiply(BigDecimal.valueOf(qty)));
        }

        BigDecimal shippingCost = settings.getShippingCost();
        total = total.add(shippingCost);

        if (request.expectedTotal() == null
                || total.compareTo(request.expectedTotal()) != 0) {
            throw new IllegalArgumentException(
                    "Prețul s-a modificat. Verifică totalul actualizat și confirmă din nou comanda.");
        }

        for (Map.Entry<Long, Integer> entry : quantityMap.entrySet()) {
            Long id = entry.getKey();
            int qty = entry.getValue();
            Cactus cactus = cactiMap.get(id);

            int updated = cactusRepository.decrementStock(id, qty);
            if (updated == 0) {
                throw new IllegalStateException(
                        "Produs indisponibil sau stoc insuficient pentru \""
                                + cactus.getName() + "\".");
            }
        }

        Order order = new Order();
        order.setCustomerName(request.customerName().trim());
        order.setEmail(email);
        order.setCustomer(customer);
        order.setIdempotencyKey(key);
        order.setRequestHash(hash);
        order.setPhone(request.phone().trim());
        order.setAddress(request.address().trim());
        order.setShippingCost(shippingCost);
        order.setTotalPrice(total);
        order.setPurchasedItems(String.join(", ", itemNames));
        order.setQuantities(quantityMap);
        order.setStatus("Neplătită");
        if (settings.getUnpaidOrderDays() > 0) {
            order.setPaymentDueAt(LocalDateTime.now(ZoneOffset.UTC)
                    .plusDays(settings.getUnpaidOrderDays()));
        }

        Order saved = orderRepository.save(order);

        afterCommit(() -> {
            emailService.sendOrderConfirmation(saved);
            emailService.sendNewOrderNotification(saved);
        });

        return saved;
    }

    // PostgreSQL holds this per-key lock until commit/rollback.
    private void lockAttempt(UUID key) {
        jdbcTemplate.queryForList(
                "SELECT pg_advisory_xact_lock(?)",
                key.getMostSignificantBits() ^ key.getLeastSignificantBits());
    }

    // Emailurile pleacă doar dacă tranzacția a reușit; trimiterea e asincronă.
    private void afterCommit(Runnable action) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    action.run();
                } catch (RuntimeException ex) {
                    org.slf4j.LoggerFactory.getLogger(OrderService.class)
                            .warn("Order email could not be queued", ex);
                }
            }
        });
    }

    // Lacătul face ca o cerere încă în lucru să se termine înainte să răspundem.
    @Transactional
    public Optional<OrderStatusResponseDTO> findByAttempt(UUID key) {
        lockAttempt(key);
        return orderRepository.findByIdempotencyKey(key).map(this::toStatusResponse);
    }

    private String requestHash(
            OrderRequestDTO request,
            Customer customer,
            String email,
            Map<Long, Integer> quantities) {

        byte[] canonical = JsonMapper.builder().build().writeValueAsBytes(List.of(
                customer == null ? "guest" : customer.getId().toString(),
                request.customerName().trim(),
                email.toLowerCase(Locale.ROOT),
                request.phone().trim(),
                request.address().trim(),
                quantities,
                request.expectedTotal() == null
                        ? "missing"
                        : request.expectedTotal().stripTrailingZeros().toPlainString()));

        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(canonical));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponibil", e);
        }
    }

    public OrderStatusResponseDTO lookupOrder(String orderToken, String email) {
        Order order = orderRepository.findByOrderToken(orderToken).orElse(null);

        if (order == null || order.getEmail() == null
                || !order.getEmail().equalsIgnoreCase(email.trim())) {
            return null;
        }

        return toStatusResponse(order);
    }

    private OrderStatusResponseDTO toStatusResponse(Order order) {
        return new OrderStatusResponseDTO(
                order.getId(),
                order.getOrderToken(),
                order.getStatus(),
                order.getPurchasedItems(),
                order.getTotalPrice(),
                utcString(order.getCreatedAt()),
                order.getShippingCost(),
                utcString(order.getPaymentDueAt()),
                utcString(order.getWithdrawalRequestedAt()));
    }

    private static String utcString(LocalDateTime value) {
        return value != null ? value.atOffset(ZoneOffset.UTC).toString() : "";
    }

    // Doar înregistrează declarația: anularea, returul și banii rămân în seama adminului.
    @Transactional
    public Optional<WithdrawalResponseDTO> requestWithdrawal(WithdrawalRequestDTO request) {
        String reference = request.orderReference().trim();
        Order order = (reference.matches("#?[0-9]{1,18}")
                ? orderRepository.findLockedById(Long.valueOf(reference.replace("#", "")))
                : orderRepository.findLockedByOrderToken(reference)).orElse(null);

        if (order == null || order.getEmail() == null
                || !order.getEmail().equalsIgnoreCase(request.email().trim())) {
            return Optional.empty();
        }
        if (order.getWithdrawalRequestedAt() != null) {
            throw new IllegalStateException("Retragerea pentru comanda #" + order.getId()
                    + " a fost deja înregistrată la " + ShopTime.format(order.getWithdrawalRequestedAt()) + ".");
        }
        if (Set.of("Anulată", "Returnată").contains(order.getStatus())) {
            throw new IllegalStateException("Comanda #" + order.getId() + " este deja "
                    + order.getStatus().toLowerCase(Locale.ROOT) + ".");
        }

        order.requestWithdrawal(request.name().trim(),
                request.details() == null ? "" : request.details().trim());
        Order saved = orderRepository.save(order);
        afterCommit(() -> {
            emailService.sendWithdrawalReceipt(saved);
            emailService.sendWithdrawalNotification(saved);
        });
        return Optional.of(new WithdrawalResponseDTO(
                saved.getId(), saved.getPurchasedItems(), utcString(saved.getWithdrawalRequestedAt())));
    }

    @Transactional
    public Order updateStatus(Long id, String status, boolean restock) {
        if (!VALID_STATUSES.contains(status)) {
            throw new IllegalArgumentException(
                    "Status invalid. Valorile acceptate: " + VALID_STATUSES);
        }

        Order order = orderRepository.findLockedById(id)
                .orElseThrow(() ->
                        new java.util.NoSuchElementException("Comanda nu a fost găsită."));

        if (order.getStatus().equals(status)) return order;

        if (!STATUS_TRANSITIONS.getOrDefault(order.getStatus(), Set.of()).contains(status)) {
            throw new IllegalStateException(
                    "Tranziția de la \"" + order.getStatus() + "\" la \"" + status
                            + "\" nu este permisă. Reîncarcă lista pentru statusul actual.");
        }

        // La retur, adminul decide dacă plantele mai pot fi vândute.
        if (status.equals("Anulată") || (status.equals("Returnată") && restock)) restoreStock(order);

        order.setStatus(status);
        Order saved = orderRepository.save(order);
        afterCommit(() -> emailService.sendOrderStatus(saved, false));
        return saved;
    }

    // Recitește comanda sub lacăt: între timp adminul o poate fi marcat ca plătită.
    @Transactional
    public void cancelIfOverdue(Long id) {
        Order order = orderRepository.findLockedById(id).orElse(null);
        if (order == null || !"Neplătită".equals(order.getStatus())
                || order.getPaymentDueAt() == null
                || order.getPaymentDueAt().isAfter(LocalDateTime.now(ZoneOffset.UTC))) return;

        restoreStock(order);
        order.setStatus("Anulată");
        Order saved = orderRepository.save(order);
        afterCommit(() -> emailService.sendOrderStatus(saved, true));
    }

    private void restoreStock(Order order) {
        if (order.getQuantities().isEmpty())
            throw new IllegalStateException(
                    "Comandă veche fără cantități salvate. Anularea necesită verificarea manuală a stocului.");

        for (var entry : new TreeMap<>(order.getQuantities()).entrySet()) {
            if (cactusRepository.restoreStock(entry.getKey(), entry.getValue()) != 1)
                throw new IllegalStateException(
                        "Un produs din comandă a fost șters, deci stocul nu poate reveni automat.");
        }
    }

    public List<Order> getAllOrders() {
        return orderRepository.findAll(Sort.by(Sort.Direction.DESC, "id"));
    }

    public List<OrderStatusResponseDTO> getOrdersForCustomer(String authenticatedEmail) {
        Customer customer = requireCustomer(authenticatedEmail);
        List<Order> orders =
                orderRepository.findByCustomer_IdOrderByIdDesc(customer.getId());

        return orders.stream().map(this::toStatusResponse).collect(Collectors.toList());
    }

    private Customer requireCustomer(String email) {
        return customerRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("Cont inexistent."));
    }
}