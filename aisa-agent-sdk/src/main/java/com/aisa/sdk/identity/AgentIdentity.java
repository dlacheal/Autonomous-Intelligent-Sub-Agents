package com.aisa.sdk.identity;

import java.util.List;

public record AgentIdentity(
        String agentId,
        String name,
        String version,
        String type,
        List<String> capabilities
) {}
