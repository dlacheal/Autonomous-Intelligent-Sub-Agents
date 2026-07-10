package com.aisa.sdk.config;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

@ConfigMapping(prefix = "redis")
public interface RedisConfig {
    @WithDefault("redis://127.0.0.1:6379")
    String hosts();
}
