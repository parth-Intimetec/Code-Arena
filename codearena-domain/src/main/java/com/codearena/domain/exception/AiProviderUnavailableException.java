package com.codearena.domain.exception;

public class AiProviderUnavailableException extends CodeArenaException {

    public AiProviderUnavailableException(String message) {
        super("AI_PROVIDER_UNAVAILABLE", message);
    }
}
