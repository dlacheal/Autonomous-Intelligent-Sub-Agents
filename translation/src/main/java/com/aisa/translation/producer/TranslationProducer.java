package com.aisa.translation.producer;

import com.aisa.translation.exception.KafkaPublishException;
import com.aisa.sdk.event.TranslationEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.reactive.messaging.Channel;
import org.eclipse.microprofile.reactive.messaging.Emitter;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class TranslationProducer {

    @Inject
    @Channel("aisa-translation-out")
    Emitter<String> emitter;

    private final ObjectMapper objectMapper;

    public void publish(TranslationEvent event) {
        log.info("[PRODUCER] Publishing TranslationEvent for sessionId: {}", event.getSessionId());
        try {
            String json = objectMapper.writeValueAsString(event);
            emitter.send(json);
            log.info("[PRODUCER] Successfully published event for sessionId: {} to channel", event.getSessionId());
        } catch (Exception e) {
            log.error("[PRODUCER] Error serializing TranslationEvent: {}", e.getMessage(), e);
            throw new KafkaPublishException("Error publishing TranslationEvent", e);
        }
    }
}
