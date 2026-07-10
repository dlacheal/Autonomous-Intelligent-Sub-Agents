package com.aisa.sdk.base;

import com.aisa.sdk.identity.AgentIdentity;
import com.aisa.sdk.identity.AgentIdentityProvider;
import com.aisa.sdk.memory.AgentMemoryService;
import com.aisa.sdk.metrics.AgentMetricsService;
import com.aisa.sdk.heartbeat.AgentHeartbeatService;
import com.aisa.sdk.security.AgentSecurityPolicy;
import com.aisa.sdk.event.AgentEvent;
import io.smallrye.mutiny.Uni;
import jakarta.annotation.PostConstruct;
import jakarta.inject.Inject;

public abstract class BaseAisaAgent {

    @Inject
    protected AgentIdentityProvider identityProvider;

    protected AgentIdentity identity;

    @Inject
    protected AgentMemoryService memory;

    @Inject
    protected AgentMetricsService metrics;

    @Inject
    protected AgentHeartbeatService heartbeat;

    @Inject
    protected AgentSecurityPolicy security;

    @PostConstruct
    protected void initBase() {
        if (identityProvider != null) {
            this.identity = identityProvider.getIdentity();
        }
    }

    public abstract Uni<Void> process(AgentEvent event);
}
