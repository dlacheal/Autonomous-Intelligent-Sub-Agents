package com.aisa.sdk.heartbeat;

public record HeartbeatEvent(
        String agentId,
        String status,
        long latencyMs,
        long memoryUsage,
        double cpuUsage
) {}
