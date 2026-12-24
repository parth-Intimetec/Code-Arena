package com.codearena.domain.exception;

public class InvalidCredentialsException extends CodeArenaException {

    public InvalidCredentialsException() {
        super("INVALID_CREDENTIALS", "Invalid username/email or password");
    }
}
