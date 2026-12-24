package com.codearena.analysis.rule;

import com.codearena.contracts.quality.QualityCategory;
import com.codearena.contracts.quality.QualitySeverity;
import com.codearena.domain.quality.QualityRuleConfig;
import com.github.javaparser.JavaParser;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import java.time.Instant;
import java.util.Optional;

final class RuleTestSupport {

    private static final ParserConfiguration CONFIG =
            new ParserConfiguration()
                    .setLanguageLevel(ParserConfiguration.LanguageLevel.BLEEDING_EDGE);

    private RuleTestSupport() {}

    static CompilationUnit parse(String sourceCode) {
        return new JavaParser(CONFIG).parse(sourceCode).getResult().orElseThrow();
    }

    static QualityRuleConfig config(
            String ruleCode, QualityCategory category, int penalty, String json) {
        return new QualityRuleConfig(
                1L,
                ruleCode,
                category,
                "Test rule",
                QualitySeverity.MEDIUM,
                penalty,
                true,
                json,
                Optional.empty(),
                Instant.parse("2026-12-20T12:00:00Z"));
    }
}
