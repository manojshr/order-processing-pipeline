package com.codlibs.oms.service.orkes;

import com.netflix.conductor.client.http.WorkflowClient;
import com.netflix.conductor.common.metadata.workflow.IdempotencyStrategy;
import com.netflix.conductor.common.metadata.workflow.StartWorkflowRequest;

import java.util.Map;

public abstract class AbstractWorkflowService {

    private final WorkflowClient workflowClient;

    public AbstractWorkflowService(WorkflowClient workflowClient) {
        this.workflowClient = workflowClient;
    }

    public String triggerWorkflow(String workflowName, Map<String, Object> workflowInput, String idempotencyKey) {
        StartWorkflowRequest request = new StartWorkflowRequest()
                .withInput(workflowInput)
                .withName(workflowName)
                .withVersion(1);
        request.setIdempotencyKey(idempotencyKey);
        request.setIdempotencyStrategy(IdempotencyStrategy.RETURN_EXISTING);
        return workflowClient.startWorkflow(request);
    }
}
