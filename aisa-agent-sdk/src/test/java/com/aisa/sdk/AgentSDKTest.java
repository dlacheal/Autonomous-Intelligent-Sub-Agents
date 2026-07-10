package com.aisa.sdk;

import com.aisa.sdk.event.*;
import com.aisa.sdk.identity.AgentIdentity;
import com.aisa.sdk.identity.AgentIdentityProvider;
import com.aisa.sdk.heartbeat.HeartbeatEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class AgentSDKTest {

    @Inject
    AgentIdentityProvider identityProvider;

    @Inject
    ObjectMapper objectMapper;

    @Test
    void testIdentityProviderDefaultValues() {
        assertNotNull(identityProvider);
        AgentIdentity identity = identityProvider.getIdentity();
        assertNotNull(identity);
        assertEquals("unknown-agent", identity.agentId());
        assertEquals("translation-agent", identity.name());
        assertEquals("2.0.0", identity.version());
        assertEquals("generic", identity.type());
        assertTrue(identity.capabilities().isEmpty());
    }

    @Test
    void testEventSerialization() throws Exception {
        Instant now = Instant.now();
        TranslationEvent translationEvent = new TranslationEvent(
                "evt-123",
                "corr-456",
                "sess-789",
                "test-agent",
                now,
                "Hello World",
                "Hola Mundo"
        );

        String json = objectMapper.writeValueAsString(translationEvent);
        assertNotNull(json);
        assertTrue(json.contains("\"eventId\":\"evt-123\""));
        assertTrue(json.contains("\"correlationId\":\"corr-456\""));
        assertTrue(json.contains("\"sessionId\":\"sess-789\""));
        assertTrue(json.contains("\"sourceAgent\":\"test-agent\""));
        assertTrue(json.contains("\"preguntaOriginal\":\"Hello World\""));
        assertTrue(json.contains("\"traduccionES\":\"Hola Mundo\""));

        TranslationEvent deserialized = objectMapper.readValue(json, TranslationEvent.class);
        assertEquals("evt-123", deserialized.getEventId());
        assertEquals("corr-456", deserialized.getCorrelationId());
        assertEquals("sess-789", deserialized.getSessionId());
        assertEquals("test-agent", deserialized.getSourceAgent());
        assertEquals(now, deserialized.getTimestamp());
        assertEquals("Hello World", deserialized.getPreguntaOriginal());
        assertEquals("Hola Mundo", deserialized.getTraduccionES());
    }

    @Test
    void testHeartbeatEventSerialization() throws Exception {
        HeartbeatEvent heartbeatEvent = new HeartbeatEvent(
                "agent-abc",
                "UP",
                42,
                150,
                0.15
        );

        String json = objectMapper.writeValueAsString(heartbeatEvent);
        assertNotNull(json);
        assertTrue(json.contains("\"agentId\":\"agent-abc\""));
        assertTrue(json.contains("\"status\":\"UP\""));
        assertTrue(json.contains("\"latencyMs\":42"));
        assertTrue(json.contains("\"memoryUsage\":150"));
        assertTrue(json.contains("\"cpuUsage\":0.15"));
    }
}
