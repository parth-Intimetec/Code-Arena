package com.codearena.domain.exception;

public class AccessDeniedDomainException extends CodeArenaException {

    public AccessDeniedDomainException(String message) {
        super("ACCESS_DENIED", message);
    }
}
