package com.codearena.backend.config;

import com.codearena.backend.config.AnalysisWiringConfig.QualityAnalysisPorts;
import com.codearena.backend.config.DomainWiringConfig.ProblemStores;
import com.codearena.backend.execution.AsyncSubmissionDispatcher;
import com.codearena.backend.execution.AsyncSubmissionDispatcher.PoolSpec;
import com.codearena.backend.execution.Bucket4jSubmissionRateLimiter;
import com.codearena.domain.port.AuditLogPort;
import com.codearena.domain.port.ClockPort;
import com.codearena.domain.port.CodeExecutionPort;
import com.codearena.domain.port.CodeSecurityScannerPort;
import com.codearena.domain.port.SubmissionDispatcherPort;
import com.codearena.domain.port.SubmissionProgressUpdaterPort;
import com.codearena.domain.port.SubmissionRateLimiterPort;
import com.codearena.domain.port.SubmissionRepositoryPort;
import com.codearena.domain.submission.SubmissionDependencies;
import com.codearena.domain.submission.SubmissionEvaluationDependencies;
import com.codearena.domain.submission.SubmissionEvaluationService;
import com.codearena.domain.submission.SubmissionService;
import com.codearena.domain.submission.SubmissionValidationPolicy;
import com.codearena.execution.sandbox.LocalProcessSandboxAdapter;
import com.codearena.execution.sandbox.OrphanWorkspaceSweeper;
import com.codearena.execution.sandbox.SandboxExecutionConfig;
import com.codearena.execution.security.ForbiddenApiSecurityScanner;
import java.nio.file.Path;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration
@EnableScheduling
public class ExecutionWiringConfig {

    private static final long SWEEP_INTERVAL_MS = 300_000L;
    private static final Duration ORPHAN_MAX_AGE = Duration.ofMinutes(5);

    @Bean
    SandboxExecutionConfig sandboxExecutionConfig(ExecutionProperties properties) {
        Path root = Path.of(System.getProperty("java.io.tmpdir"), "codearena-sandbox");
        return new SandboxExecutionConfig(
                root,
                properties.compileTimeoutMs(),
                properties.localStartupBufferMs(),
                properties.maxOutputBytes());
    }

    @Bean
    CodeSecurityScannerPort codeSecurityScannerPort() {
        return new ForbiddenApiSecurityScanner();
    }

    @Bean
    CodeExecutionPort codeExecutionPort(
            SandboxExecutionConfig config, CodeSecurityScannerPort scanner) {
        return new LocalProcessSandboxAdapter(config, scanner);
    }

    @Bean
    OrphanWorkspaceSweeper orphanWorkspaceSweeper(
            SandboxExecutionConfig config, ClockPort clockPort) {
        return new OrphanWorkspaceSweeper(config.workspaceRoot(), ORPHAN_MAX_AGE, clockPort);
    }

    @Bean
    OrphanSweepTask orphanSweepTask(OrphanWorkspaceSweeper sweeper) {
        return new OrphanSweepTask(sweeper);
    }

    @Bean
    SubmissionValidationPolicy submissionValidationPolicy() {
        return new SubmissionValidationPolicy();
    }

    @Bean
    SubmissionEvaluationService submissionEvaluationService(
            SubmissionRepositoryPort submissionRepository,
            ExecutionEvaluationBundle evaluationBundle,
            QualityAnalysisPorts qualityPorts,
            ProgressUpdaterBundle progressBundle) {
        SubmissionEvaluationDependencies deps =
                new SubmissionEvaluationDependencies(
                        submissionRepository,
                        evaluationBundle.problemStores().problemRepository(),
                        evaluationBundle.problemStores().testCaseRepository(),
                        evaluationBundle.codeExecutionPort(),
                        qualityPorts.analyzer(),
                        qualityPorts.ruleRepository(),
                        qualityPorts.submissionQualityRepository(),
                        progressBundle.progressUpdater(),
                        progressBundle.clockPort());
        return new SubmissionEvaluationService(deps);
    }

    @Bean
    ProgressUpdaterBundle progressUpdaterBundle(
            SubmissionProgressUpdaterPort progressUpdater, ClockPort clockPort) {
        return new ProgressUpdaterBundle(progressUpdater, clockPort);
    }

    @Bean
    ExecutionEvaluationBundle executionEvaluationBundle(
            ProblemStores problemStores, CodeExecutionPort codeExecutionPort) {
        return new ExecutionEvaluationBundle(problemStores, codeExecutionPort);
    }

    @Bean
    AsyncSubmissionDispatcher submissionDispatcher(
            SubmissionEvaluationService evaluationService, ExecutionProperties properties) {
        PoolSpec spec =
                new PoolSpec(
                        properties.workerCoreThreads(),
                        properties.workerMaxThreads(),
                        properties.workerQueueCapacity());
        return new AsyncSubmissionDispatcher(evaluationService, spec);
    }

    @Bean
    SubmissionRateLimiterPort submissionRateLimiter(ExecutionProperties properties) {
        return new Bucket4jSubmissionRateLimiter(properties.rateLimitPerMinute());
    }

    @Bean
    SubmissionService submissionService(
            SubmissionRepositoryPort submissionRepository,
            ProblemStores problemStores,
            SubmissionExecutionPorts executionPorts,
            SubmissionSupportPorts supportPorts) {
        SubmissionDependencies deps =
                new SubmissionDependencies(
                        submissionRepository,
                        problemStores.problemRepository(),
                        problemStores.testCaseRepository(),
                        executionPorts.securityScanner(),
                        executionPorts.dispatcher(),
                        executionPorts.rateLimiter(),
                        supportPorts.auditLogPort(),
                        supportPorts.clockPort(),
                        supportPorts.validationPolicy());
        return new SubmissionService(deps);
    }

    @Bean
    SubmissionExecutionPorts submissionExecutionPorts(
            CodeSecurityScannerPort scanner,
            SubmissionDispatcherPort dispatcher,
            SubmissionRateLimiterPort rateLimiter) {
        return new SubmissionExecutionPorts(scanner, dispatcher, rateLimiter);
    }

    @Bean
    SubmissionSupportPorts submissionSupportPorts(
            AuditLogPort auditLogPort,
            ClockPort clockPort,
            SubmissionValidationPolicy validationPolicy) {
        return new SubmissionSupportPorts(auditLogPort, clockPort, validationPolicy);
    }

    record ProgressUpdaterBundle(
            SubmissionProgressUpdaterPort progressUpdater, ClockPort clockPort) {}

    record ExecutionEvaluationBundle(
            ProblemStores problemStores, CodeExecutionPort codeExecutionPort) {}

    record SubmissionExecutionPorts(
            CodeSecurityScannerPort securityScanner,
            SubmissionDispatcherPort dispatcher,
            SubmissionRateLimiterPort rateLimiter) {}

    record SubmissionSupportPorts(
            AuditLogPort auditLogPort,
            ClockPort clockPort,
            SubmissionValidationPolicy validationPolicy) {}

    static class OrphanSweepTask {
        private final OrphanWorkspaceSweeper sweeper;

        OrphanSweepTask(OrphanWorkspaceSweeper sweeper) {
            this.sweeper = sweeper;
        }

        @Scheduled(fixedDelay = SWEEP_INTERVAL_MS)
        void runSweep() {
            sweeper.sweep();
        }
    }
}
