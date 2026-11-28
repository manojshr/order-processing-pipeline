package com.codlibs.oms.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record SqsMessage(
        @JsonProperty("Records") List<Record> records
) {
    public record Record(@JsonProperty("eventTime") String eventTime,
                         @JsonProperty("s3") S3Metadata s3Metadata) {

        public String idempotencyKey() {
            var object = s3Metadata.s3Object();
            var version = object.versionId() != null ? object.versionId() : object.sequencer();
            if (version == null) {
                return null;
            }
            return s3Metadata.bucket().name() + "/" + object.key() + "#" + version;
        }
    }

    public record S3Metadata(@JsonProperty("bucket") Bucket bucket,
                             @JsonProperty("object") S3Object s3Object) {
    }

    public record Bucket(@JsonProperty("name") String name) {
    }

    public record S3Object(@JsonProperty("key") String key,
                           @JsonProperty("versionId") String versionId,
                           @JsonProperty("sequencer") String sequencer) {
    }
}
