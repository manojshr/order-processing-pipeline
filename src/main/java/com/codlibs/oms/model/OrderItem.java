package com.codlibs.oms.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity(name = "order_items")
@Table(name = "order_items", schema = "oms", uniqueConstraints = @UniqueConstraint(columnNames = {"order_id", "product_id"}))
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private String id;

    @Column(name = "product_id")
    private String productId;

    @Column(name = "product_name")
    private String productName;

    @Column(name = "product_quantity")
    private Integer productQuantity;

    @Column(name = "product_unit_price")
    private BigDecimal productUnitPrice;

    @Column(name = "gst_rate")
    private BigDecimal gstRate;

    @Column(name = "product_category")
    private String productCategory;

    @Column(name = "product_weight_grams")
    private String productWeightGrams;

    @Column(name = "product_warehouse_region")
    private String productWarehouseRegion;

    @Column(name = "product_hsn_code")
    private String productHsnCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", referencedColumnName = "order_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_order_and_order_items"))
    private Order order;

    public void updateFrom(OrderItem source) {
        this.productName = source.getProductName();
        this.productQuantity = source.getProductQuantity();
        this.productUnitPrice = source.getProductUnitPrice();
        this.productCategory = source.getProductCategory();
        this.productWeightGrams = source.getProductWeightGrams();
        this.productWarehouseRegion = source.getProductWarehouseRegion();
        this.productHsnCode = source.getProductHsnCode();
    }

    public static OrderItem from(com.codlibs.oms.dto.Order orderDto) {
        return OrderItem.builder()
                .productId(orderDto.getProductId())
                .productName(orderDto.getProductName())
                .productQuantity(orderDto.getProductQuantity())
                .productUnitPrice(orderDto.getProductUnitPrice())
                .productCategory(orderDto.getProductCategory())
                .productWeightGrams(orderDto.getProductWeightGrams())
                .productWarehouseRegion(orderDto.getProductWarehouseRegion())
                .productHsnCode(orderDto.getProductHsnCode())
                .build();
    }
}
