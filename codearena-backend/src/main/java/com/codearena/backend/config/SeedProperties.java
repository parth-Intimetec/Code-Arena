package com.codearena.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "codearena.seed")
public record SeedProperties(boolean enabled) {}
