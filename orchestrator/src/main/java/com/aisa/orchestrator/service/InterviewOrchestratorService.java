package com.aisa.orchestrator.service;

import com.aisa.orchestrator.model.ConsultaEvent;
import com.aisa.orchestrator.model.InterviewResponse;
import com.aisa.orchestrator.security.AuditLogger;
import com.aisa.orchestrator.security.InputValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * FASE 9 — Interview Orchestrator Service
 * Coordina en paralelo:
 * 1. TranslatorService (Gemini 2.0 Flash) → traducción EN→ES + respuesta EN
 * 2. RAG-CV (aisa-rag-cv:8083) → contexto del CV
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InterviewOrchestratorService {

    private final TranslatorService translatorService;
    private final InputValidator inputValidator;
    private final AuditLogger auditLogger;
    private final KafkaTemplate<String, String> kafkaTemplate;

    @Value("${aisa.rag.base-url:http://127.0.0.1:8083}")
    private String ragBaseUrl;

    @Value("${aisa.kafka.topics.respuesta}")
    private String topicRespuesta;

    private final WebClient webClient = WebClient.builder().build();

    /**
     * Flujo principal de entrevista:
     * Paraleliza llamada al RAG y llamada a Gemini para máxima velocidad
     */
    public InterviewResponse procesarPreguntaEntrevista(ConsultaEvent evento) {
        long inicio = System.currentTimeMillis();
        String sessionId = evento.getSessionId() != null
                ? evento.getSessionId()
                : UUID.randomUUID().toString();

        log.info("[AISA-INTERVIEW] Procesando pregunta sessionId={}", sessionId);

        // CAPA 1 — Validar input
        InputValidator.ValidationResult validation = inputValidator.validate(evento.getMensaje());
        if (!validation.valid()) {
            auditLogger.logValidationFailed(sessionId, evento.getOrigen(), validation.reason());
            throw new SecurityException(validation.reason());
        }

        // Ejecutar RAG y Gemini en PARALELO usando virtual threads (Java 21)
        CompletableFuture<String> ragFuture = CompletableFuture
                .supplyAsync(() -> consultarRAG(evento.getMensaje(), sessionId));

        // Mientras el RAG busca, hacer una primera traducción rápida sin contexto
        CompletableFuture<String> contextoFuture = ragFuture;

        // Esperar el contexto del CV
        String contextoCV;
        try {
            contextoCV = contextoFuture.get();
        } catch (Exception e) {
            log.warn("[AISA-INTERVIEW] RAG falló, usando contexto vacío: {}", e.getMessage());
            contextoCV = "No se encontró contexto específico en el CV.";
        }

        // Con el contexto del CV, llamar a Gemini para traducir Y generar respuesta
        auditLogger.logLlmRequest(sessionId, "interview-orchestrator", "AIVA", evento.getOrigen());

        TranslatorService.TranslationResult translation = translatorService.traducirYResponder(evento.getMensaje(),
                contextoCV);

        auditLogger.logLlmResponse(sessionId, "interview-orchestrator", "AIVA", "qwen2.5:7b");

        long tiempoTotal = System.currentTimeMillis() - inicio;

        InterviewResponse response = InterviewResponse.builder()
                .sessionId(sessionId)
                .preguntaOriginalEN(evento.getMensaje())
                .traduccionES(translation.traduccionES())
                .respuestaSugeridaEN(translation.respuestaSugeridaEN())
                .contextoCV(List.of(contextoCV))
                .modelo("qwen2.5:7b (traducción + RAG)")
                .tiempoMs(tiempoTotal)
                .timestamp(System.currentTimeMillis())
                .build();

        log.info("[AISA-INTERVIEW] Completado en {}ms sessionId={}", tiempoTotal, sessionId);
        return response;
    }

    /**
     * Flujo reactivo/streaming (Fase 9 optimizada)
     * Retorna Flux de ServerSentEvents en formato JSON.
     */
    public Flux<ServerSentEvent<String>> procesarPreguntaStream(ConsultaEvent evento) {
        long inicio = System.currentTimeMillis();
        String sessionId = evento.getSessionId() != null
                ? evento.getSessionId()
                : UUID.randomUUID().toString();

        log.info("[AISA-INTERVIEW-STREAM] Procesando pregunta en streaming, sessionId={}", sessionId);

        // CAPA 1 — Validar input
        InputValidator.ValidationResult validation = inputValidator.validate(evento.getMensaje());
        if (!validation.valid()) {
            auditLogger.logValidationFailed(sessionId, evento.getOrigen(), validation.reason());
            return Flux.just(ServerSentEvent.<String>builder()
                    .event("error")
                    .data("{\"error\":\"" + escapeJson(validation.reason()) + "\"}")
                    .build());
        }

        // 1. Traducción rápida en paralelo (sin RAG)
        CompletableFuture<String> translationFuture = CompletableFuture.supplyAsync(() -> {
            try {
                return translatorService.traducir(evento.getMensaje());
            } catch (Exception e) {
                log.error("[AISA-INTERVIEW-STREAM] Error en traducción rápida: {}", e.getMessage());
                return "[Error al traducir la pregunta]";
            }
        });

        // 2. Consulta RAG en paralelo
        CompletableFuture<String> ragFuture = CompletableFuture.supplyAsync(() -> {
            return consultarRAG(evento.getMensaje(), sessionId);
        });

        return Flux.create(emitter -> {
            try {
                // Emitir traducción en cuanto esté lista
                String traduccionES = translationFuture.join();
                emitter.next(ServerSentEvent.<String>builder()
                        .event("translation")
                        .data("{\"translation\":\"" + escapeJson(traduccionES) + "\"}")
                        .build());

                // Obtener contexto RAG
                String contextoCV = ragFuture.join();
                emitter.next(ServerSentEvent.<String>builder()
                        .event("context")
                        .data("{\"context\":\"" + escapeJson(contextoCV) + "\"}")
                        .build());

                // Generar y transmitir respuesta por stream
                auditLogger.logLlmRequest(sessionId, "interview-orchestrator-stream", "AIVA", evento.getOrigen());

                translatorService.generarRespuestaStream(evento.getMensaje(), contextoCV)
                        .doOnNext(chunk -> {
                            emitter.next(ServerSentEvent.<String>builder()
                                    .event("chunk")
                                    .data("{\"chunk\":\"" + escapeJson(chunk) + "\"}")
                                    .build());
                        })
                        .doOnError(err -> {
                            log.error("[AISA-INTERVIEW-STREAM] Error en streaming de Ollama: {}. Enviando fallback.", err.getMessage());
                            String fallbackResponse = " [I'm sorry, I am currently unable to generate a suggested response. Please refer to my CV details or try again.]";
                            emitter.next(ServerSentEvent.<String>builder()
                                    .event("chunk")
                                    .data("{\"chunk\":\"" + escapeJson(fallbackResponse) + "\"}")
                                    .build());
                            emitter.next(ServerSentEvent.<String>builder()
                                    .event("done")
                                    .data("{\"elapsedMs\":" + (System.currentTimeMillis() - inicio) + "}")
                                    .build());
                            emitter.complete();
                        })
                        .doOnComplete(() -> {
                            auditLogger.logLlmResponse(sessionId, "interview-orchestrator-stream", "AIVA", "qwen2.5:7b");
                            long tiempoTotal = System.currentTimeMillis() - inicio;
                            emitter.next(ServerSentEvent.<String>builder()
                                    .event("done")
                                    .data("{\"elapsedMs\":" + tiempoTotal + "}")
                                    .build());
                            emitter.complete();
                        })
                        .subscribe();

            } catch (Exception e) {
                log.error("[AISA-INTERVIEW-STREAM] Error en flujo de streaming: {}. Enviando fallback.", e.getMessage());
                String fallbackResponse = " [I'm sorry, I am currently unable to generate a suggested response. Please refer to my CV details or try again.]";
                emitter.next(ServerSentEvent.<String>builder()
                        .event("chunk")
                        .data("{\"chunk\":\"" + escapeJson(fallbackResponse) + "\"}")
                        .build());
                emitter.next(ServerSentEvent.<String>builder()
                        .event("done")
                        .data("{\"elapsedMs\":" + (System.currentTimeMillis() - inicio) + "}")
                        .build());
                emitter.complete();
            }
        });
    }

    /**
     * Consulta al sub-agente RAG-CV para obtener contexto del CV
     */
    private String consultarRAG(String pregunta, String sessionId) {
        try {
            log.info("[AISA-INTERVIEW] Consultando RAG para sessionId={}", sessionId);

            var ragRequest = new RagRequest(pregunta, 5, 0.1);

            var ragResponse = webClient.post()
                    .uri(ragBaseUrl + "/api/rag/query")
                    .header("Content-Type", "application/json")
                    .bodyValue(ragRequest)
                    .retrieve()
                    .bodyToMono(RagResponse.class)
                    .block();

            if (ragResponse != null && ragResponse.combinedContext() != null 
                    && !ragResponse.combinedContext().isBlank()) {
                log.info("[AISA-INTERVIEW] RAG recuperado con éxito ({} caracteres)", 
                        ragResponse.combinedContext().length());
                return ragResponse.combinedContext();
            }

            log.warn("[AISA-INTERVIEW] RAG no encontró fragmentos relevantes");
            return "No se encontró contexto específico en el CV para esta pregunta.";

        } catch (Exception e) {
            log.error("[AISA-INTERVIEW] Error consultando RAG: {}", e.getMessage());
            return "Error al consultar el CV. Responde basándote en tu experiencia general.";
        }
    }

    /**
     * Escapa caracteres especiales para asegurar que el string sea JSON válido
     */
    private String escapeJson(String raw) {
        if (raw == null) return "";
        return raw.replace("\\", "\\\\")
                  .replace("\"", "\\\"")
                  .replace("\b", "\\b")
                  .replace("\f", "\\f")
                  .replace("\n", "\\n")
                  .replace("\r", "\\r")
                  .replace("\t", "\\t");
    }

    // Records para comunicación con aisa-rag-cv (Alineados con RagQueryResponse)
    record RagRequest(String query, int topK, double threshold) {
    }

    record RagResponse(String query, java.util.List<String> contextSnippets, String combinedContext) {
    }
}