package com.codlibs.oms.service;

import com.codlibs.oms.model.Order;
import com.codlibs.oms.model.OrderItem;
import com.codlibs.oms.model.OrderProcessing;
import com.codlibs.oms.model.OrderStage;
import com.codlibs.oms.pricing.PricingProperties;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OrderValidationServiceTest {

    private final OrderService orderService = mock(OrderService.class);

    private final OrderValidationService validationService = new OrderValidationService(orderService, new PricingProperties(
            "KA",
            new PricingProperties.Shipping(new BigDecimal("40.00"), new BigDecimal("80.00")),
            Map.of("electronics", new BigDecimal("18"))));

    @Test
    void validOrderPasses() {

        var order = validOrder();
        givenOrder(order);

        var result = validationService.validate("order-1");

        assertThat(result.isValid()).isTrue();
        assertThat(order.getOrderProcessing().getOrderStage()).isEqualTo(OrderStage.VALIDATED);
    }

    @Test
    void missingOrderFails() {
        when(orderService.getOrder("order-1")).thenReturn(Optional.empty());

        var result = validationService.validate("order-1");

        assertThat(result.isValid()).isFalse();
        assertThat(result.errors()).isEqualTo("Order not found");
    }

    @Test
    void orderWithoutItemsFails() {
        var order = validOrder();
        order.getOrderItems().clear();
        givenOrder(order);

        assertThat(validationService.validate("order-1").errors()).isEqualTo("Order has no items");
    }

    @Test
    void orderWithBlankAddressFails() {
        var order = validOrder();
        order.setShippingAddress(" ");
        givenOrder(order);

        assertThat(validationService.validate("order-1").errors())
                .isEqualTo("Order Shipping or Billing address is blank");
    }

    @Test
    void orderWithBlankContactFails() {
        var order = validOrder();
        order.setCustomerPhone(null);
        givenOrder(order);

        assertThat(validationService.validate("order-1").errors())
                .isEqualTo("Order Customer Email or Phone is blank");
    }

    @Test
    void itemWithoutPriceFails() {
        var order = validOrder();
        order.getOrderItems().getFirst().setProductUnitPrice(null);
        givenOrder(order);

        assertThat(validationService.validate("order-1").errors())
                .isEqualTo("Order item price or quantity is missing");
    }

    @Test
    void itemWithUnknownCategoryFails() {
        var order = validOrder();
        order.getOrderItems().getFirst().setProductCategory("Toys");
        givenOrder(order);

        assertThat(validationService.validate("order-1").errors()).isEqualTo("No GST rate for category Toys");
        assertThat(order.getOrderProcessing().getOrderStage()).isEqualTo(OrderStage.REJECTED);
    }

    @Test
    void failedOrderIsRejectedWithReason() {
        var order = validOrder();
        order.setCustomerEmail(null);
        givenOrder(order);

        validationService.validate("order-1");

        assertThat(order.getOrderProcessing().getOrderStage()).isEqualTo(OrderStage.REJECTED);
        assertThat(order.getOrderProcessing().getRejectionReason())
                .isEqualTo("Order Customer Email or Phone is blank");
    }

    private void givenOrder(Order order) {
        when(orderService.getOrder("order-1")).thenReturn(Optional.of(order));
    }

    private static Order validOrder() {
        var order = Order.builder()
                .orderId("order-1")
                .shippingAddress("1 Ship St")
                .billingAddress("1 Bill St")
                .customerEmail("customer@example.com")
                .customerPhone("555-0100")
                .build()
                .withOrderProcessing(OrderProcessing.initial());
        return order.addOrderItem(OrderItem.builder().productId("product-1").productQuantity(1).productUnitPrice(BigDecimal.TEN).productCategory("Electronics").build());
    }
}
