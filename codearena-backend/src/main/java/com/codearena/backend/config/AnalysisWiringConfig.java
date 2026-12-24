package com.codearena.backend.config;

import com.codearena.analysis.JavaParserQualityAnalyzerAdapter;
import com.codearena.analysis.JavaQualityRule;
import com.codearena.analysis.rule.CyclomaticComplexityRule;
import com.codearena.analysis.rule.DeepNestedLoopRule;
import com.codearena.analysis.rule.DuplicateCodeBlockRule;
import com.codearena.analysis.rule.EmptyBlockStyleRule;
import com.codearena.analysis.rule.MethodLengthRule;
import com.codearena.analysis.rule.NamingConventionRule;
import com.codearena.analysis.rule.StringConcatInLoopRule;
import com.codearena.analysis.rule.UnusedImportRule;
import com.codearena.analysis.rule.UnusedLocalVariableRule;
import com.codearena.domain.port.AuditLogPort;
import com.codearena.domain.port.ClockPort;
import com.codearena.domain.port.CodeQualityAnalyzerPort;
import com.codearena.domain.port.QualityRuleRepositoryPort;
import com.codearena.domain.port.SubmissionQualityRepositoryPort;
import com.codearena.domain.port.SubmissionRepositoryPort;
import com.codearena.domain.quality.QualityRuleManagementService;
import com.codearena.domain.quality.QualityScoreCalculator;
import com.codearena.domain.quality.SubmissionQualityService;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AnalysisWiringConfig {

    @Bean
    QualityScoreCalculator qualityScoreCalculator() {
        return new QualityScoreCalculator();
    }

    @Bean
    List<JavaQualityRule> javaQualityRules() {
        return List.of(
                new UnusedLocalVariableRule(),
                new UnusedImportRule(),
                new NamingConventionRule(),
                new MethodLengthRule(),
                new CyclomaticComplexityRule(),
                new DeepNestedLoopRule(),
                new StringConcatInLoopRule(),
                new EmptyBlockStyleRule(),
                new DuplicateCodeBlockRule());
    }

    @Bean
    CodeQualityAnalyzerPort codeQualityAnalyzerPort(
            List<JavaQualityRule> rules, QualityScoreCalculator calculator) {
        return new JavaParserQualityAnalyzerAdapter(rules, calculator);
    }

    @Bean
    QualityAnalysisPorts qualityAnalysisPorts(
            CodeQualityAnalyzerPort analyzer,
            QualityRuleRepositoryPort ruleRepository,
            SubmissionQualityRepositoryPort submissionQualityRepository) {
        return new QualityAnalysisPorts(analyzer, ruleRepository, submissionQualityRepository);
    }

    @Bean
    QualityRuleManagementService qualityRuleManagementService(
            QualityRuleRepositoryPort ruleRepository,
            AuditLogPort auditLogPort,
            ClockPort clockPort) {
        return new QualityRuleManagementService(ruleRepository, auditLogPort, clockPort);
    }

    @Bean
    SubmissionQualityService submissionQualityService(
            SubmissionRepositoryPort submissionRepository,
            SubmissionQualityRepositoryPort qualityRepository) {
        return new SubmissionQualityService(submissionRepository, qualityRepository);
    }

    public record QualityAnalysisPorts(
            CodeQualityAnalyzerPort analyzer,
            QualityRuleRepositoryPort ruleRepository,
            SubmissionQualityRepositoryPort submissionQualityRepository) {}
}
