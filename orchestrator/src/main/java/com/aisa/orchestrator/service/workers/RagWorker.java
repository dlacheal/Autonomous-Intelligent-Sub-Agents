package com.aisa.orchestrator.service.workers;

import com.aisa.orchestrator.model.ConsultaEvent;
import com.aisa.orchestrator.model.RagEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

@Slf4j
@Component
@RequiredArgsConstructor
public class RagWorker {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Value("${aisa.rag.base-url:http://127.0.0.1:8083}")
    private String ragBaseUrl;

    @Value("${aisa.kafka.topics.rag:aisa.rag}")
    private String topicRag;

    private final WebClient webClient = WebClient.builder().build();

    @KafkaListener(
            topics = "${aisa.kafka.topics.consulta:aisa.consulta}",
            groupId = "aisa-rag-worker-group"
    )
    public void consumeConsulta(String message) {
        try {
            ConsultaEvent event = objectMapper.readValue(message, ConsultaEvent.class);
            String sessionId = event.getSessionId();
            String pregunta = event.getMensaje();

            log.info("[AISA-RAG-WORKER] Consultando RAG para sessionId={}", sessionId);

            String contextoCV;
            try {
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
                    contextoCV = ragResponse.combinedContext();
                    log.info("[AISA-RAG-WORKER] RAG recuperado con éxito ({} caracteres) para sessionId={}", 
                            contextoCV.length(), sessionId);
                } else {
                    log.warn("[AISA-RAG-WORKER] RAG no encontró fragmentos relevantes para sessionId={}", sessionId);
                    contextoCV = "No se encontró contexto específico en el CV para esta pregunta.";
                }
            } catch (Exception e) {
                log.error("[AISA-RAG-WORKER-FALLBACK] Error consultando RAG para sessionId={}: {}. Usando fallback.", 
                        sessionId, e.getMessage());
                contextoCV = "Error al consultar el CV. Responde basándote en tu experiencia general.";
            }

            RagEvent ragEvent = RagEvent.builder()
                    .sessionId(sessionId)
                    .contextoCV(contextoCV)
                    .timestamp(System.currentTimeMillis())
                    .build();
            kafkaTemplate.send(topicRag, sessionId, objectMapper.writeValueAsString(ragEvent));
        } catch (Exception e) {
            log.error("[AISA-RAG-WORKER] Error procesando consulta en rag worker: {}", e.getMessage());
        }
    }

    record RagRequest(String query, int topK, double threshold) {}
    record RagResponse(String query, java.util.List<String> contextSnippets, String combinedContext) {}
}
