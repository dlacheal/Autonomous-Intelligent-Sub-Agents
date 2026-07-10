package com.aisa.sdk.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.function.Supplier;

@ApplicationScoped
public class AgentMetricsService {

    @Inject
    MeterRegistry meterRegistry;

    private Counter requestsCounter;
    private Counter errorsCounter;
    private Counter cacheHitsCounter;
    private Timer latencyTimer;

    @PostConstruct
    void init() {
        requestsCounter = Counter.builder("aisa_agent_requests_total")
                .description("Total number of requests processed by the agent")
                .register(meterRegistry);

        errorsCounter = Counter.builder("aisa_agent_errors_total")
                .description("Total number of errors encountered during request processing")
                .register(meterRegistry);

        cacheHitsCounter = Counter.builder("aisa_agent_cache_hits")
                .description("Total number of cache hits in the agent's caching layer")
                .register(meterRegistry);

        latencyTimer = Timer.builder("aisa_agent_latency")
                .description("Latency distribution of agent processing")
                .register(meterRegistry);
    }

    public void incrementRequests() {
        requestsCounter.increment();
    }

    public void incrementErrors() {
        errorsCounter.increment();
    }

    public void incrementCacheHits() {
        cacheHitsCounter.increment();
    }

    public void recordLatency(long durationMs) {
        latencyTimer.record(durationMs, java.util.concurrent.TimeUnit.MILLISECONDS);
    }

    public <T> T recordLatency(Supplier<T> action) {
        return latencyTimer.record(action);
    }

    public void recordLatency(Runnable action) {
        latencyTimer.record(action);
    }
}
