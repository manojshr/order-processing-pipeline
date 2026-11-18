package com.codlibs.oms.service;

import com.codlibs.oms.model.Order;
import com.codlibs.oms.model.OrderItem;
import com.codlibs.oms.model.OrderProcessing;
import com.codlibs.oms.repository.OrderRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

public class OrderService {

    private final OrderRepository orderRepository;

    public OrderService(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @Transactional
    public void upsert(com.codlibs.oms.dto.Order orderDto) {
        var existingOrderOptional = orderRepository.findByOrderId(orderDto.getOrderId());
        var orderItem = OrderItem.from(orderDto);
        var orderProcessing = OrderProcessing.initial();
        var orderToBeSaved = existingOrderOptional
                .map(existingOrder -> existingOrder.addOrderItem(orderItem)
                        .withOrderProcessing(orderProcessing))
                .orElseGet(() -> Order.from(orderDto, orderItem).withOrderProcessing(orderProcessing));
        orderRepository.save(orderToBeSaved);
    }

    public Optional<Order> getOrder(String orderId) {
        return orderRepository.findByOrderId(orderId);
    }
}
