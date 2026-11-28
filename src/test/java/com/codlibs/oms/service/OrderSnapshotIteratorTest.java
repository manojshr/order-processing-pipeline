package com.codlibs.oms.service;

import com.codlibs.oms.dto.Order;
import com.codlibs.oms.dto.OrderSnapshot;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderSnapshotIteratorTest {

    @Test
    void groupsNeighbouringRowsIntoOneSnapshotPerOrder() {
        var snapshots = collect(rows("42", "42", "77", "9", "9", "9"));

        assertThat(snapshots).extracting(OrderSnapshot::orderId).containsExactly("42", "77", "9");
        assertThat(snapshots).extracting(snapshot -> snapshot.rows().size()).containsExactly(2, 1, 3);
    }

    @Test
    void refusesAnOrderWhoseRowsAreScattered() {
        var snapshots = new OrderSnapshotIterator(rows("42", "77", "42").iterator());
        snapshots.next();
        snapshots.next();

        assertThatThrownBy(snapshots::next)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Rows of order 42 are not next to each other in the file");
    }

    private static List<OrderSnapshot> collect(List<Order> rows) {
        var snapshots = new ArrayList<OrderSnapshot>();
        new OrderSnapshotIterator(rows.iterator()).forEachRemaining(snapshots::add);
        return snapshots;
    }

    private static List<Order> rows(String... orderIds) {
        return java.util.Arrays.stream(orderIds).map(orderId -> {
            var row = new Order();
            row.setOrderId(orderId);
            return row;
        }).toList();
    }
}
