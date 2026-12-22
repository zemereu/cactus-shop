package com.cactusshop.backend.controller;

import com.cactusshop.backend.dto.OrderRequestDTO;
import com.cactusshop.backend.dto.OrderStatusResponseDTO;
import com.cactusshop.backend.dto.OrderStatusUpdateDTO;
import com.cactusshop.backend.dto.WithdrawalRequestDTO;
import com.cactusshop.backend.model.Order;
import com.cactusshop.backend.security.ClientIpResolver;
import com.cactusshop.backend.security.LoginRateLimiter;
import com.cactusshop.backend.service.OrderService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    @Autowired
    private OrderService orderService;

    @Autowired
    private LoginRateLimiter rateLimiter;

    @Autowired
    private ClientIpResolver clientIpResolver;

    @GetMapping("/my")
    public ResponseEntity<?> getMyOrders(Authentication authentication) {
        if (authentication == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Trebuie sa fii logat.");
        }
        String email = authentication.getName();
        List<OrderStatusResponseDTO> orders = orderService.getOrdersForCustomer(email);
        return ResponseEntity.ok(orders);
    }

    @PostMapping
    public ResponseEntity<?> placeOrder(@Valid @RequestBody OrderRequestDTO request, Authentication authentication,
                                        @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                                        HttpServletRequest httpRequest) {
        // Comanda scade stocul și trimite email, deci nu poate rămâne nelimitată.
        String email = request.email().trim().toLowerCase(java.util.Locale.ROOT);
        if (!rateLimiter.tryAcquire("order-ip", clientIpResolver.resolve(httpRequest), 10)
                || !rateLimiter.tryAcquire("order-email", email, 10)) {
            return ResponseEntity.status(429).header("Retry-After", "900")
                    .body(Map.of("error", "Prea multe comenzi într-un timp scurt. Reîncearcă peste 15 minute."));
        }

        try {
            // /api/orders e permitAll (comenzi guest permise), deci Spring Security
            // populează Authentication cu un token ANONIM pentru cei nelogați —
            // nu rămâne null. Verificăm explicit rolul CUSTOMER, altfel am fi
            // folosit "anonymousUser" ca email pentru toate comenzile guest.
            String authenticatedEmail = null;
            if (authentication != null && authentication.isAuthenticated()
                    && authentication.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_CUSTOMER"))) {
                authenticatedEmail = authentication.getName();
            }
            Order saved = orderService.placeOrder(request, authenticatedEmail, idempotencyKey);
            return ResponseEntity.ok(saved);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        }
    }

    @GetMapping("/lookup")
    public ResponseEntity<?> lookupOrder(
            @RequestParam String orderToken,
            @RequestParam String email) {

        OrderStatusResponseDTO result = orderService.lookupOrder(orderToken, email);
        if (result == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body("Nu am găsit nicio comandă cu aceste date.");
        }
        return ResponseEntity.ok(result);
    }

    // Checkout-ul întreabă aici dacă o cerere cu răspuns pierdut a creat totuși comanda.
    // Cheia e un UUID aleator, cunoscut doar de browserul care a trimis comanda.
    @GetMapping("/attempt/{key}")
    public ResponseEntity<OrderStatusResponseDTO> findAttempt(@PathVariable UUID key) {
        return orderService.findByAttempt(key)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/withdrawal")
    public ResponseEntity<?> requestWithdrawal(@Valid @RequestBody WithdrawalRequestDTO request,
                                               HttpServletRequest httpRequest) {
        if (!rateLimiter.tryAcquire("withdrawal-ip", clientIpResolver.resolve(httpRequest), 10)) {
            return ResponseEntity.status(429).header("Retry-After", "900")
                    .body(Map.of("error", "Prea multe încercări. Reîncearcă peste 15 minute."));
        }

        var result = orderService.requestWithdrawal(request);
        if (result.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body("Nu am găsit comanda. Verifică numărul comenzii și emailul folosit la plasare.");
        }
        return ResponseEntity.ok(result.get());
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<?> updateStatus(@PathVariable Long id,
                                          @Valid @RequestBody OrderStatusUpdateDTO request) {
        try {
            Order saved = orderService.updateStatus(
                    id, request.status(), Boolean.TRUE.equals(request.restock()));
            return ResponseEntity.ok(saved);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        }
    }

    @GetMapping
    public List<Order> getAllOrders() {
        return orderService.getAllOrders();
    }
}