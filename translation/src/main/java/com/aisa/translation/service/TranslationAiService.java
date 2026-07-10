package com.aisa.translation.service;

import io.quarkiverse.langchain4j.RegisterAiService;
import jakarta.enterprise.context.ApplicationScoped;

@RegisterAiService
@ApplicationScoped
public interface TranslationAiService {
    String translate(String prompt);
}
