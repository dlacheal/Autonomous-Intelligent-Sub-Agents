package com.aisa.translation.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TranslationMetadata {
    private String detectedLanguage;
    private String domain;
    private long latencyMs;
    private boolean cached;
}
