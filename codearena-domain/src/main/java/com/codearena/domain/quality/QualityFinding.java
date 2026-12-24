package com.codearena.domain.quality;

import com.codearena.contracts.quality.QualityCategory;
import com.codearena.contracts.quality.QualitySeverity;

public record QualityFinding(
        String ruleCode,
        QualityCategory category,
        QualitySeverity severity,
        int lineNumber,
        String message,
        String suggestion) {}
