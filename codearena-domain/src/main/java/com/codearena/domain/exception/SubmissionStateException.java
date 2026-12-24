package com.codearena.domain.exception;

public class SubmissionStateException extends CodeArenaException {

    public SubmissionStateException(String message) {
        super("INVALID_SUBMISSION_STATE", message);
    }
}
