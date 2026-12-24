package com.codearena.analysis.rule;

import static org.assertj.core.api.Assertions.assertThat;

import com.codearena.contracts.quality.QualityCategory;
import com.codearena.domain.quality.QualityFinding;
import com.codearena.domain.quality.QualityRuleConfig;
import java.util.List;
import org.junit.jupiter.api.Test;

class ComplexityAndPerformanceRulesTest {

    @Test
    void methodLengthRuleFlagsMethodsExceedingConfiguredLineSpan() {
        // Given
        MethodLengthRule rule = new MethodLengthRule();
        QualityRuleConfig cfg =
                RuleTestSupport.config(
                        "EXCESSIVE_METHOD_LENGTH",
                        QualityCategory.MAINTAINABILITY_WARNING,
                        10,
                        "{\"maxLines\":4}");
        String dirty =
                "public class Solution {\n void run() {\n  int a = 1;\n  int b = 2;\n  int c = 3;\n }\n}";
        String clean = "public class Solution {\n void run() {\n  int a = 1;\n }\n}";

        // When
        List<QualityFinding> found = rule.evaluate(RuleTestSupport.parse(dirty), cfg);
        List<QualityFinding> none = rule.evaluate(RuleTestSupport.parse(clean), cfg);

        // Then
        assertThat(found).hasSize(1);
        assertThat(none).isEmpty();
    }

    @Test
    void cyclomaticComplexityRuleCountsBranchesAndLogicalOperators() {
        // Given
        CyclomaticComplexityRule rule = new CyclomaticComplexityRule();
        QualityRuleConfig cfg =
                RuleTestSupport.config(
                        "HIGH_CYCLOMATIC_COMPLEXITY",
                        QualityCategory.COMPLEXITY_WARNING,
                        10,
                        "{\"maxComplexity\":3}");
        String dirty =
                "public class Solution { void f(int x) {"
                        + " if (x > 0 && x < 10) {} else if (x == 11 || x == 12) {} } }";
        String clean = "public class Solution { void f(int x) { if (x > 0) {} } }";

        // When
        List<QualityFinding> found = rule.evaluate(RuleTestSupport.parse(dirty), cfg);
        List<QualityFinding> none = rule.evaluate(RuleTestSupport.parse(clean), cfg);

        // Then
        assertThat(found).hasSize(1);
        assertThat(none).isEmpty();
    }

    @Test
    void deepNestedLoopRuleFlagsNestedLoopsAndAllowsSingleLoop() {
        // Given
        DeepNestedLoopRule rule = new DeepNestedLoopRule();
        QualityRuleConfig cfg =
                RuleTestSupport.config(
                        "DEEP_NESTED_LOOP",
                        QualityCategory.PERFORMANCE_WARNING,
                        15,
                        "{\"warnAtDepth\":2}");
        String dirty =
                "public class Solution { void f(int n) {"
                        + " for (int i = 0; i < n; i++) {"
                        + "  for (int j = 0; j < n; j++) { System.out.println(i + j); } } } }";
        String clean =
                "public class Solution { void f(int n) {"
                        + " for (int i = 0; i < n; i++) { System.out.println(i); } } }";

        // When
        List<QualityFinding> found = rule.evaluate(RuleTestSupport.parse(dirty), cfg);
        List<QualityFinding> none = rule.evaluate(RuleTestSupport.parse(clean), cfg);

        // Then
        assertThat(found).hasSize(1);
        assertThat(found.getFirst().message()).contains("depth 2");
        assertThat(none).isEmpty();
    }

    @Test
    void stringConcatInLoopFlagsStringPlusEqualsAndIgnoresNumericAddition() {
        // Given
        StringConcatInLoopRule rule = new StringConcatInLoopRule();
        QualityRuleConfig cfg =
                RuleTestSupport.config(
                        "STRING_CONCAT_IN_LOOP", QualityCategory.PERFORMANCE_WARNING, 10, "{}");
        String dirty =
                "public class Solution { void f(int n) { String acc = \"\";"
                        + " for (int i = 0; i < n; i++) { acc += i; } } }";
        String clean =
                "public class Solution { void f(int n) { int sum = 0;"
                        + " StringBuilder sb = new StringBuilder();"
                        + " for (int i = 0; i < n; i++) { sum += i; sb.append(i); } } }";

        // When
        List<QualityFinding> found = rule.evaluate(RuleTestSupport.parse(dirty), cfg);
        List<QualityFinding> none = rule.evaluate(RuleTestSupport.parse(clean), cfg);

        // Then
        assertThat(found).hasSize(1);
        assertThat(found.getFirst().suggestion()).contains("StringBuilder");
        assertThat(none).isEmpty();
    }
}
