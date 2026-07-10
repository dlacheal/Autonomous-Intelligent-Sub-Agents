package com.aisa.orchestrator.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RagEvent {
    private String sessionId;
    private String contextoCV;
    private long timestamp;
}
