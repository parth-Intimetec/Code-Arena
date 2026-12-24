package com.codearena.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "codearena.ui")
public record UiProperties(boolean autoOpenBrowser) {}
