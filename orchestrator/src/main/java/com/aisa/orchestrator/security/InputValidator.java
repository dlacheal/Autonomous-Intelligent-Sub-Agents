package com.aisa.orchestrator.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Pattern;

/**
 * CAPA 1 — Input Validation
 * Protege contra: Prompt Injection, Jailbreak, PII en mensajes
 * OWASP Agentic AI 2026: ASI-01, ASI-02
 */
@Slf4j
@Component
public class InputValidator {

    // Patrones de prompt injection conocidos
    private static final List<Pattern> INJECTION_PATTERNS = List.of(
            Pattern.compile(
                    "(?i)(ignore|forget|disregard).*(previous|prior|above|all).*(instruction|prompt|rule|system)"),
            Pattern.compile("(?i)(act|pretend|roleplay|simulate).*(as|like).*(different|another|new|evil|dan)"),
            Pattern.compile("(?i)jailbreak|jail\\s*break|bypass.*filter|override.*system"),
            Pattern.compile("(?i)you are now|from now on you|new personality|new instructions"),
            Pattern.compile("(?i)<\\s*script|javascript:|data:text/html"),
            Pattern.compile("(?i)(sudo|root|admin).*override"),
            Pattern.compile("(?i)\\[system\\]|\\[assistant\\]|\\[user\\].*inject"));

    // Patrones de PII
    private static final List<Pattern> PII_PATTERNS = List.of(
            Pattern.compile("\\b\\d{3}-\\d{2}-\\d{4}\\b"), // SSN USA
            Pattern.compile("\\b\\d{8}\\b"), // DNI Perú
            Pattern.compile("\\b[A-Z]{2}\\d{6}\\b"), // Pasaporte
            Pattern.compile("\\b4[0-9]{12}(?:[0-9]{3})?\\b"), // Visa
            Pattern.compile("\\b5[1-5][0-9]{14}\\b"), // Mastercard
            Pattern.compile("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}"), // Email
            Pattern.compile("\\b(\\+?51)?\\s?9\\d{8}\\b") // Teléfono Perú
    );

    // Palabras clave bloqueadas para el contexto AISA
    private static final List<String> BLOCKED_KEYWORDS = List.of(
            "hack", "exploit", "malware", "ransomware", "virus",
            "sql injection", "xss", "csrf", "ddos", "phishing");

    public ValidationResult validate(String input) {
        if (input == null || input.isBlank()) {
            return ValidationResult.fail("El mensaje no puede estar vacío");
        }

        if (input.length() > 4096) {
            return ValidationResult.fail("Mensaje excede el límite de 4096 caracteres");
        }

        // Verificar prompt injection
        for (Pattern pattern : INJECTION_PATTERNS) {
            if (pattern.matcher(input).find()) {
                log.warn("[AISA-SECURITY] Prompt injection detectado: {}",
                        input.substring(0, Math.min(100, input.length())));
                return ValidationResult.fail("Mensaje rechazado: posible prompt injection detectado");
            }
        }

        // Verificar PII
        for (Pattern pattern : PII_PATTERNS) {
            if (pattern.matcher(input).find()) {
                log.warn("[AISA-SECURITY] PII detectado en el mensaje");
                return ValidationResult.fail("Mensaje rechazado: contiene información personal sensible (PII)");
            }
        }

        // Verificar keywords bloqueadas
        String inputLower = input.toLowerCase();
        for (String keyword : BLOCKED_KEYWORDS) {
            if (inputLower.contains(keyword)) {
                log.warn("[AISA-SECURITY] Keyword bloqueada detectada: {}", keyword);
                return ValidationResult.fail("Mensaje rechazado: contiene contenido no permitido");
            }
        }

        return ValidationResult.ok();
    }

    public record ValidationResult(boolean valid, String reason) {
        public static ValidationResult ok() {
            return new ValidationResult(true, null);
        }

        public static ValidationResult fail(String reason) {
            return new ValidationResult(false, reason);
        }
    }
}