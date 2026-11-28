package com.codlibs.oms.service;

import com.codlibs.oms.dto.Order;
import com.codlibs.oms.repository.OrderRepository;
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

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @TestConfiguration
    static class Config {
        @Bean
        OrderService orderService(OrderRepository orderRepository) {
            return new OrderService(orderRepository);
        }
    }

    @Autowired
    private OrderService orderService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void olderRunCannotOverwriteNewerUpdate() {
        orderService.upsert(row(1));

        var monday = new TransactionTemplate(transactionManager);
        var tuesday = new TransactionTemplate(transactionManager);
        tuesday.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        var conflict = catchThrowable(() -> monday.executeWithoutResult(status -> {
            var mondayCopy = orderService.getOrder(ORDER_ID).orElseThrow();
            assertThat(mondayCopy.getOrderItems().getFirst().getProductQuantity()).isEqualTo(1);
            assertThat(mondayCopy.getVersion()).as("Monday read version").isZero();

            tuesday.executeWithoutResult(inner -> orderService.upsert(row(5)));
            assertThat(versionInDatabase()).as("version after Tuesday's commit").isEqualTo(1);

            orderService.upsert(row(3));
        }));

        assertThat(quantityInDatabase()).as("Tuesday's update must survive").isEqualTo(5);
        assertThat(versionInDatabase()).as("Monday's write must not land").isEqualTo(1);
        assertThat(conflict).isInstanceOf(OptimisticLockingFailureException.class);
    }

    private static Order row(int quantity) {
        var row = new Order();
        row.setOrderId(ORDER_ID);
        row.setStateCode("KA");
        row.setShippingAddress("12 MG Road, Bengaluru");
        row.setProductId(PRODUCT_ID);
        row.setProductName("Keyboard");
        row.setProductQuantity(quantity);
        return row;
    }

    private Integer quantityInDatabase() {
        return jdbc.queryForObject(
                "select product_quantity from oms.order_items where order_id = ? and product_id = ?",
                Integer.class, ORDER_ID, PRODUCT_ID);
    }

    private Long versionInDatabase() {
        return jdbc.queryForObject("select version from oms.orders where order_id = ?", Long.class, ORDER_ID);
    }
}
