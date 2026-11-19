package com.codlibs.oms.dto;

import com.codlibs.oms.dto.ValidationResults.ValidationResult;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ValidationResultsTest {

    @Test
    void separatesSuccessfulAndFailedResults() {
        var results = new ValidationResults();
        results.add(ValidationResult.success("order-ok"));
        results.add(ValidationResult.failed("order-bad", "Order has no items"));

        assertThat(results.successCount()).isEqualTo(1);
        assertThat(results.failureCount()).isEqualTo(1);
        assertThat(results.mapSuccessful(ValidationResult::orderId)).isEqualTo("order-ok");
        assertThat(results.mapFailed(res -> res.orderId() + "," + res.errors()))
                .isEqualTo("order-bad,Order has no items");
    }
}
