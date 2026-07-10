package com.aisa.orchestrator.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    @Value("${aisa.kafka.topics.consulta}")
    private String topicConsulta;

    @Value("${aisa.kafka.topics.memoria}")
    private String topicMemoria;

    @Value("${aisa.kafka.topics.respuesta}")
    private String topicRespuesta;

    @Value("${aisa.kafka.topics.translation:aisa.translation}")
    private String topicTranslation;

    @Value("${aisa.kafka.topics.rag:aisa.rag}")
    private String topicRag;

    @Value("${aisa.kafka.topics.deadletter:aisa.deadletter}")
    private String topicDeadLetter;

    @Bean
    public NewTopic topicConsulta() {
        return TopicBuilder.name(topicConsulta)
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic topicMemoria() {
        return TopicBuilder.name(topicMemoria)
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic topicRespuesta() {
        return TopicBuilder.name(topicRespuesta)
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic topicTranslation() {
        return TopicBuilder.name(topicTranslation)
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic topicRag() {
        return TopicBuilder.name(topicRag)
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic topicDeadLetter() {
        return TopicBuilder.name(topicDeadLetter)
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public org.springframework.kafka.listener.CommonErrorHandler errorHandler(
            org.springframework.kafka.core.KafkaTemplate<Object, Object> kafkaTemplate) {
        
        org.springframework.kafka.listener.DeadLetterPublishingRecoverer recoverer = 
                new org.springframework.kafka.listener.DeadLetterPublishingRecoverer(kafkaTemplate,
                        (record, exception) -> new org.apache.kafka.common.TopicPartition(topicDeadLetter, record.partition()));
        
        org.springframework.util.backoff.FixedBackOff backOff = new org.springframework.util.backoff.FixedBackOff(1000L, 3);
        
        return new org.springframework.kafka.listener.DefaultErrorHandler(recoverer, backOff);
    }
}
