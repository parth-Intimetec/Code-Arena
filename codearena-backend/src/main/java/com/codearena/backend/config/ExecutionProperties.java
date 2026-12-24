package com.codearena.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "codearena.execution")
public record ExecutionProperties(
        int compileTimeoutMs,
        int localStartupBufferMs,
        int maxOutputBytes,
        int workerCoreThreads,
        int workerMaxThreads,
        int workerQueueCapacity,
        int rateLimitPerMinute) {}
