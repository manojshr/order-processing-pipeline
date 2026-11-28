package com.codlibs.oms.model;

import java.util.Map;
import java.util.Set;

public enum OrderStage {
    RECEIVED, VALIDATED, REJECTED, ENRICHED;

    private static final Map<OrderStage, Set<OrderStage>> NEXT_STAGES = Map.of(
            RECEIVED, Set.of(VALIDATED, REJECTED),
            VALIDATED, Set.of(ENRICHED),
            REJECTED, Set.of(),
            ENRICHED, Set.of()
    );

    public boolean canMoveTo(OrderStage next) {
        return next == this || next == RECEIVED || NEXT_STAGES.get(this).contains(next);
    }
}
