package com.aisa.translation.agent;

import com.aisa.translation.service.TranslationService;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.Arrays;
import java.util.List;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class LanguageDetector {

    private final TranslationService translationService;

    // Simple heuristic word list to skip LLM calls for obvious cases
    private static final List<String> ES_MARKERS = Arrays.asList(
            " qué ", " cómo ", " cuál ", " cuáles ", " experiencia ", " tienes ", " con ", 
            " sobre ", " en ", " para ", " hola ", " gracias ", " y ", " o ", " de "
    );

    public String detectLanguage(String text) {
        if (text == null || text.isBlank()) {
            return "EN"; // Default to English
        }

        String lower = " " + text.toLowerCase().trim() + " ";
        
        // Fast heuristic check
        long esScore = ES_MARKERS.stream().filter(lower::contains).count();
        if (esScore >= 3) {
            log.info("[LANGUAGE-DETECTOR] Heuristic classified language as ES (score: {})", esScore);
            return "ES";
        }

        // LLM fallback
        log.info("[LANGUAGE-DETECTOR] Heuristic inconclusive. Calling Ollama for language detection...");
        String prompt = String.format(
                "Identify the language of this text. Respond with ONLY 'EN' for English or 'ES' for Spanish. " +
                "Do not include any other words or punctuation.\n\nText: %s\n\nLanguage:", text.trim()
        );

        try {
            String response = translationService.callModel(prompt);
            String detected = response.trim().toUpperCase();
            if (detected.contains("ES") || detected.contains("SPANISH") || detected.contains("CASTELLANO")) {
                return "ES";
            }
            return "EN";
        } catch (Exception e) {
            log.warn("[LANGUAGE-DETECTOR] LLM detection failed, defaulting to EN: {}", e.getMessage());
            return "EN";
        }
    }
}
