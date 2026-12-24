package com.codearena.domain.exception;

public abstract class CodeArenaException extends RuntimeException {

    private final String errorCode;

    protected CodeArenaException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public String errorCode() {
        return errorCode;
    }
}
