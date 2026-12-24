package com.codearena.domain.exception;

public class ResourceNotFoundException extends CodeArenaException {

    public ResourceNotFoundException(String message) {
        super("RESOURCE_NOT_FOUND", message);
    }
}
