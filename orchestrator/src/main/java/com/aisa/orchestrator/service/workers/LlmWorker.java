package com.aisa.orchestrator.service.workers;

import com.aisa.orchestrator.model.RagEvent;
import com.aisa.orchestrator.model.RespuestaEvent;
import com.aisa.orchestrator.model.TranslationEvent;
import com.aisa.orchestrator.service.TranslatorService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
@RequiredArgsConstructor
public class LlmWorker {

    private final TranslatorService translatorService;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    @Value("${aisa.kafka.topics.respuesta:aisa.respuesta}")
    private String topicRespuesta;

    // Fallback local en memoria para correlación si Redis se cae
    private final Map<String, String> localTranslationMap = new ConcurrentHashMap<>();
    private final Map<String, String> localOriginalMap = new ConcurrentHashMap<>();
    private final Map<String, String> localRagMap = new ConcurrentHashMap<>();

    @KafkaListener(
            topics = "${aisa.kafka.topics.translation:aisa.translation}",
            groupId = "aisa-llm-worker-group"
    )
    public void consumeTranslation(String message) {
        try {
            TranslationEvent event = objectMapper.readValue(message, TranslationEvent.class);
            String sessionId = event.getSessionId();
            log.info("[AISA-LLM-WORKER] Recibida traducción para sessionId={}", sessionId);

            try {
                redisTemplate.opsForValue().set("session:" + sessionId + ":translation", event.getTraduccionES(), Duration.ofMinutes(5));
                redisTemplate.opsForValue().set("session:" + sessionId + ":original", event.getPreguntaOriginal(), Duration.ofMinutes(5));
            } catch (Exception e) {
                log.warn("[AISA-LLM-WORKER] Fallo al escribir traducción en Redis: {}. Usando memoria local.", e.getMessage());
                localTranslationMap.put(sessionId, event.getTraduccionES());
                localOriginalMap.put(sessionId, event.getPreguntaOriginal());
            }

            checkAndTrigger(sessionId);
        } catch (Exception e) {
            log.error("[AISA-LLM-WORKER] Error procesando traducción en llm worker: {}", e.getMessage());
        }
    }

    @KafkaListener(
            topics = "${aisa.kafka.topics.rag:aisa.rag}",
            groupId = "aisa-llm-worker-group"
    )
    public void consumeRag(String message) {
        try {
            RagEvent event = objectMapper.readValue(message, RagEvent.class);
            String sessionId = event.getSessionId();
            log.info("[AISA-LLM-WORKER] Recibido contexto RAG para sessionId={}", sessionId);

            try {
                redisTemplate.opsForValue().set("session:" + sessionId + ":rag", event.getContextoCV(), Duration.ofMinutes(5));
            } catch (Exception e) {
                log.warn("[AISA-LLM-WORKER] Fallo al escribir RAG en Redis: {}. Usando memoria local.", e.getMessage());
                localRagMap.put(sessionId, event.getContextoCV());
            }

            checkAndTrigger(sessionId);
        } catch (Exception e) {
            log.error("[AISA-LLM-WORKER] Error procesando RAG en llm worker: {}", e.getMessage());
        }
    }

    private void checkAndTrigger(String sessionId) {
        String translation = null;
        String original = null;
        String rag = null;
        boolean hasBoth = false;

        try {
            translation = redisTemplate.opsForValue().get("session:" + sessionId + ":translation");
            original = redisTemplate.opsForValue().get("session:" + sessionId + ":original");
            rag = redisTemplate.opsForValue().get("session:" + sessionId + ":rag");

            if (translation != null && rag != null) {
                hasBoth = true;
                redisTemplate.delete("session:" + sessionId + ":translation");
                redisTemplate.delete("session:" + sessionId + ":original");
                redisTemplate.delete("session:" + sessionId + ":rag");
            }
        } catch (Exception e) {
            translation = localTranslationMap.get(sessionId);
            original = localOriginalMap.get(sessionId);
            rag = localRagMap.get(sessionId);

            if (translation != null && rag != null) {
                hasBoth = true;
                localTranslationMap.remove(sessionId);
                localOriginalMap.remove(sessionId);
                localRagMap.remove(sessionId);
            }
        }

        if (hasBoth) {
            triggerLlmGeneration(sessionId, original, translation, rag);
        }
    }

    private void triggerLlmGeneration(String sessionId, String original, String translation, String rag) {
        log.info("[AISA-LLM-WORKER] Iniciando generación LLM para sessionId={}", sessionId);
        long start = System.currentTimeMillis();

        try {
            translatorService.generarRespuestaStream(original, rag)
                    .doOnNext(token -> {
                        try {
                            RespuestaEvent chunkEvent = RespuestaEvent.builder()
                                    .id(UUID.randomUUID().toString())
                                    .sessionId(sessionId)
                                    .respuesta(token)
                                    .type("chunk")
                                    .modelo("qwen2.5:7b")
                                    .origen("llm-worker")
                                    .timestamp(System.currentTimeMillis() - start)
                                    .build();
                            kafkaTemplate.send(topicRespuesta, sessionId, objectMapper.writeValueAsString(chunkEvent));
                        } catch (Exception e) {
                            log.error("[AISA-LLM-WORKER] Error serializando chunk para sessionId={}: {}", sessionId, e.getMessage());
                        }
                    })
                    .doOnError(err -> {
                        try {
                            log.error("[AISA-LLM-WORKER] Error en generación streaming para sessionId={}: {}", 
                                    sessionId, err.getMessage());
                            RespuestaEvent errorEvent = RespuestaEvent.builder()
                                    .id(UUID.randomUUID().toString())
                                    .sessionId(sessionId)
                                    .respuesta(" [I'm sorry, I am currently unable to generate a suggested response. Please refer to my CV details or try again.]")
                                    .type("error")
                                    .modelo("qwen2.5:7b")
                                    .origen("llm-worker")
                                    .timestamp(System.currentTimeMillis() - start)
                                    .build();
                            kafkaTemplate.send(topicRespuesta, sessionId, objectMapper.writeValueAsString(errorEvent));
                        } catch (Exception e) {
                            log.error("[AISA-LLM-WORKER] Error serializando error event para sessionId={}: {}", sessionId, e.getMessage());
                        }
                    })
                    .doOnComplete(() -> {
                        try {
                            RespuestaEvent doneEvent = RespuestaEvent.builder()
                                    .id(UUID.randomUUID().toString())
                                    .sessionId(sessionId)
                                    .respuesta("")
                                    .type("done")
                                    .modelo("qwen2.5:7b")
                                    .origen("llm-worker")
                                    .timestamp(System.currentTimeMillis() - start)
                                    .build();
                            kafkaTemplate.send(topicRespuesta, sessionId, objectMapper.writeValueAsString(doneEvent));
                            log.info("[AISA-LLM-WORKER] Generación completada para sessionId={} en {}ms", 
                                    sessionId, System.currentTimeMillis() - start);
                        } catch (Exception e) {
                            log.error("[AISA-LLM-WORKER] Error serializando done event para sessionId={}: {}", sessionId, e.getMessage());
                        }
                    })
                    .subscribe();
        } catch (Exception e) {
            try {
                log.error("[AISA-LLM-WORKER-FALLBACK] Error al iniciar streaming para sessionId={}: {}", 
                        sessionId, e.getMessage());
                RespuestaEvent errorEvent = RespuestaEvent.builder()
                        .id(UUID.randomUUID().toString())
                        .sessionId(sessionId)
                        .respuesta(" [I'm sorry, I am currently unable to generate a suggested response. Please refer to my CV details or try again.]")
                        .type("error")
                        .modelo("qwen2.5:7b")
                        .origen("llm-worker")
                        .timestamp(System.currentTimeMillis() - start)
                        .build();
                kafkaTemplate.send(topicRespuesta, sessionId, objectMapper.writeValueAsString(errorEvent));
            } catch (Exception ex) {
                log.error("[AISA-LLM-WORKER-FALLBACK] Error fatal en fallback serialization: {}", ex.getMessage());
            }
        }
    }
}
