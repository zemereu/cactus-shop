package com.cactusshop.backend.service;

import com.cactusshop.backend.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.TimeUnit;

// Anulează comenzile neplătite la termen și pune stocul înapoi.
@Component
public class UnpaidOrderJob {

    private static final Logger log = LoggerFactory.getLogger(UnpaidOrderJob.class);

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderService orderService;

    @Scheduled(initialDelay = 1, fixedDelay = 15, timeUnit = TimeUnit.MINUTES)
    public void cancelOverdueOrders() {
        for (Long id : orderRepository.findOverdueIds(LocalDateTime.now(ZoneOffset.UTC))) {
            try {
                orderService.cancelIfOverdue(id);
            } catch (RuntimeException ex) {
                // O comandă cu probleme nu trebuie să le blocheze pe celelalte.
                log.warn("Unpaid order {} could not be cancelled: {}", id, ex.getMessage());
            }
        }
    }
}
