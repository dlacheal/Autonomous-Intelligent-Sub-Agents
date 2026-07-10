package com.aisa.sdk.config;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

@ConfigMapping(prefix = "aisa.agent")
public interface AgentConfig {
    @WithDefault("unknown-agent")
    String id();

    @WithDefault("aisa-unknown")
    String name();

    @WithDefault("1.0.0")
    String version();

    @WithDefault("generic")
    String type();
}
