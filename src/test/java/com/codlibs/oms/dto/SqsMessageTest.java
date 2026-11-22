package com.codlibs.oms.dto;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SqsMessageTest {

    private final ObjectMapper mapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    @Test
    void idempotencyKeyUsesVersionIdWhenPresent() throws Exception {
        var record = parse("""
                {"key": "oms/input/orders.csv", "versionId": "v1", "sequencer": "0055AED6DCD90281E5"}""");

        assertThat(record.idempotencyKey()).isEqualTo("order-management-bucket/oms/input/orders.csv#v1");
    }

    @Test
    void idempotencyKeyFallsBackToSequencer() throws Exception {
        var record = parse("""
                {"key": "oms/input/orders.csv", "sequencer": "0055AED6DCD90281E5"}""");

        assertThat(record.idempotencyKey()).isEqualTo("order-management-bucket/oms/input/orders.csv#0055AED6DCD90281E5");
    }

    @Test
    void idempotencyKeyIsNullWithoutVersionOrSequencer() throws Exception {
        var record = parse("""
                {"key": "oms/input/orders.csv"}""");

        assertThat(record.idempotencyKey()).isNull();
    }

    private SqsMessage.Record parse(String objectJson) throws Exception {
        var json = """
                {"Records": [{"s3": {"bucket": {"name": "order-management-bucket"}, "object": %s}}]}"""
                .formatted(objectJson);
        return mapper.readValue(json, SqsMessage.class).records().get(0);
    }
}
