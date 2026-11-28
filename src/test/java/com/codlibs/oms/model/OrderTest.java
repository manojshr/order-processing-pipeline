package com.codlibs.oms.model;

import com.codlibs.oms.pricing.PriceCalculator;
import com.codlibs.oms.pricing.PricingProperties;
import com.codlibs.oms.pricing.TaxType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderTest {

    private static final PriceCalculator CALCULATOR = new PriceCalculator(new PricingProperties(
            "KA",
            new PricingProperties.Shipping(new BigDecimal("40.00"), new BigDecimal("80.00")),
            Map.of("books", BigDecimal.ZERO, "electronics", new BigDecimal("18"))));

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
    void enrichStoresPriceAndSnapshotsRatePerItem() {
        var order = receivedOrder()
                .addOrderItem(pricedItem("product-1", 2, "100.25", "Electronics"))
                .addOrderItem(pricedItem("product-2", 1, "50.00", "Books"))
                .moveTo(OrderStage.VALIDATED);

        order.enrich(CALCULATOR.price(order.getStateCode(), order.priceLines()));

        var processing = order.getOrderProcessing();
        assertThat(processing.getOrderStage()).isEqualTo(OrderStage.ENRICHED);
        assertThat(processing.getItemsSubtotal()).isEqualByComparingTo("250.50");
        assertThat(processing.getTaxType()).isEqualTo(TaxType.INTER_STATE);
        assertThat(processing.getIgst()).isEqualByComparingTo("36.09");
        assertThat(processing.getTotalAmount()).isEqualByComparingTo("366.59");
        assertThat(order.getOrderItems())
                .extracting(OrderItem::getGstRate)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("18"), BigDecimal.ZERO);
    }

    @Test
    void enrichIsRefusedBeforeValidation() {
        var order = receivedOrder().addOrderItem(pricedItem("product-1", 1, "10.00", "Books"));
        var price = CALCULATOR.price(order.getStateCode(), order.priceLines());

        assertThatThrownBy(() -> order.enrich(price))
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
        return Order.builder().orderId("order-1").stateCode("MH").build().withOrderProcessing(OrderProcessing.initial());
    }

    private static OrderItem pricedItem(String productId, int quantity, String unitPrice, String category) {
        return OrderItem.builder()
                .productId(productId)
                .productQuantity(quantity)
                .productUnitPrice(new BigDecimal(unitPrice))
                .productCategory(category)
                .build();
    }

    private static OrderItem item(String productId, int quantity) {
        return OrderItem.builder()
                .productId(productId)
                .productQuantity(quantity)
                .build();
    }
}
