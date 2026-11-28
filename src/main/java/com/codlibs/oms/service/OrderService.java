package com.codlibs.oms.service;

import com.codlibs.oms.model.Order;
import com.codlibs.oms.model.OrderItem;
import com.codlibs.oms.model.OrderProcessing;
import com.codlibs.oms.model.OrderStage;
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
    public void upsert(com.codlibs.oms.dto.Order orderDto, Instant revision) {
        var existingOrderOptional = orderRepository.findByOrderId(orderDto.getOrderId());
        if (existingOrderOptional.filter(existingOrder -> existingOrder.isNewerThan(revision)).isPresent()) {
            log.info("Skipping stale row for order {}: revision {} is older than saved {}",
                    orderDto.getOrderId(), revision, existingOrderOptional.get().getRevision());
            return;
        }
        var orderItem = OrderItem.from(orderDto);
        var orderToBeSaved = existingOrderOptional
                .map(existingOrder -> existingOrder.addOrderItem(orderItem).moveTo(OrderStage.RECEIVED))
                .orElseGet(() -> Order.from(orderDto, orderItem).withOrderProcessing(OrderProcessing.initial()));
        orderToBeSaved.setRevision(revision);
        orderRepository.save(orderToBeSaved);
    }

    public Optional<Order> getOrder(String orderId) {
        return orderRepository.findByOrderId(orderId);
    }
}
