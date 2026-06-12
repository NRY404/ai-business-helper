package com.ainxy.aibusinesshelper.config;

import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Slf4j
@Configuration
public class AiModelConfig {

    @Value("${ai.model.endpoint:https://dashscope.aliyuncs.com/compatible-mode/v1}")
    private String endpoint;

    @Value("${ai.model.api-key:}")
    private String apiKey;

    @Value("${ai.model.api-secret:}")
    private String apiSecret;

    @Value("${ai.model.model-name:qwen-max}")
    private String modelName;

    @Value("${ai.model.temperature:0.7}")
    private double temperature;

    @Value("${ai.model.max-tokens:4096}")
    private int maxTokens;

    @Value("${ai.model.timeout:60000}")
    private long timeout;

    @Bean
    public ChatLanguageModel chatLanguageModel() {
        log.info("Initializing AI Chat Model: {} at endpoint: {}", modelName, endpoint);
        
        return OpenAiChatModel.builder()
                .baseUrl(endpoint)
                .apiKey(apiKey)
                .modelName(modelName)
                .temperature(temperature)
                .maxTokens(maxTokens)
                .timeout(Duration.ofMillis(timeout))
                .build();
    }
}