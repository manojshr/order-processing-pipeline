package com.codlibs.oms.workers;

import com.codlibs.oms.dto.OrderIdCsvBean;
import com.codlibs.oms.dto.ValidationResults;
import com.codlibs.oms.dto.ValidationResults.ValidationResult;
import com.codlibs.oms.service.CsvParser;
import com.codlibs.oms.service.OrderValidationService;
import com.codlibs.oms.service.S3Service;
import com.netflix.conductor.sdk.workflow.task.InputParam;
import com.netflix.conductor.sdk.workflow.task.WorkerTask;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.text.MessageFormat;
import java.util.Map;

@Component
public class ValidateOrderWorker {

    private static final String VALIDATE_ORDER_TASK = "validation_order_task";

    private static final Logger log = LoggerFactory.getLogger(ValidateOrderWorker.class);

    private static final String VALIDATE_ORDER_FILE_PATH = "oms/{0}/validate/state/{1}/{2}_orders_for_state_{1}.csv";

    private static final String FAILED_VALIDATION_HEADER = "orderId,error";

    private static final String SUCCESSFUL_VALIDATION_HEADER = "orderId";

    public final S3Service s3Service;

    private final OrderValidationService orderValidationService;

    private final CsvParser csvParser;

    public ValidateOrderWorker(S3Service s3Service, OrderValidationService orderValidationService) {
        this.s3Service = s3Service;
        this.orderValidationService = orderValidationService;
        this.csvParser = new CsvParser();
    }

    @WorkerTask(VALIDATE_ORDER_TASK)
    public Map<String, Object> validateOrderWorker(@InputParam("timestamp") String timestamp,
                                                             @InputParam("fileKey") String fileKey,
                                                             @InputParam("state") String state) {

        log.info("running worker: {}", VALIDATE_ORDER_TASK);
        var failedS3FilePath = MessageFormat.format(VALIDATE_ORDER_FILE_PATH, timestamp, state, "failed");
        var successS3FilePath = MessageFormat.format(VALIDATE_ORDER_FILE_PATH, timestamp, state, "success");
        var validationResults = new ValidationResults();
        try (var reader = s3Service.readFile(fileKey)) {
            var orderIdIter = csvParser.csvToBeanIterator(reader, OrderIdCsvBean.class);
            while (orderIdIter.hasNext()) {
                var orderId = orderIdIter.next().orderId();
                validationResults.add(orderValidationService.validate(orderId));
            }
            saveOrderValidationResults(failedS3FilePath, successS3FilePath, validationResults);
        } catch (IOException ex) {
            log.error("Error Reading File", ex);
        }
        return Map.of(
                "timestamp", timestamp,
                "fileKey", fileKey,
                "state", state,
                "failed", Map.of("filePath", failedS3FilePath, "total", validationResults.failureCount()),
                "success", Map.of("filePath", successS3FilePath, "total", validationResults.successCount()),
                "message", "Order validation completed successfully"
        );
    }

    private void saveOrderValidationResults(String failedS3FilePath, String successS3FilePath, ValidationResults validationResults) {
        String failedS3Content = FAILED_VALIDATION_HEADER + "\n" + validationResults
                .mapFailed(res -> String.format("%s,%s", res.orderId(), res.errors()));
        s3Service.uploadContent(failedS3FilePath, failedS3Content);

        String successfulS3Content = SUCCESSFUL_VALIDATION_HEADER + "\n" + validationResults
                .mapSuccessful(ValidationResult::orderId);
        s3Service.uploadContent(successS3FilePath, successfulS3Content);
    }
}
