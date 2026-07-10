package com.aisa.orchestrator.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import org.springframework.cache.annotation.Cacheable;
import reactor.core.publisher.Flux;

/**
 * FASE 9 — Agente Traductor
 * Traduce preguntas EN -> ES y genera respuestas EN sugeridas
 * usando el LLM y el contexto del CV del candidato.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TranslatorService {

    private final ChatClient chatClient;

    /**
     * Traduce la pregunta del entrevistador EN → ES
     */
    @Cacheable(value = "traducciones", key = "#textoEN", unless = "#result == null")
    public String traducir(String textoEN) {
        log.info("[AISA-TRADUCTOR] Traduciendo pregunta (no-cached): {}", textoEN.substring(0, Math.min(80, textoEN.length())));

        String prompt = """
                Translate this interview question to natural Spanish. Return ONLY the translation, nothing else:
                %s
                """.formatted(textoEN);

        try {
            String traduccion = chatClient.prompt()
                    .user(prompt)
                    .call()
                    .content();

            log.info("[AISA-TRADUCTOR] Traducción: {}", traduccion);
            return traduccion.trim();
        } catch (Exception e) {
            log.error("[AISA-TRADUCTOR-FALLBACK] Error al invocar LLM para traducción: {}. Usando fallback.", e.getMessage());
            return "[Traducción no disponible] " + textoEN;
        }
    }

    /**
     * Genera respuesta sugerida en inglés basada en el contexto del CV
     */
    public String generarRespuestaEN(String preguntaEN, String contextoCV) {
        log.info("[AISA-TRADUCTOR] Generando respuesta sugerida para: {}",
                preguntaEN.substring(0, Math.min(80, preguntaEN.length())));

        String prompt = """
                You are an interview candidate. Answer this question in English based strictly on your CV context.
                Keep it professional, natural, and concise (2-3 sentences). Speak in the first person ("I...").
                If the CV context is empty or has no info, politely state you did not work directly with it.
                
                CV Context:
                %s
                
                Interview Question: %s
                
                Answer:""".formatted(contextoCV, preguntaEN);

        String respuesta = chatClient.prompt()
                .user(prompt)
                .call()
                .content();

        log.info("[AISA-TRADUCTOR] Respuesta generada: {} chars", respuesta.length());
        return respuesta.trim();
    }

    /**
     * Genera respuesta sugerida en inglés (Streaming / Reactivo)
     */
    public Flux<String> generarRespuestaStream(String preguntaEN, String contextoCV) {
        log.info("[AISA-TRADUCTOR-STREAM] Iniciando generación de respuesta para: {}",
                preguntaEN.substring(0, Math.min(80, preguntaEN.length())));

        String prompt = """
                You are an interview candidate. Answer this question in English based strictly on your CV context.
                Keep it professional, natural, and concise (2-3 sentences). Speak in the first person ("I...").
                If the CV context is empty or has no info, politely state you did not work directly with it.
                
                CV Context:
                %s
                
                Interview Question: %s
                
                Answer:""".formatted(contextoCV, preguntaEN);

        return chatClient.prompt()
                .user(prompt)
                .stream()
                .content();
    }

    /**
     * Método combinado: en un solo call de Gemini
     * traduce la pregunta Y genera la respuesta sugerida
     * Más eficiente para tiempo real
     */
    public TranslationResult traducirYResponder(String preguntaEN, String contextoCV) {
        long inicio = System.currentTimeMillis();

        String prompt = """
                You are a professional interview assistant. Given an interview question in English and a candidate's CV context,
                provide two outputs separated by the delimiter "---RESPUESTA---":

                1. First: translate the question to Spanish (natural, conversational Spanish)
                2. Second: a ready-to-say English answer for the candidate (2-4 sentences, first person, based STRICTLY on the CV). If the CV context is empty, says that no context was found, or does not contain information to answer the question, the candidate should politely state that they did not work with that specific technology or project at that company, rather than inventing or hallucinating details (e.g., "In my role at [Company], I didn't work directly with [Technology], but I do have experience with...").

                CV Context:
                %s

                Interview question: %s

                Format your response EXACTLY like this:
                <translation>Spanish translation here</translation>
                ---RESPUESTA---
                <answer>English answer ready to say here</answer>
                """
                .formatted(contextoCV, preguntaEN);

        String resultado = chatClient.prompt()
                .user(prompt)
                .call()
                .content();

        long tiempoMs = System.currentTimeMillis() - inicio;
        log.info("[AISA-TRADUCTOR] Call combinado completado en {}ms", tiempoMs);

        return parsearResultado(resultado, preguntaEN, tiempoMs);
    }

    private TranslationResult parsearResultado(String resultado, String preguntaOriginal, long tiempoMs) {
        try {
            // Intentar con tags XML primero
            if (resultado.contains("<translation>") && resultado.contains("<answer>")) {
                String traduccion = extraerTag(resultado, "translation");
                String respuesta = extraerTag(resultado, "answer");
                return new TranslationResult(traduccion, respuesta, tiempoMs);
            }

            // Fallback: separar por ---RESPUESTA---
            if (resultado.contains("---RESPUESTA---")) {
                String[] partes = resultado.split("---RESPUESTA---");
                String traduccion = partes[0].trim();
                String respuesta = partes.length > 1 ? partes[1].trim() : "";
                return new TranslationResult(traduccion, respuesta, tiempoMs);
            }

            // Sin delimitador: todo es traducción
            return new TranslationResult(resultado.trim(), "", tiempoMs);

        } catch (Exception e) {
            log.error("[AISA-TRADUCTOR] Error parseando resultado: {}", e.getMessage());
            return new TranslationResult(resultado, "", tiempoMs);
        }
    }

    private String extraerTag(String texto, String tag) {
        String inicio = "<" + tag + ">";
        String fin = "</" + tag + ">";
        int idxInicio = texto.indexOf(inicio);
        int idxFin = texto.indexOf(fin);

        if (idxInicio >= 0 && idxFin >= 0) {
            return texto.substring(idxInicio + inicio.length(), idxFin).trim();
        }
        return texto.trim();
    }

    public record TranslationResult(
            String traduccionES,
            String respuestaSugeridaEN,
            long tiempoMs) {
    }
}