package com.codlibs.oms.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record SqsMessage(
        @JsonProperty("Records") List<Record> records
) {
    public record Record(@JsonProperty("s3") S3Metadata s3Metadata) {
    }

    public record S3Metadata(@JsonProperty("bucket") Bucket bucket,
                             @JsonProperty("object") S3Object s3Object) {
    }

    public record Bucket(@JsonProperty("name") String name) {
    }

    public record S3Object(@JsonProperty("key") String key) {
    }
}
