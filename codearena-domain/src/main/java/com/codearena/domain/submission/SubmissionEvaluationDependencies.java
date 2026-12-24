package com.codearena.domain.submission;

import com.codearena.domain.port.ClockPort;
import com.codearena.domain.port.CodeExecutionPort;
import com.codearena.domain.port.CodeQualityAnalyzerPort;
import com.codearena.domain.port.ProblemRepositoryPort;
import com.codearena.domain.port.QualityRuleRepositoryPort;
import com.codearena.domain.port.SubmissionProgressUpdaterPort;
import com.codearena.domain.port.SubmissionQualityRepositoryPort;
import com.codearena.domain.port.SubmissionRepositoryPort;
import com.codearena.domain.port.TestCaseRepositoryPort;

public record SubmissionEvaluationDependencies(
        SubmissionRepositoryPort submissionRepository,
        ProblemRepositoryPort problemRepository,
        TestCaseRepositoryPort testCaseRepository,
        CodeExecutionPort codeExecutionPort,
        CodeQualityAnalyzerPort qualityAnalyzer,
        QualityRuleRepositoryPort qualityRuleRepository,
        SubmissionQualityRepositoryPort submissionQualityRepository,
        SubmissionProgressUpdaterPort progressUpdater,
        ClockPort clockPort) {}
