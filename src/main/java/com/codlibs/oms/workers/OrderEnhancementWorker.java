package com.codlibs.oms.workers;

import com.codlibs.oms.dto.OrderIdCsvBean;
import com.codlibs.oms.service.CsvParser;
import com.codlibs.oms.service.OrderEnrichmentService;
import com.codlibs.oms.service.S3Service;
import com.netflix.conductor.sdk.workflow.task.InputParam;
import com.netflix.conductor.sdk.workflow.task.WorkerTask;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Map;

@Component
public class OrderEnhancementWorker {

    private static final String ORDER_ENRICHMENT_WORKER = "order_enrichment";

    private final S3Service s3Service;

    private final CsvParser csvParser;

    private final OrderEnrichmentService orderEnrichmentService;

    public OrderEnhancementWorker(S3Service s3Service, OrderEnrichmentService orderEnrichmentService) {
        this.s3Service = s3Service;
        this.orderEnrichmentService = orderEnrichmentService;
        this.csvParser = new CsvParser();
    }

    @WorkerTask(ORDER_ENRICHMENT_WORKER)
    public Map<String, Object> enrich(@InputParam("inputFileKey") String inputFileKey,
                                      @InputParam("timestamp") String timestamp,
                                      @InputParam("state") String state) throws IOException {
        try (var reader = s3Service.readFile(inputFileKey)) {
            var orderIdIter = csvParser.csvToBeanIterator(reader, OrderIdCsvBean.class);
            int counter = 0;
            while (orderIdIter.hasNext()) {
                var orderId = orderIdIter.next().orderId();
                orderEnrichmentService.enrich(orderId);
                counter++;
            }
            return Map.of(
                    "totalFileProcessed", counter
            );
        }
    }
}
