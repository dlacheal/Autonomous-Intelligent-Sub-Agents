package com.aisa.orchestrator.config;

import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiConfig {

    @Bean
    public ChatClient chatClient(OllamaChatModel ollamaChatModel) {
        return ChatClient.builder(ollamaChatModel)
                .defaultSystem("""
                        Eres AISA, un sub-agente autónomo inteligente.
                        Respondes de forma precisa, concisa y en el mismo idioma del usuario.
                        Cuando no sabes algo, lo dices claramente.
                        """)
                .build();
    }
}