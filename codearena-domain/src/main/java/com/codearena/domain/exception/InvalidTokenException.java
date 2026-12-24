package com.codearena.domain.exception;

public class InvalidTokenException extends CodeArenaException {

    public InvalidTokenException(String message) {
        super("INVALID_TOKEN", message);
    }
}
