package com.codearena.contracts.quality;

import java.time.Instant;

public record QualityRuleResponse(
        String ruleCode,
        QualityCategory category,
        String description,
        QualitySeverity defaultSeverity,
        int penaltyPoints,
        boolean enabled,
        String configJson,
        Instant updatedAt) {}
