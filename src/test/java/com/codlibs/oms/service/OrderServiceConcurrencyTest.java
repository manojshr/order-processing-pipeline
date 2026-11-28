package com.codlibs.oms.service;

import com.codlibs.oms.dto.Order;
import com.codlibs.oms.dto.OrderSnapshot;
import com.codlibs.oms.pricing.PricingProperties;
import com.codlibs.oms.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

@Testcontainers
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import(OrderServiceConcurrencyTest.Config.class)
class OrderServiceConcurrencyTest {

    private static final String ORDER_ID = "42";
    private static final String PRODUCT_ID = "P1";
    private static final Instant SUNDAY = Instant.parse("2026-11-22T10:00:00Z");
    private static final Instant MONDAY = Instant.parse("2026-11-23T10:00:00Z");
    private static final Instant TUESDAY = Instant.parse("2026-11-24T10:00:00Z");

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @TestConfiguration
    static class Config {
        @Bean
        OrderService orderService(OrderRepository orderRepository) {
            return new OrderService(orderRepository);
        }

        @Bean
        OrderValidationService orderValidationService(OrderService orderService) {
            return new OrderValidationService(orderService, new PricingProperties(
                    "KA",
                    new PricingProperties.Shipping(new BigDecimal("40.00"), new BigDecimal("80.00")),
                    Map.of("electronics", new BigDecimal("18"))));
        }
    }

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderValidationService orderValidationService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void emptyTables() {
        jdbc.update("delete from oms.orders");
    }

    @Test
    void olderRunCannotOverwriteNewerUpdate() {
        orderService.upsert(snapshot(row(PRODUCT_ID, 1)), SUNDAY);

        var monday = new TransactionTemplate(transactionManager);
        var tuesday = new TransactionTemplate(transactionManager);
        tuesday.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        var conflict = catchThrowable(() -> monday.executeWithoutResult(status -> {
            var mondayCopy = orderService.getOrder(ORDER_ID).orElseThrow();
            assertThat(mondayCopy.getOrderItems().getFirst().getProductQuantity()).isEqualTo(1);
            assertThat(mondayCopy.getVersion()).as("Monday read version").isZero();

            tuesday.executeWithoutResult(inner -> orderService.upsert(snapshot(row(PRODUCT_ID, 5)), TUESDAY));
            assertThat(versionInDatabase()).as("version after Tuesday's commit").isEqualTo(1);

            orderService.upsert(snapshot(row(PRODUCT_ID, 3)), MONDAY);
        }));

        assertThat(quantityInDatabase(PRODUCT_ID)).as("Tuesday's update must survive").isEqualTo(5);
        assertThat(versionInDatabase()).as("Monday's write must not land").isEqualTo(1);
        assertThat(conflict).isInstanceOf(OptimisticLockingFailureException.class);
    }

    @Test
    void retryOfOlderUploadIsSkipped() {
        orderService.upsert(snapshot(row(PRODUCT_ID, 1)), SUNDAY);
        orderService.upsert(snapshot(row(PRODUCT_ID, 5)), TUESDAY);

        orderService.upsert(snapshot(row(PRODUCT_ID, 3)), MONDAY);

        assertThat(quantityInDatabase(PRODUCT_ID)).as("Tuesday's update must survive the retry").isEqualTo(5);
        assertThat(revisionInDatabase()).isEqualTo(TUESDAY);
    }

    @Test
    void rowsOfOneOrderApplyTogether() {
        orderService.upsert(snapshot(row(PRODUCT_ID, 1), row("P2", 2)), MONDAY);

        assertThat(quantityInDatabase(PRODUCT_ID)).isEqualTo(1);
        assertThat(quantityInDatabase("P2")).isEqualTo(2);
    }

    @Test
    void validationOfStaleDataCannotMarkNewDataValidated() {
        orderService.upsert(snapshot(row(PRODUCT_ID, 1, new BigDecimal("100.00"))), MONDAY);

        var validation = new TransactionTemplate(transactionManager);
        var tuesdayUpload = new TransactionTemplate(transactionManager);
        tuesdayUpload.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        var conflict = catchThrowable(() -> validation.executeWithoutResult(status -> {
            var validationCopy = orderService.getOrder(ORDER_ID).orElseThrow();
            assertThat(validationCopy.getOrderItems().getFirst().getProductUnitPrice()).isEqualByComparingTo("100.00");

            tuesdayUpload.executeWithoutResult(inner -> orderService.upsert(snapshot(row(PRODUCT_ID, 1, null)), TUESDAY));

            orderValidationService.validate(ORDER_ID);
        }));

        assertThat(stageInDatabase()).as("stale validation must not land").isEqualTo("RECEIVED");
        assertThat(conflict).isInstanceOf(OptimisticLockingFailureException.class);

        var retry = orderValidationService.validate(ORDER_ID);

        assertThat(retry.errors()).isEqualTo("Order item price or quantity is missing");
        assertThat(stageInDatabase()).isEqualTo("REJECTED");
    }

    @Test
    void newerFileReplacesDetailsAndRemovesMissingItems() {
        orderService.upsert(snapshot(row(PRODUCT_ID, 1), row("P2", 2)), MONDAY);

        var tuesdayRow = row(PRODUCT_ID, 1);
        tuesdayRow.setShippingAddress("45 New Road, Bengaluru");
        var outcome = orderService.upsert(snapshot(tuesdayRow), TUESDAY);

        assertThat(outcome).isEqualTo(UpsertOutcome.APPLIED);
        assertThat(jdbc.queryForList("select product_id from oms.order_items where order_id = ?", String.class, ORDER_ID))
                .as("P2 is gone from Tuesday's file").containsExactly(PRODUCT_ID);
        assertThat(jdbc.queryForObject("select shipping_address from oms.orders where order_id = ?", String.class, ORDER_ID))
                .isEqualTo("45 New Road, Bengaluru");
    }

    @Test
    void rowsThatDisagreeOnStateAreRejected() {
        var mumbaiRow = row("P2", 1);
        mumbaiRow.setStateCode("MH");

        var outcome = orderService.upsert(snapshot(row(PRODUCT_ID, 1), mumbaiRow), MONDAY);

        assertThat(outcome).isEqualTo(UpsertOutcome.REJECTED);
        assertThat(stageInDatabase()).isEqualTo("REJECTED");
        assertThat(jdbc.queryForObject("select rejection_reason from oms.order_processing where order_id = ?", String.class, ORDER_ID))
                .isEqualTo("Rows disagree on {state_code=[KA, MH]}");
    }

    @Test
    void rowsThatDisagreeOnAddressAreRejected() {
        var secondRow = row("P2", 1);
        secondRow.setShippingAddress("45 New Road, Bengaluru");

        var outcome = orderService.upsert(snapshot(row(PRODUCT_ID, 1), secondRow), MONDAY);

        assertThat(outcome).isEqualTo(UpsertOutcome.REJECTED);
        assertThat(jdbc.queryForObject("select rejection_reason from oms.order_processing where order_id = ?", String.class, ORDER_ID))
                .isEqualTo("Rows disagree on {shipping_address=[12 MG Road, Bengaluru, 45 New Road, Bengaluru]}");
    }

    private static OrderSnapshot snapshot(Order... rows) {
        return new OrderSnapshot(ORDER_ID, List.of(rows));
    }

    private static Order row(String productId, int quantity) {
        return row(productId, quantity, new BigDecimal("100.00"));
    }

    private static Order row(String productId, int quantity, BigDecimal unitPrice) {
        var row = new Order();
        row.setOrderId(ORDER_ID);
        row.setStateCode("KA");
        row.setShippingAddress("12 MG Road, Bengaluru");
        row.setBillingAddress("12 MG Road, Bengaluru");
        row.setCustomerEmail("customer@example.com");
        row.setCustomerPhone("98450 00000");
        row.setProductId(productId);
        row.setProductName("Keyboard");
        row.setProductCategory("Electronics");
        row.setProductQuantity(quantity);
        row.setProductUnitPrice(unitPrice);
        return row;
    }

    private Integer quantityInDatabase(String productId) {
        return jdbc.queryForObject(
                "select product_quantity from oms.order_items where order_id = ? and product_id = ?",
                Integer.class, ORDER_ID, productId);
    }

    private Long versionInDatabase() {
        return jdbc.queryForObject("select version from oms.orders where order_id = ?", Long.class, ORDER_ID);
    }

    private String stageInDatabase() {
        return jdbc.queryForObject("select order_stage from oms.order_processing where order_id = ?", String.class, ORDER_ID);
    }

    private Instant revisionInDatabase() {
        return jdbc.queryForObject("select revision from oms.orders where order_id = ?", Timestamp.class, ORDER_ID)
                .toInstant();
    }
}
