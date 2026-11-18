package com.codlibs.oms.service;

import reactor.core.publisher.Mono;

public class OrderEnrichmentService {
    public Mono<Boolean> enrich(String orderId) {
        return Mono.just(true);
    }
}
