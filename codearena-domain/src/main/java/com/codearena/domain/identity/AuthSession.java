package com.codearena.domain.identity;

public record AuthSession(
        String accessToken, String refreshToken, long accessTokenExpiresInSeconds, User user) {}
