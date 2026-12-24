package com.codearena.domain.port;

import com.codearena.contracts.learning.AiProviderType;

public interface AiRuntimeControlPort {

    boolean isAiEnabled();

    void setAiEnabled(boolean enabled);

    AiProviderType activeProvider();

    String circuitBreakerState();
}
