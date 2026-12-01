package com.example.trabalho1.config;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;

/**
 * Modelo de chat usado pela integração com IA. Construir o modelo não faz nenhuma chamada externa: uma chave
 * ausente ou inválida só é percebida quando as indicações são pedidas.
 */
@Configuration
public class OpenAiConfig {

    @Bean
    ChatModel chatModel(
            @Value("${app.ia.api-key}") String apiKey,
            @Value("${app.ia.base-url}") String baseUrl,
            @Value("${app.ia.model-name}") String modelName,
            @Value("${app.ia.temperature}") double temperature,
            @Value("${app.ia.timeout-seconds}") long timeoutSegundos,
            @Value("${app.ia.log}") boolean log) {

        return OpenAiChatModel.builder()
                .apiKey(apiKey)
                .baseUrl(baseUrl)
                .modelName(modelName)
                .temperature(temperature)
                .timeout(Duration.ofSeconds(timeoutSegundos))
                .maxRetries(1)
                .logRequests(log)
                .logResponses(log)
                .build();
    }
}
