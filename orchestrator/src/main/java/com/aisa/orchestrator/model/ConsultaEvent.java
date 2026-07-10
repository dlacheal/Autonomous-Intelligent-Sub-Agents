package com.aisa.orchestrator.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConsultaEvent {
    private String id;
    private String sessionId;
    private String mensaje;
    private String origen;
    private long timestamp;
}
