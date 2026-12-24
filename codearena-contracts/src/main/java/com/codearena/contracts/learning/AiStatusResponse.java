package com.codearena.contracts.learning;

public record AiStatusResponse(
        AiProviderType provider, boolean enabled, String circuitBreakerState) {}
