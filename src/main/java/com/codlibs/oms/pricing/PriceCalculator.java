package com.codlibs.oms.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

public class PriceCalculator {

    private static final BigDecimal TWO = BigDecimal.valueOf(2);

    private final PricingProperties pricing;

    public PriceCalculator(PricingProperties pricing) {
        this.pricing = pricing;
    }

    public PriceBreakdown price(String shippingState, List<PriceLine> lines) {
        var rates = lines.stream()
                .map(PriceLine::category)
                .collect(Collectors.toMap(category -> category.toLowerCase(Locale.ROOT), this::rateFor, (first, same) -> first));
        var subtotal = lines.stream().map(PriceLine::amount).reduce(Money.ZERO, BigDecimal::add);
        var tax = lines.stream().map(line -> taxOf(line, rates)).reduce(Money.ZERO, BigDecimal::add);

        if (pricing.warehouseState().equalsIgnoreCase(shippingState)) {
            var cgst = tax.divide(TWO, 2, RoundingMode.HALF_UP);
            var sgst = tax.subtract(cgst);
            return new PriceBreakdown(subtotal, TaxType.INTRA_STATE, cgst, sgst, Money.ZERO, pricing.shipping().sameState(), rates);
        }
        return new PriceBreakdown(subtotal, TaxType.INTER_STATE, Money.ZERO, Money.ZERO, tax, pricing.shipping().otherState(), rates);
    }

    private BigDecimal rateFor(String category) {
        return pricing.gstRateFor(category)
                .orElseThrow(() -> new IllegalArgumentException("No GST rate for category " + category));
    }

    private static BigDecimal taxOf(PriceLine line, Map<String, BigDecimal> rates) {
        var ratePercent = rates.get(line.category().toLowerCase(Locale.ROOT));
        return Money.of(line.amount().multiply(ratePercent).movePointLeft(2));
    }
}
