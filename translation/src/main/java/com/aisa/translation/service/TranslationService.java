package com.aisa.translation.service;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class TranslationService {

    private final TranslationAiService translationAiService;

    public String callModel(String prompt) {
        log.info("[LLM] Invoking Ollama via LangChain4j with prompt length: {}", prompt.length());
        try {
            String result = translationAiService.translate(prompt);
            
            if (result == null || result.isBlank()) {
                throw new RuntimeException("Received empty response from Ollama");
            }
            return result.trim();
        } catch (Exception e) {
            log.error("[LLM] Error calling Ollama: {}", e.getMessage(), e);
            throw e;
        }
    }
}
