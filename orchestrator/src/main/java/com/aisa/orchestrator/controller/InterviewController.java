package com.aisa.orchestrator.controller;

import com.aisa.orchestrator.model.ConsultaEvent;
import com.aisa.orchestrator.model.RespuestaEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * FASE 9 — Interview Controller (Versión v2 Senior Architect)
 * Endpoint principal stateless del asistente de entrevistas.
 * Recibe la pregunta, la encola en Kafka y maneja SSE asíncronamente.
 */
@Slf4j
@RestController
@RequestMapping("/api/interview")
@RequiredArgsConstructor
public class InterviewController {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final com.aisa.orchestrator.security.InputValidator inputValidator;
    private final com.aisa.orchestrator.security.AuditLogger auditLogger;

    @Value("${aisa.kafka.topics.consulta:aisa.consulta}")
    private String topicConsulta;

    // Mapa de Sinks para manejar SSE de manera reactiva y asíncrona
    private final Map<String, Sinks.Many<ServerSentEvent<String>>> sinks = new ConcurrentHashMap<>();

    private String escapeJson(String raw) {
        if (raw == null) return "";
        return raw.replace("\\", "\\\\")
                  .replace("\"", "\\\"")
                  .replace("\b", "\\b")
                  .replace("\f", "\\f")
                  .replace("\n", "\\n")
                  .replace("\r", "\\r")
                  .replace("\t", "\\t");
    }

    /**
     * Health check del módulo de entrevista
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "service", "aisa-interview-api",
                "motor", "Event-Driven AISA v2"));
    }

    /**
     * Endpoint asíncrono rápido — recibe pregunta y encola inmediatamente.
     */
    @PostMapping("/pregunta")
    public ResponseEntity<Map<String, String>> procesarPregunta(
            @RequestBody Map<String, String> body) {

        String preguntaEN = body.get("pregunta");
        String sessionId = body.getOrDefault("sessionId", UUID.randomUUID().toString());
        String origen = body.getOrDefault("origen", "api");

        if (preguntaEN == null || preguntaEN.isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        // CAPA 1 — Validar input
        com.aisa.orchestrator.security.InputValidator.ValidationResult validation = inputValidator.validate(preguntaEN);
        if (!validation.valid()) {
            auditLogger.logValidationFailed(sessionId, origen, validation.reason());
            return ResponseEntity.status(400).body(Map.of(
                    "sessionId", sessionId,
                    "status", "REJECTED",
                    "message", "Validación fallida: " + validation.reason()
            ));
        }

        log.info("[AISA-INTERVIEW-API] Recibida pregunta. Encolando sessionId={} origen={}", sessionId, origen);

        ConsultaEvent evento = ConsultaEvent.builder()
                .id(UUID.randomUUID().toString())
                .sessionId(sessionId)
                .mensaje(preguntaEN)
                .origen(origen)
                .timestamp(System.currentTimeMillis())
                .build();

        try {
            String json = objectMapper.writeValueAsString(evento);
            kafkaTemplate.send(topicConsulta, sessionId, json);
        } catch (Exception e) {
            log.error("[AISA-INTERVIEW-API] Error serializando ConsultaEvent: {}", e.getMessage());
            return ResponseEntity.internalServerError().body(Map.of("error", "Error interno al procesar el mensaje"));
        }

        return ResponseEntity.ok(Map.of(
                "sessionId", sessionId,
                "status", "QUEUED",
                "message", "Consulta encolada con éxito. Use /pregunta/stream para leer la respuesta."
        ));
    }

    /**
     * Endpoint streaming de la entrevista (Fase 9 optimizada).
     * Retorna un Server-Sent Event stream con la traducción y la respuesta token por token de forma asíncrona.
     */
    @PostMapping(value = "/pregunta/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<String>> procesarPreguntaStream(
            @RequestBody Map<String, String> body) {

        String preguntaEN = body.get("pregunta");
        String sessionId = body.getOrDefault("sessionId", UUID.randomUUID().toString());
        String origen = body.getOrDefault("origen", "api");

        if (preguntaEN == null || preguntaEN.isBlank()) {
            return Flux.just(ServerSentEvent.<String>builder()
                    .event("error")
                    .data("{\"error\":\"La pregunta no puede estar vacía\"}")
                    .build());
        }

        // CAPA 1 — Validar input
        com.aisa.orchestrator.security.InputValidator.ValidationResult validation = inputValidator.validate(preguntaEN);
        if (!validation.valid()) {
            auditLogger.logValidationFailed(sessionId, origen, validation.reason());
            return Flux.just(ServerSentEvent.<String>builder()
                    .event("error")
                    .data("{\"error\":\"Validación fallida: " + escapeJson(validation.reason()) + "\"}")
                    .build());
        }

        log.info("[AISA-INTERVIEW-API] Iniciando SSE stream para sessionId={}", sessionId);

        ConsultaEvent evento = ConsultaEvent.builder()
                .id(UUID.randomUUID().toString())
                .sessionId(sessionId)
                .mensaje(preguntaEN)
                .origen(origen)
                .timestamp(System.currentTimeMillis())
                .build();

        // Crear Sink para emitir eventos de manera reactiva
        Sinks.Many<ServerSentEvent<String>> sink = Sinks.many().multicast().onBackpressureBuffer();
        sinks.put(sessionId, sink);

        try {
            String json = objectMapper.writeValueAsString(evento);
            kafkaTemplate.send(topicConsulta, sessionId, json);
        } catch (Exception e) {
            log.error("[AISA-INTERVIEW-API] Error serializando ConsultaEvent para stream: {}", e.getMessage());
            sink.tryEmitNext(ServerSentEvent.<String>builder()
                    .event("error")
                    .data("{\"error\":\"Error interno de serialización\"}")
                    .build());
            sink.tryEmitComplete();
            sinks.remove(sessionId);
        }

        return sink.asFlux()
                .doOnError(err -> sinks.remove(sessionId))
                .doOnCancel(() -> sinks.remove(sessionId))
                .doOnTerminate(() -> sinks.remove(sessionId));
    }

    /**
     * Listener de Kafka para el tópico de respuestas.
     * Toma los chunks/eventos asíncronos y los enruta al SseEmitter correspondiente por sessionId.
     */
    @KafkaListener(
            topics = "${aisa.kafka.topics.respuesta:aisa.respuesta}",
            groupId = "aisa-interview-controller-group"
    )
    public void listenRespuesta(String message) {
        try {
            RespuestaEvent event = objectMapper.readValue(message, RespuestaEvent.class);
            String sessionId = event.getSessionId();
            Sinks.Many<ServerSentEvent<String>> sink = sinks.get(sessionId);

            if (sink != null) {
                String type = event.getType();
                String content = event.getRespuesta() != null ? event.getRespuesta() : "";

                if ("translation".equals(type)) {
                    sink.tryEmitNext(ServerSentEvent.<String>builder()
                            .event("translation")
                            .data("{\"translation\":\"" + content.replace("\"", "\\\"").replace("\n", "\\n") + "\"}")
                            .build());
                } else if ("chunk".equals(type)) {
                    sink.tryEmitNext(ServerSentEvent.<String>builder()
                            .event("chunk")
                            .data("{\"chunk\":\"" + content.replace("\"", "\\\"").replace("\n", "\\n") + "\"}")
                            .build());
                } else if ("done".equals(type)) {
                    sink.tryEmitNext(ServerSentEvent.<String>builder()
                            .event("done")
                            .data("{\"elapsedMs\":" + event.getTimestamp() + "}")
                            .build());
                    sink.tryEmitComplete();
                    sinks.remove(sessionId);
                } else if ("error".equals(type)) {
                    sink.tryEmitNext(ServerSentEvent.<String>builder()
                            .event("error")
                            .data("{\"error\":\"" + content.replace("\"", "\\\"").replace("\n", "\\n") + "\"}")
                            .build());
                    sink.tryEmitComplete();
                    sinks.remove(sessionId);
                }
            }
        } catch (Exception e) {
            log.error("[AISA-INTERVIEW-API] Error procesando mensaje de respuesta de Kafka: {}", e.getMessage());
        }
    }

    /**
     * Endpoint de prueba rápida /traducir — bloquea y espera la respuesta completa desde Kafka.
     */
    @PostMapping("/traducir")
    public ResponseEntity<Map<String, String>> traducirSolo(@RequestBody Map<String, String> body) {
        String textoEN = body.get("texto");
        if (textoEN == null || textoEN.isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        String sessionId = UUID.randomUUID().toString();
        ConsultaEvent evento = ConsultaEvent.builder()
                .id(UUID.randomUUID().toString())
                .sessionId(sessionId)
                .mensaje(textoEN)
                .origen("api")
                .timestamp(System.currentTimeMillis())
                .build();

        Sinks.Many<ServerSentEvent<String>> sink = Sinks.many().multicast().onBackpressureBuffer();
        sinks.put(sessionId, sink);

        try {
            String json = objectMapper.writeValueAsString(evento);
            kafkaTemplate.send(topicConsulta, sessionId, json);
        } catch (Exception e) {
            sinks.remove(sessionId);
            return ResponseEntity.internalServerError().body(Map.of("error", "Error de serialización"));
        }

        try {
            StringBuilder sb = new StringBuilder();
            String[] translation = new String[1];

            sink.asFlux()
                    .timeout(java.time.Duration.ofSeconds(15))
                    .doOnNext(sse -> {
                        if ("translation".equals(sse.event())) {
                            String raw = sse.data();
                            if (raw != null && raw.contains("\"translation\":\"")) {
                                String t = raw.substring(raw.indexOf("\"translation\":\"") + 15, raw.lastIndexOf("\"}"));
                                translation[0] = t.replace("\\\"", "\"").replace("\\n", "\n");
                            }
                        } else if ("chunk".equals(sse.event())) {
                            String raw = sse.data();
                            if (raw != null && raw.contains("\"chunk\":\"")) {
                                String c = raw.substring(raw.indexOf("\"chunk\":\"") + 9, raw.lastIndexOf("\"}"));
                                sb.append(c.replace("\\\"", "\"").replace("\\n", "\n"));
                            }
                        }
                    })
                    .blockLast();

            return ResponseEntity.ok(Map.of(
                    "original", textoEN,
                    "traduccion", translation[0] != null ? translation[0] : "",
                    "respuestaSugerida", sb.toString(),
                    "sessionId", sessionId
            ));
        } catch (Exception e) {
            sinks.remove(sessionId);
            return ResponseEntity.internalServerError().body(Map.of("error", "Timeout esperando respuesta asíncrona: " + e.getMessage()));
        }
    }
}