package com.codearena.backend.persistence;

import com.codearena.contracts.quality.QualityCategory;
import com.codearena.contracts.quality.QualitySeverity;
import com.codearena.domain.quality.QualityRuleConfig;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;

@Entity
@Table(name = "quality_rules")
public class QualityRuleJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_code", nullable = false, length = 64, unique = true)
    private String ruleCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 64)
    private QualityCategory category;

    @Column(name = "description", nullable = false, length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "default_severity", nullable = false, length = 16)
    private QualitySeverity defaultSeverity;

    @Column(name = "penalty_points", nullable = false)
    private int penaltyPoints;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Column(name = "config_json", nullable = false, columnDefinition = "TEXT")
    private String configJson;

    @Column(name = "updated_by")
    private Long updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected QualityRuleJpaEntity() {}

    static QualityRuleJpaEntity fromDomain(QualityRuleConfig rule) {
        QualityRuleJpaEntity entity = new QualityRuleJpaEntity();
        entity.id = rule.id() > 0 ? rule.id() : null;
        entity.ruleCode = rule.ruleCode();
        entity.category = rule.category();
        entity.description = rule.description();
        entity.defaultSeverity = rule.severity();
        entity.penaltyPoints = rule.penaltyPoints();
        entity.enabled = rule.enabled();
        entity.configJson = rule.configJson();
        entity.updatedBy = rule.updatedBy().orElse(null);
        entity.updatedAt = rule.updatedAt();
        return entity;
    }

    QualityRuleConfig toDomain() {
        return new QualityRuleConfig(
                id,
                ruleCode,
                category,
                description,
                defaultSeverity,
                penaltyPoints,
                enabled,
                configJson,
                Optional.ofNullable(updatedBy),
                updatedAt);
    }
}
