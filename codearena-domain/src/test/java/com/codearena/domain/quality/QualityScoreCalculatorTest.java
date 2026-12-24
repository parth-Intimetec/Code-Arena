package com.codearena.domain.quality;

import static org.assertj.core.api.Assertions.assertThat;

import com.codearena.contracts.quality.QualityCategory;
import com.codearena.contracts.quality.QualitySeverity;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class QualityScoreCalculatorTest {

    private final QualityScoreCalculator calculator = new QualityScoreCalculator();

    @Test
    void returnsHundredWhenNoFindingsPresent() {
        // Given / When
        int score = calculator.calculate(List.of(), Map.of());

        // Then
        assertThat(score).isEqualTo(100);
    }

    @Test
    void deductsConfiguredPenaltiesAndClampsAtZero() {
        // Given
        QualityRuleConfig ruleA = rule("RULE_A", 15);
        QualityRuleConfig ruleB = rule("RULE_B", 45);
        Map<String, QualityRuleConfig> map = Map.of("RULE_A", ruleA, "RULE_B", ruleB);
        List<QualityFinding> moderate =
                List.of(finding("RULE_A"), finding("RULE_A"), finding("UNKNOWN"));
        List<QualityFinding> severe =
                List.of(finding("RULE_B"), finding("RULE_B"), finding("RULE_A"));

        // When
        int moderateScore = calculator.calculate(moderate, map);
        int clampedScore = calculator.calculate(severe, map);

        // Then
        assertThat(moderateScore).isEqualTo(70);
        assertThat(clampedScore).isZero();
    }

    private QualityRuleConfig rule(String code, int penalty) {
        return new QualityRuleConfig(
                1L,
                code,
                QualityCategory.UNUSED_CODE,
                "desc",
                QualitySeverity.LOW,
                penalty,
                true,
                "{}",
                Optional.empty(),
                Instant.parse("2026-12-20T12:00:00Z"));
    }

    private QualityFinding finding(String code) {
        return new QualityFinding(
                code, QualityCategory.UNUSED_CODE, QualitySeverity.LOW, 1, "msg", "fix");
    }
}
