package com.codlibs.oms.service;

import org.springframework.transaction.annotation.Transactional;

public class OrderEnrichmentService {

    private final OrderService orderService;

    public OrderEnrichmentService(OrderService orderService) {
        this.orderService = orderService;
    }

    @Transactional
    public void enrich(String orderId) {
        orderService.getOrder(orderId)
                .orElseThrow(() -> new IllegalStateException("Order not found: " + orderId))
                .enrich();
    }
}
