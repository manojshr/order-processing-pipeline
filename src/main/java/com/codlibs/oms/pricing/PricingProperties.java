package com.codlibs.oms.pricing;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static org.apache.commons.lang3.StringUtils.isBlank;

@ConfigurationProperties("oms.pricing")
public record PricingProperties(String warehouseState, Shipping shipping, Map<String, BigDecimal> gstRates) {

    public PricingProperties {
        if (isBlank(warehouseState)) {
            throw new IllegalArgumentException("oms.pricing.warehouse-state is missing");
        }
        if (shipping == null || shipping.sameState() == null || shipping.otherState() == null) {
            throw new IllegalArgumentException("oms.pricing.shipping.same-state and other-state are required");
        }
        if (gstRates == null || gstRates.isEmpty()) {
            throw new IllegalArgumentException("oms.pricing.gst-rates is missing");
        }
        gstRates = gstRates.entrySet().stream()
                .collect(Collectors.toUnmodifiableMap(rate -> rate.getKey().toLowerCase(Locale.ROOT), Map.Entry::getValue));
    }

    public Optional<BigDecimal> gstRateFor(String category) {
        return Optional.ofNullable(category)
                .map(name -> gstRates.get(name.toLowerCase(Locale.ROOT)));
    }

    public record Shipping(BigDecimal sameState, BigDecimal otherState) {
    }
}
