package com.aisa.translation.service;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@ApplicationScoped
public class SemanticNormalizationService {

    private final Map<String, String> normalizations = new HashMap<>();

    public SemanticNormalizationService() {
        // Developer-centric translation corrections
        normalizations.put("tópicos de kafka", "topics de Kafka");
        normalizations.put("tópico de kafka", "topic de Kafka");
        normalizations.put("temas de kafka", "topics de Kafka");
        normalizations.put("tema de kafka", "topic de Kafka");
        normalizations.put("almacén de vectores", "vector store");
        normalizations.put("tienda de vectores", "vector store");
        normalizations.put("base de datos vectoriales", "vector database");
        normalizations.put("hilos de ejecución virtuales", "virtual threads");
        normalizations.put("hilos virtuales", "virtual threads");
        normalizations.put("contrapresión", "backpressure");
        normalizations.put("compresión de espalda", "backpressure");
    }

    public String normalize(String text) {
        if (text == null) {
            return "";
        }
        String normalized = text.trim();
        // Remove trailing and leading quotes if added by the LLM
        if (normalized.startsWith("\"") && normalized.endsWith("\"")) {
            normalized = normalized.substring(1, normalized.length() - 1).trim();
        }
        if (normalized.startsWith("'") && normalized.endsWith("'")) {
            normalized = normalized.substring(1, normalized.length() - 1).trim();
        }

        // Apply technical dictionary replacements (case-insensitive search)
        for (Map.Entry<String, String> entry : normalizations.entrySet()) {
            String target = entry.getKey();
            String replacement = entry.getValue();
            normalized = normalized.replaceAll("(?i)" + target, replacement);
        }

        log.info("[NORMALIZER] Input normalized successfully.");
        return normalized;
    }
}
