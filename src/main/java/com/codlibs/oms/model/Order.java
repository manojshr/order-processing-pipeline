package com.codlibs.oms.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

@Table(name = "orders", schema = "oms")
@Entity(name = "orders")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private String id;

    @Column(name = "order_id", unique = true)
    private String orderId;

    @Column(name = "customer_id")
    private String customerId;

    @Column(name = "order_date")
    private String orderDate;

    @Column(name = "payment_method")
    private String paymentMethod;

    @Column(name = "billing_address")
    private String billingAddress;

    @Column(name = "shipping_address")
    private String shippingAddress;

    @Column(name = "state_code")
    private String stateCode;

    @Column(name = "customer_email")
    private String customerEmail;

    @Column(name = "customer_phone")
    private String customerPhone;

    @Column(name = "special_instructions")
    private String specialInstructions;

    @Column(name = "order_coupon_code")
    private String orderCouponCode;

    @Column(name = "gift_message")
    private String giftMessage;

    @Version
    @Column(name = "version")
    private Long version;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "revision")
    private Instant revision;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> orderItems = new ArrayList<>();

    @OneToOne(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private OrderProcessing orderProcessing;

    public static Order from(com.codlibs.oms.dto.Order orderDto, OrderItem orderItem) {
        var order = Order.builder()
                .orderId(orderDto.getOrderId())
                .customerId(orderDto.getCustomerId())
                .orderDate(orderDto.getOrderDate())
                .paymentMethod(orderDto.getPaymentMethod())
                .billingAddress(orderDto.getBillingAddress())
                .shippingAddress(orderDto.getShippingAddress())
                .stateCode(orderDto.getStateCode())
                .customerEmail(orderDto.getCustomerEmail())
                .customerPhone(orderDto.getCustomerPhone())
                .specialInstructions(orderDto.getSpecialInstructions())
                .orderCouponCode(orderDto.getOrderCouponCode())
                .giftMessage(orderDto.getGiftMessage())
                .build();
        order.addOrderItem(orderItem);
        return order;
    }

    public Order addOrderItem(OrderItem incomingOrderItem) {
        var orderItemsList = Optional.ofNullable(this.orderItems).orElseGet(ArrayList::new);
        orderItemsList.stream()
                .filter(item -> Objects.equals(item.getProductId(), incomingOrderItem.getProductId()))
                .findFirst()
                .ifPresentOrElse(
                        existingItem -> existingItem.updateFrom(incomingOrderItem),
                        () -> {
                            incomingOrderItem.setOrder(this);
                            orderItemsList.add(incomingOrderItem);
                        });
        this.setOrderItems(orderItemsList);
        this.setUpdatedAt(LocalDateTime.now());
        return this;
    }

    public Order moveTo(OrderStage next) {
        orderProcessing.moveTo(next);
        this.setUpdatedAt(LocalDateTime.now());
        return this;
    }

    public Order reject(String reason) {
        moveTo(OrderStage.REJECTED);
        orderProcessing.setRejectionReason(reason);
        return this;
    }

    public Order enrich() {
        var itemsSubtotal = orderItems.stream()
                .map(item -> BigDecimal.valueOf(item.getProductUnitPrice())
                        .multiply(BigDecimal.valueOf(item.getProductQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        moveTo(OrderStage.ENRICHED);
        orderProcessing.setItemsSubtotal(itemsSubtotal);
        orderProcessing.setTotalAmount(itemsSubtotal);
        return this;
    }

    public boolean isNewerThan(Instant incomingRevision) {
        return revision != null && revision.isAfter(incomingRevision);
    }

    public Order withOrderProcessing(OrderProcessing orderProcessing) {
        orderProcessing.setOrder(this);
        this.setOrderProcessing(orderProcessing);
        return this;
    }
}
