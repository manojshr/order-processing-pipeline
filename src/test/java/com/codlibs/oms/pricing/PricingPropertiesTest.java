package com.codlibs.oms.pricing;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PricingPropertiesTest {

    private final Map<String, String> config = new HashMap<>(Map.of(
            "oms.pricing.warehouse-state", "KA",
            "oms.pricing.shipping.same-state", "40.00",
            "oms.pricing.shipping.other-state", "80.00",
            "oms.pricing.gst-rates.books", "0",
            "oms.pricing.gst-rates.electronics", "18"
    ));

    @Test
    void bindsRatesAndLooksUpCategoryIgnoringCase() {
        var pricing = bind();

        assertThat(pricing.warehouseState()).isEqualTo("KA");
        assertThat(pricing.gstRateFor("Electronics")).hasValueSatisfying(rate -> assertThat(rate).isEqualByComparingTo("18"));
        assertThat(pricing.gstRateFor("Toys")).isEmpty();
    }

    @Test
    void missingWarehouseStopsTheApp() {
        config.remove("oms.pricing.warehouse-state");

        assertThatThrownBy(this::bind).hasRootCauseMessage("oms.pricing.warehouse-state is missing");
    }

    private PricingProperties bind() {
        return new Binder(new MapConfigurationPropertySource(config))
                .bind("oms.pricing", PricingProperties.class)
                .get();
    }
}
