package com.codearena.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "codearena.security.jwt")
public record JwtProperties(
        String secret, String issuer, long accessTokenTtlMinutes, long refreshTokenTtlDays) {}
