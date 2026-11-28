package com.codlibs.oms.dto;

import com.opencsv.bean.CsvBindByName;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
public class Order {
    @CsvBindByName(column = "order_id")
    private String orderId;

    @CsvBindByName(column = "customer_id")
    private String customerId;

    @CsvBindByName(column = "order_date")
    private String orderDate;

    @CsvBindByName(column = "payment_method")
    private String paymentMethod;

    @CsvBindByName(column = "billing_address")
    private String billingAddress;

    @CsvBindByName(column = "shipping_address")
    private String shippingAddress;

    @CsvBindByName(column = "state_code")
    private String stateCode;

    @CsvBindByName(column = "customer_email")
    private String customerEmail;

    @CsvBindByName(column = "customer_phone")
    private String customerPhone;

    @CsvBindByName(column = "special_instructions")
    private String specialInstructions;

    @CsvBindByName(column = "order_coupon_code")
    private String orderCouponCode;

    @CsvBindByName(column = "gift_message")
    private String giftMessage;

    @CsvBindByName(column = "product_id")
    private String productId;

    @CsvBindByName(column = "product_name")
    private String productName;

    @CsvBindByName(column = "product_quantity")
    private Integer productQuantity;

    @CsvBindByName(column = "product_unit_price")
    private BigDecimal productUnitPrice;

    @CsvBindByName(column = "product_category")
    private String productCategory;

    @CsvBindByName(column = "product_weight_grams")
    private String productWeightGrams;

    @CsvBindByName(column = "product_warehouse_region")
    private String productWarehouseRegion;

    @CsvBindByName(column = "product_hsn_code")
    private String productHsnCode;

    public String state() {
        return getStateCode();
    }
}
