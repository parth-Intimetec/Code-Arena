package com.codearena.domain.exception;

public class DomainValidationException extends CodeArenaException {

    public DomainValidationException(String errorCode, String message) {
        super(errorCode, message);
    }
}
