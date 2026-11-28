package com.codlibs.oms.dto;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public record OrderSnapshot(String orderId, List<Order> rows) {

    public Order header() {
        return rows.getFirst();
    }

    public String stateCode() {
        return header().getStateCode();
    }

    public Set<String> stateCodes() {
        return rows.stream().map(Order::getStateCode).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public boolean hasOneState() {
        return stateCodes().size() == 1;
    }

    public Set<String> productIds() {
        return rows.stream().map(Order::getProductId).collect(Collectors.toSet());
    }
}
