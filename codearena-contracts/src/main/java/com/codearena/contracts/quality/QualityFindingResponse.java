package com.codearena.contracts.quality;

public record QualityFindingResponse(
        String ruleCode,
        QualityCategory category,
        QualitySeverity severity,
        int lineNumber,
        String message,
        String suggestion) {}
