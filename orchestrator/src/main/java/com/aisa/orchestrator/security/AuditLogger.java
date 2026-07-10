package com.aisa.orchestrator.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * CAPA 4 — Audit Logger
 * Trazabilidad completa de cada decisión del agente
 * OWASP Agentic AI 2026: ASI-07 (Observability & Audit)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuditLogger {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Value("${aisa.security.audit.topic:aisa.audit}")
    private String auditTopic;

    public enum AuditEvent {
        REQUEST_RECEIVED,
        VALIDATION_PASSED,
        VALIDATION_FAILED,
        AUTH_SUCCESS,
        AUTH_FAILED,
        SANDBOX_ALLOWED,
        SANDBOX_DENIED,
        LLM_REQUEST,
        LLM_RESPONSE,
        RESPONSE_PUBLISHED,
        ERROR
    }

    public void log(AuditEvent event,
            String sessionId,
            String subject,
            String role,
            String origen,
            String detail,
            boolean success) {

        Map<String, Object> auditEntry = new HashMap<>();
        auditEntry.put("id", UUID.randomUUID().toString());
        auditEntry.put("timestamp", Instant.now().toString());
        auditEntry.put("event", event.name());
        auditEntry.put("sessionId", sessionId);
        auditEntry.put("subject", subject);
        auditEntry.put("role", role);
        auditEntry.put("origen", origen);
        auditEntry.put("detail", detail);
        auditEntry.put("success", success);
        auditEntry.put("service", "aisa-orchestrator");

        // Log en consola estructurado
        if (success) {
            log.info("[AISA-AUDIT] event={} sessionId={} subject={} role={} origen={} detail={}",
                    event, sessionId, subject, role, origen, detail);
        } else {
            log.warn("[AISA-AUDIT] FAILED event={} sessionId={} subject={} role={} origen={} detail={}",
                    event, sessionId, subject, role, origen, detail);
        }

        // Publicar en Kafka para persistencia y análisis
        try {
            String auditJson = objectMapper.writeValueAsString(auditEntry);
            kafkaTemplate.send(auditTopic, sessionId, auditJson);
        } catch (Exception e) {
            log.error("[AISA-AUDIT] Error publicando audit en Kafka: {}", e.getMessage());
        }
    }

    // Métodos de conveniencia
    public void logValidationFailed(String sessionId, String origen, String reason) {
        log(AuditEvent.VALIDATION_FAILED, sessionId, "unknown", "unknown", origen, reason, false);
    }

    public void logAuthFailed(String sessionId, String reason) {
        log(AuditEvent.AUTH_FAILED, sessionId, "unknown", "unknown", "unknown", reason, false);
    }

    public void logLlmRequest(String sessionId, String subject, String role, String origen) {
        log(AuditEvent.LLM_REQUEST, sessionId, subject, role, origen, "Enviando a Ollama", true);
    }

    public void logLlmResponse(String sessionId, String subject, String role, String modelo) {
        log(AuditEvent.LLM_RESPONSE, sessionId, subject, role, "ollama", "Respuesta recibida de " + modelo, true);
    }

    public void logSandboxDenied(String sessionId, String role, String origen, String reason) {
        log(AuditEvent.SANDBOX_DENIED, sessionId, "unknown", role, origen, reason, false);
    }
}