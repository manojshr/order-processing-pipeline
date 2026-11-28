package com.codlibs.oms.service.orkes;

import com.codlibs.oms.dto.SqsMessage;
import com.netflix.conductor.client.http.WorkflowClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

public class OrkesWorkflowService extends AbstractWorkflowService {

    private final Logger logger = LoggerFactory.getLogger(OrkesWorkflowService.class);

    private final static String WORKFLOW_NAME = "order-management-system-workflow";

    public OrkesWorkflowService(WorkflowClient workflowClient) {
        super(workflowClient);
    }

    public void triggerOrderFlow(SqsMessage.Record sqsMessageRecord) {
        var s3Object = sqsMessageRecord.s3Metadata().s3Object();
        var input = new HashMap<String, Object>(Map.of(
                "stage", "initial",
                "step", 1,
                "timestamp", String.valueOf(System.currentTimeMillis()),
                "uploadedAt", sqsMessageRecord.eventTime(),
                "bucket", sqsMessageRecord.s3Metadata().bucket().name(),
                "fileKey", s3Object.key()
        ));
        input.put("versionId", s3Object.versionId());
        var idempotencyKey = sqsMessageRecord.idempotencyKey();
        String workflowId = super.triggerWorkflow(WORKFLOW_NAME, input, idempotencyKey);
        logger.info("Triggered workflow with ID: {} for key: {}", workflowId, idempotencyKey);
    }
}
