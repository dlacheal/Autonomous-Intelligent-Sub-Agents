package com.aisa.orchestrator.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RespuestaEvent {
    private String id;
    private String sessionId;
    private String respuesta;
    private String type;      // "translation", "chunk", "done", "error"
    private String modelo;
    private String origen;
    private long timestamp;
}
