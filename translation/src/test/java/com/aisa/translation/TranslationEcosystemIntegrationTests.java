package com.aisa.translation;

import com.aisa.translation.agent.TranslationAgent;
import com.aisa.translation.model.ConsultaEvent;
import com.aisa.sdk.event.TranslationEvent;
import com.aisa.translation.service.CacheService;
import io.quarkus.test.junit.QuarkusTest;
import io.smallrye.mutiny.helpers.test.UniAssertSubscriber;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class TranslationEcosystemIntegrationTests {

    @Inject
    TranslationAgent translationAgent;

    @Inject
    CacheService cacheService;

    @Test
    void testRedisIntegration() {
        String testText = "integration test message";
        String testTranslation = "mensaje de prueba de integracion";
        
        // Put in cache
        cacheService.put(testText, testTranslation)
                .subscribe().withSubscriber(UniAssertSubscriber.create())
                .awaitItem(Duration.ofSeconds(5))
                .assertItem(true);
        
        // Get from cache
        cacheService.get(testText)
                .subscribe().withSubscriber(UniAssertSubscriber.create())
                .awaitItem(Duration.ofSeconds(5))
                .assertItem(testTranslation);
    }

    @Test
    void testTranslationAgentFlowWithCache() {
        String sessionId = "test-session-123456";
        ConsultaEvent event = ConsultaEvent.builder()
                .sessionId(sessionId)
                .mensaje("hola mundo")
                .build();
        
        TranslationEvent result = translationAgent.process(event)
                .subscribe().withSubscriber(UniAssertSubscriber.create())
                .awaitItem(Duration.ofSeconds(10))
                .getItem();
        
        assertNotNull(result);
        assertEquals(sessionId, result.getSessionId());
        assertEquals("hola mundo", result.getPreguntaOriginal());
        assertNotNull(result.getTraduccionES());
    }
}
