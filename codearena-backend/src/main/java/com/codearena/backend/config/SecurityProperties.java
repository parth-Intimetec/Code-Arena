package com.codearena.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "codearena.security")
public record SecurityProperties(
        boolean cookieSecure, int authRateLimitPerMinute, int aiRateLimitPerMinute) {}
