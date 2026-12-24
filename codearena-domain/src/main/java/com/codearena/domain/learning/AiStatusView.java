package com.codearena.domain.learning;

import com.codearena.contracts.learning.AiProviderType;

public record AiStatusView(AiProviderType provider, boolean enabled, String circuitBreakerState) {}
