package com.codlibs.oms.events;

import com.codlibs.oms.dto.SqsMessage;
import com.codlibs.oms.service.orkes.OrkesWorkflowService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.awspring.cloud.sqs.annotation.SqsListener;
import io.awspring.cloud.sqs.operations.SqsTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import software.amazon.awssdk.services.sqs.model.Message;

import java.io.UncheckedIOException;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static java.util.function.Predicate.not;

@Component
@ConditionalOnProperty(value = "oms.queue.enabled", havingValue = "true", matchIfMissing = true)
public class OrderSqsListener {

    private final Logger logger = LoggerFactory.getLogger(OrderSqsListener.class);

    private final ObjectMapper mapper;

    private final OrkesWorkflowService orkesWorkflowService;

    private final SqsTemplate sqsTemplate;

    private final String deadLetterQueue;

    public OrderSqsListener(ObjectMapper mapper,
                            OrkesWorkflowService orkesWorkflowService,
                            SqsTemplate sqsTemplate,
                            @Value("${oms.queue.dead-letter-name}") String deadLetterQueue) {
        this.mapper = mapper;
        this.orkesWorkflowService = orkesWorkflowService;
        this.sqsTemplate = sqsTemplate;
        this.deadLetterQueue = deadLetterQueue;
    }

    @SqsListener(value = "${oms.queue.name}", acknowledgementMode = "ON_SUCCESS", messageVisibilitySeconds = "${oms.queue.visibility-seconds}")
    void handleS3BucketOrderEvent(Message message) {
        logger.info("Received SQS message: {}", message.body());
        readSqsMessageRecords(message)
                .forEach(orkesWorkflowService::triggerOrderFlow);
    }

    private List<SqsMessage.Record> readSqsMessageRecords(Message message) {
        try {
            return Optional.ofNullable(message.body())
                    .map(this::parse)
                    .map(SqsMessage::records)
                    .filter(not(CollectionUtils::isEmpty))
                    .orElse(Collections.emptyList());
        } catch (UncheckedIOException e) {
            logger.error("Unreadable SQS message {}, moving it to {}", message.messageId(), deadLetterQueue, e);
            sqsTemplate.send(deadLetterQueue, message.body());
            return Collections.emptyList();
        }
    }

    private SqsMessage parse(String body) {
        try {
            return mapper.readValue(body, SqsMessage.class);
        } catch (JsonProcessingException e) {
            throw new UncheckedIOException(e);
        }
    }
}
