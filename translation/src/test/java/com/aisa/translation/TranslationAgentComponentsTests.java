package com.aisa.translation;

import com.aisa.translation.agent.LanguageDetector;
import com.aisa.translation.agent.TranslationPolicy;
import com.aisa.translation.agent.TranslationReasoner;
import com.aisa.translation.service.TranslationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class TranslationAgentComponentsTests {

    private TranslationService translationService;
    private LanguageDetector languageDetector;
    private TranslationReasoner translationReasoner;
    private TranslationPolicy translationPolicy;

    @BeforeEach
    void setUp() {
        translationService = Mockito.mock(TranslationService.class);
        languageDetector = new LanguageDetector(translationService);
        translationReasoner = new TranslationReasoner();
        translationPolicy = new TranslationPolicy();
    }

    @Test
    void testLanguageDetectionHeuristicES() {
        // Obvious Spanish sentence triggers the heuristics
        String text = "¿Qué experiencia tienes con Kafka y de qué forma la aplicas en sistemas?";
        String lang = languageDetector.detectLanguage(text);
        assertEquals("ES", lang);
    }

    @Test
    void testLanguageDetectionLLMFallbackEN() {
        // Doesn't trigger Spanish heuristic markers
        String text = "What is your background?";
        when(translationService.callModel(anyString())).thenReturn("EN");
        
        String lang = languageDetector.detectLanguage(text);
        assertEquals("EN", lang);
    }

    @Test
    void testReasonerFlowENtoES() {
        String text = "Do you have microservices experience?";
        TranslationReasoner.ReasonedFlow flow = translationReasoner.reason(text, "EN");
        
        assertEquals("EN", flow.sourceLang());
        assertEquals("ES", flow.targetLang());
        assertEquals("TECHNICAL", flow.domain());
    }

    @Test
    void testReasonerFlowEStoEN() {
        String text = "Hablame sobre tu experiencia bancaria.";
        TranslationReasoner.ReasonedFlow flow = translationReasoner.reason(text, "ES");
        
        assertEquals("ES", flow.sourceLang());
        assertEquals("EN", flow.targetLang());
        assertEquals("BANKING", flow.domain());
    }

    @Test
    void testPolicySanitizationAndFallback() {
        String hugeText = "a".repeat(1500);
        String sanitized = translationPolicy.sanitizeInput(hugeText);
        assertEquals(1000, sanitized.length());

        String original = "Hello";
        String fallback = translationPolicy.enforceFallback(original, null);
        assertEquals("[Fallback] Hello", fallback);
        
        String normal = translationPolicy.enforceFallback(original, "Hola");
        assertEquals("Hola", normal);
    }
}
