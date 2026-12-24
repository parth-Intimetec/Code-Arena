package com.codearena.domain.quality;

import com.codearena.contracts.quality.QualityCategory;
import com.codearena.contracts.quality.QualitySeverity;
import java.time.Instant;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record QualityRuleConfig(
        long id,
        String ruleCode,
        QualityCategory category,
        String description,
        QualitySeverity severity,
        int penaltyPoints,
        boolean enabled,
        String configJson,
        Optional<Long> updatedBy,
        Instant updatedAt) {

    public int intConfig(String key, int defaultValue) {
        if (configJson == null || configJson.isBlank()) {
            return defaultValue;
        }
        Pattern pattern = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(\\d+)");
        Matcher matcher = pattern.matcher(configJson);
        if (!matcher.find()) {
            return defaultValue;
        }
        return Integer.parseInt(matcher.group(1));
    }

    public QualityRuleConfig applyUpdate(
            UpdateQualityRuleCommand command, long actorUserId, Instant now) {
        return new QualityRuleConfig(
                id,
                ruleCode,
                category,
                description,
                command.defaultSeverity(),
                command.penaltyPoints(),
                command.enabled(),
                command.configJson().trim(),
                Optional.of(actorUserId),
                now);
    }
}
