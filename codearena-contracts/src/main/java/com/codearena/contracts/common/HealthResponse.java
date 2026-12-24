package com.codearena.contracts.common;

import java.time.Instant;

public record HealthResponse(
        String status, String service, String databaseMode, Instant timestamp) {}
