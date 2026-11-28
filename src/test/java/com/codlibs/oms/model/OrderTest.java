package com.codlibs.oms.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderTest {

    @Test
    void addOrderItemAddsNewProducts() {
        var order = Order.builder().orderId("order-1").build();

        order.addOrderItem(item("product-1", 1))
                .addOrderItem(item("product-2", 3));

        assertThat(order.getOrderItems())
                .extracting(OrderItem::getProductId)
                .containsExactly("product-1", "product-2");
        assertThat(order.getOrderItems())
                .allSatisfy(orderItem -> assertThat(orderItem.getOrder()).isSameAs(order));
    }

    @Test
    void addOrderItemUpdatesExistingProductInsteadOfDuplicating() {
        var order = Order.builder().orderId("order-1").build();
        var existingItem = item("product-1", 1);
        order.addOrderItem(existingItem);

        order.addOrderItem(item("product-1", 5));

        assertThat(order.getOrderItems()).containsExactly(existingItem);
        assertThat(existingItem.getProductQuantity()).isEqualTo(5);
    }

    @Test
    void enrichComputesSubtotalAndMovesToEnriched() {
        var order = receivedOrder()
                .addOrderItem(pricedItem("product-1", 2, 100.25))
                .addOrderItem(pricedItem("product-2", 1, 50.00))
                .moveTo(OrderStage.VALIDATED);

        order.enrich();

        assertThat(order.getOrderProcessing().getItemsSubtotal()).isEqualByComparingTo("250.50");
        assertThat(order.getOrderProcessing().getOrderStage()).isEqualTo(OrderStage.ENRICHED);
    }

    @Test
    void enrichIsRefusedBeforeValidation() {
        var order = receivedOrder().addOrderItem(pricedItem("product-1", 1, 10.0));

        assertThatThrownBy(order::enrich)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Order cannot move from RECEIVED to ENRICHED");
    }

    @Test
    void newDataClearsRejection() {
        var order = receivedOrder().reject("Order has no items");

        order.moveTo(OrderStage.RECEIVED);

        assertThat(order.getOrderProcessing().getOrderStage()).isEqualTo(OrderStage.RECEIVED);
        assertThat(order.getOrderProcessing().getRejectionReason()).isNull();
    }

    private static Order receivedOrder() {
        return Order.builder().orderId("order-1").build().withOrderProcessing(OrderProcessing.initial());
    }

    private static OrderItem pricedItem(String productId, int quantity, double unitPrice) {
        return OrderItem.builder()
                .productId(productId)
                .productQuantity(quantity)
                .productUnitPrice(unitPrice)
                .build();
    }

    private static OrderItem item(String productId, int quantity) {
        return OrderItem.builder()
                .productId(productId)
                .productQuantity(quantity)
                .build();
    }
}
