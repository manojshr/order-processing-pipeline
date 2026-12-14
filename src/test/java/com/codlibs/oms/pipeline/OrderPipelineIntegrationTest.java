package com.codlibs.oms.pipeline;

import io.github.manojshr.testcontainers.conductor.ConductorContainer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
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
import software.amazon.awssdk.services.s3.model.Event;
import software.amazon.awssdk.services.s3.model.FilterRuleName;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.QueueAttributeName;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.testcontainers.containers.localstack.LocalStackContainer.Service.S3;
import static org.testcontainers.containers.localstack.LocalStackContainer.Service.SQS;

/**
 * End-to-end test: a file uploaded to S3 travels the real chain
 * (S3 notification, SQS, listener, Conductor OSS, workers) into Postgres.
 * Bucket and queues mirror terraform/main.tf. Orkes-only features (login, idempotent start,
 * concurrentExecLimit) are not available on Conductor OSS and are not covered here.
 */
@Testcontainers
@SpringBootTest(properties = {
        "spring.autoconfigure.exclude=io.orkes.conductor.client.spring.OrkesConductorClientAutoConfiguration",
        "spring.cloud.aws.s3.path-style-access-enabled=true"
})
// Close the app before the containers stop, so its pollers don't hit dead ports.
@DirtiesContext
class OrderPipelineIntegrationTest {

    private static final String BUCKET = "order-management-bucket";
    private static final String QUEUE = "order-management-queue";
    private static final String DLQ = "order-management-queue-dlq";
    private static final String INPUT_KEY = "oms/input/orders.csv";
    private static final Duration PIPELINE_TIMEOUT = Duration.ofSeconds(90);

    private static final String MIXED_STATE_ORDER = "3838b326-8e94-4239-b02b-61c4a3d70628";
    private static final String CHANGED_ORDER = "bdd640fb-0667-4ad1-9c80-317fa3b1799d";

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Container
    static LocalStackContainer localstack = new LocalStackContainer(DockerImageName.parse("localstack/localstack:4.3.0"))
            .withServices(S3, SQS);

    @Container
    static ConductorContainer conductor = new ConductorContainer("conductoross/conductor:3.34.5")
            .withWorkflowDefinitions(
                    "orkes/workflow-defs/order-processing-workflow.json",
                    "orkes/workflow-defs/order-management-system-workflow.json");

    private static S3Client s3;
    private static SqsClient sqs;

    @DynamicPropertySource
    static void containerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.cloud.aws.region.static", localstack::getRegion);
        registry.add("spring.cloud.aws.credentials.access-key", localstack::getAccessKey);
        registry.add("spring.cloud.aws.credentials.secret-key", localstack::getSecretKey);
        registry.add("spring.cloud.aws.s3.endpoint", () -> localstack.getEndpointOverride(S3).toString());
        registry.add("spring.cloud.aws.sqs.endpoint", () -> localstack.getEndpointOverride(SQS).toString());
        registry.add("conductor.client.root-uri", conductor::getServerUrl);
    }

    @BeforeAll
    static void createBucketAndQueues() {
        var credentials = StaticCredentialsProvider.create(
                AwsBasicCredentials.create(localstack.getAccessKey(), localstack.getSecretKey()));
        var region = Region.of(localstack.getRegion());
        s3 = S3Client.builder().endpointOverride(localstack.getEndpointOverride(S3))
                .region(region).credentialsProvider(credentials).forcePathStyle(true).build();
        sqs = SqsClient.builder().endpointOverride(localstack.getEndpointOverride(SQS))
                .region(region).credentialsProvider(credentials).build();

        var dlqArn = queueArn(sqs.createQueue(request -> request.queueName(DLQ)).queueUrl());
        var redrivePolicy = "{\"deadLetterTargetArn\":\"" + dlqArn + "\",\"maxReceiveCount\":\"3\"}";
        var queueArn = queueArn(sqs.createQueue(request -> request.queueName(QUEUE)
                .attributes(Map.of(QueueAttributeName.REDRIVE_POLICY, redrivePolicy))).queueUrl());

        s3.createBucket(request -> request.bucket(BUCKET));
        s3.putBucketVersioning(request -> request.bucket(BUCKET)
                .versioningConfiguration(config -> config.status(BucketVersioningStatus.ENABLED)));
        s3.putBucketNotificationConfiguration(request -> request.bucket(BUCKET)
                .notificationConfiguration(config -> config.queueConfigurations(queue -> queue
                        .queueArn(queueArn)
                        .events(Event.S3_OBJECT_CREATED)
                        .filter(filter -> filter.key(key -> key.filterRules(rule -> rule
                                .name(FilterRuleName.PREFIX).value("oms/input/")))))));
    }

    @AfterAll
    static void closeClients() {
        s3.close();
        sqs.close();
    }

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void emptyTables() {
        jdbc.update("delete from oms.orders");
    }

    @Test
    void uploadedFileIsProcessedWithExpectedTotals() throws IOException {
        upload(Files.readString(Path.of("orders_flattened.csv")));

        await().atMost(PIPELINE_TIMEOUT).untilAsserted(() ->
                assertThat(count("select count(*) from oms.order_processing where order_stage = 'ENRICHED'")).isEqualTo(300));

        assertThat(count("select count(*) from oms.order_items")).isEqualTo(1059);
        assertThat(count("select count(*) from oms.order_processing where tax_type = 'INTRA_STATE'")).isEqualTo(11);
        assertThat(count("select count(*) from oms.order_processing where tax_type = 'INTER_STATE'")).isEqualTo(289);
        assertThat(sum("items_subtotal")).isEqualByComparingTo("3337335.45");
        assertThat(sum("cgst")).isEqualByComparingTo("8073.97");
        assertThat(sum("sgst")).isEqualByComparingTo("8073.91");
        assertThat(sum("igst")).isEqualByComparingTo("402040.51");
        assertThat(sum("shipping_cost")).isEqualByComparingTo("23560.00");
        assertThat(sum("total_amount")).isEqualByComparingTo("3779083.84");
        assertThat(messagesIn(DLQ)).isZero();
    }

    @Test
    void newerUploadReplacesOrderSnapshot() throws IOException {
        upload(resource("pipeline/monday.csv"));
        await().atMost(PIPELINE_TIMEOUT).ignoreExceptions().untilAsserted(() -> {
            assertThat(processing(CHANGED_ORDER, "order_stage")).isEqualTo("ENRICHED");
            assertThat(processing(MIXED_STATE_ORDER, "order_stage")).isEqualTo("REJECTED");
        });

        upload(resource("pipeline/tuesday.csv"));
        await().atMost(PIPELINE_TIMEOUT).ignoreExceptions().untilAsserted(() -> {
            assertThat(shippingAddress(CHANGED_ORDER)).isEqualTo("45 New Road, Bengaluru");
            assertThat(processing(CHANGED_ORDER, "order_stage")).isEqualTo("ENRICHED");
        });

        assertThat(jdbc.queryForList("select product_id from oms.order_items where order_id = ?", String.class, CHANGED_ORDER))
                .containsExactly("baa80dd4-88bd-4407-abcf-be01a28defe3");
        assertThat(new BigDecimal(processing(CHANGED_ORDER, "total_amount"))).isEqualByComparingTo("5399.74");
        assertThat(processing(MIXED_STATE_ORDER, "rejection_reason")).isEqualTo("Rows disagree on {state_code=[TN, KA]}");
        assertThat(messagesIn(DLQ)).isZero();
    }

    private static void upload(String content) {
        s3.putObject(request -> request.bucket(BUCKET).key(INPUT_KEY), RequestBody.fromString(content));
    }

    private static String resource(String path) throws IOException {
        return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
    }

    private static String queueArn(String queueUrl) {
        return sqs.getQueueAttributes(request -> request.queueUrl(queueUrl).attributeNames(QueueAttributeName.QUEUE_ARN))
                .attributes().get(QueueAttributeName.QUEUE_ARN);
    }

    private static int messagesIn(String queue) {
        var queueUrl = sqs.getQueueUrl(request -> request.queueName(queue)).queueUrl();
        return Integer.parseInt(sqs.getQueueAttributes(request -> request.queueUrl(queueUrl)
                        .attributeNames(QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES))
                .attributes().get(QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES));
    }

    private Integer count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }

    private BigDecimal sum(String column) {
        return jdbc.queryForObject("select sum(" + column + ") from oms.order_processing", BigDecimal.class);
    }

    private String shippingAddress(String orderId) {
        return jdbc.queryForObject("select shipping_address from oms.orders where order_id = ?", String.class, orderId);
    }

    private String processing(String orderId, String column) {
        return jdbc.queryForObject("select " + column + " from oms.order_processing where order_id = ?", String.class, orderId);
    }
}
