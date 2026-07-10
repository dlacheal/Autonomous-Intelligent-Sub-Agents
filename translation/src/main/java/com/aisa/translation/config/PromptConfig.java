package com.aisa.translation.config;

import jakarta.enterprise.context.ApplicationScoped;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

@ApplicationScoped
public class PromptConfig {

    private static final String SYSTEM_PROMPT_PATH = "prompt/translation-system.txt";
    private static final String BANKING_CONTEXT_PATH = "prompt/banking-context.txt";
    private static final String TECHNICAL_CONTEXT_PATH = "prompt/technical-context.txt";

    public String getSystemPrompt() {
        return readResource(SYSTEM_PROMPT_PATH);
    }

    public String getBankingContext() {
        return readResource(BANKING_CONTEXT_PATH);
    }

    public String getTechnicalContext() {
        return readResource(TECHNICAL_CONTEXT_PATH);
    }

    private String readResource(String path) {
        try (InputStream is = Thread.currentThread().getContextClassLoader().getResourceAsStream(path)) {
            if (is == null) {
                throw new RuntimeException("Resource not found: " + path);
            }
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException("Error reading prompt resource: " + path, e);
        }
    }
}
