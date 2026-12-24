package com.codearena.domain.quality;

import com.codearena.contracts.quality.QualitySeverity;

public record UpdateQualityRuleCommand(
        QualitySeverity defaultSeverity, int penaltyPoints, boolean enabled, String configJson) {}
