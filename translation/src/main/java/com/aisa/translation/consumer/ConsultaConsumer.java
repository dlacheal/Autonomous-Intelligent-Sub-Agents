package com.aisa.translation.consumer;

import com.aisa.translation.agent.TranslationAgent;
import com.aisa.translation.model.ConsultaEvent;
import com.aisa.translation.producer.TranslationProducer;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.reactive.messaging.Incoming;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class ConsultaConsumer {

    private final TranslationAgent translationAgent;
    private final TranslationProducer translationProducer;
    private final ObjectMapper objectMapper;

    @Incoming("aisa-consulta-in")
    public Uni<Void> consume(String message) {
        log.info("[CONSUMER] Received message from Kafka: {}", message);
        try {
            ConsultaEvent event = objectMapper.readValue(message, ConsultaEvent.class);
            log.info("[CONSUMER] Successfully deserialized ConsultaEvent for sessionId: {}", event.getSessionId());
            
            return translationAgent.process(event)
                    .invoke(translationProducer::publish)
                    .onFailure().invoke(err -> log.error("[CONSUMER] Failed to process translation for sessionId: {}. Error: {}", 
                            event.getSessionId(), err.getMessage()))
                    .replaceWithVoid();
        } catch (Exception e) {
            log.error("[CONSUMER] Error deserializing Kafka message: {}", e.getMessage(), e);
            return Uni.createFrom().voidItem();
        }
    }
}
