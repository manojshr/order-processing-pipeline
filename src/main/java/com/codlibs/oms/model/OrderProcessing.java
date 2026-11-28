package com.codlibs.oms.model;

import com.codlibs.oms.pricing.PriceBreakdown;
import com.codlibs.oms.pricing.TaxType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "order_processing", schema = "oms")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class OrderProcessing {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false)
    private String id;

    @Column(name = "currency", length = 20)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "order_stage", length = 50)
    private OrderStage orderStage;

    @Column(name = "rejection_reason")
    private String rejectionReason;

    @Column(name = "validation_status", length = 20)
    private String validationStatus;

    @Column(name = "items_subtotal", precision = 10, scale = 2)
    private BigDecimal itemsSubtotal;

    @Enumerated(EnumType.STRING)
    @Column(name = "tax_type", length = 20)
    private TaxType taxType;

    @Column(name = "cgst", precision = 10, scale = 2)
    private BigDecimal cgst;

    @Column(name = "sgst", precision = 10, scale = 2)
    private BigDecimal sgst;

    @Column(name = "igst", precision = 10, scale = 2)
    private BigDecimal igst;

    @Column(name = "tax_amount", precision = 10, scale = 2)
    private BigDecimal taxAmount;

    @Column(name = "discount_amount", precision = 10, scale = 2)
    private BigDecimal discountAmount;

    @Column(name = "shipping_cost", precision = 10, scale = 2)
    private BigDecimal shippingCost;

    @Column(name = "total_amount", precision = 10, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "coupon_applied", length = 50)
    private String couponApplied;

    @Column(name = "last_updated_at")
    private LocalDateTime lastUpdatedAt;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", referencedColumnName = "order_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_order_and_order_processing"))
    private Order order;

    public static OrderProcessing initial() {
        return OrderProcessing.builder()
                .currency("INR")
                .orderStage(OrderStage.RECEIVED)
                .validationStatus("PENDING")
                .lastUpdatedAt(LocalDateTime.now())
                .build();
    }

    void applyPrice(PriceBreakdown price) {
        this.itemsSubtotal = price.subtotal();
        this.taxType = price.taxType();
        this.cgst = price.cgst();
        this.sgst = price.sgst();
        this.igst = price.igst();
        this.taxAmount = price.tax();
        this.shippingCost = price.shipping();
        this.totalAmount = price.total();
    }

    void moveTo(OrderStage next) {
        if (!orderStage.canMoveTo(next)) {
            throw new IllegalStateException("Order cannot move from " + orderStage + " to " + next);
        }
        this.orderStage = next;
        this.lastUpdatedAt = LocalDateTime.now();
        if (next == OrderStage.RECEIVED) {
            this.rejectionReason = null;
        }
    }
}