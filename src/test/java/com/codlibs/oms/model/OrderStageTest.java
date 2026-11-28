package com.codlibs.oms.model;

import org.junit.jupiter.api.Test;

import static com.codlibs.oms.model.OrderStage.ENRICHED;
import static com.codlibs.oms.model.OrderStage.RECEIVED;
import static com.codlibs.oms.model.OrderStage.REJECTED;
import static com.codlibs.oms.model.OrderStage.VALIDATED;
import static org.assertj.core.api.Assertions.assertThat;

class OrderStageTest {

    @Test
    void happyPathMovesForward() {
        assertThat(RECEIVED.canMoveTo(VALIDATED)).isTrue();
        assertThat(VALIDATED.canMoveTo(ENRICHED)).isTrue();
    }

    @Test
    void receivedCanBeRejected() {
        assertThat(RECEIVED.canMoveTo(REJECTED)).isTrue();
    }

    @Test
    void stagesCannotBeSkippedOrReversed() {
        assertThat(RECEIVED.canMoveTo(ENRICHED)).isFalse();
        assertThat(REJECTED.canMoveTo(ENRICHED)).isFalse();
        assertThat(ENRICHED.canMoveTo(VALIDATED)).isFalse();
    }

    @Test
    void sameStageIsAllowedSoRetriesAreSafe() {
        assertThat(VALIDATED.canMoveTo(VALIDATED)).isTrue();
        assertThat(ENRICHED.canMoveTo(ENRICHED)).isTrue();
    }

    @Test
    void newDataSendsAnyStageBackToReceived() {
        assertThat(ENRICHED.canMoveTo(RECEIVED)).isTrue();
        assertThat(REJECTED.canMoveTo(RECEIVED)).isTrue();
    }
}
