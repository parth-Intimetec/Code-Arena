package com.codearena.domain.exception;

public class AccountSuspendedException extends CodeArenaException {

    public AccountSuspendedException() {
        super("ACCOUNT_SUSPENDED", "This account has been suspended");
    }
}
