package com.aisa.translation.agent;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@ApplicationScoped
public class TranslationPolicy {

    private static final int MAX_TEXT_LENGTH = 1000;

    public String sanitizeInput(String text) {
        if (text == null) {
            return "";
        }
        String sanitized = text.trim();
        if (sanitized.length() > MAX_TEXT_LENGTH) {
            log.warn("[POLICY] Input text exceeded maximum length ({} > {}). Truncating.", sanitized.length(), MAX_TEXT_LENGTH);
            sanitized = sanitized.substring(0, MAX_TEXT_LENGTH);
        }
        return sanitized;
    }

    public String enforceFallback(String originalText, String translatedText) {
        if (translatedText == null || translatedText.isBlank()) {
            log.warn("[POLICY] Empty translation generated. Falling back to original text.");
            return "[Fallback] " + originalText;
        }
        return translatedText;
    }
}
