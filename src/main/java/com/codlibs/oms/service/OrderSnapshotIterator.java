package com.codlibs.oms.service;

import com.codlibs.oms.dto.Order;
import com.codlibs.oms.dto.OrderSnapshot;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;

public class OrderSnapshotIterator implements Iterator<OrderSnapshot> {

    private final Iterator<Order> rows;

    private final Set<String> finishedOrderIds = new HashSet<>();

    private Order nextRow;

    public OrderSnapshotIterator(Iterator<Order> rows) {
        this.rows = rows;
        this.nextRow = rows.hasNext() ? rows.next() : null;
    }

    @Override
    public boolean hasNext() {
        return nextRow != null;
    }

    @Override
    public OrderSnapshot next() {
        if (nextRow == null) {
            throw new NoSuchElementException();
        }
        var orderId = nextRow.getOrderId();
        if (!finishedOrderIds.add(orderId)) {
            throw new IllegalStateException("Rows of order " + orderId + " are not next to each other in the file");
        }
        var group = new ArrayList<Order>();
        while (nextRow != null && orderId.equals(nextRow.getOrderId())) {
            group.add(nextRow);
            nextRow = rows.hasNext() ? rows.next() : null;
        }
        return new OrderSnapshot(orderId, List.copyOf(group));
    }
}
