package com.ainxy.aibusinesshelper.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.core.registry.EntryAddedEvent;
import io.github.resilience4j.core.registry.EntryRemovedEvent;
import io.github.resilience4j.core.registry.EntryReplacedEvent;
import io.github.resilience4j.core.registry.RegistryEventConsumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
public class Resilience4jConfig {

    @Bean
    public RegistryEventConsumer<CircuitBreaker> circuitBreakerRegistryEventConsumer() {
        return new RegistryEventConsumer<CircuitBreaker>() {
            @Override
            public void onEntryAdded(EntryAddedEvent<CircuitBreaker> entryAddedEvent) {
                entryAddedEvent.getEntry().getEventPublisher()
                        .onStateTransition(event -> log.info("CircuitBreaker {} transitioned from {} to {}",
                                event.getCircuitBreakerName(),
                                event.getStateTransition().getFromState(),
                                event.getStateTransition().getToState()))
                        .onError(event -> log.error("CircuitBreaker {} error: {}",
                                event.getCircuitBreakerName(),
                                event.getThrowable().getMessage()))
                        .onSuccess(event -> log.debug("CircuitBreaker {} success",
                                event.getCircuitBreakerName()))
                        .onCallNotPermitted(event -> log.warn("CircuitBreaker {} call not permitted",
                                event.getCircuitBreakerName()));
            }

            @Override
            public void onEntryRemoved(EntryRemovedEvent<CircuitBreaker> entryRemovedEvent) {
                log.info("CircuitBreaker {} removed", entryRemovedEvent.getEntry().getName());
            }

            @Override
            public void onEntryReplaced(EntryReplacedEvent<CircuitBreaker> entryReplacedEvent) {
                log.info("CircuitBreaker {} replaced", entryReplacedEvent.getNewEntry().getName());
            }
        };
    }
}