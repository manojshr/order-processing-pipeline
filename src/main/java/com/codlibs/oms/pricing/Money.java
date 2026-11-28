package com.codlibs.oms.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;

final class Money {

    static final BigDecimal ZERO = of(BigDecimal.ZERO);

    private Money() {
    }

    static BigDecimal of(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }
}
