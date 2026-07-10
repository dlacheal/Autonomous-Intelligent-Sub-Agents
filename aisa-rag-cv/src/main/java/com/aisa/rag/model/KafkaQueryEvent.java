package com.aisa.rag.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KafkaQueryEvent {
    private String sessionId;
    private String query;
    private int topK;
    private String origen;
    private long timestamp;
}
