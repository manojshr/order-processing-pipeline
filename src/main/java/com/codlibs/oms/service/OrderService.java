package com.codlibs.oms.service;

import com.codlibs.oms.dto.ValidationResults.ValidationResult;
import com.codlibs.oms.model.Order;
import com.codlibs.oms.model.OrderItem;
import com.codlibs.oms.model.OrderProcessing;
import com.codlibs.oms.repository.OrderRepository;
import org.springframework.transaction.annotation.Transactional;

import static org.apache.commons.lang3.StringUtils.isBlank;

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

    public ValidationResult validateOrder(String orderId) {
        var orderOptional = orderRepository.findById(orderId);
        if (orderOptional.isEmpty()) {
            return new ValidationResult(orderId, false, "Order not found");
        }
        var order = orderOptional.get();
        if (order.getOrderItems().isEmpty()) {
            return new ValidationResult(orderId, false, "Order has no items");
        }
        if (isBlank(order.getShippingAddress()) || isBlank(order.getBillingAddress())) {
            return new ValidationResult(orderId, false, "Order Shipping or Billing address is blank");
        }
        if (isBlank(order.getCustomerEmail()) || isBlank(order.getCustomerPhone())) {
            return new ValidationResult(orderId, false, "Order Customer Email or Phone is blank");
        }
        return new ValidationResult(orderId);
    }
}
