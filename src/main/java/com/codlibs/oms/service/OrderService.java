package com.codlibs.oms.service;

import com.codlibs.oms.dto.OrderSnapshot;
import com.codlibs.oms.model.Order;
import com.codlibs.oms.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;

    public OrderService(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @Transactional
    public UpsertOutcome upsert(OrderSnapshot snapshot, Instant revision) {
        var existingOrderOptional = orderRepository.findByOrderId(snapshot.orderId());
        if (existingOrderOptional.filter(existingOrder -> existingOrder.isNewerThan(revision)).isPresent()) {
            log.info("Skipping stale snapshot for order {}: revision {} is older than saved {}",
                    snapshot.orderId(), revision, existingOrderOptional.get().getRevision());
            return UpsertOutcome.SKIPPED_STALE;
        }
        var order = existingOrderOptional
                .map(existingOrder -> existingOrder.replaceWith(snapshot))
                .orElseGet(() -> Order.from(snapshot));
        order.setRevision(revision);
        var disagreements = snapshot.disagreements();
        if (!disagreements.isEmpty()) {
            order.reject("Rows disagree on " + disagreements);
            orderRepository.save(order);
            return UpsertOutcome.REJECTED;
        }
        orderRepository.save(order);
        return UpsertOutcome.APPLIED;
    }

    public Optional<Order> getOrder(String orderId) {
        return orderRepository.findByOrderId(orderId);
    }
}
