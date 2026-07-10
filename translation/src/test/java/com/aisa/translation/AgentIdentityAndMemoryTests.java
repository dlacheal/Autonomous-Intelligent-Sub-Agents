package com.aisa.translation;

import com.aisa.sdk.identity.AgentIdentityProvider;
import com.aisa.sdk.memory.MemoryEntry;
import com.aisa.sdk.memory.AgentMemoryService;
import com.aisa.translation.service.PromptBuilderService;
import com.aisa.sdk.capability.CapabilityResource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class AgentIdentityAndMemoryTests {

    @Inject
    AgentIdentityProvider identityProvider;

    @Inject
    AgentMemoryService memoryService;

    @Inject
    PromptBuilderService promptBuilderService;

    @Inject
    CapabilityResource capabilityResource;

    @Test
    void testAgentIdentityLoading() {
        assertNotNull(identityProvider);
        var agentIdentity = identityProvider.getIdentity();
        assertNotNull(agentIdentity);
        assertEquals("translation-agent-01", agentIdentity.agentId());
        assertEquals("translation-agent", agentIdentity.name());
        assertEquals("translation", agentIdentity.type());
        assertEquals("1.0.0", agentIdentity.version());
        assertTrue(agentIdentity.capabilities().contains("translate-en-es"));
    }

    @Test
    void testCapabilityEndpoint() {
        assertNotNull(capabilityResource);
        var response = capabilityResource.getCapabilities();
        assertNotNull(response);
        assertEquals("translation-agent", response.name());
        assertTrue(response.capabilities().contains("translate-en-es"));
        assertTrue(response.capabilities().contains("translate-es-en"));
        assertTrue(response.capabilities().contains("semantic-normalization"));
    }

    @Test
    void testPromptBuilderWithMemory() {
        MemoryEntry entry1 = new MemoryEntry(
                "user", "hello", java.time.Instant.now()
        );
        MemoryEntry entry2 = new MemoryEntry(
                "assistant", "hola", java.time.Instant.now()
        );

        String prompt = promptBuilderService.buildTranslationPrompt(
                "test", "EN", "ES", "TECHNICAL", List.of(entry1, entry2)
        );

        assertNotNull(prompt);
        assertTrue(prompt.contains("EPISODIC MEMORY"));
        assertTrue(prompt.contains("hello"));
        assertTrue(prompt.contains("hola"));
    }

    @Test
    void testAgentMemoryStorageAndRetrieval() {
        String sessionId = "test-session-memory-999";
        MemoryEntry entry1 = new MemoryEntry(
                "user", "test message", java.time.Instant.now()
        );
        MemoryEntry entry2 = new MemoryEntry(
                "assistant", "mensaje de prueba", java.time.Instant.now()
        );

        // Clear memory first
        memoryService.clear(sessionId);

        // Save memory
        memoryService.save(sessionId, entry1);
        memoryService.save(sessionId, entry2);

        // Retrieve memory
        List<MemoryEntry> history = memoryService.retrieve(sessionId);

        assertNotNull(history);
        assertEquals(2, history.size());
        assertEquals("user", history.get(0).role());
        assertEquals("test message", history.get(0).content());
        assertEquals("assistant", history.get(1).role());
        assertEquals("mensaje de prueba", history.get(1).content());
    }
}
