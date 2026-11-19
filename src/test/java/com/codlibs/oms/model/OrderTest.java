package com.codlibs.oms.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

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

    private static OrderItem item(String productId, int quantity) {
        return OrderItem.builder()
                .productId(productId)
                .productQuantity(quantity)
                .build();
    }
}
