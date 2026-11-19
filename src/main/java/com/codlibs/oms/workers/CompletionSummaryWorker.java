package com.codlibs.oms.workers;

import com.netflix.conductor.sdk.workflow.task.WorkerTask;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class CompletionSummaryWorker {

    private static final String COMPLETION_SUMMARY_TASK = "completion_summary";

    private static final Logger log = LoggerFactory.getLogger(CompletionSummaryWorker.class);

    @WorkerTask(COMPLETION_SUMMARY_TASK)
    public Map<String, Object> summarize() {
        log.info("running worker: {}", COMPLETION_SUMMARY_TASK);
        return Map.of("summary", "All order batches processed successfully.");
    }
}
