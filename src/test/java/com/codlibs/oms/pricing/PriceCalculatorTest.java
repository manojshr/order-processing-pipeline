package com.codlibs.oms.pricing;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PriceCalculatorTest {

    private final PriceCalculator calculator = new PriceCalculator(new PricingProperties(
            "KA",
            new PricingProperties.Shipping(new BigDecimal("40.00"), new BigDecimal("80.00")),
            Map.of("books", BigDecimal.ZERO,
                    "clothing", new BigDecimal("5"),
                    "electronics", new BigDecimal("18"))));

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            // story,                          state, category,    price,   qty, cgst,  sgst,  igst,   shipping, total
            "same state splits CGST + SGST,     KA,    Electronics, 1000.00, 1,   90.00, 90.00, 0.00,   40.00,    1220.00",
            "other state pays IGST,             MH,    Electronics, 1000.00, 1,   0.00,  0.00,  180.00, 80.00,    1260.00",
            "books carry no tax,                MH,    Books,       500.00,  1,   0.00,  0.00,  0.00,   80.00,    580.00",
            "odd paisa is not lost in split,    KA,    Clothing,    10.10,   1,   0.26,  0.25,  0.00,   40.00,    50.61",
            "quantity multiplies before tax,    MH,    Clothing,    99.99,   3,   0.00,  0.00,  15.00,  80.00,    394.97"
    })
    void pricesAnOrder(String story, String state, String category, BigDecimal price, int quantity,
                       BigDecimal cgst, BigDecimal sgst, BigDecimal igst, BigDecimal shipping, BigDecimal total) {
        var breakdown = calculator.price(state, List.of(new PriceLine(category, price, quantity)));

        assertThat(breakdown.cgst()).isEqualByComparingTo(cgst);
        assertThat(breakdown.sgst()).isEqualByComparingTo(sgst);
        assertThat(breakdown.igst()).isEqualByComparingTo(igst);
        assertThat(breakdown.shipping()).isEqualByComparingTo(shipping);
        assertThat(breakdown.total()).isEqualByComparingTo(total);
    }

    @Test
    void unknownCategoryIsRefused() {
        assertThatThrownBy(() -> calculator.price("KA", List.of(new PriceLine("Toys", BigDecimal.TEN, 1))))
                .hasMessage("No GST rate for category Toys");
    }

    @Test
    void doubleCannotAddMoney() {
        assertThat(0.1 + 0.2).isNotEqualTo(0.3);
        assertThat(new BigDecimal("0.1").add(new BigDecimal("0.2"))).isEqualByComparingTo("0.3");
    }
}
