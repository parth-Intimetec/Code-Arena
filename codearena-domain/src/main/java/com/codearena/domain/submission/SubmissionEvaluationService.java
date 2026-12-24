package com.codearena.domain.submission;

import com.codearena.contracts.submission.SubmissionStatus;
import com.codearena.domain.exception.ResourceNotFoundException;
import com.codearena.domain.exception.UnsafeCodeSubmissionException;
import com.codearena.domain.problem.Problem;
import com.codearena.domain.problem.TestCase;
import com.codearena.domain.quality.CodeQualityReport;
import com.codearena.domain.quality.QualityRuleConfig;
import com.codearena.domain.submission.Submission.SubmissionCompletion;
import java.util.List;
import java.util.Optional;

public class SubmissionEvaluationService {

    private final SubmissionEvaluationDependencies deps;

    public SubmissionEvaluationService(SubmissionEvaluationDependencies deps) {
        this.deps = deps;
    }

    public void evaluate(long submissionId) {
        Optional<Submission> found = deps.submissionRepository().findById(submissionId);
        if (found.isEmpty() || found.get().isTerminal()) {
            return;
        }
        executeSafely(found.get());
    }

    private void executeSafely(Submission initial) {
        Submission current = deps.submissionRepository().save(initial.markCompiling());
        try {
            Problem problem = requireProblem(current.problemId());
            List<TestCase> activeCases = loadActiveTestCases(problem.id());
            ExecutionRequest request = buildExecutionRequest(current, problem, activeCases);
            ExecutionOutcome outcome = deps.codeExecutionPort().execute(request);
            Submission settled = persistOutcome(current, outcome);
            updateProgressSafely(settled, problem);
        } catch (UnsafeCodeSubmissionException ex) {
            settleCompilationFailure(current, ex.getMessage());
        } catch (RuntimeException ex) {
            deps.submissionRepository()
                    .save(current.failInternal("Internal execution error", deps.clockPort().now()));
        }
    }

    private Submission persistOutcome(Submission compiling, ExecutionOutcome outcome) {
        if (outcome.finalStatus() == SubmissionStatus.COMPILATION_ERROR) {
            return deps.submissionRepository().save(compiling.complete(toCompletion(outcome)));
        }
        Submission running = deps.submissionRepository().save(compiling.markRunning());
        List<SubmissionTestResult> results =
                outcome.testCaseResults().stream()
                        .map(r -> toDomainTestResult(running.id(), r))
                        .toList();
        if (!results.isEmpty()) {
            deps.submissionRepository().saveTestResults(running.id(), results);
        }
        Submission completed =
                deps.submissionRepository().save(running.complete(toCompletion(outcome)));
        return analyzeQualitySafely(completed);
    }

    private Submission analyzeQualitySafely(Submission completed) {
        if (completed.status() == SubmissionStatus.COMPILATION_ERROR
                || completed.status() == SubmissionStatus.INTERNAL_ERROR) {
            return completed;
        }
        try {
            List<QualityRuleConfig> activeRules =
                    deps.qualityRuleRepository().findAllEnabledOrderByRuleCode();
            CodeQualityReport report =
                    deps.qualityAnalyzer().analyze(completed.sourceCode(), activeRules);
            if (!report.analyzed() || report.qualityScore().isEmpty()) {
                return completed;
            }
            deps.submissionQualityRepository().replaceFindings(completed.id(), report.findings());
            return deps.submissionRepository()
                    .save(completed.withQualityScore(report.qualityScore().get()));
        } catch (RuntimeException ignored) {
            // Static quality failures must never overwrite the functional execution verdict.
            return completed;
        }
    }

    private void updateProgressSafely(Submission settled, Problem problem) {
        try {
            deps.progressUpdater().recordEvaluatedSubmission(settled, problem);
        } catch (RuntimeException ignored) {
            // Analytics failures must never corrupt the settled submission verdict.
        }
    }

    private void settleCompilationFailure(Submission current, String message) {
        SubmissionCompletion completion =
                new SubmissionCompletion(
                        SubmissionStatus.COMPILATION_ERROR,
                        0,
                        0,
                        0,
                        0,
                        Optional.of(message),
                        deps.clockPort().now());
        deps.submissionRepository().save(current.complete(completion));
    }

    private Problem requireProblem(long problemId) {
        return deps.problemRepository()
                .findById(problemId)
                .orElseThrow(
                        () -> new ResourceNotFoundException("Problem not found: " + problemId));
    }

    private List<TestCase> loadActiveTestCases(long problemId) {
        return deps.testCaseRepository().findByProblemIdOrderBySortOrder(problemId).stream()
                .filter(TestCase::active)
                .toList();
    }

    private ExecutionRequest buildExecutionRequest(
            Submission submission, Problem problem, List<TestCase> activeCases) {
        return new ExecutionRequest(
                submission.id(),
                submission.fileName(),
                submission.sourceCode(),
                problem.timeLimitMs(),
                problem.memoryLimitKb(),
                problem.comparisonPolicy(),
                activeCases,
                problem.driverCode());
    }

    private SubmissionTestResult toDomainTestResult(
            long submissionId, TestCaseExecutionResult result) {
        return new SubmissionTestResult(
                0L,
                submissionId,
                result.testCaseId(),
                result.verdict(),
                result.executionTimeMs(),
                result.memoryUsedKb(),
                result.actualOutputExcerpt());
    }

    private SubmissionCompletion toCompletion(ExecutionOutcome outcome) {
        return new SubmissionCompletion(
                outcome.finalStatus(),
                outcome.passedTestCases(),
                outcome.totalTestCases(),
                outcome.maxExecutionTimeMs(),
                outcome.maxMemoryUsedKb(),
                outcome.compilerOutput(),
                deps.clockPort().now());
    }
}
