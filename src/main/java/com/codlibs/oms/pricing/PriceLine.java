package com.codlibs.oms.pricing;

import java.math.BigDecimal;

public record PriceLine(String category, BigDecimal unitPrice, int quantity) {

    BigDecimal amount() {
        return Money.of(unitPrice.multiply(BigDecimal.valueOf(quantity)));
    }
}
