package com.aisa.sdk.memory;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.redis.datasource.RedisDataSource;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class AgentMemoryService {

    private static final Logger LOG = Logger.getLogger(AgentMemoryService.class);
    private static final String KEY_PREFIX = "aisa:agent:memory:";

    @Inject
    RedisDataSource redisDataSource;

    @Inject
    ObjectMapper objectMapper;

    private String buildKey(String sessionId) {
        return KEY_PREFIX + sessionId;
    }

    public void save(String sessionId, MemoryEntry entry) {
        try {
            String json = objectMapper.writeValueAsString(entry);
            String key = buildKey(sessionId);
            redisDataSource.list(String.class).rpush(key, json);
            LOG.debugf("Saved memory entry for sessionId %s", sessionId);
        } catch (Exception e) {
            LOG.errorf(e, "Failed to save memory entry for sessionId %s", sessionId);
            throw new RuntimeException("Memory save failed", e);
        }
    }

    public List<MemoryEntry> retrieve(String sessionId) {
        try {
            String key = buildKey(sessionId);
            List<String> list = redisDataSource.list(String.class).lrange(key, 0, -1);
            List<MemoryEntry> entries = new ArrayList<>();
            if (list != null) {
                for (String json : list) {
                    entries.add(objectMapper.readValue(json, MemoryEntry.class));
                }
            }
            return entries;
        } catch (Exception e) {
            LOG.errorf(e, "Failed to retrieve memory for sessionId %s", sessionId);
            throw new RuntimeException("Memory retrieval failed", e);
        }
    }

    public void clear(String sessionId) {
        try {
            String key = buildKey(sessionId);
            redisDataSource.key().del(key);
            LOG.debugf("Cleared memory for sessionId %s", sessionId);
        } catch (Exception e) {
            LOG.errorf(e, "Failed to clear memory for sessionId %s", sessionId);
            throw new RuntimeException("Memory clear failed", e);
        }
    }

    public void truncate(String sessionId, int maxEntries) {
        try {
            String key = buildKey(sessionId);
            redisDataSource.list(String.class).ltrim(key, -maxEntries, -1);
            LOG.debugf("Truncated memory for sessionId %s to max %d entries", sessionId, maxEntries);
        } catch (Exception e) {
            LOG.errorf(e, "Failed to truncate memory for sessionId %s", sessionId);
            throw new RuntimeException("Memory truncate failed", e);
        }
    }
}
