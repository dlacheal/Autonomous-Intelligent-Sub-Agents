package com.aisa.rag.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    @Value("${aisa.kafka.topics.rag-query:aisa.rag.query}")
    private String topicRagQuery;

    @Bean
    public NewTopic topicRagQuery() {
        return TopicBuilder.name(topicRagQuery)
                .partitions(3)
                .replicas(1)
                .build();
    }
}
