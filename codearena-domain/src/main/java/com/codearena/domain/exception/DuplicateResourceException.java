package com.codearena.domain.exception;

public class DuplicateResourceException extends CodeArenaException {

    public DuplicateResourceException(String message) {
        super("DUPLICATE_RESOURCE", message);
    }
}
