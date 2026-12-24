package com.codearena.domain.exception;

public class UnsafeCodeSubmissionException extends CodeArenaException {

    public UnsafeCodeSubmissionException(String message) {
        super("UNSAFE_CODE_SUBMISSION", message);
    }
}
