package com.codearena.analysis.rule;

import static org.assertj.core.api.Assertions.assertThat;

import com.codearena.contracts.quality.QualityCategory;
import com.codearena.domain.quality.QualityFinding;
import com.codearena.domain.quality.QualityRuleConfig;
import java.util.List;
import org.junit.jupiter.api.Test;

class UnusedAndNamingRulesTest {

    @Test
    void unusedLocalVariableFlagsUnreadVariableAndIgnoresReadVariable() {
        // Given
        UnusedLocalVariableRule rule = new UnusedLocalVariableRule();
        QualityRuleConfig cfg =
                RuleTestSupport.config(
                        "UNUSED_LOCAL_VARIABLE", QualityCategory.UNUSED_CODE, 5, "{}");
        String dirty =
                "public class Solution { public static void main(String[] args) {"
                        + " int dead = 1; int live = 2; System.out.println(live); } }";
        String clean =
                "public class Solution { public static void main(String[] args) {"
                        + " int live = 2; System.out.println(live); } }";

        // When
        List<QualityFinding> found = rule.evaluate(RuleTestSupport.parse(dirty), cfg);
        List<QualityFinding> none = rule.evaluate(RuleTestSupport.parse(clean), cfg);

        // Then
        assertThat(found).hasSize(1);
        assertThat(found.getFirst().message()).contains("dead");
        assertThat(none).isEmpty();
    }

    @Test
    void unusedImportFlagsUnusedExplicitImportAndAllowsUsedAndWildcardImports() {
        // Given
        UnusedImportRule rule = new UnusedImportRule();
        QualityRuleConfig cfg =
                RuleTestSupport.config("UNUSED_IMPORT", QualityCategory.UNUSED_CODE, 5, "{}");
        String dirty =
                "import java.util.Set;\nimport java.util.List;\n"
                        + "public class Solution { List<String> items; }";
        String clean =
                "import java.util.*;\nimport java.util.List;\n"
                        + "public class Solution { List<String> items; }";

        // When
        List<QualityFinding> found = rule.evaluate(RuleTestSupport.parse(dirty), cfg);
        List<QualityFinding> none = rule.evaluate(RuleTestSupport.parse(clean), cfg);

        // Then
        assertThat(found).hasSize(1);
        assertThat(found.getFirst().lineNumber()).isEqualTo(1);
        assertThat(none).isEmpty();
    }

    @Test
    void namingConventionFlagsViolationsAndAllowsStandardJavaAndLoopCounters() {
        // Given
        NamingConventionRule rule = new NamingConventionRule();
        QualityRuleConfig cfg =
                RuleTestSupport.config(
                        "NAMING_CONVENTION", QualityCategory.NAMING_CONVENTION, 5, "{}");
        String dirty =
                "public class bad_name { static final int badConst = 1;"
                        + " void BadMethod(int BadParam) { int bad_var = 0; } }";
        String clean =
                "public class Solution { static final int MAX_SIZE = 10;"
                        + " void solveTask(int inputSize) {"
                        + " for (int i = 0; i < inputSize; i++) { int stepCount = i; } } }";

        // When
        List<QualityFinding> found = rule.evaluate(RuleTestSupport.parse(dirty), cfg);
        List<QualityFinding> none = rule.evaluate(RuleTestSupport.parse(clean), cfg);

        // Then
        assertThat(found).hasSize(5);
        assertThat(none).isEmpty();
    }
}
