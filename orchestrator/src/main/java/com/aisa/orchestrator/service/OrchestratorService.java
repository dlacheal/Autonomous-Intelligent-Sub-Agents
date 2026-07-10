package com.aisa.orchestrator.service;

import com.aisa.orchestrator.model.ConsultaEvent;
import com.aisa.orchestrator.model.RespuestaEvent;
import com.aisa.orchestrator.security.AuditLogger;
import com.aisa.orchestrator.security.InputValidator;
import com.aisa.orchestrator.security.ToolSandbox;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import org.springframework.web.client.RestClient;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrchestratorService {

    private final ChatClient chatClient;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final InputValidator inputValidator;
    private final ToolSandbox toolSandbox;
    private final AuditLogger auditLogger;

    @Value("${aisa.kafka.topics.respuesta}")
    private String topicRespuesta;

    @Value("${spring.ai.ollama.chat.model}")
    private String modelo;

    @Value("${aisa.services.rag-url:http://127.0.0.1:8083}")
    private String ragUrl;

    private final RestClient restClient = RestClient.builder()
            .requestFactory(new org.springframework.http.client.SimpleClientHttpRequestFactory() {{
                setConnectTimeout(15000);
                setReadTimeout(60000);
            }})
            .build();

    /**
     * Consumer Kafka — con las 4 capas de seguridad aplicadas
     */
    // @KafkaListener(topics = "${aisa.kafka.topics.consulta}", groupId = "${spring.kafka.consumer.group-id}")
    public void procesarConsulta(String mensaje) {
        String sessionId = "kafka-" + UUID.randomUUID();
        try {
            ConsultaEvent evento = objectMapper.readValue(mensaje, ConsultaEvent.class);
            sessionId = evento.getSessionId();

            auditLogger.log(AuditLogger.AuditEvent.REQUEST_RECEIVED,
                    sessionId, "kafka-consumer", "AGENT", evento.getOrigen(), "Consulta recibida via Kafka", true);

            // CAPA 1 — Validar input
            InputValidator.ValidationResult validation = inputValidator.validate(evento.getMensaje());
            if (!validation.valid()) {
                auditLogger.logValidationFailed(sessionId, evento.getOrigen(), validation.reason());
                log.warn("[AISA] Consulta rechazada: {}", validation.reason());
                return;
            }

            // CAPA 3 — Sandbox
            ToolSandbox.SandboxResult sandbox = toolSandbox.validateOrigen(evento.getOrigen());
            if (!sandbox.allowed()) {
                auditLogger.logSandboxDenied(sessionId, "AGENT", evento.getOrigen(), sandbox.reason());
                return;
            }

            // CAPA 4 — Audit LLM request
            auditLogger.logLlmRequest(sessionId, "kafka-consumer", "AGENT", evento.getOrigen());

            // Obtener contexto RAG del CV
            String promptUsuario = evento.getMensaje();
            String context = obtenerContextoRag(evento.getMensaje());
            if (context != null && !context.isBlank()) {
                promptUsuario = "Contexto del CV del candidato:\n" + context + "\n\nPregunta del entrevistador: " + evento.getMensaje();
            }

            // Llamar a Ollama
            String respuestaTexto = chatClient.prompt()
                    .user(promptUsuario)
                    .call()
                    .content();

            auditLogger.logLlmResponse(sessionId, "kafka-consumer", "AGENT", modelo);

            // Publicar respuesta
            RespuestaEvent respuesta = RespuestaEvent.builder()
                    .id(UUID.randomUUID().toString())
                    .sessionId(sessionId)
                    .respuesta(respuestaTexto)
                    .modelo(modelo)
                    .origen("aisa-orchestrator")
                    .timestamp(System.currentTimeMillis())
                    .build();

            kafkaTemplate.send(topicRespuesta, sessionId,
                    objectMapper.writeValueAsString(respuesta));

            auditLogger.log(AuditLogger.AuditEvent.RESPONSE_PUBLISHED,
                    sessionId, "kafka-consumer", "AGENT", evento.getOrigen(),
                    "Respuesta publicada en " + topicRespuesta, true);

        } catch (Exception e) {
            log.error("[AISA] Error procesando consulta Kafka: {}", e.getMessage(), e);
            auditLogger.log(AuditLogger.AuditEvent.ERROR,
                    sessionId, "kafka-consumer", "AGENT", "kafka", e.getMessage(), false);
        }
    }

    /**
     * Procesamiento directo REST — con las 4 capas aplicadas
     */
    public RespuestaEvent procesarDirecto(ConsultaEvent evento, String subject, String role) {

        auditLogger.log(AuditLogger.AuditEvent.REQUEST_RECEIVED,
                evento.getSessionId(), subject, role, evento.getOrigen(), "Consulta REST recibida", true);

        // CAPA 1 — Validar input
        InputValidator.ValidationResult validation = inputValidator.validate(evento.getMensaje());
        if (!validation.valid()) {
            auditLogger.logValidationFailed(evento.getSessionId(), evento.getOrigen(), validation.reason());
            throw new SecurityException(validation.reason());
        }

        // CAPA 3 — Sandbox: validar origen y permisos
        ToolSandbox.SandboxResult sandbox = toolSandbox.validateRequest(
                role, evento.getOrigen(), topicRespuesta);
        if (!sandbox.allowed()) {
            auditLogger.logSandboxDenied(evento.getSessionId(), role, evento.getOrigen(), sandbox.reason());
            throw new SecurityException(sandbox.reason());
        }

        // CAPA 4 — Audit
        auditLogger.logLlmRequest(evento.getSessionId(), subject, role, evento.getOrigen());

        // Obtener contexto RAG del CV
        String promptUsuario = evento.getMensaje();
        String context = obtenerContextoRag(evento.getMensaje());
        if (context != null && !context.isBlank()) {
            promptUsuario = "Contexto del CV del candidato:\n" + context + "\n\nPregunta del entrevistador: " + evento.getMensaje();
        }

        String respuestaTexto = chatClient.prompt()
                .user(promptUsuario)
                .call()
                .content();

        auditLogger.logLlmResponse(evento.getSessionId(), subject, role, modelo);

        return RespuestaEvent.builder()
                .id(UUID.randomUUID().toString())
                .sessionId(evento.getSessionId())
                .respuesta(respuestaTexto)
                .modelo(modelo)
                .origen("aisa-orchestrator")
                .timestamp(System.currentTimeMillis())
                .build();
    }

    /**
     * Consulta al sub-agente RAG CV para obtener fragmentos relevantes del CV.
     */
    private String obtenerContextoRag(String query) {
        try {
            log.info("[AISA] Consultando RAG CV para: {}", query);
            
            java.util.Map<String, Object> requestBody = java.util.Map.of(
                    "query", query,
                    "topK", 5,
                    "threshold", 0.1
            );

            @SuppressWarnings("unchecked")
            java.util.Map<String, Object> response = restClient.post()
                    .uri(ragUrl + "/api/rag/query")
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(java.util.Map.class);

            if (response != null && response.containsKey("combinedContext")) {
                String context = (String) response.get("combinedContext");
                log.info("[AISA] Contexto RAG recuperado con éxito ({} caracteres)", context.length());
                return context;
            }
        } catch (Exception e) {
            log.error("[AISA] Error al consultar RAG CV: {}", e.getMessage());
        }
        return "";
    }
}