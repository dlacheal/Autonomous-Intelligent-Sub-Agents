package com.aisa.translation.service;

import com.aisa.translation.config.PromptConfig;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;

@ApplicationScoped
@RequiredArgsConstructor
public class PromptBuilderService {

    private final PromptConfig promptConfig;

    public String buildTranslationPrompt(String text, String sourceLang, String targetLang, String domain) {
        StringBuilder sb = new StringBuilder();
        
        // Append main system instructions
        sb.append(promptConfig.getSystemPrompt());
        sb.append("\n\n");
        
        // Append domain-specific instructions if domain is known
        if ("BANKING".equalsIgnoreCase(domain)) {
            sb.append(promptConfig.getBankingContext());
            sb.append("\n\n");
        } else if ("TECHNICAL".equalsIgnoreCase(domain)) {
            sb.append(promptConfig.getTechnicalContext());
            sb.append("\n\n");
        }
        
        // Append specific task directives
        sb.append(String.format("Task: Translate the text below from %s to %s.\n", sourceLang, targetLang));
        sb.append("Source Text:\n");
        sb.append(text);
        sb.append("\n\nTranslation:");
        
        return sb.toString();
    }

    public String buildTranslationPrompt(String text, String sourceLang, String targetLang, String domain, java.util.List<com.aisa.sdk.memory.MemoryEntry> history) {
        StringBuilder sb = new StringBuilder();
        
        // Append main system instructions
        sb.append(promptConfig.getSystemPrompt());
        sb.append("\n\n");
        
        // Append domain-specific instructions if domain is known
        if ("BANKING".equalsIgnoreCase(domain)) {
            sb.append(promptConfig.getBankingContext());
            sb.append("\n\n");
        } else if ("TECHNICAL".equalsIgnoreCase(domain)) {
            sb.append(promptConfig.getTechnicalContext());
            sb.append("\n\n");
        }
        
        // Append episodic memory context if available
        if (history != null && !history.isEmpty()) {
            sb.append("--- EPISODIC MEMORY (Previous context & terms used in this session) ---\n");
            for (com.aisa.sdk.memory.MemoryEntry entry : history) {
                if ("user".equalsIgnoreCase(entry.role())) {
                    sb.append(String.format("User asked: \"%s\"", entry.content()));
                } else if ("assistant".equalsIgnoreCase(entry.role())) {
                    sb.append(String.format(" -> Translated as: \"%s\"\n", entry.content()));
                }
            }
            if (history.size() % 2 != 0) {
                sb.append("\n");
            }
            sb.append("-------------------------------------------------------------------------\n\n");
        }
        
        // Append specific task directives
        sb.append(String.format("Task: Translate the text below from %s to %s.\n", sourceLang, targetLang));
        sb.append("Source Text:\n");
        sb.append(text);
        sb.append("\n\nTranslation:");
        
        return sb.toString();
    }
}

