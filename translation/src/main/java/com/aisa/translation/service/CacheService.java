package com.aisa.translation.service;

import io.quarkus.redis.datasource.ReactiveRedisDataSource;
import io.quarkus.redis.datasource.value.ReactiveValueCommands;
import io.quarkus.redis.datasource.value.SetArgs;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.extern.slf4j.Slf4j;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;

@Slf4j
@ApplicationScoped
public class CacheService {

    private final ReactiveValueCommands<String, String> stringCommands;
    private static final String KEY_PREFIX = "aisa:translation:cache:";
    private static final Duration CACHE_TTL = Duration.ofDays(7);

    public CacheService(ReactiveRedisDataSource reactiveDataSource) {
        this.stringCommands = reactiveDataSource.value(String.class);
    }

    public Uni<String> get(String text) {
        String key = buildKey(text);
        return stringCommands.get(key)
                .invoke(val -> {
                    if (val != null) {
                        log.info("[CACHE] Hit for query (hash: {})", key.substring(KEY_PREFIX.length()));
                    }
                })
                .onFailure().invoke(err -> log.error("[CACHE] Error getting key: {}", err.getMessage()));
    }

    public Uni<Boolean> put(String text, String translated) {
        String key = buildKey(text);
        return stringCommands.set(key, translated, new SetArgs().ex(CACHE_TTL))
                .replaceWith(true)
                .invoke(success -> log.info("[CACHE] Set translation for query (hash: {}, success: {})", key.substring(KEY_PREFIX.length()), success))
                .onFailure().invoke(err -> log.error("[CACHE] Error setting key: {}", err.getMessage()))
                .onFailure().recoverWithItem(false);
    }

    private String buildKey(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(text.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return KEY_PREFIX + hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            log.warn("[CACHE] SHA-256 not available, using hashCode for key");
            return KEY_PREFIX + text.hashCode();
        }
    }
}
