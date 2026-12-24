package com.codearena.analysis.rule;

import static org.assertj.core.api.Assertions.assertThat;

import com.codearena.contracts.quality.QualityCategory;
import com.codearena.domain.quality.QualityFinding;
import com.codearena.domain.quality.QualityRuleConfig;
import java.util.List;
import org.junit.jupiter.api.Test;

class StyleAndDuplicationRulesTest {

    @Test
    void emptyBlockStyleRuleFlagsEmptyCatchIfAndLoopBlocks() {
        // Given
        EmptyBlockStyleRule rule = new EmptyBlockStyleRule();
        QualityRuleConfig cfg =
                RuleTestSupport.config(
                        "EMPTY_BLOCK_STYLE", QualityCategory.STYLE_VIOLATION, 5, "{}");
        String dirty =
                "public class Solution { void f(int n) {"
                        + " if (n > 0) {}"
                        + " for (int i = 0; i < n; i++) {}"
                        + " try { System.out.println(n); } catch (Exception e) {} } }";
        String clean =
                "public class Solution { void f(int n) {"
                        + " if (n > 0) { System.out.println(n); } } }";

        // When
        List<QualityFinding> found = rule.evaluate(RuleTestSupport.parse(dirty), cfg);
        List<QualityFinding> none = rule.evaluate(RuleTestSupport.parse(clean), cfg);

        // Then
        assertThat(found).hasSize(3);
        assertThat(none).isEmpty();
    }

    private static final String DUPLICATE_SOURCE =
            """
            public class Solution {
                void first() {
                    int a = 1;
                    int b = 2;
                    int c = a + b;
                    System.out.println(c);
                }
                void second() {
                    int a = 1;
                    int b = 2;
                    int c = a + b;
                    System.out.println(c);
                }
            }
            """;

    private static final String CLEAN_SOURCE =
            """
            public class Solution {
                void first() { printSum(); }
                void second() { printSum(); }
                void printSum() {
                    int a = 1;
                    int b = 2;
                    int c = a + b;
                    System.out.println(c);
                }
            }
            """;

    @Test
    void duplicateCodeBlockRuleDetectsRepeatedStatementSequences() {
        // Given
        DuplicateCodeBlockRule rule = new DuplicateCodeBlockRule();
        QualityRuleConfig cfg =
                RuleTestSupport.config(
                        "DUPLICATE_CODE_BLOCK",
                        QualityCategory.CODE_DUPLICATION,
                        10,
                        "{\"minStatements\":4}");

        // When
        List<QualityFinding> found = rule.evaluate(RuleTestSupport.parse(DUPLICATE_SOURCE), cfg);
        List<QualityFinding> none = rule.evaluate(RuleTestSupport.parse(CLEAN_SOURCE), cfg);

        // Then
        assertThat(found).hasSize(1);
        assertThat(found.getFirst().message()).contains("Duplicate sequence of 4 statements");
        assertThat(none).isEmpty();
    }
}
