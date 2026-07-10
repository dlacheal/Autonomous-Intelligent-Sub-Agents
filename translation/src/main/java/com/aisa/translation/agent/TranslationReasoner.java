package com.aisa.translation.agent;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.extern.slf4j.Slf4j;

import java.util.Arrays;
import java.util.List;

@Slf4j
@ApplicationScoped
public class TranslationReasoner {

    private static final List<String> BANKING_KEYWORDS = Arrays.asList(
            "bank", "banking", "finance", "fintech", "compliance", "audit", "security", "ledger", "clearing", "pci",
            "banco", "bancar", "financiero", "auditoría", "seguridad", "cumplimiento"
    );

    private static final List<String> TECHNICAL_KEYWORDS = Arrays.asList(
            "microservices", "kafka", "redis", "ollama", "thread", "database", "sql", "docker", "kubernetes", "api", "rest",
            "microservicios", "hilo", "base de datos", "contenedor", "desarrollo"
    );

    public record ReasonedFlow(String sourceLang, String targetLang, String domain) {}

    public ReasonedFlow reason(String text, String detectedLang) {
        String sourceLang = "EN";
        String targetLang = "ES";
        
        if ("ES".equalsIgnoreCase(detectedLang)) {
            sourceLang = "ES";
            targetLang = "EN";
        }
        
        // Simple domain heuristic routing
        String lower = text.toLowerCase();
        String domain = "GENERAL";
        
        boolean isBanking = BANKING_KEYWORDS.stream().anyMatch(lower::contains);
        boolean isTechnical = TECHNICAL_KEYWORDS.stream().anyMatch(lower::contains);
        
        if (isBanking) {
            domain = "BANKING";
        } else if (isTechnical) {
            domain = "TECHNICAL";
        }

        log.info("[REASONER] Determined flow: {} -> {} (Domain: {})", sourceLang, targetLang, domain);
        return new ReasonedFlow(sourceLang, targetLang, domain);
    }
}
