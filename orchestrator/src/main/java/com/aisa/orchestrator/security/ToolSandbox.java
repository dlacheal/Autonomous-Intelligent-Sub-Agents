package com.aisa.orchestrator.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

/**
 * CAPA 3 — Tool Sandbox
 * Limita qué tools y topics puede usar el agente según su rol
 * OWASP Agentic AI 2026: ASI-03 (Tool Misuse), ASI-05 (Privilege Escalation)
 */
@Slf4j
@Component
public class ToolSandbox {

    // Topics Kafka permitidos por rol
    private static final Map<String, Set<String>> ALLOWED_TOPICS_BY_ROLE = Map.of(
            "AGENT", Set.of("aisa.consulta", "aisa.respuesta"),
            "AIVA", Set.of("aisa.consulta", "aisa.respuesta", "aisa.memoria"),
            "ADMIN", Set.of("aisa.consulta", "aisa.respuesta", "aisa.memoria"),
            "SERVICE", Set.of("aisa.consulta", "aisa.respuesta"));

    // Orígenes permitidos
    private static final Set<String> ALLOWED_ORIGINS = Set.of(
            "aiva", "api", "aisa-orchestrator", "aisa-gateway", "test");

    // Límite de tokens por rol
    private static final Map<String, Integer> MAX_TOKENS_BY_ROLE = Map.of(
            "AGENT", 2048,
            "AIVA", 4096,
            "ADMIN", 8192,
            "SERVICE", 2048);

    public SandboxResult validateTopicAccess(String role, String topic) {
        Set<String> allowedTopics = ALLOWED_TOPICS_BY_ROLE.getOrDefault(
                role.toUpperCase(), Set.of());

        if (!allowedTopics.contains(topic)) {
            log.warn("[AISA-SECURITY] Acceso denegado — role={} topic={}", role, topic);
            return SandboxResult.deny(
                    "Rol '" + role + "' no tiene permiso para acceder al topic: " + topic);
        }

        return SandboxResult.allow();
    }

    public SandboxResult validateOrigen(String origen) {
        if (!ALLOWED_ORIGINS.contains(origen.toLowerCase())) {
            log.warn("[AISA-SECURITY] Origen no permitido: {}", origen);
            return SandboxResult.deny("Origen no reconocido: " + origen);
        }
        return SandboxResult.allow();
    }

    public int getMaxTokens(String role) {
        return MAX_TOKENS_BY_ROLE.getOrDefault(role.toUpperCase(), 1024);
    }

    public SandboxResult validateRequest(String role, String origen, String topic) {
        SandboxResult origenResult = validateOrigen(origen);
        if (!origenResult.allowed())
            return origenResult;

        SandboxResult topicResult = validateTopicAccess(role, topic);
        if (!topicResult.allowed())
            return topicResult;

        log.info("[AISA-SECURITY] Sandbox OK — role={} origen={} topic={}", role, origen, topic);
        return SandboxResult.allow();
    }

    public record SandboxResult(boolean allowed, String reason) {
        public static SandboxResult allow() {
            return new SandboxResult(true, null);
        }

        public static SandboxResult deny(String reason) {
            return new SandboxResult(false, reason);
        }
    }
}