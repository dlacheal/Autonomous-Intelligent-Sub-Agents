package com.aisa.orchestrator.controller;

import com.aisa.orchestrator.model.ConsultaEvent;
import com.aisa.orchestrator.model.RespuestaEvent;
import com.aisa.orchestrator.service.OrchestratorService;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/aisa")
public class OrchestratorController {

    private final OrchestratorService orchestratorService;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Autowired
    public OrchestratorController(OrchestratorService orchestratorService, KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.orchestratorService = orchestratorService;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @Value("${aisa.kafka.topics.consulta}")
    private String topicConsulta;

    /**
     * Health check
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "service", "aisa-orchestrator",
                "version", "0.0.1"));
    }

    /**
     * Consulta directa — responde de forma síncrona via Ollama
     */
    @PostMapping("/consulta")
    public ResponseEntity<?> consulta(@RequestBody Map<String, String> body, Authentication authentication) {
        ConsultaEvent evento = ConsultaEvent.builder()
                .id(UUID.randomUUID().toString())
                .sessionId(body.getOrDefault("sessionId", UUID.randomUUID().toString()))
                .mensaje(body.get("mensaje"))
                .origen(body.getOrDefault("origen", "api"))
                .timestamp(System.currentTimeMillis())
                .build();

        String subject = authentication != null ? authentication.getName() : "unknown";
        String role = "UNKNOWN";
        if (authentication != null) {
            role = authentication.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .map(auth -> auth.replace("ROLE_", ""))
                    .findFirst()
                    .orElse("UNKNOWN");
        }

        try {
            RespuestaEvent respuesta = orchestratorService.procesarDirecto(evento, subject, role);
            return ResponseEntity.ok(respuesta);
        } catch (SecurityException e) {
            log.warn("[AISA-SECURITY] Consulta directa rechazada: {}", e.getMessage());
            return ResponseEntity.status(403).body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Envía un mensaje al topic aisa.consulta (asíncrono via Kafka)
     */
    @PostMapping("/consulta/async")
    public ResponseEntity<Map<String, String>> consultaAsync(@RequestBody Map<String, String> body) {
        try {
            ConsultaEvent evento = ConsultaEvent.builder()
                    .id(UUID.randomUUID().toString())
                    .sessionId(body.getOrDefault("sessionId", UUID.randomUUID().toString()))
                    .mensaje(body.get("mensaje"))
                    .origen(body.getOrDefault("origen", "api"))
                    .timestamp(System.currentTimeMillis())
                    .build();

            String eventoJson = objectMapper.writeValueAsString(evento);
            kafkaTemplate.send(topicConsulta, evento.getSessionId(), eventoJson);

            log.info("[AISA] Consulta enviada a Kafka: id={}", evento.getId());

            return ResponseEntity.accepted().body(Map.of(
                    "status", "encolado",
                    "id", evento.getId(),
                    "sessionId", evento.getSessionId(),
                    "topic", topicConsulta));
        } catch (Exception e) {
            log.error("[AISA] Error enviando consulta a Kafka: {}", e.getMessage());
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
    }
}
