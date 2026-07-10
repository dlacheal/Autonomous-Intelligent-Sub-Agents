package com.aisa.orchestrator.service.workers;

import com.aisa.orchestrator.model.ConsultaEvent;
import com.aisa.orchestrator.model.RespuestaEvent;
import com.aisa.orchestrator.model.TranslationEvent;
import com.aisa.orchestrator.service.TranslatorService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class TranslationWorker {

    private final TranslatorService translatorService;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Value("${aisa.kafka.topics.translation:aisa.translation}")
    private String topicTranslation;

    @Value("${aisa.kafka.topics.respuesta:aisa.respuesta}")
    private String topicRespuesta;

    @KafkaListener(
            topics = "${aisa.kafka.topics.consulta:aisa.consulta}",
            groupId = "aisa-translation-worker-group"
    )
    public void consumeConsulta(String message) {
        try {
            ConsultaEvent event = objectMapper.readValue(message, ConsultaEvent.class);
            String sessionId = event.getSessionId();
            String preguntaEN = event.getMensaje();

            log.info("[AISA-TRANSLATION-WORKER] Procesando traducción para sessionId={}", sessionId);

            long start = System.currentTimeMillis();
            String traduccionES = translatorService.traducir(preguntaEN);
            long elapsed = System.currentTimeMillis() - start;

            log.info("[AISA-TRANSLATION-WORKER] Traducción obtenida en {}ms para sessionId={}", elapsed, sessionId);

            TranslationEvent translationEvent = TranslationEvent.builder()
                    .sessionId(sessionId)
                    .preguntaOriginal(preguntaEN)
                    .traduccionES(traduccionES)
                    .timestamp(System.currentTimeMillis())
                    .build();
            kafkaTemplate.send(topicTranslation, sessionId, objectMapper.writeValueAsString(translationEvent));

            RespuestaEvent respuestaEvent = RespuestaEvent.builder()
                    .id(UUID.randomUUID().toString())
                    .sessionId(sessionId)
                    .respuesta(traduccionES)
                    .type("translation")
                    .modelo("qwen2.5:7b")
                    .origen("translation-worker")
                    .timestamp(elapsed)
                    .build();
            kafkaTemplate.send(topicRespuesta, sessionId, objectMapper.writeValueAsString(respuestaEvent));
        } catch (Exception e) {
            log.error("[AISA-TRANSLATION-WORKER] Error procesando consulta en translation worker: {}", e.getMessage());
        }
    }
}
