package com.codearena.analysis;

import com.codearena.domain.port.CodeQualityAnalyzerPort;
import com.codearena.domain.quality.CodeQualityReport;
import com.codearena.domain.quality.QualityFinding;
import com.codearena.domain.quality.QualityRuleConfig;
import com.codearena.domain.quality.QualityScoreCalculator;
import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

public class JavaParserQualityAnalyzerAdapter implements CodeQualityAnalyzerPort {

    private static final ParserConfiguration PARSER_CONFIG =
            new ParserConfiguration()
                    .setLanguageLevel(ParserConfiguration.LanguageLevel.BLEEDING_EDGE);

    private final Map<String, JavaQualityRule> rulesByCode;
    private final QualityScoreCalculator scoreCalculator;

    public JavaParserQualityAnalyzerAdapter(
            List<JavaQualityRule> rules, QualityScoreCalculator scoreCalculator) {
        this.rulesByCode =
                rules.stream()
                        .collect(
                                Collectors.toUnmodifiableMap(
                                        JavaQualityRule::ruleCode, Function.identity()));
        this.scoreCalculator = scoreCalculator;
    }

    @Override
    public CodeQualityReport analyze(String sourceCode, List<QualityRuleConfig> activeRules) {
        if (sourceCode == null || sourceCode.isBlank()) {
            return CodeQualityReport.unanalyzed();
        }
        Optional<ParseResult<CompilationUnit>> parsed = parseSafely(sourceCode);
        if (parsed.isEmpty()
                || !parsed.get().isSuccessful()
                || parsed.get().getResult().isEmpty()) {
            return CodeQualityReport.unanalyzed();
        }
        CompilationUnit unit = parsed.get().getResult().get();
        List<QualityFinding> findings = runEnabledRules(unit, activeRules);
        Map<String, QualityRuleConfig> configByCode =
                activeRules.stream()
                        .collect(
                                Collectors.toMap(
                                        QualityRuleConfig::ruleCode,
                                        Function.identity(),
                                        (a, b) -> a));
        int score = scoreCalculator.calculate(findings, configByCode);
        return CodeQualityReport.analyzed(score, findings);
    }

    private Optional<ParseResult<CompilationUnit>> parseSafely(String sourceCode) {
        try {
            return Optional.of(new JavaParser(PARSER_CONFIG).parse(sourceCode));
        } catch (RuntimeException ex) {
            return Optional.empty();
        }
    }

    private List<QualityFinding> runEnabledRules(
            CompilationUnit unit, List<QualityRuleConfig> activeRules) {
        List<QualityFinding> findings = new ArrayList<>();
        for (QualityRuleConfig config : activeRules) {
            JavaQualityRule rule = rulesByCode.get(config.ruleCode());
            if (config.enabled() && rule != null) {
                findings.addAll(rule.evaluate(unit, config));
            }
        }
        findings.sort(
                Comparator.comparingInt(QualityFinding::lineNumber)
                        .thenComparing(QualityFinding::ruleCode));
        return findings;
    }
}
