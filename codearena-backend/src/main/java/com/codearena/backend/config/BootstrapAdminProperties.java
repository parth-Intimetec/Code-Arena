package com.codearena.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "codearena.bootstrap-admin")
public record BootstrapAdminProperties(
        boolean enabled, String username, String email, String password) {}
