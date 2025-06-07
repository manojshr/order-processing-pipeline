package com.codlibs.oms.service.orkes;

import com.netflix.conductor.client.http.WorkflowClient;
import com.netflix.conductor.common.metadata.workflow.StartWorkflowRequest;

import java.util.Map;

public abstract class AbstractWorkflowService {

    private final WorkflowClient workflowClient;

    public AbstractWorkflowService(WorkflowClient workflowClient) {
        this.workflowClient = workflowClient;
    }

    public String triggerWorkflow(String workflowName, Map<String, Object> workflowInput) {
        StartWorkflowRequest request = new StartWorkflowRequest()
                .withInput(workflowInput)
                .withName(workflowName)
                .withVersion(1);
        return workflowClient.startWorkflow(request);
    }
}
