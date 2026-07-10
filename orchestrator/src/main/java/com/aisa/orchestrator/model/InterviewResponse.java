package com.aisa.orchestrator.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewResponse {
    private String sessionId;
    private String preguntaOriginalEN; // Lo que dijo el entrevistador
    private String traduccionES; // Traducción al español
    private String respuestaSugeridaEN; // Respuesta lista para decir en inglés
    private List<String> contextoCV; // Fragmentos del CV usados
    private String modelo;
    private long tiempoMs;
    private long timestamp;
}