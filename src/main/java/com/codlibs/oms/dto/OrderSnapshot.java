package com.codlibs.oms.dto;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

public record OrderSnapshot(String orderId, List<Order> rows) {

    private static final List<OrderLevelField> ORDER_LEVEL_FIELDS = List.of(
            new OrderLevelField("customer_id", Order::getCustomerId),
            new OrderLevelField("order_date", Order::getOrderDate),
            new OrderLevelField("payment_method", Order::getPaymentMethod),
            new OrderLevelField("billing_address", Order::getBillingAddress),
            new OrderLevelField("shipping_address", Order::getShippingAddress),
            new OrderLevelField("state_code", Order::getStateCode),
            new OrderLevelField("customer_email", Order::getCustomerEmail),
            new OrderLevelField("customer_phone", Order::getCustomerPhone),
            new OrderLevelField("special_instructions", Order::getSpecialInstructions),
            new OrderLevelField("order_coupon_code", Order::getOrderCouponCode),
            new OrderLevelField("gift_message", Order::getGiftMessage));

    public Order header() {
        return rows.getFirst();
    }

    public String stateCode() {
        return header().getStateCode();
    }

    public Map<String, Set<Object>> disagreements() {
        var disagreements = new LinkedHashMap<String, Set<Object>>();
        for (var field : ORDER_LEVEL_FIELDS) {
            var values = rows.stream().map(field.value()).collect(Collectors.toCollection(LinkedHashSet::new));
            if (values.size() > 1) {
                disagreements.put(field.column(), values);
            }
        }
        return disagreements;
    }

    public Set<String> productIds() {
        return rows.stream().map(Order::getProductId).collect(Collectors.toSet());
    }

    private record OrderLevelField(String column, Function<Order, Object> value) {
    }
}
