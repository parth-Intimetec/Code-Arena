package com.codearena.ai;

import com.codearena.contracts.learning.AiProviderType;

public record AiClientConfig(
        AiProviderType providerType,
        String baseUrl,
        String apiKey,
        String model,
        int connectTimeoutSeconds,
        int requestTimeoutSeconds) {}
