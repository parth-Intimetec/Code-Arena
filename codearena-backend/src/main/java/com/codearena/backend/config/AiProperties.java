package com.codearena.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "codearena.ai")
public record AiProperties(
        String provider,
        boolean enabled,
        int connectTimeoutSeconds,
        int requestTimeoutSeconds,
        int failureRateThreshold,
        int minimumNumberOfCalls,
        int waitDurationOpenSeconds,
        GeminiSettings gemini,
        OpenAiSettings openai) {

    public record GeminiSettings(String baseUrl, String apiKey, String model) {}

    public record OpenAiSettings(String baseUrl, String apiKey, String model) {}
}
