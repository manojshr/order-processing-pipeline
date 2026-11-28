package com.codlibs.oms.service;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.localstack.LocalStackContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.BucketVersioningStatus;

import java.io.BufferedReader;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.testcontainers.containers.localstack.LocalStackContainer.Service.S3;

@Testcontainers
class S3ServiceIntegrationTest {

    private static final String BUCKET = "order-management-bucket";
    private static final String KEY = "oms/input/orders.csv";

    @Container
    static LocalStackContainer localstack = new LocalStackContainer(DockerImageName.parse("localstack/localstack:4.3.0"))
            .withServices(S3);

    private static S3Client s3;
    private static S3Service s3Service;

    @BeforeAll
    static void createVersionedBucket() {
        s3 = S3Client.builder()
                .endpointOverride(localstack.getEndpointOverride(S3))
                .region(Region.of(localstack.getRegion()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(localstack.getAccessKey(), localstack.getSecretKey())))
                .forcePathStyle(true)
                .build();
        s3.createBucket(request -> request.bucket(BUCKET));
        s3.putBucketVersioning(request -> request.bucket(BUCKET)
                .versioningConfiguration(config -> config.status(BucketVersioningStatus.ENABLED)));
        s3Service = new S3Service(s3, BUCKET);
    }

    @AfterAll
    static void closeClient() {
        s3.close();
    }

    @Test
    void readsTheExactVersionNotTheLatest() throws IOException {
        var mondayVersion = upload("monday rows");
        upload("tuesday rows");

        assertThat(read(s3Service.readFile(KEY, mondayVersion))).isEqualTo("monday rows");
        assertThat(read(s3Service.readFile(KEY, null))).as("no version means latest").isEqualTo("tuesday rows");
    }

    private static String upload(String content) {
        return s3.putObject(request -> request.bucket(BUCKET).key(KEY), RequestBody.fromString(content)).versionId();
    }

    private static String read(BufferedReader reader) throws IOException {
        try (reader) {
            return reader.readLine();
        }
    }
}
