package com.codlibs.oms.events;

import com.codlibs.oms.dto.SqsMessage;
import com.codlibs.oms.service.orkes.OrkesWorkflowService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.awspring.cloud.sqs.annotation.SqsListener;
import io.awspring.cloud.sqs.listener.acknowledgement.Acknowledgement;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import software.amazon.awssdk.services.sqs.model.Message;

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

    public OrderSqsListener(ObjectMapper mapper, OrkesWorkflowService orkesWorkflowService) {
        this.mapper = mapper;
        this.orkesWorkflowService = orkesWorkflowService;
    }

    @SqsListener(value = "${oms.queue.name}", acknowledgementMode = "MANUAL", messageVisibilitySeconds = "60")
    void handleS3BucketOrderEvent(Message message, Acknowledgement acknowledgement) {
        logger.info("Received SQS message: {}", message.body());
        try {
            readSqsMessageRecords(message.body())
                    .forEach(orkesWorkflowService::triggerOrderFlow);
        } catch (Exception e) {
            logger.error("Error processing SQS message: {}", e.getMessage(), e);
        } finally {
            logger.info("Acknowledging SQS message: {}", message.messageId());
            acknowledgement.acknowledge();
        }
    }

    private List<SqsMessage.Record> readSqsMessageRecords(String messageBody) {
        return Optional.ofNullable(messageBody)
                .map(message -> {
                    try {
                        return mapper.readValue(message, SqsMessage.class);
                    } catch (JsonProcessingException e) {
                        return null;
                    }
                })
                .map(SqsMessage::records)
                .filter(not(CollectionUtils::isEmpty))
                .orElse(Collections.emptyList());
    }
}
