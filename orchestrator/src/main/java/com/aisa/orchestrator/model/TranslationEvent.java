package com.aisa.orchestrator.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TranslationEvent {
    private String sessionId;
    private String preguntaOriginal;
    private String traduccionES;
    private long timestamp;
}
