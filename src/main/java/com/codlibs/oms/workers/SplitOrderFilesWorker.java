package com.codlibs.oms.workers;

import com.codlibs.oms.dto.Order;
import com.codlibs.oms.service.CsvParser;
import com.codlibs.oms.service.OrderService;
import com.codlibs.oms.service.OrderSnapshotIterator;
import com.codlibs.oms.service.UpsertOutcome;
import com.codlibs.oms.service.S3Service;
import com.netflix.conductor.sdk.workflow.task.InputParam;
import com.netflix.conductor.sdk.workflow.task.WorkerTask;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.text.MessageFormat;
import java.time.Instant;
import java.util.*;

@Component
public class SplitOrderFilesWorker {
    private static final Logger log = LoggerFactory.getLogger(SplitOrderFilesWorker.class);

    public static final String SPLIT_ORDER_FILES_WORKER = "split_order_file";

    private static final String SPLIT_ORDER_FILE_PATH = "oms/{0}/split/state/{1}/orders_for_state_{1}.csv";

    public final S3Service s3Service;

    private final OrderService orderService;

    private final CsvParser csvParser;

    public SplitOrderFilesWorker(S3Service s3Service,
                                 OrderService orderService) {
        this.s3Service = s3Service;
        this.orderService = orderService;
        this.csvParser = new CsvParser();
    }

    @WorkerTask(SPLIT_ORDER_FILES_WORKER)
    public Map<String, Object> splitOrderFiles(
            @InputParam("timestamp") String timestamp,
            @InputParam("uploadedAt") String uploadedAt,
            @InputParam("fileKey") String fileKey,
            @InputParam("versionId") String versionId
    ) throws IOException {
        log.info("Invoking Worker: {}", SPLIT_ORDER_FILES_WORKER);
        var revision = Instant.parse(uploadedAt);
        var ordersByStateFileKey = new HashMap<StateKey, Set<String>>();
        var outcomes = new EnumMap<UpsertOutcome, Integer>(UpsertOutcome.class);
        try (var reader = s3Service.readFile(fileKey, versionId)) {
            var snapshots = new OrderSnapshotIterator(csvParser.csvToBeanIterator(reader, Order.class));
            while (snapshots.hasNext()) {
                var snapshot = snapshots.next();
                var outcome = orderService.upsert(snapshot, revision);
                outcomes.merge(outcome, 1, Integer::sum);
                if (outcome == UpsertOutcome.APPLIED) {
                    ordersByStateFileKey
                            .computeIfAbsent(StateKey.buildStateKey(snapshot.stateCode(), timestamp), key -> new HashSet<>())
                            .add(snapshot.orderId());
                }
            }
            saveOrdersByStateFileKey(ordersByStateFileKey);
        }
        log.info("Split {} into {} state files, outcomes {}", fileKey, ordersByStateFileKey.size(), outcomes);
        return Map.of(
                "splitOrderKeys", splitOrderKeys(timestamp, ordersByStateFileKey),
                "outcomes", outcomes
        );
    }

    private List<Map<String, String>> splitOrderKeys(String timestamp, Map<StateKey, Set<String>> ordersByStateFileKey) {
        return ordersByStateFileKey
                .keySet()
                .stream()
                .map((stateKey) -> Map.of(
                        "timestamp", timestamp,
                        "state", stateKey.stateCode(),
                        "fileKey", stateKey.fileKey()
                ))
                .toList();
    }

    private void saveOrdersByStateFileKey(Map<StateKey, Set<String>> ordersByStateFileKey) {
        ordersByStateFileKey.forEach((key, values) -> {
            var content = "OrderId" + System.lineSeparator() +
                    String.join(System.lineSeparator(), values);
            s3Service.uploadContent(key.fileKey(), content);
        });
    }

    private record StateKey(String stateCode, String fileKey) {
        public static StateKey buildStateKey(String stateCode, String timestamp) {
            return new StateKey(stateCode, MessageFormat.format(SPLIT_ORDER_FILE_PATH, timestamp, stateCode));
        }
    }
}
