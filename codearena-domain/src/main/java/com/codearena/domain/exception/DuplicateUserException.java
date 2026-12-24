package com.codearena.domain.exception;

public class DuplicateUserException extends CodeArenaException {

    public DuplicateUserException(String message) {
        super("DUPLICATE_USER", message);
    }
}
