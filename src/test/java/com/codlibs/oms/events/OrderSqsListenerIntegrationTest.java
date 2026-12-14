package com.codlibs.oms.events;

import com.netflix.conductor.client.exception.ConductorClientException;
import com.netflix.conductor.client.http.WorkflowClient;
import com.netflix.conductor.common.metadata.workflow.IdempotencyStrategy;
import com.netflix.conductor.common.metadata.workflow.StartWorkflowRequest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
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
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.QueueAttributeName;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.testcontainers.containers.localstack.LocalStackContainer.Service.S3;
import static org.testcontainers.containers.localstack.LocalStackContainer.Service.SQS;

@Testcontainers
@SpringBootTest(properties = {
        "spring.autoconfigure.exclude="
                + "io.orkes.conductor.client.spring.OrkesConductorClientAutoConfiguration,"
                + "com.netflix.conductor.client.spring.ConductorClientAutoConfiguration,"
                + "com.netflix.conductor.client.spring.ConductorWorkerAutoConfiguration",
        "oms.queue.visibility-seconds=2"
})
// Close the app before the containers stop, so its SQS listener doesn't hit a dead port.
@DirtiesContext
class OrderSqsListenerIntegrationTest {

    private static final String QUEUE = "order-management-queue";
    private static final String DLQ = "order-management-queue-dlq";

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Container
    static LocalStackContainer localstack = new LocalStackContainer(DockerImageName.parse("localstack/localstack:4.3.0"))
            .withServices(SQS, S3);

    private static SqsClient sqs;

    @MockBean
    private WorkflowClient workflowClient;

    @DynamicPropertySource
    static void awsProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.cloud.aws.region.static", localstack::getRegion);
        registry.add("spring.cloud.aws.credentials.access-key", localstack::getAccessKey);
        registry.add("spring.cloud.aws.credentials.secret-key", localstack::getSecretKey);
        registry.add("spring.cloud.aws.sqs.endpoint", () -> localstack.getEndpointOverride(SQS).toString());
        registry.add("spring.cloud.aws.s3.endpoint", () -> localstack.getEndpointOverride(S3).toString());
    }

    @BeforeAll
    static void createQueues() {
        sqs = SqsClient.builder()
                .endpointOverride(localstack.getEndpointOverride(SQS))
                .region(Region.of(localstack.getRegion()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(localstack.getAccessKey(), localstack.getSecretKey())))
                .build();
        var dlqUrl = sqs.createQueue(request -> request.queueName(DLQ)).queueUrl();
        var dlqArn = sqs.getQueueAttributes(request -> request.queueUrl(dlqUrl)
                        .attributeNames(QueueAttributeName.QUEUE_ARN))
                .attributes().get(QueueAttributeName.QUEUE_ARN);
        var redrivePolicy = "{\"deadLetterTargetArn\":\"" + dlqArn + "\",\"maxReceiveCount\":\"3\"}";
        sqs.createQueue(request -> request.queueName(QUEUE)
                .attributes(Map.of(QueueAttributeName.REDRIVE_POLICY, redrivePolicy)));
    }

    @AfterAll
    static void closeClient() {
        sqs.close();
    }

    @BeforeEach
    void emptyDeadLetterQueue() {
        var queueUrl = queueUrl(DLQ);
        List<Message> messages;
        do {
            messages = sqs.receiveMessage(request -> request.queueUrl(queueUrl).maxNumberOfMessages(10)).messages();
            messages.forEach(message -> sqs.deleteMessage(request -> request.queueUrl(queueUrl)
                    .receiptHandle(message.receiptHandle())));
        } while (!messages.isEmpty());
    }

    @Test
    void healthyMessage_startsWorkflowAndDeletesMessage() {
        when(workflowClient.startWorkflow(any())).thenReturn("workflow-1");

        send(QUEUE, s3Event("version-1"));

        var request = ArgumentCaptor.forClass(StartWorkflowRequest.class);
        verify(workflowClient, timeout(20_000)).startWorkflow(request.capture());
        assertThat(request.getValue().getIdempotencyKey())
                .isEqualTo("order-management-bucket/oms/input/orders.csv#version-1");
        assertThat(request.getValue().getInput())
                .containsEntry("uploadedAt", "2026-11-20T10:00:00.123Z")
                .containsEntry("versionId", "version-1");
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(messagesIn(QUEUE)).isZero());
        assertThat(messagesIn(DLQ)).isZero();
    }

    @Test
    void orkesDown_messageIsRetriedThenMovedToDlq() {
        when(workflowClient.startWorkflow(any())).thenThrow(new ConductorClientException("Orkes is down"));

        send(QUEUE, s3Event("version-2"));

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            assertThat(messagesIn(DLQ)).isEqualTo(1);
            assertThat(messagesIn(QUEUE)).isZero();
        });
        verify(workflowClient, times(3)).startWorkflow(any());
    }

    @Test
    void garbageMessage_goesStraightToDlqWithoutStartingWorkflow() {
        send(QUEUE, "this is not json");

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
            assertThat(messagesIn(DLQ)).isEqualTo(1);
            assertThat(messagesIn(QUEUE)).isZero();
        });
        assertThat(peekBody(DLQ)).isEqualTo("this is not json");
        verify(workflowClient, never()).startWorkflow(any());
    }

    @Test
    void sameMessageTwice_sendsSameIdempotencyKeyBothTimes() {
        when(workflowClient.startWorkflow(any())).thenReturn("workflow-1");
        var event = s3Event("version-3");

        send(QUEUE, event);
        send(QUEUE, event);

        var requests = ArgumentCaptor.forClass(StartWorkflowRequest.class);
        verify(workflowClient, timeout(20_000).times(2)).startWorkflow(requests.capture());
        assertThat(requests.getAllValues())
                .extracting(StartWorkflowRequest::getIdempotencyKey)
                .containsExactly("order-management-bucket/oms/input/orders.csv#version-3",
                        "order-management-bucket/oms/input/orders.csv#version-3");
        assertThat(requests.getAllValues())
                .extracting(StartWorkflowRequest::getIdempotencyStrategy)
                .containsOnly(IdempotencyStrategy.RETURN_EXISTING);
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(messagesIn(QUEUE)).isZero());
        assertThat(messagesIn(DLQ)).isZero();
    }

    private static String s3Event(String versionId) {
        return """
                {"Records": [{"eventTime": "2026-11-20T10:00:00.123Z", "s3": {
                    "bucket": {"name": "order-management-bucket"},
                    "object": {"key": "oms/input/orders.csv", "versionId": "%s"}
                }}]}""".formatted(versionId);
    }

    private static void send(String queue, String body) {
        sqs.sendMessage(request -> request.queueUrl(queueUrl(queue)).messageBody(body));
    }

    private static String peekBody(String queue) {
        return sqs.receiveMessage(request -> request.queueUrl(queueUrl(queue)).visibilityTimeout(0))
                .messages().getFirst().body();
    }

    private static String queueUrl(String queue) {
        return sqs.getQueueUrl(request -> request.queueName(queue)).queueUrl();
    }

    private static int messagesIn(String queue) {
        var queueUrl = queueUrl(queue);
        var attributes = sqs.getQueueAttributes(request -> request.queueUrl(queueUrl)
                .attributeNames(QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES,
                        QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES_NOT_VISIBLE)).attributes();
        return Integer.parseInt(attributes.get(QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES))
                + Integer.parseInt(attributes.get(QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES_NOT_VISIBLE));
    }
}
