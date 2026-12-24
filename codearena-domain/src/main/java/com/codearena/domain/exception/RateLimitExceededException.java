package com.codearena.domain.exception;

public class RateLimitExceededException extends CodeArenaException {

    public RateLimitExceededException(String message) {
        super("RATE_LIMIT_EXCEEDED", message);
    }
}
