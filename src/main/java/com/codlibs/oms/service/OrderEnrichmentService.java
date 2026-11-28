package com.codlibs.oms.service;

import com.codlibs.oms.pricing.PriceCalculator;
import org.springframework.transaction.annotation.Transactional;

public class OrderEnrichmentService {

    private final OrderService orderService;

    private final PriceCalculator priceCalculator;

    public OrderEnrichmentService(OrderService orderService, PriceCalculator priceCalculator) {
        this.orderService = orderService;
        this.priceCalculator = priceCalculator;
    }

    @Transactional
    public void enrich(String orderId) {
        var order = orderService.getOrder(orderId)
                .orElseThrow(() -> new IllegalStateException("Order not found: " + orderId));
        order.enrich(priceCalculator.price(order.getStateCode(), order.priceLines()));
    }
}
