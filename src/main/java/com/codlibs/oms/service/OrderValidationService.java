package com.codlibs.oms.service;

import com.codlibs.oms.dto.ValidationResults.ValidationResult;
import com.codlibs.oms.model.Order;
import com.codlibs.oms.model.OrderItem;
import com.codlibs.oms.model.OrderStage;
import com.codlibs.oms.pricing.PricingProperties;
import org.springframework.transaction.annotation.Transactional;

import static org.apache.commons.lang3.StringUtils.isBlank;

public class OrderValidationService {
    private final OrderService orderService;

    private final PricingProperties pricing;

    public OrderValidationService(OrderService orderService, PricingProperties pricing) {
        this.orderService = orderService;
        this.pricing = pricing;
    }

    @Transactional
    public ValidationResult validate(String orderId) {
        return orderService.getOrder(orderId)
                .map(order -> record(order, check(order)))
                .orElseGet(() -> ValidationResult.failed(orderId, "Order not found"));
    }

    private ValidationResult check(Order order) {
        var orderId = order.getOrderId();
        if (order.getOrderItems().isEmpty()) {
            return ValidationResult.failed(orderId, "Order has no items");
        }
        if (order.getOrderItems().stream()
                .anyMatch(item -> item.getProductUnitPrice() == null || item.getProductQuantity() == null)) {
            return ValidationResult.failed(orderId, "Order item price or quantity is missing");
        }
        var unpricedCategory = order.getOrderItems().stream()
                .map(OrderItem::getProductCategory)
                .filter(category -> pricing.gstRateFor(category).isEmpty())
                .findFirst();
        if (unpricedCategory.isPresent()) {
            return ValidationResult.failed(orderId, "No GST rate for category " + unpricedCategory.get());
        }
        if (isBlank(order.getShippingAddress()) || isBlank(order.getBillingAddress())) {
            return ValidationResult.failed(orderId, "Order Shipping or Billing address is blank");
        }
        if (isBlank(order.getCustomerEmail()) || isBlank(order.getCustomerPhone())) {
            return ValidationResult.failed(orderId, "Order Customer Email or Phone is blank");
        }
        return ValidationResult.success(orderId);
    }

    private ValidationResult record(Order order, ValidationResult result) {
        if (result.isValid()) {
            order.moveTo(OrderStage.VALIDATED);
        } else {
            order.reject(result.errors());
        }
        return result;
    }
}
