package com.codearena.domain.identity;

public record RegisterUserCommand(String username, String email, String password) {}
