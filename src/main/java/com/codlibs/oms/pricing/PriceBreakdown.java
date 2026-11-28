package com.codlibs.oms.pricing;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Map;

public record PriceBreakdown(BigDecimal subtotal,
                             TaxType taxType,
                             BigDecimal cgst,
                             BigDecimal sgst,
                             BigDecimal igst,
                             BigDecimal shipping,
                             Map<String, BigDecimal> appliedRates) {

    public BigDecimal rateFor(String category) {
        return appliedRates.get(category.toLowerCase(Locale.ROOT));
    }

    public BigDecimal tax() {
        return cgst.add(sgst).add(igst);
    }

    public BigDecimal total() {
        return subtotal.add(tax()).add(shipping);
    }
}
