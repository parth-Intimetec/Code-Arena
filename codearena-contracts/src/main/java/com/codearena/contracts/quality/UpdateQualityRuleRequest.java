package com.codearena.contracts.quality;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record UpdateQualityRuleRequest(
        @NotNull(message = "Severity is required") QualitySeverity defaultSeverity,
        @Min(value = 0, message = "Penalty points must be >= 0")
                @Max(value = 50, message = "Penalty points must be <= 50")
                int penaltyPoints,
        boolean enabled,
        @NotBlank(message = "Config JSON is required") String configJson) {}
