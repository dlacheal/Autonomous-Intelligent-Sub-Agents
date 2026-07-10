package com.aisa.orchestrator.agent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

/**
 * FASE 10 — Agente Cognitivo de Traducción (TranslationAgent)
 * Especializado en traducir preguntas de entrevistas técnicas de inglés a español,
 * aplicando post-procesamiento para garantizar respuestas limpias y naturales.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TranslationAgent {

    private final ChatClient chatClient;

    /**
     * Traduce una pregunta de inglés a español natural de TI.
     */
    @Cacheable(value = "traducciones", key = "#text", unless = "#result == null")
    public String translate(String text) {
        log.info("[TranslationAgent] Traduciendo pregunta: '{}'", text);

        String systemPrompt = """
                Eres un traductor experto en tecnología, desarrollo de software e inglés técnico de TI.
                Tu tarea es traducir la pregunta del entrevistador en inglés al español de forma muy natural, profesional y adaptada a la jerga de desarrollo de software en España y Latinoamérica.
                Por ejemplo, traduce "experience with microservices" como "experiencia con microservicios".
                NO agregues ningún comentario de introducción ni de cierre, devuelve ÚNICAMENTE la traducción limpia.
                """;

        try {
            String translation = chatClient.prompt()
                    .system(systemPrompt)
                    .user(text)
                    .call()
                    .content();

            if (translation == null || translation.isBlank()) {
                throw new IllegalStateException("La respuesta del modelo de traducción está vacía");
            }

            // Post-procesamiento y limpieza del texto
            String cleaned = cleanTranslation(translation);
            log.info("[TranslationAgent] Traducción exitosa: '{}'", cleaned);
            return cleaned;
        } catch (Exception e) {
            log.error("[TranslationAgent-FALLBACK] Error al traducir con LLM: {}. Aplicando fallback de texto original.", e.getMessage());
            return "[Traducción no disponible] " + text;
        }
    }

    private String cleanTranslation(String raw) {
        if (raw == null) return "";
        String cleaned = raw.trim();
        if (cleaned.startsWith("\"") && cleaned.endsWith("\"")) {
            cleaned = cleaned.substring(1, cleaned.length() - 1).trim();
        }
        if (cleaned.startsWith("«") && cleaned.endsWith("»")) {
            cleaned = cleaned.substring(1, cleaned.length() - 1).trim();
        }
        return cleaned;
    }
}
