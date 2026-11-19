package com.codlibs.oms.service;

import com.codlibs.oms.dto.ValidationResults;
import org.springframework.transaction.annotation.Transactional;

import static org.apache.commons.lang3.StringUtils.isBlank;

public class OrderValidationService {
    private final OrderService orderService;

    public OrderValidationService(OrderService orderService) {
        this.orderService = orderService;
    }

    @Transactional(readOnly = true)
    public ValidationResults.ValidationResult validate(String orderId) {
        var orderOptional = orderService.getOrder(orderId);
        if (orderOptional.isEmpty()) {
            return ValidationResults.ValidationResult.failed(orderId, "Order not found");
        }
        var order = orderOptional.get();
        if (order.getOrderItems().isEmpty()) {
            return ValidationResults.ValidationResult.failed(orderId, "Order has no items");
        }
        if (isBlank(order.getShippingAddress()) || isBlank(order.getBillingAddress())) {
            return ValidationResults.ValidationResult.failed(orderId, "Order Shipping or Billing address is blank");
        }
        if (isBlank(order.getCustomerEmail()) || isBlank(order.getCustomerPhone())) {
            return ValidationResults.ValidationResult.failed(orderId, "Order Customer Email or Phone is blank");
        }
        return ValidationResults.ValidationResult.success(orderId);
    }
}
