package com.aisa.rag.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import jakarta.annotation.PostConstruct;

@Slf4j
@Configuration
public class VectorStoreConfig {

    private final JdbcTemplate jdbcTemplate;

    public VectorStoreConfig(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @PostConstruct
    public void init() {
        try {
            log.info("[AISA] Enabling PGVector extension if not exists...");
            jdbcTemplate.execute("CREATE EXTENSION IF NOT EXISTS vector;");
            log.info("[AISA] PGVector extension initialized successfully.");
        } catch (Exception e) {
            log.warn("[AISA] Error enabling pgvector extension (might already exist or permission issue): {}", e.getMessage());
        }
    }
}
