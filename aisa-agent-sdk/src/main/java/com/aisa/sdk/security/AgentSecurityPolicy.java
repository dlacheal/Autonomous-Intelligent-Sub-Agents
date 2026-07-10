package com.aisa.sdk.security;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.regex.Pattern;

@ApplicationScoped
public class AgentSecurityPolicy {

    private static final Pattern TOOL_ABUSE_PATTERN = Pattern.compile(
            "\\b(sudo|rm\\s+-rf|chmod|chown|exec|sh|bash|cmd\\.exe|powershell)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern SCRIPT_PATTERN = Pattern.compile(
            "<script.*?>.*?</script>|javascript:",
            Pattern.CASE_INSENSITIVE
    );

    @Inject
    PromptInjectionDetector injectionDetector;

    public void validateSession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            throw new SecurityException("Session validation failed: Session ID is empty");
        }
        // Validate alphanumeric or uuid format
        if (!sessionId.matches("^[a-zA-Z0-9\\-_]+$")) {
            throw new SecurityException("Session validation failed: Session ID contains invalid characters");
        }
    }

    public String sanitizePayload(String input) {
        if (input == null) {
            return null;
        }
        // Remove script tags and javascript protocol
        String sanitized = SCRIPT_PATTERN.matcher(input).replaceAll("");
        // Escape standard HTML brackets to prevent XSS
        return sanitized.replace("<", "&lt;").replace(">", "&gt;");
    }

    public boolean detectToolAbuse(String input) {
        if (input == null || input.isBlank()) {
            return false;
        }
        return TOOL_ABUSE_PATTERN.matcher(input).find();
    }

    public void validateInput(String input, String sessionId) {
        // 1. Session Validation
        validateSession(sessionId);

        // 2. Prompt Injection Detection (OWASP AI TOP 10 - LLM01: Prompt Injection)
        if (injectionDetector.isInjectionDetected(input)) {
            throw new SecurityException("Security violation: Prompt injection attempt detected");
        }

        // 3. Tool Abuse Detection (OWASP AI TOP 10 - LLM07: System/Tool Abuse)
        if (detectToolAbuse(input)) {
            throw new SecurityException("Security violation: Restricted tool/command pattern detected");
        }
    }
}
