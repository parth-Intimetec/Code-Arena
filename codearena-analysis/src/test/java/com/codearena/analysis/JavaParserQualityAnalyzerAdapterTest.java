package com.codearena.analysis;

import static org.assertj.core.api.Assertions.assertThat;

import com.codearena.analysis.rule.DeepNestedLoopRule;
import com.codearena.analysis.rule.UnusedLocalVariableRule;
import com.codearena.contracts.quality.QualityCategory;
import com.codearena.contracts.quality.QualitySeverity;
import com.codearena.domain.quality.CodeQualityReport;
import com.codearena.domain.quality.QualityRuleConfig;
import com.codearena.domain.quality.QualityScoreCalculator;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class JavaParserQualityAnalyzerAdapterTest {

    private final JavaParserQualityAnalyzerAdapter adapter =
            new JavaParserQualityAnalyzerAdapter(
                    List.of(new UnusedLocalVariableRule(), new DeepNestedLoopRule()),
                    new QualityScoreCalculator());

    @Test
    void runsOnlyEnabledRulesAndCalculatesDeterministicScore() {
        // Given
        String source =
                "public class Solution { public static void main(String[] args) {"
                        + " int unused = 1; for (int i = 0; i < 2; i++) {"
                        + " for (int j = 0; j < 2; j++) { System.out.println(i + j); } } } }";
        QualityRuleConfig unusedEnabled =
                rule("UNUSED_LOCAL_VARIABLE", QualityCategory.UNUSED_CODE, 5, true);
        QualityRuleConfig loopDisabled =
                rule("DEEP_NESTED_LOOP", QualityCategory.PERFORMANCE_WARNING, 15, false);

        // When
        CodeQualityReport report = adapter.analyze(source, List.of(unusedEnabled, loopDisabled));

        // Then
        assertThat(report.analyzed()).isTrue();
        assertThat(report.qualityScore()).contains(95);
        assertThat(report.findings())
                .extracting(f -> f.ruleCode())
                .containsExactly("UNUSED_LOCAL_VARIABLE");
    }

    @Test
    void returnsUnanalyzedReportGracefullyOnSyntaxErrors() {
        // Given
        String broken = "public class Solution { void main() { int x = ; } }";
        QualityRuleConfig unusedEnabled =
                rule("UNUSED_LOCAL_VARIABLE", QualityCategory.UNUSED_CODE, 5, true);

        // When
        CodeQualityReport report = adapter.analyze(broken, List.of(unusedEnabled));

        // Then
        assertThat(report.analyzed()).isFalse();
        assertThat(report.qualityScore()).isEmpty();
        assertThat(report.findings()).isEmpty();
    }

    @Test
    void handlesBlankAndCommentsOnlySourceGracefully() {
        QualityRuleConfig unusedEnabled =
                rule("UNUSED_LOCAL_VARIABLE", QualityCategory.UNUSED_CODE, 5, true);

        assertThat(adapter.analyze("   ", List.of(unusedEnabled)).analyzed()).isFalse();
        assertThat(adapter.analyze(null, List.of(unusedEnabled)).analyzed()).isFalse();
        CodeQualityReport commentsOnly =
                adapter.analyze("// just a comment\n/* block */", List.of(unusedEnabled));
        assertThat(commentsOnly.analyzed()).isTrue();
        assertThat(commentsOnly.qualityScore()).contains(100);
        assertThat(commentsOnly.findings()).isEmpty();
    }

    private QualityRuleConfig rule(
            String code, QualityCategory category, int penalty, boolean enabled) {
        return new QualityRuleConfig(
                1L,
                code,
                category,
                "desc",
                QualitySeverity.MEDIUM,
                penalty,
                enabled,
                "{}",
                Optional.empty(),
                Instant.parse("2026-12-20T12:00:00Z"));
    }
}
