package com.aisa.rag.service;

import com.aisa.rag.model.KafkaQueryEvent;
import com.aisa.rag.model.RagQueryResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class RagKafkaListener {

    private final VectorStoreService vectorStoreService;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Value("${aisa.kafka.topics.respuesta:aisa.respuesta}")
    private String topicRespuesta;

    @KafkaListener(topics = "${aisa.kafka.topics.rag-query:aisa.rag.query}", groupId = "${spring.kafka.consumer.group-id}")
    public void listenQuery(String message) {
        log.info("[RAG Kafka] Received query event from Kafka.");
        try {
            KafkaQueryEvent event = objectMapper.readValue(message, KafkaQueryEvent.class);
            log.info("[RAG Kafka] Processing query: '{}' for sessionId: {}", event.getQuery(), event.getSessionId());

            // Execute similarity search
            RagQueryResponse response = vectorStoreService.query(
                    event.getQuery(),
                    event.getTopK() > 0 ? event.getTopK() : 3,
                    0.3
            );

            String responseJson = objectMapper.writeValueAsString(response);
            log.info("[RAG Kafka] Similarity search completed. Combined context length: {}", response.getCombinedContext().length());

            // Publish results to RAG response topic
            kafkaTemplate.send("aisa.rag.response", event.getSessionId(), responseJson);
            log.info("[RAG Kafka] Published RAG context results to 'aisa.rag.response'");

        } catch (Exception e) {
            log.error("[RAG Kafka] Error processing Kafka query event: {}", e.getMessage(), e);
        }
    }
}
